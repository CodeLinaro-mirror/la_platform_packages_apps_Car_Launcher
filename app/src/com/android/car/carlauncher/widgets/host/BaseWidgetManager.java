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

package com.android.car.carlauncher.widgets.host;

import android.app.Activity;
import android.app.ActivityManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Base class to manage a single active widget host request (bind or configure).
 * Launches a {@link WidgetTrampolineActivity} in a new task to handle intents
 * and collect results asynchronously via a {@link ResultReceiver}.
 */
@MainThread
public abstract class BaseWidgetManager {
    private static final String TAG = "BaseWidgetManager";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final int STATUS_STARTED = 100;
    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final int INVALID_TASK_ID = -1;

    /**
     * Callback interface for the results of the widget operation.
     */
    public interface Callback {
        /**
         * Called when the widget operation (bind or configure) succeeds.
         */
        void onSuccess(int widgetId, @NonNull AppWidgetProviderInfo info, @NonNull String configId);

        /**
         * Called when the widget operation (bind or configure) fails or is canceled.
         */
        void onFailure(int widgetId, @NonNull String configId);
    }

    private final Context mContext;
    private final Callback mCallback;

    @Nullable
    private PendingWidgetRequest mActiveRequest;

    protected BaseWidgetManager(@NonNull Context context, @NonNull Callback callback) {
        mContext = Objects.requireNonNull(context, "context cannot be null")
                .getApplicationContext();
        mCallback = Objects.requireNonNull(callback, "callback cannot be null");
    }

    /**
     * Starts the widget operation. Resumes or cancels any active request as appropriate.
     */
    public final void start(@NonNull String configId, int widgetId,
            @NonNull AppWidgetProviderInfo info) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            throw new IllegalArgumentException("widgetId cannot be INVALID_APPWIDGET_ID");
        }
        Objects.requireNonNull(configId, "configId cannot be null");
        Objects.requireNonNull(info, "info cannot be null");

        if (!shouldProceedOnActiveRequest(configId)) {
            return;
        }

        PendingWidgetRequest request = new PendingWidgetRequest(configId, widgetId, info);
        mActiveRequest = request;

        if (DEBUG) {
            Log.d(TAG, "Launching trampoline for widgetId: " + request.mWidgetId);
        }

        // TODO(b/529455107): Configuration change like day/night might destroy the host and
        // not pass the update back correctly. Investigate and fix it.
        ResultReceiver resultReceiver = new ResultReceiver(new Handler(Looper.getMainLooper())) {
            @Override
            protected void onReceiveResult(int resultCode, Bundle resultData) {
                if (resultCode == STATUS_STARTED && resultData != null) {
                    int taskId = resultData.getInt(EXTRA_TASK_ID, INVALID_TASK_ID);
                    if (DEBUG) {
                        Log.d(TAG, "Trampoline started in task: " + taskId);
                    }
                    request.mTaskId = taskId;
                } else {
                    handleTrampolineResult(request, resultCode, resultData);
                }
            }
        };

        Intent trampolineIntent = createTrampolineIntent(mContext, request, resultReceiver);
        trampolineIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);

        try {
            mContext.startActivity(trampolineIntent);
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch trampoline activity for widgetId: "
                    + request.mWidgetId, e);
            PendingWidgetRequest abandoned = mActiveRequest;
            mActiveRequest = null;
            mCallback.onFailure(abandoned.mWidgetId, abandoned.mConfigId);
        }
    }

    private boolean shouldProceedOnActiveRequest(@NonNull String configId) {
        if (mActiveRequest == null) {
            return true;
        }

        if (mActiveRequest.mConfigId.equals(configId)) {
            if (mActiveRequest.mTaskId != INVALID_TASK_ID) {
                if (DEBUG) {
                    Log.d(TAG, "Bringing existing task to front for configId: " + configId
                            + ", taskId: " + mActiveRequest.mTaskId);
                }
                try {
                    ActivityManager am = mContext.getSystemService(ActivityManager.class);
                    if (am != null) {
                        am.moveTaskToFront(mActiveRequest.mTaskId, 0);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to bring task to front", e);
                    return true;
                }
            } else {
                if (DEBUG) {
                    Log.d(TAG, "Request for same configId is already starting. "
                            + "Ignoring click.");
                }
            }
            return false;
        }

        if (DEBUG) {
            Log.d(TAG, "New request received for different configId: " + configId
                    + ". Canceling active request for widgetId: "
                    + mActiveRequest.mWidgetId);
        }
        cancelActiveRequest();
        return true;
    }

    /**
     * Cancels the currently active request.
     */
    public final void cancelActiveRequest() {
        if (mActiveRequest == null) {
            return;
        }
        if (DEBUG) {
            Log.w(TAG, "Explicitly canceling active request for widgetId: "
                    + mActiveRequest.mWidgetId);
        }
        PendingWidgetRequest abandoned = mActiveRequest;
        mActiveRequest = null;
        mCallback.onFailure(abandoned.mWidgetId, abandoned.mConfigId);
    }

    @NonNull
    protected Intent createIntent(@NonNull PendingWidgetRequest request) {
        throw new UnsupportedOperationException(
                "Subclasses must implement createIntent() if they use the default"
                        + " createTrampolineIntent() implementation.");
    }

    /**
     * Creates the intent to launch the {@link WidgetTrampolineActivity}.
     * Default implementation launches in target intent mode.
     */
    @NonNull
    protected Intent createTrampolineIntent(@NonNull Context context,
            @NonNull PendingWidgetRequest request, @NonNull ResultReceiver resultReceiver) {
        Intent targetIntent = createIntent(request);
        return WidgetTrampolineActivity.createIntent(context, targetIntent, resultReceiver);
    }

    private void handleTrampolineResult(@NonNull PendingWidgetRequest request, int resultCode,
            @Nullable Bundle resultData) {
        if (mActiveRequest != request) {
            Log.w(TAG, "Received result for a stale request. Ignoring.");
            return;
        }

        PendingWidgetRequest current = mActiveRequest;

        Intent data = resultData != null
                ? resultData.getParcelable(Intent.EXTRA_INTENT, Intent.class)
                : null;

        if (resultCode == Activity.RESULT_OK && data == null) {
            Log.w(TAG, "Trampoline returned RESULT_OK but data was null");
        }

        boolean success = resultCode == Activity.RESULT_OK && data != null;

        int returnedWidgetId = data != null
                ? data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID)
                : AppWidgetManager.INVALID_APPWIDGET_ID;

        if (returnedWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
                && returnedWidgetId != current.mWidgetId) {
            Log.w(TAG, "Received result for widgetId " + returnedWidgetId
                    + " but expected " + current.mWidgetId + ". Ignoring late result.");
            return;
        }

        mActiveRequest = null;

        if (DEBUG) {
            Log.d(TAG, "Trampoline result for widgetId: " + current.mWidgetId
                    + ", success: " + success);
        }

        if (success) {
            mCallback.onSuccess(current.mWidgetId, current.mInfo, current.mConfigId);
        } else {
            mCallback.onFailure(current.mWidgetId, current.mConfigId);
        }
    }
}
