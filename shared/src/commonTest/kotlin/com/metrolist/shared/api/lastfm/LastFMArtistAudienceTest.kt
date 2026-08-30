package com.metrolist.shared.api.lastfm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class LastFMArtistAudienceTest {
    @Test
    fun extractsGalleryPhotosFromCurrentImageHost() {
        val url = "https://lastfm-img.freetls.fastly.net/i/u/300x300/abc123.jpg"

        assertEquals(
            listOf("https://lastfm-img.freetls.fastly.net/i/u/ar0/abc123.jpg"),
            LastFM.extractGalleryPhotos("""<li class="image-list-item"><img src="$url"></li>"""),
        )
    }

    @Test
    fun parsesApiDataAndFallsBackToScrapedData() {
        val info =
            Json
                .parseToJsonElement(
                    """{"tags":{"tag":[{"name":"pop"},{"name":"dance"}]},"stats":{"listeners":"123"}}""",
                ).jsonObject

        assertEquals(
            LastFM.ArtistAudience(listOf("pop", "dance"), "123"),
            LastFM.parseArtistAudience(info, LastFM.ScrapedArtistPage(tags = listOf("fallback"), listeners = "456")),
        )
        assertEquals(
            LastFM.ArtistAudience(listOf("fallback"), "456"),
            LastFM.parseArtistAudience(null, LastFM.ScrapedArtistPage(tags = listOf("fallback"), listeners = "456")),
        )
    }
}
