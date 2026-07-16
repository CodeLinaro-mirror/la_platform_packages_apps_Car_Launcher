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
import androidx.lifecycle.ViewModelProvider
import com.android.car.carlauncher.MediaSessionUtils
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel

/**
 * A Fragment that hosts the Flexible Control Bar.
 * Retrieves reactive ViewModels and binds them to the control bar layout.
 */
class FlexibleControlBarFragment : Fragment() {

    private lateinit var adaptiveControlBar: AdaptiveControlBar
    private lateinit var binder: FlexibleControlBarBinder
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupBindings()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (this::binder.isInitialized) {
            binder.destroy()
        }
    }

    private fun setupBindings() {
        val app = requireActivity().application
        val mode = android.car.media.CarMediaManager.MEDIA_SOURCE_MODE_PLAYBACK

        // Retrieve ViewModel instances.
        val playbackVM = PlaybackViewModel.get(app, mode)

        val mediaVM = ViewModelProvider(
            this,
            MediaViewModel.Factory(app, playbackVM)
        ).get(MediaViewModel::class.java)

        val dialerVM = ViewModelProvider(
            this,
            DialerViewModel.Factory(app)
        ).get(DialerViewModel::class.java)

        val playbackCardVM = ViewModelProvider(this).get(PlaybackCardViewModel::class.java)
        if (playbackCardVM.needsInitialization()) {
            val models = MediaSessionUtils.getMediaModels(requireContext())
            playbackCardVM.init(models)
        }

        binder = FlexibleControlBarBinder(
            requireContext(),
            viewLifecycleOwner,
            adaptiveControlBar,
            mediaVM,
            dialerVM,
            playbackVM,
            playbackCardVM
        )
        binder.bind()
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
