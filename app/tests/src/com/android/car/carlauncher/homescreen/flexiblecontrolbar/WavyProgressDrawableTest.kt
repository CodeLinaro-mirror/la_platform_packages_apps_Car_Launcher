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

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock

@RunWith(AndroidJUnit4::class)
class WavyProgressDrawableTest {

    private lateinit var drawable: WavyProgressDrawable

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        drawable = WavyProgressDrawable(context)
    }

    @Test
    fun testInitialProperties() {
        assertEquals(PixelFormat.TRANSLUCENT, drawable.opacity)
        assertFalse(drawable.animate)
        assertEquals(255, drawable.alpha)
    }

    @Test
    fun testAnimate_true_setsAnimate() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            drawable.animate = true
            assertTrue(drawable.animate)
        }
    }

    @Test
    fun testAnimate_false_setsAnimate() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            drawable.animate = true
            drawable.animate = false
            assertFalse(drawable.animate)
        }
    }

    @Test
    fun testOnLevelChange_returnsTrue() {
        assertTrue(drawable.setLevel(5000))
    }

    @Test
    fun testSetColors_updatesAlphaAndDrawsWithoutError() {
        drawable.setColors(Color.RED, Color.BLUE)
        drawable.alpha = 200
        assertEquals(200, drawable.alpha)

        val canvas = mock(Canvas::class.java)
        drawable.setBounds(0, 0, 500, 50)
        drawable.setLevel(5000)
        drawable.draw(canvas)
    }

    @Test
    fun testSetTint_updatesTintAndDrawsWithoutError() {
        drawable.setTint(Color.GREEN)
        val canvas = mock(Canvas::class.java)
        drawable.setBounds(0, 0, 500, 50)
        drawable.setLevel(5000)
        drawable.draw(canvas)
    }
}
