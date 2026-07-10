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

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

@RunWith(AndroidJUnit4.class)
public class WidgetRepositoryTest {

    private static final String[] FAKE_INITIAL_WIDGET_LIST = new String[] {
            "com.android.car.carlauncher/.FakeWidget1",
            "com.android.car.carlauncher/.FakeWidget2"
    };

    @Rule
    public InstantTaskExecutorRule mInstantTaskExecutorRule = new InstantTaskExecutorRule();

    private Context mMockedContext;
    private Resources mMockedResources;
    private SharedPreferences mMockedPrefs;
    private SharedPreferences.Editor mMockedEditor;
    private String mPersistedWidgets;
    private WidgetRepository mRepository;

    @Before
    public void setUp() {
        mMockedContext = mock(Context.class);
        mMockedResources = mock(Resources.class);
        mMockedPrefs = mock(SharedPreferences.class);
        mMockedEditor = mock(SharedPreferences.Editor.class);

        when(mMockedContext.getResources()).thenReturn(mMockedResources);
        when(mMockedContext.getApplicationContext()).thenReturn(mMockedContext);
        when(mMockedContext.createDeviceProtectedStorageContext()).thenReturn(mMockedContext);
        when(mMockedContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mMockedPrefs);

        when(mMockedPrefs.edit()).thenReturn(mMockedEditor);
        when(mMockedEditor.putString(anyString(), anyString())).thenReturn(mMockedEditor);

        // Simulate SharedPreferences behavior
        mPersistedWidgets = null;
        when(mMockedPrefs.getString(eq("persisted_widgets"), any())).thenAnswer(
                invocation -> mPersistedWidgets != null
                        ? mPersistedWidgets : invocation.getArgument(1));

        when(mMockedEditor.putString(eq("persisted_widgets"), anyString())).thenAnswer(
                invocation -> {
                    mPersistedWidgets = invocation.getArgument(1);
                    return mMockedEditor;
                });

        when(mMockedResources.getStringArray(R.array.config_initialAppWidgets))
                .thenReturn(FAKE_INITIAL_WIDGET_LIST);

        WidgetRepository.resetInstance();
        mRepository = WidgetRepository.getInstance(mMockedContext);
    }

    @Test
    public void testGetWidgets_initializesWithDefaults() {
        List<WidgetConfiguration> widgets = getValue(mRepository.getWidgets());

        assertThat(widgets).hasSize(FAKE_INITIAL_WIDGET_LIST.length);
        for (int i = 0; i < FAKE_INITIAL_WIDGET_LIST.length; i++) {
            ComponentName expectedComponent = ComponentName
                    .unflattenFromString(FAKE_INITIAL_WIDGET_LIST[i]);
            assertThat(widgets.get(i).provider()).isEqualTo(expectedComponent);
            assertThat(widgets.get(i).appWidgetId())
                    .isEqualTo(AppWidgetManager.INVALID_APPWIDGET_ID);
            assertThat(widgets.get(i).id()).isNotEmpty();
        }
    }

    @Test
    public void testUpdateWidgetId() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        WidgetConfiguration target = initial.get(0);
        String configId = target.id();
        int newWidgetId = 999;

        mRepository.updateWidgetId(configId, newWidgetId);
        List<WidgetConfiguration> updated = getValue(mRepository.getWidgets());

        WidgetConfiguration updatedConfig = findConfig(updated, configId);
        assertThat(updatedConfig).isNotNull();
        assertThat(updatedConfig.appWidgetId()).isEqualTo(newWidgetId);
        assertThat(updatedConfig.provider()).isEqualTo(target.provider());
    }

    @Test
    public void testRemoveWidget_configExists_configRemoved() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        WidgetConfiguration target = initial.get(0);
        String configId = target.id();
        int initialSize = initial.size();

        mRepository.removeWidget(configId);
        List<WidgetConfiguration> updated = getValue(mRepository.getWidgets());

        assertThat(updated).hasSize(initialSize - 1);
        assertThat(findConfig(updated, configId)).isNull();
    }

    @Test
    public void testAddWidget() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        int initialSize = initial.size();
        ComponentName newProvider = new ComponentName("com.pkg.new", "com.pkg.new.Provider");

        mRepository.addWidget(newProvider);
        List<WidgetConfiguration> updated = getValue(mRepository.getWidgets());

        assertThat(updated).hasSize(initialSize + 1);
        // Find the newly added config
        WidgetConfiguration newConfig = null;
        for (WidgetConfiguration config : updated) {
            if (config.provider().equals(newProvider)) {
                newConfig = config;
                break;
            }
        }
        assertThat(newConfig).isNotNull();
        assertThat(newConfig.appWidgetId()).isEqualTo(AppWidgetManager.INVALID_APPWIDGET_ID);
        assertThat(newConfig.id()).isNotEmpty();
    }

    @Test
    public void testAddWidgetWithId() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        int initialSize = initial.size();
        ComponentName newProvider = new ComponentName("com.pkg.new", "com.pkg.new.Provider");

        mRepository.addWidget(newProvider, 100);
        List<WidgetConfiguration> updated = getValue(mRepository.getWidgets());

        assertThat(updated).hasSize(initialSize + 1);
        // Find the newly added config
        WidgetConfiguration newConfig = null;
        for (WidgetConfiguration config : updated) {
            if (config.provider().equals(newProvider)) {
                newConfig = config;
                break;
            }
        }
        assertThat(newConfig).isNotNull();
        assertThat(newConfig.appWidgetId()).isEqualTo(100);
        assertThat(newConfig.id()).isNotEmpty();
    }

    @Test
    public void testAddPinnedWidget_newProvider_addsConfiguration() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        int initialSize = initial.size();
        ComponentName newProvider = new ComponentName("com.pkg.new", "com.pkg.new.Provider");

        mRepository.addPinnedWidget(newProvider, 100);
        List<WidgetConfiguration> updated = getValue(mRepository.getWidgets());

        assertThat(updated).hasSize(initialSize + 1);
        WidgetConfiguration newConfig = updated.get(updated.size() - 1);
        assertThat(newConfig.provider()).isEqualTo(newProvider);
        assertThat(newConfig.appWidgetId()).isEqualTo(100);
        assertThat(newConfig.id()).isNotEmpty();
    }

    @Test
    public void testRemoveWidget_configDoesNotExist_doesNotPostUpdate() {
        final int[] changeCount = { 0 };
        Observer<List<WidgetConfiguration>> observer = widgetConfigurations -> changeCount[0]++;
        mRepository.getWidgets().observeForever(observer);
        // Reset is needed because observeForever sends an initial callback
        changeCount[0] = 0;

        mRepository.removeWidget("non-existent-id");

        assertThat(changeCount[0]).isEqualTo(0);
        mRepository.getWidgets().removeObserver(observer);
    }

    @Test
    public void testUpdateWidgetId_configDoesNotExist_doesNotPostUpdate() {
        final int[] changeCount = { 0 };
        Observer<List<WidgetConfiguration>> observer = widgetConfigurations -> changeCount[0]++;
        mRepository.getWidgets().observeForever(observer);
        // Reset is needed because observeForever sends an initial callback
        changeCount[0] = 0;

        mRepository.updateWidgetId("non-existent-id", 999);

        assertThat(changeCount[0]).isEqualTo(0);
        mRepository.getWidgets().removeObserver(observer);
    }

    @Test
    public void firstBoot_loadsDefaultsFromResources() {
        // SharedPreferences returns null in setUp, so it should have loaded defaults
        List<WidgetConfiguration> widgets = getValue(mRepository.getWidgets());

        assertThat(widgets).hasSize(FAKE_INITIAL_WIDGET_LIST.length);
        assertThat(mPersistedWidgets).isNotNull();
    }

    @Test
    public void recreatingRepository_restoresPersistedWidgets() {
        ComponentName newProvider = new ComponentName("com.pkg.new", "com.pkg.new.Provider");
        mRepository.addWidget(newProvider, 100);

        assertThat(mPersistedWidgets).isNotNull();

        WidgetRepository.resetInstance();
        WidgetRepository newRepository = WidgetRepository.getInstance(mMockedContext);

        List<WidgetConfiguration> widgets = getValue(newRepository.getWidgets());
        assertThat(widgets).hasSize(FAKE_INITIAL_WIDGET_LIST.length + 1);

        WidgetConfiguration restoredNewConfig = null;
        for (WidgetConfiguration config : widgets) {
            if (config.provider().equals(newProvider)) {
                restoredNewConfig = config;
                break;
            }
        }
        assertThat(restoredNewConfig).isNotNull();
        assertThat(restoredNewConfig.appWidgetId()).isEqualTo(100);
    }

    @Test
    public void testReorderWidgets_updatesOrderAndEmitsLiveData() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        assertThat(initial).hasSize(2);
        String id0 = initial.get(0).id();
        String id1 = initial.get(1).id();

        mRepository.reorderWidgets(java.util.Arrays.asList(id1, id0));

        List<WidgetConfiguration> reordered = getValue(mRepository.getWidgets());
        assertThat(reordered.get(0).id()).isEqualTo(id1);
        assertThat(reordered.get(1).id()).isEqualTo(id0);
    }

    @Test
    public void testReorderWidgets_thenRemoveWidget_cancelsPendingSaveAndSavesImmediately() {
        List<WidgetConfiguration> initial = getValue(mRepository.getWidgets());
        assertThat(initial).hasSize(2);
        String id0 = initial.get(0).id();
        String id1 = initial.get(1).id();

        mRepository.reorderWidgets(java.util.Arrays.asList(id1, id0));
        mRepository.removeWidget(id1);

        List<WidgetConfiguration> updated = getValue(mRepository.getWidgets());
        assertThat(updated).hasSize(1);
        assertThat(updated.get(0).id()).isEqualTo(id0);
        assertThat(mPersistedWidgets).isNotNull();
        assertThat(mPersistedWidgets).contains(id0);
        assertThat(mPersistedWidgets).doesNotContain(id1);
    }

    private WidgetConfiguration findConfig(List<WidgetConfiguration> list, String id) {
        for (WidgetConfiguration config : list) {
            if (config.id().equals(id)) {
                return config;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private <T> T getValue(LiveData<T> liveData) {
        final Object[] data = new Object[1];
        Observer<T> observer = new Observer<T>() {
            @Override
            public void onChanged(T t) {
                data[0] = t;
                liveData.removeObserver(this);
            }
        };
        liveData.observeForever(observer);
        return (T) data[0];
    }
}
