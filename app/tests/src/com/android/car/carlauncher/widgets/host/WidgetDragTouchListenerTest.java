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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public final class WidgetDragTouchListenerTest {

    @Mock
    private RecyclerView mRecyclerView;
    @Mock
    private ItemTouchHelper mTouchHelper;
    @Mock
    private GestureDetector mGestureDetector;

    private WidgetDragTouchListener mListener;
    private AutoCloseable mCloseable;

    @Before
    public void setUp() {
        mCloseable = MockitoAnnotations.openMocks(this);
        mListener = new WidgetDragTouchListener(mRecyclerView, mTouchHelper, mGestureDetector);
    }

    @After
    public void tearDown() throws Exception {
        if (mCloseable != null) {
            mCloseable.close();
        }
    }

    @Test
    public void testOnInterceptTouchEvent_passesEventToGestureDetector() {
        MotionEvent event = mock(MotionEvent.class);
        when(event.getActionMasked()).thenReturn(MotionEvent.ACTION_MOVE);

        boolean intercepted = mListener.onInterceptTouchEvent(mRecyclerView, event);

        assertFalse("Listener should never intercept touch events", intercepted);
        verify(mGestureDetector).onTouchEvent(event);
    }

    @Test
    public void testOnInterceptTouchEvent_resetsDisallowInterceptOnActionDown() {
        mListener.setDisallowIntercept(true);
        MotionEvent event = mock(MotionEvent.class);
        when(event.getActionMasked()).thenReturn(MotionEvent.ACTION_DOWN);

        mListener.onInterceptTouchEvent(mRecyclerView, event);

        assertFalse("disallowIntercept should be reset on ACTION_DOWN",
                mListener.isDisallowIntercept());
        verify(mGestureDetector).onTouchEvent(event);
    }

    @Test
    public void testOnRequestDisallowInterceptTouchEvent_true_cancelsGestureDetector() {
        mListener.onRequestDisallowInterceptTouchEvent(true);

        assertTrue(mListener.isDisallowIntercept());
        ArgumentCaptor<MotionEvent> captor = ArgumentCaptor.forClass(MotionEvent.class);
        verify(mGestureDetector).onTouchEvent(captor.capture());
        MotionEvent capturedEvent = captor.getValue();
        assertEquals(MotionEvent.ACTION_CANCEL, capturedEvent.getActionMasked());
    }

    @Test
    public void testOnRequestDisallowInterceptTouchEvent_false_doesNotCancelGestureDetector() {
        mListener.onRequestDisallowInterceptTouchEvent(false);

        assertFalse(mListener.isDisallowIntercept());
        verify(mGestureDetector, never()).onTouchEvent(any());
    }

    @Test
    public void testOnLongPress_startsDrag_whenAllowed() {
        MotionEvent event = mock(MotionEvent.class);
        when(event.getX()).thenReturn(100f);
        when(event.getY()).thenReturn(200f);
        View childView = mock(View.class);
        RecyclerView.ViewHolder viewHolder = mock(RecyclerView.ViewHolder.class);

        when(mRecyclerView.findChildViewUnder(100f, 200f)).thenReturn(childView);
        when(mRecyclerView.getChildViewHolder(childView)).thenReturn(viewHolder);

        mListener.setDisallowIntercept(false);
        mListener.mGestureListener.onLongPress(event);

        verify(mTouchHelper).startDrag(viewHolder);
    }

    @Test
    public void testOnLongPress_doesNotStartDrag_whenDisallowed() {
        MotionEvent event = mock(MotionEvent.class);
        mListener.setDisallowIntercept(true);
        mListener.mGestureListener.onLongPress(event);

        verify(mTouchHelper, never()).startDrag(any());
    }

    @Test
    public void testOnLongPress_doesNotStartDrag_whenNoChildUnderTouch() {
        MotionEvent event = mock(MotionEvent.class);
        when(event.getX()).thenReturn(100f);
        when(event.getY()).thenReturn(200f);

        when(mRecyclerView.findChildViewUnder(100f, 200f)).thenReturn(null);

        mListener.setDisallowIntercept(false);
        mListener.mGestureListener.onLongPress(event);

        verify(mTouchHelper, never()).startDrag(any());
    }

    @Test
    public void testOnLongPress_doesNotStartDrag_whenNoViewHolderForChild() {
        MotionEvent event = mock(MotionEvent.class);
        when(event.getX()).thenReturn(100f);
        when(event.getY()).thenReturn(200f);
        View childView = mock(View.class);

        when(mRecyclerView.findChildViewUnder(100f, 200f)).thenReturn(childView);
        when(mRecyclerView.getChildViewHolder(childView)).thenReturn(null);

        mListener.setDisallowIntercept(false);
        mListener.mGestureListener.onLongPress(event);

        verify(mTouchHelper, never()).startDrag(any());
    }
}
