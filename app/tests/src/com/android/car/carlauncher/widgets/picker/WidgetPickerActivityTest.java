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

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.platform.test.annotations.RequiresFlagsEnabled;
import android.platform.test.flag.junit.CheckFlagsRule;
import android.platform.test.flag.junit.DeviceFlagsValueProvider;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;

import com.google.common.util.concurrent.MoreExecutors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;

import java.util.Arrays;
import java.util.concurrent.Executors;

@RunWith(AndroidJUnit4.class)
public class WidgetPickerActivityTest extends AbstractExtendedMockitoTestCase {
    @Rule
    public final CheckFlagsRule mCheckFlagsRule =
            DeviceFlagsValueProvider.createCheckFlagsRule();

    @Mock
    private AppWidgetManager mAppWidgetManager;

    @Override
    protected void onSessionBuilder(CustomMockitoSessionBuilder session) {
        session.spyStatic(AppWidgetManager.class);
        session.spyStatic(Executors.class);
    }

    @Before
    public void setUp() throws Exception {
        doReturn(mAppWidgetManager)
                .when(() -> AppWidgetManager.getInstance(any()));
        doReturn(MoreExecutors.newDirectExecutorService())
                .when(() -> Executors.newSingleThreadExecutor());
    }

    @Test
    @RequiresFlagsEnabled(Flags.FLAG_WIDGETS)
    public void testLoadWidgetProviders() throws Exception {
        AppWidgetProviderInfo info1 = new AppWidgetProviderInfo();
        info1.provider = new ComponentName("com.pkg1", "com.pkg1.Provider");
        info1.providerInfo = new ActivityInfo();
        info1.providerInfo.applicationInfo = new ApplicationInfo();
        when(mAppWidgetManager.getInstalledProviders()).thenReturn(Arrays.asList(info1));

        try (ActivityScenario<WidgetPickerActivity> scenario =
                     ActivityScenario.launch(WidgetPickerActivity.class)) {

            scenario.onActivity(activity -> {
                RecyclerView filterRecyclerView = activity.findViewById(R.id.widget_category_list);
                RecyclerView.Adapter adapter = filterRecyclerView.getAdapter();
                assertThat(adapter).isNotNull();
                assertThat(adapter.getItemCount()).isEqualTo(1);
            });
        }
    }
}
