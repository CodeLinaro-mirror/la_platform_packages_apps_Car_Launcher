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

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.res.Configuration;
import android.util.Log;

import androidx.annotation.NonNull;

import com.android.car.carlauncher.R;

/**
 * Helper class for calculating widget dimensions for host views and picker previews.
 */
public final class WidgetSizingCalculator {
    private static final String TAG = "WidgetSizingCalculator";

    private WidgetSizingCalculator() {}

    /**
     * Data class holding calculated widget dimensions.
     */
    public static final class WidgetDimensions {
        public final int width;
        public final int height;
        public final int scaledWidth;
        public final int scaledHeight;

        public WidgetDimensions(int width, int height, int scaledWidth, int scaledHeight) {
            this.width = width;
            this.height = height;
            this.scaledWidth = scaledWidth;
            this.scaledHeight = scaledHeight;
        }
    }

    /**
     * Calculates host view widget dimensions based on orientation and container bounds.
     *
     * @param context The context used to fetch resources.
     * @param info The AppWidgetProviderInfo of the widget.
     * @param containerWidth Measured width of container, or <= 0 for default.
     * @param containerHeight Measured height of container, or <= 0 for default.
     * @return Calculated WidgetDimensions.
     */
    public static WidgetDimensions calculateHostDimensions(Context context,
            AppWidgetProviderInfo info, int containerWidth, int containerHeight) {
        float scaleFactor = context.getResources().getFloat(R.dimen.widget_scale_factor);
        int systemDefaultWidth = context.getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int systemDefaultHeight = context.getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        int systemMaxWidth = context.getResources().getDimensionPixelSize(
                R.dimen.max_widget_width);
        int systemMaxHeight = context.getResources().getDimensionPixelSize(
                R.dimen.max_widget_height);

        boolean isHorizontal = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        int minHeight = getEffectiveMinHeight(info);
        int minWidth = getEffectiveMinWidth(info);

        int width;
        int height;

        if (isHorizontal) {
            height = containerHeight > 0 ? containerHeight : calculateCrossAxisDimension(
                    systemDefaultHeight, minHeight, info.maxResizeHeight);
            width = calculateMainAxisDimension(systemDefaultWidth, minWidth,
                    info.maxResizeWidth, systemMaxWidth);
        } else {
            height = calculateMainAxisDimension(systemDefaultHeight, minHeight,
                    info.maxResizeHeight, systemMaxHeight);
            width = containerWidth > 0 ? containerWidth : calculateCrossAxisDimension(
                    systemDefaultWidth, minWidth, info.maxResizeWidth);
        }

        int scaledWidth = Math.round(width / scaleFactor);
        int scaledHeight = Math.round(height / scaleFactor);

        return new WidgetDimensions(width, height, scaledWidth, scaledHeight);
    }

    /**
     * Calculates picker preview widget dimensions.
     * Picker preview sizing does NOT depend on horizontal vs vertical layout,
     * and always uses calculateMainAxisDimension for both width and height calculations.
     *
     * @param context The context used to fetch resources.
     * @param info The AppWidgetProviderInfo of the widget.
     * @param systemDefaultWidth Default widget width.
     * @param systemDefaultHeight Default widget height.
     * @param systemMaxWidth Max widget width.
     * @param systemMaxHeight Max widget height.
     * @return Calculated WidgetDimensions.
     */
    public static WidgetDimensions calculatePreviewDimensions(@NonNull Context context,
            @NonNull AppWidgetProviderInfo info, int systemDefaultWidth, int systemDefaultHeight,
            int systemMaxWidth, int systemMaxHeight) {
        int minHeight = getEffectiveMinHeight(info);
        int minWidth = getEffectiveMinWidth(info);

        int width = calculateMainAxisDimension(systemDefaultWidth, minWidth,
                info.maxResizeWidth, systemMaxWidth);
        int height = calculateMainAxisDimension(systemDefaultHeight, minHeight,
                info.maxResizeHeight, systemMaxHeight);

        float scaleFactor = context.getResources().getFloat(R.dimen.widget_scale_factor);
        int scaledWidth = Math.round(width / scaleFactor);
        int scaledHeight = Math.round(height / scaleFactor);

        return new WidgetDimensions(width, height, scaledWidth, scaledHeight);
    }

    /**
     * Returns effective minimum width for the given widget info.
     */
    private static int getEffectiveMinWidth(@NonNull AppWidgetProviderInfo info) {
        return info.minResizeWidth > 0 && info.minResizeWidth < info.minWidth
                ? info.minResizeWidth
                : info.minWidth;
    }

    /**
     * Returns effective minimum height for the given widget info.
     */
    private static int getEffectiveMinHeight(@NonNull AppWidgetProviderInfo info) {
        return info.minResizeHeight > 0 && info.minResizeHeight < info.minHeight
                ? info.minResizeHeight
                : info.minHeight;
    }

    /**
     * Calculates main axis dimension.
     */
    private static int calculateMainAxisDimension(int defaultDimension, int minDimension,
            int maxResize, int maxSystemDimension) {
        if (maxResize > 0 && maxResize < defaultDimension) {
            return maxResize;
        } else if (minDimension > 0 && defaultDimension < minDimension) {
            return Math.min(minDimension, maxSystemDimension);
        }
        return defaultDimension;
    }

    /**
     * Calculates cross axis dimension.
     */
    private static int calculateCrossAxisDimension(int defaultDimension, int minDimension,
            int maxResize) {
        if (maxResize > 0 && maxResize < defaultDimension) {
            return maxResize;
        } else if (minDimension > 0 && defaultDimension < minDimension) {
            Log.w(TAG, "System default dimension (" + defaultDimension
                    + ") is less than widget min dimension (" + minDimension + ")");
        }
        return defaultDimension;
    }
}
