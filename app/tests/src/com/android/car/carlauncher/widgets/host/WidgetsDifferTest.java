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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Unit tests for {@link WidgetsDiffer} item comparison callbacks.
 */
@RunWith(AndroidJUnit4.class)
public final class WidgetsDifferTest {

    @Test
    public void testAreItemsTheSame_mediaCards_returnsTrue() {
        WidgetItem item1 = WidgetItem.createMediaCard();
        WidgetItem item2 = WidgetItem.createMediaCard();

        assertTrue(WidgetsDiffer.DIFF_CALLBACK.areItemsTheSame(item1, item2));
    }

    @Test
    public void testAreItemsTheSame_mediaCardAndWidget_returnsFalse() {
        WidgetItem mediaCard = WidgetItem.createMediaCard();
        WidgetItem widget = WidgetItem.createWidget(123, mock(View.class));

        assertFalse(WidgetsDiffer.DIFF_CALLBACK.areItemsTheSame(mediaCard, widget));
        assertFalse(WidgetsDiffer.DIFF_CALLBACK.areItemsTheSame(widget, mediaCard));
    }

    @Test
    public void testAreItemsTheSame_widgetsWithSameId_returnsTrue() {
        View view1 = mock(View.class);
        View view2 = mock(View.class);
        WidgetItem widget1 = WidgetItem.createWidget(123, view1);
        WidgetItem widget2 = WidgetItem.createWidget(123, view2);

        assertTrue(WidgetsDiffer.DIFF_CALLBACK.areItemsTheSame(widget1, widget2));
    }

    @Test
    public void testAreItemsTheSame_widgetsWithDifferentId_returnsFalse() {
        WidgetItem widget1 = WidgetItem.createWidget(123, mock(View.class));
        WidgetItem widget2 = WidgetItem.createWidget(456, mock(View.class));

        assertFalse(WidgetsDiffer.DIFF_CALLBACK.areItemsTheSame(widget1, widget2));
    }

    @Test
    public void testAreContentsTheSame_mediaCards_returnsTrue() {
        WidgetItem item1 = WidgetItem.createMediaCard();
        WidgetItem item2 = WidgetItem.createMediaCard();

        assertTrue(WidgetsDiffer.DIFF_CALLBACK.areContentsTheSame(item1, item2));
    }

    @Test
    public void testAreContentsTheSame_widgetsWithSameView_returnsTrue() {
        View view = mock(View.class);
        WidgetItem widget1 = WidgetItem.createWidget(123, view);
        WidgetItem widget2 = WidgetItem.createWidget(123, view);

        assertTrue(WidgetsDiffer.DIFF_CALLBACK.areContentsTheSame(widget1, widget2));
    }

    @Test
    public void testAreContentsTheSame_widgetsWithDifferentView_returnsFalse() {
        WidgetItem widget1 = WidgetItem.createWidget(123, mock(View.class));
        WidgetItem widget2 = WidgetItem.createWidget(123, mock(View.class));

        assertFalse(WidgetsDiffer.DIFF_CALLBACK.areContentsTheSame(widget1, widget2));
    }
}
