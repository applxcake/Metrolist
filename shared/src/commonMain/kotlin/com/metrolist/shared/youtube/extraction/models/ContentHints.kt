package com.metrolist.shared.youtube.extraction.models

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog

data class ContentHints(
    val isExplicit: Boolean? = null,
    val isKidsContent: Boolean? = null,
    val isAgeRestricted: Boolean? = null,
    val isLive: Boolean? = null,
    val isUploaded: Boolean? = null,
    val isLocal: Boolean? = null,
    val endpointParams: String? = null,
    val wantVideo: Boolean = false,
    val playbackClientOverrideId: String? = null,
    val sabrFirst: Boolean = false,
    val videoQuality: MusicVideoQuality = MusicVideoQuality.AUTO,
    val sourceSong: SongItem? = null,
)

fun ContentHints.diagnosticSummary(): String =
    listOf(
        "explicit=$isExplicit",
        "kids=$isKidsContent",
        "ageRestricted=$isAgeRestricted",
        "live=$isLive",
        "uploaded=$isUploaded",
        "local=$isLocal",
        "endpointParamsPresent=${endpointParams != null}",
        "wantVideo=$wantVideo",
        "clientOverride=$playbackClientOverrideId",
        "sabrFirst=$sabrFirst",
        "videoQuality=$videoQuality",
        "sourceSongPresent=${sourceSong != null}",
    ).joinToString(prefix = "{", postfix = "}")

private val LIVE_WORD_REGEX = Regex("\\blive\\b", RegexOption.IGNORE_CASE)

fun SongItem.toContentHints(): ContentHints {
    val normalizedType = musicVideoType?.uppercase()
    val devtoolsPlaybackSelection = Settings.shared.devtoolsPlaybackClient

    val kidsHint =
        when {
            normalizedType?.contains("KIDS") == true -> true
            normalizedType?.contains("YTKIDS") == true -> true
            else -> null
        }

    val liveHint =
        when {
            normalizedType?.contains("LIVE") == true -> true
            else -> null
        }

    return ContentHints(
        isExplicit = isExplicit,
        isKidsContent = kidsHint,
        isLive = liveHint,
        isUploaded = isUploaded,
        isLocal = isLocal,
        endpointParams = endpointParams,
        playbackClientOverrideId =
            devtoolsPlaybackSelection
                .takeUnless { it == PlaybackClientCatalog.AUTOMATIC_ID || it == PlaybackClientCatalog.SABR_FIRST_ID }
                ?.takeIf { PlaybackClientCatalog.findDevtoolsOverride(it) != null },
        sabrFirst = devtoolsPlaybackSelection == PlaybackClientCatalog.SABR_FIRST_ID,
        wantVideo = isVideoSong || liveHint == true,
        videoQuality = Settings.shared.musicVideoQuality,
        sourceSong = this,
    )
}
