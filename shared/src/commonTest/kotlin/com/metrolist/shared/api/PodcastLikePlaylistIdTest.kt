package com.metrolist.shared.api

import kotlin.test.Test
import kotlin.test.assertEquals

class PodcastLikePlaylistIdTest {
    @Test
    fun convertsPodcastBrowseAliasToCanonicalPlaylistId() {
        assertEquals("PLQW1xH7ijwLt8YHEYoX5mptTG89Sp6y42", podcastLikePlaylistId("MPSPPLQW1xH7ijwLt8YHEYoX5mptTG89Sp6y42"))
    }

    @Test
    fun keepsCanonicalPlaylistId() {
        assertEquals("PLQW1xH7ijwLt8YHEYoX5mptTG89Sp6y42", podcastLikePlaylistId("PLQW1xH7ijwLt8YHEYoX5mptTG89Sp6y42"))
    }
}
