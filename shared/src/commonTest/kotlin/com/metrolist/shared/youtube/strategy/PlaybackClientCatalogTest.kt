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
        assertTrue(PlaybackClientCatalog.options.count { it.client.useSabr } >= 6)
        assertTrue(PlaybackClientCatalog.options.all { "2026-08-13" in it.manifest.evidence.joinToString() })
    }

    @Test
    fun downgradedTvIncludesSignatureTimestampRequiredByPlayer() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5_DOWNGRADED"))

        assertTrue(manifest.client.useSignatureTimestamp)
        assertTrue(manifest.request.signatureTimestamp)
        assertEquals(ClientSelectionMode.AUTOMATIC, manifest.selectionMode)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.normal)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.kids)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.ageRestricted)
    }

    @Test
    fun embeddedWebIsAProbeOnlyNormalAndKidsClient() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_EMBEDDED_PLAYER"))

        assertEquals(ClientSelectionMode.PROBE_ONLY, manifest.selectionMode)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.normal)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.kids)
        assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.ageRestricted)
        assertTrue(manifest.request.encryptedHostFlags)
        assertEquals(WebViewRequirement.NONE, manifest.request.webView)
    }

    @Test
    fun zeroPassBenchmarkProfilesAreDisabled() {
        val disabledIds =
            setOf(
                "TVHTML5",
                "WEB_SAFARI",
                "VISIONOS_SABR",
                "TVHTML5_SABR",
                "ANDROID",
                "ANDROID_SABR",
                "IOS",
                "IOS_SABR",
                "IPADOS",
                "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                "ANDROID_MUSIC",
                "ANDROID_CREATOR",
            )

        assertTrue(disabledIds.none { PlaybackClientCatalog.findManifest(it) != null })
        assertTrue(disabledIds.none { PlaybackClientCatalog.find(it) != null })
    }

    @Test
    fun directMwebIsTokenRequiredAndProbeOnly() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("MWEB"))

        assertEquals(ClientLifecycle.EXPERIMENTAL, manifest.lifecycle)
        assertEquals(ClientSelectionMode.PROBE_ONLY, manifest.selectionMode)
        assertEquals(PoTokenRequirement.REQUIRED, manifest.poTokens.gvs.requirement)
        assertEquals(
            setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL),
            manifest.poTokens.gvs.providers,
        )
        assertFalse(manifest.poTokens.gvs.premiumMayBypass)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.normal)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.kids)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.ageRestricted)
    }

    @Test
    fun webSabrReservesVideoBoundTokenForGvs() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))

        assertEquals(PoTokenRequirement.NONE, manifest.poTokens.player.requirement)
        assertEquals(PoTokenRequirement.REQUIRED, manifest.poTokens.gvs.requirement)
        assertEquals(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL), manifest.poTokens.gvs.providers)
    }

    @Test
    fun protectionGatedWebSabrProfilesAreAutomaticOnlyWithCompatibleAttestation() {
        val gatedIds = setOf("WEB_SABR", "TVHTML5_SIMPLY_SABR", "MWEB_SABR", "WEB_SAFARI_SABR")

        gatedIds.forEach { id ->
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest(id))
            assertEquals(ClientSelectionMode.AUTOMATIC, manifest.selectionMode)
            assertEquals(PoTokenRequirement.REQUIRED, manifest.poTokens.gvs.requirement)
            assertEquals(
                setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL),
                manifest.poTokens.gvs.providers,
            )
            assertFalse(manifest.poTokens.gvs.premiumMayBypass)
        }
        assertTrue(PlaybackClientCatalog.automaticManifests.map { it.id }.containsAll(gatedIds))

        val withoutAttestation =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(),
                    authenticated = true,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                ),
            )
        assertTrue(withoutAttestation.candidates.none { it.manifest?.id in gatedIds })
    }

    @Test
    fun everyEnabledSabrProfileIsAnAutomaticFallbackBehindDirectClients() {
        val sabrManifests = PlaybackClientCatalog.options.map { it.manifest }.filter { it.client.useSabr }

        assertEquals(6, sabrManifests.size)
        assertTrue(sabrManifests.all { it.selectionMode == ClientSelectionMode.AUTOMATIC })

        val candidates =
            ContentAwareFallbackStrategy()
                .selectClients(
                    ClientSelectionRequest(
                        hints = ContentHints(),
                        authenticated = true,
                        availablePoTokenProviders = setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION),
                        webViewAvailable = true,
                    ),
                ).candidates
        val firstSabr = candidates.indexOfFirst { it.client.useSabr }

        assertTrue(firstSabr > 0)
        assertTrue(candidates.take(firstSabr).all { !it.client.useSabr })
        assertEquals(
            sabrManifests.map { it.id }.toSet(),
            candidates
                .filter { it.client.useSabr }
                .mapNotNull { it.manifest?.id }
                .toSet(),
        )
    }

    @Test
    fun automaticNativeSabrProfilesSupportOnlyNormalSongs() {
        setOf("ANDROID_VR_SABR").forEach { id ->
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest(id))
            assertEquals(AuthenticationPolicy.UNSUPPORTED, manifest.authentication)
            assertEquals(CapabilitySupport.SUPPORTED, manifest.content.normal)
            assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.explicit)
            assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.kids)
            assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.ageRestricted)
        }
    }

    @Test
    fun simplySabrSupportsNormalAndKidsButNotRestrictedContent() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5_SIMPLY_SABR"))

        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.normal)
        assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.explicit)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.kids)
        assertEquals(CapabilitySupport.UNSUPPORTED, manifest.content.ageRestricted)
    }

    @Test
    fun validatedRestrictedWebProfilesRecordEndToEndAgeGatePlayback() {
        setOf("WEB_REMIX", "WEB_CREATOR", "WEB_SABR", "MWEB", "MWEB_SABR", "WEB_SAFARI_SABR").forEach { id ->
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest(id))
            assertEquals(CapabilitySupport.SUPPORTED, manifest.content.ageRestricted)
        }
        setOf("WEB_SABR", "MWEB", "MWEB_SABR", "WEB_SAFARI_SABR").forEach { id ->
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest(id))
            assertEquals(CapabilitySupport.UNKNOWN, manifest.content.live)
            assertEquals(CapabilitySupport.SUPPORTED, manifest.content.uploads)
        }
    }

    @Test
    fun webRemixSabrIsAnAutomaticAuthenticatedWebFallback() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX_SABR"))

        assertEquals(ClientSelectionMode.AUTOMATIC, manifest.selectionMode)
        assertEquals(PoTokenRequirement.OPTIONAL, manifest.poTokens.gvs.requirement)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.normal)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.kids)
        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.ageRestricted)
    }

    @Test
    fun webRemixSabrFollowsDirectClientsForNormalSongs() {
        val candidates =
            ContentAwareFallbackStrategy()
                .selectClients(ClientSelectionRequest(ContentHints(), authenticated = true))
                .candidates
        val webRemixSabrIndex = candidates.indexOfFirst { it.manifest?.id == "WEB_REMIX_SABR" }

        assertTrue(webRemixSabrIndex > 0)
        assertTrue(candidates.take(webRemixSabrIndex).any { PlaybackTransport.DIRECT in checkNotNull(it.manifest).transports })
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
    fun overrideCanProbeContentOutsideTheAutomaticSupportMatrix() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints =
                        ContentHints(
                            isExplicit = true,
                            playbackClientOverrideId = "ANDROID_VR_SABR",
                        ),
                    authenticated = false,
                ),
            )

        assertEquals(listOf("ANDROID_VR_SABR"), selection.candidates.mapNotNull { it.manifest?.id })
    }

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
    fun overrideCanProbeLoginRequiredClientWhileSignedOut() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(playbackClientOverrideId = "WEB_CREATOR"),
                    authenticated = false,
                ),
            )

        assertEquals(listOf("WEB_CREATOR"), selection.candidates.mapNotNull { it.manifest?.id })
        assertTrue(
            selection.candidates
                .single()
                .reasons
                .any { "login required" in it },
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
    fun disabledOverrideFallsBackToAutomaticClients() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(playbackClientOverrideId = "ANDROID_CREATOR"),
                    authenticated = true,
                    availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    webViewAvailable = true,
                ),
            )

        assertTrue(selection.candidates.isNotEmpty())
        assertTrue(selection.candidates.none { it.manifest?.id == "ANDROID_CREATOR" })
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
    fun signedOutWithoutTokenProviderRetainsTokenlessFallbacks() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(),
                    authenticated = false,
                ),
            )
        val ids = selection.candidates.mapNotNull { it.manifest?.id }

        assertFalse("VISIONOS" in ids)
        assertTrue("ANDROID_VR_1_65_10" in ids)
        assertFalse("TVHTML5" in ids)
        assertTrue("TVHTML5_DOWNGRADED" in ids)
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
        assertFalse(normalWithWebToken.candidates.any { it.manifest?.id == "MWEB" })
        assertFalse(normalWithWebToken.candidates.any { it.manifest?.id == "MWEB_SABR" })
        assertFalse(normalWithWebToken.candidates.any { it.manifest?.id == "WEB_SABR" })
        assertTrue(normalWithWebToken.candidates.any { it.manifest?.id == "WEB_REMIX_SABR" })
    }

    @Test
    fun productionAndProbeInventoryMatchesLiveEvidence() {
        assertEquals(
            setOf(
                "ANDROID_VR_1_65_10",
                "ANDROID_VR_1_43_32",
                "TVHTML5_DOWNGRADED",
                "WEB_REMIX",
                "WEB_CREATOR",
                "TVHTML5_SIMPLY",
                "WEB_KIDS",
                "ANDROID_VR_SABR",
                "WEB_REMIX_SABR",
                "WEB_SABR",
                "TVHTML5_SIMPLY_SABR",
                "MWEB_SABR",
                "WEB_SAFARI_SABR",
            ),
            PlaybackClientCatalog.automaticManifests.mapTo(mutableSetOf()) { it.id },
        )
        assertEquals(
            setOf(
                "WEB_EMBEDDED_PLAYER",
                "MWEB",
                "VISIONOS",
            ),
            PlaybackClientCatalog.manifests
                .filter { it.selectionMode == ClientSelectionMode.PROBE_ONLY }
                .mapTo(mutableSetOf()) { it.id },
        )
        assertEquals(
            setOf("ANDROID_VR_NO_AUTH", "ANDROID_VR_1_61_48"),
            PlaybackClientCatalog.manifests
                .filter { it.selectionMode == ClientSelectionMode.MANUAL_ONLY }
                .mapTo(mutableSetOf()) { it.id },
        )
        assertEquals(
            emptySet(),
            PlaybackClientCatalog.manifests
                .filter { it.lifecycle == ClientLifecycle.BROKEN }
                .mapTo(mutableSetOf()) { it.id },
        )
        assertEquals(
            setOf("WEB"),
            PlaybackClientCatalog.manifests
                .filter { it.selectionMode == ClientSelectionMode.API_ONLY }
                .mapTo(mutableSetOf()) { it.id },
        )
    }

    @Test
    fun webpageAttestationEnablesAllWorkingWebSabrFallbacks() {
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

    @Test
    fun restrictedContentExcludesNativeNormalOnlySabrProfile() {
        val strategy = ContentAwareFallbackStrategy()
        val restrictedHints =
            listOf(
                ContentHints(isExplicit = true),
                ContentHints(isKidsContent = true),
                ContentHints(isAgeRestricted = true),
            )

        restrictedHints.forEach { hints ->
            val ids =
                strategy
                    .selectClients(ClientSelectionRequest(hints, authenticated = true))
                    .candidates
                    .mapNotNull { it.manifest?.id }
                    .toSet()
            assertFalse("VISIONOS_SABR" in ids)
            assertFalse("ANDROID_VR_SABR" in ids)
        }
    }

    @Test
    fun authenticatedWebRemixSabrSupportsUploadsButLeavesLiveUnmeasured() {
        val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX_SABR"))

        assertEquals(CapabilitySupport.SUPPORTED, manifest.content.uploads)
        assertEquals(CapabilitySupport.UNKNOWN, manifest.content.live)
    }
}
