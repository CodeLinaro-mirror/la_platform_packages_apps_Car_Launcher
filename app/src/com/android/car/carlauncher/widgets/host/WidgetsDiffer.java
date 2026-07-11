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

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.recyclerview.widget.AdapterListUpdateCallback;
import androidx.recyclerview.widget.AsyncDifferConfig;
import androidx.recyclerview.widget.AsyncListDiffer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;


import java.util.Objects;

/**
 * Custom AsyncListDiffer that encapsulates list diffing and item comparison rules for WidgetItems.
 */
public class WidgetsDiffer extends AsyncListDiffer<WidgetItem> {
    @VisibleForTesting
    static final DiffUtil.ItemCallback<WidgetItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<>() {
                @Override
                public boolean areItemsTheSame(@NonNull WidgetItem oldItem,
                        @NonNull WidgetItem newItem) {
                    if (oldItem instanceof WidgetItem.HomeCardItem
                            && newItem instanceof WidgetItem.HomeCardItem) {
                        return true;
                    }
                    if (oldItem instanceof WidgetItem.AddWidgetButtonItem
                            && newItem instanceof WidgetItem.AddWidgetButtonItem) {
                        return true;
                    }
                    if (oldItem instanceof WidgetItem.AppWidgetItem oldWidget
                            && newItem instanceof WidgetItem.AppWidgetItem newWidget) {
                        return Objects.equals(
                                oldWidget.widgetConfigId(), newWidget.widgetConfigId())
                                && oldWidget.appWidgetId() == newWidget.appWidgetId();
                    }
                    return false;
                }

                @Override
                public boolean areContentsTheSame(@NonNull WidgetItem oldItem,
                        @NonNull WidgetItem newItem) {
                    if (oldItem instanceof WidgetItem.HomeCardItem oldHome
                            && newItem instanceof WidgetItem.HomeCardItem newHome) {
                        return oldHome.showOverlay() == newHome.showOverlay();
                    }
                    if (oldItem instanceof WidgetItem.AddWidgetButtonItem
                            && newItem instanceof WidgetItem.AddWidgetButtonItem) {
                        return true;
                    }
                    if (oldItem instanceof WidgetItem.AppWidgetItem oldWidget
                            && newItem instanceof WidgetItem.AppWidgetItem newWidget) {
                        return Objects.equals(oldWidget.widgetView(), newWidget.widgetView())
                                && oldWidget.showOverlay() == newWidget.showOverlay();
                    }
                    return false;
                }

                @Override
                public Object getChangePayload(@NonNull WidgetItem oldItem,
                        @NonNull WidgetItem newItem) {
                    if (oldItem instanceof WidgetItem.AppWidgetItem oldWidget
                            && newItem instanceof WidgetItem.AppWidgetItem newWidget) {
                        boolean overlayChanged =
                                oldWidget.showOverlay() != newWidget.showOverlay();
                        boolean sameWidgetView =
                                Objects.equals(oldWidget.widgetView(), newWidget.widgetView());
                        if (overlayChanged && sameWidgetView) {
                            return WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY;
                        }
                    }
                    if (oldItem instanceof WidgetItem.HomeCardItem oldHome
                            && newItem instanceof WidgetItem.HomeCardItem newHome) {
                        if (oldHome.showOverlay() != newHome.showOverlay()) {
                            return WidgetHostAdapter.PAYLOAD_TOGGLE_OVERLAY;
                        }
                    }
                    return super.getChangePayload(oldItem, newItem);
                }
            };

    public WidgetsDiffer(@NonNull RecyclerView.Adapter adapter) {
        super(new AdapterListUpdateCallback(adapter),
                new AsyncDifferConfig.Builder<>(DIFF_CALLBACK)
                        // Synchronous execution is preferred here to ensure immediate adapter
                        // updates during drag-and-drop, avoiding sync issues with ItemTouchHelper.
                        // Since the widget list is very small (typically < 10 items, well within
                        // the safe limit of ~50 items for synchronous diffing), this won't
                        // cause UI jank.
                        .setBackgroundThreadExecutor(Runnable::run)
                        .setMainThreadExecutor(Runnable::run)
                        .build());
    }
}
