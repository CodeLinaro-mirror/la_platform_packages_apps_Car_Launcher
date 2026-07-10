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

import static com.google.common.truth.Truth.assertThat;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;

import androidx.annotation.Nullable;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Hermetic unit tests for {@link WidgetTrampolineActivity}.
 * Verifies intent forwarding, callback invocation via {@link ResultReceiver},
 * and proper lifecycle finishing using a real, asynchronous test target activity.
 */
@RunWith(AndroidJUnit4.class)
public class WidgetTrampolineActivityTest {

    private Context mContext;
    private ResultReceiver mMockReceiver;
    private CountDownLatch mStartedLatch;
    private CountDownLatch mFinalLatch;
    private int mStartedTaskId = -1;
    private int mFinalResultCode;
    private Bundle mFinalResultData;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mStartedLatch = new CountDownLatch(1);
        mFinalLatch = new CountDownLatch(1);

        mMockReceiver = new ResultReceiver(new Handler(Looper.getMainLooper())) {
            @Override
            protected void onReceiveResult(int resultCode, Bundle resultData) {
                if (resultCode == BaseWidgetManager.STATUS_STARTED) {
                    mStartedTaskId = resultData.getInt(BaseWidgetManager.EXTRA_TASK_ID, -1);
                    mStartedLatch.countDown();
                } else {
                    mFinalResultCode = resultCode;
                    mFinalResultData = resultData;
                    mFinalLatch.countDown();
                }
            }
        };
    }

    @Test
    public void testLaunch_missingExtras_finishesImmediately() {
        Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);

        try (ActivityScenario<WidgetTrampolineActivity> scenario =
                     ActivityScenario.launch(intent)) {
            assertThat(scenario.getState()).isEqualTo(androidx.lifecycle.Lifecycle.State.DESTROYED);
        }
    }

    @Test
    public void testLaunch_withTargetIntent_forwardsResultSuccess() throws InterruptedException {
        // Create target intent pointing to our FakeTargetActivity, configured to return success
        Intent targetIntent = new Intent(mContext, FakeTargetActivity.class);
        targetIntent.putExtra(FakeTargetActivity.EXTRA_RESULT_CODE, Activity.RESULT_OK);
        Intent resultData = new Intent();
        resultData.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 100);
        targetIntent.putExtra(FakeTargetActivity.EXTRA_RESULT_DATA, resultData);

        Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_SKIP_HOME, true);

        try (LifecycleWatcher watcher = new LifecycleWatcher();
                ActivityScenario<WidgetTrampolineActivity> scenario =
                        ActivityScenario.launchActivityForResult(intent)) {
            // Verify STATUS_STARTED was received
            boolean startedTriggered = mStartedLatch.await(5, TimeUnit.SECONDS);
            assertThat(startedTriggered).isTrue();
            assertThat(mStartedTaskId).isNotEqualTo(-1);

            // Verify final result was received
            boolean finalTriggered = mFinalLatch.await(5, TimeUnit.SECONDS);
            assertThat(finalTriggered).isTrue();

            assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_OK);
            assertThat(mFinalResultData).isNotNull();

            Intent returnedIntent = mFinalResultData.getParcelable(
                    Intent.EXTRA_INTENT, Intent.class);
            assertThat(returnedIntent).isNotNull();
            int returnedWidgetId = returnedIntent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            assertThat(returnedWidgetId).isEqualTo(100);

            scenario.getResult();
            assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    public void testLaunch_withTargetIntent_forwardsResultCanceled() throws InterruptedException {
        // Create target intent pointing to our FakeTargetActivity, configured to return canceled
        Intent targetIntent = new Intent(mContext, FakeTargetActivity.class);
        targetIntent.putExtra(FakeTargetActivity.EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);

        Intent intent = new Intent(mContext, WidgetTrampolineActivity.class);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_TARGET_INTENT, targetIntent);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, mMockReceiver);
        intent.putExtra(WidgetTrampolineActivity.EXTRA_SKIP_HOME, true);

        try (LifecycleWatcher watcher = new LifecycleWatcher();
                ActivityScenario<WidgetTrampolineActivity> scenario =
                        ActivityScenario.launchActivityForResult(intent)) {
            // Verify STATUS_STARTED was received
            boolean startedTriggered = mStartedLatch.await(5, TimeUnit.SECONDS);
            assertThat(startedTriggered).isTrue();
            assertThat(mStartedTaskId).isNotEqualTo(-1);

            // Verify final result was received
            boolean finalTriggered = mFinalLatch.await(5, TimeUnit.SECONDS);
            assertThat(finalTriggered).isTrue();

            assertThat(mFinalResultCode).isEqualTo(Activity.RESULT_CANCELED);

            scenario.getResult();
            assertThat(watcher.waitForDestroy(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static class LifecycleWatcher implements AutoCloseable {
        private final CountDownLatch mLatch = new CountDownLatch(1);
        private final ActivityLifecycleCallback mCallback = (activity, stage) -> {
            if (activity instanceof WidgetTrampolineActivity && stage == Stage.DESTROYED) {
                mLatch.countDown();
            }
        };

        LifecycleWatcher() {
            ActivityLifecycleMonitorRegistry.getInstance().addLifecycleCallback(mCallback);
        }

        public boolean waitForDestroy(long timeout, TimeUnit unit) throws InterruptedException {
            return mLatch.await(timeout, unit);
        }

        @Override
        public void close() {
            ActivityLifecycleMonitorRegistry.getInstance()
                    .removeLifecycleCallback(mCallback);
        }
    }

    /**
     * A real test activity that immediately finishes and returns a result configured in extras.
     * Declared in app/tests/AndroidManifest.xml.
     */
    public static class FakeTargetActivity extends Activity {
        public static final String EXTRA_RESULT_CODE = "extra_result_code";
        public static final String EXTRA_RESULT_DATA = "extra_result_data";

        @Override
        protected void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            int resultCode = getIntent().getIntExtra(EXTRA_RESULT_CODE, RESULT_CANCELED);
            Intent data = getIntent().getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);

            setResult(resultCode, data);
            finish();
        }
    }
}
