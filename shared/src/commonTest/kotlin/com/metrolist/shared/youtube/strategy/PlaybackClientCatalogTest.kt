package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackClientCatalogTest {
    @Test
    fun catalogContainsEveryEnabledPlaybackClientOnce() {
        val expected =
            setOf(
                YouTubeClient.VISIONOS,
                YouTubeClient.ANDROID_VR_1_65_10,
                YouTubeClient.ANDROID_VR_NO_AUTH,
                YouTubeClient.ANDROID_VR_1_61_48,
                YouTubeClient.ANDROID_VR_1_43_32,
                YouTubeClient.WEB_REMIX,
                YouTubeClient.WEB_CREATOR,
                YouTubeClient.TVHTML5,
                YouTubeClient.TVHTML5_SIMPLY,
                YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
                YouTubeClient.ANDROID_SABR,
                YouTubeClient.ANDROID_NO_SDK_SABR,
                YouTubeClient.ANDROID_VR_SABR,
                YouTubeClient.VISIONOS_SABR,
                YouTubeClient.TVHTML5_SIMPLY_SABR,
                YouTubeClient.WEB_REMIX_SABR,
            )

        assertEquals(expected, PlaybackClientCatalog.options.map { it.client }.toSet())
        assertEquals(
            PlaybackClientCatalog.options.size,
            PlaybackClientCatalog.options
                .map { it.id }
                .distinct()
                .size,
        )
        assertEquals(6, PlaybackClientCatalog.options.count { it.client.useSabr })
    }

    @Test
    fun overrideSelectsOnlyRequestedClient() {
        val clients =
            ContentAwareFallbackStrategy().resolveClients(
                ContentHints(playbackClientOverrideId = "ANDROID_SABR"),
            )

        assertEquals(listOf(YouTubeClient.ANDROID_SABR), clients)
        assertTrue(clients.single().useSabr)
    }
}
