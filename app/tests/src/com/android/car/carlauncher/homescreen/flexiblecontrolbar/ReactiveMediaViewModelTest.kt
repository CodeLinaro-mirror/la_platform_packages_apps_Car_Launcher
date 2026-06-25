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
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.android.car.carlauncher.InstantTaskExecutorRule
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.playback.PlaybackProgress
import com.android.car.media.common.playback.PlaybackViewModel
import com.android.car.media.common.playback.PlaybackViewModel.PlaybackController
import com.android.car.media.common.source.MediaSource
import com.android.car.media.common.source.MediaSourceViewModel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations

@RunWith(JUnit4::class)
class ReactiveMediaViewModelTest {

    @get:Rule
    var rule: TestRule = InstantTaskExecutorRule()

    @Mock
    private lateinit var application: Application

    @Mock
    private lateinit var playbackViewModel: PlaybackViewModel

    @Mock
    private lateinit var mediaSourceViewModel: MediaSourceViewModel

    @Mock
    private lateinit var playbackController: PlaybackController

    @Mock
    private lateinit var context: Context

    @Mock
    private lateinit var packageManager: PackageManager

    @Mock
    private lateinit var mockIntent: Intent

    private val metadataLiveData = MutableLiveData<MediaItemMetadata?>()
    private val playbackStateLiveData = MutableLiveData<PlaybackViewModel.PlaybackStateWrapper?>()
    private val playbackControllerLiveData = MutableLiveData<PlaybackController?>()
    private val progressLiveData = MutableLiveData<PlaybackProgress?>()
    private val primarySourceLiveData = MutableLiveData<MediaSource?>()

    private lateinit var viewModel: ReactiveMediaViewModel

    @Before
    fun setUp() {
        MockitoAnnotations.initMocks(this)

        `when`(playbackViewModel.metadata).thenReturn(metadataLiveData)
        `when`(playbackViewModel.playbackStateWrapper).thenReturn(playbackStateLiveData)
        `when`(playbackViewModel.playbackController).thenReturn(playbackControllerLiveData)
        `when`(playbackViewModel.progress).thenReturn(progressLiveData)
        `when`(mediaSourceViewModel.primaryMediaSource).thenReturn(primarySourceLiveData)

        viewModel = ReactiveMediaViewModel(application, playbackViewModel, mediaSourceViewModel)
    }

    @Test
    fun testMediaUiState_updatesOnMetadataChange() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val metadata = mockMetadata("Song Title", "Artist Name")
        metadataLiveData.value = metadata

        val expected = MediaUiState(
            title = "Song Title",
            subtitle = "Artist Name",
            isPlaying = false,
            canSkipNext = false,
            canSkipPrev = false,
            hasError = false,
            artworkRef = null,
            appIcon = null
        )
        verify(observer).onChanged(expected)
    }

    @Test
    fun testMediaUiState_updatesOnPlaybackStateChange() {
        val observer = mockObserver<MediaUiState>()
        viewModel.mediaUiStateLiveData.observeForever(observer)

        val state = mockPlaybackState(
            isPlaying = true,
            isSkipNextEnabled = true,
            isSkipPreviousEnabled = true,
            errorMessage = null
        )
        playbackStateLiveData.value = state

        val expected = MediaUiState(
            title = null,
            subtitle = null,
            isPlaying = true,
            canSkipNext = true,
            canSkipPrev = true,
            hasError = false,
            artworkRef = null,
            appIcon = null
        )
        verify(observer).onChanged(expected)
    }

    @Test
    fun testPlayPause_executesPlay() {
        playbackControllerLiveData.value = playbackController
        val state = mockPlaybackState(isPlaying = false)
        playbackStateLiveData.value = state

        viewModel.playPause()

        verify(playbackController).play()
    }

    @Test
    fun testPlayPause_executesPause() {
        playbackControllerLiveData.value = playbackController
        val state = mockPlaybackState(isPlaying = true)
        playbackStateLiveData.value = state

        viewModel.playPause()

        verify(playbackController).pause()
    }

    @Test
    fun testSkipNext() {
        playbackControllerLiveData.value = playbackController
        viewModel.skipNext()
        verify(playbackController).skipToNext()
    }

    @Test
    fun testSkipPrev() {
        playbackControllerLiveData.value = playbackController
        viewModel.skipPrev()
        verify(playbackController).skipToPrevious()
    }

    @Test
    fun testSeekTo() {
        playbackControllerLiveData.value = playbackController
        val progress = mockProgress(maxProgress = 100000L)
        progressLiveData.value = progress

        viewModel.seekTo(0.5)

        verify(playbackController).seekTo(50000L)
    }

    // Helper functions
    private fun <T> mockObserver(): Observer<T> {
        @Suppress("UNCHECKED_CAST")
        return org.mockito.Mockito.mock(Observer::class.java) as Observer<T>
    }

    private fun mockMetadata(title: String, subtitle: String): MediaItemMetadata {
        val metadata = org.mockito.Mockito.mock(MediaItemMetadata::class.java)
        `when`(metadata.title).thenReturn(title)
        `when`(metadata.subtitle).thenReturn(subtitle)
        return metadata
    }

    private fun mockPlaybackState(
        isPlaying: Boolean = false,
        isSkipNextEnabled: Boolean = false,
        isSkipPreviousEnabled: Boolean = false,
        errorMessage: String? = null
    ): PlaybackViewModel.PlaybackStateWrapper {
        val state = org.mockito.Mockito.mock(PlaybackViewModel.PlaybackStateWrapper::class.java)
        `when`(state.isPlaying).thenReturn(isPlaying)
        `when`(state.isSkipNextEnabled).thenReturn(isSkipNextEnabled)
        `when`(state.isSkipPreviousEnabled).thenReturn(isSkipPreviousEnabled)
        `when`(state.errorMessage).thenReturn(errorMessage)
        return state
    }

    private fun mockProgress(maxProgress: Long): PlaybackProgress {
        val progress = org.mockito.Mockito.mock(PlaybackProgress::class.java)
        `when`(progress.maxProgress).thenReturn(maxProgress)
        return progress
    }
}
