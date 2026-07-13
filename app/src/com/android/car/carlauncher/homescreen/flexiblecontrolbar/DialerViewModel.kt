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

import android.app.ActivityOptions
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.car.carlauncher.R
import com.android.car.carlauncher.telecom.InCallServiceManagerProvider
import com.android.car.telephony.calling.CallComparator
import com.android.car.telephony.calling.InCallModel
import com.android.car.telephony.common.TelecomUtils
import java.util.Locale
import java.util.concurrent.CompletableFuture
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class DialerUiState(
    val name: String,
    val status: String,
    val avatar: Bitmap?,
    val call: Call?,
    val isSelfManaged: Boolean,
    val appIcon: Drawable? = null
)

/**
 * ViewModel for the Dialer Control Bar.
 * Exposes live data streams related to ongoing calls by wrapping the InCallModel.
 */
class DialerViewModel(
    application: Application,
    private val inCallModel: InCallModel,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) {

    class Factory(
        private val application: Application
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val inCallModel = InCallModel(InCallServiceManagerProvider.get(), CallComparator())
            @Suppress("UNCHECKED_CAST")
            return DialerViewModel(application, inCallModel, Dispatchers.IO) as T
        }
    }

    val primaryCallLiveData: LiveData<Call>
        get() = inCallModel.primaryCallLiveData

    // Exposes the raw audio state stream.
    val callAudioStateLiveData: LiveData<CallAudioState>
        get() = inCallModel.callAudioStateLiveData

    private var resolveJob: Job? = null

    val dialerUiStateLiveData = MediatorLiveData<DialerUiState>().apply {
        addSource(primaryCallLiveData) { call ->
            call?.let { nonNullCall ->
                resolveContactDetailsAsync(nonNullCall)
            } ?: run {
                resolveJob?.cancel()
                value = DialerUiState("", "", null, null, false)
            }
        }
    }

    private fun resolveContactDetailsAsync(call: Call) {
        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            val context = getApplication<Application>()
            val number = call.details?.handle?.schemeSpecificPart
            if (number.isNullOrEmpty()) {
                val appIcon = withContext(backgroundDispatcher) {
                    getCallingAppIcon(context, call)
                }
                if (call == primaryCallLiveData.value) {
                    val statusStr = TelecomUtils.callStateToUiString(
                        context,
                        call.details?.state ?: Call.STATE_NEW
                    )
                    dialerUiStateLiveData.value = DialerUiState(
                        context.getString(R.string.unknown),
                        statusStr,
                        null,
                        call,
                        call.details?.hasProperty(Call.Details.PROPERTY_SELF_MANAGED) ?: false,
                        appIcon
                    )
                }
                return@launch
            }

            val (displayName, bitmap, appIcon) = withContext(backgroundDispatcher) {
                val info = try {
                    TelecomUtils.getPhoneNumberInfo(context, number).await()
                } catch (e: CancellationException) {
                    throw e // Always rethrow CancellationException in coroutines
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to get phone number info asynchronously", e)
                    null
                }

                val callerName = call.details?.callerDisplayName
                val contactName = call.details?.contactDisplayName

                val initialName = callerName.takeIf { !it.isNullOrEmpty() }
                    ?: info?.displayName
                    ?: contactName.takeIf { !it.isNullOrEmpty() }
                    ?: number

                val enterpriseName = resolveEnterpriseName(context, number, initialName) ?: ""

                val tm = context.getSystemService(TelephonyManager::class.java)
                val countryIso = tm?.networkCountryIso?.takeIf { it.isNotEmpty() }
                    ?: Locale.getDefault().country

                val finalName = enterpriseName.takeUnless {
                    it == context.getString(R.string.unknown) ||
                    PhoneNumberUtils.areSamePhoneNumber(it, number, countryIso)
                } ?: ""

                val avatar = info?.avatarUri?.let { uri ->
                    try {
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(source)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (e.cause is CancellationException) throw e.cause as CancellationException
                        Log.e(TAG, "Failed to decode contact avatar", e)
                        null
                    }
                }

                val icon = getCallingAppIcon(context, call)

                Triple(finalName, avatar, icon)
            }

            if (call == primaryCallLiveData.value) {
                val statusStr = TelecomUtils.callStateToUiString(
                    context,
                    call.details?.state ?: Call.STATE_NEW
                )
                dialerUiStateLiveData.value = DialerUiState(
                    displayName,
                    statusStr,
                    bitmap,
                    call,
                    call.details?.hasProperty(Call.Details.PROPERTY_SELF_MANAGED) ?: false,
                    appIcon
                )
            }
        }
    }

    private fun resolveEnterpriseName(
        context: Context,
        number: String,
        currentName: String?
    ): String? {
        if (currentName != number && !currentName.isNullOrEmpty()) return currentName
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.ENTERPRISE_CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return try {
            context.contentResolver.query(
                uri,
                ENTERPRISE_PROJECTION,
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    currentName
                }
            } ?: currentName
        } catch (e: SecurityException) {
            Log.w(TAG, "Contact provider query denied: missing READ_CONTACTS permission", e)
            currentName
        }
    }

    fun toggleMute() {
        val currentAudioState = callAudioStateLiveData.value
        @Suppress("DEPRECATION")
        val isCurrentlyMuted = currentAudioState?.isMuted ?: false
        InCallServiceManagerProvider.get().inCallService?.setMuted(!isCurrentlyMuted)
    }

    fun disconnectCall() {
        val currentCall = primaryCallLiveData.value ?: return
        currentCall.disconnect()
    }

    private fun isCarAppCallingService(context: Context, packageName: String): Boolean {
        val intent = Intent(CAR_APP_SERVICE_INTERFACE).apply {
            setPackage(packageName)
            addCategory(CAR_APP_CATEGORY_CALLING)
        }
        return context.packageManager.queryIntentServices(
            intent,
            PackageManager.GET_RESOLVED_FILTER
        ).isNotEmpty()
    }

    private fun getIntent(context: Context): Intent? {
        val detail = primaryCallLiveData.value?.details ?: return getDefaultDialerIntent(context)

        if (!detail.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)) {
            return getDefaultDialerIntent(context)
        }

        val packageName = detail.accountHandle?.componentName?.packageName
        if (packageName.isNullOrEmpty()) {
            return null
        }

        if (isCarAppCallingService(context, packageName)) {
            return Intent().apply {
                component = ComponentName(packageName, CAR_APP_ACTIVITY_INTERFACE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }

        return context.packageManager.getLaunchIntentForPackage(packageName)
    }

    fun getDefaultDialerPackage(context: Context): String? {
        val telecomManager = context.getSystemService(TelecomManager::class.java)
        return telecomManager?.defaultDialerPackage ?: telecomManager?.systemDialerPackage
    }

    private fun getDefaultDialerIntent(context: Context): Intent? {
        val defaultDialerPackage = getDefaultDialerPackage(context)
        return defaultDialerPackage?.let {
            context.packageManager.getLaunchIntentForPackage(it)
        }
    }

    fun openDialpad(context: Context) {
        val hasActiveCall = primaryCallLiveData.value != null

        if (hasActiveCall) {
            val defaultDialerPackage = getDefaultDialerPackage(context)
            if (defaultDialerPackage == "com.android.car.dialer") {
                val intent = Intent().apply {
                    component = ComponentName(
                        "com.android.car.dialer",
                        "com.android.car.dialer.ui.activecall.InCallActivity"
                    )
                    putExtra(EXTRA_SHOW_DIALPAD, true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                val options = ActivityOptions.makeBasic()
                getLaunchDisplayIdSafely(context)?.let { options.setLaunchDisplayId(it) }
                try {
                    context.startActivity(intent, options.toBundle())
                    return
                } catch (e: ActivityNotFoundException) {
                    Log.w(TAG, "InCallActivity not found, falling back", e)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to launch InCallActivity directly", e)
                }
            }

            try {
                val telecomManager = context.getSystemService(TelecomManager::class.java)
                telecomManager?.showInCallScreen(true)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to show in-call screen with dialpad", e)
                fallbackOpenDialpad(context)
            }
        } else {
            fallbackOpenDialpad(context)
        }
    }

    private fun getLaunchDisplayIdSafely(context: Context): Int? {
        return try {
            context.display?.displayId
        } catch (e: UnsupportedOperationException) {
            null
        }
    }

    private fun fallbackOpenDialpad(context: Context) {
        val defaultDialerPackage = getDefaultDialerPackage(context)
        val intent = Intent(Intent.ACTION_DIAL).apply {
            if (defaultDialerPackage != null) {
                setPackage(defaultDialerPackage)
            }
            putExtra(EXTRA_SHOW_DIALPAD, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val options = ActivityOptions.makeBasic()
        getLaunchDisplayIdSafely(context)?.let { options.setLaunchDisplayId(it) }
        try {
            context.startActivity(intent, options.toBundle())
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Activity not found to launch dialpad", e)
        } catch (e: Exception) {
            Log.e(TAG, "Exception caught during startActivity!", e)
        }
    }

    fun getCallingAppIcon(context: Context, call: Call?): Drawable? {
        val detail = call?.details ?: return getDefaultDialerIcon(context)
        if (!detail.hasProperty(Call.Details.PROPERTY_SELF_MANAGED)) {
            return getDefaultDialerIcon(context)
        }
        val packageName = detail.accountHandle?.componentName?.packageName
            ?: return getDefaultDialerIcon(context)
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Package icon not found for package: $packageName", e)
            getDefaultDialerIcon(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get application icon for package: $packageName", e)
            getDefaultDialerIcon(context)
        }
    }

    private fun getDefaultDialerIcon(context: Context): Drawable? {
        val defaultPkg = getDefaultDialerPackage(context) ?: return null
        return try {
            context.packageManager.getApplicationIcon(defaultPkg)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Failed to get default dialer app icon for package: $defaultPkg", e)
            null
        }
    }

    fun openInCallApp(context: Context) {
        val intent = getIntent(context) ?: return
        val options = ActivityOptions.makeBasic()
        getLaunchDisplayIdSafely(context)?.let { options.setLaunchDisplayId(it) }
        try {
            context.startActivity(intent, options.toBundle())
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Activity not found to launch in-call app", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch in-call activity", e)
        }
    }

    companion object {
        private const val TAG = "DialerViewModel"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        private const val EXTRA_SHOW_DIALPAD = "show_dialpad"
        private const val CAR_APP_SERVICE_INTERFACE = "androidx.car.app.CarAppService"
        private const val CAR_APP_ACTIVITY_INTERFACE = "androidx.car.app.activity.CarAppActivity"
        private const val CAR_APP_CATEGORY_CALLING = "androidx.car.app.category.CALLING"

        private val ENTERPRISE_PROJECTION = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
    }
}

/**
 * Reusable extension function bridging Java's CompletableFuture to Kotlin coroutines cleanly.
 * Supports structured cancellation: canceling the coroutine immediately propagates cancellation
 * directly to the underlying Future, preventing thread leaks in the IO dispatcher.
 *
 * // TODO(b/530291415): Remove this custom await() bridge and legacy
 * // TelecomUtils queries once Launcher is migrated to use the new
 * // androidx.core-telecom CallIconExtension API.
 */
suspend fun <T> CompletableFuture<T>.await(): T = suspendCancellableCoroutine { cont ->
    whenComplete { result, ex ->
        if (ex != null) {
            if (cont.isActive) {
                cont.resumeWithException(ex.cause ?: ex)
            }
        } else {
            if (cont.isActive) {
                cont.resume(result)
            }
        }
    }

    cont.invokeOnCancellation {
        cancel(true)
    }
}
