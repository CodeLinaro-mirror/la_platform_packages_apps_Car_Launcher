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

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.HomeCardManager;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * RecyclerView Adapter for hosting the Media Card and App Widgets.
 * Delegates list diffing and updates to custom {@link WidgetsDiffer}.
 */
public class WidgetHostAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final String TAG = "WidgetHostAdapter";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final int TYPE_HOME_CARD = 0;

    static final int TYPE_WIDGET = 1;
    @VisibleForTesting
    static final int TYPE_ADD_WIDGET_BUTTON = 2;
    public static final String PAYLOAD_TOGGLE_OVERLAY = "PAYLOAD_TOGGLE_OVERLAY";

    private final HomeCardManager mHomeCardManager;
    private final WidgetsDiffer mDiffer;

    private WidgetInteractionListener mInteractionListener;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mDismissRunnable = this::dismissAllOverlays;
    private static final long OVERLAY_AUTO_DISMISS_TIMEOUT_MS = 5000;

    private final OverlayViewHolder.OverlayStateListener mOverlayStateListener =
            new OverlayViewHolder.OverlayStateListener() {

                @Override
                public void onOverlayDismissed() {
                    dismissAllOverlays();
                }
            };

    public WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager) {
        this(context, homeCardManager, null);
    }

    @VisibleForTesting
    WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager,
            WidgetsDiffer differ) {
        mHomeCardManager = homeCardManager;
        mDiffer = (differ != null) ? differ : new WidgetsDiffer(this);
    }

    /**
     * Sets the listener for widget interactions.
     */
    public void setInteractionListener(@Nullable WidgetInteractionListener listener) {
        mInteractionListener = listener;
    }

    /**
     * Publishes a new state list of WidgetItems, preserving any currently active overlay and
     * animating any differences asynchronously.
     */
    public void setItems(@NonNull List<WidgetItem> newItems) {
        String activeOverlayConfigId = mDiffer.getCurrentList().stream()
                .filter(WidgetItem.AppWidgetItem.class::isInstance)
                .map(WidgetItem.AppWidgetItem.class::cast)
                .filter(WidgetItem.AppWidgetItem::showOverlay)
                .map(WidgetItem.AppWidgetItem::widgetConfigId)
                .findFirst()
                .orElse(null);

        boolean isHomeCardOverlayActive = mDiffer.getCurrentList().stream()
                .filter(WidgetItem.HomeCardItem.class::isInstance)
                .map(WidgetItem.HomeCardItem.class::cast)
                .anyMatch(WidgetItem.HomeCardItem::showOverlay);

        if (DEBUG) {
            Log.d(TAG, "setItems: newItemsCount=" + newItems.size());
        }
        if (activeOverlayConfigId == null && !isHomeCardOverlayActive) {
            mDiffer.submitList(newItems);
            return;
        }

        List<WidgetItem> listWithOverlay = newItems.stream().map(item -> {
            if ((item instanceof WidgetItem.AppWidgetItem appWidget
                    && appWidget.widgetConfigId().equals(activeOverlayConfigId))
                    || (item instanceof WidgetItem.HomeCardItem
                    && isHomeCardOverlayActive)) {
                return item.withOverlay(true);
            }
            return item;
        }).collect(Collectors.toList());

        mDiffer.submitList(listWithOverlay);
    }


    @Override
    public int getItemCount() {
        return mDiffer.getCurrentList().size();
    }

    @Override
    public int getItemViewType(int position) {
        WidgetItem item = mDiffer.getCurrentList().get(position);
        if (item instanceof WidgetItem.HomeCardItem) {
            return TYPE_HOME_CARD;
        } else if (item instanceof WidgetItem.AddWidgetButtonItem) {
            return TYPE_ADD_WIDGET_BUTTON;
        } else if (item instanceof WidgetItem.AppWidgetItem) {
            return TYPE_WIDGET;
        }
        throw new IllegalArgumentException("Unknown item type: " + item.getClass().getName());
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HOME_CARD) {
            // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
            int layoutRes = Flags.flexibleControlBar()
                    ? R.layout.flexible_control_bar_container
                    : R.layout.control_bar_container;
            View view = inflater.inflate(layoutRes, parent, false);
            return new HomeCardViewHolder(view);
        } else if (viewType == TYPE_ADD_WIDGET_BUTTON) {
            View view = inflater.inflate(R.layout.widget_add_button_item, parent, false);
            return new AddWidgetViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.widget_container_item, parent, false);
            return new WidgetViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        WidgetItem item = mDiffer.getCurrentList().get(position);
        if (holder instanceof HomeCardViewHolder homeCardHolder
                && item instanceof WidgetItem.HomeCardItem homeItem) {
            homeCardHolder.bind(homeItem, homeItem.showOverlay(),
                    mInteractionListener, mOverlayStateListener);
            return;
        }

        if (holder instanceof WidgetViewHolder widgetHolder
                && item instanceof WidgetItem.AppWidgetItem appWidget) {
            widgetHolder.bind(appWidget, appWidget.showOverlay(), mInteractionListener,
                    mOverlayStateListener);
            return;
        }

        if (holder instanceof AddWidgetViewHolder addHolder) {
            addHolder.bind(mInteractionListener);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position,
            @NonNull List<Object> payloads) {
        boolean payloadChangeApplied = false;
        WidgetItem item = mDiffer.getCurrentList().get(position);
        for (Object payload : payloads) {
            if (payload.equals(PAYLOAD_TOGGLE_OVERLAY)) {
                if (holder instanceof HomeCardViewHolder homeCardHolder
                        && item instanceof WidgetItem.HomeCardItem homeItem) {
                    payloadChangeApplied = true;
                    homeCardHolder.setShowOverlay(homeItem.showOverlay());
                } else if (holder instanceof WidgetViewHolder widgetHolder
                        && item instanceof WidgetItem.AppWidgetItem appWidget) {
                    payloadChangeApplied = true;
                    widgetHolder.setShowOverlay(appWidget.showOverlay());
                }
            }
        }

        if (payloadChangeApplied) {
            return;
        }

        super.onBindViewHolder(holder, position, payloads);
    }

    @Override
    public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        if (!(holder instanceof HomeCardViewHolder)) {
            return;
        }
        HomeCardViewHolder homeCardHolder = (HomeCardViewHolder) holder;
        if (homeCardHolder.isInitialized()) {
            return;
        }
        homeCardHolder.setInitialized(true);
        // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
        if (!Flags.flexibleControlBar()) {
            ViewGroup container = homeCardHolder.itemView.findViewById(R.id.control_bar_area);
            mHomeCardManager.bindContainer(container);
        }
    }

    @Override
    public void onViewRecycled(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder instanceof WidgetViewHolder widgetHolder) {
            widgetHolder.unbind();
        } else if (holder instanceof HomeCardViewHolder homeCardHolder) {
            // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
            if (Flags.flexibleControlBar()) {
                homeCardHolder.unbind();
            }
        }
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        if (!(holder instanceof HomeCardViewHolder)) {
            return;
        }
        HomeCardViewHolder homeCardHolder = (HomeCardViewHolder) holder;
        homeCardHolder.setInitialized(false);
        // TODO(b/535671012): Remove legacy control bar flag checks and legacy support soon.
        if (!Flags.flexibleControlBar()) {
            mHomeCardManager.unbindContainer();
        }
    }

    /**
     * Activates the overlay for the item at the target position, dismissing others.
     */
    public void activateOverlay(int targetPosition) {

        mHandler.removeCallbacks(mDismissRunnable);
        List<WidgetItem> currentList = mDiffer.getCurrentList();
        if (targetPosition < 0 || targetPosition >= currentList.size()) {
            return;
        }

        List<WidgetItem> updatedList = new ArrayList<>(currentList.size());
        for (int i = 0; i < currentList.size(); i++) {
            WidgetItem item = currentList.get(i);
            boolean showOverlay = (i == targetPosition);
            updatedList.add(item.withOverlay(showOverlay));
        }
        mDiffer.submitList(updatedList);
    }

    /**
     * Handles local item moves during drag-and-drop.
     */
    public void onItemMoved(int fromPosition, int toPosition) {
        List<WidgetItem> list = new ArrayList<>(mDiffer.getCurrentList());
        WidgetItem item = list.remove(fromPosition);
        list.add(toPosition, item);
        mDiffer.submitList(list);
    }

    /**
     * Returns the current list of items.
     */
    @NonNull
    public List<WidgetItem> getCurrentList() {
        return mDiffer.getCurrentList();
    }

    /**
     * Dismisses the overlays on all items in the list.
     */
    public void dismissAllOverlays() {

        mHandler.removeCallbacks(mDismissRunnable);
        List<WidgetItem> updatedList = mDiffer.getCurrentList().stream()
                .map(item -> item.withOverlay(false))
                .collect(Collectors.toList());

        mDiffer.submitList(updatedList);
    }

    /**
     * Schedules auto-dismissal of all overlays after a delay.
     */
    public void scheduleDismissAllOverlays() {
        mHandler.removeCallbacks(mDismissRunnable);
        mHandler.postDelayed(mDismissRunnable, OVERLAY_AUTO_DISMISS_TIMEOUT_MS);
    }
}
