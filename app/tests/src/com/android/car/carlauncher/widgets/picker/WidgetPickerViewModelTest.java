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

package com.android.car.carlauncher.widgets.picker;

import static com.android.dx.mockito.inline.extended.ExtendedMockito.doReturn;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Application;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.widgets.WidgetConstants;
import com.android.car.carlauncher.widgets.WidgetRepository;

import com.google.common.util.concurrent.MoreExecutors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;

@RunWith(AndroidJUnit4.class)
public class WidgetPickerViewModelTest extends AbstractExtendedMockitoTestCase {

    @Rule
    public final InstantTaskExecutorRule mInstantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private AppWidgetManager mAppWidgetManager;
    @Mock
    private PackageManager mPackageManager;
    @Mock
    private WidgetRepository mWidgetRepository;
    @Mock
    private Application mMockApplication;

    private WidgetPickerViewModel mViewModel;

    @Override
    protected void onSessionBuilder(CustomMockitoSessionBuilder session) {
        session.spyStatic(AppWidgetManager.class);
        session.spyStatic(WidgetRepository.class);
        session.spyStatic(Executors.class);
    }

    @Before
    public void setUp() throws Exception {
        doReturn(mAppWidgetManager)
                .when(() -> AppWidgetManager.getInstance(any()));
        doReturn(mWidgetRepository)
                .when(() -> WidgetRepository.getInstance(any()));
        doReturn(MoreExecutors.newDirectExecutorService())
                .when(() -> Executors.newSingleThreadExecutor());

        when(mMockApplication.getPackageManager()).thenReturn(mPackageManager);
        when(mMockApplication.getApplicationContext()).thenReturn(mMockApplication);

        mViewModel = new WidgetPickerViewModel(mMockApplication);
    }

    @Test
    public void testRefresh_noProviders_noCreateActivities() {
        when(mPackageManager.queryIntentActivities(any(Intent.class), anyInt()))
                .thenReturn(new ArrayList<>());
        when(mAppWidgetManager.getInstalledProviders()).thenReturn(new ArrayList<>());

        mViewModel.refresh();

        assertThat(mViewModel.getFilterItems().getValue()).isEmpty();
        assertThat(mViewModel.getCreateActivityComponent().getValue()).isNull();
        assertThat(mViewModel.getPreviewItems().getValue()).isEmpty();
    }

    @Test
    public void testRefresh_withCreateActivities_showsCreateButton() {
        ResolveInfo resolveInfo = new ResolveInfo();
        resolveInfo.activityInfo = new ActivityInfo();
        resolveInfo.activityInfo.packageName = "com.pkg.create";
        resolveInfo.activityInfo.name = "com.pkg.create.CreateActivity";
        List<ResolveInfo> createActivities = List.of(resolveInfo);

        Intent expectedIntent = new Intent(WidgetConstants.ACTION_CREATE);
        // We need to match the intent precisely or use any(Intent.class)
        // queryIntentActivities is called with MATCH_DEFAULT_ONLY in code, which is 65536 (0x10000)
        when(mPackageManager.queryIntentActivities(any(Intent.class), anyInt()))
                .thenReturn(createActivities);
        when(mAppWidgetManager.getInstalledProviders()).thenReturn(new ArrayList<>());

        mViewModel.refresh();

        assertThat(mViewModel.getCreateActivityComponent().getValue()).isEqualTo(
                new ComponentName("com.pkg.create", "com.pkg.create.CreateActivity"));
    }

    @Test
    public void testRefresh_filtersOutCustomWidgets() throws Exception {
        // Setup ACTION_CREATE activity
        ResolveInfo resolveInfo = new ResolveInfo();
        resolveInfo.activityInfo = new ActivityInfo();
        resolveInfo.activityInfo.packageName = "com.pkg.create";
        resolveInfo.activityInfo.name = "com.pkg.create.CreateActivity";
        List<ResolveInfo> createActivities = List.of(resolveInfo);
        when(mPackageManager.queryIntentActivities(any(Intent.class), anyInt()))
                .thenReturn(createActivities);

        // Setup providers
        // Provider 1: Normal widget
        AppWidgetProviderInfo info1 = new AppWidgetProviderInfo();
        info1.provider = new ComponentName("com.pkg.normal", "com.pkg.normal.Provider");
        info1.providerInfo = new ActivityInfo();
        info1.providerInfo.applicationInfo = new ApplicationInfo();

        // Provider 2: Custom widget (configure matches ACTION_CREATE activity)
        AppWidgetProviderInfo info2 = new AppWidgetProviderInfo();
        info2.provider = new ComponentName("com.pkg.custom", "com.pkg.custom.Provider");
        info2.configure = new ComponentName("com.pkg.create", "com.pkg.create.CreateActivity");
        info2.providerInfo = new ActivityInfo();
        info2.providerInfo.applicationInfo = new ApplicationInfo();

        when(mAppWidgetManager.getInstalledProviders()).thenReturn(Arrays.asList(info1, info2));

        // Mock package manager for label/icon loading
        ApplicationInfo appInfo = new ApplicationInfo();
        when(mPackageManager.getApplicationInfo(eq("com.pkg.normal"), anyInt()))
                .thenReturn(appInfo);
        when(mPackageManager.getApplicationLabel(appInfo)).thenReturn("Normal App");
        Drawable mockDrawable = mock(Drawable.class);
        when(mPackageManager.getApplicationIcon(appInfo)).thenReturn(mockDrawable);

        mViewModel.refresh();

        // Verify only Provider 1 is in the filter items
        List<WidgetFilterItem> filterItems = mViewModel.getFilterItems().getValue();
        assertThat(filterItems).hasSize(1);
        assertThat(filterItems.get(0).getPackageName()).isEqualTo("com.pkg.normal");
        assertThat(filterItems.get(0).getLabel()).isEqualTo("Normal App");
    }

    @Test
    public void testSelectFilter_updatesPreviews() {
        // Setup providers in ViewModel via refresh
        AppWidgetProviderInfo info1 = new AppWidgetProviderInfo();
        info1.provider = new ComponentName("com.pkg1", "com.pkg1.Provider");
        info1.providerInfo = new ActivityInfo();
        info1.providerInfo.applicationInfo = new ApplicationInfo();
        info1.label = "Widget 1";
        info1.initialLayout = 123;

        when(mAppWidgetManager.getInstalledProviders()).thenReturn(List.of(info1));
        when(mPackageManager.queryIntentActivities(any(Intent.class), anyInt()))
                .thenReturn(new ArrayList<>());

        try {
            ApplicationInfo appInfo = new ApplicationInfo();
            when(mPackageManager.getApplicationInfo(eq("com.pkg1"), anyInt())).thenReturn(appInfo);
            when(mPackageManager.getApplicationLabel(appInfo)).thenReturn("App 1");
        } catch (PackageManager.NameNotFoundException e) {
            // Ignore
        }

        mViewModel.refresh();

        // Select filter
        WidgetFilterItem filterItem = new WidgetFilterItem(
                "App 1", mock(Drawable.class), "com.pkg1");
        mViewModel.selectFilter(filterItem);

        // Verify previews
        List<WidgetPreviewItem> previews = mViewModel.getPreviewItems().getValue();
        assertThat(previews).hasSize(1);
        assertThat(previews.get(0).getPackageName()).isEqualTo("com.pkg1");
        assertThat(previews.get(0).getPreviewLayoutId()).isEqualTo(123);
    }

    @Test
    public void testAddWidget_delegatesToRepository() {
        ComponentName provider = new ComponentName("com.pkg", "com.pkg.Provider");
        mViewModel.addWidget(provider);
        verify(mWidgetRepository).addWidget(provider);
    }

    @Test
    public void testAddWidgetWithId_delegatesToRepository() {
        ComponentName provider = new ComponentName("com.pkg", "com.pkg.Provider");
        mViewModel.addWidget(provider, 100);
        verify(mWidgetRepository).addWidget(provider, 100);
    }

    @Test
    public void testGetProviderForConfig_whenConfigExists_returnsProvider() {
        AppWidgetProviderInfo provider1 = new AppWidgetProviderInfo();
        provider1.provider = new ComponentName("com.pkg1", "com.pkg1.Provider");
        provider1.configure = new ComponentName("com.pkg1", "com.pkg1.ConfigActivity");
        provider1.providerInfo = new ActivityInfo();
        provider1.providerInfo.applicationInfo = new ApplicationInfo();

        when(mAppWidgetManager.getInstalledProviders()).thenReturn(List.of(provider1));
        stubAppInfo("com.pkg1", "App 1");
        mViewModel.refresh();

        AppWidgetProviderInfo found = mViewModel.getProviderForConfig(provider1.configure);

        assertThat(found).isNotNull();
        assertThat(found.provider).isEqualTo(provider1.provider);
    }

    @Test
    public void testGetProviderForConfig_whenConfigDoesNotExist_returnsNull() {
        AppWidgetProviderInfo provider1 = new AppWidgetProviderInfo();
        provider1.provider = new ComponentName("com.pkg1", "com.pkg1.Provider");
        provider1.configure = new ComponentName("com.pkg1", "com.pkg1.ConfigActivity");
        provider1.providerInfo = new ActivityInfo();
        provider1.providerInfo.applicationInfo = new ApplicationInfo();

        when(mAppWidgetManager.getInstalledProviders()).thenReturn(List.of(provider1));
        stubAppInfo("com.pkg1", "App 1");
        mViewModel.refresh();

        AppWidgetProviderInfo found = mViewModel.getProviderForConfig(
                new ComponentName("com.pkg2", "com.pkg2.ConfigActivity"));

        assertThat(found).isNull();
    }

    private void stubAppInfo(String packageName, String label) {
        try {
            ApplicationInfo appInfo = new ApplicationInfo();
            when(mPackageManager.getApplicationInfo(eq(packageName), anyInt())).thenReturn(appInfo);
            when(mPackageManager.getApplicationLabel(appInfo)).thenReturn(label);
        } catch (PackageManager.NameNotFoundException e) {
            // Ignore
        }
    }
}
