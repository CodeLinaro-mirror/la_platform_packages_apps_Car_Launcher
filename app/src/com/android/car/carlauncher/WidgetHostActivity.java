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

package com.android.car.carlauncher;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.util.Log;
import android.view.ViewTreeObserver;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.ControlBarDebugUtils;
import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.RequestPinFlowHandler;
import com.android.car.carlauncher.widgets.host.WidgetFlowController;
import com.android.car.carlauncher.widgets.host.WidgetHostAdapter;
import com.android.car.carlauncher.widgets.host.WidgetHostViewModel;
import com.android.car.carlauncher.widgets.host.WidgetItem;

import java.util.List;

/**
 * Launcher activity that shows the control bar fragment & a list of app widgets.
 */
public class WidgetHostActivity extends AppCompatActivity {
    private static final String TAG = "WidgetHostActivity";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final BroadcastReceiver mConfigurationChangeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_CONFIGURATION_CHANGED.equals(intent.getAction())) {
                if (DEBUG) {
                    Log.d(TAG, "Configuration changed, recreating activity");
                }
                recreate();
            }
        }
    };

    private RecyclerView mRecyclerView;
    private WidgetHostAdapter mAdapter;
    private CarAppWidgetHost mCarAppWidgetHost;
    private WidgetFlowController mWidgetFlowController;
    private WidgetHostViewModel mViewModel;
    private HomeCardManager mHomeCardManager;
    private RequestPinFlowHandler mRequestPinFlowHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Flags.flexibleControlBar()) {
            ControlBarDebugUtils.enableDebugActivityIfDebuggable(this);
        }

        getTheme().applyStyle(R.style.CarLauncherActivityThemeOverlay, true);
        setContentView(R.layout.widget_host_activity);

        // Initialize Home Cards Manager
        mHomeCardManager = createHomeCardManager();

        // Initialize UI elements and RecyclerView
        mRecyclerView = findViewById(R.id.widget_recycler_view);
        mAdapter = new WidgetHostAdapter(this, mHomeCardManager);
        mRecyclerView.setAdapter(mAdapter);

        if (Flags.widgets()) {
            mCarAppWidgetHost = new CarAppWidgetHost(this, getResources().getInteger(
                    R.integer.config_appwidget_host_id));
            mWidgetFlowController = createWidgetFlowController();
            mAdapter.setInteractionListener(mWidgetFlowController);

            mViewModel = acquireViewModel();
            mViewModel.getActiveWidgets().observe(this, widgets -> {
                if (widgets != null) {
                    mWidgetFlowController.syncWidgets(widgets);
                }
            });

            mRecyclerView.getViewTreeObserver().addOnGlobalLayoutListener(
                    new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            mRecyclerView.getViewTreeObserver()
                                    .removeOnGlobalLayoutListener(this);
                            if (DEBUG) {
                                Log.d(TAG, "Layout complete, updating ViewModel");
                            }
                            mViewModel.setLayoutComplete(true);
                        }
                    });

            mRequestPinFlowHandler = createRequestPinFlowHandler();
        } else {
            mAdapter.setItems(List.of(new WidgetItem.MediaCardItem()));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerReceiver(mConfigurationChangeReceiver,
                new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED));
        if (mRequestPinFlowHandler != null) {
            mRequestPinFlowHandler.register();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(mConfigurationChangeReceiver);
        if (mRequestPinFlowHandler != null) {
            mRequestPinFlowHandler.unregister();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RequestPinFlowHandler.REQUEST_CONFIGURE) {
            if (mRequestPinFlowHandler != null) {
                int widgetId = data != null
                        ? data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                                AppWidgetManager.INVALID_APPWIDGET_ID)
                        : AppWidgetManager.INVALID_APPWIDGET_ID;
                if (resultCode == RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    mRequestPinFlowHandler.onWidgetConfigured(widgetId);
                } else {
                    if (resultCode == RESULT_OK) {
                        Log.e(TAG, "Invalid widget ID returned from configure");
                    }
                    mRequestPinFlowHandler.onWidgetConfigFailed(widgetId);
                }
            }
        }
    }

    @VisibleForTesting
    WidgetFlowController createWidgetFlowController() {
        return new WidgetFlowController(this, mAdapter, mCarAppWidgetHost);
    }

    @VisibleForTesting
    RequestPinFlowHandler createRequestPinFlowHandler() {
        return new RequestPinFlowHandler(this,
                AppWidgetManager.getInstance(this), mCarAppWidgetHost);
    }

    @VisibleForTesting
    WidgetHostViewModel acquireViewModel() {
        return new ViewModelProvider(this).get(WidgetHostViewModel.class);
    }

    @VisibleForTesting
    HomeCardManager createHomeCardManager() {
        return new HomeCardManager(this);
    }
}
