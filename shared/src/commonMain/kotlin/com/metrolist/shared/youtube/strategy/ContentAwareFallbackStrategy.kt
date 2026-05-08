package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints

class ContentAwareFallbackStrategy : ClientFallbackStrategy {
    override fun resolveClients(hints: ContentHints): List<YouTubeClient> =
        when {
            hints.isLive == true -> liveClients()
            hints.isKidsContent == true -> kidsClients()
            hints.isExplicit == true -> explicitClients()
            else -> defaultClients()
        }

    private fun defaultClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.ANDROID_VR_1_43_32,
            YouTubeClient.IOS,
            YouTubeClient.WEB_SAFARI,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.MOBILE,
            YouTubeClient.TVHTML5_DOWNGRADED,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
        )

    private fun explicitClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            YouTubeClient.IOS,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.MOBILE,
            YouTubeClient.WEB_SAFARI,
            YouTubeClient.TVHTML5_DOWNGRADED,
            YouTubeClient.ANDROID_CREATOR,
            YouTubeClient.ANDROID_VR_1_43_32,
        )

    private fun kidsClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.IOS,
            YouTubeClient.ANDROID_CREATOR,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.MOBILE,
            YouTubeClient.WEB_SAFARI,
            YouTubeClient.TVHTML5_DOWNGRADED,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
        )

    private fun liveClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.IOS,
            YouTubeClient.MOBILE,
            YouTubeClient.WEB_SAFARI,
            YouTubeClient.TVHTML5_DOWNGRADED,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.TVHTML5,
        )
}
