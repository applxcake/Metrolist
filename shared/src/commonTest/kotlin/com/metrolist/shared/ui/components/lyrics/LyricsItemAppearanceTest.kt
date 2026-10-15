package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsItemAppearanceTest {
    @Test
    fun manualScrollCancelsEntryDelayAndFadeWithoutHidingRowsAgain() =
        runTest {
            val frameClock =
                object : MonotonicFrameClock {
                    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                        delay(16)
                        return onFrame(testScheduler.currentTime * 1_000_000)
                    }
                }

            for (dragStartMs in listOf(50L, 180L)) {
                val alpha = Animatable(0f)
                val manualScrolling = MutableStateFlow(false)
                val animation = backgroundScope.launch(frameClock) { animateLyricsItemAppearance(alpha, manualScrolling) }

                runCurrent()
                advanceTimeBy(dragStartMs)
                runCurrent()
                if (dragStartMs < 100L) {
                    assertEquals(0f, alpha.value)
                } else {
                    assertTrue(alpha.value > 0f && alpha.value < 1f)
                }

                manualScrolling.value = true
                runCurrent()
                advanceTimeBy(500L)
                runCurrent()
                assertEquals(1f, alpha.value)

                manualScrolling.value = false
                runCurrent()
                advanceTimeBy(400L)
                runCurrent()
                assertEquals(1f, alpha.value)
                animation.cancel()
            }
        }
}
