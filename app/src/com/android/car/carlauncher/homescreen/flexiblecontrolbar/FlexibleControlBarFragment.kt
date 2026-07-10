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

import android.content.res.Resources
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.MediaSessionUtils
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import com.android.car.media.common.ui.PlaybackHistoryController
import com.android.car.media.common.ui.PlaybackQueueController

/**
 * A Fragment that hosts the Flexible Control Bar.
 * Retrieves reactive ViewModels and binds them to the control bar layout.
 *
 * Note: Planned for refactoring into a custom view for the main widget host.
 * Legacy bindings (like scroll-based layout orientation) are kept intact to
 * minimize code churn in this CL.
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

    override fun onDestroyView() {
        super.onDestroyView()
        controllersLifecycle?.markDestroyed()
        controllersLifecycle = null
    }

    private fun setupMediaBindings() {
        val app = requireActivity().application
        val mode = android.car.media.CarMediaManager.MEDIA_SOURCE_MODE_PLAYBACK

        // Retrieve ViewModel instances.
        val playbackVM = PlaybackViewModel.get(app, mode)

        // Instantiate the custom media view model
        val mediaVM = ViewModelProvider(
            this,
            MediaViewModel.Factory(app, playbackVM)
        ).get(MediaViewModel::class.java)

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
        adaptiveControlBar.mediaView.onCustomActionClickListener = { action ->
            mediaVM.doCustomAction(action)
        }
        setupQueueAndHistory(playbackVM)
    }

    private fun setupDialerBindings() {
        val dialerViewModel = ViewModelProvider(
            this,
            DialerViewModel.Factory(requireActivity().application)
        ).get(DialerViewModel::class.java)
        val dialerView = adaptiveControlBar.dialerView

        dialerView.onHangUpClickListener = { dialerViewModel.disconnectCall() }
        dialerView.onMuteClickListener = {
            // Optimistic UI update: toggle the visual state immediately to mask IPC latency
            dialerView.setCallAudioState(!dialerView.isMuted)
            dialerViewModel.toggleMute()
        }
        val launchDialpad: () -> Unit = {
            dialerViewModel.openDialpad(requireContext())
        }
        dialerView.onDialpadClickListener = launchDialpad
        dialerView.onAppIconClickListener = launchDialpad

        dialerViewModel.getDefaultDialerPackage(requireContext())?.let { pkg ->
            try {
                val icon = requireContext().packageManager.getApplicationIcon(pkg)
                dialerView.setAppIcon(icon)
            } catch (e: Exception) {
                Log.e("FlexibleControlBar", "Failed to load default dialer app icon", e)
            }
        }

        dialerViewModel.dialerUiStateLiveData.observe(viewLifecycleOwner) { state ->
            if (state != null) dialerView.setDialerUiState(state)
        }

        dialerViewModel.callAudioStateLiveData.observe(viewLifecycleOwner) { audioState ->
            if (audioState != null) {
                @Suppress("DEPRECATION")
                dialerView.setCallAudioState(audioState.isMuted)
            }
        }

        // Observe Dialer Primary Call stream.
        dialerViewModel.primaryCallLiveData.observe(viewLifecycleOwner) { call ->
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

    private class ControllerLifecycle : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle = registry

        fun markCreated() { registry.currentState = Lifecycle.State.CREATED }
        fun markStarted() { registry.currentState = Lifecycle.State.STARTED }
        fun markDestroyed() { registry.currentState = Lifecycle.State.DESTROYED }
    }

    private var controllersLifecycle: ControllerLifecycle? = null
    private var queueController: PlaybackQueueController? = null
    private var historyController: PlaybackHistoryController? = null

    private fun setupQueueAndHistory(playbackVM: PlaybackViewModel) {
        val app = requireActivity().application
        val playbackCardVM = ViewModelProvider(this).get(PlaybackCardViewModel::class.java)
        if (playbackCardVM.needsInitialization()) {
            val models = MediaSessionUtils.getMediaModels(requireContext())
            playbackCardVM.init(models)
        }

        adaptiveControlBar.mediaView.onContainersChangedListener = {
            controllersLifecycle?.markDestroyed()
            bindQueueAndHistoryControllers(playbackVM, playbackCardVM)
        }

        // Bind initially
        bindQueueAndHistoryControllers(playbackVM, playbackCardVM)
    }

    private fun bindQueueAndHistoryControllers(
        playbackVM: PlaybackViewModel,
        playbackCardVM: PlaybackCardViewModel
    ) {
        val newLifecycle = ControllerLifecycle().apply {
            markCreated()
            markStarted()
        }
        controllersLifecycle = newLifecycle

        val queueContainer = adaptiveControlBar.mediaView.getQueueContainer()
        val historyContainer = adaptiveControlBar.mediaView.getHistoryContainer()

        val disallowInterceptListener = object : RecyclerView.OnItemTouchListener {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (e.action == MotionEvent.ACTION_DOWN) {
                    rv.parent.requestDisallowInterceptTouchEvent(true)
                }
                return false
            }
            override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {}
            override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}
        }

        queueContainer?.findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.queue_list
        )?.recyclerView?.addOnItemTouchListener(disallowInterceptListener)
        historyContainer?.findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.history_list
        )?.recyclerView?.addOnItemTouchListener(disallowInterceptListener)

        val isLandscape = queueContainer?.findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.queue_list
        )?.recyclerView?.layoutManager?.canScrollHorizontally() == true

        // Use distinct layout IDs for portrait and landscape items since the
        // PlaybackQueue/HistoryControllers (from car-media-common) inflate them internally.
        // We cannot dynamically override the root LayoutParams programmatically here.
        val queueLayoutId = if (isLandscape) {
            R.layout.action_panel_queue_item_landscape
        } else {
            R.layout.action_panel_queue_item_portrait
        }

        val historyLayoutId = if (isLandscape) {
            R.layout.action_panel_history_item_landscape
        } else {
            R.layout.action_panel_history_item_portrait
        }

        if (queueContainer != null) {
            queueController = PlaybackQueueController(
                queueContainer,
                Resources.ID_NULL,
                queueLayoutId,
                Resources.ID_NULL,
                newLifecycle,
                playbackVM,
                playbackCardVM.mediaItemsRepository,
                /* uxrContentLimiter = */
                null,
                /* uxrConfigurationId = */
                0
            ).apply {
                setShowTimeForActiveQueueItem(false)
                setShowIconForActiveQueueItem(false)
                setShowThumbnailForQueueItem(true)
                setShowSubtitleForQueueItem(true)
            }
        }

        if (historyContainer != null) {
            historyController = PlaybackHistoryController(
                newLifecycle,
                playbackCardVM,
                historyContainer,
                historyLayoutId,
                Resources.ID_NULL,
                /* uxrConfigurationId = */
                0
            ).apply {
                setupView()
            }
        }
    }
}
