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

/**
 * ViewHolder for rendering active App Widgets.
 */
public class WidgetViewHolder extends OverlayViewHolder {

    private final ViewGroup mWidgetContainer;

    public WidgetViewHolder(@NonNull View itemView) {
        super(itemView);
        mWidgetContainer = itemView.findViewById(R.id.widget_container);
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
        View.OnClickListener onRemove = interactionListener == null ? null
                : v -> interactionListener.onRemoveWidgetClicked(appWidget.widgetConfigId());
        View.OnClickListener onMoveNeg = interactionListener == null ? null
                : v -> interactionListener.onMoveWidgetClicked(appWidget.widgetConfigId(), -1);
        View.OnClickListener onMovePos = interactionListener == null ? null
                : v -> interactionListener.onMoveWidgetClicked(appWidget.widgetConfigId(), 1);

        bindOverlay(showOverlay, overlayListener, onRemove, onMoveNeg, onMovePos);

        applyOverlayLongClickListener(widgetView, overlayListener);
        applyOverlayLongClickListener(mWidgetContainer, overlayListener);
    }
}
