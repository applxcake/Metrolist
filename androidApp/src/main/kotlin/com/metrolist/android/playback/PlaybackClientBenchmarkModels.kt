package com.metrolist.android.playback

import androidx.media3.common.PlaybackException
import com.metrolist.shared.model.SongItem

data class PlaybackClientBenchmarkProbe(
    val song: SongItem,
    val isKidsContent: Boolean? = null,
    val isAgeRestricted: Boolean? = null,
)

data class PlaybackClientBenchmarkResolved(
    val requestedClientId: String,
    val actualClientName: String,
    val actualProfileId: String,
    val isSabr: Boolean,
)

data class PlaybackClientBenchmarkFailure(
    val kind: PlaybackClientBenchmarkFailureKind,
    val mediaId: String?,
    val errorCode: Int? = null,
    val detail: String? = null,
    val causeClass: String?,
)

enum class PlaybackClientBenchmarkFailureKind {
    PLAYER_ERROR,
    FALLBACK,
    STALL,
}

interface PlaybackClientBenchmarkObserver {
    fun onPlayerError(
        mediaId: String?,
        error: PlaybackException,
    )
}
