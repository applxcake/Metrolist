package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.strategy.ContentAwareFallbackStrategy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YouTubeClientInventoryTest {
    @Test
    fun suiteDiscoversEveryDeclaredYouTubeClientProfile() {
        val clients = LiveInnerTubeSuite.allYouTubeClients()

        assertTrue(clients.size >= 10, "Expected the live suite to discover all active YouTubeClient companion profiles")
        assertEquals(clients.size, clients.map { it.propertyName }.distinct().size, "Client property names must be unique")

        val duplicateProfiles =
            clients
                .groupBy { profileKey(it) }
                .filterValues { it.size > 1 }
        assertTrue(
            duplicateProfiles.isEmpty(),
            "Each YouTubeClient profile should be distinguishable. Duplicates: $duplicateProfiles",
        )
    }

    @Test
    fun fallbackStrategyReferencesOnlyDeclaredYouTubeClients() {
        val knownClients = LiveInnerTubeSuite.allYouTubeClients().map { it.client }.toSet()
        val strategy = ContentAwareFallbackStrategy()
        val strategyClients =
            listOf(
                ContentHints(),
                ContentHints(isExplicit = true),
                ContentHints(isUploaded = true),
                ContentHints(isKidsContent = true),
                ContentHints(isLive = true),
            ).flatMap(strategy::resolveClients)

        val unknownClients = strategyClients.filterNot { it in knownClients }
        assertTrue(
            unknownClients.isEmpty(),
            "Fallback strategy references clients that are not declared on YouTubeClient: $unknownClients",
        )
    }

    @Test
    fun explicitPlaybackTriesDirectClientBeforeAuthenticatedClients() {
        val clients = ContentAwareFallbackStrategy().resolveClients(ContentHints(isExplicit = true))

        assertEquals(YouTubeClient.VISIONOS, clients.first())
        assertTrue(YouTubeClient.TVHTML5 in clients)
        assertTrue(YouTubeClient.WEB_REMIX in clients)
        assertTrue(clients.indexOf(YouTubeClient.WEB_REMIX) < clients.indexOf(YouTubeClient.TVHTML5))
    }

    private fun profileKey(case: LiveInnerTubeSuite.ClientCase): String =
        listOf(
            case.client.clientName,
            case.client.clientVersion,
            case.client.clientId,
            case.client.userAgent,
            case.client.friendlyName.orEmpty(),
            case.client.isEmbedded.toString(),
        ).joinToString("|")
}
