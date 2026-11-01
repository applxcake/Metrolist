package com.metrolist.desktop.state.playback

import com.metrolist.desktop.state.app.UiState
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.CounterpartSegment
import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_OMV
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.VideoFrame
import com.metrolist.shared.playback.VideoPixelFormat
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.PropertiesSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.io.ByteArrayInputStream
import java.util.Properties
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopVideoLifecycleTest {
    @Before
    fun isolateSettings() {
        Settings.replaceSharedForTest(
            Settings(PropertiesSettings(Properties())).apply {
                musicVideoPlaybackEnabled = true
            },
        )
    }

    @After
    fun restoreSettings() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun persistedCounterpartPositionUsesTheQueuedAudioTimeline() =
        runBlocking {
            val player = MusicPlayer()
            val song = SongItem("audio", "Audio", null, emptyList(), null)
            val queue = MusicQueue().apply { setQueue(listOf(song)) }
            val video =
                DesktopVideoLifecycle(
                    this,
                    player,
                    queue,
                    status = { DesktopVideoPlaybackStatus(song, 0, { false }, false, 1f, true) },
                    onUnavailable = {},
                    fetchSource = { _, _ -> null },
                )
            try {
                val audio = PlaybackResource(song.id, "audio", emptyMap(), null, null)
                player.setCurrentSong(song, audio.copy(musicVideoId = "video"))
                video.setCounterpart("video", CounterpartPositionMap(listOf(CounterpartSegment(0L, 12_000L, 180_000L))))
                assertEquals(30_000L, video.originalSongPosition(42_000L))
                player.setCurrentSong(song, audio)
                assertEquals(30_000L, video.originalSongPosition(30_000L))
            } finally {
                video.close()
                player.release()
            }
        }

    @Test
    fun backgroundCounterpartHandoffStartsVideoOnTheReplacementAudioInstance() =
        runBlocking {
            val format = AudioFormat(8_000f, 16, 1, true, false)
            assumeTrue(AudioSystem.isLineSupported(DataLine.Info(SourceDataLine::class.java, format)))
            val directory = createTempDirectory("metrolist-video-handoff").toFile()
            val previousViewer = UiState.showVideoViewer
            val previousFullscreen = UiState.showVideoFullscreen
            UiState.showVideoViewer = true
            UiState.showVideoFullscreen = false
            Dispatchers.setMain(Dispatchers.Unconfined)
            val job = SupervisorJob()
            val player = MusicPlayer()
            val song = SongItem("audio", "Audio", null, emptyList(), null, musicVideoType = "MUSIC_VIDEO_TYPE_ATV")
            val audioFile = directory.resolve("audio.wav")
            AudioInputStream(ByteArrayInputStream(ByteArray(8_000 * 2)), format, 8_000L).use {
                AudioSystem.write(it, AudioFileFormat.Type.WAVE, audioFile)
            }
            val videoFile = directory.resolve("video.y4m")
            videoFile.writeBytes(
                "YUV4MPEG2 W64 H36 F25:1 Ip A1:1 C420jpeg\nFRAME\n".toByteArray() +
                    ByteArray(64 * 36) { 100 } + ByteArray(64 * 36 / 2) { 128.toByte() },
            )
            val original = PlaybackResource(song.id, audioFile.path, emptyMap(), null, null)
            val counterpart = original.copy(musicVideoId = "video", videoUrl = videoFile.path)
            val resolver =
                MusicVideoResolver(
                    counterpartLookup = { MusicVideoCounterpart(song.id, "video", MUSIC_VIDEO_TYPE_OMV, null) },
                )
            startKoin { modules(module { single { resolver } }) }
            var unavailable = 0
            val video =
                DesktopVideoLifecycle(
                    scope = CoroutineScope(job + Dispatchers.Default),
                    player = player,
                    queue = MusicQueue().apply { setQueue(listOf(song)) },
                    status = { DesktopVideoPlaybackStatus(song, 1L, { false }, false, 0f, false) },
                    onUnavailable = { unavailable++ },
                    fetchSource = { _, _ -> counterpart },
                    retimeLyrics = {},
                )
            try {
                assertTrue(player.playPaused(song, original))
                val originalInstance = player.currentPlaybackInstanceId
                video.attachBackgroundResource(song, 1L)
                withTimeout(10_000L) { while (video.videoFrame == null) delay(10) }
                assertTrue(player.currentPlaybackInstanceId != originalInstance)
                assertEquals("video", player.currentPlaybackResource.value?.musicVideoId)
                assertTrue(video.isVideoAvailable)
                assertTrue(video.isVideoActive)
                assertEquals(0, unavailable)
            } finally {
                job.cancelAndJoin()
                video.close()
                player.release()
                stopKoin()
                UiState.showVideoViewer = previousViewer
                UiState.showVideoFullscreen = previousFullscreen
                Dispatchers.resetMain()
                directory.deleteRecursively()
            }
        }

    @Test
    fun rapidSkipsAndStopCancelObsoleteSourceFetches() =
        runBlocking {
            val previousViewer = UiState.showVideoViewer
            UiState.showVideoViewer = true
            val job = SupervisorJob()
            val player = MusicPlayer()
            var song = SongItem("video-0", "Video", null, emptyList(), null, musicVideoType = MUSIC_VIDEO_TYPE_OMV)
            var generation = 1L
            val started = Channel<CompletableDeferred<Unit>>(Channel.UNLIMITED)
            var unavailable = 0
            val video =
                DesktopVideoLifecycle(
                    scope = CoroutineScope(job + Dispatchers.Default),
                    player = player,
                    queue = MusicQueue(),
                    status = { DesktopVideoPlaybackStatus(song, generation, { false }, false, 1f, false) },
                    onUnavailable = { unavailable++ },
                    fetchSource = { _, _ ->
                        val cancelled = CompletableDeferred<Unit>()
                        started.send(cancelled)
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled.complete(Unit)
                        }
                    },
                )
            try {
                withTimeout(5_000L) {
                    var previous: CompletableDeferred<Unit>? = null
                    repeat(20) { index ->
                        song = song.copy(id = "video-$index")
                        generation++
                        video.attachBackgroundResource(song, generation)
                        previous?.await()
                        previous = started.receive()
                    }
                    video.stopVideo()
                    previous!!.await()
                    assertEquals(0, unavailable)
                    video.attachBackgroundResource(song, generation)
                    val last = started.receive()
                    video.close()
                    last.await()
                }
            } finally {
                job.cancelAndJoin()
                video.close()
                player.release()
                UiState.showVideoViewer = previousViewer
            }
        }

    @Test
    fun previousTrackFrameIsHiddenImmediatelyWhileNextVideoLoads() {
        val job = SupervisorJob()
        val player = MusicPlayer()
        var song = SongItem("A", "A", null, emptyList(), null)
        val video =
            DesktopVideoLifecycle(
                scope = CoroutineScope(Dispatchers.Unconfined + job),
                player = player,
                queue = MusicQueue(),
                status = { DesktopVideoPlaybackStatus(song, 1L, { true }, true, 1f, true) },
                onUnavailable = {},
                fetchSource = { _, _ -> null },
            )
        try {
            val frame = VideoFrame(1, 1, VideoPixelFormat.BGRA)
            video.javaClass
                .getDeclaredMethod("setVideoFrame", VideoFrame::class.java)
                .apply { isAccessible = true }
                .invoke(video, frame)
            video.javaClass
                .getDeclaredMethod("setVideoFrameSongId", String::class.java)
                .apply { isAccessible = true }
                .invoke(video, "A")
            assertSame(frame, video.videoFrame)
            song = song.copy(id = "B")
            assertNull(video.videoFrame)
            video.stopVideo()
            assertNull(video.videoFrame)
        } finally {
            job.cancel()
            video.close()
            player.release()
        }
    }

    @Test
    fun audioPlaybackDoesNotResolveVideoUntilAViewerIsRequested() =
        runBlocking {
            val previousViewer = UiState.showVideoViewer
            val previousFullscreen = UiState.showVideoFullscreen
            UiState.showVideoViewer = false
            UiState.showVideoFullscreen = false
            Dispatchers.setMain(Dispatchers.Unconfined)
            val job = SupervisorJob()
            val player = MusicPlayer()
            val song = SongItem("video", "Video", null, emptyList(), null, musicVideoType = MUSIC_VIDEO_TYPE_OMV)
            var requests = 0
            var unavailable = 0
            val video =
                DesktopVideoLifecycle(
                    scope = CoroutineScope(job + Dispatchers.Default),
                    player = player,
                    queue = MusicQueue(),
                    status = { DesktopVideoPlaybackStatus(song, 1L, { false }, false, 1f, false) },
                    onUnavailable = { unavailable++ },
                    fetchSource = { _, wantVideo ->
                        check(wantVideo)
                        requests++
                        null
                    },
                )
            try {
                withTimeout(5_000L) {
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(0, requests)
                    assertEquals(0, unavailable)

                    UiState.showVideoViewer = true
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(1, requests)
                    assertEquals(1, unavailable)

                    UiState.showVideoViewer = false
                    UiState.showVideoFullscreen = true
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(2, requests)
                }
            } finally {
                job.cancelAndJoin()
                video.close()
                player.release()
                UiState.showVideoViewer = previousViewer
                UiState.showVideoFullscreen = previousFullscreen
                Dispatchers.resetMain()
            }
        }

    @Test
    fun podcastEpisodeResolvesVideoOnItsOwnIdWithoutCounterpartLookup() =
        runBlocking {
            val previousViewer = UiState.showVideoViewer
            val previousFullscreen = UiState.showVideoFullscreen
            UiState.showVideoViewer = true
            UiState.showVideoFullscreen = false
            Dispatchers.setMain(Dispatchers.Unconfined)
            val job = SupervisorJob()
            val player = MusicPlayer()
            val song =
                SongItem(
                    "episode",
                    "Episode",
                    null,
                    emptyList(),
                    null,
                    musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                )
            var requests = 0
            var unavailable = 0
            val video =
                DesktopVideoLifecycle(
                    scope = CoroutineScope(job + Dispatchers.Default),
                    player = player,
                    queue = MusicQueue(),
                    status = { DesktopVideoPlaybackStatus(song, 1L, { false }, false, 1f, false) },
                    onUnavailable = { unavailable++ },
                    fetchSource = { _, wantVideo ->
                        check(wantVideo)
                        requests++
                        null
                    },
                )
            try {
                withTimeout(5_000L) {
                    // A missing Koin graph would fail here if the episode still went through counterpart resolution.
                    video.attachBackgroundResource(song, 1L)
                    job.children.toList().joinAll()
                    assertEquals(1, requests)
                    assertEquals(1, unavailable)
                }
            } finally {
                job.cancelAndJoin()
                video.close()
                player.release()
                UiState.showVideoViewer = previousViewer
                UiState.showVideoFullscreen = previousFullscreen
                Dispatchers.resetMain()
            }
        }
}
