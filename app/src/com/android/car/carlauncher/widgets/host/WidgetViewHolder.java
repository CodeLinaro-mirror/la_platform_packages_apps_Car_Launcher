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
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * ViewHolder for rendering active App Widgets.
 */
public class WidgetViewHolder extends RecyclerView.ViewHolder {
    private final FrameLayout mContainer;

    public WidgetViewHolder(@NonNull View itemView) {
        super(itemView);
        mContainer = (FrameLayout) itemView;
    }

    /**
     * Binds the AppWidgetHostView to this ViewHolder's container.
     */
    public void bind(@NonNull View widgetView) {
        mContainer.removeAllViews();
        if (widgetView.getParent() != null) {
            ((ViewGroup) widgetView.getParent()).removeView(widgetView);
        }
        mContainer.addView(widgetView);
    }
}
