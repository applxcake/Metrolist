package com.metrolist.android.viewmodels

import androidx.room.withTransaction
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class AddSongToPlaylistResult {
    Added,
    AlreadyPresent,
}

private val addSongToPlaylistMutex = Mutex()

internal suspend fun addSongToPlaylist(
    database: MusicDatabase,
    playlist: Playlist,
    song: SongItem,
    allowDuplicate: Boolean = false,
): AddSongToPlaylistResult = addSongToPlaylistMutex.withLock {
    val dao = database.dao()
    if (!allowDuplicate && dao.checkInPlaylist(playlist.id, song.id) > 0) {
        return@withLock AddSongToPlaylistResult.AlreadyPresent
    }

    val remoteId = playlist.playlist.browseId
    if (!allowDuplicate && remoteId != null) {
        val alreadyRemote = GlobalYouTubeRepository.instance.playlistContainsSong(remoteId, song.id)
        if (alreadyRemote) return@withLock AddSongToPlaylistResult.AlreadyPresent
    }

    val previousMaps = dao.playlistSongMaps(song.id).filter { it.playlistId == playlist.id }
    val insertedMap = database.withTransaction {
        if (dao.getSongById(song.id) == null) {
            dao.upsert(
                SongEntity(
                    id = song.id,
                    title = song.title,
                    duration = song.duration?.toInt() ?: -1,
                    thumbnailUrl = song.thumbnail,
                    albumId = song.album?.id,
                    albumName = song.album?.name,
                    explicit = song.isExplicit,
                    libraryAddToken = song.libraryAddToken,
                    libraryRemoveToken = song.libraryRemoveToken,
                    isUploaded = song.isUploaded,
                    uploadEntityId = song.uploadEntityId,
                    isVideo = song.musicVideoType != null && song.musicVideoType != "MUSIC_VIDEO_TYPE_ATV",
                ),
            )
            song.artists.forEachIndexed { index, artist ->
                val artistId = artist.id ?: ArtistEntity.generateArtistId()
                dao.upsert(
                    ArtistEntity(
                        id = artistId,
                        name = artist.name,
                        thumbnailUrl = artist.thumbnail,
                        isLocal = artist.id == null,
                    ),
                )
                dao.upsert(SongArtistMap(songId = song.id, artistId = artistId, position = index))
            }
        }
        dao.addSongToPlaylist(playlist, listOf(song.id))
        dao.playlistSongMaps(song.id)
            .filter { it.playlistId == playlist.id }
            .firstOrNull { it !in previousMaps }
    }

    try {
        remoteId?.let { id ->
            GlobalYouTubeRepository.instance.addToPlaylist(id, song.id).getOrThrow()
        }
    } catch (error: Throwable) {
        insertedMap?.let { dao.delete(it) }
        throw error
    }

    AddSongToPlaylistResult.Added
}
