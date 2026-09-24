package com.metrolist.shared.youtube.playback

import com.metrolist.shared.db.entities.FormatEntity

internal fun PlaybackResource.toCachedFormatEntity(
    id: String,
    mimeType: String?,
    contentLengthBytes: Long,
): FormatEntity? {
    val itag = itag ?: return null
    val storedMimeType = mimeType?.takeIf(String::isNotBlank) ?: return null
    val codecs = codecs?.takeIf(String::isNotBlank) ?: return null
    val bitrate = bitrate ?: return null
    return FormatEntity(
        id = id,
        itag = itag,
        mimeType = storedMimeType,
        codecs = codecs,
        bitrate = bitrate,
        sampleRate = sampleRate,
        contentLength = contentLengthBytes,
        loudnessDb = loudnessDb,
        perceptualLoudnessDb = null,
        playbackUrl = null,
    )
}

internal fun PlaybackResource.withCachedFormat(format: FormatEntity?): PlaybackResource =
    format?.let {
        copy(
            itag = it.itag,
            mimeType = it.mimeType,
            codecs = it.codecs,
            bitrate = it.bitrate,
            sampleRate = it.sampleRate,
            loudnessDb = it.loudnessDb,
            contentLengthBytes = it.contentLength,
        )
    } ?: this
