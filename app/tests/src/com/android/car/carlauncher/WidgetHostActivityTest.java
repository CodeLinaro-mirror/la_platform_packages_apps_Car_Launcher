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

package com.android.car.carlauncher;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.car.Car;
import android.car.media.CarMediaManager;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.Intent;
import android.platform.test.flag.junit.SetFlagsRule;

import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.homescreen.HomeCardManager;
import com.android.car.carlauncher.widgets.RequestPinFlowHandler;
import com.android.car.carlauncher.widgets.WidgetConfiguration;
import com.android.car.carlauncher.widgets.host.WidgetFlowController;
import com.android.car.carlauncher.widgets.host.WidgetHostViewModel;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Collections;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class WidgetHostActivityTest extends AbstractExtendedMockitoTestCase {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Mock
    private Car mMockCar;
    @Mock
    private CarMediaManager mMockCarMediaManager;

    // Static mocks to be injected into our TestWidgetHostActivity subclass
    public static WidgetFlowController sMockController;
    public static WidgetHostViewModel sMockViewModel;
    public static RequestPinFlowHandler sMockRequestPinFlowHandler;
    public static HomeCardManager sMockHomeCardManager;
    private static MutableLiveData<List<WidgetConfiguration>> sActiveWidgetsLiveData;

    @Override
    protected void onSessionBuilder(@NonNull CustomMockitoSessionBuilder builder) {
        builder.mockStatic(Car.class);
    }

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        mSetFlagsRule.enableFlags(Flags.FLAG_WIDGETS);
        when(Car.createCar(any())).thenReturn(mMockCar);
        when(mMockCar.getCarManager(Car.CAR_MEDIA_SERVICE)).thenReturn(mMockCarMediaManager);

        // Initialize mocks and live data for each test run
        sMockController = mock(WidgetFlowController.class);
        sMockViewModel = mock(WidgetHostViewModel.class);
        sMockRequestPinFlowHandler = mock(RequestPinFlowHandler.class);
        sMockHomeCardManager = mock(HomeCardManager.class);
        sActiveWidgetsLiveData = new MutableLiveData<>();
        when(sMockViewModel.getActiveWidgets()).thenReturn(sActiveWidgetsLiveData);
    }

    @Test
    public void testSyncWidgets_calledOnActiveWidgetsUpdate() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            assertNotNull(sMockController);
            assertNotNull(sMockViewModel);

            // Simulate an update from the ViewModel's active widgets LiveData
            List<WidgetConfiguration> widgets = Collections.emptyList();
            scenario.onActivity(activity -> sActiveWidgetsLiveData.setValue(widgets));

            // Verify that the controller's syncWidgets was called with the update
            verify(sMockController).syncWidgets(widgets);
        }
    }

    @Test
    public void testSetLayoutComplete_calledOnGlobalLayout() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            assertNotNull(sMockViewModel);

            // Trigger a global layout pass on the RecyclerView
            scenario.onActivity(activity -> {
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                recyclerView.getViewTreeObserver().dispatchOnGlobalLayout();
            });

            // Verify that the ViewModel was notified that layout is complete
            verify(sMockViewModel).setLayoutComplete(true);
        }
    }

    @Test
    public void testWidgetsFlagDisabled_doesNotInteractWithWidgetComponents() {
        // Arrange
        mSetFlagsRule.disableFlags(Flags.FLAG_WIDGETS);

        // Act
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            // Assert
            verify(sMockViewModel, never()).getActiveWidgets();
        }
    }

    @Test
    public void testWidgetsFlagEnabled_observesActiveWidgets() {
        // Arrange
        // FLAG_WIDGETS is enabled in setUp()

        // Act
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {

            // Assert
            verify(sMockViewModel, atLeastOnce()).getActiveWidgets();
        }
    }

    @Test
    public void testOnActivityResult_configured_callsOnWidgetConfigured() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                Intent data = new Intent();
                data.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 123);
                activity.onActivityResult(RequestPinFlowHandler.REQUEST_CONFIGURE,
                        Activity.RESULT_OK, data);
            });
            verify(sMockRequestPinFlowHandler).onWidgetConfigured(123);
        }
    }

    @Test
    public void testOnActivityResult_configFailed_callsOnWidgetConfigFailed() {
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                Intent data = new Intent();
                data.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 123);
                activity.onActivityResult(RequestPinFlowHandler.REQUEST_CONFIGURE,
                        Activity.RESULT_CANCELED, data);
            });
            verify(sMockRequestPinFlowHandler).onWidgetConfigFailed(123);
        }
    }

    @Test
    public void testWidgetsFlagDisabled_setsMediaCardInAdapter() {
        // Arrange
        mSetFlagsRule.disableFlags(Flags.FLAG_WIDGETS);
        int[] itemCount = new int[1];

        // Act
        try (ActivityScenario<TestWidgetHostActivity> scenario =
                     ActivityScenario.launch(TestWidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                RecyclerView recyclerView = activity.findViewById(R.id.widget_recycler_view);
                if (recyclerView != null && recyclerView.getAdapter() != null) {
                    itemCount[0] = recyclerView.getAdapter().getItemCount();
                }
            });
        }

        // Assert
        assertTrue("Adapter should contain the fallback media card", itemCount[0] > 0);
    }

    /**
     * Test subclass of WidgetHostActivity that overrides the dependency creation methods
     * to return our pre-configured mock instances. Must be public static so that the
     * Android framework can instantiate it.
     */
    public static class TestWidgetHostActivity extends WidgetHostActivity {

        @Override
        protected WidgetFlowController createWidgetFlowController() {
            return sMockController;
        }

        @Override
        protected WidgetHostViewModel acquireViewModel() {
            return sMockViewModel;
        }

        @Override
        protected RequestPinFlowHandler createRequestPinFlowHandler() {
            return sMockRequestPinFlowHandler;
        }

        @Override
        protected HomeCardManager createHomeCardManager() {
            return sMockHomeCardManager;
        }
    }
}
