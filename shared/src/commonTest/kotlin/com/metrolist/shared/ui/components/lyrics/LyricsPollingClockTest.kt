package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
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
                                kotlinx.coroutines.delay(pollMs)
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
