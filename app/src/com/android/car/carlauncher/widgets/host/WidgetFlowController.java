/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.car.carlauncher.widgets.host;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Controller that manages the AppWidget hosting lifecycle, binding permissions,
 * and widget configuration flows.
 *
 * This controller interacts with {@link WidgetRepository} to retrieve the list of
 * persistent widget configurations. It orchestrates the binding of widget IDs through the
 * {@link WidgetBindManager} and runs the corresponding widget configuration activities
 * via {@link WidgetConfigManager}. Ultimately, it delegates UI layout and actual host view
 * attachment to the {@link WidgetHostViewDelegate}.
 */
public class WidgetFlowController implements DefaultLifecycleObserver {
    private static final String TAG = "WidgetFlowController";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final Context mContext;
    private final WidgetHostViewDelegate mDelegate;
    private final CarAppWidgetHost mAppWidgetHost;
    private final AppWidgetManager mAppWidgetManager;
    private final WidgetRepository mWidgetRepository;

    private final int mWidgetWidth;
    private final int mWidgetHeight;

    /**
     * An in-memory cache mapping active AppWidget IDs to their resolved
     * {@link AppWidgetProviderInfo}. This prevents redundant system IPC calls.
     */
    private final Map<Integer, AppWidgetProviderInfo> mAppWidgetIdToInfoMap = new HashMap<>();

    /**
     * Cache used to track the binding state of each widget configuration, enabling
     * detection of structural layout changes.
     */
    private final Map<String, Integer> mConfigIdToAppWidgetIdMap = new HashMap<>();

    public WidgetFlowController(FragmentActivity activity, WidgetHostViewDelegate delegate,
            CarAppWidgetHost appWidgetHost) {
        this(activity.getApplicationContext(), delegate, appWidgetHost,
                AppWidgetManager.getInstance(activity),
                WidgetRepository.getInstance(activity));
    }

    @VisibleForTesting
    WidgetFlowController(Context context, WidgetHostViewDelegate delegate,
            CarAppWidgetHost appWidgetHost, AppWidgetManager appWidgetManager,
            WidgetRepository widgetRepository) {
        mContext = context;
        mDelegate = delegate;
        mAppWidgetManager = appWidgetManager;
        mWidgetRepository = widgetRepository;
        mAppWidgetHost = appWidgetHost;

        mWidgetWidth = (int) context.getResources().getDimension(R.dimen.widget_width);
        mWidgetHeight = (int) context.getResources().getDimension(R.dimen.widget_height);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mAppWidgetHost.startListening();
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        mAppWidgetHost.stopListening();
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        mAppWidgetIdToInfoMap.clear();
        owner.getLifecycle().removeObserver(this);
    }

    /**
     * Synchronizes the active layouts with the provided list of widget configurations.
     * Obsolete widgets not present in the new configuration list will be removed,
     * and missing widgets will be bound and loaded.
     *
     * @param widgetConfigurations the updated list of widget configurations to display.
     */
    public void syncWidgets(List<WidgetConfiguration> widgetConfigurations) {
        if (!hasLayoutChanged(widgetConfigurations)) {
            if (DEBUG) {
                Log.d(TAG, "Sync widgets skipped; layout has not changed structurally.");
            }
            return;
        }
        removeObsoleteWidgets(widgetConfigurations);
        processWidgets(widgetConfigurations);
    }

    /**
     * Iterates over widget configurations, allocates widget IDs for new ones, and
     * initiates loading/binding logic.
     *
     * @param widgetConfigurations the list of configurations to process.
     */
    private void processWidgets(List<WidgetConfiguration> widgetConfigurations) {
        Map<ComponentName, AppWidgetProviderInfo> providerCmpToInfoMap = getInstalledProviders();

        for (WidgetConfiguration widgetConfiguration : widgetConfigurations) {
            ComponentName configProviderCmp = widgetConfiguration.provider();
            AppWidgetProviderInfo info = providerCmpToInfoMap.get(configProviderCmp);
            if (info == null) {
                Log.e(TAG, "AppWidget not found for provider component: " + configProviderCmp);
                continue;
            }

            int appWidgetId = widgetConfiguration.appWidgetId();
            boolean isNewWidget = (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID);
            if (DEBUG) {
                Log.d(TAG, "processWidgets: configId=" + widgetConfiguration.id()
                        + ", configAppWidgetId=" + appWidgetId + ", isNewWidget=" + isNewWidget);
            }
            if (isNewWidget) {
                appWidgetId = mAppWidgetHost.allocateAppWidgetId();
                if (DEBUG) {
                    Log.d(TAG, "processWidgets: Allocated new widgetId=" + appWidgetId);
                }
            }

            mConfigIdToAppWidgetIdMap.put(widgetConfiguration.id(), appWidgetId);

            if (isNewWidget || !mAppWidgetIdToInfoMap.containsKey(appWidgetId)) {
                mAppWidgetIdToInfoMap.put(appWidgetId, info);
                setupNewWidget(appWidgetId, info, widgetConfiguration.id());
            }
        }
    }

    /**
     * Attempts to load or bind a widget. If the widget is already bound, it proceeds directly to
     * layout rendering. If binding permission is missing, it triggers the binder flow.
     *
     * @param appWidgetId the system-allocated widget ID.
     * @param info        metadata of the widget provider.
     * @param widgetConfigId    the configuration ID associated with the widget.
     */
    private void setupNewWidget(int appWidgetId, AppWidgetProviderInfo info,
            String widgetConfigId) {
        AppWidgetProviderInfo boundInfo = mAppWidgetManager.getAppWidgetInfo(appWidgetId);
        boolean isAlreadyBound = boundInfo != null && boundInfo.provider.equals(info.provider);

        if (!isAlreadyBound) {
            boolean isBound = mAppWidgetManager.bindAppWidgetIdIfAllowed(
                    appWidgetId, info.provider);
            if (!isBound) {
                if (DEBUG) {
                    Log.d(TAG, "Widget bind not allowed; dropping request for ID: "
                            + appWidgetId);
                }
                // TODO: b/526671289 - Add support for binding widgets in follow-up CLs.
                return;
            }
        }

        if (info.configure != null) {
            if (DEBUG) {
                Log.d(TAG, "Widget requires configuration; dropping request for ID: "
                        + appWidgetId);
            }
            // TODO: b/526671289 - Add support for configuring widgets in follow-up CLs.
            return;
        }

        mWidgetRepository.updateWidgetId(widgetConfigId, appWidgetId);
        inflateAndRenderHostView(appWidgetId, info);
    }

    /**
     * Inflates the host view for the widget, binds context layout dimensions, and
     * registers it with the view delegate.
     *
     * @param appWidgetId the system-allocated widget ID.
     * @param info        metadata of the widget provider.
     */
    private void inflateAndRenderHostView(int appWidgetId, AppWidgetProviderInfo info) {
        int index = mDelegate.removeWidgetView(view ->
                view instanceof CarAppWidgetHostView
                        && ((CarAppWidgetHostView) view).getAppWidgetId() == appWidgetId
        );

        CarAppWidgetHostView hostView = (CarAppWidgetHostView) mAppWidgetHost.createView(
                mContext, appWidgetId, info);
        if (hostView == null) {
            if (DEBUG) {
                Log.e(TAG, "AppWidgetHostView is null; with ID: " + appWidgetId
                        + " from provider: " + info.provider);
            }
            return;
        }
        hostView.bind(info, mWidgetWidth, mWidgetHeight);
        mDelegate.addWidgetView(appWidgetId, hostView, index);
        if (DEBUG) {
            Log.d(TAG, "Added widget with ID: " + appWidgetId + " from provider: " + info.provider
                    + " at index: " + index);
        }
    }

    /**
     * Compares the current active widgets in host views with the list of requested configuration,
     * and deletes any widgets that are no longer requested.
     *
     * @param activeConfigs the list of widget configurations that are active.
     */
    private void removeObsoleteWidgets(List<WidgetConfiguration> activeConfigs) {
        Set<String> activeConfigIds = activeConfigs.stream()
                .map(WidgetConfiguration::id)
                .collect(Collectors.toSet());
        mConfigIdToAppWidgetIdMap.keySet().retainAll(activeConfigIds);

        Set<Integer> activeAppWidgetIds = activeConfigs.stream()
                .map(WidgetConfiguration::appWidgetId)
                .filter(id -> id != AppWidgetManager.INVALID_APPWIDGET_ID)
                .collect(Collectors.toSet());
        Set<Integer> appWidgetIdsToRemove = mAppWidgetIdToInfoMap.keySet().stream()
                .filter(appWidgetId -> !activeAppWidgetIds.contains(appWidgetId))
                .collect(Collectors.toSet());
        for (int appWidgetId : appWidgetIdsToRemove) {
            mAppWidgetHost.deleteAppWidgetId(appWidgetId);
            mAppWidgetIdToInfoMap.remove(appWidgetId);
            mDelegate.removeWidgetView(view ->
                    view instanceof CarAppWidgetHostView
                            && ((CarAppWidgetHostView) view).getAppWidgetId() == appWidgetId);
        }
    }

    private Map<ComponentName, AppWidgetProviderInfo> getInstalledProviders() {
        List<AppWidgetProviderInfo> installedProviders = mAppWidgetManager.getInstalledProviders();
        Map<ComponentName, AppWidgetProviderInfo> providerCmpToInfoMap = new HashMap<>();
        for (AppWidgetProviderInfo provider : installedProviders) {
            providerCmpToInfoMap.put(provider.provider, provider);
        }
        return providerCmpToInfoMap;
    }

    private boolean hasLayoutChanged(List<WidgetConfiguration> newConfigs) {
        if (newConfigs.size() != mConfigIdToAppWidgetIdMap.size()) {
            return true;
        }
        for (WidgetConfiguration config : newConfigs) {
            Integer activeAppWidgetId = mConfigIdToAppWidgetIdMap.get(config.id());
            if (activeAppWidgetId == null) {
                return true;
            }
            int incomingAppWidgetId = config.appWidgetId();
            if (incomingAppWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                    && incomingAppWidgetId != activeAppWidgetId) {
                return true;
            }
        }
        return false;
    }
}
