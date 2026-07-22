package com.metrolist.shared.recognition

import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem

data class RecognitionResult(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val coverArtUrl: String? = null,
    val coverArtHqUrl: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val label: String? = null,
    val shazamUrl: String? = null,
    val appleMusicUrl: String? = null,
    val spotifyUrl: String? = null,
    val isrc: String? = null,
    val youtubeVideoId: String? = null,
)

fun RecognitionResult.toSongItem(): SongItem? =
    youtubeVideoId?.takeIf { it.isNotBlank() }?.let { videoId ->
        SongItem(
            id = videoId,
            title = title,
            thumbnail = coverArtHqUrl ?: coverArtUrl,
            artists = listOf(ArtistTiny(id = null, name = artist)),
            album = album?.let { AlbumTiny(id = null, name = it) },
            genre = genre,
        )
    }

sealed interface RecognitionStatus {
    data object Ready : RecognitionStatus

    data object Listening : RecognitionStatus

    data object Processing : RecognitionStatus

    data class Success(
        val result: RecognitionResult,
    ) : RecognitionStatus

    data class NoMatch(
        val message: String = "No matching song found",
    ) : RecognitionStatus

    data class Error(
        val message: String,
    ) : RecognitionStatus
}
