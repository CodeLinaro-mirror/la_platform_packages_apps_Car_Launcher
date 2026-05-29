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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;

import androidx.fragment.app.Fragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.CarLauncher;
import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.WidgetHostActivity;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Instrumented unit test to verify that the flexible_control_bar feature flag
 * successfully gates fragment injection inside the Launcher's bottom slot.
 */
@RunWith(AndroidJUnit4.class)
public final class FlexibleControlBarFlagTest {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testFragmentLoadedWhenFlagEnabled() {
        try (ActivityScenario<CarLauncher> scenario = ActivityScenario.launch(CarLauncher.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Fragment should be loaded in bottom_card slot", fragment);
                assertTrue("Loaded fragment must be an instance of FlexibleControlBarFragment",
                        fragment instanceof FlexibleControlBarFragment);
            });
        }
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testLegacyCardsLoadedWhenFlagDisabled() {
        try (ActivityScenario<CarLauncher> scenario = ActivityScenario.launch(CarLauncher.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull(
                        "Legacy fragment must be loaded in bottom_card when flag is disabled",
                        fragment);
                assertTrue(
                        "Loaded fragment must NOT be FlexibleControlBarFragment",
                        !(fragment instanceof FlexibleControlBarFragment));
            });
        }
    }

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testFragmentLoadedInWidgetHostWhenFlagEnabled() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Fragment should be loaded in WidgetHost bottom_card slot", fragment);
                assertTrue("Loaded fragment must be FlexibleControlBarFragment",
                        fragment instanceof FlexibleControlBarFragment);
            });
        }
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testLegacyCardsLoadedInWidgetHostWhenFlagDisabled() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Legacy fragment must be loaded in WidgetHost", fragment);
                assertTrue("Loaded fragment must NOT be FlexibleControlBarFragment",
                        !(fragment instanceof FlexibleControlBarFragment));
            });
        }
    }
}
