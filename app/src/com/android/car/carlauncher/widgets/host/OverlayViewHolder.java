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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

/**
 * Base ViewHolder that handles the overlay card UI and reordering interactions.
 */
public abstract class OverlayViewHolder extends RecyclerView.ViewHolder {
    /** Callback interface for overlay state changes handled locally by the adapter. */
    public interface OverlayStateListener {
        /** Called when a widget at position is long-pressed to activate its overlay. */
        void onOverlayActivated(int position);

        /** Called when the translucent overlay area is clicked to dismiss the overlay. */
        void onOverlayDismissed();
    }

    private final View mOverlayCard;
    private final View mMoveNegativeButton;
    private final View mMovePositiveButton;
    private final View mRemoveButton;

    public OverlayViewHolder(@NonNull View itemView) {
        super(itemView);
        mOverlayCard = itemView.findViewById(R.id.widget_overlay);
        mMoveNegativeButton = itemView.findViewById(R.id.widget_move_negative_button);
        mMovePositiveButton = itemView.findViewById(R.id.widget_move_positive_button);
        mRemoveButton = itemView.findViewById(R.id.widget_remove_button);
    }

    /**
     * Shows or hides the overlay card.
     */
    public void setShowOverlay(boolean show) {
        if (mOverlayCard != null) {
            mOverlayCard.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    /**
     * Binds the shared overlay state and click listeners.
     */
    protected void bindOverlay(boolean showOverlay,
            @NonNull OverlayStateListener listener,
            @Nullable View.OnClickListener onRemove,
            @Nullable View.OnClickListener onMoveNegative,
            @Nullable View.OnClickListener onMovePositive) {
        setShowOverlay(showOverlay);
        applyOverlayLongClickListener(itemView, listener);

        if (mOverlayCard != null) {
            mOverlayCard.setOnClickListener(v -> listener.onOverlayDismissed());
        }
        if (mRemoveButton != null) {
            mRemoveButton.setOnClickListener(onRemove);
        }
        if (mMoveNegativeButton != null) {
            mMoveNegativeButton.setOnClickListener(onMoveNegative);
        }
        if (mMovePositiveButton != null) {
            mMovePositiveButton.setOnClickListener(onMovePositive);
        }
    }

    /**
     * Applies the overlay long click listener to the given view.
     */
    public void applyOverlayLongClickListener(@Nullable View view,
            @NonNull OverlayStateListener listener) {
        if (view == null) {
            return;
        }
        view.setOnLongClickListener(v -> {
            listener.onOverlayActivated(getBindingAdapterPosition());
            return true;
        });
    }
}
