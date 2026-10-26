package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.YouTubeCanvasMode
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YouTubeCanvasClipTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun pausedClockDoesNotReadPositionAndResumesTheSameClip() =
        runTest {
            val playback = CanvasClockSnapshot(playWhenReady = true, playing = true)
            val job = playback.start(this, listOf(YouTubeCanvasClip(1_000, 4_000), YouTubeCanvasClip(8_000, 11_000)))
            runCurrent()
            playback.position = 1_200
            advanceTimeBy(100)
            runCurrent()
            playback.playWhenReady = false
            advanceTimeBy(100)
            runCurrent()
            val reads = playback.positionReads
            advanceTimeBy(3_600_000)
            runCurrent()
            assertEquals(reads, playback.positionReads)
            playback.playWhenReady = true
            advanceTimeBy(100)
            runCurrent()
            assertEquals(listOf(1_000L), playback.seeks)
            assertEquals(1_200L, playback.updates.last())
            job.cancelAndJoin()
        }

    @Test
    fun shortClipsStayWithinKnownVideoDuration() {
        val video = videoResource(10L)
        val clips = youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, video) { it - 1 }

        assertEquals(4, clips.size)
        assertTrue(clips.all { it.startMs == 7_000L && it.endMs == 10_000L })
        assertEquals(
            List(4) { YouTubeCanvasClip(0L, 2_000L) },
            youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, video.copy(durationSeconds = 2L)),
        )
    }

    @Test
    fun missingDurationAndFullVideoModeDoNotClip() {
        val video = videoResource(null)
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, video).isEmpty())
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, video.copy(durationSeconds = 0L)).isEmpty())
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.FULL_VIDEO, video.copy(durationSeconds = 10L)).isEmpty())
        assertEquals(null, youtubeCanvasSeekPrerollMs(emptyList(), false))
        assertEquals(3_000L, youtubeCanvasSeekPrerollMs(emptyList(), true))
        assertEquals(2_000L, youtubeCanvasSeekPrerollMs(listOf(YouTubeCanvasClip(0L, 2_000L)), false))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun fullVideoClockPumpsOnlyActivePlaybackAndStopsOnCancellation() =
        runTest {
            val playback = CanvasClockSnapshot()
            val clock = playback.start(this, emptyList())
            runCurrent()
            playback.position = 7_000L
            advanceTimeBy(100L)
            runCurrent()
            assertTrue(playback.updates.isEmpty())

            playback.playing = true
            playback.playWhenReady = true
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(7_000L), playback.updates)

            playback.playing = false
            playback.position = 0L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(7_000L), playback.updates)

            playback.playing = true
            playback.position = 7_500L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(7_000L, 7_500L), playback.updates)

            clock.cancelAndJoin()
            playback.position = 8_000L
            advanceTimeBy(300L)
            runCurrent()
            assertEquals(listOf(7_000L, 7_500L), playback.updates)
            assertTrue(playback.seeks.isEmpty())
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun shortClipsAdvanceAtBoundaryAndEofButNotWhilePausedOrBuffering() =
        runTest {
            val playback = CanvasClockSnapshot()
            val clips = listOf(YouTubeCanvasClip(5_000L, 8_000L), YouTubeCanvasClip(10_000L, 13_000L))
            val clock = playback.start(this, clips)
            runCurrent()
            assertEquals(listOf(5_000L), playback.seeks)
            assertEquals(listOf(5_000L), playback.updates)

            playback.playWhenReady = true
            playback.position = 8_000L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(5_000L), playback.seeks)

            playback.playing = true
            playback.position = 5_300L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(5_000L, 5_300L), playback.updates)

            playback.position = 8_000L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(5_000L, 10_000L), playback.seeks)

            playback.playing = false
            playback.ended = true
            playback.position = 13_000L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(5_000L, 10_000L, 5_000L), playback.seeks)

            playback.playWhenReady = false
            playback.ended = true
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(3, playback.seeks.size)
            playback.playWhenReady = true
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(5_000L, 10_000L, 5_000L, 10_000L), playback.seeks)
            clock.cancelAndJoin()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun lateClipsRetargetClockWithoutReplacingItWithStaleBufferingPosition() =
        runTest {
            val playback = CanvasClockSnapshot(position = 24_000L)
            val fullClock = playback.start(this, emptyList())
            runCurrent()
            fullClock.cancelAndJoin()

            val clips = youtubeCanvasClips(30_000L) { 18_000L }
            val clipClock = playback.start(this, clips)
            runCurrent()
            assertEquals(listOf(18_000L), playback.updates)
            assertEquals(listOf(18_000L), playback.seeks)

            playback.position = 0L
            playback.playWhenReady = true
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(18_000L), playback.updates)

            playback.playing = true
            playback.position = 18_200L
            advanceTimeBy(100L)
            runCurrent()
            assertEquals(listOf(18_000L, 18_200L), playback.updates)
            clipClock.cancelAndJoin()
        }
}

private fun videoResource(durationSeconds: Long?) =
    PlaybackResource(
        videoId = "video",
        url = "https://example.com/audio",
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
        videoUrl = "https://example.com/video",
        durationSeconds = durationSeconds,
    )

private class CanvasClockSnapshot(
    var position: Long = 0L,
    var playing: Boolean = false,
    playWhenReady: Boolean = false,
    var ended: Boolean = false,
) {
    private val playIntent = MutableStateFlow(playWhenReady)
    var playWhenReady: Boolean
        get() = playIntent.value
        set(value) {
            playIntent.value = value
        }
    var positionReads = 0
    val updates = mutableListOf<Long>()
    val seeks = mutableListOf<Long>()

    fun start(
        scope: TestScope,
        clips: List<YouTubeCanvasClip>,
    ) = scope.backgroundScope.launch {
        runYouTubeCanvasPlaybackClock(
            clips = clips,
            currentPositionMs = {
                positionReads++
                position
            },
            isPlaying = { playing },
            playWhenReady = playIntent,
            isEnded = { ended },
            updatePlaybackPosition = updates::add,
            seekTo = { target ->
                seeks += target
                position = target
                ended = false
            },
        )
    }
}
