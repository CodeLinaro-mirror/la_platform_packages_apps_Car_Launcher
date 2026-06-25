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

package com.android.car.carlauncher;

import static com.google.common.truth.Truth.assertThat;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class WidgetHostActivityTest {

    @Test
    public void testAddWidgetView_addsToContainer() {
        int widgetId = 99;
        int index = 0;
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                LinearLayout container = activity.findViewById(R.id.widget_container);
                int initialChildCount = container.getChildCount();

                View dummyView = new View(activity);
                activity.addWidgetView(widgetId, dummyView, index);

                assertThat(container.getChildCount()).isEqualTo(initialChildCount + 1);
                FrameLayout addedContainer = (FrameLayout) container.getChildAt(index);
                assertThat(addedContainer.getChildCount()).isEqualTo(1);
                assertThat(addedContainer.getChildAt(0)).isEqualTo(dummyView);
            });
        }
    }

    @Test
    public void testRemoveWidgetView_removesFromContainer() {
        int widgetId = 99;
        int index = 0;
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                LinearLayout container = activity.findViewById(R.id.widget_container);
                View dummyView = new View(activity);

                activity.addWidgetView(widgetId, dummyView, index);

                int childCountAfterAdd = container.getChildCount();

                int removedIndex = activity.removeWidgetView(view -> view == dummyView);

                assertThat(removedIndex).isEqualTo(index);
                assertThat(container.getChildCount()).isEqualTo(childCountAfterAdd - 1);
            });
        }
    }
}
