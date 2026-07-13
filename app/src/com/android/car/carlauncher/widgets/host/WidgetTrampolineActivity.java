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

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.ResultReceiver;
import android.util.Log;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.car.carlauncher.R;

/**
 * An invisible trampoline activity launched in a new task to handle widget bind and configuration
 * requests, returning results to the calling manager via a {@link ResultReceiver}.
 */
public class WidgetTrampolineActivity extends ComponentActivity {
    private static final String TAG = "WidgetTrampolineAct";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final String EXTRA_TARGET_INTENT = "extra_target_intent";
    public static final String EXTRA_RESULT_RECEIVER = "extra_result_receiver";
    public static final String EXTRA_RESULT_PENDING_INTENT = "extra_result_pending_intent";
    public static final String EXTRA_APPWIDGET_ID = "extra_appwidget_id";
    public static final String EXTRA_RESULT_CODE = "extra_result_code";
    @VisibleForTesting
    public static final String EXTRA_SKIP_HOME = "extra_skip_home";

    private static final int REQUEST_CONFIGURE = 1;

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in launch intent mode
     * with ResultReceiver.
     */
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Intent targetIntent,
            @NonNull ResultReceiver resultReceiver) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(EXTRA_RESULT_RECEIVER, resultReceiver);
        return intent;
    }

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in launch intent mode
     * with PendingIntent.
     */
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Intent targetIntent,
            @NonNull PendingIntent resultPendingIntent) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(EXTRA_RESULT_PENDING_INTENT, resultPendingIntent);
        return intent;
    }

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity} in config widget mode.
     */
    @NonNull
    public static Intent createConfigIntent(@NonNull Context context, int appWidgetId,
            @NonNull PendingIntent resultPendingIntent) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_APPWIDGET_ID, appWidgetId);
        intent.putExtra(EXTRA_RESULT_PENDING_INTENT, resultPendingIntent);
        return intent;
    }

    @Nullable private ResultReceiver mResultReceiver;
    @Nullable private PendingIntent mResultPendingIntent;

    private final ActivityResultLauncher<Intent> mLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            this::handleActivityResult
    );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = getIntent();
        if (intent == null) {
            Log.e(TAG, "Trampoline started with null intent!");
            finish();
            return;
        }

        mResultReceiver = intent.getParcelableExtra(EXTRA_RESULT_RECEIVER, ResultReceiver.class);
        mResultPendingIntent = intent.getParcelableExtra(EXTRA_RESULT_PENDING_INTENT,
                PendingIntent.class);
        Intent targetIntent = intent.getParcelableExtra(EXTRA_TARGET_INTENT, Intent.class);
        int appWidgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);

        boolean isConfigMode = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID;

        if (mResultReceiver == null && mResultPendingIntent == null) {
            Log.e(TAG, "Missing result delivery destination!");
            finish();
            return;
        }

        if (mResultReceiver != null) {
            Bundle statusData = new Bundle();
            statusData.putInt(BaseWidgetManager.EXTRA_TASK_ID, getTaskId());
            mResultReceiver.send(BaseWidgetManager.STATUS_STARTED, statusData);
        }

        if (!isConfigMode && targetIntent == null) {
            Log.e(TAG, "Missing target intent in launch mode!");
            sendResultAndFinish(RESULT_CANCELED, null);
            return;
        }

        if (savedInstanceState != null) {
            if (DEBUG) {
                Log.d(TAG, "Recreated instance, skipping launch");
            }
            return;
        }

        if (isConfigMode) {
            if (DEBUG) {
                Log.d(TAG, "Starting widget configuration for ID: " + appWidgetId);
            }
            int hostId = getResources().getInteger(R.integer.config_appwidget_host_id);
            AppWidgetHost host = new AppWidgetHost(this, hostId);
            try {
                Bundle options = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                        .toBundle();
                host.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0,
                        REQUEST_CONFIGURE, options);
            } catch (Exception e) {
                Log.e(TAG, "Failed to start widget configuration activity", e);
                sendResultAndFinish(RESULT_CANCELED, null);
            }
        } else {
            if (DEBUG) {
                Log.d(TAG, "Launching target intent: " + targetIntent);
            }
            try {
                mLauncher.launch(targetIntent);
            } catch (Exception e) {
                Log.e(TAG, "Failed to launch target intent", e);
                sendResultAndFinish(RESULT_CANCELED, null);
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CONFIGURE) {
            if (DEBUG) {
                Log.d(TAG, "Received config activity result: " + resultCode);
            }
            sendResultAndFinish(resultCode, data);
        }
    }

    private void handleActivityResult(@NonNull ActivityResult result) {
        if (DEBUG) {
            Log.d(TAG, "Received target activity result: " + result);
        }
        sendResultAndFinish(result.getResultCode(), result.getData());
    }

    private void sendResultAndFinish(int resultCode, @Nullable Intent data) {
        if (mResultReceiver != null) {
            Bundle bundle = new Bundle();
            if (data != null) {
                bundle.putParcelable(Intent.EXTRA_INTENT, data);
            }
            mResultReceiver.send(resultCode, bundle);
        } else if (mResultPendingIntent != null) {
            Intent resultIntent = new Intent();
            resultIntent.putExtra(EXTRA_RESULT_CODE, resultCode);
            if (data != null) {
                resultIntent.putExtra(Intent.EXTRA_INTENT, data);
            }
            try {
                mResultPendingIntent.send(this, 0, resultIntent);
            } catch (PendingIntent.CanceledException e) {
                Log.e(TAG, "PendingIntent cancelled", e);
            }
        }
        if (!getIntent().getBooleanExtra(EXTRA_SKIP_HOME, false)) {
            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
            homeIntent.addCategory(Intent.CATEGORY_HOME);
            homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                startActivity(homeIntent);
            } catch (ActivityNotFoundException e) {
                Log.e(TAG, "Home activity not found", e);
            }
        }
        finish();
    }
}
