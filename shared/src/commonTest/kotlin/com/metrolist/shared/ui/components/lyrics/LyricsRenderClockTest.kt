package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsRenderClockTest {
    @Test
    fun interpolationTicksDoNotRequireOrRequestAComposeFrameClock() =
        runTest {
            val ticks = mutableListOf<Long>()
            // runTest has no MonotonicFrameClock; a withFrameMillis call would fail here.
            val job =
                backgroundScope.launch {
                    lyricsPositionTicks(16.milliseconds, testScheduler.timeSource.markNow()).collect { ticks.add(it) }
                }
            runCurrent()
            advanceTimeBy(65)
            runCurrent()
            assertEquals(listOf(16L, 32L, 48L, 64L), ticks)
            job.cancel()
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(4, ticks.size)
        }

    @Test
    fun independentlyStartedClocksKeepTheSharedAnimationCadence() =
        runTest {
            val origin = testScheduler.timeSource.markNow()
            val first = mutableListOf<Long>()
            val second = mutableListOf<Long>()
            backgroundScope.launch {
                lyricsPositionTicks(16.milliseconds, origin).collect { first.add(it) }
            }
            runCurrent()
            advanceTimeBy(7)
            backgroundScope.launch {
                lyricsPositionTicks(16.milliseconds, origin).collect { second.add(it) }
            }
            runCurrent()
            advanceTimeBy(42)
            runCurrent()
            assertEquals(listOf(16L, 32L, 48L), first)
            assertEquals(first, second)
        }

    @Test
    fun subMillisecondCadenceStillSuspends() =
        runTest {
            val ticks = mutableListOf<Long>()
            val job =
                backgroundScope.launch {
                    lyricsPositionTicks(Duration.ZERO, testScheduler.timeSource.markNow()).collect { ticks.add(it) }
                }
            runCurrent()
            assertTrue(ticks.isEmpty())
            advanceTimeBy(3)
            runCurrent()
            assertEquals(listOf(1L, 2L, 3L), ticks)
            job.cancel()
        }

    @Test
    fun lineTimingAndSyntheticBackgroundWordsDoNotEnableTheWordClock() {
        val line = LyricsEntry(1_000, "Line", endTime = 4_000)
        assertFalse(line.hasAnimatedWordTiming(true))
        val background = WordTimestamp("Echo", 1.0, 4.0, isBackground = true, isLineTimed = true)
        assertFalse(line.copy(words = listOf(background)).hasAnimatedWordTiming(true))
        assertFalse(line.copy(words = listOf(WordTimestamp("Empty interval", 1.0, 1.0))).hasAnimatedWordTiming(true))
        assertFalse(line.copy(words = listOf(background.copy(isLineTimed = false))).hasAnimatedWordTiming(false))
        assertTrue(line.copy(words = listOf(WordTimestamp("Line", 1.0, 4.0))).hasAnimatedWordTiming(false))
    }

    @Test
    fun onlyDisplayedRomanizationEnablesTheWordClock() {
        val line = LyricsEntry(1_000, "Line", romanizedWords = listOf(WordTimestamp("Line", 1.0, 4.0)))
        assertFalse(line.hasAnimatedWordTiming(false))
        assertTrue(line.hasAnimatedWordTiming(true))
        assertTrue(line.copy(words = listOf(WordTimestamp("Line", 1.0, 4.0))).hasAnimatedWordTiming(false))
    }
}
