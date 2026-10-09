/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.nextDesktopCrossfadeProgress
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopCrossfadeProgressTest {
    @Test
    fun pausesProgressUntilPlaybackResumesOrEnds() {
        assertEquals(0.4f, nextDesktopCrossfadeProgress(0.4f, 0.6f, isPlaying = false, hasEnded = false))
        assertEquals(0.6f, nextDesktopCrossfadeProgress(0.4f, 0.6f, isPlaying = true, hasEnded = false))
        assertEquals(1f, nextDesktopCrossfadeProgress(0.4f, 0.6f, isPlaying = false, hasEnded = true))
        assertEquals(1f, nextDesktopCrossfadeProgress(0.99f, 0.99f, isPlaying = true, hasEnded = true))
    }
}
