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
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class ResponsiveSeekBarTest {

    @Test
    fun testInitialization_defaultsToInteractive() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                assertTrue(responsiveSeekBar.isInteractive)
                assertTrue(responsiveSeekBar.seekBar.isEnabled)
                assertNotNull(responsiveSeekBar.seekBar.thumb)
            }
        }
    }

    @Test
    fun testSetIsInteractive_false_disablesSeekBarAndClearsThumb() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = false

                assertFalse(responsiveSeekBar.isInteractive)
                assertFalse(responsiveSeekBar.seekBar.isEnabled)
                assertNull(responsiveSeekBar.seekBar.thumb)
            }
        }
    }

    @Test
    fun testSetIsInteractive_true_enablesSeekBarAndRestoresThumb() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = false
                responsiveSeekBar.isInteractive = true

                assertTrue(responsiveSeekBar.isInteractive)
                assertTrue(responsiveSeekBar.seekBar.isEnabled)
                assertNotNull(responsiveSeekBar.seekBar.thumb)
            }
        }
    }

    @Test
    fun testOnMeasure_widthBelowThreshold_hidesTimer() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val thresholdPx = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_seekbar_timer_width_threshold
                )
                val testWidth = thresholdPx - 10
                val testHeight = 100

                val widthSpec = View.MeasureSpec.makeMeasureSpec(
                    testWidth,
                    View.MeasureSpec.EXACTLY
                )
                val heightSpec = View.MeasureSpec.makeMeasureSpec(
                    testHeight,
                    View.MeasureSpec.EXACTLY
                )

                responsiveSeekBar.measure(widthSpec, heightSpec)

                assertEquals(View.GONE, responsiveSeekBar.timerText.visibility)
            }
        }
    }

    @Test
    fun testOnMeasure_widthAboveThreshold_showsTimer() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val thresholdPx = activity.resources.getDimensionPixelSize(
                    R.dimen.control_bar_seekbar_timer_width_threshold
                )
                val testWidth = thresholdPx + 10
                val testHeight = 100

                val widthSpec = View.MeasureSpec.makeMeasureSpec(
                    testWidth,
                    View.MeasureSpec.EXACTLY
                )
                val heightSpec = View.MeasureSpec.makeMeasureSpec(
                    testHeight,
                    View.MeasureSpec.EXACTLY
                )

                responsiveSeekBar.measure(widthSpec, heightSpec)

                assertEquals(View.VISIBLE, responsiveSeekBar.timerText.visibility)
            }
        }
    }

    @Test
    fun testUpdateProgress_updatesSeekBarAndTimerText() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                val playbackProgress = mock(PlaybackProgress::class.java)
                `when`(playbackProgress.progressFraction).thenReturn(0.45)
                `when`(playbackProgress.currentTimeText).thenReturn("1:30")
                `when`(playbackProgress.maxTimeText).thenReturn("3:20")

                // Force timerText to be visible so it gets updated
                responsiveSeekBar.timerText.visibility = View.VISIBLE

                responsiveSeekBar.updateProgress(playbackProgress)

                assertEquals(450, responsiveSeekBar.seekBar.progress) // 1000 * 0.45
                assertEquals("1:30 / 3:20", responsiveSeekBar.timerText.text.toString())
            }
        }
    }

    @Test
    fun testInitialization_hasWavyProgressDrawable() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                assertNotNull(responsiveSeekBar.wavyProgressDrawable)
                assertEquals(
                    responsiveSeekBar.wavyProgressDrawable,
                    responsiveSeekBar.seekBar.progressDrawable
                )
            }
        }
    }

    @Test
    fun testSetIsPlaying_true_enablesWaveAnimation() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = true
                responsiveSeekBar.isPlaying = true

                assertTrue(responsiveSeekBar.isPlaying)
                assertTrue(responsiveSeekBar.wavyProgressDrawable.animate)
            }
        }
    }

    @Test
    fun testSetIsPlaying_false_disablesWaveAnimation() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isInteractive = true
                responsiveSeekBar.isPlaying = true
                responsiveSeekBar.isPlaying = false

                assertFalse(responsiveSeekBar.isPlaying)
                assertFalse(responsiveSeekBar.wavyProgressDrawable.animate)
            }
        }
    }

    @Test
    fun testSetIsInteractive_false_disablesWaveAnimationEvenIfPlaying() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val responsiveSeekBar = ResponsiveSeekBar(activity)
                responsiveSeekBar.isPlaying = true
                responsiveSeekBar.isInteractive = false

                assertFalse(responsiveSeekBar.isInteractive)
                assertFalse(responsiveSeekBar.wavyProgressDrawable.animate)
            }
        }
    }
}
