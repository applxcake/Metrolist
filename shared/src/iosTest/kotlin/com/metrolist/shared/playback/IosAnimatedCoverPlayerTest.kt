@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.playback

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.muted
import platform.AVFoundation.rate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IosAnimatedCoverPlayerTest {
    @Test
    fun coverIsMutedAndPauseStopsPlaybackWithoutDiscardingTheSurface() {
        val cover = IosAnimatedCoverPlayer("https://example.invalid/cover.mp4", emptyMap())
        try {
            assertTrue(cover.player.muted)
            cover.setPlaying(true)
            cover.setPlaying(false)
            assertEquals(0f, cover.player.rate)
            assertEquals(cover.player, cover.layer.player)
        } finally {
            cover.close()
        }
    }

    @Test
    fun disposalReleasesQueuedItemsAndCannotBeRestartedByLateLifecycleUpdates() {
        val cover = IosAnimatedCoverPlayer("https://example.invalid/cover.mp4", emptyMap())
        cover.setPlaying(true)
        cover.close()
        cover.setPlaying(true)
        cover.close()
        assertEquals(0f, cover.player.rate)
        assertTrue(cover.player.items().isEmpty())
        assertNull(cover.layer.player)
        assertFalse(cover.ready)
        assertFalse(cover.hasFailed(60_000L))
    }
}
