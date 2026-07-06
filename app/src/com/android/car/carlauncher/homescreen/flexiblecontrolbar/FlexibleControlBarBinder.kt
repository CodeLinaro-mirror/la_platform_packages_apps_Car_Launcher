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

import android.content.Context
import android.content.res.Resources
import android.util.Log
import android.view.MotionEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import com.android.car.media.common.ui.PlaybackHistoryController
import com.android.car.media.common.ui.PlaybackQueueController

/**
 * Clean binder class responsible for wire-up between the reactive ViewModels
 * and the switcher view (AdaptiveControlBar).
 */
class FlexibleControlBarBinder(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val view: AdaptiveControlBar,
    private val mediaViewModel: MediaViewModel,
    private val dialerViewModel: DialerViewModel,
    private val playbackViewModel: PlaybackViewModel,
    private val playbackCardViewModel: PlaybackCardViewModel
) {
    private var queueController: PlaybackQueueController? = null
    private var historyController: PlaybackHistoryController? = null

    private class ControllerLifecycle : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle = registry

        fun markCreated() { registry.currentState = Lifecycle.State.CREATED }
        fun markStarted() { registry.currentState = Lifecycle.State.STARTED }
        fun markDestroyed() { registry.currentState = Lifecycle.State.DESTROYED }
    }

    private var controllersLifecycle: ControllerLifecycle? = null

    /**
     * Cleans up resources and unregisters observers.
     * Should be called from the host fragment's onDestroyView.
     */
    fun destroy() {
        controllersLifecycle?.markDestroyed()
        controllersLifecycle = null
    }

    /**
     * Binds the ViewModels streams and user interaction listeners to the views.
     */
    fun bind() {
        setupMediaBindings()
        setupDialerBindings()
        setupQueueAndHistory()
    }

    private fun setupMediaBindings() {
        // 1. Observe Media UI State and Progress
        mediaViewModel.mediaUiStateLiveData.observe(lifecycleOwner) { state ->
            if (state != null) {
                view.mediaView.setMediaUiState(state)
            }
        }
        mediaViewModel.progressLiveData.observe(lifecycleOwner) { progress ->
            if (progress != null) {
                view.mediaView.setMediaProgress(progress)
            }
        }

        // 2. Bind Media interaction callbacks
        view.mediaView.onPlayPauseClickListener = { mediaViewModel.playPause() }
        view.mediaView.onSkipNextClickListener = { mediaViewModel.skipNext() }
        view.mediaView.onSkipPrevClickListener = { mediaViewModel.skipPrev() }
        view.mediaView.onCardClickListener = { mediaViewModel.openMediaApp(context) }
        view.mediaView.onSeekListener = { fraction -> mediaViewModel.seekTo(fraction) }
        view.mediaView.onCustomActionClickListener = { action ->
            mediaViewModel.doCustomAction(action)
        }
    }

    private fun setupDialerBindings() {
        val dialerView = view.dialerView

        dialerView.onHangUpClickListener = { dialerViewModel.disconnectCall() }
        dialerView.onMuteClickListener = {
            // Optimistic UI update: toggle the visual state immediately to mask IPC latency
            dialerView.setCallAudioState(!dialerView.isMuted)
            dialerViewModel.toggleMute()
        }
        val launchDialpad: () -> Unit = {
            dialerViewModel.openDialpad(context)
        }
        dialerView.onDialpadClickListener = launchDialpad
        dialerView.onAppIconClickListener = launchDialpad

        dialerViewModel.getDefaultDialerPackage(context)?.let { pkg ->
            try {
                val icon = context.packageManager.getApplicationIcon(pkg)
                dialerView.setAppIcon(icon)
            } catch (e: Exception) {
                logError("Failed to load default dialer app icon", e)
            }
        }

        dialerViewModel.dialerUiStateLiveData.observe(lifecycleOwner) { state ->
            if (state != null) dialerView.setDialerUiState(state)
        }

        dialerViewModel.callAudioStateLiveData.observe(lifecycleOwner) { audioState ->
            if (audioState != null) {
                @Suppress("DEPRECATION")
                dialerView.setCallAudioState(audioState.isMuted)
            }
        }

        // Observe Dialer Primary Call stream to switch active layouts.
        dialerViewModel.primaryCallLiveData.observe(lifecycleOwner) { call ->
            view.setDialerMode(call != null)
        }
    }

    private fun setupQueueAndHistory() {
        view.mediaView.onContainersChangedListener = {
            bindQueueAndHistoryControllers()
        }

        // Bind initially
        bindQueueAndHistoryControllers()
    }

    private fun bindQueueAndHistoryControllers() {
        controllersLifecycle?.markDestroyed()
        val newLifecycle = ControllerLifecycle().apply {
            markCreated()
            markStarted()
        }
        controllersLifecycle = newLifecycle

        val queueContainer = view.mediaView.getQueueContainer()
        val historyContainer = view.mediaView.getHistoryContainer()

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

        val isLandscape = queueContainer
            ?.findViewById<CarUiRecyclerViewNoScrollbar>(R.id.queue_list)
            ?.recyclerView?.layoutManager?.canScrollHorizontally() == true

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
                playbackViewModel,
                playbackCardViewModel.mediaItemsRepository,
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
                playbackCardViewModel,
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

    private fun logError(msg: String, e: Throwable? = null) {
        Log.e(TAG, msg, e)
    }

    companion object {
        private const val TAG = "FlexibleControlBarBinder"
    }
}
