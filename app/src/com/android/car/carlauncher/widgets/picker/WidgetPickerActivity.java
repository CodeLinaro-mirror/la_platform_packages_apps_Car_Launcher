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

package com.android.car.carlauncher.widgets.picker;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Activity displaying a list of available widgets and their previews.
 *
 * TODO: b/515446214 - Migrate this class to Kotlin.
 * TODO: b/515468903 - Define llmwidget action and handle llm widget filtering.
 */
public class WidgetPickerActivity extends AppCompatActivity {
    private static final String TAG = "Widgets.WPActivity";
    private final Executor mBackgroundExecutor = Executors.newSingleThreadExecutor();


    private AppWidgetManager mAppWidgetManager;
    private PackageManager mPackageManager;
    // RecyclerView that shows the list of filters for widgets
    private RecyclerView mFilterRecyclerView;
    // RecyclerView that shows the list of widgets for the selected filter
    private RecyclerView mWidgetsRecyclerView;
    private Button mCreateButton;
    private WidgetFilterAdapter mWidgetFilterAdapter;
    private WidgetPreviewAdapter mWidgetPreviewAdapter;
    private final List<WidgetFilterItem> mWidgetFilterItems = new ArrayList<>();
    // Map to store widgets grouped by package name
    private final Map<String, List<AppWidgetProviderInfo>> mWidgetMap = new HashMap<>();

    private final BroadcastReceiver mPackageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isDebugLoggable()) {
                Log.d(TAG, "onReceive: Package change detected, reloading widgets");
            }
            // TODO: b/514771674 - update the existing list instead of reloading
            loadWidgetProviders();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Flags.widgets()) {
            finish();
            return;
        }
        setContentView(R.layout.widget_picker_activity);

        mFilterRecyclerView = findViewById(R.id.widget_category_list);
        mWidgetsRecyclerView = findViewById(R.id.widget_preview_list);
        mCreateButton = findViewById(R.id.create_button);

        mCreateButton.setOnClickListener(v -> {
            // TODO: b/514413791 - Implement widget creation
        });

        mWidgetPreviewAdapter = new WidgetPreviewAdapter();
        mWidgetsRecyclerView.setAdapter(mWidgetPreviewAdapter);

        mWidgetFilterAdapter = new WidgetFilterAdapter(
                widgetFilterItem -> updateWidgetPreviews(widgetFilterItem));
        mFilterRecyclerView.setAdapter(mWidgetFilterAdapter);

        mAppWidgetManager = AppWidgetManager.getInstance(this);
        mPackageManager = getPackageManager();
        loadWidgetProviders();
        setupPackageReceiver();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(mPackageReceiver);
        if (mBackgroundExecutor instanceof ExecutorService) {
            ((ExecutorService) mBackgroundExecutor).shutdown();
        }
    }

    private void setupPackageReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(mPackageReceiver, filter, Context.RECEIVER_EXPORTED);
    }

    private void loadWidgetProviders() {
        // Load installed AppWidget providers asynchronously in background thread to prevent ANRs
        mBackgroundExecutor.execute(() -> {
            if (isDebugLoggable()) {
                Log.d(TAG, "Started background thread widgets load");
            }
            List<AppWidgetProviderInfo> providers = new ArrayList<>();
            try {
                providers.addAll(mAppWidgetManager.getInstalledProviders());
            } catch (Exception e) {
                Log.e(TAG, "Error calling getInstalledProviders", e);
            }

            // Local copies to avoid thread safety issues
            Map<String, List<AppWidgetProviderInfo>> widgetMap = new HashMap<>();
            List<WidgetFilterItem> widgetFilterItems = new ArrayList<>();

            for (AppWidgetProviderInfo provider : providers) {
                if (provider.provider == null) {
                    continue;
                }
                String pkg = provider.provider.getPackageName();
                if (!widgetMap.containsKey(pkg)) {
                    widgetMap.put(pkg, new ArrayList<>());
                }
                widgetMap.get(pkg).add(provider);
            }

            // Load application labels and icons
            for (String pkg : widgetMap.keySet()) {
                try {
                    ApplicationInfo appInfo = mPackageManager.getApplicationInfo(pkg, 0);
                    String label = mPackageManager.getApplicationLabel(appInfo).toString();
                    Drawable icon = mPackageManager.getApplicationIcon(appInfo);
                    widgetFilterItems.add(new WidgetFilterItem(label, icon, pkg));
                } catch (PackageManager.NameNotFoundException e) {
                    Log.w(TAG, "Failed to load app assets for key: " + pkg, e);
                    Drawable defaultIcon = mPackageManager.getDefaultActivityIcon();
                    widgetFilterItems.add(new WidgetFilterItem(pkg, defaultIcon, pkg));
                }
            }

            widgetFilterItems.sort((f1, f2) -> f1.getLabel().compareToIgnoreCase(f2.getLabel()));

            // Push loaded items to adapter on the main thread
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) {
                    if (isDebugLoggable()) {
                        Log.d(TAG, "Activity is destroyed or finishing, skipping widget load");
                    }
                    return;
                }
                mWidgetMap.clear();
                mWidgetMap.putAll(widgetMap);
                mWidgetFilterItems.clear();
                mWidgetFilterItems.addAll(widgetFilterItems);

                mWidgetFilterAdapter.setupFilterItems(mWidgetFilterItems);
                if (mWidgetFilterItems.isEmpty()) {
                    mWidgetPreviewAdapter.setupNewPreviews(new ArrayList<>());
                }
                if (isDebugLoggable()) {
                    Log.d(TAG, "Successfully loaded " + mWidgetFilterItems.size()
                            + " providers asynchronously");
                }
            });
        });
    }

    private void updateWidgetPreviews(@NonNull WidgetFilterItem widgetFilterItem) {
        mWidgetPreviewAdapter.setupNewPreviews(
                getNewPreviews(mWidgetMap.get(widgetFilterItem.getPackageName())));
    }

    private ArrayList<WidgetPreviewItem> getNewPreviews(
            List<AppWidgetProviderInfo> widgetProviders) {
        if (widgetProviders == null || widgetProviders.isEmpty()) {
            return new ArrayList<>();
        }

        return widgetProviders.stream()
                .filter(widgetProvider -> widgetProvider.provider != null)
                .map(widgetProvider -> {
                    // TODO: b/514463818 - load label on background thread
                    String label = widgetProvider.loadLabel(getPackageManager());
                    int layoutId = (widgetProvider.previewLayout != 0)
                            ? widgetProvider.previewLayout : widgetProvider.initialLayout;
                    return new WidgetPreviewItem(label, layoutId, widgetProvider.previewImage,
                            widgetProvider.provider.getPackageName());
                }).collect(Collectors.toCollection(ArrayList::new));
    }



    private static boolean isDebugLoggable() {
        return Log.isLoggable(TAG, Log.DEBUG);
    }
}
