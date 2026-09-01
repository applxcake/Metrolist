package com.metrolist.shared.model

import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.state.GlobalYouTubeRepository

suspend fun editSongMetadata(
    database: MusicDatabase,
    song: SongItem,
    title: String,
    artistName: String,
) {
    database.withDatabaseTransaction {
        val dao = database.dao()
        val existing = dao.getSongById(song.id)
        dao.upsert((existing?.song ?: song.toEntity()).copy(title = title))
        ensureSongArtists(database, song, existing == null)

        val firstMap = dao.songArtistMap(song.id).minByOrNull { it.position }
        firstMap?.let { dao.delete(it) }
        val localArtist =
            ArtistEntity(
                id = ArtistEntity.generateArtistId(),
                name = artistName,
                isLocal = true,
            )
        dao.upsert(localArtist)
        dao.upsert(SongArtistMap(song.id, localArtist.id, firstMap?.position ?: 0))
    }
}

suspend fun refetchSongMetadata(
    database: MusicDatabase,
    musicVideoResolver: MusicVideoResolver,
    song: SongItem,
): SongItem? {
    val refreshed = GlobalYouTubeRepository.instance.getSongMetadata(song.id) ?: return null
    musicVideoResolver.evictMapping(song)
    database.withDatabaseTransaction {
        val dao = database.dao()
        val existing = dao.getSongById(song.id)
        val base = existing?.song ?: song.toEntity()
        dao.upsert(
            base.copy(
                title = refreshed.title,
                duration = refreshed.duration?.toInt() ?: base.duration,
                thumbnailUrl = refreshed.thumbnail ?: base.thumbnailUrl,
                albumId = refreshed.album?.id ?: base.albumId,
                albumName = refreshed.album?.name ?: base.albumName,
                explicit = refreshed.isExplicit,
                libraryAddToken = refreshed.libraryAddToken ?: base.libraryAddToken,
                libraryRemoveToken = refreshed.libraryRemoveToken ?: base.libraryRemoveToken,
                isVideo = isVideoType(refreshed.musicVideoType),
            ),
        )

        if (refreshed.artists.isNotEmpty()) {
            dao.songArtistMap(song.id).forEach { dao.delete(it) }
            refreshed.artists.forEachIndexed { index, artist ->
                val artistId = artist.id ?: ArtistEntity.generateArtistId()
                val storedArtist = dao.getArtistById(artistId)
                dao.upsert(
                    storedArtist?.copy(
                        name = artist.name,
                        thumbnailUrl = artist.thumbnail ?: storedArtist.thumbnailUrl,
                    ) ?: ArtistEntity(
                        id = artistId,
                        name = artist.name,
                        thumbnailUrl = artist.thumbnail,
                        isLocal = artist.id == null,
                    ),
                )
                dao.upsert(SongArtistMap(song.id, artistId, index))
            }
        }
    }
    return refreshed.copy(
        id = song.id,
        title = refreshed.title.ifBlank { song.title },
        thumbnail = refreshed.thumbnail ?: song.thumbnail,
        artists = refreshed.artists.ifEmpty { song.artists },
        album = refreshed.album ?: song.album,
        duration = refreshed.duration?.takeIf { it > 0 } ?: song.duration,
        endpointParams = refreshed.endpointParams ?: song.endpointParams,
        libraryAddToken = refreshed.libraryAddToken ?: song.libraryAddToken,
        libraryRemoveToken = refreshed.libraryRemoveToken ?: song.libraryRemoveToken,
        musicVideoType = refreshed.musicVideoType ?: song.musicVideoType,
        year = refreshed.year ?: song.year,
    )
}

private suspend fun ensureSongArtists(
    database: MusicDatabase,
    song: SongItem,
    shouldInsert: Boolean,
) {
    if (!shouldInsert) return
    val dao = database.dao()
    song.artists.forEachIndexed { index, artist ->
        val artistId = artist.id ?: ArtistEntity.generateArtistId()
        dao.upsert(
            dao.getArtistById(artistId)?.copy(
                name = artist.name,
                thumbnailUrl = artist.thumbnail ?: dao.getArtistById(artistId)?.thumbnailUrl,
            ) ?: ArtistEntity(
                id = artistId,
                name = artist.name,
                thumbnailUrl = artist.thumbnail,
                isLocal = artist.id == null,
            ),
        )
        dao.upsert(SongArtistMap(song.id, artistId, index))
    }
}

private fun SongItem.toEntity() =
    SongEntity(
        id = id,
        title = title,
        duration = duration?.toInt() ?: -1,
        thumbnailUrl = thumbnail,
        albumId = album?.id,
        albumName = album?.name,
        explicit = isExplicit,
        libraryAddToken = libraryAddToken,
        libraryRemoveToken = libraryRemoveToken,
        isUploaded = isUploaded,
        isLocal = isLocal,
        uploadEntityId = uploadEntityId,
        isVideo = isVideoType(musicVideoType),
        isEpisode = musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
    )
