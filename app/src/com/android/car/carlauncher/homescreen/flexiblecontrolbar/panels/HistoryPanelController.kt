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

import android.content.res.Resources
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import com.android.car.media.common.ui.PlaybackHistoryController

/**
 * Controller for the Playback History panel in the flexible control bar.
 */
class HistoryPanelController : ScrollablePanelController(
    panelId = R.id.history_button,
    toggleButtonId = R.id.history_button,
    containerViewId = R.id.history_container,
    recyclerViewId = R.id.history_list
), MediaDataConsumerPanel {
    private var historyController: PlaybackHistoryController? = null

    override fun bindMediaData(
        parentView: View,
        lifecycleOwner: LifecycleOwner,
        playbackViewModel: PlaybackViewModel,
        playbackCardViewModel: PlaybackCardViewModel
    ) {
        val container = parentView.findViewById<ViewGroup>(containerViewId) ?: return
        val isLandscape = container
            .findViewById<CarUiRecyclerViewNoScrollbar>(R.id.history_list)
            ?.recyclerView?.layoutManager?.canScrollHorizontally() == true

        val historyLayoutId = if (isLandscape) {
            R.layout.action_panel_history_item_landscape
        } else {
            R.layout.action_panel_history_item_portrait
        }

        historyController = PlaybackHistoryController(
            lifecycleOwner,
            playbackCardViewModel,
            container,
            historyLayoutId,
            Resources.ID_NULL,
            0 // uxrConfigurationId
        ).apply {
            setupView()
        }
        // Global playback history is available across sessions.
        isEnabled = true
    }
}
