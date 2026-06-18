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

    private final Context mContext;
    private final HomeCardManager mHomeCardManager;
    private final WidgetsDiffer mDiffer;

    public WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager) {
        this(context, homeCardManager, null);
    }

    @VisibleForTesting
    WidgetHostAdapter(@NonNull Context context, @NonNull HomeCardManager homeCardManager,
            WidgetsDiffer differ) {
        mContext = context;
        mHomeCardManager = homeCardManager;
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
        return mDiffer.getCurrentList().get(position).type() == WidgetItem.Type.MEDIA_CARD
                ? TYPE_MEDIA_CARD : TYPE_WIDGET;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_MEDIA_CARD) {
            View view = inflater.inflate(R.layout.control_bar_container, parent, false);
            return new MediaCardViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.widget_container_item, parent, false);
            return new WidgetViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (getItemViewType(position) == TYPE_WIDGET) {
            WidgetItem item = mDiffer.getCurrentList().get(position);
            WidgetViewHolder widgetHolder = (WidgetViewHolder) holder;
            widgetHolder.bind(item.widgetView());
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
}
