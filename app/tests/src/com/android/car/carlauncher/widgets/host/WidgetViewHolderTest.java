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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Unit tests for {@link WidgetViewHolder} binding and view-hierarchy safety logic.
 */
@RunWith(AndroidJUnit4.class)
public final class WidgetViewHolderTest {

    private Context mContext;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
    }

    @Test
    public void testConstructor_withFrameLayout_succeeds() {
        FrameLayout itemView = new FrameLayout(mContext);
        WidgetViewHolder holder = new WidgetViewHolder(itemView);
        assertSame(itemView, holder.itemView);
    }

    @Test
    public void testConstructor_withNonFrameLayout_throwsClassCastException() {
        View itemView = new View(mContext);
        assertThrows(ClassCastException.class, () -> new WidgetViewHolder(itemView));
    }

    @Test
    public void testBind_addsWidgetViewToContainer() {
        FrameLayout container = new FrameLayout(mContext);
        WidgetViewHolder holder = new WidgetViewHolder(container);
        View widgetView = new View(mContext);

        holder.bind(widgetView);

        assertEquals(1, container.getChildCount());
        assertSame(widgetView, container.getChildAt(0));
        assertSame(container, widgetView.getParent());
    }

    @Test
    public void testBind_removesPreviousViewsFromContainer() {
        FrameLayout container = new FrameLayout(mContext);
        View oldView = new View(mContext);
        container.addView(oldView);
        WidgetViewHolder holder = new WidgetViewHolder(container);
        View newView = new View(mContext);

        holder.bind(newView);

        assertEquals(1, container.getChildCount());
        assertSame(newView, container.getChildAt(0));
        assertNull(oldView.getParent());
    }

    @Test
    public void testBind_detachesWidgetViewFromPreviousParent() {
        FrameLayout container = new FrameLayout(mContext);
        WidgetViewHolder holder = new WidgetViewHolder(container);

        FrameLayout previousParent = new FrameLayout(mContext);
        View widgetView = new View(mContext);
        previousParent.addView(widgetView);

        holder.bind(widgetView);

        // Verify it was detached from previous parent
        assertEquals(0, previousParent.getChildCount());
        assertNull(widgetView.getParent() == previousParent ? previousParent : null);

        // Verify it was attached to the new container
        assertEquals(1, container.getChildCount());
        assertSame(widgetView, container.getChildAt(0));
    }
}
