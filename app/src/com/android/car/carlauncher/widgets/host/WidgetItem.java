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

/**
 * Data model representing an item in the widget host RecyclerView.
 * Can be either a Media Card, an App Widget, or an Add Widget button.
 */
public sealed interface WidgetItem permits WidgetItem.MediaCardItem,
        WidgetItem.AppWidgetItem, WidgetItem.AddWidgetButtonItem {
    /** Represents the Media Card item. */
    record MediaCardItem() implements WidgetItem {}

    /** Represents a live App Widget item. */
    record AppWidgetItem(
            @NonNull String widgetConfigId,
            int appWidgetId,
            @NonNull View widgetView,
            boolean showRemoveOverlay
    ) implements WidgetItem {
        public AppWidgetItem(
                @NonNull String widgetConfigId, int appWidgetId, @NonNull View widgetView) {
            this(widgetConfigId, appWidgetId, widgetView, false);
        }
    }

    /** Represents the "Add Widget" button item. */
    record AddWidgetButtonItem() implements WidgetItem {}
}
