package com.metrolist.shared.ui.utils

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import kotlinx.coroutines.test.runTest
import java.awt.event.InputEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import java.awt.event.KeyEvent as AwtKeyEvent

@OptIn(InternalComposeUiApi::class)
class DesktopArrowScrollTest {
    @Test
    fun nestedShelfRoutesVerticalArrowsToPageAndHorizontalArrowsToShelf() =
        runTest {
            var pageOffset = 0f
            var shelfOffset = 0f
            val page =
                ScrollableState { delta ->
                    pageOffset += delta
                    delta
                }
            val shelf =
                ScrollableState { delta ->
                    shelfOffset += delta
                    delta
                }
            for (key in listOf(AwtKeyEvent.VK_RIGHT, AwtKeyEvent.VK_DOWN, AwtKeyEvent.VK_DOWN, AwtKeyEvent.VK_UP)) {
                val event = event(key)
                assertTrue(
                    handleDesktopArrowScroll(event, shelf, true, false, 48f, backgroundScope) ||
                        handleDesktopArrowScroll(event, page, false, false, 48f, backgroundScope),
                )
                testScheduler.runCurrent()
            }
            assertEquals(48f, shelfOffset)
            assertEquals(48f, pageOffset)
            assertFalse(handleDesktopArrowScroll(event(AwtKeyEvent.VK_LEFT), page, false, false, 48f, backgroundScope))
        }

    @Test
    fun heldArrowsScrollRepeatedlyAndStayConsumedAtBothBoundaries() =
        runTest {
            var offset = 0f
            val state =
                ScrollableState { delta ->
                    val previous = offset
                    offset = (offset + delta).coerceIn(0f, 100f)
                    offset - previous
                }
            for ((key, expected) in listOf(AwtKeyEvent.VK_DOWN to 100f, AwtKeyEvent.VK_UP to 0f)) {
                repeat(5) {
                    assertTrue(handleDesktopArrowScroll(event(key), state, false, false, 48f, backgroundScope))
                    testScheduler.runCurrent()
                }
                assertEquals(expected, offset)
            }
        }

    @Test
    fun rtlReversesShelfArrowsButNotPageArrowsAndScalesStep() =
        runTest {
            var offset = 0f
            val state =
                ScrollableState { delta ->
                    offset += delta
                    delta
                }
            for ((key, horizontal, expected) in listOf(
                Triple(AwtKeyEvent.VK_LEFT, true, 60f),
                Triple(AwtKeyEvent.VK_RIGHT, true, 0f),
                Triple(AwtKeyEvent.VK_DOWN, false, 60f),
                Triple(AwtKeyEvent.VK_UP, false, 0f),
            )) {
                assertTrue(handleDesktopArrowScroll(event(key), state, horizontal, true, 60f, backgroundScope))
                testScheduler.runCurrent()
                assertEquals(expected, offset)
            }
        }

    @Test
    fun modifiedArrowsKeyReleasesAndOtherKeysRemainAvailableToControls() =
        runTest {
            val state = ScrollableState { error("Unexpected scrolling") }
            for (horizontal in listOf(false, true)) {
                for (key in listOf(AwtKeyEvent.VK_LEFT, AwtKeyEvent.VK_RIGHT, AwtKeyEvent.VK_UP, AwtKeyEvent.VK_DOWN)) {
                    for (modifier in listOf(
                        InputEvent.CTRL_DOWN_MASK,
                        InputEvent.META_DOWN_MASK,
                        InputEvent.ALT_DOWN_MASK,
                        InputEvent.SHIFT_DOWN_MASK,
                    )) {
                        assertFalse(handleDesktopArrowScroll(event(key, modifier), state, horizontal, false, 48f, backgroundScope))
                    }
                    assertFalse(handleDesktopArrowScroll(event(key, release = true), state, horizontal, false, 48f, backgroundScope))
                }
                for (key in listOf(AwtKeyEvent.VK_TAB, AwtKeyEvent.VK_SPACE, AwtKeyEvent.VK_ENTER, AwtKeyEvent.VK_PAGE_DOWN)) {
                    assertFalse(handleDesktopArrowScroll(event(key), state, horizontal, false, 48f, backgroundScope))
                }
            }
            testScheduler.runCurrent()
        }

    private fun event(
        key: Int,
        modifiers: Int = 0,
        release: Boolean = false,
    ): KeyEvent =
        KeyEvent(
            key = Key(key),
            type = if (release) KeyEventType.KeyUp else KeyEventType.KeyDown,
            isCtrlPressed = modifiers and InputEvent.CTRL_DOWN_MASK != 0,
            isMetaPressed = modifiers and InputEvent.META_DOWN_MASK != 0,
            isAltPressed = modifiers and InputEvent.ALT_DOWN_MASK != 0,
            isShiftPressed = modifiers and InputEvent.SHIFT_DOWN_MASK != 0,
        )
}
