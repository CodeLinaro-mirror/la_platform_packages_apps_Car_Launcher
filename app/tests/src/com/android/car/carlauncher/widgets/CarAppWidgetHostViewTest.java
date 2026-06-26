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

package com.android.car.carlauncher.widgets;

import static com.android.dx.mockito.inline.extended.ExtendedMockito.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.car.widget.remotecompose.CarRemoteComposeApplier;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RemoteViews;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Tests for {@link CarAppWidgetHostView} to verify LayoutParams handling.
 */
@RunWith(AndroidJUnit4.class)
public class CarAppWidgetHostViewTest extends AbstractExtendedMockitoTestCase {
    private static final int WIDGET_SIZE = 100;

    private Context mContext;
    private CarAppWidgetHostView mCarAppWidgetHostView;

    @Override
    protected void onSessionBuilder(CustomMockitoSessionBuilder session) {
        session.spyStatic(CarRemoteComposeApplier.class);
    }

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mCarAppWidgetHostView = new CarAppWidgetHostView(mContext);
    }

    @Test
    public void testUpdateAppWidget_withNullLayoutParams_setsExpectedParams() {
        assertNull(mCarAppWidgetHostView.getLayoutParams());
        bindWidget(/* width= */ WIDGET_SIZE, /* height= */ WIDGET_SIZE);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
        verifyLayoutParams(flp, /* width= */ WIDGET_SIZE, /* height= */ WIDGET_SIZE);
    }

    @Test
    public void testUpdateAppWidget_withExistingLayoutParams_setsExpectedParams() {
        FrameLayout.LayoutParams existingLp = new FrameLayout.LayoutParams(10, 10);
        mCarAppWidgetHostView.setLayoutParams(existingLp);
        bindWidget(/* width= */ WIDGET_SIZE, /* height= */ WIDGET_SIZE);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp,
                /* width= */ WIDGET_SIZE, /* height= */ WIDGET_SIZE);
    }

    @Test
    public void testUpdateAppWidget_callsRemoteComposeApplier() {
        bindWidget(/* width= */ WIDGET_SIZE, /* height= */ WIDGET_SIZE);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        verify(() -> CarRemoteComposeApplier.applyCarRemoteComposePlayer(
                eq(mockRemoteViews), eq("com.example.widget")));
    }

    private void bindWidget(int width, int height) {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = new ComponentName("com.example.widget", "com.example.widget.Provider");
        info.providerInfo = new ActivityInfo();
        info.providerInfo.applicationInfo = new ApplicationInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(info, width, height);
    }

    private RemoteViews createMockRemoteViews() {
        RemoteViews mockRemoteViews = mock(RemoteViews.class);
        View dummyView = new View(mContext);
        when(mockRemoteViews.apply(any(Context.class), any(ViewGroup.class))).thenReturn(dummyView);
        return mockRemoteViews;
    }

    private void verifyLayoutParams(FrameLayout.LayoutParams lp, int width, int height) {
        float scaleFactor = mContext.getResources().getFloat(R.dimen.widget_scale_factor);
        int expectedWidth = Math.round(width / scaleFactor);
        int expectedHeight = Math.round(height / scaleFactor);

        assertEquals(expectedWidth, lp.width);
        assertEquals(expectedHeight, lp.height);
        assertEquals(Gravity.CENTER, lp.gravity);
    }
}
