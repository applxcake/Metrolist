package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsPollingClockTest {
    @Test
    fun quantizedNativeOutputStaysMonotonicAndWithinOneFrameAtEveryPollCadence() {
        for (pollMs in listOf(50L, 100L, 200L)) {
            for (speed in listOf(0.5f, 1f, 2f)) {
                runTest {
                    val samples = MutableStateFlow(45_000L)
                    val nativePosition = { 45_000L + (testScheduler.currentTime / 10L * 10L * speed).toLong() }
                    var previous = samples.value
                    var position = previous
                    backgroundScope.launch {
                        smoothLyricsPositions(
                            samples,
                            true,
                            speed,
                            MutableStateFlow(true),
                            positionReader = nativePosition,
                            timeSource = testScheduler.timeSource,
                            tickOrigin = testScheduler.timeSource.markNow(),
                        ).collect {
                            assertTrue(it >= previous)
                            previous = it
                            position = it
                        }
                    }
                    backgroundScope.launch {
                        while (true) {
                            delay(pollMs)
                            samples.value = nativePosition()
                        }
                    }
                    repeat(100) {
                        advanceTimeBy(16L)
                        runCurrent()
                        val ideal = 45_000L + (testScheduler.currentTime * speed).toLong()
                        assertTrue((ideal - position) / speed < 16L, "poll=$pollMs speed=$speed at ${testScheduler.currentTime}")
                    }
                }
            }
        }
    }

    @Test
    fun liveWordClockFollowsBufferedRateChangesWithoutPollJumpsOrAFilter() {
        for (pollMs in listOf(50L, 100L, 200L)) {
            for (oldSpeed in listOf(0.5f, 1f, 2f)) {
                for (newSpeed in listOf(0.5f, 1f, 2f)) {
                    runTest {
                        val samples = MutableStateFlow(45_000L)
                        val nativePosition = {
                            // SourceDataLine still plays the old rate until its 150 ms buffer drains.
                            val wall = testScheduler.currentTime
                            45_000L + (minOf(wall, 150L) * oldSpeed + (wall - 150L).coerceAtLeast(0L) * newSpeed).toLong()
                        }
                        var previous = 45_000L
                        var position = previous
                        backgroundScope.launch {
                            smoothLyricsPositions(
                                samples,
                                true,
                                newSpeed,
                                MutableStateFlow(true),
                                positionReader = nativePosition,
                                timeSource = testScheduler.timeSource,
                                tickOrigin = testScheduler.timeSource.markNow(),
                            ).collect {
                                assertTrue(it >= previous, "poll=$pollMs rate=$oldSpeed to $newSpeed at ${testScheduler.currentTime}")
                                previous = it
                                position = it
                            }
                        }
                        backgroundScope.launch {
                            while (true) {
                                delay(pollMs)
                                samples.value = nativePosition()
                            }
                        }
                        repeat(60) {
                            advanceTimeBy(16L)
                            runCurrent()
                            assertEquals(
                                nativePosition(),
                                position,
                                "poll=$pollMs rate=$oldSpeed to $newSpeed at ${testScheduler.currentTime}",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun wordClockAppliesNativeSeeksAndTrackChangesWithoutWaitingForInterpolation() =
        runTest {
            val samples = MutableStateFlow(45_000L)
            var native = samples.value
            var position = native
            val playing =
                backgroundScope.launch {
                    smoothLyricsPositions(
                        samples,
                        true,
                        1f,
                        MutableStateFlow(true),
                        positionReader = { native },
                        timeSource = testScheduler.timeSource,
                        tickOrigin = testScheduler.timeSource.markNow(),
                    ).collect { position = it }
                }
            for (target in listOf(45_100L, 45_060L, 20_000L, 58_000L)) {
                native = target
                samples.value = target
                advanceTimeBy(16L)
                runCurrent()
                assertEquals(target, position)
            }
            playing.cancelAndJoin()
            samples.value = 0L
            native = 0L
            backgroundScope.launch {
                smoothLyricsPositions(
                    samples,
                    true,
                    1f,
                    MutableStateFlow(true),
                    positionReader = { native },
                    timeSource = testScheduler.timeSource,
                    tickOrigin = testScheduler.timeSource.markNow(),
                ).collect { position = it }
            }
            advanceTimeBy(16L)
            runCurrent()
            assertEquals(0L, position)
        }

    @Test
    fun pausingBetweenPollsDoesNotRewind96MsAndPausedSeeksStillApply() =
        runTest {
            val samples = MutableStateFlow(45_000L)
            var nativePosition = 45_096L
            var position = 45_096L
            advanceTimeBy(96L)
            val paused =
                backgroundScope.launch {
                    smoothLyricsPositions(
                        samples,
                        false,
                        1f,
                        MutableStateFlow(true),
                        positionReader = { nativePosition },
                        timeSource = testScheduler.timeSource,
                        tickOrigin = testScheduler.timeSource.markNow(),
                    ).collect { position = it }
                }
            runCurrent()
            assertEquals(45_096L, position)
            advanceTimeBy(200L)
            runCurrent()
            assertEquals(45_096L, position)
            nativePosition = 20_000L
            samples.value = nativePosition
            runCurrent()
            assertEquals(20_000L, position)
            paused.cancelAndJoin()

            val resumedAt = testScheduler.currentTime
            backgroundScope.launch {
                smoothLyricsPositions(
                    samples,
                    true,
                    1f,
                    MutableStateFlow(true),
                    positionReader = { 20_000L + testScheduler.currentTime - resumedAt },
                    timeSource = testScheduler.timeSource,
                    tickOrigin = testScheduler.timeSource.markNow(),
                ).collect { position = it }
            }
            advanceTimeBy(49L)
            runCurrent()
            assertEquals(20_048L, position)
        }

    @Test
    fun delayedPlatformPollsDoNotDelayLineOrCaptionBoundaries() {
        for (platform in listOf("Android", "desktop", "iOS")) {
            for (speed in listOf(0.5f, 1f, 2f)) {
                for (caption in listOf(false, true)) {
                    runTest {
                        val pollMs =
                            when (platform) {
                                "desktop" -> 50L
                                "iOS" -> ceil(100.0 / speed).toLong()
                                else -> 100L
                            }
                        val lines =
                            listOf(
                                LyricsEntry(1_000L, "First", endTime = 4_000L, agent = "v1"),
                                LyricsEntry(2_053L, "Second", endTime = 3_000L, agent = "v2"),
                            )
                        val items = buildLyricsTimelineItems(buildLyricsListItems(lines), lines)
                        val deadlines = if (caption) buildCaptionLyricsDeadlines(lines, null) else buildLineLyricsDeadlines(items, lines)
                        val samples = MutableStateFlow(1_000L)
                        val livePosition = { 1_000L + (testScheduler.currentTime * speed).toLong() }
                        var published = LyricsDeadlinePosition(1_000L)
                        // Opening between polls reuses a sample that is 40 ms old.
                        advanceTimeBy(40L)
                        backgroundScope.launch {
                            deadlineLyricsPositions(
                                samples,
                                deadlines,
                                published,
                                true,
                                false,
                                speed,
                                0,
                                MutableStateFlow(true),
                                timeSource = testScheduler.timeSource,
                                positionReader = livePosition,
                            ).collect { published = it }
                        }
                        runCurrent()
                        backgroundScope.launch {
                            var captured = samples.value
                            while (true) {
                                delay(pollMs)
                                samples.value = captured
                                captured = livePosition()
                            }
                        }
                        val boundary = if (caption) 1_954L else 2_053L
                        val wallBoundary = ceil((boundary - 1_000L) / speed.toDouble()).toLong()
                        advanceTimeBy(wallBoundary - testScheduler.currentTime)
                        runCurrent()
                        val message = "$platform speed=$speed caption=$caption at $wallBoundary ms: $published"
                        assertTrue(published.positionMs >= boundary, message)
                        assertTrue(abs(published.positionMs - livePosition()) / speed < 16L, message)
                        assertEquals(0, published.seekGeneration, message)
                    }
                }
            }
        }
    }
}
