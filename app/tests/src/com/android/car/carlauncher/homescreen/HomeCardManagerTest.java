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

package com.android.car.carlauncher.homescreen;

import static com.google.common.truth.Truth.assertThat;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.platform.test.annotations.DisableFlags;
import android.platform.test.annotations.EnableFlags;
import android.platform.test.flag.junit.SetFlagsRule;
import android.view.View;

import androidx.fragment.app.Fragment;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.Flags;
import com.android.car.carlauncher.R;
import com.android.car.carlauncher.WidgetHostActivity;
import com.android.car.carlauncher.homescreen.flexiblecontrolbar.FlexibleControlBarFragment;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class HomeCardManagerTest {

    @Rule
    public final SetFlagsRule mSetFlagsRule = new SetFlagsRule();

    @Test
    @EnableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testInitialize_withFlexibleControlBarEnabled_injectsFlexibleFragment() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Fragment should be injected in bottom_card", fragment);
                assertTrue("Injected fragment must be FlexibleControlBarFragment",
                        fragment instanceof FlexibleControlBarFragment);

                View bottomCard = activity.findViewById(R.id.bottom_card);
                View container = activity.findViewById(R.id.home_card_container);
                assertThat(bottomCard.getVisibility()).isEqualTo(View.VISIBLE);
                assertThat(container.getVisibility()).isEqualTo(View.VISIBLE);
            });
        }
    }

    @Test
    @DisableFlags(Flags.FLAG_FLEXIBLE_CONTROL_BAR)
    public void testInitialize_withFlexibleControlBarDisabled_loadsLegacyCardsAndShowsContainers() {
        try (ActivityScenario<WidgetHostActivity> scenario =
                     ActivityScenario.launch(WidgetHostActivity.class)) {
            scenario.onActivity(activity -> {
                Fragment fragment = activity.getSupportFragmentManager()
                        .findFragmentById(R.id.bottom_card);
                assertNotNull("Legacy fragment must be loaded in bottom_card when flag is disabled",
                        fragment);

                View bottomCard = activity.findViewById(R.id.bottom_card);
                View container = activity.findViewById(R.id.home_card_container);
                assertThat(bottomCard.getVisibility()).isEqualTo(View.VISIBLE);
                assertThat(container.getVisibility()).isEqualTo(View.VISIBLE);
            });
        }
    }
}
