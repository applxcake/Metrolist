package com.metrolist.shared.ui.navigation

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.material3.MotionScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class NavigationMotionTest {
    @Test
    fun destinationFadesDoNotExposeBothPagesAtOnce() {
        val motion = NavigationMotion(MotionScheme.expressive())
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
