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
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

/**
 * ItemTouchHelper Callback for handling drag and drop reordering of widgets.
 */
public class WidgetTouchHelperCallback extends ItemTouchHelper.Callback {

    /** Listener for drag and drop events. */
    public interface WidgetDragListener {
        /** Called when a drag gesture is completed (item dropped). */
        void onDragDropped(boolean moved);
    }

    private final WidgetHostAdapter mAdapter;
    private final WidgetDragListener mDragListener;
    private final float mMoveThreshold;
    private int mStartPosition = RecyclerView.NO_POSITION;
    private int mCurrentPosition = RecyclerView.NO_POSITION;

    public WidgetTouchHelperCallback(@NonNull WidgetHostAdapter adapter,
            @NonNull WidgetDragListener dragListener, float moveThreshold) {
        mAdapter = adapter;
        mDragListener = dragListener;
        mMoveThreshold = moveThreshold;
    }

    @Override
    public boolean isLongPressDragEnabled() {
        return false;
    }

    @Override
    public boolean isItemViewSwipeEnabled() {
        return false;
    }

    @Override
    public float getMoveThreshold(@NonNull RecyclerView.ViewHolder viewHolder) {
        return mMoveThreshold;

    }

    @Override
    public int getMovementFlags(@NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder) {
        if (viewHolder.getItemViewType() == WidgetHostAdapter.TYPE_WIDGET
                || viewHolder.getItemViewType() == WidgetHostAdapter.TYPE_HOME_CARD) {
            int dragFlags = ItemTouchHelper.UP | ItemTouchHelper.DOWN
                    | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT;
            return makeMovementFlags(dragFlags, 0);
        }

        return makeMovementFlags(0, 0);
    }

    @Override
    public boolean onMove(@NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder,
            @NonNull RecyclerView.ViewHolder target) {
        if (target.getItemViewType() != WidgetHostAdapter.TYPE_WIDGET
                && target.getItemViewType() != WidgetHostAdapter.TYPE_HOME_CARD) {
            return false;
        }

        int from = viewHolder.getBindingAdapterPosition();
        int to = target.getBindingAdapterPosition();

        if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) {
            return false;
        }

        mAdapter.onItemMoved(from, to);
        mCurrentPosition = to;
        return true;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
        // Swipe to dismiss is not supported
    }

    @Override
    public void onSelectedChanged(@Nullable RecyclerView.ViewHolder viewHolder, int actionState) {
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            // Activate overlay when drag starts
            int position = viewHolder.getBindingAdapterPosition();
            if (position != RecyclerView.NO_POSITION) {
                mAdapter.activateOverlay(position);
                mStartPosition = position;
                mCurrentPosition = mStartPosition;
            }
        }
        super.onSelectedChanged(viewHolder, actionState);
    }

    @Override
    public void clearView(@NonNull RecyclerView recyclerView,
            @NonNull RecyclerView.ViewHolder viewHolder) {
        super.clearView(recyclerView, viewHolder);
        // Drag finished, persist order if moved
        boolean moved = mCurrentPosition != mStartPosition
                && mCurrentPosition != RecyclerView.NO_POSITION;

        mDragListener.onDragDropped(moved);
        mStartPosition = RecyclerView.NO_POSITION;
        mCurrentPosition = RecyclerView.NO_POSITION;
    }
}
