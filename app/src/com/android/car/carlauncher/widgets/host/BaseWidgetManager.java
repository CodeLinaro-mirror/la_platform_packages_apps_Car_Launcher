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
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.util.Log;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.ActivityResultRegistry;
import androidx.activity.result.ActivityResultRegistryOwner;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.Objects;

/**
 * Base class to manage a single active widget host request (bind or configure).
 * Observes the lifecycle of the host component to register activity result launchers.
 */
@MainThread
public abstract class BaseWidgetManager implements DefaultLifecycleObserver {
    private static final String TAG = "BaseWidgetManager";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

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

    private final Callback mCallback;
    private final String mRequestKey;

    private ActivityResultLauncher<Intent> mLauncher;
    @Nullable private PendingWidgetRequest mActiveRequest;

    protected BaseWidgetManager(@NonNull String requestKey, @NonNull Callback callback) {
        mCallback = Objects.requireNonNull(callback, "callback cannot be null");
        mRequestKey = Objects.requireNonNull(requestKey, "requestKey cannot be null");
    }

    @Override
    public void onCreate(@NonNull LifecycleOwner owner) {
        ActivityResultRegistry registry;
        if (owner instanceof ActivityResultRegistryOwner) {
            registry = ((ActivityResultRegistryOwner) owner).getActivityResultRegistry();
        } else if (owner instanceof Fragment) {
            registry = ((Fragment) owner).requireActivity().getActivityResultRegistry();
        } else {
            throw new IllegalArgumentException(
                    "LifecycleOwner must implement ActivityResultRegistryOwner or be a Fragment");
        }

        mLauncher = registry.register(
                mRequestKey,
                owner,
                new ActivityResultContracts.StartActivityForResult(),
                this::handleActivityResult
        );
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        owner.getLifecycle().removeObserver(this);
    }

    /**
     * Starts the widget operation. Cancels any active request first.
     */
    public final void start(@NonNull String configId, int widgetId,
            @NonNull AppWidgetProviderInfo info) {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            throw new IllegalArgumentException("widgetId cannot be INVALID_APPWIDGET_ID");
        }
        Objects.requireNonNull(configId, "configId cannot be null");
        Objects.requireNonNull(info, "info cannot be null");

        if (mActiveRequest != null) {
            if (DEBUG) {
                Log.d(TAG, "New request received. Canceling active request for widgetId: "
                        + mActiveRequest.mWidgetId);
            }
            cancelActiveRequest();
        }

        mActiveRequest = new PendingWidgetRequest(configId, widgetId, info);

        if (DEBUG) {
            Log.d(TAG, "Launching request for widgetId: " + mActiveRequest.mWidgetId);
        }

        Intent intent = createIntent(mActiveRequest);
        if (mLauncher == null) {
            Log.e(TAG, "BaseWidgetManager is not initialized. "
                    + "Failed to launch intent for widgetId: " + mActiveRequest.mWidgetId);
            PendingWidgetRequest abandoned = mActiveRequest;
            mActiveRequest = null;
            mCallback.onFailure(abandoned.mWidgetId, abandoned.mConfigId);
            return;
        }

        try {
            mLauncher.launch(intent);
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch intent for widgetId: "
                    + mActiveRequest.mWidgetId, e);
            PendingWidgetRequest abandoned = mActiveRequest;
            mActiveRequest = null;
            mCallback.onFailure(abandoned.mWidgetId, abandoned.mConfigId);
        }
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
    protected abstract Intent createIntent(@NonNull PendingWidgetRequest request);

    private void handleActivityResult(@NonNull ActivityResult result) {
        if (mActiveRequest == null) {
            Log.w(TAG, "Received result but no active request was tracked!");
            return;
        }

        PendingWidgetRequest current = mActiveRequest;
        int resultCode = result.getResultCode();
        boolean success = resultCode == Activity.RESULT_OK;

        Intent data = result.getData();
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
            Log.d(TAG, "Operation result for widgetId: " + current.mWidgetId
                    + ", success: " + success);
        }

        if (success) {
            mCallback.onSuccess(current.mWidgetId, current.mInfo, current.mConfigId);
        } else {
            mCallback.onFailure(current.mWidgetId, current.mConfigId);
        }
    }
}
