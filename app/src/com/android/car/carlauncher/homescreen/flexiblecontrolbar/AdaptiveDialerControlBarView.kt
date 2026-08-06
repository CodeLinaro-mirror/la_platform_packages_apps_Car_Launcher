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
import android.os.SystemClock
import android.telecom.Call
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import com.android.car.carlauncher.R
import com.android.car.telephony.common.TelecomUtils
import com.google.android.material.imageview.ShapeableImageView

/**
 * View for the Adaptive Dialer Control Bar.
 * Displays contact details, active call timer, and interactive call controls.
 */
class AdaptiveDialerControlBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val enabledButtonAlpha by lazy {
        resources.getFloat(R.dimen.control_bar_enabled_button_alpha)
    }
    private val disabledButtonAlpha by lazy {
        resources.getFloat(R.dimen.control_bar_disabled_button_alpha)
    }
    private val avatarHideThresholdPx by lazy {
        resources.getDimensionPixelSize(R.dimen.control_bar_dialer_avatar_hide_threshold)
    }

    private val profileAvatar: ShapeableImageView
    private val callerName: TextView
    private val phoneNumber: TextView
    private val callDuration: Chronometer
    private val appIcon: ImageView
    private val buttonHangUp: ImageButton
    private val buttonMute: ImageButton
    private val buttonDialpad: ImageButton

    var onAppIconClickListener: (() -> Unit)? = null
    var onHangUpClickListener: (() -> Unit)? = null
    var onMuteClickListener: (() -> Unit)? = null
    var onDialpadClickListener: (() -> Unit)? = null
    var onCardClickListener: (() -> Unit)? = null

    init {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.adaptive_dialer_control_bar, this, true)

        profileAvatar = view.findViewById(R.id.profile_avatar)
        callerName = view.findViewById(R.id.caller_name)
        phoneNumber = view.findViewById(R.id.phone_number)
        callDuration = view.findViewById(R.id.call_duration)
        appIcon = view.findViewById(R.id.app_icon)
        buttonHangUp = view.findViewById(R.id.button_hang_up)
        buttonMute = view.findViewById(R.id.button_mute)
        buttonDialpad = view.findViewById(R.id.button_dialpad)

        appIcon.setOnClickListener { onAppIconClickListener?.invoke() }
        buttonHangUp.setOnClickListener { onHangUpClickListener?.invoke() }
        buttonMute.setOnClickListener { onMuteClickListener?.invoke() }
        buttonDialpad.setOnClickListener { onDialpadClickListener?.invoke() }
        this.setOnClickListener { onCardClickListener?.invoke() }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = View.MeasureSpec.getSize(heightMeasureSpec)
        if (h < avatarHideThresholdPx) {
            profileAvatar.visibility = View.GONE
        } else {
            profileAvatar.visibility = View.VISIBLE
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    fun setAppIcon(icon: Drawable?) {
        appIcon.setImageDrawable(icon)
    }

    val isMuted: Boolean
        get() = buttonMute.isSelected

    fun setCallAudioState(isMuted: Boolean) {
        buttonMute.isSelected = isMuted
    }

    fun setDialerUiState(state: DialerUiState) {
        val rawNumber = state.call?.details?.handle?.schemeSpecificPart
        // Unknown caller
        if (state.name.isEmpty()) {
            callerName.visibility = View.VISIBLE
            if (rawNumber != null) {
                callerName.text = TelecomUtils.getFormattedNumber(context, rawNumber)
            } else {
                callerName.text = state.status
            }
            phoneNumber.visibility = View.GONE
            phoneNumber.text = ""
        } else {
            // Known caller
            callerName.visibility = View.VISIBLE
            callerName.text = state.name

            phoneNumber.visibility = View.VISIBLE
            if (rawNumber != null && state.name != rawNumber) {
                phoneNumber.text = TelecomUtils.getFormattedNumber(context, rawNumber)
            } else {
                phoneNumber.text = state.status
            }
        }

        // Set avatar image
        if (state.avatar != null) {
            profileAvatar.setImageBitmap(state.avatar)
        } else {
            val initials = if (state.name.isEmpty()) {
                ""
            } else {
                TelecomUtils.getInitials(state.name)
            }
            val placeholderDrawable = TelecomUtils.createLetterTile(
                context,
                initials,
                state.name
            )
            profileAvatar.setImageDrawable(placeholderDrawable)
        }

        // Bind active call chronometer timer
        val details = state.call?.details
        if (details != null && details.state == Call.STATE_ACTIVE) {
            callDuration.visibility = View.VISIBLE
            val connectTime = details.connectTimeMillis
            val elapsedMillis = System.currentTimeMillis() - connectTime
            callDuration.base = SystemClock.elapsedRealtime() - elapsedMillis
            callDuration.start()
        } else {
            callDuration.stop()
            callDuration.visibility = View.GONE
        }

        setButtonEnabled(buttonDialpad, !state.isSelfManaged)
        setAppIcon(state.appIcon)
    }

    private fun setButtonEnabled(button: View, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) enabledButtonAlpha else disabledButtonAlpha
    }

    companion object {
        private const val TAG = "AdaptiveDialerView"
    }
}
