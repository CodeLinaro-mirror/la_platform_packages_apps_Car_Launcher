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

import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;


/**
 * ViewHolder for rendering active App Widgets.
 */
public class WidgetViewHolder extends OverlayViewHolder {
    private static final String TAG = "WidgetViewHolder";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private final ViewGroup mWidgetContainer;
    private final View mAddWidgetButton;
    private View.OnLayoutChangeListener mLayoutChangeListener;

    public WidgetViewHolder(@NonNull View itemView) {
        super(itemView);
        mWidgetContainer = itemView.findViewById(R.id.widget_container);
        mAddWidgetButton = itemView.findViewById(R.id.widget_add_button);
    }

    /**
     * Binds the widget item, overlay state, and interaction listeners.
     */
    public void bind(@NonNull WidgetItem.AppWidgetItem appWidget,
            boolean showOverlay,
            @Nullable WidgetInteractionListener interactionListener,
            @NonNull OverlayStateListener overlayListener) {
        View widgetView = appWidget.widgetView();
        if (mWidgetContainer != null && widgetView.getParent() != mWidgetContainer) {
            if (widgetView.getParent() != null) {
                ((ViewGroup) widgetView.getParent()).removeView(widgetView);
            }
            mWidgetContainer.removeAllViews();
            mWidgetContainer.addView(widgetView);
        }

        if (widgetView instanceof CarAppWidgetHostView hostView) {
            setupHostView(hostView);
        }

        View.OnClickListener onRemove = interactionListener == null ? null
                : v -> interactionListener.onRemoveWidgetClicked(appWidget.widgetConfigId());

        bindOverlay(showOverlay, overlayListener, onRemove);

        if (mAddWidgetButton != null) {
            mAddWidgetButton.setOnClickListener(v -> {
                overlayListener.onOverlayDismissed();
                if (interactionListener != null) {
                    interactionListener.onAddWidgetClicked();
                }
            });
        }
    }

    /**
     * Unbinds the view holder, canceling any pending layout listeners.
     */
    public void unbind() {
        clearLayoutChangeListener();
    }

    private void clearLayoutChangeListener() {
        if (mLayoutChangeListener != null && mWidgetContainer != null) {
            mWidgetContainer.removeOnLayoutChangeListener(mLayoutChangeListener);
            mLayoutChangeListener = null;
        }
    }

    private void setupHostView(CarAppWidgetHostView hostView) {
        clearLayoutChangeListener();

        if (mWidgetContainer == null) {
            if (DEBUG) {
                Log.w(TAG, "setupHostView: mWidgetContainer is null");
            }
            hostView.bind(/* containerWidth= */ 0, /* containerHeight= */ 0);
            updateContainerDimensions(hostView);
            return;
        }

        if (mWidgetContainer.isLaidOut()) {
            hostView.bind(mWidgetContainer.getWidth(), mWidgetContainer.getHeight());
            updateContainerDimensions(hostView);
            return;
        }

        mLayoutChangeListener = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                    int oldLeft, int oldTop, int oldRight, int oldBottom) {
                v.removeOnLayoutChangeListener(this);
                mLayoutChangeListener = null;
                int measuredWidth = right - left;
                int measuredHeight = bottom - top;
                hostView.bind(measuredWidth, measuredHeight);
                updateContainerDimensions(hostView);
                if ((measuredHeight == 0 && hostView.getWidgetHeight() > 0)
                        || (measuredWidth == 0 && hostView.getWidgetWidth() > 0)) {
                    if (DEBUG) {
                        Log.d(TAG,
                                "onLayoutChange: container dimension was 0, posting requestLayout "
                                        + "for dimensions, width=" + hostView.getWidgetWidth()
                                        + ", height=" + hostView.getWidgetHeight());
                    }
                    v.post(v::requestLayout);
                }
            }
        };
        mWidgetContainer.addOnLayoutChangeListener(mLayoutChangeListener);
    }

    /**
     * Synchronizes the layout parameters of {@code mWidgetContainer} with the desired
     * dimensions of the provided {@link CarAppWidgetHostView}.
     *
     * <p>When a widget specifies standard design height/width dimensions via its provider info,
     * the host view calculates the target widget pixel dimensions. This method updates the
     * container's {@link ViewGroup.LayoutParams} to match those widget dimensions so the
     * container correctly sizes itself within the layout pass.
     */
    private void updateContainerDimensions(CarAppWidgetHostView hostView) {
        if (mWidgetContainer == null) {
            return;
        }
        ViewGroup.LayoutParams lp = mWidgetContainer.getLayoutParams();
        if (lp == null) {
            return;
        }

        boolean areDimensionsUpdated = false;
        if (hostView.getWidgetHeight() > 0 && lp.height != hostView.getWidgetHeight()) {
            areDimensionsUpdated = true;
            lp.height = hostView.getWidgetHeight();
        }

        if (hostView.getWidgetWidth() > 0 && lp.width != hostView.getWidgetWidth()) {
            areDimensionsUpdated = true;
            lp.width = hostView.getWidgetWidth();
        }

        if (areDimensionsUpdated) {
            mWidgetContainer.setLayoutParams(lp);
        }
    }
}
