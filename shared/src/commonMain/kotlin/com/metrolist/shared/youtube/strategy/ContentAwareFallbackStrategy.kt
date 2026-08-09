package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints

class ContentAwareFallbackStrategy : ClientFallbackStrategy {
    override fun resolveClients(hints: ContentHints): List<YouTubeClient> {
        hints.playbackClientOverrideId?.let(PlaybackClientCatalog::find)?.let { return listOf(it.client) }
        return when {
            hints.isUploaded == true -> uploadedClients()
            hints.isLive == true -> liveClients()
            hints.isKidsContent == true -> kidsClients()
            hints.isExplicit == true -> explicitClients()
            else -> defaultClients()
        }
    }

    // TVHTML5 is typically the fastest authenticated playback client; web clients remain fallback.
    private fun uploadedClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
        )

    // Unauthenticated clients are the fastest ones, but if they fail we have to resort to authenticated clients.
    private fun defaultClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.ANDROID_VR_1_65_10,
            YouTubeClient.ANDROID_VR_1_43_32,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.TVHTML5,
            YouTubeClient.TVHTML5_SIMPLY,
        )

    // Some explicit tracks remain playable through the direct visionOS profile even when the
    // signed-in account is not age-verified. Authenticated clients cover stricter restrictions.
    private fun explicitClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.TVHTML5,
        )

    // Prefer clients that returned usable audio payloads for both sampled kids streams in the live matrix.
    private fun kidsClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.TVHTML5_SIMPLY,
            YouTubeClient.WEB_CREATOR,
        )

    // Live probes are still sparse; prefer fast/stable auth clients, then the recovered TV Simply fallback.
    private fun liveClients(): List<YouTubeClient> =
        listOf(
            YouTubeClient.TVHTML5,
            YouTubeClient.WEB_REMIX,
            YouTubeClient.WEB_CREATOR,
            YouTubeClient.TVHTML5_SIMPLY,
        )
}
