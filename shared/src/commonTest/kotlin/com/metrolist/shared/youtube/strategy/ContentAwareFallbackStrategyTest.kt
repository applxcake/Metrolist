package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints
import kotlin.test.Test
import kotlin.test.assertEquals

class ContentAwareFallbackStrategyTest {
    private val strategy = ContentAwareFallbackStrategy()

    @Test
    fun explicitContentPrefersLoggedInCreatorClientFirst() {
        val clients = strategy.resolveClients(ContentHints(isExplicit = true))

        assertEquals(
            listOf(
                YouTubeClient.TVHTML5,
                YouTubeClient.WEB_CREATOR,
                YouTubeClient.WEB_REMIX,
                YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
                YouTubeClient.MOBILE,
                YouTubeClient.WEB_SAFARI,
                YouTubeClient.TVHTML5_DOWNGRADED,
                YouTubeClient.ANDROID_CREATOR,
            ),
            clients,
        )
    }
}
