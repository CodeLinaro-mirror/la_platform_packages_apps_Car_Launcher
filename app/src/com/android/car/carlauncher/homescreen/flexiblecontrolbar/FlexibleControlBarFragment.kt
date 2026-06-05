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

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * A Fragment that hosts the Flexible Control Bar.
 */
class FlexibleControlBarFragment : Fragment() {

    private lateinit var adaptiveControlBar: AdaptiveControlBar
    private var pendingIsDialer: Boolean? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        adaptiveControlBar = AdaptiveControlBar(requireContext())
        pendingIsDialer?.let {
            adaptiveControlBar.setDialerMode(it)
            pendingIsDialer = null
        }
        return adaptiveControlBar
    }

    /**
     * Temporary helper method used by ControlBarDebugActivity to simulate toggling modes.
     */
    fun setDebugMode(isDialer: Boolean) {
        if (this::adaptiveControlBar.isInitialized) {
            adaptiveControlBar.setDialerMode(isDialer)
        } else {
            pendingIsDialer = isDialer
        }
    }
}
