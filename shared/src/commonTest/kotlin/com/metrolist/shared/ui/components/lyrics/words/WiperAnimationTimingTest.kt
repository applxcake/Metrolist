package com.metrolist.shared.ui.components.lyrics.words

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class WiperAnimationTimingTest {
    @Test
    fun uninterruptedPlaybackDoesNotRestartTheTweenAtAnySpeed() =
        runTest {
            for (speed in listOf(0.5f, 1f, 2f)) {
                val samples =
                    (0L..2_000L step 16L).map { elapsed ->
                        WiperAnimationSample(0, 1_000L + (elapsed * speed).toLong(), elapsed)
                    }

                assertEquals(listOf(samples.first()), samples.asFlow().wiperAnimationStarts(speed).toList())
            }
        }

    @Test
    fun forwardAndBackwardSeeksWithinASyllableRestartTheTween() =
        runTest {
            val samples =
                listOf(
                    WiperAnimationSample(0, 1_000L, 0L),
                    WiperAnimationSample(0, 1_020L, 20L),
                    WiperAnimationSample(0, 1_520L, 40L),
                    WiperAnimationSample(0, 1_540L, 60L),
                    WiperAnimationSample(0, 1_040L, 80L),
                    WiperAnimationSample(0, 1_060L, 100L),
                )

            assertEquals(listOf(samples[0], samples[2], samples[4]), samples.asFlow().wiperAnimationStarts(1f).toList())
        }

    @Test
    fun smallCorrectionsAreIgnoredUntilTheyExceedTheToleranceFromTheTweenStart() =
        runTest {
            val samples =
                listOf(
                    WiperAnimationSample(0, 1_000L, 0L),
                    WiperAnimationSample(0, 1_150L, 100L),
                    WiperAnimationSample(0, 1_300L, 200L),
                    WiperAnimationSample(0, 1_401L, 300L),
                    WiperAnimationSample(0, 1_501L, 400L),
                )

            assertEquals(listOf(samples[0], samples[3]), samples.asFlow().wiperAnimationStarts(1f).toList())
        }

    @Test
    fun syllableChangesAlwaysRestartIncludingSeekingBeforeTheFirstSyllable() =
        runTest {
            val samples =
                listOf(
                    WiperAnimationSample(-1, 990L, 0L),
                    WiperAnimationSample(0, 1_000L, 10L),
                    WiperAnimationSample(1, 1_010L, 20L),
                    WiperAnimationSample(-1, 980L, 30L),
                )

            assertEquals(samples, samples.asFlow().wiperAnimationStarts(1f).toList())
        }

    @Test
    fun pausedPlaybackOnlyRestartsForPositionJumps() =
        runTest {
            val samples =
                listOf(
                    WiperAnimationSample(0, 1_000L, 0L),
                    WiperAnimationSample(0, 1_000L, 500L),
                    WiperAnimationSample(0, 1_500L, 600L),
                    WiperAnimationSample(0, 1_500L, 1_000L),
                )

            assertEquals(listOf(samples[0], samples[2]), samples.asFlow().wiperAnimationStarts(0f).toList())
        }
}
