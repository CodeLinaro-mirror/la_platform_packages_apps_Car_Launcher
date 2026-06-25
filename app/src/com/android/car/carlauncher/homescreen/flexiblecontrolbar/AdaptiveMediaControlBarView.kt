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
import android.util.Log
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import com.android.car.apps.common.imaging.ImageBinder
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress

/**
 * Size-aware custom layout panel displaying Media updates.
 *
 * Core layout implementation: Inflates control_bar_core.xml by default
 * and binds metadata and seek progress streams. Null-safely binds buttons
 * and album art to remain compatible with parent orientation containers.
 */
class AdaptiveMediaControlBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // Encapsulates all view references for a single layout root
    private class LayoutViewHolder(val root: View) {
        val titleView: TextView? = root.findViewById(R.id.title)
        val subtitleView: TextView? = root.findViewById(R.id.subtitle)

        // Note: Album art and playback action buttons are not defined in control_bar_core.xml,
        // but are resolved null-safely here as they are populated by parent orientation-specific
        // wrapper layouts in b/518914398.
        val albumArtView: ImageView? = root.findViewById(R.id.album_art)
        val appIconView: ImageView? = root.findViewById(R.id.app_icon)
        val playPauseBtn: ImageButton? = root.findViewById(R.id.play_pause_button)
        val skipPrevBtn: ImageButton? = root.findViewById(R.id.playback_action_id1)
        val skipNextBtn: ImageButton? = root.findViewById(R.id.playback_action_id2)
        val responsiveSeekBar: ResponsiveSeekBar? = root.findViewById(R.id.playback_seek_bar)
    }

    private var activeHolder: LayoutViewHolder? = null
    private var albumArtBinder: ImageBinder<MediaItemMetadata.ArtworkRef>? = null

    var onPlayPauseClickListener: (() -> Unit)? = null
    var onSkipNextClickListener: (() -> Unit)? = null
    var onSkipPrevClickListener: (() -> Unit)? = null
    var onSeekListener: ((Double) -> Unit)? = null
    var onCardClickListener: (() -> Unit)? = null

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    init {
        // Inflate core layout by default
        val view = LayoutInflater.from(context).inflate(R.layout.control_bar_core, this, true)
        val holder = LayoutViewHolder(view)
        activeHolder = holder

        // Initialize binder safely if album art view is present
        holder.albumArtView?.let { artView ->
            val max = resources.getInteger(
                com.android.car.media.common.R.integer.media_items_bitmap_max_size_px
            )
            albumArtBinder = ImageBinder(
                ImageBinder.PlaceholderType.FOREGROUND,
                Size(max, max)
            ) { drawable ->
                artView.setImageDrawable(drawable)
            }
        }
        executeInteractiveBindings(holder)
    }

    fun setMediaUiState(uiState: MediaUiState) {
        val holder = activeHolder ?: return
        updateHolderData(holder, uiState)
    }

    fun setMediaProgress(progress: PlaybackProgress) {
        activeHolder?.responsiveSeekBar?.updateProgress(progress)
    }

    private fun executeInteractiveBindings(holder: LayoutViewHolder) {
        holder.skipNextBtn?.setOnClickListener { onSkipNextClickListener?.invoke() }
        holder.skipPrevBtn?.setOnClickListener { onSkipPrevClickListener?.invoke() }
        holder.playPauseBtn?.setOnClickListener { onPlayPauseClickListener?.invoke() }
        this.setOnClickListener { onCardClickListener?.invoke() }

        val touchListener = View.OnTouchListener { v, _ ->
            v.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
        holder.skipNextBtn?.setOnTouchListener(touchListener)
        holder.skipPrevBtn?.setOnTouchListener(touchListener)
        holder.playPauseBtn?.setOnTouchListener(touchListener)

        holder.responsiveSeekBar?.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {}
                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    seekBar?.parent?.requestDisallowInterceptTouchEvent(true)
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val progressVal = seekBar?.progress ?: return
                    val maxVal = seekBar.max
                    if (maxVal > 0) {
                        val fraction = progressVal.toDouble() / maxVal.toDouble()
                        onSeekListener?.invoke(fraction)
                    }
                }
            }
        )
    }

    private fun updateHolderData(
        holder: LayoutViewHolder,
        uiState: MediaUiState
    ) {
        holder.titleView?.text = uiState.title ?: ""
        holder.subtitleView?.text = uiState.subtitle ?: ""

        // Bind album art safely if binder is present
        albumArtBinder?.setImage(context, uiState.artworkRef)

        // Bind circular App Icon safely with fallback if app icon view is present
        holder.appIconView?.let { iconView ->
            val defaultIcon = context.getDrawable(R.drawable.ic_media)
            iconView.setImageDrawable(uiState.appIcon ?: defaultIcon)
        }

        // Bind actions safely
        holder.skipNextBtn?.isEnabled = uiState.canSkipNext
        holder.skipPrevBtn?.isEnabled = uiState.canSkipPrev
        holder.playPauseBtn?.isSelected = uiState.isPlaying
    }

    companion object {
        private const val TAG = "AdaptiveMediaControlBar"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
    }
}
