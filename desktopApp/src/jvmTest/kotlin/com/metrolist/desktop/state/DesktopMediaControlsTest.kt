package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.DesktopMediaControls
import com.metrolist.desktop.state.playback.desktopMediaControls
import com.metrolist.shared.model.RepeatMode
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopMediaControlsTest {
    @Test
    fun controlsRespectTrackLoadingGuestAndQueueBoundaries() {
        fun controls(
            track: Boolean = true,
            loading: Boolean = false,
            guest: Boolean = false,
            index: Int = 0,
            position: Long = 0L,
            repeat: RepeatMode = RepeatMode.OFF,
            autoplay: Boolean = false,
        ) = desktopMediaControls(track, loading, guest, 2, index, position, repeat, autoplay)
        assertEquals(DesktopMediaControls(), controls(track = false))
        assertEquals(DesktopMediaControls(), controls(loading = true))
        assertEquals(DesktopMediaControls(), controls(guest = true))
        assertEquals(DesktopMediaControls(true, false, true), controls())
        assertEquals(DesktopMediaControls(true, true, false), controls(index = 1))
        assertEquals(DesktopMediaControls(true, true, true), controls(index = 1, repeat = RepeatMode.ALL))
        assertEquals(DesktopMediaControls(true, true, true), controls(index = 1, autoplay = true))
        assertEquals(DesktopMediaControls(true, true, true), controls(position = 4_000L))
    }
}
