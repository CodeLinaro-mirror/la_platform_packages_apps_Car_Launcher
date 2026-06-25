/*
 * Copyright (C) 2025 The Android Open Source Project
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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.ControlBarDebugUtils;
import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.host.WidgetFlowController;
import com.android.car.carlauncher.widgets.host.WidgetHostViewDelegate;
import com.android.car.carlauncher.widgets.host.WidgetHostViewModel;

import java.util.function.Predicate;

/**
 * Launcher activity that shows the control bar fragment & a list of app widgets.
 * Implements WidgetHostViewDelegate to handle UI layout and presentation.
 */
public class WidgetHostActivity extends AppCompatActivity implements WidgetHostViewDelegate {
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

    private WidgetHostViewModel mViewModel;
    private HomeCardManager mHomeCardManager;
    private WidgetFlowController mWidgetFlowController;
    private CarAppWidgetHost mCarAppWidgetHost;

    private LinearLayout mWidgetContainer;
    private ViewGroup mHomeCardContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Flags.flexibleControlBar()) {
            ControlBarDebugUtils.enableDebugActivityIfDebuggable(this);
        }

        getTheme().applyStyle(R.style.CarLauncherActivityThemeOverlay, true);
        setContentView(R.layout.widget_host_activity);

        mWidgetContainer = findViewById(R.id.widget_container);
        mHomeCardContainer = findViewById(R.id.home_card_container);

        mHomeCardManager = new HomeCardManager();
        mHomeCardManager.initialize(this, mHomeCardContainer);

        if (Flags.widgets()) {
            mCarAppWidgetHost = new CarAppWidgetHost(this, getResources().getInteger(
                    R.integer.config_appwidget_host_id));
            mWidgetFlowController = new WidgetFlowController(this, this, mCarAppWidgetHost);
            getLifecycle().addObserver(mWidgetFlowController);

            mViewModel = new ViewModelProvider(this).get(WidgetHostViewModel.class);
            mViewModel.getActiveWidgets().observe(this, widgets -> {
                if (widgets != null) {
                    mWidgetFlowController.syncWidgets(widgets);
                }
            });

            mHomeCardContainer.getViewTreeObserver().addOnGlobalLayoutListener(
                    new ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            mHomeCardContainer.getViewTreeObserver()
                                    .removeOnGlobalLayoutListener(this);
                            if (DEBUG) {
                                Log.d(TAG, "Layout complete, updating ViewModel");
                            }
                            mViewModel.setLayoutComplete(true);
                        }
                    });
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerReceiver(mConfigurationChangeReceiver,
                new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED));
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(mConfigurationChangeReceiver);
    }

    @Override
    public void addWidgetView(int widgetId, View hostView, int index) {
        FrameLayout container = (FrameLayout) LayoutInflater.from(this).inflate(
                R.layout.widget_container_item, mWidgetContainer, false);
        mWidgetContainer.addView(container, index);
        container.addView(hostView);
    }

    @Override
    public int removeWidgetView(Predicate<View> shouldRemove) {
        for (int i = 0; i < mWidgetContainer.getChildCount(); i++) {
            View child = mWidgetContainer.getChildAt(i);
            if (!(child instanceof FrameLayout)) {
                continue;
            }
            FrameLayout container = (FrameLayout) child;
            if (container.getChildCount() <= 0) {
                continue;
            }
            if (shouldRemove.test(container.getChildAt(0))) {
                mWidgetContainer.removeViewAt(i);
                return i;
            }
        }
        return -1;
    }
}
