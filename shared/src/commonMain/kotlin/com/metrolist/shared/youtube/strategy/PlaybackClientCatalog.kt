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
    private const val SOURCE_ANDROID_BENCHMARK = "Metrolist Android playback benchmark (2026-08-13)"
    private const val SOURCE_YTDLP = "yt-dlp client inventory"
    private const val SOURCE_YOUTUBE_JS = "YouTube.js client constants"

    private val webProviders =
        setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION, PoTokenProviderKind.EXTERNAL)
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
    private val pageBoundGvsRequired =
        PoTokenRule(PoTokenRequirement.REQUIRED, PoTokenBinding.VIDEO_ID, webSabrProviders)
    private val webSabrGvsOptional =
        PoTokenRule(PoTokenRequirement.OPTIONAL, PoTokenBinding.VIDEO_ID, webSabrProviders)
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
    private val validatedRestrictedWebContent =
        normalWebContent.copy(ageRestricted = CapabilitySupport.SUPPORTED)
    private val validatedProbeWebContent =
        ClientContentCapabilities(
            explicit = CapabilitySupport.SUPPORTED,
            kids = CapabilitySupport.SUPPORTED,
            ageRestricted = CapabilitySupport.SUPPORTED,
            uploads = CapabilitySupport.SUPPORTED,
        )

    val manifests: List<PlaybackClientManifest> =
        listOf(
            manifest(
                id = "VISIONOS",
                client = YouTubeClient.VISIONOS,
                displayName = "visionOS 1.02",
                lifecycle = ClientLifecycle.UNRELEASED,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.LIMITED,
                        kids = CapabilitySupport.UNSUPPORTED,
                        ageRestricted = CapabilitySupport.UNSUPPORTED,
                        live = CapabilitySupport.UNKNOWN,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 100,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Passed normal playback with backward and forward seeks on an authenticated device, but clean " +
                        "Android sessions can stall before receiving media. Internal/unreleased; made-for-kids and " +
                        "age-restricted media were rejected.",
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
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Passed normal playback with backward and forward seeks; made-for-kids and age-restricted " +
                        "media were rejected. Selective Android PO-token enforcement has been observed since July 2026.",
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
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST),
                notes =
                    "Passed normal playback with backward and forward seeks; made-for-kids and age-restricted " +
                        "media were rejected. Legacy fallback retained because its format behaviour differs from 1.65.",
            ),
            manifest(
                id = "ANDROID_VR_NO_AUTH",
                client = YouTubeClient.ANDROID_VR_NO_AUTH,
                displayName = "Android VR 1.61.48 (minimal)",
                lifecycle = ClientLifecycle.DEPRECATED,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsOptional),
                content = restrictedFallbackVrContent(),
                priority = 60,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST),
                notes = "Passed normal playback with backward and forward seeks; other benchmark content was rejected.",
            ),
            manifest(
                id = "ANDROID_VR_1_61_48",
                client = YouTubeClient.ANDROID_VR_1_61_48,
                displayName = "Android VR 1.61.48",
                lifecycle = ClientLifecycle.DEPRECATED,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsOptional),
                content = restrictedFallbackVrContent(),
                priority = 64,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST),
                notes = "Passed normal playback with backward and forward seeks; other benchmark content was rejected.",
            ),
            /*
             * Disabled after the 2026-08-13 Android playback benchmark passed 0/3 cases.
             *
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
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Player responses contained no direct or HLS audio usable by this profile.",
            ),
             */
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
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.UNKNOWN,
                        kids = CapabilitySupport.SUPPORTED,
                        ageRestricted = CapabilitySupport.SUPPORTED,
                    ),
                priority = 70,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Passed normal, made-for-kids, and age-restricted playback with backward and forward seeks. " +
                        "Requires the current player signature timestamp plus signature and n transforms.",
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
                content = validatedRestrictedWebContent,
                priority = 70,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes = "Passed normal, made-for-kids, and age-restricted playback with backward and forward seeks.",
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
                content = validatedRestrictedWebContent,
                priority = 55,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Passed normal, made-for-kids, and age-restricted playback with backward and forward seeks. " +
                        "Requires a signed-in account.",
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
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Passed normal and made-for-kids playback with backward and forward seeks; age-restricted " +
                        "media was rejected.",
            ),
            /*
             * Disabled after the 2026-08-13 Android playback benchmark passed 0/3 cases.
             *
            manifest(
                id = "WEB_SAFARI",
                client = YouTubeClient.WEB_SAFARI,
                displayName = "Web Safari",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsRequired),
                request = webRequest,
                content = globallyUnusableContent(),
                priority = 48,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Current player responses may contain only SABR-capable data and no direct URL or HLS stream. " +
                        "Use WEB_SAFARI_SABR for the validated transport path.",
            ),
             */
            manifest(
                id = "WEB_EMBEDDED_PLAYER",
                client = YouTubeClient.WEB_EMBEDDED_PLAYER,
                displayName = "Web Embedded",
                lifecycle = ClientLifecycle.STABLE,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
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
                        normal = CapabilitySupport.SUPPORTED,
                        explicit = CapabilitySupport.UNKNOWN,
                        kids = CapabilitySupport.SUPPORTED,
                        ageRestricted = CapabilitySupport.UNSUPPORTED,
                        live = CapabilitySupport.UNSUPPORTED,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 65,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Normal and made-for-kids playback passed with backward and forward seeks after fetching " +
                        "per-video encryptedHostFlags; age-restricted media was rejected.",
            ),
            /*
             * Disabled after the normal case timed out and the other two cases failed to resolve.
             *
            manifest(
                id = "VISIONOS_SABR",
                client = YouTubeClient.VISIONOS_SABR,
                displayName = "visionOS 1.02 (SABR)",
                lifecycle = ClientLifecycle.UNRELEASED,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.SABR),
                content = normalSongsOnlyContent(),
                priority = 78,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes = "Normal playback never became ready; the other benchmark content was rejected.",
            ),
             */
            manifest(
                id = "ANDROID_VR_SABR",
                client = YouTubeClient.ANDROID_VR_SABR,
                displayName = "Android VR 1.65.10 (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsOptional),
                content = normalSongsOnlyContent(),
                priority = 68,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Passed normal playback with backward and forward seeks; made-for-kids and age-restricted " +
                        "media were rejected.",
            ),
            /*
             * Disabled after all three cases hit SABR attestation errors and fell back to another profile.
             *
            manifest(
                id = "TVHTML5_SABR",
                client = YouTubeClient.TVHTML5_SABR,
                displayName = "TV HTML5 (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webGvsOptional),
                request = webRequest,
                content = normalWebContent,
                priority = 58,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP),
                notes = "Probe-only until full playback, protection, and seek behavior are benchmarked.",
            ),
             */
            manifest(
                id = "WEB_REMIX_SABR",
                client = YouTubeClient.WEB_REMIX_SABR,
                displayName = "Web Remix (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.AUTOMATIC,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = webSabrGvsOptional),
                request = webRequest,
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.UNKNOWN,
                        kids = CapabilitySupport.SUPPORTED,
                        ageRestricted = CapabilitySupport.SUPPORTED,
                        uploads = CapabilitySupport.SUPPORTED,
                    ),
                priority = 52,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST),
                notes =
                    "Passed normal, made-for-kids, and age-restricted playback with backward and forward seeks " +
                        "without a PO token.",
            ),
            manifest(
                id = "WEB_SABR",
                client = YouTubeClient.WEB_SABR,
                displayName = "Web (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = pageBoundGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = validatedProbeWebContent,
                priority = 44,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Page-bound GVS tokens passed normal, made-for-kids, and age-restricted playback. Probe-only " +
                        "because playback without compatible attestation stops after about one minute.",
            ),
            manifest(
                id = "TVHTML5_SIMPLY_SABR",
                client = YouTubeClient.TVHTML5_SIMPLY_SABR,
                displayName = "TV HTML5 Simply (SABR)",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webSabrSessionPlayerRequired, gvs = pageBoundGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING, cookies = false),
                content =
                    ClientContentCapabilities(
                        explicit = CapabilitySupport.UNSUPPORTED,
                        kids = CapabilitySupport.SUPPORTED,
                        ageRestricted = CapabilitySupport.UNSUPPORTED,
                        uploads = CapabilitySupport.UNSUPPORTED,
                    ),
                priority = 36,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST),
                notes =
                    "Page-bound player and GVS tokens passed normal and made-for-kids playback. Probe-only because " +
                        "playback requires compatible attestation; explicit media is unsupported.",
            ),
            /*
             * Disabled after the 2026-08-13 Android playback benchmark passed 0/3 cases.
             *
            manifest(
                id = "ANDROID",
                client = YouTubeClient.ANDROID,
                displayName = "Android 21.26.364",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerOptional, gvs = androidGvsRequired),
                content = nativeDirectUnusableContent(),
                priority = 40,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Normal and made-for-kids requests return SABR-only metadata without direct URLs, while " +
                        "age-restricted media requires login. This direct profile is not currently usable.",
            ),
             *
             * Disabled after SABR attestation errors prevented both resolvable cases from staying on this profile.
             *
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
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes = "Not automatic until a DroidGuard-compatible provider is available.",
            ),
             */
            manifest(
                id = "MWEB",
                client = YouTubeClient.MWEB,
                displayName = "Mobile Web",
                lifecycle = ClientLifecycle.EXPERIMENTAL,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = pageBoundGvsRequired),
                request = webRequest,
                content = validatedProbeWebContent,
                priority = 38,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Page-bound GVS tokens passed normal, made-for-kids, and age-restricted playback. " +
                        "Fresh tokenized URLs can return several transient HTTP 403 responses before becoming usable.",
            ),
            manifest(
                id = "MWEB_SABR",
                client = YouTubeClient.MWEB_SABR,
                displayName = "Mobile Web (SABR)",
                lifecycle = ClientLifecycle.CANARY,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = pageBoundGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = validatedProbeWebContent,
                priority = 32,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Page-bound GVS tokens passed normal, made-for-kids, and age-restricted playback. Probe-only " +
                        "because playback without compatible attestation stops after about one minute.",
            ),
            manifest(
                id = "WEB_SAFARI_SABR",
                client = YouTubeClient.WEB_SAFARI_SABR,
                displayName = "Web Safari (SABR)",
                lifecycle = ClientLifecycle.CANARY,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.OPTIONAL,
                transports = setOf(PlaybackTransport.SABR),
                poTokens = ClientPoTokenCapabilities(player = webPlayerNotRequired, gvs = pageBoundGvsRequired),
                request = webRequest.copy(webView = WebViewRequirement.REQUIRED_TOKEN_MINTING),
                content = validatedProbeWebContent,
                priority = 28,
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_METROLIST, SOURCE_YTDLP),
                notes =
                    "Page-bound GVS tokens passed normal, made-for-kids, and age-restricted playback. Probe-only " +
                        "because playback without compatible attestation stops after about one minute.",
            ),
            /*
             * Disabled after the 2026-08-13 Android playback benchmark passed 0/3 cases.
             *
            manifest(
                id = "IOS",
                client = YouTubeClient.IOS,
                displayName = "iOS 21.26.4",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = iosPlayerOptional, gvs = iosGvsRequired),
                content = nativeDirectUnusableContent(),
                priority = 35,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YTDLP, SOURCE_YOUTUBE_JS),
                notes =
                    "Normal and made-for-kids requests return SABR-only metadata without direct URLs. " +
                        "Age-restricted media requires login; no iOS attestation provider is available.",
            ),
             *
             * Disabled after both resolvable cases raised reload-player errors and switched to another profile.
             *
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
             *
             * Disabled after the 2026-08-13 Android playback benchmark passed 0/3 cases.
             *
            manifest(
                id = "IPADOS",
                client = YouTubeClient.IPADOS,
                displayName = "iPadOS 17.7.10",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT, PlaybackTransport.HLS),
                poTokens = ClientPoTokenCapabilities(player = iosPlayerOptional, gvs = iosGvsRequired),
                content = nativeDirectUnusableContent(),
                priority = 0,
                evidence = setOf(SOURCE_METROLIST),
                notes =
                    "Current normal and made-for-kids responses are SABR-only without direct URLs; age-restricted " +
                        "media requires login. Historical direct probes failed sequential GVS ranges around 1 MiB.",
            ),
             *
             * Disabled after YouTube returned an unsupported-application error for all three cases.
             *
            manifest(
                id = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                client = YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
                displayName = "TV HTML5 Simply Embedded",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.MANUAL_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = webSessionPlayerRequired, gvs = webGvsRequired),
                request =
                    webRequest.copy(
                        webView = WebViewRequirement.REQUIRED_TOKEN_MINTING,
                        cookies = false,
                        embedded = true,
                    ),
                content = globallyUnusableContent(),
                priority = 15,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YOUTUBE_JS),
                notes = "YouTube reports this application and device as no longer supported.",
            ),
             */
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
                evidence = setOf(SOURCE_ANDROID_BENCHMARK, SOURCE_YOUTUBE_JS),
                notes =
                    "Made-for-kids playback passed 70 seconds plus backward and forward seeks; normal and " +
                        "age-restricted playback are unavailable.",
            ),
            /*
             * Disabled after every player request returned HTTP 400 FAILED_PRECONDITION.
             *
            manifest(
                id = "ANDROID_MUSIC",
                client = YouTubeClient.ANDROID_MUSIC,
                displayName = "Android Music 5.34.51",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                transports = setOf(PlaybackTransport.DIRECT),
                poTokens = ClientPoTokenCapabilities(player = androidPlayerRequired, gvs = androidGvsRequired),
                content = globallyUnusableContent(),
                priority = 5,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YOUTUBE_JS),
                notes = "Current player requests return HTTP 400 FAILED_PRECONDITION for every benchmark probe.",
            ),
             *
             * Disabled after every player request returned HTTP 400 INVALID_ARGUMENT.
             *
            manifest(
                id = "ANDROID_CREATOR",
                client = YouTubeClient.ANDROID_CREATOR,
                displayName = "Android Studio 25.03.101",
                lifecycle = ClientLifecycle.BROKEN,
                selectionMode = ClientSelectionMode.PROBE_ONLY,
                authentication = AuthenticationPolicy.REQUIRED,
                transports = setOf(PlaybackTransport.DIRECT),
                content = globallyUnusableContent(),
                priority = 0,
                evidence = setOf(SOURCE_METROLIST, SOURCE_YOUTUBE_JS),
                notes = "Both 25.03.101 and the YouTube.js 22.43.101 identity return HTTP 400.",
            ),
             */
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

    fun profileIds(
        manifest: PlaybackClientManifest,
        usedPoToken: Boolean,
    ): Set<String> =
        setOf(
            "${manifest.id}__${if (usedPoToken) "po" else "nopo"}",
            manifest.client.legacyProfileId(usedPoToken),
        )

    private fun YouTubeClient.legacyProfileId(usedPoToken: Boolean): String {
        val base =
            buildString {
                append(clientName)
                append('_')
                append(friendlyName ?: clientVersion)
                if (isEmbedded) append("_embedded")
            }
        return "${base.replace(Regex("[^A-Za-z0-9_.-]"), "_")}_${if (usedPoToken) "po" else "nopo"}"
    }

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

    private fun restrictedFallbackVrContent() =
        ClientContentCapabilities(
            explicit = CapabilitySupport.UNKNOWN,
            kids = CapabilitySupport.UNSUPPORTED,
            ageRestricted = CapabilitySupport.UNKNOWN,
            live = CapabilitySupport.LIMITED,
            uploads = CapabilitySupport.UNKNOWN,
        )

    private fun vrContent() =
        ClientContentCapabilities(
            explicit = CapabilitySupport.UNSUPPORTED,
            kids = CapabilitySupport.UNSUPPORTED,
            ageRestricted = CapabilitySupport.UNSUPPORTED,
            live = CapabilitySupport.LIMITED,
            uploads = CapabilitySupport.UNSUPPORTED,
        )

    private fun normalSongsOnlyContent() =
        ClientContentCapabilities(
            explicit = CapabilitySupport.UNSUPPORTED,
            kids = CapabilitySupport.UNSUPPORTED,
            ageRestricted = CapabilitySupport.UNSUPPORTED,
            live = CapabilitySupport.UNSUPPORTED,
            uploads = CapabilitySupport.UNSUPPORTED,
        )

    private fun nativeDirectUnusableContent() =
        ClientContentCapabilities(
            normal = CapabilitySupport.UNSUPPORTED,
            kids = CapabilitySupport.UNSUPPORTED,
            ageRestricted = CapabilitySupport.UNSUPPORTED,
        )

    private fun globallyUnusableContent() =
        ClientContentCapabilities(
            normal = CapabilitySupport.UNSUPPORTED,
            explicit = CapabilitySupport.UNSUPPORTED,
            kids = CapabilitySupport.UNSUPPORTED,
            ageRestricted = CapabilitySupport.UNSUPPORTED,
            live = CapabilitySupport.UNSUPPORTED,
            uploads = CapabilitySupport.UNSUPPORTED,
        )

    private fun validateInventory(manifests: List<PlaybackClientManifest>) {
        require(manifests.map { it.id }.distinct().size == manifests.size) { "Playback client manifest IDs must be unique" }
        require(manifests.map { it.client }.distinct().size == manifests.size) {
            "Every manifest must have a distinguishable YouTubeClient request profile"
        }
    }
}
