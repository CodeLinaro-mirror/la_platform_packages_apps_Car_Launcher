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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.ActivityResultRegistry;
import androidx.activity.result.ActivityResultRegistryOwner;
import androidx.activity.result.contract.ActivityResultContract;
import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;

@RunWith(AndroidJUnit4.class)
public class BaseWidgetManagerTest {

    private BaseWidgetManager.Callback mMockCallback;
    private AppWidgetProviderInfo mInfo;
    private TestWidgetManager mManager;

    private LifecycleOwner mMockOwner;
    private ActivityResultRegistry mMockRegistry;
    private ActivityResultLauncher<Intent> mMockLauncher;
    private LifecycleRegistry mLifecycleRegistry;
    private ArgumentCaptor<ActivityResultCallback<ActivityResult>> mCallbackCaptor;

    @Before
    public void setUp() {
        mMockCallback = mock(BaseWidgetManager.Callback.class);
        mManager = new TestWidgetManager(mMockCallback);

        mInfo = new AppWidgetProviderInfo();
        mInfo.provider = new ComponentName("com.android.car.carlauncher", "FakeProvider");

        mMockOwner = mock(LifecycleOwner.class,
                withSettings().extraInterfaces(ActivityResultRegistryOwner.class));

        mLifecycleRegistry = new LifecycleRegistry(mMockOwner);
        when(mMockOwner.getLifecycle()).thenReturn(mLifecycleRegistry);

        mMockRegistry = mock(ActivityResultRegistry.class);
        when(((ActivityResultRegistryOwner) mMockOwner).getActivityResultRegistry())
                .thenReturn(mMockRegistry);

        mMockLauncher = mock(ActivityResultLauncher.class);
        mCallbackCaptor = ArgumentCaptor.forClass(ActivityResultCallback.class);

        when(mMockRegistry.register(
                anyString(),
                any(LifecycleOwner.class),
                any(ActivityResultContract.class),
                mCallbackCaptor.capture()
        )).thenReturn(mMockLauncher);

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            mLifecycleRegistry.addObserver(mManager);
            mLifecycleRegistry.setCurrentState(Lifecycle.State.CREATED);
            mLifecycleRegistry.setCurrentState(Lifecycle.State.RESUMED);
        });
    }

    @Test
    public void testStart_launchesIntentAndStoresPending() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockLauncher).launch(intentCaptor.capture());

        Intent launchedIntent = intentCaptor.getValue();
        assertThat(launchedIntent).isNotNull();
        assertThat(launchedIntent.getAction()).isEqualTo("com.android.car.carlauncher.TEST_ACTION");
        assertThat(launchedIntent.getIntExtra("widgetId", -1)).isEqualTo(widgetId);
    }

    @Test
    public void testStart_invalidWidgetId_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> {
            mManager.start("config_1", AppWidgetManager.INVALID_APPWIDGET_ID, mInfo);
        });
    }

    @Test
    public void testResult_success_notifiesCallback() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        Intent resultData = new Intent();
        resultData.putExtra("widgetId", widgetId);
        ActivityResultCallback<ActivityResult> callback = mCallbackCaptor.getValue();
        callback.onActivityResult(new ActivityResult(Activity.RESULT_OK, resultData));

        verify(mMockCallback).onSuccess(eq(widgetId), eq(mInfo), eq(configId));
        verifyNoMoreInteractions(mMockCallback);
    }

    @Test
    public void testResult_canceled_notifiesFailure() {
        String configId = "config_1";
        int widgetId = 100;

        mManager.start(configId, widgetId, mInfo);

        ActivityResultCallback<ActivityResult> callback = mCallbackCaptor.getValue();
        callback.onActivityResult(new ActivityResult(Activity.RESULT_CANCELED, null));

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
        verify(mMockLauncher, times(2)).launch(any(Intent.class));
    }

    private static class TestWidgetManager extends BaseWidgetManager {
        private static final String REQUEST_KEY = "com.android.car.carlauncher.TEST_WIDGET_MANAGER";

        TestWidgetManager(@NonNull Callback callback) {
            super(REQUEST_KEY, callback);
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
