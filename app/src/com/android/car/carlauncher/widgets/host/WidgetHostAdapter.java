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
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.HomeCardManager;

import java.util.List;

/**
 * RecyclerView Adapter for hosting the Media Card and App Widgets.
 * Delegates list diffing and updates to custom {@link WidgetsDiffer}.
 */
public class WidgetHostAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int TYPE_MEDIA_CARD = 0;
    private static final int TYPE_WIDGET = 1;
    private static final int TYPE_ADD_WIDGET_BUTTON = 2;


    /** Listener for "Add Widget" button clicks. */
    public interface OnAddWidgetClickListener {
        /** Called when the "Add Widget" button is clicked. */
        void onAddWidgetClick();
    }

    private final Context mContext;
    private final HomeCardManager mHomeCardManager;
    private final WidgetsDiffer mDiffer;
    private final OnAddWidgetClickListener mAddWidgetClickListener;

    public WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager,
            @NonNull OnAddWidgetClickListener addWidgetClickListener) {
        this(context, homeCardManager, addWidgetClickListener, null);
    }

    @VisibleForTesting
    WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager,
            @NonNull OnAddWidgetClickListener addWidgetClickListener,
            WidgetsDiffer differ) {
        mContext = context;
        mHomeCardManager = homeCardManager;
        mAddWidgetClickListener = addWidgetClickListener;
        mDiffer = (differ != null) ? differ : new WidgetsDiffer(this);
    }

    /**
     * Publishes a new state list of WidgetItems, animating any differences asynchronously.
     */
    public void setItems(@NonNull List<WidgetItem> newItems) {
        mDiffer.submitList(newItems);
    }

    @Override
    public int getItemCount() {
        return mDiffer.getCurrentList().size();
    }

    @Override
    public int getItemViewType(int position) {
        WidgetItem item = mDiffer.getCurrentList().get(position);
        if (item instanceof WidgetItem.MediaCardItem) {
            return TYPE_MEDIA_CARD;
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
        if (viewType == TYPE_MEDIA_CARD) {
            View view = inflater.inflate(R.layout.control_bar_container, parent, false);
            return new MediaCardViewHolder(view);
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
        if (item instanceof WidgetItem.AppWidgetItem appWidget) {
            WidgetViewHolder widgetHolder = (WidgetViewHolder) holder;
            widgetHolder.bind(appWidget.widgetView());
        } else if (item instanceof WidgetItem.AddWidgetButtonItem) {
            holder.itemView.setOnClickListener(v -> {
                if (mAddWidgetClickListener != null) {
                    mAddWidgetClickListener.onAddWidgetClick();
                }
            });
        }
    }

    @Override
    public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        if (!(holder instanceof MediaCardViewHolder)) {
            return;
        }
        MediaCardViewHolder mediaHolder = (MediaCardViewHolder) holder;
        if (mediaHolder.isInitialized()) {
            return;
        }
        mediaHolder.setInitialized(true);
        ViewGroup container = mediaHolder.itemView.findViewById(R.id.control_bar_area);
        mHomeCardManager.bindContainer(container);
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        if (!(holder instanceof MediaCardViewHolder)) {
            return;
        }
        MediaCardViewHolder mediaHolder = (MediaCardViewHolder) holder;
        mediaHolder.setInitialized(false);
        mHomeCardManager.unbindContainer();
    }

    /**
     * ViewHolder for the Add Widget button.
     */
    @VisibleForTesting
    static class AddWidgetViewHolder extends RecyclerView.ViewHolder {
        AddWidgetViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
