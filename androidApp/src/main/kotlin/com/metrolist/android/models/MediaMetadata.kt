/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.models

import androidx.compose.runtime.Immutable
import com.metrolist.shared.db.entities.Song
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.isVideoType
import kotlinx.datetime.LocalDateTime

@Immutable
data class MediaMetadata(
    val id: String,
    val title: String,
    val artists: List<Artist>,
    val duration: Int,
    val thumbnailUrl: String? = null,
    val album: Album? = null,
    val setVideoId: String? = null,
    val musicVideoType: String? = null,
    val explicit: Boolean = false,
    val explicitness: Boolean? = null,
    val liked: Boolean = false,
    val likedDate: LocalDateTime? = null,
    val inLibrary: LocalDateTime? = null,
    val libraryAddToken: String? = null,
    val libraryRemoveToken: String? = null,
    val suggestedBy: String? = null,
    val isEpisode: Boolean = false,
    val isUploaded: Boolean = false,
    val uploadEntityId: String? = null,
) {
    val isVideoSong: Boolean
        get() = isVideoType(musicVideoType)

    data class Artist(
        val id: String?,
        val name: String,
    )

    data class Album(
        val id: String?,
        val title: String,
    )

    fun toSongEntity() =
        SongEntity(
            id = id,
            title = title,
            duration = duration,
            thumbnailUrl = thumbnailUrl,
            albumId = album?.id,
            albumName = album?.title,
            explicit = explicit,
            explicitness = explicitness,
            liked = liked,
            likedDate = likedDate,
            inLibrary = inLibrary,
            libraryAddToken = libraryAddToken,
            libraryRemoveToken = libraryRemoveToken,
            isVideo = isVideoSong,
            isEpisode = isEpisode,
            isUploaded = isUploaded,
            uploadEntityId = uploadEntityId,
        )
}

fun Song.toMediaMetadata() =
    MediaMetadata(
        id = song.id,
        title = song.title,
        artists =
            orderedArtists.map {
                MediaMetadata.Artist(
                    id = it.id,
                    name = it.name,
                )
            },
        duration = song.duration,
        thumbnailUrl = song.thumbnailUrl,
        album =
            album?.let {
                MediaMetadata.Album(
                    id = it.id,
                    title = it.title,
                )
            } ?: song.albumId?.let { albumId ->
                MediaMetadata.Album(
                    id = albumId,
                    title = song.albumName.orEmpty(),
                )
            },
        explicit = song.explicit,
        explicitness = song.explicitness ?: song.explicit.takeIf { it },
        // Use a non-ATV type if isVideo is true to indicate it's a video song
        musicVideoType = if (song.isVideo) "MUSIC_VIDEO_TYPE_OMV" else null,
        suggestedBy = null,
        isEpisode = song.isEpisode,
        isUploaded = song.isUploaded,
        uploadEntityId = song.uploadEntityId,
    )

fun SongItem.toMediaMetadata() =
    MediaMetadata(
        id = id,
        title = title,
        artists =
            artists.map {
                MediaMetadata.Artist(
                    id = it.id,
                    name = it.name,
                )
            },
        duration = duration?.toInt() ?: -1,
        thumbnailUrl = thumbnail,
        album =
            album?.let { a ->
                MediaMetadata.Album(
                    id = a.id,
                    title = a.name,
                )
            },
        explicit = isExplicit,
        explicitness = artworkExplicitness,
        setVideoId = null,
        musicVideoType = musicVideoType,
        libraryAddToken = libraryAddToken,
        libraryRemoveToken = libraryRemoveToken,
        suggestedBy = null,
        isEpisode = musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
        isUploaded = isUploaded,
        uploadEntityId = uploadEntityId,
    )

fun EpisodeItem.toMediaMetadata() =
    MediaMetadata(
        id = id,
        title = title,
        artists =
            listOfNotNull(author).map {
                MediaMetadata.Artist(
                    id = it.id,
                    name = it.name,
                )
            },
        duration = duration?.toInt() ?: -1,
        thumbnailUrl = thumbnail,
        album = null,
        explicit = false,
        suggestedBy = null,
        isEpisode = true,
        libraryAddToken = null,
        libraryRemoveToken = null,
    )
