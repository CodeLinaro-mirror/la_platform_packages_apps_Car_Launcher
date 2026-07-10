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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.res.Configuration;
import android.os.SystemClock;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;


import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;
import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.oem.tokens.Token;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public final class WidgetHostAdapterTest {

    private Context mContext;
    @Mock
    private HomeCardManager mMockHomeCardManager;
    @Mock
    private WidgetsDiffer mMockDiffer;
    @Mock
    private WidgetInteractionListener mMockInteractionListener;

    private WidgetHostAdapter mAdapter;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        Context appContext = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(appContext.getResources().getConfiguration());
        config.orientation = Configuration.ORIENTATION_LANDSCAPE;
        Context limitContext = appContext.createConfigurationContext(config);
        mContext = new ContextThemeWrapper(limitContext,
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(mContext);
        mAdapter = new WidgetHostAdapter(mContext, mMockHomeCardManager, mMockDiffer);
        mAdapter.setInteractionListener(mMockInteractionListener);
    }

    @Test
    public void testSetItems_delegatesToDiffer() {
        List<WidgetItem> list = List.of(new WidgetItem.HomeCardItem());
        mAdapter.setItems(list);
        verify(mMockDiffer).submitList(list);
    }

    @Test
    public void testGetItemCount_andItemViewTypes() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem();
        WidgetItem widget1 = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        WidgetItem widget2 = new WidgetItem.AppWidgetItem("config_2", 34, new View(mContext));

        List<WidgetItem> list = Arrays.asList(homeCard, widget1, widget2);
        when(mMockDiffer.getCurrentList()).thenReturn(list);

        assertEquals(3, mAdapter.getItemCount());
        assertEquals(0, mAdapter.getItemViewType(0)); // TYPE_HOME_CARD
        assertEquals(1, mAdapter.getItemViewType(1)); // TYPE_WIDGET
        assertEquals(1, mAdapter.getItemViewType(2)); // TYPE_WIDGET
    }

    @Test
    public void testOnCreateViewHolder_inflatesCorrectLayouts() {
        FrameLayout parent = new FrameLayout(mContext);

        // Verify Home Card ViewHolder inflation
        RecyclerView.ViewHolder homeHolder = mAdapter.onCreateViewHolder(parent, 0);
        assertTrue(homeHolder instanceof HomeCardViewHolder);
        assertNotNull(homeHolder.itemView.findViewById(R.id.control_bar_area));

        // Verify Widget ViewHolder inflation
        RecyclerView.ViewHolder widgetHolder = mAdapter.onCreateViewHolder(parent, 1);
        assertTrue(widgetHolder instanceof WidgetViewHolder);
        assertTrue(
                widgetHolder.itemView instanceof androidx.constraintlayout.widget.ConstraintLayout);
    }

    @Test
    public void testOnBindViewHolder_bindsWidgetView() {
        View widgetView = new View(mContext);
        WidgetItem widgetItem = new WidgetItem.AppWidgetItem("config_1", 12, widgetView);

        // Stub the differ to return our item at position 0
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(widgetItem));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.widget_container_item, null, false);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        ViewGroup widgetContainer = itemView.findViewById(R.id.widget_container);
        assertEquals(1, widgetContainer.getChildCount());
        assertEquals(widgetView, widgetContainer.getChildAt(0));
    }

    @Test
    public void testOnViewAttachedToWindow_bindsHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.control_bar_container, itemView);
        ViewGroup container = itemView.findViewById(R.id.control_bar_area);

        HomeCardViewHolder holder = new HomeCardViewHolder(container);
        assertFalse(holder.isInitialized());

        mAdapter.onViewAttachedToWindow(holder);

        assertTrue(holder.isInitialized());
        verify(mMockHomeCardManager).bindContainer(container);
    }

    @Test
    public void testOnViewAttachedToWindow_ignoresNonHomeCardViewHolders() {
        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.widget_container_item, null, false);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onViewAttachedToWindow(holder);

        verify(mMockHomeCardManager, never()).bindContainer(any());
    }

    @Test
    public void testOnViewDetachedFromWindow_unbindsHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.control_bar_container, itemView);
        ViewGroup container = itemView.findViewById(R.id.control_bar_area);

        HomeCardViewHolder holder = new HomeCardViewHolder(container);
        holder.setInitialized(true);

        mAdapter.onViewDetachedFromWindow(holder);

        assertFalse(holder.isInitialized());
        verify(mMockHomeCardManager).unbindContainer();
    }

    @Test
    public void testOnViewDetachedFromWindow_ignoresNonHomeCardViewHolders() {
        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.widget_container_item, null, false);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onViewDetachedFromWindow(holder);

        verify(mMockHomeCardManager, never()).unbindContainer();
    }

    @Test
    public void testGetItemViewType_returnsAddWidgetButton() {
        WidgetItem addButton = new WidgetItem.AddWidgetButtonItem();
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(addButton));

        assertEquals(2, mAdapter.getItemViewType(0)); // TYPE_ADD_WIDGET_BUTTON
    }

    @Test
    public void testOnCreateViewHolder_inflatesAddWidgetButton() {
        FrameLayout parent = new FrameLayout(mContext);

        RecyclerView.ViewHolder holder = mAdapter.onCreateViewHolder(parent, 2);
        // TYPE_ADD_WIDGET_BUTTON
        assertTrue(holder instanceof AddWidgetViewHolder);
    }

    @Test
    public void testOnBindViewHolder_bindsAddWidgetButtonClick() {
        WidgetItem addButton = new WidgetItem.AddWidgetButtonItem();
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(addButton));

        FrameLayout itemView = new FrameLayout(mContext);
        AddWidgetViewHolder holder = new AddWidgetViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Perform click on the item view
        itemView.performClick();

        // Verify that the listener was triggered
        verify(mMockInteractionListener).onAddWidgetClicked();
    }



    @Test
    public void testOnBindViewHolder_widgetViewLongClick_submitsUpdatedListToDiffer() {
        View widgetView = new View(mContext);
        WidgetItem widgetItem = new WidgetItem.AppWidgetItem("config_1", 12, widgetView);
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(widgetItem));

        RecyclerView recyclerView = new RecyclerView(mContext);
        recyclerView.setLayoutManager(new LinearLayoutManager(mContext));
        recyclerView.setAdapter(mAdapter);
        recyclerView.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
        recyclerView.layout(0, 0, 1000, 1000);

        // Trigger long click on the widget view itself
        widgetView.performLongClick();

        // Verify updated list (with showRemoveOverlay=true) was submitted to differ
        verify(mMockDiffer).submitList(argThat(list ->
                list.size() == 1
                        && list.get(0) instanceof WidgetItem.AppWidgetItem appWidget
                        && appWidget.showOverlay()
        ));
    }

    @Test
    public void testSetItems_preservesHomeCardOverlayState() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true); // Active overlay
        WidgetItem widget = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        List<WidgetItem> currentList = Arrays.asList(homeCard, widget);
        when(mMockDiffer.getCurrentList()).thenReturn(currentList);

        // New list from controller (without overlay state)
        WidgetItem newHomeCard = new WidgetItem.HomeCardItem(false);
        WidgetItem newWidget = new WidgetItem.AppWidgetItem("config_1", 12, new View(mContext));
        List<WidgetItem> newList = Arrays.asList(newHomeCard, newWidget);

        mAdapter.setItems(newList);

        // Verify that the list submitted to differ has HomeCard overlay active
        verify(mMockDiffer).submitList(argThat(list ->
                list.size() == 2
                        && list.get(0) instanceof WidgetItem.HomeCardItem hc
                        && hc.showOverlay()
                        && list.get(1) instanceof WidgetItem.AppWidgetItem appWidget
                        && !appWidget.showOverlay()
        ));
    }

    @Test
    public void testOnBindViewHolder_bindsHomeCardViewHolder_listeners() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true); // showOverlay = true
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(homeCard));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.control_bar_container, null, false);
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Verify overlay is visible
        View overlay = itemView.findViewById(R.id.widget_overlay);
        assertEquals(View.VISIBLE, overlay.getVisibility());

        // Perform click on move buttons
        View moveNeg = itemView.findViewById(R.id.widget_move_negative_button);
        View movePos = itemView.findViewById(R.id.widget_move_positive_button);

        assertNotNull(moveNeg);
        assertNotNull(movePos);

        moveNeg.performClick();
        verify(mMockInteractionListener).onMoveHomeCardClicked(-1);

        movePos.performClick();
        verify(mMockInteractionListener).onMoveHomeCardClicked(1);
    }

    @Test
    public void testHomeCardLongClick_submitsUpdatedListToDiffer() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(false);
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(homeCard));

        // Mock HomeCardManager to add a dummy child when binding
        View dummyChild = new View(mContext);
        org.mockito.Mockito.doAnswer(invocation -> {
            ViewGroup container = invocation.getArgument(0);
            container.addView(dummyChild);
            return null;
        }).when(mMockHomeCardManager).bindContainer(any());

        RecyclerView recyclerView = new RecyclerView(mContext);
        recyclerView.setLayoutManager(new LinearLayoutManager(mContext));
        recyclerView.setAdapter(mAdapter);

        // Force layout to bind and attach
        recyclerView.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
        recyclerView.layout(0, 0, 1000, 1000);

        // Get the inflated view (ControlBarContainer)
        View itemView = recyclerView.getChildAt(0);
        assertNotNull(itemView);

        // Dispatch ACTION_DOWN to the itemView
        long downTime = SystemClock.uptimeMillis();
        MotionEvent downEvent = MotionEvent.obtain(downTime, downTime,
                MotionEvent.ACTION_DOWN, 100, 100, 0);
        itemView.dispatchTouchEvent(downEvent);

        // Verify updated list (with showOverlay=true for HomeCard) was submitted to differ
        verify(mMockDiffer, timeout(1000)).submitList(argThat(list ->
                list.size() == 1
                        && list.get(0) instanceof WidgetItem.HomeCardItem hc
                        && hc.showOverlay()
        ));
    }

    @Test
    public void testHomeCardLongClick_withDisallowIntercept_doesNotSubmitUpdatedList() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(false);
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(homeCard));

        RecyclerView recyclerView = new RecyclerView(mContext);
        recyclerView.setLayoutManager(new LinearLayoutManager(mContext));
        recyclerView.setAdapter(mAdapter);

        // Force layout to bind and attach
        recyclerView.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
        recyclerView.layout(0, 0, 1000, 1000);

        // Get the inflated view (ControlBarContainer)
        View itemView = recyclerView.getChildAt(0);
        assertNotNull(itemView);
        assertTrue(itemView instanceof ControlBarContainer);
        ControlBarContainer container = (ControlBarContainer) itemView;

        // Dispatch ACTION_DOWN to the itemView
        long downTime = SystemClock.uptimeMillis();
        MotionEvent downEvent = MotionEvent.obtain(downTime, downTime,
                MotionEvent.ACTION_DOWN, 100, 100, 0);
        container.dispatchTouchEvent(downEvent);

        // Disallow intercept
        container.requestDisallowInterceptTouchEvent(true);

        // Wait for long press timeout
        CountDownLatch latch = new CountDownLatch(1);
        try {
            latch.await(ViewConfiguration.getLongPressTimeout() + 100, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            // ignore
        }

        // Verify updated list was NEVER submitted to differ
        verify(mMockDiffer, never()).submitList(any());
    }

    @Test
    public void testHomeCardOverlayClick_dismissesOverlay() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true); // Active overlay
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(homeCard));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.control_bar_container, null, false);
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        View overlay = itemView.findViewById(R.id.widget_overlay);
        assertNotNull(overlay);
        assertEquals(View.VISIBLE, overlay.getVisibility());

        // Click on overlay to dismiss
        overlay.performClick();

        // Verify updated list (with showOverlay=false) was submitted to differ
        verify(mMockDiffer).submitList(argThat(list ->
                list.size() == 1
                        && list.get(0) instanceof WidgetItem.HomeCardItem hc
                        && !hc.showOverlay()
        ));
    }

    @Test
    public void testHomeCardOverlay_hasCorrectSizeAfterLayout() {
        WidgetItem homeCard = new WidgetItem.HomeCardItem(true); // showOverlay = true
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(homeCard));

        View itemView = LayoutInflater.from(mContext)
                .inflate(R.layout.control_bar_container, null, false);
        HomeCardViewHolder holder = new HomeCardViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Force layout
        itemView.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
        itemView.layout(0, 0, 1000, 1000);

        View overlay = itemView.findViewById(R.id.widget_overlay);
        assertNotNull(overlay);
        assertEquals(View.VISIBLE, overlay.getVisibility());
        assertEquals(1000, overlay.getWidth());
        assertEquals(1000, overlay.getHeight());
    }
}
