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

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import com.android.car.apps.common.CarUiRecyclerViewNoScrollbar
import com.android.car.carlauncher.R
import com.android.car.media.common.playback.PlaybackViewModel
import java.util.ArrayList

/**
 * A custom view that encapsulates the sliding action panel, scrim, and action buttons.
 * It handles touch gestures, visibility toggling, and button selection states.
 */
class ActionPanelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val isPortrait: Boolean

    init {
        val typedArray = context.theme.obtainStyledAttributes(
            attrs,
            R.styleable.ActionPanelView,
            defStyleAttr,
            0
        )
        isPortrait = try {
            typedArray.getBoolean(R.styleable.ActionPanelView_isPortrait, false)
        } finally {
            typedArray.recycle()
        }
    }

    private var slidingPanel: View? = null
    private var dragHandle: View? = null
    private var scrim: View? = null
    private var overflowBtn: ImageButton? = null
    private var queueBtn: ImageButton? = null
    private var historyBtn: ImageButton? = null
    private var additionalControls: View? = null

    private var _isPanelOpen = false
    val isPanelOpen: Boolean
        get() = _isPanelOpen

    private var activeButtonId: Int = View.NO_ID

    private var startTouchCoord = 0f
    private var startTranslation = 0f
    private var velocityTracker: VelocityTracker? = null
    private var isDragging = false

    private val gridButtons = ArrayList<ImageButton>()
    private var customActions: List<PlaybackViewModel.RawCustomPlaybackAction> = emptyList()
    var onCustomActionClicked: ((PlaybackViewModel.RawCustomPlaybackAction) -> Unit)? = null

    fun setCustomActions(actions: List<PlaybackViewModel.RawCustomPlaybackAction>) {
        this.customActions = actions
        val hasActions = actions.isNotEmpty()
        overflowBtn?.let { setButtonEnabled(it, hasActions) }
        if (activeButtonId == R.id.overflow_button && _isPanelOpen) {
            if (!hasActions) {
                closePanel()
            } else {
                rebuildGrid()
            }
        }
    }

    fun setQueueEnabled(enabled: Boolean) {
        queueBtn?.let { setButtonEnabled(it, enabled) }
        if (!enabled && activeButtonId == R.id.queue_button && _isPanelOpen) {
            closePanel()
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        logDebug("onFinishInflate called")

        slidingPanel = findViewById(R.id.sliding_panel)
        dragHandle = findViewById(R.id.panel_drag_handle)
        scrim = findViewById(R.id.panel_scrim)
        overflowBtn = findViewById(R.id.overflow_button)
        queueBtn = findViewById(R.id.queue_button)
        historyBtn = findViewById(R.id.history_button)
        additionalControls = findViewById(R.id.additional_controls)

        overflowBtn?.let { setButtonEnabled(it, customActions.isNotEmpty()) }
        queueBtn?.let { setButtonEnabled(it, false) }

        logDebug("Views bound. slidingPanel: $slidingPanel, scrim: $scrim")

        setupListeners()
        setupItemDecorations()
    }

    private fun setupItemDecorations() {
        val queueList = findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.queue_list
        )?.recyclerView
        val historyList = findViewById<CarUiRecyclerViewNoScrollbar>(
            R.id.history_list
        )?.recyclerView

        val spacing = resources.getDimensionPixelSize(
            R.dimen.control_bar_action_panel_item_spacing
        )
        val isLandscape = !isPortrait

        queueList?.addItemDecoration(SpaceItemDecoration(spacing, isLandscape))
        historyList?.addItemDecoration(SpaceItemDecoration(spacing, isLandscape))
    }

    private fun setupListeners() {
        scrim?.setOnClickListener {
            logDebug("Scrim clicked, closing panel")
            closePanel()
        }

        val buttonClickListener = View.OnClickListener { button ->
            logDebug("Button clicked: ID = ${button.id}")
            if (_isPanelOpen && activeButtonId == button.id) {
                closePanel()
            } else {
                selectButton(button.id)
                openPanel()
            }
        }

        overflowBtn?.setOnClickListener(buttonClickListener)
        queueBtn?.setOnClickListener(buttonClickListener)
        historyBtn?.setOnClickListener(buttonClickListener)

        dragHandle?.setOnTouchListener { v, event ->
            val portrait = isPortrait
            val panel = slidingPanel ?: return@setOnTouchListener false
            fun addMovementRaw(e: MotionEvent) {
                val copy = MotionEvent.obtain(e)
                copy.setLocation(e.rawX, e.rawY)
                velocityTracker?.addMovement(copy)
                copy.recycle()
            }
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    startTouchCoord = if (portrait) event.rawY else event.rawX
                    startTranslation = if (portrait) panel.translationY else panel.translationX
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                    addMovementRaw(event)
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    addMovementRaw(event)
                    val currentCoord = if (portrait) event.rawY else event.rawX
                    val diff = currentCoord - startTouchCoord
                    val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
                    if (kotlin.math.abs(diff) > touchSlop) {
                        isDragging = true
                    }
                    if (portrait) {
                        panel.translationY = (startTranslation + diff).coerceAtLeast(0f)
                    } else {
                        panel.translationX = (startTranslation + diff).coerceAtMost(0f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    addMovementRaw(event)
                    velocityTracker?.computeCurrentVelocity(VELOCITY_UNITS_PIXELS_PER_SECOND)
                    val vc = ViewConfiguration.get(context)
                    val minFling = vc.scaledMinimumFlingVelocity.toFloat()

                    if (!isDragging && event.action == MotionEvent.ACTION_UP) {
                        if (_isPanelOpen) closePanel() else openPanel()
                        v.performClick()
                    } else {
                        val shouldClose = if (portrait) {
                            val yVel = velocityTracker?.yVelocity ?: 0f
                            if (yVel > minFling) {
                                true
                            } else if (yVel < -minFling) {
                                false
                            } else {
                                panel.translationY > panel.height * DRAG_CLOSE_THRESHOLD_PERCENTAGE
                            }
                        } else {
                            val xVel = velocityTracker?.xVelocity ?: 0f
                            if (xVel < -minFling) {
                                true
                            } else if (xVel > minFling) {
                                false
                            } else {
                                panel.translationX < -panel.width * DRAG_CLOSE_THRESHOLD_PERCENTAGE
                            }
                        }
                        if (shouldClose) {
                            closePanel()
                        } else {
                            openPanel()
                        }
                    }
                    velocityTracker?.recycle()
                    velocityTracker = null
                    isDragging = false
                    true
                }
                else -> false
            }
        }

        slidingPanel?.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val w = right - left
            val h = bottom - top
            if (!_isPanelOpen) {
                if (isPortrait) {
                    slidingPanel?.translationY = h.toFloat()
                    slidingPanel?.translationX = 0f
                } else {
                    slidingPanel?.translationX = -w.toFloat()
                    slidingPanel?.translationY = 0f
                }
                slidingPanel?.visibility = View.INVISIBLE
                scrim?.visibility = View.GONE
            }
        }
    }

    private fun selectButton(buttonId: Int) {
        activeButtonId = buttonId
        overflowBtn?.isSelected = (buttonId == R.id.overflow_button)
        queueBtn?.isSelected = (buttonId == R.id.queue_button)
        historyBtn?.isSelected = (buttonId == R.id.history_button)
        updateContainersVisibility()
        rebuildGrid()
    }

    private fun clearButtonSelection() {
        activeButtonId = View.NO_ID
        overflowBtn?.isSelected = false
        queueBtn?.isSelected = false
        historyBtn?.isSelected = false
        updateContainersVisibility()
        rebuildGrid()
    }

    private fun updateContainersVisibility() {
        val overflowContainer = findViewById<View>(R.id.overflow_container)
        val queueContainer = findViewById<View>(R.id.queue_container)
        val historyContainer = findViewById<View>(R.id.history_container)

        overflowContainer?.visibility =
            if (activeButtonId == R.id.overflow_button) View.VISIBLE else View.GONE
        queueContainer?.visibility =
            if (activeButtonId == R.id.queue_button) View.VISIBLE else View.GONE
        historyContainer?.visibility =
            if (activeButtonId == R.id.history_button) View.VISIBLE else View.GONE
    }

    fun getQueueContainer(): ViewGroup? {
        return findViewById(R.id.queue_container)
    }

    fun getHistoryContainer(): ViewGroup? {
        return findViewById(R.id.history_container)
    }

    fun openPanel() {
        val panel = slidingPanel ?: return
        val portrait = isPortrait
        val isFullyOpen = if (portrait) {
            panel.translationY == 0f
        } else {
            panel.translationX == 0f
        }

        if (_isPanelOpen && isFullyOpen) return

        logDebug("openPanel called")
        _isPanelOpen = true
        panel.visibility = View.VISIBLE
        scrim?.apply {
            if (visibility != View.VISIBLE) {
                alpha = 0f
            }
            visibility = View.VISIBLE
            animate()
                .alpha(1f)
                .setDuration(PANEL_ANIMATION_DURATION_MS)
                .start()
        }

        if (portrait) {
            panel.animate()
                .translationY(0f)
                .setDuration(PANEL_ANIMATION_DURATION_MS)
                .setListener(null)
                .start()
        } else {
            panel.animate()
                .translationX(0f)
                .setDuration(PANEL_ANIMATION_DURATION_MS)
                .setListener(null)
                .start()
        }
    }

    fun closePanel() {
        val panel = slidingPanel ?: return
        val portrait = isPortrait
        val isFullyClosed = if (portrait) {
            panel.translationY == panel.height.toFloat()
        } else {
            panel.translationX == -panel.width.toFloat()
        }

        if (!_isPanelOpen && isFullyClosed) return

        logDebug("closePanel called")
        _isPanelOpen = false

        scrim?.animate()
            ?.alpha(0f)
            ?.setDuration(PANEL_ANIMATION_DURATION_MS)
            ?.setListener(null)
            ?.start()

        overflowBtn?.isSelected = false
        queueBtn?.isSelected = false
        historyBtn?.isSelected = false

        val listener = object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (!_isPanelOpen) {
                    panel.visibility = View.GONE
                    scrim?.visibility = View.GONE
                    clearButtonSelection()
                }
            }
        }

        if (portrait) {
            panel.animate()
                .translationY(panel.height.toFloat())
                .setDuration(PANEL_ANIMATION_DURATION_MS)
                .setListener(listener)
                .start()
        } else {
            panel.animate()
                .translationX(-panel.width.toFloat())
                .setDuration(PANEL_ANIMATION_DURATION_MS)
                .setListener(listener)
                .start()
        }
    }

    /**
     * Toggles the visibility of the additional controls button group.
     * If set to GONE, the expanded action panel will be closed.
     */
    fun setPanelVisibility(visibility: Int) {
        additionalControls?.visibility = visibility
        if (visibility == View.GONE) {
            closePanel()
        }
    }

    private fun rebuildGrid() {
        val container = findViewById<FrameLayout>(R.id.overflow_container) ?: return
        container.removeAllViews()
        gridButtons.clear()

        if (activeButtonId != R.id.overflow_button) {
            return
        }

        val inflater = LayoutInflater.from(context)
        val layoutResId = if (isPortrait) {
            R.layout.action_panel_overflow_portrait
        } else {
            R.layout.action_panel_overflow_landscape
        }

        val gridView = inflater.inflate(layoutResId, container, false)
        container.addView(gridView)

        val ids = arrayOf(
            R.id.action_button_0, R.id.action_button_1, R.id.action_button_2,
            R.id.action_button_3, R.id.action_button_4, R.id.action_button_5,
            R.id.action_button_6, R.id.action_button_7, R.id.action_button_8
        )

        for (i in 0 until MAX_GRID_BUTTONS_COUNT) {
            val button = gridView.findViewById<ImageButton>(ids[i])
            if (button != null) {
                gridButtons.add(button)
            }
        }

        bindActions()
    }

    private fun bindActions() {
        val foregroundTint = context.getColorStateList(
            R.color.control_bar_media_card_panel_button_foreground
        )
        for (i in 0 until MAX_GRID_BUTTONS_COUNT) {
            val button = gridButtons.getOrNull(i) ?: continue
            val action = customActions.getOrNull(i)
            if (action != null) {
                val customAction = action.fetchDrawable(context)
                if (customAction != null) {
                    button.imageTintList = foregroundTint
                    button.setImageDrawable(customAction.mIcon)
                    setButtonEnabled(button, true)
                    button.setOnClickListener {
                        onCustomActionClicked?.invoke(action)
                    }
                } else {
                    bindPlaceholder(button)
                }
            } else {
                bindPlaceholder(button)
            }
        }
    }

    private fun bindPlaceholder(button: ImageButton) {
        button.setImageResource(R.drawable.action_placeholder)
        button.imageTintList = null
        button.isEnabled = false
        button.setOnClickListener(null)
    }

    private fun logDebug(msg: String) {
        if (DEBUG) {
            Log.d(TAG, msg)
        }
    }

    private fun setButtonEnabled(button: View, enabled: Boolean) {
        button.isEnabled = enabled
        val enabledAlpha = resources.getFloat(R.dimen.control_bar_enabled_button_alpha)
        val disabledAlpha = resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
        button.alpha = if (enabled) enabledAlpha else disabledAlpha
    }

    companion object {
        private const val TAG = "ActionPanelView"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private const val MAX_GRID_BUTTONS_COUNT = 9
        private const val PANEL_ANIMATION_DURATION_MS = 300L
        private const val VELOCITY_UNITS_PIXELS_PER_SECOND = 1000
        private const val DRAG_CLOSE_THRESHOLD_PERCENTAGE = 0.2f
    }
}

/**
 * ItemDecoration to add spacing between items in the queue and history lists.
 * This replaces layout margins to avoid measurement conflicts with fading edges (b/503116008).
 */
private class SpaceItemDecoration(
    private val space: Int,
    private val isHorizontal: Boolean
) : androidx.recyclerview.widget.RecyclerView.ItemDecoration() {
    override fun getItemOffsets(
        outRect: android.graphics.Rect,
        view: android.view.View,
        parent: androidx.recyclerview.widget.RecyclerView,
        state: androidx.recyclerview.widget.RecyclerView.State
    ) {
        if (isHorizontal) {
            if (parent.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
                outRect.left = space
            } else {
                outRect.right = space
            }
        } else {
            outRect.bottom = space
        }
    }
}
