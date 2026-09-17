package com.metrolist.desktop.utils

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class NativeMemoryTrimmerTest {
    @Test
    fun trimsOnceAfterTheLatestMemoryEventSettles() =
        runTest {
            val events = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
            val trimmed = mutableListOf<Long>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                NativeMemoryTrimmer.trimAfterEvents(events, settleDelayMs = 5_000L) {
                    trimmed += testScheduler.currentTime
                }
            }

            events.emit(Unit)
            advanceTimeBy(4_000L)
            events.emit(Unit)
            advanceTimeBy(4_999L)
            runCurrent()
            assertEquals(emptyList(), trimmed)

            advanceTimeBy(1L)
            runCurrent()
            assertEquals(listOf(9_000L), trimmed)
        }
}
