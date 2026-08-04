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

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;
import static com.android.dx.mockito.inline.extended.ExtendedMockito.verify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.car.widget.remotecompose.CarRemoteComposeApplier;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.view.Gravity;
import android.view.LayoutInflater;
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
 * Tests for {@link CarAppWidgetHostView} to verify LayoutParams handling
 * and dimension calculations.
 */
@RunWith(AndroidJUnit4.class)
public class CarAppWidgetHostViewTest extends AbstractExtendedMockitoTestCase {

    private Context mContext;
    private CarAppWidgetHostView mCarAppWidgetHostView;

    @Override
    protected void onSessionBuilder(CustomMockitoSessionBuilder session) {
        session.spyStatic(CarRemoteComposeApplier.class);
        session.spyStatic(WidgetSizingCalculator.class);
    }

    @Before
    public void setUp() {
        mContext = spy(ApplicationProvider.getApplicationContext());
        doReturn(mContext).when(mContext).createWindowContext(anyInt(), any());
        doReturn(mContext).when(mContext).createDisplayContext(any());
        mCarAppWidgetHostView = new CarAppWidgetHostView(mContext);
    }

    @Test
    public void testUpdateAppWidget_withNullLayoutParams_setsExpectedParams() {
        assertNull(mCarAppWidgetHostView.getLayoutParams());
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, defaultWidth, defaultHeight);
    }

    @Test
    public void testUpdateAppWidget_withExistingLayoutParams_setsExpectedParams() {
        FrameLayout.LayoutParams existingLp = new FrameLayout.LayoutParams(10, 10);
        mCarAppWidgetHostView.setLayoutParams(existingLp);
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, defaultWidth, defaultHeight);
    }

    @Test
    public void testUpdateAppWidget_callsRemoteComposeApplier() {
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        verify(() -> CarRemoteComposeApplier.createContext(
                any(Context.class), eq("com.example.widget")));
    }

    @Test
    public void testBind_horizontal_maxConstraintsEnforced() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;

        AppWidgetProviderInfo info = createProviderInfo();
        info.maxResizeWidth = 80;
        info.maxResizeHeight = 60;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, /* width= */ 80, /* height= */ 60);
    }

    @Test
    public void testBind_horizontal_minWidthEnforced() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        int maxSystemWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.max_widget_width);
        int targetMinWidth = defaultWidth + (maxSystemWidth - defaultWidth) / 2;

        AppWidgetProviderInfo info = createProviderInfo();
        info.minWidth = targetMinWidth;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, /* width= */ targetMinWidth,
                /* height= */ defaultHeight);
    }

    @Test
    public void testBind_vertical_minHeightEnforced() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        int maxSystemHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.max_widget_height);
        int targetMinHeight = defaultHeight + (maxSystemHeight - defaultHeight) / 2;

        AppWidgetProviderInfo info = createProviderInfo();
        info.minHeight = targetMinHeight;

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, /* width= */ defaultWidth,
                /* height= */ targetMinHeight);
    }

    @Test
    public void testBind_horizontal_minWidthExceedsMaxSystemWidth_cappedAtMaxSystemWidth() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);

        AppWidgetProviderInfo info = createProviderInfo();
        info.minWidth = 2000; // Exceeds maxSystemWidth

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        int maxSystemWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.max_widget_width);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, /* width= */ maxSystemWidth,
                /* height= */ defaultHeight);
    }

    @Test
    public void testBind_vertical_minHeightExceedsMaxSystemHeight_cappedAtMaxSystemHeight() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);

        AppWidgetProviderInfo info = createProviderInfo();
        info.minHeight = 2000; // Exceeds maxSystemHeight

        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* width= */ 0, /* height= */ 0);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        int maxSystemHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.max_widget_height);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, /* width= */ defaultWidth,
                /* height= */ maxSystemHeight);
    }

    @Test
    public void testBind_containerDimensionsOverrideCrossAxis() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);

        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(/* containerWidth= */ 500, /* containerHeight= */ 250);
        mCarAppWidgetHostView.updateAppWidget(createMockRemoteViews());

        ViewGroup.LayoutParams lp = mCarAppWidgetHostView.getLayoutParams();
        assertNotNull(lp);
        verifyLayoutParams((FrameLayout.LayoutParams) lp, /* width= */ defaultWidth,
                /* height= */ 250);
    }

    @Test
    public void testBind_setsWidgetWidthAndHeightGetters() {
        mContext.getResources().getConfiguration().orientation =
                android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);

        bindWidget(/* width= */ 0, /* height= */ 0);

        assertEquals(defaultWidth, mCarAppWidgetHostView.getWidgetWidth());
        assertEquals(defaultHeight, mCarAppWidgetHostView.getWidgetHeight());
    }

    @Test
    public void testHasCalculatedDimensions_initialState_returnsFalse() {
        assertFalse(mCarAppWidgetHostView.hasCalculatedDimensions());
    }

    @Test
    public void testHasCalculatedDimensions_validDimensions_returnsTrue() {
        bindWidget(/* width= */ 0, /* height= */ 0);
        assertTrue(mCarAppWidgetHostView.hasCalculatedDimensions());
    }

    @Test
    public void testHasCalculatedDimensions_widthZero_returnsFalse() {
        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        WidgetSizingCalculator.WidgetDimensions mockDims =
                new WidgetSizingCalculator.WidgetDimensions(0, 100, 0, 100);
        doReturn(mockDims).when(() ->
                WidgetSizingCalculator.calculateHostDimensions(any(), any(), anyInt(), anyInt()));

        mCarAppWidgetHostView.bind(0, 0);

        assertFalse(mCarAppWidgetHostView.hasCalculatedDimensions());
    }

    @Test
    public void testHasCalculatedDimensions_heightZero_returnsFalse() {
        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        WidgetSizingCalculator.WidgetDimensions mockDims =
                new WidgetSizingCalculator.WidgetDimensions(100, 0, 100, 0);
        doReturn(mockDims).when(() ->
                WidgetSizingCalculator.calculateHostDimensions(any(), any(), anyInt(), anyInt()));

        mCarAppWidgetHostView.bind(0, 0);

        assertFalse(mCarAppWidgetHostView.hasCalculatedDimensions());
    }

    @Test
    public void testHasCalculatedDimensions_negativeDimensions_returnsFalse() {
        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        WidgetSizingCalculator.WidgetDimensions mockDims =
                new WidgetSizingCalculator.WidgetDimensions(-10, -10, -10, -10);
        doReturn(mockDims).when(() ->
                WidgetSizingCalculator.calculateHostDimensions(any(), any(), anyInt(), anyInt()));

        mCarAppWidgetHostView.bind(0, 0);

        assertFalse(mCarAppWidgetHostView.hasCalculatedDimensions());
    }

    @Test
    public void testReinflateRemoteViews_preservesCalculatedDimensions() {
        bindWidget(/* width= */ 0, /* height= */ 0);
        assertTrue(mCarAppWidgetHostView.hasCalculatedDimensions());

        mCarAppWidgetHostView.reinflateRemoteViews();

        assertTrue(mCarAppWidgetHostView.hasCalculatedDimensions());
    }

    private AppWidgetProviderInfo createProviderInfo() {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = new ComponentName("com.example.widget", "com.example.widget.Provider");
        info.providerInfo = new ActivityInfo();
        info.providerInfo.applicationInfo = new ApplicationInfo();
        return info;
    }

    private void bindWidget(int width, int height) {
        AppWidgetProviderInfo info = createProviderInfo();
        mCarAppWidgetHostView.setAppWidget(1, info);
        mCarAppWidgetHostView.bind(width, height);
    }

    @Test
    public void testUpdateAppWidget_usesWrappedContextForRemoteCompose() {
        bindWidget(/* width= */ 0, /* height= */ 0);
        RemoteViews mockRemoteViews = createMockRemoteViews();

        mCarAppWidgetHostView.updateAppWidget(mockRemoteViews);

        org.mockito.ArgumentCaptor<Context> contextCaptor =
                org.mockito.ArgumentCaptor.forClass(Context.class);
        verify(() -> CarRemoteComposeApplier.createContext(
                contextCaptor.capture(), eq("com.example.widget")));

        Context capturedContext = contextCaptor.getValue();
        assertNotNull(capturedContext);

        assertTrue(capturedContext instanceof ContextWrapper);

        Context baseContext = ((ContextWrapper) capturedContext).getBaseContext();
        assertTrue(baseContext instanceof android.view.ContextThemeWrapper);

        LayoutInflater inflater = capturedContext.getSystemService(LayoutInflater.class);
        assertNotNull(inflater);
        assertEquals(capturedContext, inflater.getContext());
    }

    private RemoteViews createMockRemoteViews() {
        RemoteViews mockRemoteViews = mock(RemoteViews.class);
        View dummyView = new View(mContext);
        when(mockRemoteViews.apply(any(Context.class), any(ViewGroup.class))).thenReturn(dummyView);
        return mockRemoteViews;
    }

    /**
     * Verifies that LayoutParams matches the expected scaled dimensions.
     * Note: LayoutParams in CarAppWidgetHostView hold scaled dimensions
     * (mScaledWidth/mScaledHeight), which are calculated by dividing unscaled pixel
     * dimensions by widget_scale_factor.
     */
    private void verifyLayoutParams(FrameLayout.LayoutParams lp, int unscaledWidth,
            int unscaledHeight) {
        float scaleFactor = mContext.getResources().getFloat(R.dimen.widget_scale_factor);
        int expectedScaledWidth = Math.round(unscaledWidth / scaleFactor);
        int expectedScaledHeight = Math.round(unscaledHeight / scaleFactor);

        assertEquals(expectedScaledWidth, lp.width);
        assertEquals(expectedScaledHeight, lp.height);
        assertEquals(Gravity.CENTER, lp.gravity);
    }
}
