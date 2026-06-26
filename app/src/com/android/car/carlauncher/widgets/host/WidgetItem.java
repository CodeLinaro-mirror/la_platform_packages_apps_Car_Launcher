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
 * Data model representing an item in the widget host RecyclerView.
 * Can be either a Media Card or an App Widget.
 */
public record WidgetItem(@NonNull Type type, int widgetId, @Nullable View widgetView) {
    public enum Type {
        MEDIA_CARD,
        WIDGET
    }

    /**
     * Creates a WidgetItem for the Media Card.
     */
    @NonNull
    public static WidgetItem createMediaCard() {
        return new WidgetItem(Type.MEDIA_CARD, -1, null);
    }

    /**
     * Creates a WidgetItem for an App Widget.
     */
    @NonNull
    public static WidgetItem createWidget(int widgetId, @NonNull View widgetView) {
        return new WidgetItem(Type.WIDGET, widgetId, widgetView);
    }
}
