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
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

/**
 * ViewHolder for rendering active App Widgets.
 */
public class WidgetViewHolder extends RecyclerView.ViewHolder {

    /** Callback interface for overlay state changes handled locally by the adapter. */
    public interface OverlayStateListener {
        /** Called when a widget at position is long-pressed to activate its remove overlay. */
        void onOverlayActivated(int position);

        /** Called when the translucent overlay area is clicked to dismiss the overlay. */
        void onOverlayDismissed();
    }

    private final ViewGroup mWidgetContainer;
    private final View mRemoveOverlay;
    private final View mRemoveButton;
    private final View mMoveNegativeButton;
    private final View mMovePositiveButton;

    public WidgetViewHolder(@NonNull View itemView) {
        super(itemView);
        mWidgetContainer = itemView.findViewById(R.id.widget_container);
        mRemoveOverlay = itemView.findViewById(R.id.widget_remove_overlay);
        mRemoveButton = itemView.findViewById(R.id.widget_remove_button);
        mMoveNegativeButton = itemView.findViewById(R.id.widget_move_negative_button);
        mMovePositiveButton = itemView.findViewById(R.id.widget_move_positive_button);
    }

    /**
     * Binds the widget item, overlay state, and interaction listeners.
     */
    public void bind(@NonNull WidgetItem.AppWidgetItem appWidget,
            boolean showRemoveOverlay,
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
        setShowRemoveOverlay(showRemoveOverlay);

        View.OnLongClickListener longClickListener = v -> {
            overlayListener.onOverlayActivated(getBindingAdapterPosition());
            return true;
        };

        widgetView.setOnLongClickListener(longClickListener);
        if (mWidgetContainer != null) {
            mWidgetContainer.setOnLongClickListener(longClickListener);
        }

        if (mRemoveOverlay != null) {
            mRemoveOverlay.setOnClickListener(v -> overlayListener.onOverlayDismissed());
        }

        if (mRemoveButton != null) {
            mRemoveButton.setOnClickListener(interactionListener == null ? null
                    : v -> interactionListener.onRemoveWidgetClicked(appWidget.widgetConfigId()));
        }
        if (mMoveNegativeButton != null) {
            mMoveNegativeButton.setOnClickListener(interactionListener == null ? null
                    : v -> interactionListener.onMoveWidgetClicked(appWidget.widgetConfigId(), -1));
        }
        if (mMovePositiveButton != null) {
            mMovePositiveButton.setOnClickListener(interactionListener == null ? null
                    : v -> interactionListener.onMoveWidgetClicked(appWidget.widgetConfigId(), 1));
        }
    }

    /**
     * Shows or hides the remove overlay.
     */
    public void setShowRemoveOverlay(boolean show) {
        if (mRemoveOverlay != null) {
            mRemoveOverlay.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }
}
