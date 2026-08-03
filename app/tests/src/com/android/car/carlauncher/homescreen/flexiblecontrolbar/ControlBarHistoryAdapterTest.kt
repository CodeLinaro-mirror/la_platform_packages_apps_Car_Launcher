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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar

import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels.ControlBarHistoryAdapter
import com.android.car.media.common.source.MediaSource
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock

@RunWith(AndroidJUnit4::class)
class ControlBarHistoryAdapterTest {

    @Test
    fun testOnCreateViewHolder_portrait_appliesPortraitDimensions() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val adapter = ControlBarHistoryAdapter(activity)
                val holder = adapter.onCreateViewHolder(recyclerView, 0)

                val expectedWidth = ViewGroup.LayoutParams.MATCH_PARENT
                val expectedHeight = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_history_item_height_portrait
                )

                assertEquals(expectedWidth, holder.itemView.layoutParams.width)
                assertEquals(expectedHeight, holder.itemView.layoutParams.height)
            }
        }
    }

    @Test
    fun testOnCreateViewHolder_landscape_appliesLandscapeDimensions() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.HORIZONTAL, false)
                }
                val adapter = ControlBarHistoryAdapter(activity)
                val holder = adapter.onCreateViewHolder(recyclerView, 0)

                val expectedWidth = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_history_item_width_landscape
                )
                val expectedHeight = ViewGroup.LayoutParams.MATCH_PARENT

                assertEquals(expectedWidth, holder.itemView.layoutParams.width)
                assertEquals(expectedHeight, holder.itemView.layoutParams.height)
            }
        }
    }

    @Test
    fun testSubmitList_updatesAdapterItems() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val adapter = ControlBarHistoryAdapter(activity)
                val mockSource1 = mock(MediaSource::class.java)
                val mockSource2 = mock(MediaSource::class.java)

                adapter.submitList(listOf(mockSource1, mockSource2))
                assertEquals(2, adapter.itemCount)
            }
        }
    }

    @Test
    fun testOnViewRecycled_callsUnbindWithoutCrashing() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.theme.applyStyle(R.style.CarLauncherActivityThemeOverlay, true)
                val recyclerView = RecyclerView(activity).apply {
                    layoutManager = LinearLayoutManager(activity, RecyclerView.VERTICAL, false)
                }
                val adapter = ControlBarHistoryAdapter(activity)
                val holder = adapter.onCreateViewHolder(recyclerView, 0)
                adapter.onViewRecycled(holder)
            }
        }
    }
}
