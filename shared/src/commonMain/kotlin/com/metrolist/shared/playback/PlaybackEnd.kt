package com.metrolist.shared.playback

// AVFoundation can count both the moov duration and fragments for remote M4A streams.
internal fun correctedNativeDurationMs(
    metadataDurationMs: Long,
    nativeDurationMs: Long,
): Long =
    if (metadataDurationMs > 0L && nativeDurationMs >= metadataDurationMs + metadataDurationMs / 2) {
        metadataDurationMs
    } else {
        nativeDurationMs
    }
