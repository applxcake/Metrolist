package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PlaybackClientCatalogTest {
    @Test
    fun catalogContainsEveryEnabledPlaybackClientOnce() {
        val enabledPlaybackManifests =
            PlaybackClientCatalog.manifests.filter {
                it.selectionMode !in setOf(ClientSelectionMode.API_ONLY, ClientSelectionMode.DISABLED)
            }

        assertEquals(enabledPlaybackManifests, PlaybackClientCatalog.options.map { it.manifest })
        assertEquals(
            PlaybackClientCatalog.manifests.size,
            PlaybackClientCatalog.manifests
                .map { it.id }
                .distinct()
                .size,
        )
        assertEquals(
            PlaybackClientCatalog.manifests.size,
            PlaybackClientCatalog.manifests
                .map { it.client }
                .distinct()
                .size,
        )
        assertTrue(PlaybackClientCatalog.manifests.any { it.lifecycle == ClientLifecycle.CANARY })
        assertTrue(PlaybackClientCatalog.manifests.any { it.lifecycle == ClientLifecycle.UNRELEASED })
        assertTrue(PlaybackClientCatalog.options.count { it.client.useSabr } >= 8)
    }

    @Test
    fun downgradedTvIncludesSignatureTimestampRequiredByPlayer() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5_DOWNGRADED"))

        assertTrue(manifest.client.useSignatureTimestamp)
        assertTrue(manifest.request.signatureTimestamp)
        assertEquals(ClientSelectionMode.AUTOMATIC, manifest.selectionMode)
    }

    @Test
    fun embeddedWebUsesPerVideoHostFlagsAsAnAutomaticAgeGateFallback() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_EMBEDDED_PLAYER"))

        assertEquals(ClientSelectionMode.AUTOMATIC, manifest.selectionMode)
        assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.normal)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.ageRestricted)
        assertTrue(manifest.request.encryptedHostFlags)
        assertEquals(WebViewRequirement.NONE, manifest.request.webView)
    }

    @Test
    fun webSabrReservesVideoBoundTokenForGvs() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))

        assertEquals(PoTokenRequirement.NONE, manifest.poTokens.player.requirement)
        assertEquals(PoTokenRequirement.REQUIRED, manifest.poTokens.gvs.requirement)
        assertEquals(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL), manifest.poTokens.gvs.providers)
    }

    @Test
    fun overrideSelectsOnlyRequestedClient() {
        val clients =
            ContentAwareFallbackStrategy().resolveClients(
                ContentHints(playbackClientOverrideId = "ANDROID_VR_SABR"),
            )

        assertEquals(listOf(YouTubeClient.ANDROID_VR_SABR), clients)
        assertTrue(clients.single().useSabr)
    }

    @Test
    fun signedOutSelectionRejectsLoginRequiredClients() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(isExplicit = true),
                    authenticated = false,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                ),
            )

        assertFalse(selection.candidates.any { it.manifest?.id == "WEB_CREATOR" })
        assertTrue(selection.rejected.any { it.manifest.id == "WEB_CREATOR" && "login required" in it.reasons })
    }

    @Test
    fun webBotGuardNeverUnlocksAndroidAttestationProfiles() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(playbackClientOverrideId = "ANDROID_SABR"),
                    authenticated = false,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                ),
            )

        assertTrue(selection.candidates.isEmpty())
        assertTrue(
            selection.rejected
                .single()
                .reasons
                .any { "PO-token provider unavailable" in it },
        )
    }

    @Test
    fun signedOutWithoutTokenProviderRetainsTokenlessFallbacks() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(),
                    authenticated = false,
                ),
            )
        val ids = selection.candidates.mapNotNull { it.manifest?.id }

        assertTrue("VISIONOS" in ids)
        assertTrue("ANDROID_VR_1_65_10" in ids)
        assertTrue("TVHTML5" in ids)
        assertFalse("WEB_REMIX" in ids)
        assertFalse("WEB_SABR" in ids)
    }

    @Test
    fun videoRequestsRejectAudioOnlySabrProfiles() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(wantVideo = true),
                    authenticated = false,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                ),
            )

        assertTrue(selection.candidates.none { it.client.useSabr })
        assertTrue(selection.rejected.any { it.manifest.client.useSabr })
    }

    @Test
    fun sabrPreferenceMovesSabrAheadOfDirectProfiles() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(),
                    authenticated = false,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    transportPreference = PlaybackTransportPreference.SABR,
                ),
            )

        assertTrue(
            selection.candidates
                .first()
                .client.useSabr,
        )
    }

    @Test
    fun livePlaybackPrefersHlsCapableProfiles() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(isLive = true),
                    authenticated = false,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    transportPreference = PlaybackTransportPreference.HLS,
                ),
            )

        assertTrue(PlaybackTransport.HLS in checkNotNull(selection.candidates.first().manifest).transports)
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
        val cooledFirst =
            strategy
                .selectClients(request)
                .candidates
                .first()
                .manifest
                ?.id

        assertNotEquals(originalFirst, cooledFirst)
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

    @Test
    fun provenSpecialistsOnlyJoinTheirApplicableAutomaticPaths() {
        val strategy = ContentAwareFallbackStrategy()
        val normalSignedOut = strategy.selectClients(ClientSelectionRequest(ContentHints(), authenticated = false))
        val kidsSignedOut =
            strategy.selectClients(
                ClientSelectionRequest(ContentHints(isKidsContent = true), authenticated = false),
            )
        val normalWithWebToken =
            strategy.selectClients(
                ClientSelectionRequest(
                    ContentHints(),
                    authenticated = false,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                ),
            )

        assertFalse(normalSignedOut.candidates.any { it.manifest?.id == "WEB_KIDS" })
        assertTrue(kidsSignedOut.candidates.any { it.manifest?.id == "WEB_KIDS" })
        assertFalse(normalSignedOut.candidates.any { it.manifest?.id == "MWEB" })
        assertTrue(normalWithWebToken.candidates.any { it.manifest?.id == "MWEB" })
        assertFalse(normalWithWebToken.candidates.any { it.manifest?.id == "MWEB_SABR" })
        assertFalse(normalWithWebToken.candidates.any { it.manifest?.id == "WEB_SABR" })
        assertFalse(normalWithWebToken.candidates.any { it.manifest?.id == "WEB_REMIX_SABR" })
    }
    @Test
    fun webpageAttestationUnlocksValidatedWebSabrProfiles() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    ContentHints(),
                    authenticated = true,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION),
                ),
            )
        val ids = selection.candidates.mapNotNull { it.manifest?.id }.toSet()

        assertTrue("WEB_REMIX_SABR" in ids)
        assertTrue("WEB_SABR" in ids)
        assertTrue("MWEB_SABR" in ids)
        assertTrue("WEB_SAFARI_SABR" in ids)
        assertTrue("TVHTML5_SIMPLY_SABR" in ids)
    }
}
