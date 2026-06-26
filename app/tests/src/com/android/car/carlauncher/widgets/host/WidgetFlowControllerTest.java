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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.res.Resources;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class WidgetFlowControllerTest {
    @Mock
    private Context mMockContext;
    @Mock
    private Resources mMockResources;
    @Mock
    private LifecycleOwner mMockLifecycleOwner;
    @Mock
    private Lifecycle mMockLifecycle;
    @Mock
    private WidgetHostAdapter mMockAdapter;
    @Mock
    private AppWidgetManager mMockAppWidgetManager;
    @Mock
    private WidgetRepository mMockWidgetRepository;
    @Mock
    private CarAppWidgetHost mMockAppWidgetHost;
    @Mock
    private CarAppWidgetHostView mMockHostView;

    private WidgetFlowController mController;
    private ComponentName mProvider1;
    private AppWidgetProviderInfo mInfo1;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        when(mMockContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getDimension(anyInt())).thenReturn(100f);

        mProvider1 = new ComponentName("com.android.car.carlauncher", ".TestProvider1");
        mInfo1 = new AppWidgetProviderInfo();
        mInfo1.provider = mProvider1;
        List<AppWidgetProviderInfo> installedProviders = new ArrayList<>();
        installedProviders.add(mInfo1);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(installedProviders);

        mController = new WidgetFlowController(mMockContext, mMockAdapter,
                mMockAppWidgetHost, mMockAppWidgetManager, mMockWidgetRepository);
        clearInvocations(mMockAdapter);
    }

    @Test
    public void testSyncWidgets_withEmptyList_publishesOnlyMediaCard() {
        mController.syncWidgets(Collections.emptyList());

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 1
                && list.get(0).type() == WidgetItem.Type.MEDIA_CARD
        ));
    }

    @Test
    public void testSyncWidgets_alreadyBoundWidget_inflatesAndRenders() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1, appWidgetId);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        verify(mMockWidgetRepository, never()).updateWidgetId(any(), anyInt());
        verify(mMockHostView).bind(eq(mInfo1), anyInt(), anyInt());
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0).type() == WidgetItem.Type.MEDIA_CARD
                && list.get(1).type() == WidgetItem.Type.WIDGET
                && list.get(1).widgetId() == appWidgetId
                && list.get(1).widgetView() == mMockHostView
        ));
    }

    @Test
    public void testSyncWidgets_newWidget_bindAllowed_inflatesAndRenders() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);
        when(mMockAppWidgetHost.createView(any(), eq(newAppWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);
        verify(mMockWidgetRepository).updateWidgetId(configId, newAppWidgetId);
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0).type() == WidgetItem.Type.MEDIA_CARD
                && list.get(1).type() == WidgetItem.Type.WIDGET
                && list.get(1).widgetId() == newAppWidgetId
                && list.get(1).widgetView() == mMockHostView
        ));
    }

    @Test
    public void testSyncWidgets_removesObsoleteWidgets() {
        int appWidgetId1 = 123;
        String configId1 = "config_1";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, appWidgetId1);
        List<WidgetConfiguration> configs1 = new ArrayList<>();
        configs1.add(config1);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId1)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId1), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs1);
        clearInvocations(mMockAdapter);
        mController.syncWidgets(Collections.emptyList());

        verify(mMockAppWidgetHost).deleteAppWidgetId(appWidgetId1);
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 1
                && list.get(0).type() == WidgetItem.Type.MEDIA_CARD
        ));
    }

    @Test
    public void testLifecycle_onStart_startsListening() {
        mController.onStart(mMockLifecycleOwner);

        verify(mMockAppWidgetHost).startListening();
    }

    @Test
    public void testLifecycle_onStop_stopsListening() {
        mController.onStop(mMockLifecycleOwner);

        verify(mMockAppWidgetHost).stopListening();
    }

    @Test
    public void testLifecycle_onDestroy_removesObserver() {
        when(mMockLifecycleOwner.getLifecycle()).thenReturn(mMockLifecycle);

        mController.onDestroy(mMockLifecycleOwner);

        verify(mMockLifecycle).removeObserver(mController);
    }
}
