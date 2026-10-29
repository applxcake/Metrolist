package com.metrolist.desktop.utils

import dev.nucleusframework.media.control.MediaPlaybackState
import dev.nucleusframework.media.control.MediaPlaybackStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SystemMediaPlaybackUpdatesTest {
    @Test
    fun positionsArePublishedOncePerSecondButSeeksAndTransportAreImmediate() =
        runTest {
            val changes = MutableSharedFlow<MediaPlaybackState>()
            val positions = MutableStateFlow(0L)
            val updates = mutableListOf<MediaPlaybackState>()
            var livePosition: Long? = null
            backgroundScope.launch {
                systemMediaPlaybackUpdates(changes, positions) { livePosition ?: positions.value }.collect { updates += it }
            }
            runCurrent()
            changes.emit(MediaPlaybackState(MediaPlaybackStatus.PLAYING, 0L))
            runCurrent()
            repeat(19) {
                advanceTimeBy(50L)
                positions.value += 50L
                runCurrent()
            }
            assertEquals(listOf(0L), updates.map { it.positionMs })
            advanceTimeBy(50L)
            runCurrent()
            assertEquals(listOf(0L, 950L), updates.map { it.positionMs })

            positions.value = 1_000L
            livePosition = 2_000L
            advanceTimeBy(1_000L)
            runCurrent()
            assertEquals(2_000L, updates.last().positionMs, "Periodic anchors read the live clock instead of a stale sample")
            livePosition = null

            changes.emit(MediaPlaybackState(MediaPlaybackStatus.PLAYING, 40_000L))
            runCurrent()
            assertEquals(40_000L, updates.last().positionMs)
            positions.value = 40_000L
            changes.emit(MediaPlaybackState(MediaPlaybackStatus.PAUSED, 40_000L))
            runCurrent()
            assertEquals(MediaPlaybackStatus.PAUSED, updates.last().status)
            val pausedCount = updates.size
            advanceTimeBy(60_000L)
            runCurrent()
            assertEquals(pausedCount, updates.size)
            positions.value = 50_000L
            runCurrent()
            assertEquals(50_000L, updates.last().positionMs)
            changes.emit(MediaPlaybackState(MediaPlaybackStatus.PAUSED, 0L))
            runCurrent()
            assertEquals(0L, updates.last().positionMs, "A paused track change is immediate")
        }
}
