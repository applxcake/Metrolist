package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints

class ContentAwareFallbackStrategy : ClientFallbackStrategy {
    override fun resolveClients(hints: ContentHints): List<YouTubeClient> =
        when {
            hints.isUploaded == true -> uploadedClients()
            hints.isLive == true -> liveClients()
            hints.isKidsContent == true -> kidsClients()
            hints.isExplicit == true -> explicitClients()
            else -> defaultClients()
        }

    private fun uploadedClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.WEB_REMIX,
        )

    private fun defaultClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.ANDROID_VR_1_43_32,
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
        )

    private fun explicitClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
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
