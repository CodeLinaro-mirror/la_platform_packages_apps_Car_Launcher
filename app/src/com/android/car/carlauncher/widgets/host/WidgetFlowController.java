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

import java.util.ArrayList;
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
    private final WidgetHostAdapter mAdapter;
    private final CarAppWidgetHost mAppWidgetHost;
    private final AppWidgetManager mAppWidgetManager;
    private final WidgetRepository mWidgetRepository;

    private final int mWidgetWidth;
    private final int mWidgetHeight;

    /**
     * Cache of active WidgetItems mapped by their configuration ID.
     */
    private final Map<String, WidgetItem> mActiveWidgets = new HashMap<>();
    private final WidgetItem mMediaCardItem = WidgetItem.createMediaCard();

    public WidgetFlowController(FragmentActivity activity, WidgetHostAdapter adapter,
            CarAppWidgetHost appWidgetHost) {
        this(activity, adapter, appWidgetHost,
                AppWidgetManager.getInstance(activity),
                WidgetRepository.getInstance(activity));
    }

    @VisibleForTesting
    WidgetFlowController(Context context, WidgetHostAdapter adapter,
            CarAppWidgetHost appWidgetHost, AppWidgetManager appWidgetManager,
            WidgetRepository widgetRepository) {
        mContext = context;
        mAdapter = adapter;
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
        mActiveWidgets.clear();
        owner.getLifecycle().removeObserver(this);
    }

    /**
     * Synchronizes the active layouts with the provided list of widget configurations.
     * Obsolete widgets not present in the new configuration list will be removed,
     * and missing widgets will be bound and loaded.
     *
     * @param newConfigs the updated list of widget configurations to display.
     */
    public void syncWidgets(List<WidgetConfiguration> newConfigs) {
        removeObsoleteWidgets(newConfigs);
        processAndAllocateNewWidgets(newConfigs);
        publishOrderedItems(newConfigs);
    }

    /**
     * Identifies and removes active widgets that are no longer requested.
     */
    private void removeObsoleteWidgets(List<WidgetConfiguration> newConfigs) {
        Set<String> newConfigIds = newConfigs.stream()
                .map(WidgetConfiguration::id)
                .collect(Collectors.toSet());

        Set<String> obsoleteConfigIds = mActiveWidgets.keySet().stream()
                .filter(id -> !newConfigIds.contains(id))
                .collect(Collectors.toSet());

        for (String configId : obsoleteConfigIds) {
            WidgetItem item = mActiveWidgets.remove(configId);
            if (item != null && item.type() == WidgetItem.Type.WIDGET) {
                mAppWidgetHost.deleteAppWidgetId(item.widgetId());
            }
        }
    }

    /**
     * Processes new configurations, allocating and binding system resources for any new widgets.
     */
    private void processAndAllocateNewWidgets(List<WidgetConfiguration> newConfigs) {
        Map<ComponentName, AppWidgetProviderInfo> providerCmpToInfoMap = getInstalledProviders();

        for (WidgetConfiguration config : newConfigs) {
            if (mActiveWidgets.containsKey(config.id())) {
                continue;
            }
            ComponentName providerCmp = config.provider();
            AppWidgetProviderInfo info = providerCmpToInfoMap.get(providerCmp);
            if (info == null) {
                Log.e(TAG, "AppWidget not found for provider component: " + providerCmp);
                continue;
            }

            int appWidgetId = config.appWidgetId();
            boolean isNewWidget = (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID);
            if (isNewWidget) {
                appWidgetId = mAppWidgetHost.allocateAppWidgetId();
            }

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
                    continue;
                }
            }

            if (info.configure != null) {
                if (DEBUG) {
                    Log.d(TAG, "Widget requires configuration; dropping request for ID: "
                            + appWidgetId);
                }
                continue;
            }

            if (isNewWidget) {
                mWidgetRepository.updateWidgetId(config.id(), appWidgetId);
            }

            CarAppWidgetHostView hostView = (CarAppWidgetHostView) mAppWidgetHost.createView(
                    mContext, appWidgetId, info);
            if (hostView != null) {
                hostView.bind(info, mWidgetWidth, mWidgetHeight);
                mActiveWidgets.put(config.id(), WidgetItem.createWidget(appWidgetId, hostView));
            }
        }
    }

    /**
     * Builds a unified, ordered list of active WidgetItems and publishes it to the adapter.
     */
    private void publishOrderedItems(List<WidgetConfiguration> newConfigs) {
        List<WidgetItem> newList = new ArrayList<>();
        newList.add(mMediaCardItem);
        for (WidgetConfiguration config : newConfigs) {
            WidgetItem item = mActiveWidgets.get(config.id());
            if (item != null) {
                newList.add(item);
            }
        }

        mAdapter.setItems(newList);
    }

    private Map<ComponentName, AppWidgetProviderInfo> getInstalledProviders() {
        List<AppWidgetProviderInfo> installedProviders = mAppWidgetManager.getInstalledProviders();
        Map<ComponentName, AppWidgetProviderInfo> providerCmpToInfoMap = new HashMap<>();
        for (AppWidgetProviderInfo provider : installedProviders) {
            providerCmpToInfoMap.put(provider.provider, provider);
        }
        return providerCmpToInfoMap;
    }
}
