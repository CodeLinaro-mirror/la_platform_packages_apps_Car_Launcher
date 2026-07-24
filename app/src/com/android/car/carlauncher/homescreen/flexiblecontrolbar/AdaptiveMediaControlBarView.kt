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
import android.graphics.Outline
import android.util.AttributeSet
import android.util.Log
import android.util.Size
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.view.isVisible
import com.android.car.apps.common.imaging.ImageBinder
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel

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
        val coreControls: View? = root.findViewById(R.id.core_controls)

        val titleView: TextView? = root.findViewById(R.id.title)
        val subtitleView: TextView? = root.findViewById(R.id.subtitle)
        val albumArtView: ImageView? = root.findViewById(R.id.album_art)
        val appIconView: ImageView? = root.findViewById(R.id.app_icon)
        val playPauseBtn: ImageButton? = root.findViewById(R.id.play_pause_button)
        val skipPrevBtn: ImageButton? = root.findViewById(R.id.playback_action_id1)
        val skipNextBtn: ImageButton? = root.findViewById(R.id.playback_action_id2)
        val responsiveSeekBar: ResponsiveSeekBar? = root.findViewById(R.id.playback_seek_bar)
        val actionPanelView: ActionPanelView? = root.findViewById(R.id.action_panel_container)
        val additionalControlsPlaceholder: View? = root.findViewById(
            R.id.additional_controls_placeholder
        )
    }

    private var activeHolder: LayoutViewHolder? = null
    private var albumArtBinder: ImageBinder<MediaItemMetadata.ArtworkRef>? = null

    private var currentLayoutResId: Int = 0
    private var stableWidth: Int = 0
    private var stableHeight: Int = 0

    var onPlayPauseClickListener: (() -> Unit)? = null
    var onSkipNextClickListener: (() -> Unit)? = null
    var onSkipPrevClickListener: (() -> Unit)? = null
    var onSeekListener: ((Double) -> Unit)? = null
    var onCardClickListener: (() -> Unit)? = null
    var onCustomActionClickListener: ((PlaybackViewModel.RawCustomPlaybackAction) -> Unit)? = null
    var onContainersChangedListener: (() -> Unit)? = null

    // Cache the last seen UI state and progress to re-bind instantly on layout swaps
    private var lastMediaUiState: MediaUiState? = null
    private var lastPlaybackProgress: PlaybackProgress? = null

    companion object {
        private const val TAG = "AdaptiveMediaControlBar"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
    }
    private val ratioTypedVal = TypedValue()

    init {
        // Constructor is kept clear of default inflations to allow dynamic layouts
    }

    /**
     * Set the active layout resource dynamically, performing lazy inflation.
     */
    private fun setLayoutResource(layoutResId: Int) {
        if (currentLayoutResId == layoutResId) return
        logDebug("setLayoutResource: Inflating layout $layoutResId")

        removeAllViews()
        activeHolder = null
        albumArtBinder = null

        val view = LayoutInflater.from(context).inflate(layoutResId, this, false)
        addView(view)

        val holder = LayoutViewHolder(view)
        activeHolder = holder

        // Re-initialize binder safely for the new album art view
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

        // Clip App Icon to circular outline dynamically
        holder.appIconView?.let { iconView ->
            iconView.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            iconView.clipToOutline = true
        }

        executeInteractiveBindings(holder)

        // Immediately apply cached state to avoid flicker
        lastMediaUiState?.let { updateHolderData(holder, it) }
        lastPlaybackProgress?.let { holder.responsiveSeekBar?.updateProgress(it) }

        updateSeekBarState(holder)

        onContainersChangedListener?.invoke()
    }

    fun setMediaUiState(uiState: MediaUiState) {
        lastMediaUiState = uiState
        val holder = activeHolder ?: return
        updateHolderData(holder, uiState)
    }

    fun setMediaProgress(progress: PlaybackProgress) {
        lastPlaybackProgress = progress
        val holder = activeHolder ?: return
        if (progress.hasTime()) {
            holder.responsiveSeekBar?.updateProgress(progress)
        }
        updateSeekBarState(holder)
    }

    fun getQueueContainer(): ViewGroup? {
        return activeHolder?.actionPanelView?.getQueueContainer()
    }

    fun getHistoryContainer(): ViewGroup? {
        return activeHolder?.actionPanelView?.getHistoryContainer()
    }

    private fun executeInteractiveBindings(holder: LayoutViewHolder) {
        holder.skipNextBtn?.setOnClickListener { onSkipNextClickListener?.invoke() }
        holder.skipPrevBtn?.setOnClickListener { onSkipPrevClickListener?.invoke() }
        holder.playPauseBtn?.setOnClickListener { onPlayPauseClickListener?.invoke() }
        this.setOnClickListener { onCardClickListener?.invoke() }
        holder.actionPanelView?.onCustomActionClicked = { action ->
            onCustomActionClickListener?.invoke(action)
        }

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

    private fun updateHolderData(holder: LayoutViewHolder, uiState: MediaUiState) {
        val hasTitle = !uiState.title.isNullOrEmpty()
        holder.titleView?.text = if (hasTitle) {
            uiState.title
        } else {
            context.getString(R.string.flexible_control_bar_default_song_title)
        }
        holder.subtitleView?.text = if (hasTitle) {
            uiState.subtitle
        } else {
            context.getString(R.string.flexible_control_bar_default_song_subtitle)
        }

        albumArtBinder?.setImage(context, uiState.artworkRef)

        holder.appIconView?.let { iconView ->
            val defaultIcon = context.getDrawable(R.drawable.ic_media)
            iconView.setImageDrawable(uiState.appIcon ?: defaultIcon)
        }

        holder.skipNextBtn?.let { setButtonEnabled(it, uiState.canSkipNext) }
        holder.skipPrevBtn?.let { setButtonEnabled(it, uiState.canSkipPrev) }
        holder.playPauseBtn?.isSelected = uiState.isPlaying
        holder.actionPanelView?.setCustomActions(uiState.customActions)
        holder.actionPanelView?.setQueueEnabled(uiState.hasQueue)
        updateSeekBarState(holder)
    }

    private fun updateSeekBarState(holder: LayoutViewHolder) {
        val seekBar = holder.responsiveSeekBar ?: return
        val progress = lastPlaybackProgress
        val hasTime = progress?.hasTime() ?: true
        val isSeekable = lastMediaUiState?.isSeekable ?: true

        if (!hasTime) {
            seekBar.visibility = View.INVISIBLE
            return
        }

        seekBar.visibility = View.VISIBLE
        val smallHeightThreshold = resources.getDimension(
            R.dimen.control_bar_portrait_small_height_threshold
        )
        val isHeightSufficient = stableHeight.toFloat() >= smallHeightThreshold
        seekBar.isInteractive = isSeekable && isHeightSufficient
    }

    /**
     * Programmatically adjusts the heights of the album art and core controls in portrait mode.
     * Workaround for a ConstraintLayout limitation where layout_constraintHeight_min="wrap" is
     * ignored for 0dp views in weighted chains, which would otherwise cause the core controls
     * bundle to collapse.
     *
     * Rules:
     * 1. Album art scales first (1:1 ratio) up to its maximum height dimension.
     * 2. Core controls bundle is protected at its dynamic minimum content height.
     * 3. Once album art reaches its maximum size, core controls stretch to fill remaining space.
     */
    private fun adjustPortraitLayout(totalHeight: Int, totalWidth: Int) {
        val holder = activeHolder ?: return
        val artView = holder.albumArtView ?: return
        val coreView = holder.coreControls ?: return
        val placeholder = holder.additionalControlsPlaceholder

        val artParams = artView.layoutParams as? ViewGroup.MarginLayoutParams
        val coreParams = coreView.layoutParams as? ViewGroup.MarginLayoutParams

        val artMarginTop = artParams?.topMargin ?: 0
        val coreMarginBottom = coreParams?.bottomMargin ?: 0

        val placeholderHeight = if (placeholder?.visibility == View.VISIBLE) {
            placeholder.layoutParams.height
        } else {
            0
        }

        val nonContentHeight = artMarginTop + coreMarginBottom + placeholderHeight
        val usableHeight = totalHeight - nonContentHeight

        // 1. Measure core controls to find its dynamic minimum height
        val coreMarginStart = coreParams?.leftMargin ?: 0
        val coreMarginEnd = coreParams?.rightMargin ?: 0
        val coreWidth = totalWidth - coreMarginStart - coreMarginEnd

        val widthSpec = MeasureSpec.makeMeasureSpec(coreWidth, MeasureSpec.EXACTLY)
        val heightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        coreView.measure(widthSpec, heightSpec)
        val minCoreHeight = coreView.measuredHeight

        // 2. Calculate target album art height
        val isArtVisible = artView.isVisible
        val targetArtHeight = if (isArtVisible) {
            val maxArt = resources.getDimensionPixelSize(R.dimen.control_bar_album_art_max_height)
            val minArt = resources.getDimensionPixelSize(R.dimen.control_bar_album_art_min_height)
            (usableHeight - minCoreHeight).coerceIn(minArt, maxArt)
        } else {
            0
        }

        // 3. Apply calculated heights safely
        if (artParams != null && artParams.height != targetArtHeight) {
            artParams.height = targetArtHeight
            artView.layoutParams = artParams
        }

        if (coreParams != null) {
            val targetCoreHeight = maxOf(0, usableHeight - targetArtHeight)
            if (coreParams.height != targetCoreHeight) {
                coreParams.height = targetCoreHeight
                coreView.layoutParams = coreParams
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            stableWidth = w
            stableHeight = h

            resources.getValue(R.dimen.control_bar_aspect_ratio_threshold, ratioTypedVal, true)
            val aspectRatioThreshold = ratioTypedVal.float

            val isPortrait = (w.toFloat() / h.toFloat()) < aspectRatioThreshold
            val targetLayoutResId = if (isPortrait) {
                R.layout.control_bar_portrait
            } else {
                R.layout.control_bar_landscape
            }

            val updateLayout = {
                if (isPortrait) {
                    applyPortraitThresholds(h.toFloat())
                    adjustPortraitLayout(h, w)
                } else {
                    applyLandscapeThresholds(w.toFloat())
                }

                val smallHeightThreshold = resources.getDimension(
                    R.dimen.control_bar_portrait_small_height_threshold
                )
                val isHeightEnough = h.toFloat() >= smallHeightThreshold
                activeHolder?.responsiveSeekBar?.isInteractive = isHeightEnough
            }

            if (currentLayoutResId != targetLayoutResId) {
                if (isAttachedToWindow) {
                    // Post inflation to the main thread to avoid IllegalStateException,
                    // as modifying the view hierarchy during an active layout pass is forbidden.
                    post {
                        if (currentLayoutResId != targetLayoutResId) {
                            setLayoutResource(targetLayoutResId)
                            currentLayoutResId = targetLayoutResId
                            updateLayout()
                        }
                    }
                } else {
                    setLayoutResource(targetLayoutResId)
                    currentLayoutResId = targetLayoutResId
                    updateLayout()
                }
            } else {
                if (isAttachedToWindow) {
                    post { updateLayout() }
                } else {
                    updateLayout()
                }
            }
        }
    }

    private fun applyPortraitThresholds(heightPx: Float) {
        val holder = activeHolder ?: return

        val smallThreshold = resources.getDimension(
            R.dimen.control_bar_portrait_small_height_threshold
        )
        val mediumThreshold = resources.getDimension(
            R.dimen.control_bar_portrait_medium_height_threshold
        )

        val appIconSpace = holder.coreControls?.findViewById<View>(R.id.app_icon_space)
        when {
            heightPx < smallThreshold -> {
                holder.albumArtView?.visibility = View.GONE
                holder.actionPanelView?.setPanelVisibility(View.GONE)
                holder.additionalControlsPlaceholder?.visibility = View.GONE
                appIconSpace?.visibility = View.VISIBLE
            }
            heightPx < mediumThreshold -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.actionPanelView?.setPanelVisibility(View.GONE)
                holder.additionalControlsPlaceholder?.visibility = View.GONE
                appIconSpace?.visibility = View.GONE
            }
            else -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.actionPanelView?.setPanelVisibility(View.VISIBLE)
                holder.additionalControlsPlaceholder?.visibility = View.VISIBLE
                appIconSpace?.visibility = View.GONE
            }
        }
    }

    private fun applyLandscapeThresholds(widthPx: Float) {
        val holder = activeHolder ?: return
        val appIconSpace = holder.coreControls?.findViewById<View>(R.id.app_icon_space)
        appIconSpace?.visibility = View.VISIBLE

        val narrowThreshold = resources.getDimension(
            R.dimen.control_bar_landscape_narrow_width_threshold
        )
        val mediumThreshold = resources.getDimension(
            R.dimen.control_bar_landscape_medium_width_threshold
        )

        when {
            widthPx < narrowThreshold -> {
                holder.albumArtView?.visibility = View.GONE
                holder.actionPanelView?.setPanelVisibility(View.GONE)
                holder.additionalControlsPlaceholder?.visibility = View.GONE
            }
            widthPx < mediumThreshold -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.actionPanelView?.setPanelVisibility(View.GONE)
                holder.additionalControlsPlaceholder?.visibility = View.GONE
            }
            else -> {
                holder.albumArtView?.visibility = View.VISIBLE
                holder.actionPanelView?.setPanelVisibility(View.VISIBLE)
                holder.additionalControlsPlaceholder?.visibility = View.VISIBLE
            }
        }
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    private fun getAspectRatioThreshold(): Float {
        val ratioTypedVal = TypedValue()
        resources.getValue(R.dimen.control_bar_aspect_ratio_threshold, ratioTypedVal, true)
        return ratioTypedVal.float
    }

    private fun setButtonEnabled(button: View, enabled: Boolean) {
        button.isEnabled = enabled
        val enabledAlpha = resources.getFloat(R.dimen.control_bar_enabled_button_alpha)
        val disabledAlpha = resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
        button.alpha = if (enabled) enabledAlpha else disabledAlpha
    }
}
