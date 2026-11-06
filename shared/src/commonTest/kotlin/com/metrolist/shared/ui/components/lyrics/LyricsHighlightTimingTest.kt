package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.BroadcastFrameClock
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsHighlightTimingTest {
    private val inactive = LineLook(0.35f, 0.35f, 0.35f, 0f, 0.97f)
    private val active = LineLook(1f, 0.5f, 0.35f, 1f, 1f)

    @Test
    fun highlightFadesInOverAlphaDuration() =
        runTest {
            val clock = BroadcastFrameClock()
            val look = LineLookState(inactive)
            val animation = launch(clock) { look.animateTo(active, alphaMs = 750, scaleMs = 800) }
            runCurrent()

            assertEquals(inactive.alpha, look.alpha)
            assertEquals(inactive.translationAlpha, look.translationAlpha)
            assertEquals(inactive.scale, look.scale)
            clock.sendFrame(0L)
            runCurrent()
            clock.sendFrame(375_000_000L)
            runCurrent()
            assertTrue(look.alpha > inactive.alpha && look.alpha < active.alpha)
            assertTrue(look.translationAlpha > inactive.translationAlpha && look.translationAlpha < active.translationAlpha)
            clock.sendFrame(800_000_000L)
            runCurrent()
            assertEquals(active.alpha, look.alpha)
            assertEquals(active.translationAlpha, look.translationAlpha)
            assertEquals(active.scale, look.scale)
            animation.join()
        }

    @Test
    fun reactivationSmoothlyTransitionsAlpha() =
        runTest {
            val clock = BroadcastFrameClock()
            val look = LineLookState(active)
            val fade = launch(clock) { look.animateTo(inactive, alphaMs = 750, scaleMs = 800) }
            runCurrent()
            clock.sendFrame(0L)
            runCurrent()
            clock.sendFrame(100_000_000L)
            runCurrent()
            assertTrue(look.alpha > inactive.alpha && look.alpha < active.alpha)

            fade.cancel()
            val intermediateAlpha = look.alpha
            val intermediateTranslationAlpha = look.translationAlpha
            val activation = launch(clock) { look.animateTo(active, alphaMs = 750, scaleMs = 800) }
            runCurrent()
            assertEquals(intermediateAlpha, look.alpha, 0.0001f)
            assertEquals(intermediateTranslationAlpha, look.translationAlpha, 0.0001f)
            // The replacement animation takes its start time from its first frame.
            clock.sendFrame(100_000_000L)
            runCurrent()
            assertEquals(intermediateAlpha, look.alpha, 0.0001f)
            assertEquals(intermediateTranslationAlpha, look.translationAlpha, 0.0001f)
            clock.sendFrame(475_000_000L)
            runCurrent()
            assertTrue(look.alpha > intermediateAlpha && look.alpha < active.alpha)
            assertTrue(look.translationAlpha > intermediateTranslationAlpha && look.translationAlpha < active.translationAlpha)
            clock.sendFrame(850_000_000L)
            runCurrent()
            assertEquals(active.alpha, look.alpha)
            assertEquals(active.translationAlpha, look.translationAlpha)
            clock.sendFrame(900_000_000L)
            runCurrent()
            assertEquals(active.scale, look.scale)
            activation.join()
        }

    @Test
    fun sampledPlaybackActivatesAtTheDeadlineBetweenPollsAtEveryRateAndOffset() {
        for (speed in listOf(0.5f, 1f, 2f)) {
            for (offset in listOf(-200, 0, 200)) {
                runTest {
                    val lyrics =
                        listOf(
                            LyricsEntry(time = 1_000L, text = "First", endTime = 4_000L, agent = "v1"),
                            LyricsEntry(time = 2_053L, text = "Second", endTime = 3_000L, agent = "v2"),
                        )
                    val items = buildLyricsTimelineItems(buildLyricsListItems(lyrics, null, emptyList()), lyrics)
                    val engine = LyricsSyncEngine(items, items.first().listIndex)
                    val samples = MutableStateFlow(1_000L)
                    var snapshot: LyricsSyncSnapshot? = null
                    backgroundScope.launch {
                        deadlineLyricsPositions(
                            positionFlow = samples,
                            deadlines = buildLineLyricsDeadlines(items, lyrics),
                            initial = LyricsDeadlinePosition(samples.value),
                            isPlaying = true,
                            isCasting = false,
                            playbackSpeed = speed,
                            timingOffsetMs = offset,
                            visibility = MutableStateFlow(true),
                            timeSource = testScheduler.timeSource,
                        ).collect {
                            snapshot =
                                engine.update(
                                    LyricsUtils.lyricsPositionForOffset(it.positionMs, offset),
                                    shouldFollowPlayback = true,
                                    isWordByWord = false,
                                    seekGeneration = it.seekGeneration,
                                )
                        }
                    }
                    val boundaryMs = ceil((2_053L - offset - 1_000L) / speed.toDouble()).toLong()
                    var elapsedMs = 0L
                    while (elapsedMs + 100L < boundaryMs) {
                        advanceTimeBy(100L)
                        elapsedMs += 100L
                        samples.value = 1_000L + (elapsedMs * speed).toLong()
                        runCurrent()
                    }
                    advanceTimeBy(boundaryMs - elapsedMs - 1L)
                    runCurrent()
                    assertTrue(1 !in snapshot!!.activeLineIndices)
                    advanceTimeBy(1L)
                    runCurrent()
                    assertEquals(listOf(0, 1), snapshot!!.activeLineIndices)
                    assertEquals(1, snapshot!!.primaryLineIndex)
                }
            }
        }
    }
}
