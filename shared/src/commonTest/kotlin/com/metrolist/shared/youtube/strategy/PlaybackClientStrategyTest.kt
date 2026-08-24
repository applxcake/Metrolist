package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaybackClientStrategyTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        PlaybackNetworkStateStore.publish(PlaybackNetworkStateStore.current.copy(scope = "", connected = true))
        PlaybackEventLog.clear()
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
        PlaybackNetworkStateStore.publish(PlaybackNetworkStateStore.current.copy(scope = "", connected = true))
        PlaybackEventLog.clear()
    }

    @Test
    fun baselineAutomaticOrderIsExplicitForEachContentType() {
        val previous = Settings.shared.playbackClientHealthJson
        try {
            Settings.shared.playbackClientHealthJson = ""
            val strategy = ContentAwareFallbackStrategy()
            val request: (ContentHints) -> ClientSelectionRequest = { hints ->
                ClientSelectionRequest(
                    hints = hints,
                    authenticated = true,
                    availablePoTokenProviders =
                        setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION),
                    webViewAvailable = true,
                )
            }

            fun order(hints: ContentHints) = strategy.selectClients(request(hints)).candidates.mapNotNull { it.manifest?.id }

            assertEquals(
                listOf(
                    "VISIONOS_0_1",
                    "WEB_EMBEDDED_PLAYER",
                    "WEB_REMIX",
                    "WEB_CREATOR",
                    "TVHTML5_SIMPLY",
                    "WEB_REMIX_SABR",
                    "WEB_SABR",
                    "MWEB_SABR",
                    "VISIONOS_SABR",
                    "WEB_SAFARI_SABR",
                    "TVHTML5_SIMPLY_SABR",
                ),
                order(ContentHints()),
            )
            assertEquals(
                listOf(
                    "WEB_REMIX",
                    "WEB_EMBEDDED_PLAYER",
                    "WEB_CREATOR",
                    "WEB_SABR",
                    "WEB_REMIX_SABR",
                    "MWEB_SABR",
                    "WEB_SAFARI_SABR",
                ),
                order(ContentHints(isExplicit = true)),
            )
            assertEquals(
                listOf(
                    "WEB_EMBEDDED_PLAYER",
                    "WEB_REMIX",
                    "WEB_CREATOR",
                    "WEB_KIDS",
                    "TVHTML5_SIMPLY",
                    "WEB_REMIX_SABR",
                    "WEB_SABR",
                    "MWEB_SABR",
                    "WEB_SAFARI_SABR",
                    "TVHTML5_SIMPLY_SABR",
                ),
                order(ContentHints(isKidsContent = true)),
            )
        } finally {
            Settings.shared.playbackClientHealthJson = previous
        }
    }

    @Test
    fun benchmarkIncludesEveryPlaybackManifestWithoutExposingProbeOverrides() {
        assertEquals(31, PlaybackClientCatalog.benchmarkOptions.size)
        assertTrue(PlaybackClientCatalog.benchmarkOptions.none { it.manifest.selectionMode == ClientSelectionMode.API_ONLY })
        assertTrue(
            PlaybackClientCatalog.devtoolsOverrideOptions.none {
                it.manifest.selectionMode in setOf(ClientSelectionMode.DISABLED, ClientSelectionMode.PROBE_ONLY)
            },
        )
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
    fun loginRequiredClientsAreExcludedWhenSignedOut() {
        val strategy = ContentAwareFallbackStrategy()
        val loggedOut =
            strategy.selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(isExplicit = true),
                    authenticated = false,
                    availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                    webViewAvailable = true,
                ),
            )
        val loggedIn =
            strategy.selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(isExplicit = true),
                    authenticated = true,
                    availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                    webViewAvailable = true,
                ),
            )

        assertTrue(loggedOut.candidates.none { it.manifest?.authentication == AuthenticationPolicy.REQUIRED })
        assertTrue(loggedOut.rejected.any { it.manifest.id == "WEB_CREATOR" && "login required" in it.reasons })
        assertTrue(loggedIn.candidates.any { it.manifest?.id == "WEB_CREATOR" })
    }

    @Test
    fun androidVrDirectProbeDoesNotRequirePoToken() {
        val selected =
            ContentAwareFallbackStrategy()
                .selectClients(
                    ClientSelectionRequest(
                        hints = ContentHints(playbackClientOverrideId = "ANDROID_VR_1_65_10"),
                        authenticated = false,
                        availablePoTokenProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                        webViewAvailable = true,
                    ),
                ).candidates
                .single()

        assertEquals("ANDROID_VR_1_65_10", selected.manifest?.id)
        assertEquals(
            PoTokenRequirement.NONE,
            selected.manifest
                ?.poTokens
                ?.gvs
                ?.requirement,
        )
        assertTrue(
            selected.manifest
                ?.poTokens
                ?.gvs
                ?.providers
                .orEmpty()
                .isEmpty(),
        )
        assertTrue(selected.reasons.none { "PO-token provider unavailable" in it })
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
    fun automaticSelectionIncludesValidatedPageBoundSabrFallbacks() {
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

        assertTrue(selectedIds.containsAll(setOf("WEB_SABR", "TVHTML5_SIMPLY_SABR", "MWEB_SABR", "WEB_SAFARI_SABR")))
        assertTrue(
            selectedIds.none {
                it in
                    setOf(
                        "ANDROID_VR_1_43_32",
                        "ANDROID_VR_NO_AUTH",
                        "ANDROID_VR_1_61_48",
                        "ANDROID_VR_1_65_10",
                        "ANDROID_VR_SABR",
                        "TVHTML5_DOWNGRADED",
                    )
            },
        )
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
    }

    @Test
    fun sabrPreferenceRanksEverySabrClientBeforeDirectFallbacks() {
        val candidates =
            ContentAwareFallbackStrategy()
                .selectClients(
                    ClientSelectionRequest(
                        hints = ContentHints(),
                        authenticated = true,
                        availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                        webViewAvailable = true,
                        transportPreference = PlaybackTransportPreference.SABR,
                    ),
                ).candidates
        val firstDirectIndex = candidates.indexOfFirst { !it.client.useSabr }

        assertTrue(firstDirectIndex > 0)
        assertTrue(candidates.take(firstDirectIndex).all { it.client.useSabr })
        assertTrue(candidates.drop(firstDirectIndex).none { it.client.useSabr })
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
    fun clientFailuresStayScopedToContentAndAuthenticationState() {
        val tracker = ClientHealthTracker(nowMs = { 1_000L })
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
    fun videoRequestKeepsSabrProfilesWhenSabrIsPreferred() {
        val selection =
            ContentAwareFallbackStrategy().selectClients(
                ClientSelectionRequest(
                    hints = ContentHints(wantVideo = true, sabrFirst = true),
                    authenticated = true,
                    availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                    webViewAvailable = true,
                    transportPreference = PlaybackTransportPreference.SABR,
                ),
            )

        assertTrue(
            selection.candidates
                .first()
                .client.useSabr,
        )
        assertTrue(selection.candidates.any { it.manifest?.id == "WEB_REMIX_SABR" })
    }
}
