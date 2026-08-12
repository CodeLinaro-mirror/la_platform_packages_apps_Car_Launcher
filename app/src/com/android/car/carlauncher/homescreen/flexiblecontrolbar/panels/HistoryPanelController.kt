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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels

import android.content.Context
import android.view.View
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.SimpleItemAnimator
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.source.MediaSource
import com.android.car.media.common.ui.PlaybackCardViewModel

/**
 * Controller for the Playback History panel in the flexible control bar.
 * Observes history stream directly and manages responsive adapter lifecycle.
 */
class HistoryPanelController : ScrollablePanelController(
    panelId = R.id.history_button,
    toggleButtonId = R.id.history_button,
    containerViewId = R.id.history_container,
    recyclerViewId = R.id.history_list
), MediaDataConsumerPanel {

    private var historyAdapter: ControlBarHistoryAdapter? = null
    private var cachedHistory: List<MediaSource> = emptyList()
    private var playbackCardViewModel: PlaybackCardViewModel? = null
    private var historyObserver: Observer<List<MediaSource>?>? = null

    override fun bindMediaData(
        parentView: View,
        lifecycleOwner: LifecycleOwner,
        playbackViewModel: PlaybackViewModel,
        playbackCardViewModel: PlaybackCardViewModel
    ) {
        unbind()
        this.playbackCardViewModel = playbackCardViewModel

        val adapter = ControlBarHistoryAdapter(lifecycleOwner)
        historyAdapter = adapter
        boundRecyclerView?.adapter = adapter

        val historyListObserver = Observer<List<MediaSource>?> { items ->
            cachedHistory = items ?: emptyList()
            isEnabled = cachedHistory.isNotEmpty()
            adapter.submitList(cachedHistory)
        }
        historyObserver = historyListObserver
        playbackCardViewModel.historyList.observe(lifecycleOwner, historyListObserver)
    }

    override fun onPanelOpened(context: Context, container: View, isPortrait: Boolean) {
        super.onPanelOpened(context, container, isPortrait)
        boundRecyclerView?.let { rv ->
            val animator = (rv.itemAnimator as? SimpleItemAnimator) ?: DefaultItemAnimator()
            animator.supportsChangeAnimations = false
            rv.itemAnimator = animator
            rv.adapter = historyAdapter
        }
    }

    override fun onPanelClosed() {
        boundRecyclerView?.adapter = null
        super.onPanelClosed()
    }

    private fun unbind() {
        val vm = playbackCardViewModel
        if (vm != null) {
            historyObserver?.let { vm.historyList.removeObserver(it) }
        }
        historyObserver = null
        playbackCardViewModel = null
    }
}
