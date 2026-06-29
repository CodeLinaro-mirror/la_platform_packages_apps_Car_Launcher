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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.view.ContextThemeWrapper;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class PendingWidgetViewTest {

    private Context mContext;
    private ComponentName mProvider;
    private AppWidgetProviderInfo mInfo;

    @Before
    public void setUp() {
        Context appContext = ApplicationProvider.getApplicationContext();
        mContext = new ContextThemeWrapper(appContext, R.style.Theme_Launcher);
        mProvider = new ComponentName("com.android.car.carlauncher", ".TestProvider");
        mInfo = new AppWidgetProviderInfo();
        mInfo.provider = mProvider;
        mInfo.providerInfo = new ActivityInfo();
        mInfo.providerInfo.applicationInfo = new ApplicationInfo();
    }

    @Test
    public void testConstructor_setsFieldsCorrectly() {
        int widgetId = 123;
        String configId = "config_123";
        PendingWidgetView.State state = PendingWidgetView.State.NEEDS_BIND;

        PendingWidgetView view = new PendingWidgetView(mContext, widgetId, configId, mInfo, state);

        assertEquals(widgetId, view.getWidgetId());
        assertEquals(configId, view.getWidgetConfigId());
        assertSame(mInfo, view.getProviderInfo());
        assertEquals(state, view.getState());
    }

    @Test
    public void testSetupUI_withValidLabel_setsTitleToLabel() {
        mInfo.providerInfo.nonLocalizedLabel = "My Test Widget";
        PendingWidgetView view = new PendingWidgetView(mContext, 1, "c1", mInfo,
                PendingWidgetView.State.NEEDS_BIND);

        TextView title = view.findViewById(R.id.placeholder_title);
        assertEquals("My Test Widget", title.getText().toString());
    }

    @Test
    public void testSetupUI_withNullLabel_setsTitleToPackageName() {
        mInfo.providerInfo.nonLocalizedLabel = null;
        PendingWidgetView view = new PendingWidgetView(mContext, 1, "c1", mInfo,
                PendingWidgetView.State.NEEDS_BIND);

        TextView title = view.findViewById(R.id.placeholder_title);
        assertEquals(mProvider.getPackageName(), title.getText().toString());
    }

    @Test
    public void testSetupUI_needsBindState_setsSubtitleToBindString() {
        PendingWidgetView view = new PendingWidgetView(mContext, 1, "c1", mInfo,
                PendingWidgetView.State.NEEDS_BIND);

        TextView subtitle = view.findViewById(R.id.placeholder_subtitle);
        assertEquals(mContext.getString(R.string.tap_to_bind_widget),
                subtitle.getText().toString());
    }

    @Test
    public void testSetupUI_needsConfigState_setsSubtitleToConfigString() {
        PendingWidgetView view = new PendingWidgetView(mContext, 1, "c1", mInfo,
                PendingWidgetView.State.NEEDS_CONFIG);

        TextView subtitle = view.findViewById(R.id.placeholder_subtitle);
        assertEquals(mContext.getString(R.string.tap_to_configure_widget),
                subtitle.getText().toString());
    }

    @Test
    public void testSetupUI_validPackage_loadsAppIcon() {
        // Use the test package name itself, which is guaranteed to be installed
        mInfo.provider = new ComponentName(mContext.getPackageName(), ".TestProvider");
        PendingWidgetView view = new PendingWidgetView(mContext, 1, "c1", mInfo,
                PendingWidgetView.State.NEEDS_BIND);

        ImageView icon = view.findViewById(R.id.placeholder_icon);
        assertNotNull(icon.getDrawable());
    }

    @Test
    public void testSetupUI_invalidPackage_loadsDefaultIcon() {
        // Use a fake package name that definitely does not exist
        mInfo.provider = new ComponentName("com.fake.nonexistent.package", ".TestProvider");
        PendingWidgetView view = new PendingWidgetView(mContext, 1, "c1", mInfo,
                PendingWidgetView.State.NEEDS_BIND);

        ImageView icon = view.findViewById(R.id.placeholder_icon);
        assertNotNull(icon.getDrawable());
    }
}
