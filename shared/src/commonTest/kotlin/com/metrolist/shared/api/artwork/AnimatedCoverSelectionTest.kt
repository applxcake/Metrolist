package com.metrolist.shared.api.artwork

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnimatedCoverSelectionTest {
    @Test
    fun `prefers Spotify then falls back to Apple Music`() {
        assertEquals(
            "spotify",
            selectAnimatedCoverUrl(
                spotifyUrl = "spotify",
                appleMusicUrl = "apple",
                animatedCoversEnabled = true,
                reduceVisualEffects = false,
            ),
        )
        assertEquals(
            "apple",
            selectAnimatedCoverUrl(
                spotifyUrl = "spotify",
                appleMusicUrl = "apple",
                animatedCoversEnabled = true,
                reduceVisualEffects = false,
                failedUrls = setOf("spotify"),
            ),
        )
    }

    @Test
    fun `disables animated covers for accessibility or user preference`() {
        assertNull(
            selectAnimatedCoverUrl(
                spotifyUrl = "spotify",
                appleMusicUrl = "apple",
                animatedCoversEnabled = false,
                reduceVisualEffects = false,
            ),
        )
        assertNull(
            selectAnimatedCoverUrl(
                spotifyUrl = "spotify",
                appleMusicUrl = "apple",
                animatedCoversEnabled = true,
                reduceVisualEffects = true,
            ),
        )
    }
}
