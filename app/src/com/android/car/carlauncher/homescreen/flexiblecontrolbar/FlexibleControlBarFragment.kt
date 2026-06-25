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
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.source.MediaSourceViewModel

/**
 * A Fragment that hosts the Flexible Control Bar.
 * Retrieves reactive ViewModels and binds them to the control bar layout.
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupMediaBindings()
        setupDialerBindings()
    }

    private fun setupMediaBindings() {
        val app = requireActivity().application
        val mode = android.car.media.CarMediaManager.MEDIA_SOURCE_MODE_PLAYBACK

        // Retrieve ViewModel instances statically passing correct playback mode
        val mediaSourceVM = MediaSourceViewModel.get(app, mode)
        val playbackVM = PlaybackViewModel.get(app, mode)

        // Instantiate the custom reactive media view model
        val mediaVM = ViewModelProvider(
            this,
            ReactiveMediaViewModel.Factory(app, playbackVM, mediaSourceVM)
        ).get(ReactiveMediaViewModel::class.java)

        // 1. Observe Media UI State and Progress
        mediaVM.mediaUiStateLiveData.observe(viewLifecycleOwner) { state ->
            adaptiveControlBar.mediaView.setMediaUiState(state)
        }
        mediaVM.progressLiveData.observe(viewLifecycleOwner) { progress ->
            adaptiveControlBar.mediaView.setMediaProgress(progress)
        }

        // 2. Bind Media interaction callbacks
        adaptiveControlBar.mediaView.onPlayPauseClickListener = { mediaVM.playPause() }
        adaptiveControlBar.mediaView.onSkipNextClickListener = { mediaVM.skipNext() }
        adaptiveControlBar.mediaView.onSkipPrevClickListener = { mediaVM.skipPrev() }
        adaptiveControlBar.mediaView.onCardClickListener = {
            mediaVM.openMediaApp(requireContext())
        }
        adaptiveControlBar.mediaView.onSeekListener = { fraction -> mediaVM.seekTo(fraction) }
    }

    private fun setupDialerBindings() {
        // Instantiate the stub dialer view model
        val dialerVM = ViewModelProvider(this).get(ReactiveDialerViewModel::class.java)

        // Observe Dialer Primary Call stream to route active visibility priority
        dialerVM.primaryCallLiveData.observe(viewLifecycleOwner) { call ->
            adaptiveControlBar.setDialerMode(call != null)
        }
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
