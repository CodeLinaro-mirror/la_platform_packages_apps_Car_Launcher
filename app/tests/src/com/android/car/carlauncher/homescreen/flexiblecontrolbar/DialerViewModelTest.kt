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

import android.app.Application
import android.net.Uri
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.lifecycle.MutableLiveData
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.car.carlauncher.InstantTaskExecutorRule
import com.android.car.telephony.calling.InCallModel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DialerViewModelTest {

    @get:Rule
    val rule: TestRule = InstantTaskExecutorRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Mock
    private lateinit var mockInCallModel: InCallModel
    @Mock
    private lateinit var mockCall: Call
    @Mock
    private lateinit var mockDetails: Call.Details

    private lateinit var primaryCallLiveData: MutableLiveData<Call>
    private lateinit var callAudioStateLiveData: MutableLiveData<CallAudioState>

    private lateinit var viewModel: DialerViewModel
    private lateinit var context: Application

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        Dispatchers.setMain(testDispatcher)

        context = ApplicationProvider.getApplicationContext()

        primaryCallLiveData = MutableLiveData()
        callAudioStateLiveData = MutableLiveData()

        `when`(mockInCallModel.primaryCallLiveData).thenReturn(primaryCallLiveData)
        `when`(mockInCallModel.callAudioStateLiveData).thenReturn(callAudioStateLiveData)

        viewModel = DialerViewModel(context, mockInCallModel, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun init_defaultStateIsEmpty() {
        viewModel.dialerUiStateLiveData.observeForever { state ->
            assertNotNull(state)
            assertEquals("", state.name)
            assertEquals("", state.status)
            assertNull(state.avatar)
            assertNull(state.call)
        }
    }

    @Test
    fun onCallActive_updatesUiStateWithName() {
        val testNumber = "5551234"
        val testName = "John Doe"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(testName)

        val latch = CountDownLatch(1)
        viewModel.dialerUiStateLiveData.observeForever { state ->
            if (state.call == mockCall && state.name == testName) {
                latch.countDown()
            }
        }

        primaryCallLiveData.value = mockCall

        assertTrue(
            "Timeout waiting for contact details resolution",
            latch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun onCallActive_unknownCaller_clearsUiName() {
        val testNumber = "5551234"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(null)
        `when`(mockDetails.contactDisplayName).thenReturn(null)

        val latch = CountDownLatch(1)
        viewModel.dialerUiStateLiveData.observeForever { state ->
            // Since name matches number (or is empty), name should map to "" for layout shift
            if (state.call == mockCall && state.name == "") {
                latch.countDown()
            }
        }

        primaryCallLiveData.value = mockCall

        assertTrue(
            "Timeout waiting for unknown contact details resolution",
            latch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun onCallDisconnected_resetsUiState() {
        val testNumber = "5551234"
        val testName = "John Doe"
        val uri = Uri.fromParts("tel", testNumber, null)

        `when`(mockCall.details).thenReturn(mockDetails)
        `when`(mockDetails.handle).thenReturn(uri)
        `when`(mockDetails.state).thenReturn(Call.STATE_ACTIVE)
        `when`(mockDetails.callerDisplayName).thenReturn(testName)

        val activeLatch = CountDownLatch(1)
        val resetLatch = CountDownLatch(1)

        viewModel.dialerUiStateLiveData.observeForever { state ->
            if (state.call == mockCall && state.name == testName) {
                activeLatch.countDown()
            } else if (state.call == null && state.name == "") {
                // Confirm it has reset back to default empty state
                resetLatch.countDown()
            }
        }

        // Push active call
        primaryCallLiveData.value = mockCall
        assertTrue(
            "Timeout waiting for active call resolution",
            activeLatch.await(2, TimeUnit.SECONDS)
        )

        // Push null (disconnected)
        primaryCallLiveData.value = null
        assertTrue(
            "Timeout waiting for disconnected state reset",
            resetLatch.await(2, TimeUnit.SECONDS)
        )
    }

    @Test
    fun toggleMute_noCrashWhenNoCallActive() {
        viewModel.toggleMute()
    }

    @Test
    fun disconnectCall_noCrashWhenNoCallActive() {
        viewModel.disconnectCall()
    }
}
