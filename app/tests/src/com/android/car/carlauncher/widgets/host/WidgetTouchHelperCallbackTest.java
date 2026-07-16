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

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import android.view.View;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class WidgetTouchHelperCallbackTest {

    private WidgetHostAdapter mMockAdapter;
    private WidgetTouchHelperCallback.WidgetDragListener mMockDragListener;
    private WidgetTouchHelperCallback mCallback;
    private float mMoveThreshold = 0.15f;

    @Before
    public void setUp() {
        mMockAdapter = mock(WidgetHostAdapter.class);
        mMockDragListener = mock(WidgetTouchHelperCallback.WidgetDragListener.class);
        mCallback = new WidgetTouchHelperCallback(mMockAdapter, mMockDragListener, mMoveThreshold);
    }

    private TestViewHolder createViewHolder(int viewType, int position) {
        View mockView = mock(View.class);
        TestViewHolder holder = spy(new TestViewHolder(mockView));
        doReturn(viewType).when(holder).getItemViewType();
        doReturn(position).when(holder).getBindingAdapterPosition();
        return holder;
    }

    @Test
    public void testIsLongPressDragEnabled_returnsFalse() {
        assertThat(mCallback.isLongPressDragEnabled()).isFalse();
    }

    @Test
    public void testIsItemViewSwipeEnabled_returnsFalse() {
        assertThat(mCallback.isItemViewSwipeEnabled()).isFalse();
    }

    @Test
    public void testGetMoveThreshold_returnsValueFromConstructor() {
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);
        assertThat(mCallback.getMoveThreshold(viewHolder)).isEqualTo(mMoveThreshold);
    }

    @Test
    public void testGetMovementFlags_widgetType_returnsDragFlags() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 0);

        int flags = mCallback.getMovementFlags(recyclerView, viewHolder);

        int expectedFlags = ItemTouchHelper.Callback.makeMovementFlags(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN
                        | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                0);
        assertThat(flags).isEqualTo(expectedFlags);
    }

    @Test
    public void testGetMovementFlags_homeCardType_returnsDragFlags() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_HOME_CARD, 0);

        int flags = mCallback.getMovementFlags(recyclerView, viewHolder);

        int expectedFlags = ItemTouchHelper.Callback.makeMovementFlags(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN
                        | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                0);
        assertThat(flags).isEqualTo(expectedFlags);
    }

    @Test
    public void testGetMovementFlags_otherType_returnsZeroFlags() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_ADD_WIDGET_BUTTON, 0);

        int flags = mCallback.getMovementFlags(recyclerView, viewHolder);

        int expectedFlags = ItemTouchHelper.Callback.makeMovementFlags(0, 0);
        assertThat(flags).isEqualTo(expectedFlags);
    }

    @Test
    public void testOnMove_validTarget_callsAdapterOnItemMovedAndReturnsTrue() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isTrue();
        verify(mMockAdapter).onItemMoved(1, 2);
    }

    @Test
    public void testOnMove_invalidTarget_returnsFalseAndDoesNotCallAdapter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_ADD_WIDGET_BUTTON, 2);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isFalse();
        verify(mMockAdapter, never()).onItemMoved(anyInt(), anyInt());
    }

    @Test
    public void testOnMove_sourceNoPosition_returnsFalseAndDoesNotCallAdapter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(
                WidgetHostAdapter.TYPE_WIDGET, RecyclerView.NO_POSITION);
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isFalse();
        verify(mMockAdapter, never()).onItemMoved(anyInt(), anyInt());
    }

    @Test
    public void testOnMove_targetNoPosition_returnsFalseAndDoesNotCallAdapter() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);
        TestViewHolder target = createViewHolder(
                WidgetHostAdapter.TYPE_WIDGET, RecyclerView.NO_POSITION);

        boolean moved = mCallback.onMove(recyclerView, viewHolder, target);

        assertThat(moved).isFalse();
        verify(mMockAdapter, never()).onItemMoved(anyInt(), anyInt());
    }

    @Test
    public void testOnSelectedChanged_dragState_callsActivateOverlay() {
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 3);

        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        verify(mMockAdapter).activateOverlay(3);
    }

    @Test
    public void testOnSelectedChanged_nonDragState_doesNotCallActivateOverlay() {
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 3);
        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_IDLE);
        verify(mMockAdapter, never()).activateOverlay(anyInt());
    }

    @Test
    public void testOnSelectedChanged_dragState_noPosition_doesNotCallActivateOverlay() {
        TestViewHolder viewHolder = createViewHolder(
                WidgetHostAdapter.TYPE_WIDGET, RecyclerView.NO_POSITION);

        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        verify(mMockAdapter, never()).activateOverlay(anyInt());
    }

    @Test
    public void testClearView_moved_callsDragListenerWithTrue() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);

        // Simulate drag start at 1
        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        // Simulate move to 2
        TestViewHolder target = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 2);
        mCallback.onMove(recyclerView, viewHolder, target);

        // Clear view (drag finished)
        mCallback.clearView(recyclerView, viewHolder);

        verify(mMockDragListener).onDragDropped(true);
    }

    @Test
    public void testClearView_notMoved_callsDragListenerWithFalse() {
        RecyclerView recyclerView = mock(RecyclerView.class);
        TestViewHolder viewHolder = createViewHolder(WidgetHostAdapter.TYPE_WIDGET, 1);

        // Simulate drag start at 1
        mCallback.onSelectedChanged(viewHolder, ItemTouchHelper.ACTION_STATE_DRAG);

        // Clear view without moving
        mCallback.clearView(recyclerView, viewHolder);

        verify(mMockDragListener).onDragDropped(false);
    }

    private static class TestViewHolder extends RecyclerView.ViewHolder {
        TestViewHolder(View itemView) {
            super(itemView);
        }
    }
}
