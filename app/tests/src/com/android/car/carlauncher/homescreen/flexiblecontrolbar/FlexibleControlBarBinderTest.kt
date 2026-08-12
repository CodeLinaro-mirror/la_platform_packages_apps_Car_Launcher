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

package com.android.car.carlauncher.homescreen.flexiblecontrolbar

import android.telecom.Call
import android.telecom.CallAudioState
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.CarLauncherViewModelTest
import com.android.car.carlauncher.InstantTaskExecutorRule
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.ui.PlaybackCardViewModel
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.mock
import org.mockito.Mockito.spy
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

@RunWith(AndroidJUnit4::class)
class FlexibleControlBarBinderTest {

    @get:Rule
    var rule: TestRule = InstantTaskExecutorRule()

    @Mock
    private lateinit var mediaViewModel: MediaViewModel
    @Mock
    private lateinit var dialerViewModel: DialerViewModel
    @Mock
    private lateinit var playbackViewModel: PlaybackViewModel
    @Mock
    private lateinit var playbackCardViewModel: PlaybackCardViewModel

    private val mediaUiStateLiveData = MediatorLiveData<MediaUiState>()
    private val mediaProgressLiveData = MutableLiveData<PlaybackProgress>()

    private val dialerUiStateLiveData = MediatorLiveData<DialerUiState>()
    private val callAudioStateLiveData = MutableLiveData<CallAudioState>()
    private val primaryCallLiveData = MutableLiveData<Call>()

    private lateinit var closeable: AutoCloseable

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)

        `when`(mediaViewModel.mediaUiStateLiveData).thenReturn(mediaUiStateLiveData)
        `when`(mediaViewModel.progressLiveData).thenReturn(mediaProgressLiveData)

        `when`(dialerViewModel.dialerUiStateLiveData).thenReturn(dialerUiStateLiveData)
        `when`(dialerViewModel.callAudioStateLiveData).thenReturn(callAudioStateLiveData)
        `when`(dialerViewModel.primaryCallLiveData).thenReturn(primaryCallLiveData)
    }

    @After
    fun tearDown() {
        closeable.close()
    }

    @Test
    fun testPrimaryCallStream_togglesDialerMode() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = spy(AdaptiveControlBar(activity))
                val binder = FlexibleControlBarBinder(
                    activity,
                    activity,
                    controlBar,
                    mediaViewModel,
                    dialerViewModel,
                    playbackViewModel,
                    playbackCardViewModel
                )
                binder.bind()

                // Emit active call -> dialer mode should turn on
                val mockCall = mock(Call::class.java)
                primaryCallLiveData.value = mockCall
                verify(controlBar).setDialerMode(true)

                // Emit null call -> dialer mode should turn off
                primaryCallLiveData.value = null
                verify(controlBar).setDialerMode(false)
            }
        }
    }

    @Test
    fun testMediaUiStateObserver_updatesMediaView() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = spy(AdaptiveControlBar(activity))
                val mediaViewSpy = spy(controlBar.mediaView)
                `when`(controlBar.mediaView).thenReturn(mediaViewSpy)

                val binder = FlexibleControlBarBinder(
                    activity,
                    activity,
                    controlBar,
                    mediaViewModel,
                    dialerViewModel,
                    playbackViewModel,
                    playbackCardViewModel
                )
                binder.bind()
                val mockState = MediaUiState(
                    title = "Test Song",
                    subtitle = "Test Artist",
                    isPlaying = true,
                    canSkipNext = true,
                    canSkipPrev = true,
                    hasError = false,
                    artworkRef = null,
                    appIcon = null
                )
                mediaUiStateLiveData.value = mockState
                verify(mediaViewSpy).setMediaUiState(mockState)
            }
        }
    }

    @Test
    fun testDialerUiStateObserver_updatesDialerView() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = spy(AdaptiveControlBar(activity))
                val dialerViewSpy = spy(controlBar.dialerView)
                `when`(controlBar.dialerView).thenReturn(dialerViewSpy)

                val binder = FlexibleControlBarBinder(
                    activity,
                    activity,
                    controlBar,
                    mediaViewModel,
                    dialerViewModel,
                    playbackViewModel,
                    playbackCardViewModel
                )
                binder.bind()

                val mockState = DialerUiState(
                    name = "Test Contact",
                    status = "Active",
                    avatar = null,
                    call = null,
                    isSelfManaged = false
                )
                dialerUiStateLiveData.value = mockState
                verify(dialerViewSpy).setDialerUiState(mockState)
            }
        }
    }

    @Test
    fun testCallAudioStateObserver_updatesDialerView() {
        ActivityScenario.launch(CarLauncherViewModelTest.TestActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controlBar = spy(AdaptiveControlBar(activity))
                val dialerViewSpy = spy(controlBar.dialerView)
                `when`(controlBar.dialerView).thenReturn(dialerViewSpy)

                val binder = FlexibleControlBarBinder(
                    activity,
                    activity,
                    controlBar,
                    mediaViewModel,
                    dialerViewModel,
                    playbackViewModel,
                    playbackCardViewModel
                )
                binder.bind()

                val audioState = CallAudioState(
                    true,
                    CallAudioState.ROUTE_EARPIECE,
                    CallAudioState.ROUTE_EARPIECE
                )
                callAudioStateLiveData.value = audioState
                verify(dialerViewSpy).setCallAudioState(true)
            }
        }
    }
}
