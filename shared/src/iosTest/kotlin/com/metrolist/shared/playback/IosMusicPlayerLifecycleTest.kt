@file:OptIn(ExperimentalCoroutinesApi::class, DelicateCoilApi::class, ExperimentalForeignApi::class)

package com.metrolist.shared.playback

import androidx.compose.runtime.snapshots.Snapshot
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.maxBitmapSize
import coil3.size.Size
import com.metrolist.shared.equalizer.ParametricEqualizer
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.LoudnessLevel
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.currentItem
import platform.AVFoundation.volume
import platform.Foundation.NSNotificationCenter
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosMusicPlayerLifecycleTest {
    @Test
    fun pcmNormalizationBoostsQuietSamplesAndStillProtectsPeaks() {
        Settings.shared.audioBoostDb = 0f
        val gain = MutableStateFlow(playbackNormalizationGain(null, true, LoudnessLevel.BALANCED, -30.0))
        val tap =
            IosAudioTapState(gain).apply {
                sampleRate = 48_000
                channelCount = 2
                equalizer = ParametricEqualizer(sampleRate, channelCount)
                samples = floatArrayOf(0.1f, -0.1f)
            }
        tap.process(2)
        assertTrue(tap.samples[0] > 0.14f)
        assertEquals(-tap.samples[0], tap.samples[1])
        tap.samples = floatArrayOf(0.9f, -0.9f)
        tap.process(2)
        assertTrue(tap.samples.all { abs(it) <= 0.98f })
        gain.value = 1f
        tap.equalizer = ParametricEqualizer(48_000, 2)
        tap.samples = floatArrayOf(0.1f, -0.1f)
        tap.process(2)
        assertEquals(0.1f, tap.samples[0])
    }

    @Test
    fun normalizationUsesPerceptualLoudnessAndReactsToLevelChanges() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            Settings.shared.audioNormalization = true
            Settings.shared.loudnessLevel = LoudnessLevel.BALANCED
            val native = AVPlayer()
            val player = MusicPlayer(native) { 1f }
            val resource =
                PlaybackResource(
                    "song",
                    "https://example.invalid/audio.m3u8",
                    emptyMap(),
                    -10.0,
                    null,
                    perceptualLoudnessDb = -10.0,
                    requireBoundedRange = false,
                )
            try {
                player.play(song, resource, startPlaying = false)
                runCurrent()
                assertEquals(playbackNormalizationGain(-10.0, true, LoudnessLevel.BALANCED, -10.0), native.volume)
                Settings.shared.loudnessLevel = LoudnessLevel.AGGRESSIVE
                Snapshot.sendApplyNotifications()
                runCurrent()
                // AVPlayer volume only attenuates; HLS bypasses the tap, so the boost is capped at unity.
                assertEquals(playbackNormalizationGain(-10.0, true, LoudnessLevel.AGGRESSIVE, -10.0).coerceAtMost(1f), native.volume)
            } finally {
                player.release()
            }
        }

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun artworkUsesSizedSharedLoaderAndCancelsObsoleteRequests() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val context = PlatformContext.INSTANCE
            val originalLoader = SingletonImageLoader.get(context)
            val started = mutableListOf<String>()
            val cancelled = mutableListOf<String>()
            val loader =
                ImageLoader
                    .Builder(context)
                    .components {
                        add(
                            Interceptor { chain ->
                                val url = chain.request.data.toString()
                                assertEquals(Size(600, 600), chain.size)
                                assertEquals(Size(600, 600), chain.request.maxBitmapSize)
                                started += url
                                try {
                                    awaitCancellation()
                                } finally {
                                    cancelled += url
                                }
                            },
                        )
                    }.build()
            SingletonImageLoader.setUnsafe(loader)
            val player = MusicPlayer()
            try {
                player.play(song.copy(thumbnail = "https://example.invalid/first.jpg"), "https://example.invalid/audio")
                runCurrent()
                assertEquals(listOf("https://example.invalid/first.jpg"), started)
                player.play(song.copy(id = "next", thumbnail = "https://example.invalid/next.jpg"), "https://example.invalid/audio")
                runCurrent()
                assertEquals(listOf("https://example.invalid/first.jpg"), cancelled)
                assertEquals(2, started.size)
                player.release()
                runCurrent()
                assertEquals(started, cancelled)
            } finally {
                player.release()
                SingletonImageLoader.setUnsafe(originalLoader)
                loader.shutdown()
            }
        }

    @Test
    fun muteEventsKeepAutomaticResumeWithoutPollingOrOverridingManualPause() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            Settings.shared.pauseOnMute = true
            var reads = 0
            var volume = 0f
            val player =
                MusicPlayer {
                    reads++
                    volume
                }
            try {
                runCurrent()
                advanceTimeBy(2000)
                assertEquals(0, reads)
                player.play(
                    song,
                    PlaybackResource(song.id, "https://example.invalid/audio", emptyMap(), null, null, requireBoundedRange = false),
                )
                runCurrent()
                assertTrue(reads > 0)
                assertTrue(player.isPlaying.value)
                player.outputVolumeChanged()
                assertTrue(player.isPlaying.value)
                val playingReads = reads
                advanceTimeBy(2000)
                assertEquals(playingReads, reads)
                volume = 1f
                player.outputVolumeChanged()
                assertTrue(player.isPlaying.value)
                volume = 0f
                player.outputVolumeChanged()
                runCurrent()
                assertFalse(player.isPlaying.value)
                val mutedReads = reads
                advanceTimeBy(2000)
                assertEquals(mutedReads, reads)
                volume = 1f
                player.outputVolumeChanged()
                runCurrent()
                assertTrue(reads > mutedReads)
                assertTrue(player.isPlaying.value)
                player.pause()
                runCurrent()
                val pausedReads = reads
                player.outputVolumeChanged()
                assertFalse(player.isPlaying.value)
                advanceTimeBy(2000)
                assertEquals(pausedReads, reads)
                player.resume()
                runCurrent()
                Settings.shared.pauseOnMute = false
                Snapshot.sendApplyNotifications()
                runCurrent()
                val disabledReads = reads
                volume = 0f
                player.outputVolumeChanged()
                assertTrue(player.isPlaying.value)
                advanceTimeBy(2000)
                assertEquals(disabledReads, reads)
                Settings.shared.pauseOnMute = true
                Snapshot.sendApplyNotifications()
                runCurrent()
                assertTrue(player.isPlaying.value)
                volume = 1f
                player.outputVolumeChanged()
                volume = 0f
                player.outputVolumeChanged()
                runCurrent()
                assertFalse(player.isPlaying.value)
                player.resume()
                runCurrent()
                player.outputVolumeChanged()
                assertTrue(player.isPlaying.value)
                volume = 1f
                player.outputVolumeChanged()
                assertTrue(player.isPlaying.value)
                volume = 0f
                player.outputVolumeChanged()
                assertFalse(player.isPlaying.value)
                player.pause()
                volume = 1f
                player.outputVolumeChanged()
                runCurrent()
                assertFalse(player.isPlaying.value)
                player.stop()
            } finally {
                player.release()
            }
        }

    @Test
    fun nativeKvoDeliversChangesAndDropsCallbacksAfterClose() =
        runTest {
            val native = AVPlayer()
            val changes = mutableListOf<String>()
            val observation = IosKeyValueObservation(native, listOf("volume"), backgroundScope) { changes += it }
            try {
                native.volume = 0.5f
                runCurrent()
                assertEquals(listOf("volume"), changes)
                native.volume = 0.25f
                observation.close()
                runCurrent()
                native.volume = 1f
                runCurrent()
                assertEquals(listOf("volume"), changes)
            } finally {
                observation.close()
            }
        }

    @Test
    fun nativeCompletionAdvancesOnlyTheCurrentItemAndIsDeduplicated() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val nativePlayer = AVPlayer()
            val player = MusicPlayer(initialPlayer = nativePlayer) { 1f }
            var completions = 0
            backgroundScope.launch { player.onEOF.collect { completions++ } }
            try {
                player.play(song, "https://example.invalid/first")
                val previousItem = nativePlayer.currentItem
                runCurrent()
                player.play(song.copy(id = "replacement"), "https://example.invalid/replacement")
                runCurrent()
                val notifications = NSNotificationCenter.defaultCenter
                notifications.postNotificationName(AVPlayerItemDidPlayToEndTimeNotification, previousItem)
                notifications.postNotificationName(AVPlayerItemFailedToPlayToEndTimeNotification, previousItem)
                runCurrent()
                assertEquals(0, completions)
                assertTrue(player.isPlaying.value)
                assertEquals(null, player.loadError.value)

                repeat(2) {
                    notifications.postNotificationName(AVPlayerItemDidPlayToEndTimeNotification, nativePlayer.currentItem)
                }
                runCurrent()
                assertEquals(1, completions)
                assertFalse(player.isPlaying.value)
            } finally {
                player.release()
            }
        }

    @Test
    fun durationProximityDoesNotEmitEofBeforeNativeCompletionAndCompletionIsDeduplicated() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val player = MusicPlayer()
            var completions = 0
            backgroundScope.launch { player.onEOF.collect { completions++ } }
            try {
                player.play(song.copy(duration = 1L), "https://example.invalid/audio")
                runCurrent()
                advanceTimeBy(1000)
                runCurrent()
                assertEquals(0, completions)
                assertTrue(player.isPlaying.value)
                player.notifyPlaybackEnded()
                player.notifyPlaybackEnded()
                runCurrent()
                assertEquals(1, completions)
            } finally {
                player.release()
            }
        }

    @Test
    fun queuedCompletionCannotAdvanceReplacementPlayback() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val player = MusicPlayer()
            val completions = mutableListOf<Long>()
            backgroundScope.launch { player.onEOF.collect { completions += it } }
            try {
                player.play(song, "https://example.invalid/first")
                runCurrent()
                player.notifyPlaybackEnded()
                player.play(song.copy(id = "replacement"), "https://example.invalid/replacement")
                runCurrent()
                assertEquals(1, completions.size)
                assertFalse(player.consumePendingEof(completions.single()))

                player.notifyPlaybackEnded()
                runCurrent()
                assertTrue(player.consumePendingEof(completions.last()))
                assertFalse(player.consumePendingEof(completions.last()))
            } finally {
                player.release()
            }
        }

    private val song = SongItem("test", "test", null, emptyList(), null, duration = 180L)
}
