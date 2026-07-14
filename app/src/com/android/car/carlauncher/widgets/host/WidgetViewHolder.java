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
            setupHostViewAndOverlay(hostView);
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

    private void setupHostViewAndOverlay(CarAppWidgetHostView hostView) {
        clearLayoutChangeListener();

        if (mWidgetContainer == null) {
            hostView.bind(/* containerWidth= */ 0, /* containerHeight= */ 0);
            updateContainerHeight(hostView);
            return;
        }

        if (mWidgetContainer.isLaidOut() && mWidgetContainer.getWidth() > 0
                && mWidgetContainer.getHeight() > 0) {
            hostView.bind(mWidgetContainer.getWidth(), mWidgetContainer.getHeight());
            updateContainerHeight(hostView);
            return;
        }

        mLayoutChangeListener = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                    int oldLeft, int oldTop, int oldRight, int oldBottom) {
                v.removeOnLayoutChangeListener(this);
                mLayoutChangeListener = null;
                hostView.bind(right - left, bottom - top);
                updateContainerHeight(hostView);
            }
        };
        mWidgetContainer.addOnLayoutChangeListener(mLayoutChangeListener);
    }

    private void updateContainerHeight(CarAppWidgetHostView hostView) {
        if (mWidgetContainer != null && hostView.getWidgetHeight() > 0) {
            ViewGroup.LayoutParams lp = mWidgetContainer.getLayoutParams();
            if (lp != null && lp.height != hostView.getWidgetHeight()) {
                lp.height = hostView.getWidgetHeight();
                mWidgetContainer.setLayoutParams(lp);
            }
        }
    }
}
