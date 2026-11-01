package com.metrolist.shared.ui.menu

import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

class SecondaryClickTest {
    @Test
    fun secondaryMouseDownIsAcceptedWithoutAPrimaryButton() {
        val rightClick = event(secondary = true)
        val leftClick = event(primary = true)
        // Reproduce the desktop filter that prevented the old handler from seeing right-clicks.
        assertSame(
            leftClick.changes.single(),
            EventScope(rightClick, leftClick).detect { awaitFirstDown(pass = PointerEventPass.Initial) },
        )
        assertSame(rightClick.changes.single(), EventScope(rightClick).detect { awaitSecondaryDown() })
    }

    @Test
    fun ignoresOtherButtonsTouchMovementReleaseAndConsumedPresses() {
        val ignored =
            listOf(
                event(primary = true),
                event(type = PointerType.Touch),
                event(secondary = true, previousPressed = true),
                event(pressed = false, previousPressed = true),
                event(secondary = true).also { it.changes.single().consume() },
            )
        val rightClick = event(secondary = true)
        val scope = EventScope(*(ignored + rightClick).toTypedArray())

        assertSame(rightClick.changes.single(), scope.detect { awaitSecondaryDown() })
        assertEquals(ignored.size + 1, scope.eventsRead)
        ignored.dropLast(1).forEach { assertFalse(it.changes.single().isConsumed) }
    }

    // Compose exposes button state only through its internal platform-event constructor.
    @Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
    private fun event(
        primary: Boolean = false,
        secondary: Boolean = false,
        type: PointerType = PointerType.Mouse,
        pressed: Boolean = true,
        previousPressed: Boolean = false,
    ) = PointerEvent(
        changes =
            listOf(
                PointerInputChange(
                    id = PointerId(0),
                    uptimeMillis = 1L,
                    position = Offset(30f, 40f),
                    pressed = pressed,
                    previousUptimeMillis = 0L,
                    previousPosition = Offset(30f, 40f),
                    previousPressed = previousPressed,
                    isInitiallyConsumed = false,
                    type = type,
                ),
            ),
        buttons = PointerButtons(isPrimaryPressed = primary, isSecondaryPressed = secondary),
        keyboardModifiers = PointerKeyboardModifiers(),
        type =
            if (!pressed) {
                PointerEventType.Release
            } else if (previousPressed) {
                PointerEventType.Move
            } else {
                PointerEventType.Press
            },
        nativeEvent = null,
        button = null,
    )

    private class EventScope(
        vararg events: PointerEvent,
    ) : AwaitPointerEventScope {
        private val events = events.iterator()
        var eventsRead = 0
            private set
        override var currentEvent = PointerEvent(emptyList())
            private set
        override val size = IntSize(100, 100)
        override val density = 1f
        override val fontScale = 1f
        override val viewConfiguration: ViewConfiguration
            get() = error("These press detectors do not use timeouts or touch slop")

        fun detect(block: suspend AwaitPointerEventScope.() -> PointerInputChange): PointerInputChange {
            var completion: Result<PointerInputChange>? = null
            block.startCoroutine(
                this,
                object : Continuation<PointerInputChange> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result: Result<PointerInputChange>) {
                        completion = result
                    }
                },
            )
            return checkNotNull(completion).getOrThrow()
        }

        override suspend fun awaitPointerEvent(pass: PointerEventPass): PointerEvent {
            assertEquals(PointerEventPass.Initial, pass)
            check(events.hasNext()) { "Detector missed the secondary press" }
            eventsRead++
            return events.next().also { currentEvent = it }
        }
    }
}
