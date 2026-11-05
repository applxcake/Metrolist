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
    fun highlightReachesItsTargetBeforeTheFirstAnimationFrame() =
        runTest {
            val clock = BroadcastFrameClock()
            val look = LineLookState(inactive)
            val animation = launch(clock) { look.animateTo(active, isActive = true, scaleMs = 800) }
            runCurrent()

            assertEquals(active.alpha, look.alpha)
            assertEquals(active.translationAlpha, look.translationAlpha)
            assertEquals(inactive.scale, look.scale)
            for (frameMs in 0L..800L step 16L) {
                clock.sendFrame(frameMs * 1_000_000L)
                runCurrent()
                assertEquals(active.alpha, look.alpha)
            }
            assertEquals(active.scale, look.scale)
            animation.join()
        }

    @Test
    fun reactivationInterruptsTheOutgoingFadeWithoutDelayingHighlight() =
        runTest {
            val clock = BroadcastFrameClock()
            val look = LineLookState(active)
            val fade = launch(clock) { look.animateTo(inactive, isActive = false, scaleMs = 800) }
            runCurrent()
            clock.sendFrame(0L)
            runCurrent()
            clock.sendFrame(100_000_000L)
            runCurrent()
            assertTrue(look.alpha > inactive.alpha && look.alpha < active.alpha)

            fade.cancel()
            val activation = launch(clock) { look.animateTo(active, isActive = true, scaleMs = 800) }
            runCurrent()
            assertEquals(active.alpha, look.alpha)
            assertEquals(active.translationAlpha, look.translationAlpha)
            activation.cancel()

            val release = launch(clock) { look.animateTo(inactive, isActive = false, scaleMs = 800) }
            runCurrent()
            clock.sendFrame(100_000_000L)
            runCurrent()
            clock.sendFrame(350_000_000L)
            runCurrent()
            assertEquals(inactive.alpha, look.alpha, 0.00001f)
            release.cancel()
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
