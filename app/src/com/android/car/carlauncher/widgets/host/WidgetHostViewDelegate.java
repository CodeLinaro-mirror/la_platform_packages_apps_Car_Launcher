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

import java.util.function.Predicate;

/**
 * Delegate interface for UI operations related to widget hosting.
 * Implemented by the View layer (Activity) and called by the Controller.
 */
public interface WidgetHostViewDelegate {
    /**
     * Adds a widget's host view to the UI container at the end.
     */
    default void addWidgetView(int widgetId, @NonNull View hostView) {
        addWidgetView(widgetId, hostView, -1);
    }

    /**
     * Adds a widget's host view to the UI container at a specific index.
     * If index is -1, it is added at the end.
     */
    void addWidgetView(int widgetId, @NonNull View hostView, int index);

    /**
     * Removes a widget's view from the UI container if it matches the predicate.
     * Returns the index where the view was removed, or -1 if not found.
     */
    int removeWidgetView(@NonNull Predicate<View> shouldRemove);
}
