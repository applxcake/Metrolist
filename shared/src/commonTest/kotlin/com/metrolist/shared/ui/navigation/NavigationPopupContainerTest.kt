package com.metrolist.shared.ui.navigation

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class NavigationPopupContainerTest {
    private val button = Rect(900f, 40f, 940f, 80f)
    private val menu = Rect(580f, 92f, 940f, 692f)

    @Test
    fun boundsTravelBetweenTheMeasuredButtonAndContainerInBothDirections() {
        val opening = listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { containerBoundsFrame(button, menu, it)!! }
        assertEquals(button, opening.first().bounds)
        assertEquals(menu, opening.last().bounds)
        assertEquals(Offset.Zero, opening.last().translation)
        assertEquals(1f, opening.last().scaleX)
        assertEquals(1f, opening.last().scaleY)
        assertEquals(40f / 360f, opening.first().scaleX)
        assertEquals(40f / 600f, opening.first().scaleY)
        assertEquals(Offset(320f, -52f), opening.first().translation)
        assertEquals(Rect(740f, 66f, 940f, 386f), opening[2].bounds)
        assertEquals(opening.reversed(), listOf(1f, 0.75f, 0.5f, 0.25f, 0f).map { containerBoundsFrame(button, menu, it)!! })
    }

    @Test
    fun geometrySupportsNegativeScreenCoordinatesAndClampsSpringOvershoot() {
        val source = button.translate(-1920f, -1080f)
        val target = menu.translate(-1920f, -1080f)
        assertEquals(source, containerBoundsFrame(source, target, -0.1f)!!.bounds)
        assertEquals(target, containerBoundsFrame(source, target, 1.1f)!!.bounds)
        assertEquals(containerBoundsFrame(button, menu, 0.5f)!!.translation, containerBoundsFrame(source, target, 0.5f)!!.translation)
    }

    @Test
    fun invalidOrUnmeasuredBoundsCannotProduceAnInvalidLayerTransform() {
        for (invalid in listOf(
            Rect.Zero,
            Rect(0f, 0f, -1f, 10f),
            Rect(Float.NaN, 0f, 10f, 10f),
            Rect(0f, 0f, Float.POSITIVE_INFINITY, 10f),
        )) {
            assertNull(containerBoundsFrame(invalid, menu, 0.5f))
            assertNull(containerBoundsFrame(button, invalid, 0.5f))
        }
        assertNull(containerBoundsFrame(button, menu, Float.NaN))
    }

    @Test
    fun cornersKeepTheirPhysicalRadiusWhileBoundsAndShapeMorph() {
        for (progress in listOf(0f, 0.5f, 1f)) {
            val frame = containerBoundsFrame(button, menu, progress)!!
            val radius = containerCornerRadius(CornerRadius(20f), CornerRadius(28f), progress, frame.scaleX, frame.scaleY)
            assertEquals(20f + 8f * progress, radius.x * frame.scaleX, absoluteTolerance = 0.001f)
            assertEquals(20f + 8f * progress, radius.y * frame.scaleY, absoluteTolerance = 0.001f)
        }
    }

    @Test
    fun aButtonOfferIsConsumedOnceAndNavigationClearsAnUnusedOffer() {
        val stack = NavBackStack<NavKey>(Screen.Home)
        val state = NavigationState(Screen.Home, mutableStateOf(Screen.Home), mapOf(Screen.Home to stack))
        val containers = state.containers
        val origin = NavigationPopupOrigin(NavigationPopupSource(), button, button, CircleShape)
        containers.pendingPopup = origin
        assertSame(origin, containers.takePopupSource())
        assertNull(containers.takePopupSource())
        containers.pendingPopup = origin
        Navigator(state).navigate(Screen.Settings)
        assertNull(containers.takePopupSource())
    }
}
