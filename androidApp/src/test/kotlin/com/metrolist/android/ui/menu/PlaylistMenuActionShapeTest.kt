package com.metrolist.android.ui.menu

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistMenuActionShapeTest {
    @Test
    fun `single action has outside corners on both sides`() {
        assertEquals(PlaylistActionCardPosition.SINGLE, playlistActionCardPosition(0, 1))
    }

    @Test
    fun `two actions use first and last positions`() {
        assertEquals(
            listOf(PlaylistActionCardPosition.FIRST, PlaylistActionCardPosition.LAST),
            List(2) { playlistActionCardPosition(it, 2) },
        )
    }

    @Test
    fun `three actions include a middle position`() {
        assertEquals(
            listOf(
                PlaylistActionCardPosition.FIRST,
                PlaylistActionCardPosition.MIDDLE,
                PlaylistActionCardPosition.LAST,
            ),
            List(3) { playlistActionCardPosition(it, 3) },
        )
    }
}
