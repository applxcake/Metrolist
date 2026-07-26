package com.metrolist.android.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LikedPlaylistNavigationTest {
    @Test
    fun recognizesLikedMusicPlaylistAliases() {
        listOf("liked", "LIKED", "LM", "VLLM", "LM:some-account").forEach { id ->
            assertTrue(id, id.isLikedMusicPlaylistId())
        }
    }

    @Test
    fun doesNotTreatOrdinaryPlaylistsAsLikedSongs() {
        listOf("PL123", "VLPL123", "LMX", "VLLMX").forEach { id ->
            assertFalse(id, id.isLikedMusicPlaylistId())
        }
    }
}
