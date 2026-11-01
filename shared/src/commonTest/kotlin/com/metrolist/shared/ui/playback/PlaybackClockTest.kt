package com.metrolist.shared.ui.playback

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackClockTest {
    @Test
    fun displayClockDropsSubsecondSamplesButPublishesForwardAndBackwardSeeks() =
        runTest {
            val positions = listOf(0L, 50L, 100L, 999L, 1_000L, 1_050L, 90_123L, 2_100L, 2_999L, 0L)
            assertEquals(listOf(0L, 1_000L, 90_000L, 2_000L, 0L), positions.asFlow().wholeSecondPosition().toList())
        }

    @Test
    fun listStateIgnoresPositionAndBufferButPublishesPlayPause() =
        runTest {
            val states =
                listOf(
                    PlaybackUiState(),
                    PlaybackUiState(positionMs = 100L),
                    PlaybackUiState(positionMs = 200L, bufferedPositionMs = 500L),
                    PlaybackUiState(positionMs = 200L, isPlaying = true),
                    PlaybackUiState(positionMs = 300L, isPlaying = true),
                    PlaybackUiState(positionMs = 300L),
                )
            assertEquals(
                listOf(PlaybackListState(null, false), PlaybackListState(null, true), PlaybackListState(null, false)),
                states.asFlow().listStates().toList(),
            )
        }
}
