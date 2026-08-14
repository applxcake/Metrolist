package com.metrolist.shared.model

enum class MusicVideoType {
    OMV,
    UGC,
    VIDEO,
    ATV,
    PODCAST_EPISODE,
    UNKNOWN,
}

private val OMV_MARKERS = listOf("OMV")
private val UGC_MARKERS = listOf("UGC")
private val VIDEO_MARKERS = listOf("MUSIC_VIDEO_TYPE_VIDEO")
private val ATV_MARKERS = listOf("ATV")
private val PODCAST_MARKERS = listOf("PODCAST_EPISODE")

fun parseMusicVideoType(raw: String?): MusicVideoType {
    val type = raw?.uppercase().orEmpty()
    if (type.isBlank()) return MusicVideoType.UNKNOWN
    if (OMV_MARKERS.any { it in type }) return MusicVideoType.OMV
    if (UGC_MARKERS.any { it in type }) return MusicVideoType.UGC
    if (VIDEO_MARKERS.any { it in type }) return MusicVideoType.VIDEO
    if (ATV_MARKERS.any { it in type }) return MusicVideoType.ATV
    if (PODCAST_MARKERS.any { it in type }) return MusicVideoType.PODCAST_EPISODE
    return MusicVideoType.UNKNOWN
}

fun isVideoType(raw: String?): Boolean =
    when (parseMusicVideoType(raw)) {
        MusicVideoType.OMV, MusicVideoType.UGC, MusicVideoType.VIDEO -> true
        else -> false
    }

fun isOfficialVideoType(raw: String?): Boolean = parseMusicVideoType(raw) == MusicVideoType.OMV

fun officialVideoThumbnailUrl(videoId: String): String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
