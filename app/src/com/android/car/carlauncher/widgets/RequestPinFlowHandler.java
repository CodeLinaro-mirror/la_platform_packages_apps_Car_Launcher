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

package com.android.car.carlauncher.widgets;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.VisibleForTesting;

import com.android.car.carlauncher.R;
import com.android.car.ui.AlertDialogBuilder;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

/**
 * Helper class that handles the manual widget pinning flow for CarLauncher,
 * including showing the OEM confirmation dialog and coordinating with PinForwarderActivity.
 */
public class RequestPinFlowHandler extends BroadcastReceiver {
    private static final String TAG = "RequestPinFlowHandler";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    private static final String ACTION_MANUAL_PIN_SUFFIX = ".ACTION_MANUAL_PIN_WIDGET";
    private static final String EXTRA_RESPONSE_ACCEPTED = "response_accepted";
    private static final String EXTRA_APPWIDGET_PROVIDER = "appwidget_provider";
    private static final String EXTRA_REPLY_PENDING_INTENT = "reply_pending_intent";

    /**
     * Request code used when starting the widget configuration activity for result.
     */
    public static final int REQUEST_CONFIGURE = 101;

    @VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
    static final String PERMISSION_REQUEST_PIN_WIDGET =
            "com.android.car.carlauncher.permission.REQUEST_PIN_WIDGET";

    private final Activity mActivity;
    private final AppWidgetManager mAppWidgetManager;
    private final AppWidgetHost mAppWidgetHost;
    private final WidgetRepository mRepository;
    private final String mDialogTitle;
    private final String mDialogAddButtonText;
    private final String mDialogCancelButtonText;

    private static class PinRequest {
        final ComponentName mProvider;
        final PendingIntent mReplyIntent;
        int mAppWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

        PinRequest(ComponentName provider, PendingIntent replyIntent) {
            mProvider = provider;
            mReplyIntent = replyIntent;
        }
    }

    private final Queue<PinRequest> mQueue = new ArrayDeque<>();
    private PinRequest mActiveRequest = null;

    @Override
    public void onReceive(Context context, Intent intent) {
        String actionManualPin = context.getPackageName() + ACTION_MANUAL_PIN_SUFFIX;
        if (intent.getAction() == null || !actionManualPin.equals(intent.getAction())) {
            return;
        }
        ComponentName provider = intent.getParcelableExtra(EXTRA_APPWIDGET_PROVIDER,
                ComponentName.class);
        if (provider == null) {
            return;
        }
        PendingIntent replyIntent = intent.getParcelableExtra(EXTRA_REPLY_PENDING_INTENT,
                PendingIntent.class);
        if (DEBUG) {
            Log.d(TAG, "Received manual pin request for: " + provider
                    + ", replyIntent=" + replyIntent);
        }

        PinRequest request = new PinRequest(provider, replyIntent);
        if (mActiveRequest == null) {
            startFlow(request);
        } else {
            if (DEBUG) {
                Log.d(TAG, "Flow in progress, queuing request for " + provider);
            }
            mQueue.offer(request);
        }
    }

    public RequestPinFlowHandler(Activity activity, AppWidgetManager appWidgetManager,
                                AppWidgetHost appWidgetHost) {
        mActivity = activity;
        mAppWidgetManager = appWidgetManager;
        mAppWidgetHost = appWidgetHost;
        mRepository = WidgetRepository.getInstance(activity);
        mDialogTitle = activity.getString(R.string.widget_pinning_dialog_title);
        mDialogAddButtonText = activity.getString(R.string.widget_pinning_dialog_add);
        mDialogCancelButtonText = activity.getString(R.string.widget_pinning_dialog_cancel);
    }

    /**
     * Registers the broadcast receiver to listen for manual pinning requests.
     */
    public void register() {
        String actionManualPin = mActivity.getPackageName() + ACTION_MANUAL_PIN_SUFFIX;
        mActivity.registerReceiver(this,
                new IntentFilter(actionManualPin),
                PERMISSION_REQUEST_PIN_WIDGET,
                null,
                Context.RECEIVER_EXPORTED);
    }

    /**
     * Unregisters the broadcast receiver.
     */
    public void unregister() {
        try {
            mActivity.unregisterReceiver(this);
        } catch (Exception e) {
            // ignore
        }
    }

    private void startFlow(PinRequest request) {
        mActiveRequest = request;
        List<AppWidgetProviderInfo> providers = mAppWidgetManager.getInstalledProviders();
        AppWidgetProviderInfo targetInfo = null;
        for (AppWidgetProviderInfo info : providers) {
            if (request.mProvider.equals(info.provider)) {
                targetInfo = info;
                break;
            }
        }
        if (targetInfo != null) {
            showConfirmationDialog(targetInfo);
        } else {
            Log.e(TAG, "Provider not found: " + request.mProvider);
            sendResponse(request.mReplyIntent, false);
            checkQueue();
        }
    }

    private void showConfirmationDialog(AppWidgetProviderInfo targetInfo) {
        // Get user-friendly App Name and Widget Label
        PackageManager pm = mActivity.getPackageManager();
        CharSequence widgetLabel = targetInfo.loadLabel(pm);
        CharSequence appLabel = "";
        try {
            appLabel = pm.getApplicationLabel(
                    pm.getApplicationInfo(mActiveRequest.mProvider.getPackageName(), 0));
        } catch (PackageManager.NameNotFoundException e) {
            appLabel = mActiveRequest.mProvider.getPackageName();
        }

        String message = mActivity.getString(R.string.widget_pinning_dialog_text,
                widgetLabel, appLabel);

        createAlertDialogBuilder()
                .setTitle(mDialogTitle)
                .setMessage(message)
                .setPositiveButton(mDialogAddButtonText, (dialog, which) ->
                        onConfirmationAccepted(targetInfo))
                .setNegativeButton(mDialogCancelButtonText, (dialog, which) -> {
                    if (DEBUG) {
                        Log.d(TAG, "Manual pin request rejected by user");
                    }
                    sendResponse(mActiveRequest.mReplyIntent, false);
                    checkQueue();
                })
                .setOnCancelListener(dialog -> {
                    if (DEBUG) {
                        Log.d(TAG, "Manual pin request dialog cancelled");
                    }
                    sendResponse(mActiveRequest.mReplyIntent, false);
                    checkQueue();
                })
                .show();
    }

    private void onConfirmationAccepted(AppWidgetProviderInfo targetInfo) {
        int appWidgetId = mAppWidgetHost.allocateAppWidgetId();
        mActiveRequest.mAppWidgetId = appWidgetId;
        if (DEBUG) {
            Log.d(TAG, "Allocated appWidgetId: " + appWidgetId
                    + " for manual pin after user confirmation");
        }

        if (!mAppWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, mActiveRequest.mProvider)) {
            Log.e(TAG, "Failed to bind widget ID: " + appWidgetId);
            mAppWidgetHost.deleteAppWidgetId(appWidgetId);
            sendResponse(mActiveRequest.mReplyIntent, false);
            checkQueue();
            return;
        }

        if (targetInfo.configure == null) {
            if (DEBUG) {
                Log.d(TAG, "Manually pinned widget added successfully!");
            }
            mRepository.addPinnedWidget(mActiveRequest.mProvider, appWidgetId);
            sendResponse(mActiveRequest.mReplyIntent, true);
            checkQueue();
            return;
        }

        if (DEBUG) {
            Log.d(TAG, "Widget needs configuration, starting config activity...");
        }
        Bundle options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE)
                .toBundle();
        try {
            mAppWidgetHost.startAppWidgetConfigureActivityForResult(
                    mActivity, appWidgetId, 0,
                    REQUEST_CONFIGURE, options);
        } catch (ActivityNotFoundException e) {
            Log.e(TAG, "Failed to start widget configuration activity", e);
            mAppWidgetHost.deleteAppWidgetId(appWidgetId);
            sendResponse(mActiveRequest.mReplyIntent, false);
            checkQueue();
        }
    }

    /**
     * Called when the widget configuration activity finishes successfully.
     */
    public void onWidgetConfigured(int appWidgetId) {
        if (mActiveRequest != null && mActiveRequest.mAppWidgetId == appWidgetId) {
            if (DEBUG) {
                Log.d(TAG, "Widget configured successfully, adding to repository: "
                        + mActiveRequest.mProvider);
            }
            mRepository.addPinnedWidget(mActiveRequest.mProvider, appWidgetId);
            sendResponse(mActiveRequest.mReplyIntent, true);
            checkQueue();
        } else {
            Log.e(TAG, "onWidgetConfigured: Active request mismatch. Expected ID: "
                    + (mActiveRequest != null ? mActiveRequest.mAppWidgetId : "null")
                    + ", got: " + appWidgetId);
        }
    }

    /**
     * Called when the widget configuration activity fails or is cancelled.
     */
    public void onWidgetConfigFailed(int appWidgetId) {
        if (mActiveRequest == null) {
            return;
        }
        int idToDelete = appWidgetId;
        if (idToDelete == AppWidgetManager.INVALID_APPWIDGET_ID) {
            idToDelete = mActiveRequest.mAppWidgetId;
        } else if (idToDelete != mActiveRequest.mAppWidgetId) {
            Log.e(TAG, "onWidgetConfigFailed: Active request mismatch. Expected ID: "
                    + mActiveRequest.mAppWidgetId + ", got: " + appWidgetId);
            return;
        }

        if (DEBUG) {
            Log.d(TAG, "Widget configuration failed/cancelled, deleting ID: "
                    + idToDelete);
        }
        mAppWidgetHost.deleteAppWidgetId(idToDelete);
        sendResponse(mActiveRequest.mReplyIntent, false);
        checkQueue();
    }

    private void checkQueue() {
        mActiveRequest = null;
        PinRequest nextRequest = mQueue.poll();
        if (nextRequest == null) {
            return;
        }
        if (DEBUG) {
            Log.d(TAG, "Processing next queued request for " + nextRequest.mProvider);
        }
        startFlow(nextRequest);
    }

    @VisibleForTesting
    AlertDialogBuilder createAlertDialogBuilder() {
        return new AlertDialogBuilder(mActivity);
    }

    private void sendResponse(PendingIntent replyIntent, boolean accepted) {
        if (replyIntent == null) {
            Log.e(TAG, "No reply Intent found to send response");
            return;
        }

        Intent response = new Intent();
        response.putExtra(EXTRA_RESPONSE_ACCEPTED, accepted);
        try {
            replyIntent.send(mActivity, 0, response);
            if (DEBUG) {
                Log.d(TAG, "Sent response via PendingIntent: accepted=" + accepted);
            }
        } catch (PendingIntent.CanceledException e) {
            Log.e(TAG, "Reply PendingIntent cancelled", e);
        }
    }
}
