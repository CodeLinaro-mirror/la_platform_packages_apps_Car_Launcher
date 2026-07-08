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

/**
 * An invisible trampoline activity launched in a new task to handle widget bind and configuration
 * requests, returning results to the calling manager via a {@link ResultReceiver}.
 */
public class WidgetTrampolineActivity extends ComponentActivity {
    private static final String TAG = "WidgetTrampolineAct";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);

    public static final String EXTRA_TARGET_INTENT = "extra_target_intent";
    public static final String EXTRA_RESULT_RECEIVER = "extra_result_receiver";

    /**
     * Creates an intent to launch {@link WidgetTrampolineActivity}.
     */
    @NonNull
    public static Intent createIntent(@NonNull Context context, @NonNull Intent targetIntent,
            @NonNull ResultReceiver resultReceiver) {
        Intent intent = new Intent(context, WidgetTrampolineActivity.class);
        intent.putExtra(EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(EXTRA_RESULT_RECEIVER, resultReceiver);
        return intent;
    }

    @Nullable private ResultReceiver mResultReceiver;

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
        Intent targetIntent = intent.getParcelableExtra(EXTRA_TARGET_INTENT, Intent.class);

        if (mResultReceiver == null || targetIntent == null) {
            Log.e(TAG, "Missing target intent or result receiver extra!");
            if (mResultReceiver != null) {
                mResultReceiver.send(RESULT_CANCELED, null);
            }
            finish();
            return;
        }

        Bundle statusData = new Bundle();
        statusData.putInt(BaseWidgetManager.EXTRA_TASK_ID, getTaskId());
        mResultReceiver.send(BaseWidgetManager.STATUS_STARTED, statusData);

        if (savedInstanceState != null) {
            if (DEBUG) {
                Log.d(TAG, "Recreated instance, skipping target intent launch");
            }
            return;
        }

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

    private void handleActivityResult(@NonNull ActivityResult result) {
        if (DEBUG) {
            Log.d(TAG, "Received target activity result: " + result);
        }
        sendResultAndFinish(result.getResultCode(), result.getData());
    }

    private void sendResultAndFinish(int resultCode, @Nullable Intent data) {
        if (mResultReceiver == null) {
            finish();
            return;
        }
        Bundle bundle = new Bundle();
        if (data != null) {
            bundle.putParcelable(Intent.EXTRA_INTENT, data);
        }
        mResultReceiver.send(resultCode, bundle);
        finish();
    }
}
