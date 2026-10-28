package com.metrolist.shared.db.entities

/** A history entry means played, not necessarily completed. Position is the resumable checkpoint. */
data class EpisodeListeningProgress(
    val id: String,
    val duration: Int,
    val playbackPosition: Long?,
    val played: Boolean,
) {
    val hasStarted: Boolean get() = played || (playbackPosition ?: 0) > 0

    fun fraction(durationSeconds: Long? = null): Float? {
        val seconds = durationSeconds?.takeIf { it > 0 } ?: duration.toLong()
        val position = playbackPosition?.takeIf { it > 0 } ?: return null
        if (seconds <= 0) return null
        return (position.toDouble() / (seconds.toDouble() * 1000)).toFloat().coerceIn(0f, 1f)
    }
}
