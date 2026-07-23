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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;

import androidx.annotation.NonNull;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;
import com.android.car.carlauncher.widgets.host.WidgetTrampolineActivity;
import com.android.car.ui.AlertDialogBuilder;
import com.android.dx.mockito.inline.extended.ExtendedMockito;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class RequestPinFlowHandlerTest extends AbstractExtendedMockitoTestCase {

    private static final String ACTION_MANUAL_PIN =
            "com.android.car.carlauncher.ACTION_MANUAL_PIN_WIDGET";
    private static final String EXTRA_RESPONSE_ACCEPTED = "response_accepted";
    private static final String EXTRA_APPWIDGET_PROVIDER = "appwidget_provider";
    private static final String EXTRA_REPLY_PENDING_INTENT = "reply_pending_intent";

    @Mock
    private Activity mMockActivity;
    @Mock
    private AppWidgetManager mMockAppWidgetManager;
    @Mock
    private AppWidgetHost mMockAppWidgetHost;
    @Mock
    private WidgetRepository mMockRepository;
    @Mock
    private PendingIntent mMockReplyIntent;
    @Mock
    private PackageManager mMockPackageManager;
    @Mock
    private Intent mMockTrampolineIntent;

    private AlertDialogBuilder mMockBuilder;
    private RequestPinFlowHandler mHandler;
    private BroadcastReceiver mReceiver;
    private ComponentName mProvider;
    private AppWidgetProviderInfo mProviderInfo;

    private DialogInterface.OnClickListener mPositiveListener;
    private DialogInterface.OnClickListener mNegativeListener;
    private DialogInterface.OnCancelListener mCancelListener;

    @Override
    protected void onSessionBuilder(@NonNull CustomMockitoSessionBuilder builder) {
        builder.mockStatic(WidgetRepository.class);
        builder.mockStatic(WidgetTrampolineActivity.class);
        builder.mockStatic(PendingIntent.class);
    }

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);

        mProvider = new ComponentName("com.example.app", "com.example.app.WidgetProvider");
        mProviderInfo = new AppWidgetProviderInfo();
        mProviderInfo.provider = mProvider;
        mProviderInfo.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(mProviderInfo.providerInfo.loadLabel(any())).thenReturn("Widget Label");

        when(mMockActivity.getPackageManager()).thenReturn(mMockPackageManager);
        when(mMockActivity.getPackageName()).thenReturn("com.android.car.carlauncher");
        when(mMockActivity.getUser()).thenReturn(Process.myUserHandle());
        when(mMockPackageManager.getApplicationLabel(any())).thenReturn("Example App");
        when(mMockActivity.getString(R.string.widget_pinning_dialog_title))
                .thenReturn("Pin widget to Home?");
        when(mMockActivity.getString(eq(R.string.widget_pinning_dialog_text), any(), any()))
                .thenReturn("Do you want to add Example App (from Example Provider) "
                        + "to your home screen?");
        when(mMockActivity.getString(R.string.widget_pinning_dialog_add))
                .thenReturn("Add");
        when(mMockActivity.getString(R.string.widget_pinning_dialog_cancel))
                .thenReturn("Cancel");

        // Set up WidgetRepository mock
        when(WidgetRepository.getInstance(any())).thenReturn(mMockRepository);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        // Set up WidgetTrampolineActivity mock
        when(WidgetTrampolineActivity.createConfigIntent(any(), anyInt(), any(PendingIntent.class)))
                .thenReturn(mMockTrampolineIntent);

        // Set up AlertDialogBuilder mock
        mMockBuilder = mock(AlertDialogBuilder.class);
        when(mMockBuilder.setTitle(any(CharSequence.class))).thenReturn(mMockBuilder);
        when(mMockBuilder.setMessage(any(CharSequence.class))).thenReturn(mMockBuilder);
        doAnswer(invocation -> {
            mPositiveListener = invocation.getArgument(1);
            return mMockBuilder;
        }).when(mMockBuilder).setPositiveButton(any(CharSequence.class), any());
        doAnswer(invocation -> {
            mNegativeListener = invocation.getArgument(1);
            return mMockBuilder;
        }).when(mMockBuilder).setNegativeButton(any(CharSequence.class), any());
        doAnswer(invocation -> {
            mCancelListener = invocation.getArgument(0);
            return mMockBuilder;
        }).when(mMockBuilder).setOnCancelListener(any());
        when(mMockBuilder.show()).thenReturn(null);

        PendingIntent mockConfigResultIntent = mock(PendingIntent.class);
        when(PendingIntent.getBroadcast(any(), anyInt(), any(), anyInt()))
                .thenReturn(mockConfigResultIntent);

        mHandler = spy(new RequestPinFlowHandler(mMockActivity, mMockAppWidgetManager,
                mMockAppWidgetHost));
        Mockito.doReturn(mMockBuilder).when(mHandler).createAlertDialogBuilder();

        // Capture the registered receiver
        ArgumentCaptor<BroadcastReceiver> receiverCaptor =
                ArgumentCaptor.forClass(BroadcastReceiver.class);
        mHandler.register();
        verify(mMockActivity).registerReceiver(receiverCaptor.capture(), any(IntentFilter.class),
                eq(RequestPinFlowHandler.PERMISSION_REQUEST_PIN_WIDGET), any(), anyInt());
        mReceiver = receiverCaptor.getValue();
    }

    @After
    public void tearDown() {
        mHandler.unregister();
    }

    @Test
    public void register_registersReceiver() {
        // Assert
        assertNotNull(mReceiver);
    }

    @Test
    public void unregister_unregistersReceiver() {
        // Act
        mHandler.unregister();

        // Assert
        verify(mMockActivity).unregisterReceiver(mReceiver);
    }

    @Test
    public void onReceive_validIntent_showsDialog() {
        // Act
        sendBroadcast(mProvider, mMockReplyIntent);

        // Assert
        verify(mMockBuilder).setTitle("Pin widget to Home?");
        verify(mMockBuilder).setMessage(
                "Do you want to add Example App (from Example Provider) to your home screen?");
        verify(mMockBuilder).show();
    }

    @Test
    public void dialog_addClick_noConfig_bindsAndPins() throws Exception {
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        int widgetId = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId, mProvider)).thenReturn(true);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        verify(mMockRepository).addPinnedWidget(mProvider, widgetId);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(true, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void dialog_addClick_withConfig_startsConfigActivity() throws Exception {
        mProviderInfo.configure = new ComponentName("com.example.app",
                "com.example.app.ConfigActivity");
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        int widgetId = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId, mProvider))
                .thenReturn(true);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        ArgumentCaptor<PendingIntent> pendingIntentCaptor =
                ArgumentCaptor.forClass(PendingIntent.class);
        ExtendedMockito.verify(() -> WidgetTrampolineActivity.createConfigIntent(
                eq(mMockActivity), eq(widgetId), pendingIntentCaptor.capture()));
        assertNotNull(pendingIntentCaptor.getValue());

        verify(mMockTrampolineIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        verify(mMockActivity).startActivity(mMockTrampolineIntent);

        verify(mMockRepository, never()).addPinnedWidget(any(), anyInt());
        verify(mMockReplyIntent, never()).send(any(), anyInt(), any());
    }

    @Test
    public void onWidgetConfigured_pinsAndReplies() throws Exception {
        mProviderInfo.configure = new ComponentName("com.example.app",
                "com.example.app.ConfigActivity");
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        int widgetId = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId, mProvider))
                .thenReturn(true);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        ExtendedMockito.verify(() -> WidgetTrampolineActivity.createConfigIntent(
                eq(mMockActivity), eq(widgetId), any(PendingIntent.class)));

        Intent resultIntent = new Intent(RequestPinFlowHandler.ACTION_WIDGET_CONFIGURE_RESULT);
        resultIntent.putExtra("extra_result_code", Activity.RESULT_OK);
        resultIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        mReceiver.onReceive(mMockActivity, resultIntent);

        verify(mMockRepository).addPinnedWidget(mProvider, widgetId);
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(true, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void onWidgetConfigFailed_deletesIdAndReplies() throws Exception {
        mProviderInfo.configure = new ComponentName("com.example.app",
                "com.example.app.ConfigActivity");
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        int widgetId = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId, mProvider))
                .thenReturn(true);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        ExtendedMockito.verify(() -> WidgetTrampolineActivity.createConfigIntent(
                eq(mMockActivity), eq(widgetId), any(PendingIntent.class)));

        Intent resultIntent = new Intent(RequestPinFlowHandler.ACTION_WIDGET_CONFIGURE_RESULT);
        resultIntent.putExtra("extra_result_code", Activity.RESULT_CANCELED);
        resultIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        mReceiver.onReceive(mMockActivity, resultIntent);

        verify(mMockAppWidgetHost).deleteAppWidgetId(widgetId);
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(false, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void dialog_cancelClick_repliesNegatively() throws Exception {
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mNegativeListener);

        mNegativeListener.onClick(null, DialogInterface.BUTTON_NEGATIVE);

        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(false, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void dialog_bindFailure_deletesIdAndReplies() throws Exception {
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        int widgetId = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId, mProvider))
                .thenReturn(false);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(List.of(mProviderInfo));

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        verify(mMockAppWidgetHost).deleteAppWidgetId(widgetId);
        verify(mMockRepository, never()).addPinnedWidget(any(), anyInt());
        ArgumentCaptor<Intent> intentCaptor = ArgumentCaptor.forClass(Intent.class);
        verify(mMockReplyIntent).send(any(), anyInt(), intentCaptor.capture());
        assertEquals(false, intentCaptor.getValue()
                .getBooleanExtra(EXTRA_RESPONSE_ACCEPTED, false));
    }

    @Test
    public void concurrentRequests_areQueued() throws Exception {
        PendingIntent mockReplyIntent2 = mock(PendingIntent.class);
        ComponentName provider2 = new ComponentName("com.example.app2",
                "com.example.app2.WidgetProvider");
        AppWidgetProviderInfo providerInfo2 = new AppWidgetProviderInfo();
        providerInfo2.provider = provider2;
        providerInfo2.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(providerInfo2.providerInfo.loadLabel(any())).thenReturn("Widget Label 2");

        when(mMockAppWidgetManager.getInstalledProviders())
                .thenReturn(List.of(mProviderInfo, providerInfo2));

        sendBroadcast(mProvider, mMockReplyIntent);

        DialogInterface.OnClickListener posListener1 = mPositiveListener;
        assertNotNull(posListener1);

        mPositiveListener = null;
        mNegativeListener = null;

        sendBroadcast(provider2, mockReplyIntent2);

        assertNull(mPositiveListener);

        int widgetId1 = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId1);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId1, mProvider))
                .thenReturn(true);

        posListener1.onClick(null, DialogInterface.BUTTON_POSITIVE);

        verify(mMockRepository).addPinnedWidget(mProvider, widgetId1);
        verify(mMockReplyIntent).send(any(), anyInt(), any());

        assertNotNull(mPositiveListener);

        int widgetId2 = 456;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId2);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId2, provider2))
                .thenReturn(true);

        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        verify(mMockRepository).addPinnedWidget(provider2, widgetId2);
        verify(mockReplyIntent2).send(any(), anyInt(), any());
    }

    @Test
    public void saveState_savesActiveRequestAndQueue() throws Exception {
        mProviderInfo.configure = new ComponentName("com.example.app",
                "com.example.app.ConfigActivity");
        PendingIntent mockReplyIntent2 = mock(PendingIntent.class);
        ComponentName provider2 = new ComponentName("com.example.app2",
                "com.example.app2.WidgetProvider");
        AppWidgetProviderInfo providerInfo2 = new AppWidgetProviderInfo();
        providerInfo2.provider = provider2;
        providerInfo2.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(providerInfo2.providerInfo.loadLabel(any())).thenReturn("Widget Label 2");

        when(mMockAppWidgetManager.getInstalledProviders())
                .thenReturn(List.of(mProviderInfo, providerInfo2));

        // 1. Send first request -> active (shows dialog)
        sendBroadcast(mProvider, mMockReplyIntent);
        assertNotNull(mPositiveListener);

        // Accept dialog -> allocates ID (123)
        int widgetId1 = 123;
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(widgetId1);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(widgetId1, mProvider))
                .thenReturn(true);
        mPositiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);

        // 2. Send second request -> queued
        sendBroadcast(provider2, mockReplyIntent2);

        // 3. Save state
        Bundle bundle = new Bundle();
        mHandler.saveState(bundle);

        // 4. Verify bundle content
        ArrayList<ComponentName> providers = bundle.getParcelableArrayList(
                RequestPinFlowHandler.KEY_PROVIDERS, ComponentName.class);
        ArrayList<PendingIntent> replyIntents = bundle.getParcelableArrayList(
                RequestPinFlowHandler.KEY_REPLY_INTENTS, PendingIntent.class);
        ArrayList<Integer> ids = bundle.getIntegerArrayList(RequestPinFlowHandler.KEY_IDS);

        assertNotNull(providers);
        assertNotNull(replyIntents);
        assertNotNull(ids);

        assertEquals(2, providers.size());
        assertEquals(mProvider, providers.get(0));
        assertEquals(provider2, providers.get(1));

        assertEquals(2, replyIntents.size());
        assertEquals(mMockReplyIntent, replyIntents.get(0));
        assertEquals(mockReplyIntent2, replyIntents.get(1));

        assertEquals(2, ids.size());
        assertEquals(Integer.valueOf(123), ids.get(0));
        assertEquals(Integer.valueOf(AppWidgetManager.INVALID_APPWIDGET_ID), ids.get(1));
    }

    @Test
    public void restoreState_restoresActiveRequestAndQueue() throws Exception {
        PendingIntent mockReplyIntent2 = mock(PendingIntent.class);
        ComponentName provider2 = new ComponentName("com.example.app2",
                "com.example.app2.WidgetProvider");
        AppWidgetProviderInfo providerInfo2 = new AppWidgetProviderInfo();
        providerInfo2.provider = provider2;
        providerInfo2.providerInfo = mock(android.content.pm.ActivityInfo.class);
        when(providerInfo2.providerInfo.loadLabel(any())).thenReturn("Widget Label 2");

        when(mMockAppWidgetManager.getInstalledProviders())
                .thenReturn(List.of(mProviderInfo, providerInfo2));

        // Prepare bundle manually
        Bundle bundle = new Bundle();
        ArrayList<ComponentName> providers = new ArrayList<>(
                List.of(mProvider, provider2));
        ArrayList<PendingIntent> replyIntents = new ArrayList<>(
                List.of(mMockReplyIntent, mockReplyIntent2));
        ArrayList<Integer> ids = new ArrayList<>(
                List.of(123, AppWidgetManager.INVALID_APPWIDGET_ID));

        bundle.putParcelableArrayList(RequestPinFlowHandler.KEY_PROVIDERS, providers);
        bundle.putParcelableArrayList(RequestPinFlowHandler.KEY_REPLY_INTENTS, replyIntents);
        bundle.putIntegerArrayList(RequestPinFlowHandler.KEY_IDS, ids);

        // Restore state (active request has valid ID, so it shouldn't show dialog)
        mHandler.restoreState(bundle);
        assertNull(mPositiveListener); // No dialog shown

        // Verify active request is restored by sending success broadcast for it
        Intent resultIntent = new Intent(RequestPinFlowHandler.ACTION_WIDGET_CONFIGURE_RESULT);
        resultIntent.putExtra("extra_result_code", Activity.RESULT_OK);
        resultIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 123);
        mReceiver.onReceive(mMockActivity, resultIntent);

        verify(mMockRepository).addPinnedWidget(mProvider, 123);
        verify(mMockReplyIntent).send(any(), anyInt(), any());

        // Verify queue is restored: after active finishes, the next queued item should be
        // processed (shows dialog)
        assertNotNull(mPositiveListener); // Dialog shown for provider2
    }

    @Test
    public void restoreState_activeRequestPendingConfirmation_reinitiatesFlow() throws Exception {
        // Prepare bundle with active request having INVALID_APPWIDGET_ID
        Bundle bundle = new Bundle();
        ArrayList<ComponentName> providers = new ArrayList<>(List.of(mProvider));
        ArrayList<PendingIntent> replyIntents = new ArrayList<>(
                List.of(mMockReplyIntent));
        ArrayList<Integer> ids = new ArrayList<>(
                List.of(AppWidgetManager.INVALID_APPWIDGET_ID));

        bundle.putParcelableArrayList(RequestPinFlowHandler.KEY_PROVIDERS, providers);
        bundle.putParcelableArrayList(RequestPinFlowHandler.KEY_REPLY_INTENTS, replyIntents);
        bundle.putIntegerArrayList(RequestPinFlowHandler.KEY_IDS, ids);

        // Restore state
        mHandler.restoreState(bundle);

        // Verify dialog is shown immediately (re-initiating the flow)
        assertNotNull(mPositiveListener);
    }

    private void sendBroadcast(ComponentName provider, PendingIntent replyIntent) {
        Intent intent = new Intent(ACTION_MANUAL_PIN);
        intent.putExtra(EXTRA_APPWIDGET_PROVIDER, provider);
        intent.putExtra(EXTRA_REPLY_PENDING_INTENT, replyIntent);
        mReceiver.onReceive(mMockActivity, intent);
    }
}
