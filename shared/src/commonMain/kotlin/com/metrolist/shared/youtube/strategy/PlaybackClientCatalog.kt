package com.metrolist.shared.youtube.strategy

import com.metrolist.shared.api.innertube.models.YouTubeClient

data class PlaybackClientOption(
    val id: String,
    val displayName: String,
    val client: YouTubeClient,
)

object PlaybackClientCatalog {
    const val AUTOMATIC_ID = "AUTO"

    val options =
        listOf(
            PlaybackClientOption("VISIONOS", "visionOS 0.1", YouTubeClient.VISIONOS),
            PlaybackClientOption("ANDROID_VR_1_65_10", "Android VR 1.65.10", YouTubeClient.ANDROID_VR_1_65_10),
            PlaybackClientOption("ANDROID_VR_NO_AUTH", "Android VR 1.61.48 (minimal)", YouTubeClient.ANDROID_VR_NO_AUTH),
            PlaybackClientOption("ANDROID_VR_1_61_48", "Android VR 1.61.48", YouTubeClient.ANDROID_VR_1_61_48),
            PlaybackClientOption("ANDROID_VR_1_43_32", "Android VR 1.43.32", YouTubeClient.ANDROID_VR_1_43_32),
            PlaybackClientOption("WEB_REMIX", "Web Remix", YouTubeClient.WEB_REMIX),
            PlaybackClientOption("WEB_CREATOR", "Web Creator", YouTubeClient.WEB_CREATOR),
            PlaybackClientOption("TVHTML5", "TV HTML5", YouTubeClient.TVHTML5),
            PlaybackClientOption("TVHTML5_SIMPLY", "TV HTML5 Simply", YouTubeClient.TVHTML5_SIMPLY),
            PlaybackClientOption(
                "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                "TV HTML5 Simply Embedded",
                YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
            ),
            PlaybackClientOption("ANDROID_SABR", "Android 21.02.35 (SABR)", YouTubeClient.ANDROID_SABR),
            PlaybackClientOption(
                "ANDROID_NO_SDK_SABR",
                "Android 21.02.35, no SDK (SABR)",
                YouTubeClient.ANDROID_NO_SDK_SABR,
            ),
            PlaybackClientOption("ANDROID_VR_SABR", "Android VR 1.65.10 (SABR)", YouTubeClient.ANDROID_VR_SABR),
            PlaybackClientOption("VISIONOS_SABR", "visionOS 0.1 (SABR)", YouTubeClient.VISIONOS_SABR),
            PlaybackClientOption(
                "TVHTML5_SIMPLY_SABR",
                "TV HTML5 Simply (SABR)",
                YouTubeClient.TVHTML5_SIMPLY_SABR,
            ),
            PlaybackClientOption("WEB_REMIX_SABR", "Web Remix (SABR)", YouTubeClient.WEB_REMIX_SABR),
        )

    fun find(id: String): PlaybackClientOption? = options.firstOrNull { it.id == id }
}
