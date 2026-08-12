package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem

internal data class WidgetPlaybackSnapshot(
    val song: SongItem?,
    val isPlaying: Boolean,
    val duration: Long,
    val currentPosition: Long,
    val artworkUrl: String?,
    val isLiked: Boolean,
)

internal data class WidgetPlaybackPresentation(
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val isPlaying: Boolean,
    val isLiked: Boolean,
    val duration: Long,
    val currentPosition: Long,
)

/** Converts player state into the values consumed by widget managers. */
internal class WidgetPlaybackMapper(
    private val notPlayingLabel: String,
    private val tapToPlayLabel: String,
) {
    fun map(snapshot: WidgetPlaybackSnapshot): WidgetPlaybackPresentation {
        val song = snapshot.song
        val artist =
            song
                ?.artists
                ?.joinToString { it.name }
                ?.takeIf { it.isNotBlank() }
                ?: tapToPlayLabel
        return WidgetPlaybackPresentation(
            title = song?.title ?: notPlayingLabel,
            artist = artist,
            artworkUri = snapshot.artworkUrl ?: song?.thumbnail,
            isPlaying = snapshot.isPlaying,
            isLiked = snapshot.isLiked,
            duration = snapshot.duration.takeIf { it > 0 } ?: song?.duration?.times(1000L) ?: 0L,
            currentPosition = snapshot.currentPosition,
        )
    }
}
