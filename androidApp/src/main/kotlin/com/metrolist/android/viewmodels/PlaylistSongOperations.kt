package com.metrolist.android.viewmodels

import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlist.addSongToStoredPlaylist
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

internal enum class AddSongToPlaylistResult {
    Added,
    AlreadyPresent,
}

internal suspend fun createEditablePlaylist(
    database: MusicDatabase,
    name: String,
): Result<Playlist> =
    try {
        val normalizedName = name.trim()
        val remoteId = GlobalYouTubeRepository.instance.createPlaylist(normalizedName).getOrThrow()
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        val entity =
            PlaylistEntity(
                name = normalizedName,
                browseId = remoteId.removePrefix("VL"),
                createdAt = now,
                lastUpdateTime = now,
                bookmarkedAt = now,
                isEditable = true,
                isAutoSync = true,
            )
        database.dao().insert(entity)
        Result.success(Playlist(entity, songCount = 0))
    } catch (error: kotlinx.coroutines.CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

internal suspend fun addSongToPlaylist(
    database: MusicDatabase,
    playlist: Playlist,
    song: SongItem,
    allowDuplicate: Boolean = false,
): AddSongToPlaylistResult {
    val result =
        addSongToStoredPlaylist(
            database,
            GlobalYouTubeRepository.instance,
            playlist.id,
            song,
            allowDuplicate,
        )
    val error = result.exceptionOrNull()
    if (error is PlaylistSongAlreadyPresentException) return AddSongToPlaylistResult.AlreadyPresent
    if (error != null) throw error
    return AddSongToPlaylistResult.Added
}
