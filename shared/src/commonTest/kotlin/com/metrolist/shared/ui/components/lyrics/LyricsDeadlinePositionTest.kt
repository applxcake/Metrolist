package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsDeadlinePositionTest {
    @Test
    fun deadlinesUseTheNextBoundaryAndRoundUpAtEveryRate() {
        val deadlines = listOf(500L, 1_000L, 4_000L)
        assertEquals(500L, nextLyricsDeadlineDelay(deadlines, 0L, 1f))
        assertEquals(250L, nextLyricsDeadlineDelay(deadlines, 500L, 2f))
        assertEquals(1_000L, nextLyricsDeadlineDelay(deadlines, 500L, 0.5f))
        assertEquals(1L, nextLyricsDeadlineDelay(deadlines, 999L, 3f))
        assertEquals(834L, nextLyricsDeadlineDelay(deadlines, -500L, 1.2f))
        assertNull(nextLyricsDeadlineDelay(deadlines, 4_000L, 1f))
        assertNull(nextLyricsDeadlineDelay(emptyList(), 0L, 1f))
        for (rate in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertNull(nextLyricsDeadlineDelay(deadlines, 0L, rate))
        }
    }

    @Test
    fun samplesRearmDeadlinesWithoutPublishingBetweenBoundaries() =
        runTest {
            val samples = MutableStateFlow(0L)
            val updates = mutableListOf<LyricsDeadlinePosition>()
            val job =
                backgroundScope.launch {
                    deadlineLyricsPositions(
                        samples,
                        listOf(1_000L, 4_000L),
                        LyricsDeadlinePosition(0L),
                        true,
                        false,
                        1f,
                        0,
                        MutableStateFlow(true),
                        testScheduler.timeSource,
                    ).collect { updates.add(it) }
                }
            runCurrent()
            repeat(50) {
                advanceTimeBy(100)
                samples.value = testScheduler.currentTime
                runCurrent()
            }
            assertEquals(listOf(0L, 1_000L, 4_000L), updates.map { it.positionMs })
            assertTrue(updates.all { it.seekGeneration == 0 })
            job.cancel()
            runCurrent()
            assertEquals(0, samples.subscriptionCount.value)
            advanceTimeBy(10_000)
            assertEquals(3, updates.size)
        }

    @Test
    fun hiddenWindowsCancelDeadlinesAndReseedFromTheCurrentSample() =
        runTest {
            for (playing in listOf(true, false)) {
                val samples = MutableStateFlow(0L)
                val visibility = MutableStateFlow(false)
                val updates = mutableListOf<LyricsDeadlinePosition>()
                val job =
                    backgroundScope.launch {
                        deadlineLyricsPositions(
                            samples,
                            listOf(2_000L, 8_000L, 10_000L),
                            LyricsDeadlinePosition(0L),
                            playing,
                            false,
                            1f,
                            0,
                            visibility,
                            testScheduler.timeSource,
                        ).collect { updates.add(it) }
                    }
                runCurrent()
                assertEquals(1, samples.subscriptionCount.value)
                samples.value = 1_000L
                advanceTimeBy(5_000)
                runCurrent()
                assertEquals(LyricsDeadlinePosition(1_000L, 0), updates.last())

                visibility.value = true
                runCurrent()
                assertEquals(1, samples.subscriptionCount.value)
                assertEquals(LyricsDeadlinePosition(1_000L, 1), updates.last())

                visibility.value = false
                runCurrent()
                assertEquals(1, samples.subscriptionCount.value)
                samples.value = 7_000L
                advanceTimeBy(6_000)
                runCurrent()
                assertEquals(LyricsDeadlinePosition(7_000L, 1), updates.last())

                visibility.value = true
                runCurrent()
                assertEquals(1, samples.subscriptionCount.value)
                assertEquals(LyricsDeadlinePosition(7_000L, 2), updates.last())
                advanceTimeBy(1_000)
                runCurrent()
                assertEquals(LyricsDeadlinePosition(if (playing) 8_000L else 7_000L, 2), updates.last())

                samples.value = 8_500L
                runCurrent()
                assertEquals(8_500L, updates.last().positionMs)
                job.cancel()
                runCurrent()
                assertEquals(0, samples.subscriptionCount.value)
            }
        }

    @Test
    fun seeksCancelOldDeadlinesIncludingSmallBackwardSeeks() =
        runTest {
            val samples = MutableStateFlow(0L)
            val updates = mutableListOf<LyricsDeadlinePosition>()
            backgroundScope.launch {
                deadlineLyricsPositions(
                    samples,
                    listOf(1_000L, 4_000L),
                    LyricsDeadlinePosition(0L),
                    true,
                    false,
                    1f,
                    0,
                    MutableStateFlow(true),
                    testScheduler.timeSource,
                ).collect { updates.add(it) }
            }
            runCurrent()
            advanceTimeBy(100)
            samples.value = 3_900L
            runCurrent()
            assertEquals(LyricsDeadlinePosition(3_900L, 1), updates.last())
            advanceTimeBy(100)
            runCurrent()
            assertEquals(LyricsDeadlinePosition(4_000L, 1), updates.last())
            samples.value = 3_850L
            runCurrent()
            assertEquals(LyricsDeadlinePosition(3_850L, 2), updates.last())
            advanceTimeBy(150)
            runCurrent()
            assertEquals(LyricsDeadlinePosition(4_000L, 2), updates.last())
        }

    @Test
    fun speedAndOffsetDetermineTheWallClockDeadline() =
        runTest {
            val samples = MutableStateFlow(0L)
            val updates = mutableListOf<LyricsDeadlinePosition>()
            backgroundScope.launch {
                deadlineLyricsPositions(
                    samples,
                    listOf(1_000L),
                    LyricsDeadlinePosition(0L),
                    true,
                    false,
                    2f,
                    500,
                    MutableStateFlow(true),
                    testScheduler.timeSource,
                ).collect { updates.add(it) }
            }
            runCurrent()
            advanceTimeBy(249)
            runCurrent()
            assertEquals(1, updates.size)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(500L, updates.last().positionMs)
            advanceTimeBy(10_000)
            assertEquals(2, updates.size)
        }

    @Test
    fun pausedCastingAndInvalidRatePositionsFollowSamplesWithoutExtrapolating() =
        runTest {
            for ((playing, casting, speed) in listOf(
                Triple(false, false, 1f),
                Triple(true, true, 1f),
                Triple(true, false, 0f),
                Triple(true, false, Float.NaN),
                Triple(true, false, Float.POSITIVE_INFINITY),
            )) {
                val samples = MutableStateFlow(0L)
                val updates = mutableListOf<LyricsDeadlinePosition>()
                val job =
                    backgroundScope.launch {
                        deadlineLyricsPositions(
                            samples,
                            listOf(1_000L),
                            LyricsDeadlinePosition(0L),
                            playing,
                            casting,
                            speed,
                            0,
                            MutableStateFlow(true),
                            testScheduler.timeSource,
                        ).collect { updates.add(it) }
                    }
                runCurrent()
                advanceTimeBy(2_000)
                runCurrent()
                assertEquals(listOf(0L), updates.map { it.positionMs })
                samples.value = 1_500L
                runCurrent()
                assertEquals(1_500L, updates.last().positionMs)
                job.cancel()
                runCurrent()
                assertEquals(0, samples.subscriptionCount.value)
            }
        }

    @Test
    fun restartingForRateAndPauseDoesNotTurnUnpublishedProgressIntoASeek() =
        runTest {
            val samples = MutableStateFlow(0L)
            val updates = mutableListOf<LyricsDeadlinePosition>()
            val anchor = LyricsPlaybackAnchor(0L, true, 1f, testScheduler.timeSource)

            fun start(
                playing: Boolean,
                speed: Float,
            ) = backgroundScope.launch {
                deadlineLyricsPositions(
                    samples,
                    listOf(5_000L),
                    updates.lastOrNull() ?: LyricsDeadlinePosition(0L),
                    playing,
                    false,
                    speed,
                    0,
                    MutableStateFlow(true),
                    testScheduler.timeSource,
                    anchor,
                ).collect { updates.add(it) }
            }
            var job = start(true, 1f)
            runCurrent()
            repeat(20) {
                advanceTimeBy(100)
                samples.value = testScheduler.currentTime
                runCurrent()
            }
            assertEquals(listOf(LyricsDeadlinePosition(0L)), updates)
            job.cancel()
            runCurrent()
            job = start(true, 2f)
            runCurrent()
            assertEquals(LyricsDeadlinePosition(2_000L), updates.last())
            advanceTimeBy(100)
            samples.value = 2_200L
            runCurrent()
            job.cancel()
            runCurrent()
            job = start(false, 2f)
            runCurrent()
            assertEquals(LyricsDeadlinePosition(2_200L), updates.last())
            advanceTimeBy(10_000)
            runCurrent()
            assertEquals(3, updates.size)
            job.cancel()
            runCurrent()
            start(true, 2f)
            runCurrent()
            advanceTimeBy(1_400)
            runCurrent()
            assertEquals(LyricsDeadlinePosition(5_000L), updates.last())
        }

    @Test
    fun captionDeadlinesIncludeEndsAndTrailingVisibilityWithoutOverflow() {
        val lyrics = listOf(LyricsEntry(1_000L, "First", endTime = 2_000L), LyricsEntry(10_000L, "Last"))
        assertEquals(listOf(901L, 1_000L, 2_001L, 9_901L, 10_000L, 15_001L, 17_001L), buildCaptionLyricsDeadlines(lyrics, 5_000L))
        assertTrue(buildCaptionLyricsDeadlines(lyrics, null).all { it >= 0L })
        val deadlines = buildCaptionLyricsDeadlines(lyrics, 5_000L)
        var publishedPosition = 0L
        for (position in 0L..18_000L) {
            if (position in deadlines) publishedPosition = position
            assertEquals(LyricsUtils.findCurrentLineIndex(lyrics, position), LyricsUtils.findCurrentLineIndex(lyrics, publishedPosition))
        }
    }
}
