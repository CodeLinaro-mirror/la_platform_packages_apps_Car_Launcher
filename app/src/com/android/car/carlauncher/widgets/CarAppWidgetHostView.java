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

package com.android.car.carlauncher.widgets;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.widget.remotecompose.CarRemoteComposeApplier;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;
import android.util.Log;
import android.util.SizeF;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RemoteViews;

import com.android.car.carlauncher.R;
import com.android.car.oem.tokens.Token;

import java.util.List;

/**
 * Custom {@link AppWidgetHostView} used in the car launcher to display app widgets.
 * It handles custom sizing and context creation for widget inflation,
 * particularly for widgets containing remote compose documents.
 */
public class CarAppWidgetHostView extends BaseLauncherAppWidgetHostView {
    private static final String TAG = "CarAppWidgetHostView";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    // Flag to suppress default padding applied by the AppWidgetHostView.
    // This is necessary to prevent the system's default widget padding from overriding
    // our custom layout margins and ensuring precise control over the widget's appearance.
    private boolean mDisableSetPadding = false;
    private int mWidth;
    private int mHeight;
    private int mScaledWidth;
    private int mScaledHeight;

    public CarAppWidgetHostView(Context context) {
        super(context);
        float scaleFactor = getResources().getFloat(R.dimen.widget_scale_factor);
        setScaleX(scaleFactor);
        setScaleY(scaleFactor);
        setFocusable(true);
    }

    /**
     * Binds the widget with its provider information and sets its initial size using container
     * dimensions.
     *
     * @param containerWidth  The measured width of the container, or <= 0 for default.
     * @param containerHeight The measured height of the container, or <= 0 for default.
     */
    public void bind(int containerWidth, int containerHeight) {
        AppWidgetProviderInfo info = getAppWidgetInfo();
        if (info == null) {
            return;
        }

        float scaleFactor = getResources().getFloat(R.dimen.widget_scale_factor);
        setScaleX(scaleFactor);
        setScaleY(scaleFactor);

        int systemDefaultWidgetWidth = getResources().getDimensionPixelSize(
                R.dimen.default_widget_width);
        int systemDefaultWidgetHeight = getResources().getDimensionPixelSize(
                R.dimen.default_widget_height);
        int systemMaxWidgetWidth = getResources().getDimensionPixelSize(
                R.dimen.max_widget_width);
        int systemMaxWidgetHeight = getResources().getDimensionPixelSize(
                R.dimen.max_widget_height);

        if (DEBUG) {
            Log.d(TAG, String.format(
                    "systemDefaultDimensions: (%d, %d), systemMaxDimensions: (%d, %d)",
                    systemDefaultWidgetWidth, systemDefaultWidgetHeight, systemMaxWidgetWidth,
                    systemMaxWidgetHeight));
        }

        boolean isHorizontal = getContext().getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        if (DEBUG) {
            Log.d(TAG, String.format(
                    "Setting up widget for %s with minDimensions: (%d, %d), minResizeDimensions: "
                            + "(%d, %d), maxResizeDimensions: (%d, %d) and containerDimensions: "
                            + "(%d, %d)",
                    info.provider, info.minWidth, info.minHeight, info.minResizeWidth,
                    info.minResizeHeight, info.maxResizeWidth, info.maxResizeHeight, containerWidth,
                    containerHeight));
        }

        int minHeight = getEffectiveMinHeight(info);
        int minWidth = getEffectiveMinWidth(info);

        if (isHorizontal) {
            mHeight = containerHeight > 0 ? containerHeight : calculateCrossAxisDimension(
                    systemDefaultWidgetHeight, minHeight, info.maxResizeHeight);
            mWidth = calculateMainAxisDimension(systemDefaultWidgetWidth, minWidth,
                    info.maxResizeWidth, systemMaxWidgetWidth);
            mScaledWidth = Math.round(mWidth / scaleFactor);
            mScaledHeight = Math.round(mHeight / scaleFactor);
        } else {
            mHeight = calculateMainAxisDimension(systemDefaultWidgetHeight, minHeight,
                    info.maxResizeHeight, systemMaxWidgetHeight);
            mWidth = containerWidth > 0 ? containerWidth : calculateCrossAxisDimension(
                    systemDefaultWidgetWidth, minWidth, info.maxResizeWidth);
            mScaledWidth = Math.round(mWidth / scaleFactor);
            mScaledHeight = Math.round(mHeight / scaleFactor);
        }

        if (DEBUG) {
            Log.d(TAG, String.format(
                    "Widget dimensions for %s is: (%d, %d) and scaled dimensions: (%d, %d)",
                    info.provider, mWidth, mHeight, mScaledWidth, mScaledHeight));
        }

        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp != null) {
            lp.width = mScaledWidth;
            lp.height = mScaledHeight;
            setLayoutParams(lp);
        }

        Bundle options = new Bundle();
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, mScaledWidth);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, mScaledWidth);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, mScaledHeight);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, mScaledHeight);

        updateAppWidgetSize(options, List.of(new SizeF(mScaledWidth, mScaledHeight)));
    }

    @Override
    public void setAppWidget(int appWidgetId, AppWidgetProviderInfo info) {
        mDisableSetPadding = true;
        super.setAppWidget(appWidgetId, info);
        mDisableSetPadding = false;
    }

    @Override
    public void setPadding(int left, int top, int right, int bottom) {
        if (!mDisableSetPadding) {
            super.setPadding(left, top, right, bottom);
        }
    }

    @Override
    public void updateAppWidget(RemoteViews remoteViews) {
        if (remoteViews != null) {
            AppWidgetProviderInfo info = getAppWidgetInfo();
            if (info != null) {
                CarRemoteComposeApplier.applyCarRemoteComposePlayer(remoteViews,
                        info.provider.getPackageName());
            }
            Context contextToUse = Token.createOemStyledContext(getContext());
            View view = remoteViews.apply(contextToUse, this);

            removeAllViews();
            prepareView(view);

            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp == null) {
                lp = new LayoutParams(mScaledWidth, mScaledHeight);
            } else {
                lp.width = mScaledWidth;
                lp.height = mScaledHeight;
            }
            if (lp instanceof LayoutParams) {
                ((LayoutParams) lp).gravity = Gravity.CENTER;
            }
            setLayoutParams(lp);

            addView(view);
        } else {
            super.updateAppWidget(remoteViews);
        }
    }

    /**
     * Returns the unscaled height of the widget in pixels.
     */
    public int getWidgetHeight() {
        return mHeight;
    }

    /**
     * Returns the unscaled width of the widget in pixels.
     */
    public int getWidgetWidth() {
        return mWidth;
    }

    private static int getEffectiveMinWidth(AppWidgetProviderInfo info) {
        return info.minResizeWidth > 0 && info.minResizeWidth < info.minWidth
                ? info.minResizeWidth
                : info.minWidth;
    }

    private static int getEffectiveMinHeight(AppWidgetProviderInfo info) {
        return info.minResizeHeight > 0 && info.minResizeHeight < info.minHeight
                ? info.minResizeHeight
                : info.minHeight;
    }

    private static int calculateMainAxisDimension(int defaultDimension, int minDimension,
            int maxResize, int maxSystemDimension) {
        if (maxResize > 0 && maxResize < defaultDimension) {
            return maxResize;
        } else if (minDimension > 0 && defaultDimension < minDimension) {
            return Math.min(minDimension, maxSystemDimension);
        }
        return defaultDimension;
    }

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
