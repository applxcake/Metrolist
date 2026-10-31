package com.metrolist.desktop.state

import com.metrolist.desktop.state.app.PlayerPanelState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerPanelStateTest {
    @Test
    fun wideLayoutAllowsOpeningAndClosingEitherPanelIndependently() {
        for (lyricsFirst in listOf(false, true)) {
            val panels = PlayerPanelState().apply { canShowBoth = true }
            if (lyricsFirst) {
                panels.showLyrics = true
                panels.showQueue = true
            } else {
                panels.showQueue = true
                panels.showLyrics = true
            }
            assertTrue(panels.showQueue)
            assertTrue(panels.showLyrics)

            panels.showQueue = false
            assertTrue(panels.showLyrics)
            panels.showQueue = true
            panels.showLyrics = false
            assertTrue(panels.showQueue)
        }
    }

    @Test
    fun narrowLayoutSwitchesToTheNewlyOpenedPanel() {
        val panels = PlayerPanelState()
        panels.showQueue = true
        panels.showLyrics = true
        assertFalse(panels.showQueue)
        assertTrue(panels.showLyrics)

        panels.showQueue = true
        assertTrue(panels.showQueue)
        assertFalse(panels.showLyrics)
    }

    @Test
    fun narrowingKeepsTheMostRecentlyOpenedPanelAndWideningAllowsBothAgain() {
        for (lyricsLast in listOf(false, true)) {
            val panels = PlayerPanelState().apply { canShowBoth = true }
            panels.showLyrics = !lyricsLast
            panels.showQueue = true
            if (lyricsLast) panels.showLyrics = true

            panels.canShowBoth = false
            if (lyricsLast) {
                assertTrue(panels.showLyrics)
                assertFalse(panels.showQueue)
            } else {
                assertTrue(panels.showQueue)
                assertFalse(panels.showLyrics)
            }

            panels.canShowBoth = true
            panels.showQueue = true
            panels.showLyrics = true
            assertTrue(panels.showQueue)
            assertTrue(panels.showLyrics)
        }
    }

    @Test
    fun narrowingAfterClosingTheNewestPanelKeepsTheRemainingPanel() {
        for (closeLyrics in listOf(false, true)) {
            val panels = PlayerPanelState().apply { canShowBoth = true }
            panels.showLyrics = !closeLyrics
            panels.showQueue = true
            if (closeLyrics) {
                panels.showLyrics = true
                panels.showLyrics = false
            } else {
                panels.showQueue = false
            }

            panels.canShowBoth = false
            if (closeLyrics) assertTrue(panels.showQueue) else assertTrue(panels.showLyrics)
        }
    }
}
