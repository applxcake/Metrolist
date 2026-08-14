package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.youtube.extraction.models.ContentHints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PlaybackClientStrategyTest {
    @Test
    fun overrideCanProbeWithoutDeclaredTokenProvider() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(playbackClientOverrideId = "WEB_SABR"),
                    authenticated = true,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    webViewAvailable = true,
                ),
            )

        assertEquals(listOf("WEB_SABR"), selection.candidates.mapNotNull { it.manifest?.id })
        assertTrue(
            selection.candidates
                .single()
                .reasons
                .any { "GVS PO-token provider unavailable" in it },
        )
    }

    @Test
    fun excludedOverrideFallsBackToAutomaticCandidates() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(playbackClientOverrideId = "MWEB"),
                    authenticated = true,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    webViewAvailable = true,
                    excludedClients = setOf("MWEB__po", "MWEB"),
                ),
            )

        assertTrue(selection.candidates.isNotEmpty())
        assertTrue(selection.candidates.none { it.manifest?.id == "MWEB" })
        assertTrue(selection.rejected.any { it.manifest.id == "MWEB" })
    }

    @Test
    fun automaticSelectionExcludesPageBoundSabrProbes() {
        val selectedIds =
            ContentAwareFallbackStrategy()
                .selectClients(
                    ClientSelectionRequest(
                        hints = ContentHints(),
                        authenticated = true,
                        availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                        webViewAvailable = true,
                    ),
                ).candidates
                .mapNotNull { it.manifest?.id }

        assertTrue(selectedIds.none { it in setOf("WEB_SABR", "TVHTML5_SIMPLY_SABR", "MWEB_SABR", "WEB_SAFARI_SABR") })
        assertTrue(selectedIds.indexOf("WEB_REMIX") < selectedIds.indexOf("WEB_REMIX_SABR"))
    }

    @Test
    fun automaticSelectionRanksEveryNonSabrClientBeforeSabr() {
        val candidates =
            ContentAwareFallbackStrategy()
                .selectClients(
                    ClientSelectionRequest(
                        hints = ContentHints(),
                        authenticated = true,
                        availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                        webViewAvailable = true,
                    ),
                ).candidates
        val firstSabrIndex = candidates.indexOfFirst { it.client.useSabr }

        assertTrue(firstSabrIndex > 0)
        assertTrue(candidates.take(firstSabrIndex).none { it.client.useSabr })
        assertTrue(candidates.drop(firstSabrIndex).all { it.client.useSabr })
        assertTrue(
            candidates.indexOfFirst { it.manifest?.id == "TVHTML5_SIMPLY" } <
                candidates.indexOfFirst { it.manifest?.id == "ANDROID_VR_SABR" },
        )
    }

    @Test
    fun legacyProfileExclusionFallsBackFromOverride() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("ANDROID_VR_SABR"))
        val legacyNoPoProfile = PlaybackClientCatalog.profileIds(manifest, usedPoToken = false).single { "__" !in it }
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(playbackClientOverrideId = manifest.id),
                    authenticated = true,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    excludedClients = setOf(legacyNoPoProfile),
                ),
            )

        assertTrue(selection.candidates.isNotEmpty())
        assertTrue(selection.candidates.none { it.manifest?.id == manifest.id })
        assertTrue(selection.rejected.any { it.manifest.id == manifest.id })
    }

    @Test
    fun repeatedMediaFailuresPutAClientOnCooldown() {
        var nowMs = 1_000L
        val healthTracker = ClientHealthTracker { nowMs }
        val strategy = ContentAwareFallbackStrategy(healthTracker)
        val request = ClientSelectionRequest(ContentHints(), authenticated = false)
        val originalFirst =
            checkNotNull(
                strategy
                    .selectClients(request)
                    .candidates
                    .first()
                    .manifest
                    ?.id,
            )

        healthTracker.recordFailure(originalFirst, ClientFailureKind.MEDIA_FAILURE)
        healthTracker.recordFailure(originalFirst, ClientFailureKind.MEDIA_FAILURE)

        assertNotEquals(
            originalFirst,
            strategy
                .selectClients(request)
                .candidates
                .first()
                .manifest
                ?.id,
        )
        nowMs += 2 * 60 * 1000L + 1L
        assertTrue(healthTracker.scoreAdjustment(originalFirst) > -1_000)
    }

    @Test
    fun clientFailuresStayScopedToContentAndAuthenticationState() {
        val tracker = ClientHealthTracker { 1_000L }
        val normalSignedOut = ClientHealthScope.from(ContentHints(), authenticated = false)
        val kidsSignedOut = ClientHealthScope.from(ContentHints(isKidsContent = true), authenticated = false)
        val normalSignedIn = ClientHealthScope.from(ContentHints(), authenticated = true)

        tracker.recordFailure("TVHTML5", ClientFailureKind.PLAYABILITY, normalSignedOut)
        tracker.recordFailure("TVHTML5", ClientFailureKind.PLAYABILITY, normalSignedOut)

        assertTrue(tracker.scoreAdjustment("TVHTML5", normalSignedOut) < -1_000)
        assertEquals(0, tracker.scoreAdjustment("TVHTML5", kidsSignedOut))
        assertEquals(0, tracker.scoreAdjustment("TVHTML5", normalSignedIn))
    }
}
