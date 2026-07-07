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

    // Authenticated clients work for uploaded content; MWEB is a slower late fallback.
    private fun uploadedClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.MWEB,
        )

    // Unauthenticated clients are the fastest ones, but if they fail we have to resort to authenticated clients.
    private fun defaultClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.ANDROID_VR_1_65_10,
            YouTubeClient.ANDROID_VR_1_43_32,
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
        )

    // Explicit tracks can ONLY play for authenticated clients (logged in).
    private fun explicitClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.MWEB,
        )

    // Prefer clients that returned usable audio payloads for both sampled kids streams in the live matrix.
    private fun kidsClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.TVHTML5_SIMPLY,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            YouTubeClient.MWEB,
        )

    // Live probes are still sparse; prefer stable auth clients, then TV Simply and MWEB fallbacks.
    private fun liveClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.TVHTML5_SIMPLY,
            YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            YouTubeClient.MWEB,
        )
}
