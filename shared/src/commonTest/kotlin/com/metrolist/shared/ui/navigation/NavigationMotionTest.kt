package com.metrolist.shared.ui.navigation

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material3.MotionScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationMotionTest {
    @Test
    fun pagesScaleAndFadeTogetherWithTheFastThemeSpecs() {
        for (scheme in listOf(MotionScheme.expressive(), MotionScheme.standard())) {
            val motion = NavigationMotion(scheme)
            val transform = motion.transition()
            assertEquals(
                scaleIn(scheme.fastSpatialSpec(), initialScale = 0.96f) + fadeIn(scheme.fastEffectsSpec()),
                transform.targetContentEnter,
            )
            assertEquals(
                scaleOut(scheme.fastSpatialSpec(), targetScale = 0.96f) + fadeOut(scheme.fastEffectsSpec()),
                transform.initialContentExit,
            )
            assertEquals(transform.targetContentEnter, motion.predictiveBackTransition().targetContentEnter)
            assertEquals(transform.initialContentExit, motion.predictiveBackTransition().initialContentExit)
        }
    }

    @Test
    fun disabledAnimationsRemovePageAndPopupTransforms() {
        val motion = NavigationMotion(MotionScheme.expressive(), enabled = false)
        assertEquals(EnterTransition.None, motion.transition().targetContentEnter)
        assertEquals(ExitTransition.None, motion.transition().initialContentExit)
        assertEquals(EnterTransition.None, motion.predictiveBackTransition().targetContentEnter)
        assertEquals(ExitTransition.None, motion.predictiveBackTransition().initialContentExit)
        assertEquals(EnterTransition.None, motion.popupEnter)
        assertEquals(ExitTransition.None, motion.popupExit)
    }

    @Test
    fun pageAndPredictiveBackFadesHaveNoBlackInterval() {
        for (scheme in listOf(MotionScheme.expressive(), MotionScheme.standard())) {
            val motion = NavigationMotion(scheme)
            val outgoing = TargetBasedAnimation(motion.effectsSpec, Float.VectorConverter, 1f, 0f)
            val incoming = TargetBasedAnimation(motion.effectsSpec, Float.VectorConverter, 0f, 1f)
            val durationMillis = maxOf(outgoing.durationNanos, incoming.durationNanos) / 1_000_000 + 1
            var sawOverlap = false

            // Reversing the same envelope covers a cancelled predictive gesture.
            for (millis in (0..durationMillis) + (durationMillis downTo 0)) {
                val nanos = millis * 1_000_000
                val outgoingAlpha = outgoing.getValueFromNanos(nanos).coerceIn(0f, 1f)
                val incomingAlpha = incoming.getValueFromNanos(nanos).coerceIn(0f, 1f)
                assertTrue(maxOf(outgoingAlpha, incomingAlpha) >= 0.5f, "Both pages are dim at ${millis}ms")
                assertEquals(1f, outgoingAlpha + incomingAlpha, absoluteTolerance = 0.001f)
                sawOverlap = sawOverlap || (outgoingAlpha > 0f && incomingAlpha > 0f)
            }
            assertTrue(sawOverlap)
        }
    }

    @Test
    fun standaloneInputWaitsForEnterAndExitToSettle() {
        val visible = EnterExitState.Visible
        assertFalse(transitionAcceptsInput(EnterExitState.PreEnter, visible, visible, running = false))
        assertFalse(transitionAcceptsInput(EnterExitState.PreEnter, visible, visible, running = true))
        assertFalse(transitionAcceptsInput(visible, visible, visible, running = true))
        assertTrue(transitionAcceptsInput(visible, visible, visible, running = false))
        assertFalse(transitionAcceptsInput(visible, EnterExitState.PostExit, visible, running = false))
        assertFalse(transitionAcceptsInput(EnterExitState.PostExit, EnterExitState.PostExit, visible, running = false))
        assertFalse(transitionAcceptsInput(EnterExitState.PostExit, visible, visible, running = true))
        assertTrue(transitionAcceptsInput(visible, visible, visible, running = false))
    }

    @Test
    fun popupInputWaitsForOpeningClosingAndReopeningToSettle() {
        assertFalse(transitionAcceptsInput(false, true, true, running = false))
        assertFalse(transitionAcceptsInput(false, true, true, running = true))
        assertFalse(transitionAcceptsInput(true, true, true, running = true))
        assertTrue(transitionAcceptsInput(true, true, true, running = false))
        assertFalse(transitionAcceptsInput(true, false, true, running = false))
        assertFalse(transitionAcceptsInput(false, false, true, running = false))
        assertFalse(transitionAcceptsInput(false, true, true, running = true))
    }

    @Test
    fun cancelledPredictiveBackReleasesInputEvenWithAStaleChild() {
        val visible = EnterExitState.Visible
        assertTrue(transitionAcceptsInput(visible, visible, visible, running = false, parentSettled = true))
        // The parent blocks from the first seek, even before the child's first frame.
        assertFalse(transitionAcceptsInput(visible, visible, visible, running = false, parentSettled = false))
        assertFalse(transitionAcceptsInput(visible, EnterExitState.PostExit, visible, running = true, parentSettled = false))
        // Cancel snaps the parent back; the child can retain both its old current state and running flag.
        assertTrue(transitionAcceptsInput(EnterExitState.PostExit, visible, visible, running = true, parentSettled = true))
        assertTrue(transitionAcceptsInput(visible, visible, visible, running = false, parentSettled = true))
    }

    @Test
    fun completedOrInterruptedBackReleasesOnlyTheSettledDestination() {
        val visible = EnterExitState.Visible
        assertFalse(transitionAcceptsInput(EnterExitState.PreEnter, visible, visible, running = false, parentSettled = false))
        assertFalse(transitionAcceptsInput(visible, visible, visible, running = true, parentSettled = false))
        assertTrue(transitionAcceptsInput(EnterExitState.PreEnter, visible, visible, running = true, parentSettled = true))
        assertFalse(transitionAcceptsInput(visible, EnterExitState.PostExit, visible, running = true, parentSettled = true))
        assertFalse(
            transitionAcceptsInput(EnterExitState.PostExit, EnterExitState.PostExit, visible, running = false, parentSettled = true),
        )
        // A replacement transition blocks again, then releases without depending on the interrupted child.
        assertFalse(transitionAcceptsInput(visible, visible, visible, running = true, parentSettled = false))
        assertTrue(transitionAcceptsInput(visible, visible, visible, running = true, parentSettled = true))
    }

    @Test
    fun backCancellationReleasesTheOriginalPageBeforeTheReturnAnimationSettles() {
        val input = NavigationInputState()
        val page = Screen.Album("album")
        assertTrue(input.acceptsInput(page, transitionSettled = true))
        input.reset()
        repeat(3) { assertFalse(input.acceptsInput(page, transitionSettled = false)) }

        input.cancelBack(page)
        assertTrue(input.acceptsInput(page, transitionSettled = false))
        assertFalse(input.acceptsInput(Screen.Library, transitionSettled = false))
        assertTrue(input.acceptsInput(page, transitionSettled = true))

        // A new gesture or navigation interruption clears the cancelled gesture's exemption.
        input.reset()
        assertFalse(input.acceptsInput(page, transitionSettled = false))
        assertFalse(input.acceptsInput(Screen.Library, transitionSettled = false))
        assertTrue(input.acceptsInput(Screen.Library, transitionSettled = true))
    }
}
