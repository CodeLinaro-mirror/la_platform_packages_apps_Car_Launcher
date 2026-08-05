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

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdditionalControlsViewTest {

    @Test
    fun testInitialization_viewsAreConfigured() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
            }

            scenario.onActivity {
                assertNotNull(scrim)
                assertEquals(View.GONE, scrim?.visibility)
                assertFalse(panelView.isPanelOpen)
            }
        }
    }

    @Test
    fun testButtonClick_opensPanelAndSelectsButton() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null
            var queueBtn: ImageButton? = null
            var historyBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                queueBtn = rootView.findViewById(R.id.queue_button)
                historyBtn = rootView.findViewById(R.id.history_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick()
            }

            scenario.onActivity {
                assertTrue(panelView.isPanelOpen)
                assertEquals(View.VISIBLE, scrim?.visibility)
                assertTrue(overflowBtn?.isSelected ?: false)
                assertFalse(queueBtn?.isSelected ?: true)
                assertFalse(historyBtn?.isSelected ?: true)
            }
        }
    }

    @Test
    fun testActiveButtonClick_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick() // open
                overflowBtn?.performClick() // close
            }

            scenario.onActivity {
                assertFalse(panelView.isPanelOpen)
                assertEquals(View.GONE, scrim?.visibility)
                assertFalse(overflowBtn?.isSelected ?: true)
            }
        }
    }

    @Test
    fun testScrimClick_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick() // open
                scrim?.performClick() // close
            }

            scenario.onActivity {
                assertFalse(panelView.isPanelOpen)
                assertEquals(View.GONE, scrim?.visibility)
                assertFalse(overflowBtn?.isSelected ?: true)
            }
        }
    }

    @Test
    fun testButtonClick_switchesActiveButton() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            var scrim: View? = null
            var overflowBtn: ImageButton? = null
            var queueBtn: ImageButton? = null

            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                overflowBtn = rootView.findViewById(R.id.overflow_button)
                queueBtn = rootView.findViewById(R.id.queue_button)
                scrim = rootView.findViewById(R.id.panel_scrim)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick() // open with overflow
                queueBtn?.performClick() // switch to queue
            }

            scenario.onActivity {
                assertTrue(panelView.isPanelOpen)
                assertEquals(View.VISIBLE, scrim?.visibility)
                assertFalse(overflowBtn?.isSelected ?: true)
                assertTrue(queueBtn?.isSelected ?: false)
            }
        }
    }

    @Test
    fun testPanelControllers_containsDefaultPanels() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                val panelView = rootView.findViewById<AdditionalControlsView>(
                    R.id.additional_controls_view
                )
                assertNotNull(panelView.panelControllers)
                assertEquals(3, panelView.panelControllers.size)

                val ids = panelView.panelControllers.map { it.panelId }
                assertTrue(ids.contains(R.id.overflow_button))
                assertTrue(ids.contains(R.id.queue_button))
                assertTrue(ids.contains(R.id.history_button))
            }
        }
    }

    @Test
    fun testSetPanelVisibility_gone_closesPanel() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var panelView: AdditionalControlsView
            scenario.onActivity { activity ->
                val rootView = LayoutInflater.from(
                    activity
                ).inflate(R.layout.control_bar_portrait, null, false)
                val overflowBtn = rootView.findViewById<ImageButton>(R.id.overflow_button)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(rootView, params)

                panelView = rootView.findViewById(R.id.additional_controls_view)
                overflowBtn?.performClick()
            }

            scenario.onActivity {
                assertTrue(panelView.isPanelOpen)
                panelView.visibility = View.GONE
                assertFalse(panelView.isPanelOpen)
            }
        }
    }
}
