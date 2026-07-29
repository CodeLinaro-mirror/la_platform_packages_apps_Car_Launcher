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

import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.app.ActivityManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.ResultReceiver;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;

@RunWith(AndroidJUnit4.class)
public class BaseWidgetManagerTest {

    private Context mMockContext;
    private ActivityManager mMockActivityManager;
    private BaseWidgetManager.Callback mMockCallback;
    private AppWidgetProviderInfo mInfo;
    private TestWidgetManager mManager;

    @Before
    public void setUp() {
        mMockContext = mock(Context.class);
        when(mMockContext.getApplicationContext()).thenReturn(mMockContext);

        mMockActivityManager = mock(ActivityManager.class);
        when(mMockContext.getSystemService(Context.ACTIVITY_SERVICE))
                .thenReturn(mMockActivityManager);
        when(mMockContext.getSystemService(ActivityManager.class))
                .thenReturn(mMockActivityManager);

        mMockCallback = mock(BaseWidgetManager.Callback.class);
        mManager = new TestWidgetManager(mMockContext, mMockCallback);

        mInfo = new AppWidgetProviderInfo();
        mInfo.provider = new ComponentName("com.android.car.carlauncher", "FakeProvider");
    }

    @Test
    public void testStart_launchesTrampolineActivityWithCorrectFlagsAndExtras() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext).startActivity(intentCaptor.capture());

        Intent launchedIntent = intentCaptor.getValue();
        assertThat(launchedIntent).isNotNull();
        assertThat(launchedIntent.getComponent().getClassName())
                .isEqualTo(WidgetTrampolineActivity.class.getName());
        assertThat(launchedIntent.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK)
                .isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK);
        assertThat(launchedIntent.getFlags() & Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                .isEqualTo(Intent.FLAG_ACTIVITY_MULTIPLE_TASK);

        Intent targetIntent = launchedIntent.getParcelableExtra(
                WidgetTrampolineActivity.EXTRA_TARGET_INTENT, Intent.class);
        assertThat(targetIntent).isNotNull();
        assertThat(targetIntent.getAction()).isEqualTo("com.android.car.carlauncher.TEST_ACTION");
        assertThat(targetIntent.getIntExtra("widgetId", -1)).isEqualTo(widgetId);

        ResultReceiver receiver = launchedIntent.getParcelableExtra(
                WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER, ResultReceiver.class);
        assertThat(receiver).isNotNull();
    }

    @Test
    public void testStart_invalidWidgetId_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> {
            mManager.start("config_1", AppWidgetManager.INVALID_APPWIDGET_ID, mInfo);
        });
    }

    @Test
    public void testTrampolineResult_success_notifiesCallback() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext).startActivity(intentCaptor.capture());
        ResultReceiver receiver = intentCaptor.getValue()
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        Intent resultData = new Intent();
        resultData.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        Bundle bundle = new Bundle();
        bundle.putParcelable(Intent.EXTRA_INTENT, resultData);

        receiver.send(Activity.RESULT_OK, bundle);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        verify(mMockCallback).onSuccess(eq(widgetId), eq(mInfo), eq(configId));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testTrampolineResult_canceled_notifiesFailure() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext).startActivity(intentCaptor.capture());
        ResultReceiver receiver = intentCaptor.getValue()
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        receiver.send(Activity.RESULT_CANCELED, null);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        verify(mMockCallback).onFailure(eq(widgetId), eq(configId));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testTrampolineResult_successWithNullData_notifiesFailure() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext).startActivity(intentCaptor.capture());
        ResultReceiver receiver = intentCaptor.getValue()
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        receiver.send(Activity.RESULT_OK, null);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        verify(mMockCallback).onFailure(eq(widgetId), eq(configId));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testTrampolineResult_successWithMissingIntent_notifiesFailure() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext).startActivity(intentCaptor.capture());
        ResultReceiver receiver = intentCaptor.getValue()
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        receiver.send(Activity.RESULT_OK, new Bundle());
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        verify(mMockCallback).onFailure(eq(widgetId), eq(configId));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testCancelActiveRequest_cancelsActiveRequest() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);
        mManager.cancelActiveRequest();

        verify(mMockCallback).onFailure(eq(widgetId), eq(configId));
    }

    @Test
    public void testStart_newRequest_cancelsActiveRequest() {
        String configId1 = "config_1";
        int widgetId1 = 100;
        String configId2 = "config_2";
        int widgetId2 = 200;

        mManager.start(configId1, widgetId1, mInfo);
        mManager.start(configId2, widgetId2, mInfo);

        verify(mMockCallback).onFailure(eq(widgetId1), eq(configId1));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testStart_sameRequest_doesNotCancelActiveRequest() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);
        mManager.start(configId, widgetId, mInfo);

        // Verify that onFailure was NOT called for the active request
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testTrampolineResult_staleRequest_ignored_andActiveRequestSucceeds() {
        String configId1 = "config_1";
        int widgetId1 = 100;
        String configId2 = "config_2";
        int widgetId2 = 200;

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);

        // Start request 1
        mManager.start(configId1, widgetId1, mInfo);
        verify(mMockContext).startActivity(intentCaptor.capture());
        ResultReceiver receiver1 = intentCaptor.getValue()
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        // Start request 2 (this should cancel request 1)
        mManager.start(configId2, widgetId2, mInfo);
        verify(mMockCallback).onFailure(eq(widgetId1), eq(configId1));

        // Capture receiver 2
        ArgumentCaptor<Intent> intentCaptor2 = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext, times(2)).startActivity(intentCaptor2.capture());
        ResultReceiver receiver2 = intentCaptor2.getAllValues().get(1)
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        // Send late result for request 1
        Intent resultData1 = new Intent();
        resultData1.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId1);
        Bundle bundle1 = new Bundle();
        bundle1.putParcelable(Intent.EXTRA_INTENT, resultData1);
        receiver1.send(Activity.RESULT_OK, bundle1);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        // Verify no new callbacks yet (request 2 is still active)
        verifyNoMoreInteractions(mMockCallback);

        // Send result for request 2
        Intent resultData2 = new Intent();
        resultData2.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId2);
        Bundle bundle2 = new Bundle();
        bundle2.putParcelable(Intent.EXTRA_INTENT, resultData2);
        receiver2.send(Activity.RESULT_OK, bundle2);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        // Verify onSuccess for request 2
        verify(mMockCallback).onSuccess(eq(widgetId2), eq(mInfo), eq(configId2));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testStart_sameRequest_alreadyStarting_ignored() {
        String configId = "config_1";
        int widgetId = 100;

        // First start
        mManager.start(configId, widgetId, mInfo);
        verify(mMockContext, times(1)).startActivity(any(Intent.class));

        // Second start (same configId)
        mManager.start(configId, widgetId, mInfo);

        // Verify startActivity was NOT called again (still only called 1 time)
        verify(mMockContext, times(1)).startActivity(any(Intent.class));
    }

    @Test
    public void testStart_sameRequest_bringsTaskToFront() {
        String configId = "config_1";
        int widgetId = 100;
        int taskId = 999;

        // First start
        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockContext).startActivity(intentCaptor.capture());
        ResultReceiver receiver = intentCaptor.getValue()
                .getParcelableExtra(WidgetTrampolineActivity.EXTRA_RESULT_RECEIVER,
                        ResultReceiver.class);

        // Report task ID
        Bundle statusData = new Bundle();
        statusData.putInt(BaseWidgetManager.EXTRA_TASK_ID, taskId);
        receiver.send(BaseWidgetManager.STATUS_STARTED, statusData);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();

        // Second start (same configId)
        mManager.start(configId, widgetId, mInfo);

        // Verify it called moveTaskToFront on ActivityManager
        verify(mMockActivityManager).moveTaskToFront(eq(taskId), eq(0));

        // Verify startActivity was NOT called again (still only 1 time from first start)
        verify(mMockContext, times(1)).startActivity(any(Intent.class));
    }

    private static class TestWidgetManager extends BaseWidgetManager {
        TestWidgetManager(@NonNull Context context, @NonNull Callback callback) {
            super(context, callback);
        }

        @NonNull
        @Override
        protected Intent createIntent(@NonNull PendingWidgetRequest request) {
            Intent intent = new Intent("com.android.car.carlauncher.TEST_ACTION");
            intent.putExtra("widgetId", request.mWidgetId);
            return intent;
        }
    }
}
