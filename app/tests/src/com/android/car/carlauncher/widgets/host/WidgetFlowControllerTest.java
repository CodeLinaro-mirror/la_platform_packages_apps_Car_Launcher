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
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.widgets.CarAppWidgetHost;
import com.android.car.carlauncher.widgets.CarAppWidgetHostView;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.WidgetRepository;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class WidgetFlowControllerTest {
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
    @Mock
    private WidgetBindManager mMockBindManager;
    @Mock
    private WidgetConfigManager mMockConfigManager;

    private WidgetFlowController mController;
    private ComponentName mProvider1;
    private AppWidgetProviderInfo mInfo1;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        Context context = spy(ApplicationProvider.getApplicationContext());

        mProvider1 = new ComponentName("com.android.car.carlauncher", ".TestProvider1");
        mInfo1 = new AppWidgetProviderInfo();
        mInfo1.provider = mProvider1;
        mInfo1.providerInfo = new ActivityInfo();
        mInfo1.providerInfo.nonLocalizedLabel = "Test Widget Label";

        List<AppWidgetProviderInfo> installedProviders = new ArrayList<>();
        installedProviders.add(mInfo1);
        when(mMockAppWidgetManager.getInstalledProviders()).thenReturn(installedProviders);

        mController = new WidgetFlowController(context, mMockAdapter,
                mMockAppWidgetHost, mMockAppWidgetManager, mMockWidgetRepository,
                mMockBindManager, mMockConfigManager);
        clearInvocations(mMockAdapter);
    }

    @Test
    public void testSyncWidgets_withEmptyList_publishesBaseItems() {
        mController.syncWidgets(Collections.emptyList());

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AddWidgetButtonItem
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

        verify(mMockWidgetRepository).updateWidgetId(eq(configId), eq(appWidgetId));
        verify(mMockHostView).bind(eq(mInfo1), anyInt(), anyInt());
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == appWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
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
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_newWidget_bindNotAllowed_rendersPlaceholder() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(false);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() instanceof PendingWidgetView
                && ((PendingWidgetView) widget.widgetView()).getState()
                        == PendingWidgetView.State.NEEDS_BIND
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_newWidget_requiresConfiguration_rendersPlaceholder() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);

        mController.syncWidgets(configs);

        verify(mMockAppWidgetHost).allocateAppWidgetId();
        verify(mMockAppWidgetManager).bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1);
        verify(mMockConfigManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));

        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == newAppWidgetId
                && widget.widgetView() instanceof PendingWidgetView
                && ((PendingWidgetView) widget.widgetView()).getState()
                        == PendingWidgetView.State.NEEDS_CONFIG
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testSyncWidgets_alreadyConfiguredWidget_rendersLiveViewDirectly() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1, appWidgetId);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);

        verify(mMockWidgetRepository).updateWidgetId(eq(configId), eq(appWidgetId));
        org.mockito.Mockito.verifyNoInteractions(mMockConfigManager);
        verify(mMockHostView).bind(eq(mInfo1), anyInt(), anyInt());
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 3
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AppWidgetItem widget
                && widget.appWidgetId() == appWidgetId
                && widget.widgetView() == mMockHostView
                && list.get(2) instanceof WidgetItem.AddWidgetButtonItem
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
                list.size() == 2
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AddWidgetButtonItem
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

    @Test
    public void testCleanUpFailedWidget_removesFromRepoAndActiveWidgetsAndRefreshesUI() {
        int appWidgetId = 123;
        String configId = "config_1";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1, appWidgetId);
        List<WidgetConfiguration> configs = Collections.singletonList(config);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId), eq(mInfo1)))
                .thenReturn(mMockHostView);

        // First sync to populate mActiveWidgets and adapter items
        mController.syncWidgets(configs);

        // Configure repository mock to return empty list of widgets
        when(mMockWidgetRepository.getWidgets()).thenReturn(Collections.emptyList());

        clearInvocations(mMockAdapter);

        // Trigger cleanup
        mController.cleanUpFailedWidget(appWidgetId, configId);

        // Verify repository and host cleanup
        verify(mMockWidgetRepository).removeWidget(configId);
        verify(mMockAppWidgetHost).deleteAppWidgetId(appWidgetId);

        // Verify UI is immediately refreshed and placeholder is dropped
        verify(mMockAdapter).setItems(argThat(list ->
                list.size() == 2
                && list.get(0) instanceof WidgetItem.HomeCardItem
                && list.get(1) instanceof WidgetItem.AddWidgetButtonItem
        ));
    }

    @Test
    public void testPlaceholderClick_needsBind_startsBindFlowWithoutCanceling() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(false);

        // Sync to render placeholder
        mController.syncWidgets(configs);

        // Capture the items passed to adapter
        ArgumentCaptor<List<WidgetItem>> listCaptor = ArgumentCaptor.forClass(List.class);
        verify(mMockAdapter, times(2)).setItems(listCaptor.capture());

        List<WidgetItem> items = listCaptor.getValue();
        WidgetItem.AppWidgetItem appWidgetItem = (WidgetItem.AppWidgetItem) items.get(1);
        PendingWidgetView placeholder = (PendingWidgetView) appWidgetItem.widgetView();

        // Perform click
        placeholder.performClick();

        // Verify bind manager start was called, but cancel was NOT called
        verify(mMockBindManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
        verifyNoInteractions(mMockConfigManager);
        verify(mMockBindManager, never()).cancelActiveRequest();
    }

    @Test
    public void testPlaceholderClick_needsConfig_startsConfigFlowWithoutCanceling() {
        int newAppWidgetId = 456;
        String configId = "config_new";
        WidgetConfiguration config = new WidgetConfiguration(configId, mProvider1,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        List<WidgetConfiguration> configs = Collections.singletonList(config);

        mInfo1.configure = new ComponentName("com.android.car.carlauncher",
                ".TestConfigActivity");

        when(mMockAppWidgetHost.allocateAppWidgetId()).thenReturn(newAppWidgetId);
        when(mMockAppWidgetManager.bindAppWidgetIdIfAllowed(newAppWidgetId, mProvider1))
                .thenReturn(true);

        // Sync to render placeholder
        mController.syncWidgets(configs);

        // Capture the items passed to adapter
        ArgumentCaptor<List<WidgetItem>> listCaptor = ArgumentCaptor.forClass(List.class);
        verify(mMockAdapter, times(2)).setItems(listCaptor.capture());

        List<WidgetItem> items = listCaptor.getValue();
        WidgetItem.AppWidgetItem appWidgetItem = (WidgetItem.AppWidgetItem) items.get(1);
        PendingWidgetView placeholder = (PendingWidgetView) appWidgetItem.widgetView();

        // Clear auto-start invocation from syncWidgets
        clearInvocations(mMockConfigManager);

        // Perform click
        placeholder.performClick();

        // Verify config manager start was called, but cancel was NOT called
        verify(mMockConfigManager).start(eq(configId), eq(newAppWidgetId), eq(mInfo1));
        verifyNoInteractions(mMockBindManager);
        verify(mMockConfigManager, never()).cancelActiveRequest();
    }

    @Test
    public void testOnMoveWidgetClicked_swapWithWidget_reordersWidgets() {
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, 100);
        WidgetConfiguration config2 = new WidgetConfiguration(configId2, mProvider1, 101);

        List<WidgetConfiguration> configs = new ArrayList<>();
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);

        mController.onMoveWidgetClicked(configId1, 1);

        verify(mMockWidgetRepository).reorderWidgets(
                eq(java.util.Arrays.asList(configId2, configId1)));
    }

    @Test
    public void testOnMoveWidgetClicked_swapWithHomeCard_updatesHomeCardIndex() {
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, 100);
        WidgetConfiguration config2 = new WidgetConfiguration(configId2, mProvider1, 101);

        List<WidgetConfiguration> configs = new ArrayList<>();
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);

        // Move config1 (UI pos 1) left (-1) -> should swap with Home Card (UI pos 0)
        mController.onMoveWidgetClicked(configId1, -1);

        // Home Card should move to 1
        verify(mMockWidgetRepository).setHomeCardIndex(1);
        verify(mMockWidgetRepository, never()).reorderWidgets(any());
    }

    @Test
    public void testOnMoveWidgetClicked_moveToInvalidPos_doesNothing() {
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, 100);
        WidgetConfiguration config2 = new WidgetConfiguration(configId2, mProvider1, 101);

        List<WidgetConfiguration> configs = new ArrayList<>();
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);

        // Move config2 (UI pos 2) right (+1) -> to UI pos 3 (invalid, N=2)
        mController.onMoveWidgetClicked(configId2, 1);

        verify(mMockWidgetRepository, never()).setHomeCardIndex(anyInt());
        verify(mMockWidgetRepository, never()).reorderWidgets(any());
    }

    @Test
    public void testOnMoveHomeCardClicked_validMoveRight_updatesRepository() {
        int appWidgetId1 = 123;
        int appWidgetId2 = 456;
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, appWidgetId1);
        WidgetConfiguration config2 = new WidgetConfiguration(configId2, mProvider1, appWidgetId2);
        List<WidgetConfiguration> configs = java.util.Arrays.asList(config1, config2);

        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId1)).thenReturn(mInfo1);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId2)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId1), eq(mInfo1)))
                .thenReturn(mMockHostView);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId2), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);
        clearInvocations(mMockWidgetRepository);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);

        // Move right
        mController.onMoveHomeCardClicked(1);

        verify(mMockWidgetRepository).setHomeCardIndex(1);
    }

    @Test
    public void testOnMoveHomeCardClicked_validMoveLeft_updatesRepository() {
        int appWidgetId1 = 123;
        int appWidgetId2 = 456;
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, appWidgetId1);
        WidgetConfiguration config2 = new WidgetConfiguration(configId2, mProvider1, appWidgetId2);
        List<WidgetConfiguration> configs = java.util.Arrays.asList(config1, config2);

        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId1)).thenReturn(mInfo1);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId2)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId1), eq(mInfo1)))
                .thenReturn(mMockHostView);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId2), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);
        clearInvocations(mMockWidgetRepository);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(2);

        // Move left
        mController.onMoveHomeCardClicked(-1);

        verify(mMockWidgetRepository).setHomeCardIndex(1);
    }

    @Test
    public void testOnMoveHomeCardClicked_invalidMove_doesNothing() {
        int appWidgetId1 = 123;
        int appWidgetId2 = 456;
        String configId1 = "config_1";
        String configId2 = "config_2";
        WidgetConfiguration config1 = new WidgetConfiguration(configId1, mProvider1, appWidgetId1);
        WidgetConfiguration config2 = new WidgetConfiguration(configId2, mProvider1, appWidgetId2);
        List<WidgetConfiguration> configs = java.util.Arrays.asList(config1, config2);

        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId1)).thenReturn(mInfo1);
        when(mMockAppWidgetManager.getAppWidgetInfo(appWidgetId2)).thenReturn(mInfo1);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId1), eq(mInfo1)))
                .thenReturn(mMockHostView);
        when(mMockAppWidgetHost.createView(any(), eq(appWidgetId2), eq(mInfo1)))
                .thenReturn(mMockHostView);

        mController.syncWidgets(configs);
        clearInvocations(mMockWidgetRepository);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);

        // Case 1: At 0, try to move left
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);
        mController.onMoveHomeCardClicked(-1);
        verify(mMockWidgetRepository, never()).setHomeCardIndex(anyInt());

        // Case 2: At max (2), try to move right
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(2);
        mController.onMoveHomeCardClicked(1);
        verify(mMockWidgetRepository, never()).setHomeCardIndex(anyInt());
    }

    @Test
    public void testOnRemoveWidgetClicked_beforeHomeCard_decrementsHomeCardIndex() {
        List<WidgetConfiguration> configs = new ArrayList<>();
        WidgetConfiguration config1 = new WidgetConfiguration("id1", mProvider1, 1);
        WidgetConfiguration config2 = new WidgetConfiguration("id2", mProvider1, 2);
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(1);

        mController.onRemoveWidgetClicked("id1");

        verify(mMockWidgetRepository).setHomeCardIndex(0);
        verify(mMockWidgetRepository).removeWidget("id1");
    }

    @Test
    public void testOnRemoveWidgetClicked_afterHomeCard_doesNotDecrementHomeCardIndex() {
        List<WidgetConfiguration> configs = new ArrayList<>();
        WidgetConfiguration config1 = new WidgetConfiguration("id1", mProvider1, 1);
        WidgetConfiguration config2 = new WidgetConfiguration("id2", mProvider1, 2);
        configs.add(config1);
        configs.add(config2);

        when(mMockWidgetRepository.getWidgets()).thenReturn(configs);
        when(mMockWidgetRepository.getHomeCardIndex()).thenReturn(0);

        mController.onRemoveWidgetClicked("id2");

        verify(mMockWidgetRepository, never()).setHomeCardIndex(anyInt());
        verify(mMockWidgetRepository).removeWidget("id2");
    }
}
