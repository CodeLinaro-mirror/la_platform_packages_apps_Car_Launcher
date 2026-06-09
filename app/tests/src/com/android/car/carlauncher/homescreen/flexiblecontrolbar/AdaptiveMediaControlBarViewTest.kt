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

import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdaptiveMediaControlBarViewTest {

    @Test
    fun testInitialization_inflatesCoreLayout() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val mediaView = AdaptiveMediaControlBarView(activity)
                assertNotNull(mediaView.findViewById<View>(R.id.title))
                assertNotNull(mediaView.findViewById<View>(R.id.subtitle))
                assertNotNull(mediaView.findViewById<View>(R.id.playback_seek_bar))
            }
        }
    }

    @Test
    fun testSetMediaUiState_updatesMetadata() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val mediaView = AdaptiveMediaControlBarView(activity)
                val state = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = false,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null
                )
                mediaView.setMediaUiState(state)

                val titleView = mediaView.findViewById<TextView>(R.id.title)
                val subtitleView = mediaView.findViewById<TextView>(R.id.subtitle)

                assertEquals("Test Song", titleView.text.toString())
                assertEquals("Test Artist", subtitleView.text.toString())
            }
        }
    }
}
