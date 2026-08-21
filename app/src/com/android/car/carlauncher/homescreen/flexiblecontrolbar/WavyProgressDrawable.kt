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
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.util.TypedValue
import android.view.animation.DecelerateInterpolator
import androidx.annotation.VisibleForTesting
import com.android.car.carlauncher.R
import kotlin.math.abs
import kotlin.math.cos

/**
 * A GM3-style wavy progress drawable adapted for Automotive media controls.
 *
 * Renders an active wavy progress line (sine wave) when media playback is animating,
 * which smoothly transitions to a static flat straight line when playback is paused or stopped.
 */
class WavyProgressDrawable(context: Context) : Drawable() {

    private val wavePaint = Paint()
    private val linePaint = Paint()
    private val path = Path()

    @VisibleForTesting internal var heightFraction = 0f
    private var heightAnimator: ValueAnimator? = null
    private var phaseOffset = 0f
    private var lastFrameTime = -1L

    // Horizontal length of the sine wave
    var waveLength = 0f

    // Height of each peak of the sine wave
    var lineAmplitude = 0f

    // Line speed in px per second
    var phaseSpeed = 0f

    // Progress stroke width, both for wave and solid line
    var strokeWidth = 0f
        set(value) {
            if (field == value) return
            field = value
            wavePaint.strokeWidth = value
            linePaint.strokeWidth = value
            invalidateSelf()
        }

    // Whether transition region to inactive track is enabled.
    // Default false for GM3 clean wavy-to-flat media slider.
    var transitionEnabled = false
        set(value) {
            field = value
            invalidateSelf()
        }

    init {
        wavePaint.strokeCap = Paint.Cap.ROUND
        linePaint.strokeCap = Paint.Cap.ROUND
        linePaint.style = Paint.Style.STROKE
        wavePaint.style = Paint.Style.STROKE

        val res = context.resources
        waveLength = res.getDimension(R.dimen.control_bar_seekbar_progress_wavelength)
        lineAmplitude = res.getDimension(R.dimen.control_bar_seekbar_progress_amplitude)
        phaseSpeed = res.getDimension(R.dimen.control_bar_seekbar_progress_phase)
        strokeWidth = res.getDimension(R.dimen.control_bar_seekbar_progress_stroke_width)

        val activeColor = resolveColor(context, R.attr.oemColorPrimary, Color.WHITE)
        val inactiveColor = resolveColor(context, R.attr.oemColorSecondaryContainer, Color.DKGRAY)
        setColors(activeColor, inactiveColor)
    }

    var animate: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (field) {
                lastFrameTime = SystemClock.uptimeMillis()
            }
            heightAnimator?.cancel()
            heightAnimator = ValueAnimator.ofFloat(heightFraction, if (value) 1f else 0f).apply {
                duration = if (value) ANIMATION_DURATION_START_MS else ANIMATION_DURATION_STOP_MS
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    heightFraction = it.animatedValue as Float
                    invalidateSelf()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        heightAnimator = null
                    }
                })
                start()
            }
            invalidateSelf()
        }

    override fun draw(canvas: Canvas) {
        if (animate) {
            val now = SystemClock.uptimeMillis()
            if (lastFrameTime != -1L) {
                phaseOffset += (now - lastFrameTime) / 1000f * phaseSpeed
                phaseOffset %= waveLength
            }
            lastFrameTime = now
            invalidateSelf()
        }

        val progress = level / 10_000f
        val totalWidth = bounds.width().toFloat()
        if (totalWidth <= 0f) return
        val totalProgressPx = totalWidth * progress

        val waveStart = -phaseOffset - waveLength / 2f
        val waveEnd = if (transitionEnabled) totalWidth else totalProgressPx

        val computeAmplitude: (Float, Float) -> Float = { _, sign ->
            sign * heightFraction * lineAmplitude
        }

        path.rewind()
        path.moveTo(waveStart, 0f)

        var currentX = waveStart
        var waveSign = 1f
        var currentAmp = computeAmplitude(currentX, waveSign)
        val dist = waveLength / 2f
        while (currentX < waveEnd + dist) {
            waveSign = -waveSign
            val nextX = currentX + dist
            val midX = currentX + dist / 2f
            val nextAmp = computeAmplitude(nextX, waveSign)
            path.cubicTo(midX, currentAmp, midX, nextAmp, nextX, nextAmp)
            currentAmp = nextAmp
            currentX = nextX
        }

        val clipTop = lineAmplitude + strokeWidth
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.centerY().toFloat())

        if (totalProgressPx > 0f) {
            canvas.save()
            canvas.clipRect(0f, -clipTop, totalProgressPx, clipTop)
            canvas.drawPath(path, wavePaint)
            canvas.restore()
        }

        if (totalProgressPx < totalWidth) {
            canvas.save()
            canvas.clipRect(totalProgressPx, -clipTop, totalWidth + strokeWidth, clipTop)
            if (transitionEnabled) {
                canvas.drawPath(path, linePaint)
            } else {
                canvas.drawLine(totalProgressPx, 0f, totalWidth, 0f, linePaint)
            }
            canvas.restore()
        }

        val startY = if (totalProgressPx > 0f || transitionEnabled) {
            cos(abs(waveStart) / waveLength * TWO_PI) * lineAmplitude * heightFraction
        } else {
            0f
        }
        val startPaint = if (totalProgressPx > 0f) wavePaint else linePaint
        canvas.drawPoint(0f, startY, startPaint)

        canvas.restore()
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun setColorFilter(colorFilter: ColorFilter?) {
        wavePaint.colorFilter = colorFilter
        linePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun setAlpha(alpha: Int) {
        wavePaint.alpha = alpha
        linePaint.alpha = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = wavePaint.alpha

    override fun setTint(tintColor: Int) {
        wavePaint.color = tintColor
        invalidateSelf()
    }

    override fun setTintList(tint: ColorStateList?) {
        if (tint != null) {
            wavePaint.color = tint.defaultColor
            invalidateSelf()
        }
    }

    override fun onLevelChange(level: Int): Boolean {
        invalidateSelf()
        return true
    }

    fun setColors(activeColor: Int, inactiveColor: Int) {
        wavePaint.color = activeColor
        linePaint.color = inactiveColor
        invalidateSelf()
    }

    private fun resolveColor(context: Context, attrResId: Int, defaultColor: Int): Int {
        val typedValue = TypedValue()
        return if (context.theme.resolveAttribute(attrResId, typedValue, true)) {
            if (typedValue.resourceId != 0) {
                context.getColor(typedValue.resourceId)
            } else {
                typedValue.data
            }
        } else {
            defaultColor
        }
    }

    companion object {
        private const val TWO_PI = (Math.PI * 2f).toFloat()
        private const val ANIMATION_DURATION_START_MS = 800L
        private const val ANIMATION_DURATION_STOP_MS = 550L
    }
}
