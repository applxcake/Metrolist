package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import kotlin.test.Test
import kotlin.test.assertEquals

class AboutArtistViewModelTest {
    @Test
    fun artistPhotosMergeGalleryAndFallbackSources() {
        assertEquals(
            listOf("gallery", "fallback"),
            mergeLastFmArtistPhotos(
                listOf("gallery", "", "https://example.com/$LASTFM_PLACEHOLDER_HASH.jpg"),
                listOf("gallery", "fallback"),
            ),
        )
    }
}
