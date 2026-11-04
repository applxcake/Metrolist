package com.metrolist.shared.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.material3.MotionScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationMotionTest {
    @Test
    fun destinationFadesDoNotExposeBothPagesAtOnce() {
        for (scheme in listOf(MotionScheme.expressive(), MotionScheme.standard())) {
            val motion = NavigationMotion(scheme)
            val outgoing = TargetBasedAnimation(motion.fadeOutSpec, Float.VectorConverter, 1f, 0f)
            val incoming = TargetBasedAnimation(motion.fadeInSpec, Float.VectorConverter, 0f, 1f)
            val durationMillis = incoming.durationNanos / 1_000_000

            assertEquals(1f, outgoing.getValueFromNanos(0))
            assertEquals(0f, incoming.getValueFromNanos(0))
            for (millis in 0..durationMillis) {
                val nanos = millis * 1_000_000
                assertFalse(
                    outgoing.getValueFromNanos(nanos) > 0f && incoming.getValueFromNanos(nanos) > 0f,
                    "Both destinations are visible at ${millis}ms",
                )
            }
            assertEquals(0f, outgoing.getValueFromNanos(incoming.durationNanos))
            assertEquals(1f, incoming.getValueFromNanos(incoming.durationNanos))
        }
    }

    @Test
    fun disabledAnimationsRemoveEveryDestinationAndPopupTransform() {
        val motion = NavigationMotion(MotionScheme.expressive(), enabled = false)
        NavigationPattern.entries.forEach { pattern ->
            NavigationDirection.entries.forEach { direction ->
                val transform = motion.transition(pattern, direction)
                assertEquals(EnterTransition.None, transform.targetContentEnter)
                assertEquals(ExitTransition.None, transform.initialContentExit)
            }
        }
        assertEquals(EnterTransition.None, motion.predictiveBackTransition().targetContentEnter)
        assertEquals(ExitTransition.None, motion.predictiveBackTransition().initialContentExit)
        assertEquals(EnterTransition.None, motion.popupEnter)
        assertEquals(ExitTransition.None, motion.popupExit)
    }

    @Test
    fun predictiveBackCrossfadesWithoutABlackInterval() {
        val motion = NavigationMotion(MotionScheme.expressive())
        val outgoing = TargetBasedAnimation(motion.predictiveFadeSpec, Float.VectorConverter, 1f, 0f)
        val incoming = TargetBasedAnimation(motion.predictiveFadeSpec, Float.VectorConverter, 0f, 1f)
        val durationMillis = maxOf(outgoing.durationNanos, incoming.durationNanos) / 1_000_000 + 1
        var sawOverlap = false

        // Seeking the same envelope backwards also covers a cancelled gesture.
        for (millis in (0..durationMillis) + (durationMillis downTo 0)) {
            val nanos = millis * 1_000_000
            val outgoingAlpha = outgoing.getValueFromNanos(nanos).coerceIn(0f, 1f)
            val incomingAlpha = incoming.getValueFromNanos(nanos).coerceIn(0f, 1f)
            assertTrue(maxOf(outgoingAlpha, incomingAlpha) >= 0.5f, "Both destinations are dim at ${millis}ms")
            assertEquals(1f, outgoingAlpha + incomingAlpha, absoluteTolerance = 0.001f)
            sawOverlap = sawOverlap || (outgoingAlpha > 0f && incomingAlpha > 0f)
        }
        assertTrue(sawOverlap)
        assertEquals(0f, outgoing.getValueFromNanos(durationMillis * 1_000_000))
        assertEquals(1f, incoming.getValueFromNanos(durationMillis * 1_000_000))
    }
}
