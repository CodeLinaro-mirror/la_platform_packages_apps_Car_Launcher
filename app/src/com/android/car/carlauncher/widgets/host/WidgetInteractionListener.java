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

/**
 * Unified listener interface for handling widget-related user interactions
 * from the host view/adapter layer.
 */
public interface WidgetInteractionListener {
    /**
     * Called when the user clicks the "Add Widget" button item.
     */
    void onAddWidgetClicked();

    /**
     * Called when the user clicks the remove button inside a widget's overlay.
     *
     * @param widgetConfigId the configuration ID of the widget to remove.
     */
    void onRemoveWidgetClicked(String widgetConfigId);

    /**
     * Called when the user clicks a move button on a widget.
     *
     * @param widgetConfigId the configuration ID of the widget being moved.
     * @param direction -1 for negative direction (left/up), +1 for positive direction (right/down).
     */
    void onMoveWidgetClicked(String widgetConfigId, int direction);

    /**
     * Called when the user clicks a move button on a home card (e.g. Media Card).
     *
     * @param direction -1 for negative direction, +1 for positive direction.
     */
    void onMoveHomeCardClicked(int direction);
}
