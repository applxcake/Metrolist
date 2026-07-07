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

    // Authenticated and untokenized clients work fine for uploaded content
    private fun uploadedClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
        )

    // Unauthenticated clients are the fastest ones, but if they fail we have to resort to authenticated clients
    private fun defaultClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.ANDROID_VR_1_65_10,
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_SAFARI,
            YouTubeClient.WEB_REMIX,
        )

    // Explicit tracks can ONLY play for authenticated clients (logged in)
    private fun explicitClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
        )

    // From what I've observed, kids content needs to use tokenized clients to play properly
    private fun kidsClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.ANDROID_CREATOR,
            YouTubeClient.TVHTML5_DOWNGRADED,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            YouTubeClient.MOBILE,
        )

    // UNTESTED!!!
    private fun liveClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.MOBILE,
            YouTubeClient.TVHTML5_DOWNGRADED,
        )
}
