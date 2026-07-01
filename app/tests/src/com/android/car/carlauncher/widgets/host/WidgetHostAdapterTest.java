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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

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

@RunWith(AndroidJUnit4.class)
public final class WidgetHostAdapterTest {

    private Context mContext;
    @Mock
    private HomeCardManager mMockHomeCardManager;
    @Mock
    private WidgetsDiffer mMockDiffer;
    @Mock
    private WidgetHostAdapter.OnAddWidgetClickListener mMockAddWidgetClickListener;

    private WidgetHostAdapter mAdapter;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mContext = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.android.car.carlauncher.test.R.style.TestActivityTheme);
        Token.applyOemTokenStyle(mContext);
        mAdapter = new WidgetHostAdapter(mContext, mMockHomeCardManager,
                mMockAddWidgetClickListener, mMockDiffer);
    }

    @Test
    public void testSetItems_delegatesToDiffer() {
        List<WidgetItem> list = List.of(new WidgetItem.MediaCardItem());
        mAdapter.setItems(list);
        verify(mMockDiffer).submitList(list);
    }

    @Test
    public void testGetItemCount_andItemViewTypes() {
        WidgetItem mediaCard = new WidgetItem.MediaCardItem();
        WidgetItem widget1 = new WidgetItem.AppWidgetItem(12, new View(mContext));
        WidgetItem widget2 = new WidgetItem.AppWidgetItem(34, new View(mContext));

        List<WidgetItem> list = Arrays.asList(mediaCard, widget1, widget2);
        when(mMockDiffer.getCurrentList()).thenReturn(list);

        assertEquals(3, mAdapter.getItemCount());
        assertEquals(0, mAdapter.getItemViewType(0)); // TYPE_MEDIA_CARD
        assertEquals(1, mAdapter.getItemViewType(1)); // TYPE_WIDGET
        assertEquals(1, mAdapter.getItemViewType(2)); // TYPE_WIDGET
    }

    @Test
    public void testOnCreateViewHolder_inflatesCorrectLayouts() {
        FrameLayout parent = new FrameLayout(mContext);

        // Verify Media Card ViewHolder inflation
        RecyclerView.ViewHolder mediaHolder = mAdapter.onCreateViewHolder(parent, 0);
        assertTrue(mediaHolder instanceof MediaCardViewHolder);
        assertNotNull(mediaHolder.itemView.findViewById(R.id.control_bar_area));

        // Verify Widget ViewHolder inflation
        RecyclerView.ViewHolder widgetHolder = mAdapter.onCreateViewHolder(parent, 1);
        assertTrue(widgetHolder instanceof WidgetViewHolder);
        assertTrue(widgetHolder.itemView instanceof FrameLayout);
    }

    @Test
    public void testOnBindViewHolder_bindsWidgetView() {
        View widgetView = new View(mContext);
        WidgetItem widgetItem = new WidgetItem.AppWidgetItem(12, widgetView);

        // Stub the differ to return our item at position 0
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(widgetItem));

        FrameLayout itemView = new FrameLayout(mContext);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Verify that the view was bound (added to the holder's container)
        assertEquals(1, itemView.getChildCount());
        assertEquals(widgetView, itemView.getChildAt(0));
    }

    @Test
    public void testOnViewAttachedToWindow_bindsHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.control_bar_container, itemView);
        ViewGroup container = itemView.findViewById(R.id.control_bar_area);

        MediaCardViewHolder holder = new MediaCardViewHolder(container);
        assertFalse(holder.isInitialized());

        mAdapter.onViewAttachedToWindow(holder);

        assertTrue(holder.isInitialized());
        verify(mMockHomeCardManager).bindContainer(container);
    }

    @Test
    public void testOnViewAttachedToWindow_ignoresNonMediaCardViewHolders() {
        FrameLayout itemView = new FrameLayout(mContext);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);

        mAdapter.onViewAttachedToWindow(holder);

        verify(mMockHomeCardManager, never()).bindContainer(any());
    }

    @Test
    public void testOnViewDetachedFromWindow_unbindsHomeCardManager() {
        FrameLayout itemView = new FrameLayout(mContext);
        View.inflate(mContext, R.layout.control_bar_container, itemView);
        ViewGroup container = itemView.findViewById(R.id.control_bar_area);

        MediaCardViewHolder holder = new MediaCardViewHolder(container);
        holder.setInitialized(true);

        mAdapter.onViewDetachedFromWindow(holder);

        assertFalse(holder.isInitialized());
        verify(mMockHomeCardManager).unbindContainer();
    }

    @Test
    public void testOnViewDetachedFromWindow_ignoresNonMediaCardViewHolders() {
        FrameLayout itemView = new FrameLayout(mContext);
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
        assertTrue(holder instanceof WidgetHostAdapter.AddWidgetViewHolder);
    }

    @Test
    public void testOnBindViewHolder_bindsAddWidgetButtonClick() {
        WidgetItem addButton = new WidgetItem.AddWidgetButtonItem();
        when(mMockDiffer.getCurrentList()).thenReturn(Collections.singletonList(addButton));

        FrameLayout itemView = new FrameLayout(mContext);
        WidgetHostAdapter.AddWidgetViewHolder holder =
                new WidgetHostAdapter.AddWidgetViewHolder(itemView);

        mAdapter.onBindViewHolder(holder, 0);

        // Perform click on the item view
        itemView.performClick();

        // Verify that the listener was triggered
        verify(mMockAddWidgetClickListener).onAddWidgetClick();
    }
}
