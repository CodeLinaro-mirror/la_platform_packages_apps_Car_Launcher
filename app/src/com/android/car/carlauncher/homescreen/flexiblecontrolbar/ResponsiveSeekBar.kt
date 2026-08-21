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
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackProgress

/**
 * A decoupled, responsive SeekBar component that encapsulates the SeekBar, progress timer text,
 * scroll touch-interception, and interactivity logic.
 *
 * It autonomously evaluates its own measured dimensions to toggle its layout heights,
 * dragger (thumb) interactivity, and timer visibility.
 */
class ResponsiveSeekBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    override fun dispatchSetPressed(pressed: Boolean) {
        // Do not dispatch pressed state to children (SeekBar) so the thumb doesn't highlight when the parent card is pressed.
    }

    val seekBar: SeekBar
    val timerText: TextView
    val wavyProgressDrawable: WavyProgressDrawable

    private val originalThumb: Drawable?
    private var onSeekBarChangeListener: SeekBar.OnSeekBarChangeListener? = null

    var isPlaying: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            wavyProgressDrawable.animate = value && isInteractive
        }

    var isInteractive: Boolean = true
        set(value) {
            field = value
            seekBar.isEnabled = value
            seekBar.thumb = if (value) originalThumb else null
            wavyProgressDrawable.animate = isPlaying && value
        }

    init {
        LayoutInflater.from(context).inflate(R.layout.responsive_seek_bar, this, true)
        seekBar = findViewById(R.id.playback_seek_bar_child)
        timerText = findViewById(R.id.playback_timer)
        wavyProgressDrawable = WavyProgressDrawable(context)
        seekBar.progressDrawable = wavyProgressDrawable
        originalThumb = seekBar.thumb

        // Disallow parent views from intercepting touch events during drag
        val touchListener = View.OnTouchListener { v, _ ->
            v.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
        seekBar.setOnTouchListener(touchListener)
    }

    fun setOnSeekBarChangeListener(listener: SeekBar.OnSeekBarChangeListener) {
        onSeekBarChangeListener = listener
        seekBar.setOnSeekBarChangeListener(listener)
    }

    fun updateProgress(progress: PlaybackProgress?) {
        if (progress == null) return

        seekBar.max = SEEK_BAR_MAX_PROGRESS

        val progressFraction = progress.progressFraction
        val calculatedProgress =
            if (progressFraction < 0) 0 else (SEEK_BAR_MAX_PROGRESS * progressFraction).toInt()
        seekBar.progress = calculatedProgress

        val currentTime = progress.currentTimeText ?: "0:00"
        val maxTime = progress.maxTimeText ?: "0:00"
        timerText.text = "$currentTime / $maxTime"
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = View.MeasureSpec.getSize(widthMeasureSpec)
        val h = View.MeasureSpec.getSize(heightMeasureSpec)

        if (w > 0 && h > 0) {
            // Evaluate timer text visibility based on current layout width threshold.
            val timerWidthThresholdPx = resources.getDimensionPixelSize(
                R.dimen.control_bar_seekbar_timer_width_threshold
            )
            val showTimer = w >= timerWidthThresholdPx
            val targetVisibility = if (showTimer) View.VISIBLE else View.GONE

            // Refinement: Only update visibility if it actually changed to prevent measure loops
            if (timerText.visibility != targetVisibility) {
                timerText.visibility = targetVisibility
            }
        }

        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    companion object {
        private const val TAG = "ResponsiveSeekBar"
        private const val SEEK_BAR_MAX_PROGRESS = 1000
    }
}
