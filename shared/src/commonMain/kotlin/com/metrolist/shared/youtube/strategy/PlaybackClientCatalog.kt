package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.PoTokenBinding
import com.metrolist.shared.api.innertube.models.YouTubeClient

data class PlaybackClientOption(
    val id: String,
    val displayName: String,
    val client: YouTubeClient,
    val manifest: PlaybackClientManifest,
)

object PlaybackClientCatalog {
    const val AUTOMATIC_ID = "AUTO"

    private const val SOURCE_METROLIST = "Metrolist live matrix"
    private const val SOURCE_YTDLP = "yt-dlp client inventory"
    private const val SOURCE_YOUTUBE_JS = "YouTube.js client constants"

    private val webProviders = setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL)
    private val webSabrProviders = setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL)
    private val androidProviders = setOf(PoTokenProviderKind.ANDROID_DROIDGUARD, PoTokenProviderKind.EXTERNAL)
    private val iosProviders = setOf(PoTokenProviderKind.IOS_ATTESTATION, PoTokenProviderKind.EXTERNAL)

    // Current Web enforcement is GVS-only. A video-bound GVS token must not be reused by the player request.
    private val webPlayerNotRequired = PoTokenRule()
    private val webPlayerOptional =
        PoTokenRule(PoTokenRequirement.OPTIONAL, PoTokenBinding.VIDEO_ID, webProviders)
    private val webSessionPlayerRequired =
        PoTokenRule(PoTokenRequirement.REQUIRED, PoTokenBinding.VISITOR_DATA, webProviders)
    private val webGvsRequired =
        PoTokenRule(
            PoTokenRequirement.REQUIRED,
            PoTokenBinding.VIDEO_ID,
            webProviders,
            premiumMayBypass = true,
        )
    private val webGvsOptional =
        PoTokenRule(PoTokenRequirement.OPTIONAL, PoTokenBinding.VIDEO_ID, webProviders)
    private val webSabrSessionPlayerRequired =
        PoTokenRule(PoTokenRequirement.REQUIRED, PoTokenBinding.VISITOR_DATA, webSabrProviders)
    private val webSabrGvsRequired =
        PoTokenRule(
            PoTokenRequirement.REQUIRED,
            PoTokenBinding.VIDEO_ID,
            webSabrProviders,
            premiumMayBypass = true,
        )
    private val androidPlayerOptional =
        PoTokenRule(PoTokenRequirement.OPTIONAL, PoTokenBinding.VISITOR_DATA, androidProviders)
    private val androidGvsOptional =
        PoTokenRule(PoTokenRequirement.OPTIONAL, PoTokenBinding.VIDEO_ID, androidProviders)
    private val androidPlayerRequired =
        PoTokenRule(PoTokenRequirement.REQUIRED, PoTokenBinding.VISITOR_DATA, androidProviders)
    private val androidGvsRequired =
        PoTokenRule(PoTokenRequirement.REQUIRED, PoTokenBinding.VIDEO_ID, androidProviders)
    private val iosPlayerOptional =
        PoTokenRule(PoTokenRequirement.OPTIONAL, PoTokenBinding.VISITOR_DATA, iosProviders)
    private val iosGvsRequired =
        PoTokenRule(PoTokenRequirement.REQUIRED, PoTokenBinding.VIDEO_ID, iosProviders)

    private val webRequest =
        ClientRequestCapabilities(
            signatureTimestamp = true,
            signatureCipher = JavaScriptRequirement.RESPONSE_DEPENDENT,
            nTransform = JavaScriptRequirement.RESPONSE_DEPENDENT,
            webView = WebViewRequirement.OPTIONAL_TOKEN_MINTING,
            cookies = true,
        )

    private val normalWebContent =
        ClientContentCapabilities(
            explicit = CapabilitySupport.SUPPORTED,
            kids = CapabilitySupport.SUPPORTED,
            ageRestricted = CapabilitySupport.LIMITED,
            live = CapabilitySupport.SUPPORTED,
            uploads = CapabilitySupport.SUPPORTED,
        )

    val manifests: List<PlaybackClientManifest> =
        listOf(
            manifest(
                id = "VISIONOS",
                client = YouTubeClient.VISIONOS,
                displayName = "visionOS 1.02",
                lifecycle = ClientLifecycle.UNRELEASED,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT),
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.LIMITED,
                        kids = CapabilitySupport.UNSUPPORTED,
                        ageRestricted = CapabilitySupport.LIMITED,
                        live = CapabilitySupport.UNKNOWN,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 100,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
                notes = "Fast signed-out direct URLs. Internal/unreleased and not suitable for made-for-kids media.",
            ),
            manifest(
                id = "ANDROID_VR_1_65_10",
                client = YouTubeClient.ANDROID_VR_1_65_10,
                displayName = "Android VR 1.65.10",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsOptional),
                content = vrContent(),
                priority = 90,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Selective Android PO-token enforcement has been observed since July 2026.",
            ),
            manifest(
                id = "ANDROID_VR_1_43_32",
                client = YouTubeClient.ANDROID_VR_1_43_32,
                displayName = "Android VR 1.43.32",
                lifecycle = ClientLifecycle.DEPRECATED,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT),
                content = vrContent(),
                priority = 82,
                evidence = setOf(SOURCE_METROLIST),
                notes = "Legacy non-adaptive fallback retained because its format behaviour differs from 1.65.",
            ),
            manifest(
                id = "ANDROID_VR_NO_AUTH",
                client = YouTubeClient.ANDROID_VR_NO_AUTH,
                displayName = "Android VR 1.61.48 (minimal)",
                lifecycle = ClientLifecycle.DEPRECATED,
                selectionMode = ClientSelectionMode.MANUAL_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                content = vrContent(),
                priority = 60,
                evidence = setOf(SOURCE_METROLIST),
            ),
            manifest(
                id = "ANDROID_VR_1_61_48",
                client = YouTubeClient.ANDROID_VR_1_61_48,
                displayName = "Android VR 1.61.48",
                lifecycle = ClientLifecycle.DEPRECATED,
                selectionMode = ClientSelectionMode.MANUAL_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                content = vrContent(),
                priority = 64,
                evidence = setOf(SOURCE_METROLIST),
            ),
            manifest(
                id = "TVHTML5",
                client = YouTubeClient.TVHTML5,
                displayName = "TV HTML5",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsOptional),
                request = webRequest,
                content = normalWebContent,
                priority = 75,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
            ),
            manifest(
                id = "TVHTML5_DOWNGRADED",
                client = YouTubeClient.TVHTML5_DOWNGRADED,
                displayName = "TV HTML5 Downgraded",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                request =
                    ClientRequestCapabilities(
                        signatureTimestamp = true,
                        cookies = true,
                        nTransform = JavaScriptRequirement.RESPONSE_DEPENDENT,
                    ),
                content = normalWebContent,
                priority = 70,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Requires the current player signature timestamp. Signed-out normal and kids probes return " +
                        "ciphered audio after signature and n transforms.",
            ),
            manifest(
                id = "WEB_REMIX",
                client = YouTubeClient.WEB_REMIX,
                displayName = "Web Remix",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsRequired),
                request = webRequest,
                content = normalWebContent,
                priority = 70,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
            ),
            manifest(
                id = "WEB_CREATOR",
                client = YouTubeClient.WEB_CREATOR,
                displayName = "Web Creator",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.REQUIRED,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsRequired),
                request = webRequest,
                content = normalWebContent,
                priority = 55,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Requires a signed-in account and is primarily a restricted-content fallback.",
            ),
            manifest(
                id = "TVHTML5_SIMPLY",
                client = YouTubeClient.TVHTML5_SIMPLY,
                displayName = "TV HTML5 Simply",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webSessionPlayerRequired, gvs = webGvsRequired),
                request =
                    webRequest.copy(
                        webView = WebViewRequirement.REQUIRED_TOKEN_MINTING,
                        cookies = false,
                    ),
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.UNSUPPORTED,
                        kids = CapabilitySupport.SUPPORTED,
                        ageRestricted = CapabilitySupport.UNSUPPORTED,
                        live = CapabilitySupport.UNKNOWN,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 42,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
            ),
            manifest(
                id = "WEB_SAFARI",
                client = YouTubeClient.WEB_SAFARI,
                displayName = "Web Safari",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsRequired),
                request = webRequest,
                content = normalWebContent,
                priority = 48,
                evidence = setOf(SOURCE_YTDLP),
                notes = "HLS availability became session-dependent in July 2026.",
            ),
            manifest(
                id = "WEB_EMBEDDED_PLAYER",
                client = YouTubeClient.WEB_EMBEDDED_PLAYER,
                displayName = "Web Embedded",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                request =
                    webRequest.copy(
                        embedded = true,
                        encryptedHostFlags = true,
                        webView = WebViewRequirement.NONE,
                    ),
                content =
                    ClientContentCapabilities(
                        normal = CapabilitySupport.UNSUPPORTED,
                        explicit = CapabilitySupport.UNSUPPORTED,
                        kids = CapabilitySupport.UNSUPPORTED,
                        ageRestricted = CapabilitySupport.SUPPORTED,
                        live = CapabilitySupport.UNSUPPORTED,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 65,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Signed-out age-gate specialist. Fetches per-video encryptedHostFlags from the embed config.",
            ),
            manifest(
                id = "VISIONOS_SABR",
                client = YouTubeClient.VISIONOS_SABR,
                displayName = "visionOS 1.02 (SABR)",
                lifecycle = ClientLifecycle.UNRELEASED,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.SABR),
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.LIMITED,
                        kids = CapabilitySupport.UNSUPPORTED,
                        ageRestricted = CapabilitySupport.LIMITED,
                        live = CapabilitySupport.UNKNOWN,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 78,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
                notes = "Normal playback is validated; explicit requires login and made-for-kids media is unplayable.",
            ),
            manifest(
                id = "ANDROID_VR_SABR",
                client = YouTubeClient.ANDROID_VR_SABR,
                displayName = "Android VR 1.65.10 (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsOptional),
                content = vrContent(),
                priority = 68,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
            ),
            manifest(
                id = "TVHTML5_SABR",
                client = YouTubeClient.TVHTML5_SABR,
                displayName = "TV HTML5 (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsOptional),
                request = webRequest,
                content = normalWebContent,
                priority = 58,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
            ),
            manifest(
                id = "WEB_REMIX_SABR",
                client = YouTubeClient.WEB_REMIX_SABR,
                displayName = "Web Remix (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webSabrSessionPlayerRequired, gvs = webSabrGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = normalWebContent,
                priority = 52,
                evidence = setOf(SOURCE_METROLIST),
                notes = "Validated with separate visitor-bound player and video-bound GVS tokens.",
            ),
            manifest(
                id = "WEB_SABR",
                client = YouTubeClient.WEB_SABR,
                displayName = "Web (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webSabrGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = normalWebContent,
                priority = 44,
                evidence = setOf(SOURCE_YTDLP),
                notes = "SABR requires a webpage-attested Web GVS token used only in the streamer context.",
            ),
            manifest(
                id = "TVHTML5_SIMPLY_SABR",
                client = YouTubeClient.TVHTML5_SIMPLY_SABR,
                displayName = "TV HTML5 Simply (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webSabrSessionPlayerRequired, gvs = webSabrGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING, cookies = false),
                content = ClientContentCapabilities(explicit = CapabilitySupport.UNSUPPORTED, kids = CapabilitySupport.SUPPORTED),
                priority = 36,
                evidence = setOf(SOURCE_METROLIST),
                notes = "Normal and made-for-kids playback are validated; explicit media is unsupported.",
            ),
            manifest(
                id = "ANDROID",
                client = YouTubeClient.ANDROID,
                displayName = "Android 21.26.364",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsRequired),
                content = ClientContentCapabilities(explicit = CapabilitySupport.UNKNOWN, kids = CapabilitySupport.UNKNOWN),
                priority = 40,
                evidence = setOf(SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Not automatic until a DroidGuard-compatible provider is available.",
            ),
            manifest(
                id = "ANDROID_SABR",
                client = YouTubeClient.ANDROID_SABR,
                displayName = "Android 21.26.364 (SABR)",
                lifecycle = ClientLifecycle.CANARY,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsRequired),
                content = ClientContentCapabilities(explicit = CapabilitySupport.UNKNOWN, kids = CapabilitySupport.UNKNOWN),
                priority = 30,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
                notes = "Not automatic until a DroidGuard-compatible provider is available.",
            ),
            manifest(
                id = "MWEB",
                client = YouTubeClient.MWEB,
                displayName = "Mobile Web",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsRequired),
                request = webRequest,
                content = normalWebContent,
                priority = 38,
                evidence = setOf(SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
            ),
            manifest(
                id = "MWEB_SABR",
                client = YouTubeClient.MWEB_SABR,
                displayName = "Mobile Web (SABR)",
                lifecycle = ClientLifecycle.CANARY,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webSabrGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = normalWebContent,
                priority = 32,
                evidence = setOf(SOURCE_YTDLP),
                notes = "Validated with a webpage-attested video-bound GVS token.",
            ),
            manifest(
                id = "WEB_SAFARI_SABR",
                client = YouTubeClient.WEB_SAFARI_SABR,
                displayName = "Web Safari (SABR)",
                lifecycle = ClientLifecycle.CANARY,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webSabrGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = normalWebContent,
                priority = 28,
                evidence = setOf(SOURCE_YTDLP),
                notes = "Normal, explicit, and made-for-kids playback are validated.",
            ),
            manifest(
                id = "IOS",
                client = YouTubeClient.IOS,
                displayName = "iOS 21.26.4",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = iosPlayerOptional, gvs = iosGvsRequired),
                content = ClientContentCapabilities(explicit = CapabilitySupport.UNKNOWN, kids = CapabilitySupport.UNKNOWN),
                priority = 35,
                evidence = setOf(SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Not automatic until an iOS attestation provider is available.",
            ),
            manifest(
                id = "IOS_SABR",
                client = YouTubeClient.IOS_SABR,
                displayName = "iOS 21.26.4 (SABR)",
                lifecycle = ClientLifecycle.CANARY,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = iosPlayerOptional, gvs = iosGvsRequired),
                content = ClientContentCapabilities(),
                priority = 25,
                evidence = setOf(SOURCE_YTDLP),
            ),
            manifest(
                id = "IPADOS",
                client = YouTubeClient.IPADOS,
                displayName = "iPadOS 17.7.10",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = iosPlayerOptional, gvs = iosGvsRequired),
                content = ClientContentCapabilities(),
                priority = 0,
                evidence = setOf(SOURCE_METROLIST),
                notes = "Historical probes returned valid formats but failed sequential GVS ranges around 1 MiB.",
            ),
            manifest(
                id = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                client = YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
                displayName = "TV HTML5 Simply Embedded",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.MANUAL_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = webSessionPlayerRequired, gvs = webGvsRequired),
                request =
                    webRequest.copy(
                        webView = WebViewRequirement.REQUIRED_TOKEN_MINTING,
                        cookies = false,
                        embedded = true,
                    ),
                content = ClientContentCapabilities(normal = CapabilitySupport.LIMITED),
                priority = 15,
                evidence = setOf(SOURCE_YOUTUBE_JS),
            ),
            manifest(
                id = "WEB_KIDS",
                client = YouTubeClient.WEB_KIDS,
                displayName = "Web Kids",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT),
                request = webRequest.copy(cookies = false),
                content =
                    ClientContentCapabilities(
                        normal = CapabilitySupport.UNSUPPORTED,
                        explicit = CapabilitySupport.UNSUPPORTED,
                        kids = CapabilitySupport.SUPPORTED,
                        ageRestricted = CapabilitySupport.UNSUPPORTED,
                        live = CapabilitySupport.UNSUPPORTED,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 55,
                evidence = setOf(SOURCE_YOUTUBE_JS),
                notes = "Automatic only for made-for-kids media; signed-out live probe returned transformable audio.",
            ),
            manifest(
                id = "ANDROID_MUSIC",
                client = YouTubeClient.ANDROID_MUSIC,
                displayName = "Android Music 5.34.51",
                lifecycle = ClientLifecycle.DEPRECATED,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerRequired, gvs = androidGvsRequired),
                content = ClientContentCapabilities(),
                priority = 5,
                evidence = setOf(SOURCE_YOUTUBE_JS),
            ),
            manifest(
                id = "ANDROID_CREATOR",
                client = YouTubeClient.ANDROID_CREATOR,
                displayName = "Android Studio 25.03.101",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.REQUIRED,
                transports = setOf(PlaybackTransport.DIRECT),
                content = ClientContentCapabilities(),
                priority = 0,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YOUTUBE_JS),
                notes = "Metrolist probes currently receive HTTP 400.",
            ),
            manifest(
                id = "WEB",
                client = YouTubeClient.WEB,
                displayName = "Web API",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.API_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = emptySet(),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsRequired),
                request = webRequest,
                content = normalWebContent,
                priority = 0,
                evidence = setOf(SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Used for metadata/transcript calls. Playback uses the explicit WEB_SABR profile.",
            ),
        ).also(::validateInventory)

    val options: List<PlaybackClientOption> =
        manifests
            .filter { it.selectionMode !in setOf(ClientSelectionMode.DISABLED, ClientSelectionMode.API_ONLY) }
            .map { PlaybackClientOption(it.id, it.displayName, it.client, it) }

    val automaticManifests: List<PlaybackClientManifest> = manifests.filter(PlaybackClientManifest::isAutomatic)

    fun find(id: String): PlaybackClientOption? = options.firstOrNull { it.id == id }

    fun findManifest(id: String): PlaybackClientManifest? = manifests.firstOrNull { it.id == id }

    fun findManifest(client: YouTubeClient): PlaybackClientManifest? = manifests.firstOrNull { it.client == client }

    fun manifestIdFromProfileId(profileId: String?): String? =
        profileId
            ?.substringBefore("__")
            ?.takeIf { candidate -> manifests.any { it.id == candidate } }

    private fun manifest(
        id: String,
        client: YouTubeClient,
        displayName: String,
        lifecycle: ClientLifecycle,
        selectionMode: ClientSelectionMode,
        authentication: AuthenticationPolicy = AuthenticationPolicy.UNSUPPORTED,
        transports: Set<PlaybackTransport>,
        poTokens: ClientPoTokenCapabilities = ClientPoTokenCapabilities(),
        request: ClientRequestCapabilities =
            ClientRequestCapabilities(
                signatureTimestamp = client.useSignatureTimestamp,
                embedded = client.isEmbedded,
            ),
        content: ClientContentCapabilities,
        priority: Int,
        evidence: Set<String>,
        notes: String? = null,
    ) = PlaybackClientManifest(
        id = id,
        displayName = displayName,
        client = client,
        lifecycle = lifecycle,
        selectionMode = selectionMode,
        authentication = authentication,
        transports = transports,
        poTokens = poTokens,
        request = request,
        content = content,
        priority = priority,
        evidence = evidence,
        notes = notes,
    )

    private fun vrContent() =
        ClientContentCapabilities(
            explicit = CapabilitySupport.UNSUPPORTED,
            kids = CapabilitySupport.UNSUPPORTED,
            ageRestricted = CapabilitySupport.UNSUPPORTED,
            live = CapabilitySupport.LIMITED,
            uploads = CapabilitySupport.UNSUPPORTED,
        )

    private fun validateInventory(manifests: List<PlaybackClientManifest>) {
        require(manifests.map { it.id }.distinct().size == manifests.size) { "Playback client manifest IDs must be unique" }
        require(manifests.map { it.client }.distinct().size == manifests.size) {
            "Every manifest must have a distinguishable YouTubeClient request profile"
        }
    }
}
