package com.metrolist.shared.api.innertube.models

import kotlinx.serialization.Serializable

@Serializable
enum class PoTokenBinding {
    VIDEO_ID,
    VISITOR_DATA,
}

@Serializable
data class YouTubeClient(
    val clientName: String,
    val clientVersion: String,
    val clientId: String,
    val userAgent: String,
    val osName: String? = null,
    val osVersion: String? = null,
    val deviceMake: String? = null,
    val deviceModel: String? = null,
    val androidSdkVersion: String? = null,
    val buildId: String? = null,
    val cronetVersion: String? = null,
    val packageName: String? = null,
    val friendlyName: String? = null,
    val loginSupported: Boolean = false,
    val loginRequired: Boolean = false,
    val useSignatureTimestamp: Boolean = false,
    val isEmbedded: Boolean = false,
    val useWebPoTokens: Boolean = false,
    val requirePoToken: Boolean = false,
    val poTokenBinding: PoTokenBinding = PoTokenBinding.VIDEO_ID,
    val includeUserAgentInContext: Boolean = false,
    val useSabr: Boolean = false,
) {
    fun toContext(
        locale: YouTubeLocale,
        visitorData: String?,
        dataSyncId: String?,
    ) = Context(
        thirdParty = if (isEmbedded) Context.ThirdParty(embedUrl = "https://www.reddit.com/") else null,
        client =
            Context.Client(
                clientName = clientName,
                clientVersion = clientVersion,
                userAgent = if (includeUserAgentInContext) userAgent else null,
                osName = osName,
                osVersion = osVersion,
                deviceMake = deviceMake,
                deviceModel = deviceModel,
                androidSdkVersion = androidSdkVersion,
                gl = locale.gl,
                hl = locale.hl,
                visitorData = visitorData,
            ),
        user =
            Context.User(
                onBehalfOfUser = if (loginSupported) dataSyncId else null,
            ),
    )

    companion object {
        const val USER_AGENT_WEB = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

        const val ORIGIN_YOUTUBE_MUSIC = "https://music.youtube.com"
        const val REFERER_YOUTUBE_MUSIC = "$ORIGIN_YOUTUBE_MUSIC/"

        /**
         * In general:
         * - Authenticated clients are slower than signed-out clients
         * - Signed-out clients can't play explicit tracks most of the time
         * - Authenticated clients need to be tokenized in order to play songs for kids (unauthed clients will fail)
         */

        // -------------------------------------------------------------------------
        // Authenticated playback (loginSupported = true)
        // -------------------------------------------------------------------------

        /**
         * Primary YouTube Music client. Also used for browse, search, and account APIs.
         * Works for normal, explicit, and kids content when signed in.
         */
        val WEB_REMIX =
            YouTubeClient(
                clientName = "WEB_REMIX",
                clientVersion = "1.20260114.03.00",
                clientId = "67", // lol
                userAgent = USER_AGENT_WEB,
                loginSupported = true,
                useSignatureTimestamp = true,
                useWebPoTokens = true,
            )

        /**
         * Login-required creator client. Works for normal, explicit, and kids content.
         */
        val WEB_CREATOR =
            YouTubeClient(
                clientName = "WEB_CREATOR",
                clientVersion = "1.20260114.05.00",
                clientId = "62",
                userAgent = USER_AGENT_WEB,
                loginSupported = true,
                loginRequired = true,
                useSignatureTimestamp = true,
                useWebPoTokens = true,
            )

        /**
         * Super reliable client, works faster than WEB_REMIX as of July 2026.
         * Works for normal, explicit, and kids content when signed in.
         */
        val TVHTML5 =
            YouTubeClient(
                clientName = "TVHTML5",
                clientVersion = "7.20260114.12.00",
                clientId = "7",
                userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold (unlike Gecko), Unknown_TV_Unknown_0/Unknown (Unknown, Unknown)",
                loginSupported = true,
                useSignatureTimestamp = true,
                useWebPoTokens = true,
                includeUserAgentInContext = true,
            )

        // -------------------------------------------------------------------------
        // Unauthenticated playback (loginSupported = false)
        // -------------------------------------------------------------------------

        /**
         * Internal YT client for an unreleased YT client. May stop working at any time.
         * Currently, kept first in normal playback because it returns direct audio URLs quickly.
         * Primarily normal content; some explicit tracks also return direct streams, while stricter
         * explicit and kids content can still fail.
         */
        val VISIONOS =
            YouTubeClient(
                clientName = "VISIONOS",
                clientVersion = "0.1",
                clientId = "101",
                userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15",
                osName = "visionOS",
                osVersion = "1.3.21O771",
                deviceMake = "Apple",
                deviceModel = "RealityDevice14,1",
                friendlyName = "visionOS",
                loginSupported = false,
                useSignatureTimestamp = false,
            )

        /**
         * Mirrors yt-dlp android_vr profile. Versions above 1.65 may return SABR-only streams.
         * Keep older Android VR profiles around because they have different format/stability behavior.
         * Normal content only; explicit and kids fail.
         */
        val ANDROID_VR_1_65_10 =
            YouTubeClient(
                clientName = "ANDROID_VR",
                clientVersion = "1.65.10",
                clientId = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                osName = "Android",
                osVersion = "12L",
                deviceMake = "Oculus",
                deviceModel = "Quest 3",
                androidSdkVersion = "32",
                friendlyName = "Android VR 1.65",
                loginSupported = false,
                useSignatureTimestamp = false,
                includeUserAgentInContext = true,
            )

        val ANDROID_VR_NO_AUTH =
            YouTubeClient(
                clientName = "ANDROID_VR",
                clientVersion = "1.61.48",
                clientId = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12; en_US; Oculus Quest 3; Build/SQ3A.220605.009.A1; Cronet/132.0.6808.3)",
                loginSupported = false,
                useSignatureTimestamp = false,
                includeUserAgentInContext = true,
            )

        /**
         * Video not playable: Kids / Paid / Movie / Private / Age-restricted.
         * This client can only be used when logged out.
         */
        val ANDROID_VR_1_61_48 =
            YouTubeClient(
                clientName = "ANDROID_VR",
                clientVersion = "1.61.48",
                clientId = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/132.0.6808.3)",
                osName = "Android",
                osVersion = "12",
                deviceMake = "Oculus",
                deviceModel = "Quest 3",
                androidSdkVersion = "32",
                buildId = "SQ3A.220605.009.A1",
                cronetVersion = "132.0.6808.3",
                packageName = "com.google.android.apps.youtube.vr.oculus",
                friendlyName = "Android VR 1.61",
                loginSupported = false,
                useSignatureTimestamp = false,
                includeUserAgentInContext = true,
            )

        /**
         * Uses non-adaptive bitrate, which fixes audio stuttering with YT Music.
         * Does not use AV1.
         * Keep as a fallback candidate even though yt-dlp currently defaults to 1.65.10.
         */
        val ANDROID_VR_1_43_32 =
            YouTubeClient(
                clientName = "ANDROID_VR",
                clientVersion = "1.43.32",
                clientId = "28",
                userAgent = "com.google.android.apps.youtube.vr.oculus/1.43.32 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)",
                osName = "Android",
                osVersion = "12",
                deviceMake = "Oculus",
                deviceModel = "Quest 3",
                androidSdkVersion = "32",
                buildId = "SQ3A.220605.009.A1",
                cronetVersion = "107.0.5284.2",
                packageName = "com.google.android.apps.youtube.vr.oculus",
                friendlyName = "Android VR 1.43",
                loginSupported = false,
                useSignatureTimestamp = false,
                includeUserAgentInContext = true,
            )

        /**
         * Normal and kids content only. Requires a session/visitorData-bound PO token in the /player request;
         * untokenized or videoId-tokenized requests return streams that fail after the first MiB.
         */
        val TVHTML5_SIMPLY =
            YouTubeClient(
                clientName = "TVHTML5_SIMPLY",
                clientVersion = "1.0",
                clientId = "75",
                userAgent = TVHTML5.userAgent,
                useSignatureTimestamp = true,
                useWebPoTokens = true,
                requirePoToken = true,
                poTokenBinding = PoTokenBinding.VISITOR_DATA,
            )

        val TVHTML5_SIMPLY_EMBEDDED_PLAYER =
            TVHTML5_SIMPLY.copy(
                isEmbedded = true,
                friendlyName = "TVHTML5 Simply Embedded",
            )

        // -------------------------------------------------------------------------
        // Other (non-playback / API-only)
        // -------------------------------------------------------------------------

        /**
         * API-only client for non-playback InnerTube calls. Do not use for stream extraction.
         *
         * Call sites: [com.metrolist.shared.youtube.lyrics.InnerTubeLyricsApi] (player, transcript),
         * [com.metrolist.shared.api.YouTubeRepository.getSongPlayerInformation],
         * [com.metrolist.shared.api.YouTubeRepository.getSongWatchInformation].
         *
         * Player requests return UNPLAYABLE for normal and kids content.
         */
        val WEB =
            YouTubeClient(
                clientName = "WEB",
                clientVersion = "2.20260114.08.00",
                clientId = "1",
                userAgent = USER_AGENT_WEB,
            )

        // -------------------------------------------------------------------------
        // Disabled (commented out - do not use for playback or API)
        // -------------------------------------------------------------------------

        /** !!DISABLED!! Player responses look OK, but sequential GVS ranges fail around 1 MiB.
         val IOS =
         YouTubeClient(
         clientName = "IOS",
         clientVersion = "21.02.3",
         clientId = "5",
         userAgent = "com.google.ios.youtube/21.02.3 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
         osName = "iPhone",
         osVersion = "18.3.2.22D82",
         deviceMake = "Apple",
         deviceModel = "iPhone16,2",
         useSignatureTimestamp = false,
         useWebPoTokens = true,
         includeUserAgentInContext = true,
         )
         */

        /** !!DISABLED!! Player responses look OK, but sequential GVS ranges fail around 1 MiB.
         val IPADOS =
         YouTubeClient(
         clientName = "IOS",
         clientVersion = "21.03.3",
         clientId = "5",
         userAgent = "com.google.ios.youtube/21.03.3 (iPad7,6; U; CPU iPadOS 17_7_10 like Mac OS X; en-US)",
         osName = "iPadOS",
         osVersion = "17.7.10.21H450",
         deviceMake = "Apple",
         deviceModel = "iPad7,6",
         friendlyName = "iPadOS",
         loginSupported = false,
         useSignatureTimestamp = false,
         packageName = "com.google.ios.youtube",
         )
         */

        /** !!DISABLED!! Player responses look OK, but sequential GVS ranges fail around 1 MiB.
         val MWEB =
         YouTubeClient(
         clientName = "MWEB",
         clientVersion = "2.20260115.01.00",
         clientId = "2",
         userAgent = "Mozilla/5.0 (iPad; CPU OS 16_7_10 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1,gzip(gfe)",
         loginSupported = true,
         useSignatureTimestamp = true,
         useWebPoTokens = true,
         includeUserAgentInContext = true,
         )
         */

        val ANDROID_SABR =
            YouTubeClient(
                clientName = "ANDROID",
                clientVersion = "21.02.35",
                clientId = "3",
                userAgent = "com.google.android.youtube/21.02.35 (Linux; U; Android 11) gzip",
                osName = "Android",
                osVersion = "11",
                androidSdkVersion = "30",
                friendlyName = "Android SABR",
                loginSupported = false,
                useSignatureTimestamp = false,
                useWebPoTokens = true,
                requirePoToken = true,
                includeUserAgentInContext = true,
                useSabr = true,
            )

        val ANDROID_NO_SDK_SABR =
            YouTubeClient(
                clientName = "ANDROID",
                clientVersion = "21.02.35",
                clientId = "3",
                userAgent = "com.google.android.youtube/21.02.35 (Linux; U; Android 11) gzip",
                friendlyName = "Android No SDK SABR",
                loginSupported = false,
                useSignatureTimestamp = false,
                useWebPoTokens = true,
                requirePoToken = true,
                includeUserAgentInContext = true,
                useSabr = true,
            )

        val WEB_REMIX_SABR =
            WEB_REMIX.copy(
                friendlyName = "Web Remix SABR",
                requirePoToken = true,
                poTokenBinding = PoTokenBinding.VISITOR_DATA,
                useSabr = true,
            )

        val ANDROID_VR_SABR =
            ANDROID_VR_1_65_10.copy(
                friendlyName = "Android VR SABR",
                useSabr = true,
            )

        val VISIONOS_SABR =
            VISIONOS.copy(
                friendlyName = "visionOS SABR",
                useSabr = true,
            )

        val TVHTML5_SIMPLY_SABR =
            TVHTML5_SIMPLY.copy(
                friendlyName = "TV HTML5 Simply SABR",
                useSabr = true,
            )

        /** !!DISABLED!! Live probes reject player requests with HTTP 400.
         val ANDROID_CREATOR =
         YouTubeClient(
         clientName = "ANDROID_CREATOR",
         clientVersion = "25.03.101",
         clientId = "14",
         userAgent = "com.google.android.apps.youtube.creator/25.03.101 (Linux; U; Android 15; en_US; Pixel 9 Pro Fold; Build/AP3A.241005.015.A2; Cronet/132.0.6779.0)",
         osName = "Android",
         osVersion = "15",
         deviceMake = "Google",
         deviceModel = "Pixel 9 Pro Fold",
         androidSdkVersion = "35",
         buildId = "AP3A.241005.015.A2",
         cronetVersion = "132.0.6779.0",
         packageName = "com.google.android.apps.youtube.creator",
         friendlyName = "Android Studio",
         loginSupported = true,
         useSignatureTimestamp = true,
         includeUserAgentInContext = true,
         )
         */

        /** !!DISABLED!! Returns formats without playable audio URLs.
         val WEB_SAFARI =
         YouTubeClient(
         clientName = "WEB",
         clientVersion = "2.20260114.08.00",
         clientId = "1",
         userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.5 Safari/605.1.15,gzip(gfe)",
         loginSupported = true,
         useSignatureTimestamp = true,
         includeUserAgentInContext = true,
         )
         */

        /** !!DISABLED!! Discord/Android WebView can play with full runtime embed context,
         * but raw player requests return ERROR.
         val WEB_EMBEDDED_PLAYER =
         YouTubeClient(
         clientName = "WEB_EMBEDDED_PLAYER",
         clientVersion = "2.20260630.09.00",
         clientId = "56",
         userAgent = "Mozilla/5.0 (Linux; Android 16; Pixel 9 Pro XL Build/BP4A.251205.006; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/149.0.7827.114 Mobile Safari/537.36",
         osName = "Android",
         osVersion = "16",
         deviceMake = "Google",
         deviceModel = "Pixel 9 Pro XL",
         useSignatureTimestamp = true,
         isEmbedded = true,
         useWebPoTokens = true,
         includeUserAgentInContext = true,
         )
         */

        /** !!DISABLED!! Player requests return UNPLAYABLE.
         val TVHTML5_DOWNGRADED =
         YouTubeClient(
         clientName = "TVHTML5",
         clientVersion = "5.20260114",
         clientId = "7",
         userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
         loginSupported = true,
         loginRequired = true,
         useSignatureTimestamp = false,
         includeUserAgentInContext = true,
         )
         */
    }
}
