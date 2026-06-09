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
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import com.android.car.carlauncher.R

/**
 * A skeleton implementation of the Adaptive Dialer Control Bar View.
 * Displays its current measured dimensions in pixels and DP for debugging.
 *
 * NOTE: Kept separate from AdaptiveMediaControlBarView. Although structurally
 * identical during layout sweeps, their functional implementations (album art/media controls
 * vs dialer/ongoing call metadata) will diverge significantly.
 */
class AdaptiveDialerControlBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val titleTextView: TextView
    private val sizeTextView: TextView

    init {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.adaptive_control_bar_placeholder, this, true)
        titleTextView = view.findViewById(R.id.title_text_view)
        sizeTextView = view.findViewById(R.id.size_text_view)
        titleTextView.text = "Dialer Control Bar"
        sizeTextView.text = "Initializing..."
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val density = resources.displayMetrics.density
        val widthDp = (w / density).toInt()
        val heightDp = (h / density).toInt()
        sizeTextView.text = "Size: $w x $h px ($widthDp x $heightDp dp)"
    }

    fun bindDialerControls(
        viewModel: ReactiveDialerViewModel,
        lifecycleOwner: androidx.lifecycle.LifecycleOwner
    ) {
        // Stub for future dialer implementation
    }
}
