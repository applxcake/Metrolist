package com.metrolist.android.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicWidgetPolicyTest {
    @Test
    fun compactRowReservesTransportAndTextBeforeArtwork() {
        assertEquals(MusicWidgetLayout.CONTROLS, musicWidgetSizePolicy(279, 64, 1f).layout)
        assertEquals(MusicWidgetLayout.WIDE, musicWidgetSizePolicy(280, 64, 1f).layout)
        assertFalse(musicWidgetSizePolicy(331, 64, 1f).showArtwork)
        assertTrue(musicWidgetSizePolicy(332, 64, 1f).showArtwork)
        assertFalse(musicWidgetSizePolicy(400, 100, 2f).showArtwork)
        assertTrue(musicWidgetSizePolicy(428, 100, 2f).showArtwork)
    }

    @Test
    fun tallLayoutsRequireRoomForTheirControlsAndScaledText() {
        assertEquals(MusicWidgetLayout.WIDE, musicWidgetSizePolicy(378, 149, 1f).layout)
        assertEquals(MusicWidgetLayout.SQUARE, musicWidgetSizePolicy(377, 150, 1f).layout)
        assertEquals(MusicWidgetLayout.PLAYER, musicWidgetSizePolicy(378, 150, 1f).layout)
        assertEquals(MusicWidgetLayout.WIDE, musicWidgetSizePolicy(378, 173, 2f).layout)
        assertEquals(MusicWidgetLayout.PLAYER, musicWidgetSizePolicy(378, 174, 2f).layout)
        assertFalse(musicWidgetSizePolicy(176, 150, 1f).showArtwork)
        assertTrue(musicWidgetSizePolicy(194, 150, 1f).showArtwork)
        assertFalse(musicWidgetSizePolicy(287, 174, 2f).showArtwork)
    }
}
