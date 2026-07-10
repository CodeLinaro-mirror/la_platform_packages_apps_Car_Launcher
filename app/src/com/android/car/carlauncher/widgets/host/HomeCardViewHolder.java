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

/**
 * ViewHolder for the Home Card fragment container.
 */
public class HomeCardViewHolder extends OverlayViewHolder {
    private boolean mInitialized = false;

    public HomeCardViewHolder(@NonNull View itemView) {
        super(itemView);
        setIsRecyclable(false);
    }

    public boolean isInitialized() {
        return mInitialized;
    }

    public void setInitialized(boolean initialized) {
        mInitialized = initialized;
    }

    /**
     * Binds the Home Card item, overlay state, and interaction listeners.
     */
    public void bind(@NonNull WidgetItem.HomeCardItem homeCard,
            boolean showOverlay,
            @Nullable WidgetInteractionListener interactionListener,
            @NonNull OverlayStateListener overlayListener) {
        View.OnClickListener onMoveNeg = interactionListener == null ? null
                : v -> interactionListener.onMoveHomeCardClicked(-1);
        View.OnClickListener onMovePos = interactionListener == null ? null
                : v -> interactionListener.onMoveHomeCardClicked(1);

        bindOverlay(showOverlay, overlayListener, /* onRemove= */ null, onMoveNeg, onMovePos);
    }
}
