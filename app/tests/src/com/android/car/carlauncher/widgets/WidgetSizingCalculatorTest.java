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

import static org.junit.Assert.assertEquals;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class WidgetSizingCalculatorTest {
    private Context mContext;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
    }

    @Test
    public void testCalculatePreviewDimensions_usesMainAxisForBothWidthAndHeight() {
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_PORTRAIT;

        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        float scaleFactor = mContext.getResources().getFloat(R.dimen.widget_scale_factor);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 0;
        info.minHeight = 0;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(mContext, info,
                        defaultWidth, defaultHeight, Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertEquals(defaultWidth, dims.width);
        assertEquals(defaultHeight, dims.height);
        assertEquals(Math.round(defaultWidth / scaleFactor), dims.scaledWidth);
        assertEquals(Math.round(defaultHeight / scaleFactor), dims.scaledHeight);
    }

    @Test
    public void testCalculateHostDimensions_landscape() {
        mContext.getResources().getConfiguration().orientation =
                Configuration.ORIENTATION_LANDSCAPE;

        int defaultWidth = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int defaultHeight = mContext.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculateHostDimensions(mContext, info, 0, 0);

        assertEquals(defaultWidth, dims.width);
        assertEquals(defaultHeight, dims.height);
    }

    @Test
    public void testCalculatePreviewDimensions_withMinWidthAndHeight_calculatesBoundedDimensions() {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 300;
        info.minHeight = 200;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(mContext, info,
                        100, 100, 500, 500);

        assertEquals(300, dims.width);
        assertEquals(200, dims.height);
    }

    @Test
    public void testCalculatePreviewDimensions_exceedsMaxWidthAndHeight_capsAtMaxDimensions() {
        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.minWidth = 800;
        info.minHeight = 800;

        WidgetSizingCalculator.WidgetDimensions dims =
                WidgetSizingCalculator.calculatePreviewDimensions(mContext, info,
                        100, 100, 400, 400);

        assertEquals(400, dims.width);
        assertEquals(400, dims.height);
    }
}
