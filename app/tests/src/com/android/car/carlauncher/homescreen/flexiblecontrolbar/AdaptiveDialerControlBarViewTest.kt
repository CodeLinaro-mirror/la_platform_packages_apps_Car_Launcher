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

import android.net.Uri
import android.telecom.Call
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.mockito.junit.MockitoJUnit
import org.mockito.junit.MockitoRule

@RunWith(AndroidJUnit4::class)
class AdaptiveDialerControlBarViewTest {

    @get:Rule
    val mockitoRule: MockitoRule = MockitoJUnit.rule()

    @Test
    fun testDialerBinding_displaysCallerDetails_inIsolation() {
        // Launch the generic TestActivity registered in the test manifest
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView
            lateinit var testLifecycleOwner: TestLifecycleOwner

            scenario.onActivity { activity ->
                testLifecycleOwner = TestLifecycleOwner()
                dialerControlBarView = AdaptiveDialerControlBarView(activity)

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                // Overwrite the content view completely to isolate the view under test
                activity.setContentView(dialerControlBarView, params)
            }

            // Create fake caller details
            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            val uri = Uri.fromParts("tel", "5551234", null)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.handle).thenReturn(uri)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            // Push State update on Main thread
            scenario.onActivity {
                dialerControlBarView.setDialerUiState(DialerUiState(
                    name = "Alice Smith",
                    status = "Ongoing Call",
                    avatar = null,
                    call = mockCall,
                    isSelfManaged = false
                ))
            }

            // Verify view displays caller details
            scenario.onActivity {
                val nameTextView = dialerControlBarView.findViewById<TextView>(R.id.caller_name)
                val numberTextView = dialerControlBarView.findViewById<TextView>(R.id.phone_number)

                assertNotNull(nameTextView)
                assertEquals("Alice Smith", nameTextView.text.toString())
                assertEquals(View.VISIBLE, nameTextView.visibility)

                assertNotNull(numberTextView)
                assertEquals("555-1234", numberTextView.text.toString())
                assertEquals(View.VISIBLE, numberTextView.visibility)
            }
        }
    }

    @Test
    fun testDynamicResizing_avatarVisibilityTogglesWithHeight_inIsolation() {
        // Launch the generic TestActivity registered in the test manifest
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView
            lateinit var testLifecycleOwner: TestLifecycleOwner
            lateinit var avatarView: View
            var hideThresholdPx = 0

            scenario.onActivity { activity ->
                testLifecycleOwner = TestLifecycleOwner()
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                avatarView = dialerControlBarView.findViewById(R.id.profile_avatar)
                assertNotNull(avatarView)

                val density = activity.resources.displayMetrics.density
                hideThresholdPx = (240 * density).toInt()

                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    hideThresholdPx + 100 // Init with height above hide threshold
                )
                // Overwrite the content view completely to isolate the view under test
                activity.setContentView(dialerControlBarView, params)
            }

            // 1. Initial State: height is above threshold, avatar should be VISIBLE
            scenario.onActivity {
                assertEquals(View.VISIBLE, avatarView.visibility)
            }

            // 2. Change height to below threshold (240dp - 50)
            scenario.onActivity {
                val params = dialerControlBarView.layoutParams
                params.height = hideThresholdPx - 50
                dialerControlBarView.layoutParams = params
                dialerControlBarView.requestLayout()
            }

            // Verify avatar becomes GONE inside onSizeChanged
            scenario.onActivity {
                assertEquals(View.GONE, avatarView.visibility)
            }

            // 3. Change height back to above threshold (240dp + 100)
            scenario.onActivity {
                val params = dialerControlBarView.layoutParams
                params.height = hideThresholdPx + 100
                dialerControlBarView.layoutParams = params
                dialerControlBarView.requestLayout()
            }

            // Verify avatar becomes VISIBLE again
            scenario.onActivity {
                assertEquals(View.VISIBLE, avatarView.visibility)
            }
        }
    }

    @Test
    fun testDialerBinding_selfManagedCall_disablesDialpad() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(dialerControlBarView, params)
            }

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(DialerUiState(
                    name = "Alice Smith",
                    status = "Ongoing Call",
                    avatar = null,
                    call = mockCall,
                    isSelfManaged = true
                ))
            }

            scenario.onActivity {
                val dialpadButton = dialerControlBarView.findViewById<View>(R.id.button_dialpad)
                assertNotNull(dialpadButton)
                assertFalse(dialpadButton.isEnabled)
            }
        }
    }

    @Test
    fun testDialerBinding_standardCall_enablesDialpad() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            lateinit var dialerControlBarView: AdaptiveDialerControlBarView

            scenario.onActivity { activity ->
                dialerControlBarView = AdaptiveDialerControlBarView(activity)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                activity.setContentView(dialerControlBarView, params)
            }

            val mockCall = mock(Call::class.java)
            val mockDetails = mock(Call.Details::class.java)
            `when`(mockCall.details).thenReturn(mockDetails)
            `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)

            scenario.onActivity {
                dialerControlBarView.setDialerUiState(DialerUiState(
                    name = "Alice Smith",
                    status = "Ongoing Call",
                    avatar = null,
                    call = mockCall,
                    isSelfManaged = false
                ))
            }

            scenario.onActivity {
                val dialpadButton = dialerControlBarView.findViewById<View>(R.id.button_dialpad)
                assertNotNull(dialpadButton)
                org.junit.Assert.assertTrue(dialpadButton.isEnabled)
            }
        }
    }

    private class TestLifecycleOwner : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply {
            currentState = Lifecycle.State.RESUMED
        }
        override val lifecycle: Lifecycle
            get() = registry
    }
}
