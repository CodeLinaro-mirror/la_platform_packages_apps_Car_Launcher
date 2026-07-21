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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.view.View;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Unit tests for {@link WidgetSnapHelper}.
 */
@RunWith(AndroidJUnit4.class)
public final class WidgetSnapHelperTest {

    private WidgetSnapHelper mSnapHelper;
    private RecyclerView.LayoutManager mLayoutManager;

    @Before
    public void setUp() {
        mSnapHelper = new WidgetSnapHelper();
        mLayoutManager = mock(RecyclerView.LayoutManager.class);
    }

    private View createMockChildView() {
        View view = mock(View.class);
        RecyclerView.LayoutParams lp = mock(RecyclerView.LayoutParams.class);
        when(view.getLayoutParams()).thenReturn(lp);
        return view;
    }

    @Test
    public void testFindSnapView_emptyLayoutManager_returnsNull() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.getChildCount()).thenReturn(0);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertNull(snapView);
    }

    @Test
    public void testFindSnapView_vertical_snapsToClosestToTop() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();

        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 decorated top = 10, child2 decorated top = 300
        when(mLayoutManager.getDecoratedTop(child1)).thenReturn(10);
        when(mLayoutManager.getDecoratedBottom(child1)).thenReturn(250);
        when(mLayoutManager.getDecoratedTop(child2)).thenReturn(300);
        when(mLayoutManager.getDecoratedBottom(child2)).thenReturn(550);
        when(mLayoutManager.getPaddingTop()).thenReturn(0);
        when(mLayoutManager.getHeight()).thenReturn(1000);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertNotNull(snapView);
        assertSame(child1, snapView);
    }

    @Test
    public void testFindSnapView_horizontal_snapsToClosestToStart() {
        when(mLayoutManager.canScrollVertically()).thenReturn(false);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(true);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View child1 = createMockChildView();
        View child2 = createMockChildView();

        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(child2);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(child2)).thenReturn(1);

        // child1 decorated left = 15, child2 decorated left = 350
        when(mLayoutManager.getDecoratedLeft(child1)).thenReturn(15);
        when(mLayoutManager.getDecoratedRight(child1)).thenReturn(300);
        when(mLayoutManager.getDecoratedLeft(child2)).thenReturn(350);
        when(mLayoutManager.getDecoratedRight(child2)).thenReturn(600);
        when(mLayoutManager.getPaddingLeft()).thenReturn(0);
        when(mLayoutManager.getWidth()).thenReturn(1200);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertNotNull(snapView);
        assertSame(child1, snapView);
    }

    @Test
    public void testFindSnapView_vertical_scrolledToBottom_snapsToLastChild() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getChildCount()).thenReturn(2);
        when(mLayoutManager.getItemCount()).thenReturn(2);

        View child1 = createMockChildView();
        View lastChild = createMockChildView();

        when(mLayoutManager.getChildAt(0)).thenReturn(child1);
        when(mLayoutManager.getChildAt(1)).thenReturn(lastChild);
        when(mLayoutManager.getPosition(child1)).thenReturn(0);
        when(mLayoutManager.getPosition(lastChild)).thenReturn(1);

        when(mLayoutManager.getHeight()).thenReturn(800);
        when(mLayoutManager.getPaddingBottom()).thenReturn(0);
        // lastChild end = 750 <= 800 (scrolled all the way to bottom)
        when(mLayoutManager.getDecoratedBottom(lastChild)).thenReturn(750);

        View snapView = mSnapHelper.findSnapView(mLayoutManager);

        assertSame(lastChild, snapView);
    }

    @Test
    public void testCalculateDistanceToFinalSnap_vertical_returnsTopSnapDistance() {
        when(mLayoutManager.canScrollVertically()).thenReturn(true);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(false);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View targetView = createMockChildView();
        when(mLayoutManager.getPosition(targetView)).thenReturn(1);
        when(mLayoutManager.getDecoratedTop(targetView)).thenReturn(150);
        when(mLayoutManager.getPaddingTop()).thenReturn(50);

        int[] distance = mSnapHelper.calculateDistanceToFinalSnap(mLayoutManager, targetView);

        assertEquals(0, distance[0]);
        assertEquals(100, distance[1]); // 150 - 50 = 100
    }

    @Test
    public void testCalculateDistanceToFinalSnap_horizontal_returnsStartSnapDistance() {
        when(mLayoutManager.canScrollVertically()).thenReturn(false);
        when(mLayoutManager.canScrollHorizontally()).thenReturn(true);
        when(mLayoutManager.getItemCount()).thenReturn(5);

        View targetView = createMockChildView();
        when(mLayoutManager.getPosition(targetView)).thenReturn(1);
        when(mLayoutManager.getDecoratedLeft(targetView)).thenReturn(200);
        when(mLayoutManager.getPaddingLeft()).thenReturn(40);

        int[] distance = mSnapHelper.calculateDistanceToFinalSnap(mLayoutManager, targetView);

        assertEquals(160, distance[0]); // 200 - 40 = 160
        assertEquals(0, distance[1]);
    }
}
