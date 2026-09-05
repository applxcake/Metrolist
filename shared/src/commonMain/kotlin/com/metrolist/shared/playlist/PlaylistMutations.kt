package com.metrolist.shared.playlist

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.viewmodels.LibraryDeletionTracker
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

suspend fun renameStoredPlaylist(
    database: MusicDatabase,
    repository: YouTubeRepository,
    id: String,
    name: String,
): Result<Unit> =
    playlistMutation {
        val entity = database.dao().findPlaylistEntity(id)
        val remoteId = remotePlaylistId(entity, id)
        if (remoteId == null && entity == null) throw NoSuchElementException()
        val normalizedName = name.trim()
        if (remoteId != null) repository.renamePlaylist(remoteId, normalizedName).getOrThrow()
        updateLocalPlaylist(database, entity, normalizedName, entity?.description)
    }

suspend fun updateStoredPlaylist(
    database: MusicDatabase,
    repository: YouTubeRepository,
    id: String,
    currentName: String,
    currentDescription: String?,
    name: String,
    description: String,
): Result<Unit> =
    playlistMutation {
        val entity = database.dao().findPlaylistEntity(id)
        val remoteId = remotePlaylistId(entity, id)
        val normalizedName = name.trim()
        val normalizedDescription = description.trim()
        if (remoteId == null && entity == null) throw NoSuchElementException()
        if (remoteId != null) {
            if (normalizedName != currentName) {
                repository.renamePlaylist(remoteId, normalizedName).getOrThrow()
                updateLocalPlaylist(database, entity, normalizedName, entity?.description)
            }
            if (normalizedDescription != currentDescription.orEmpty()) {
                repository.setPlaylistDescription(remoteId, normalizedDescription).getOrThrow()
            }
        }
        updateLocalPlaylist(database, entity, normalizedName, normalizedDescription.ifEmpty { null })
    }

suspend fun deleteStoredPlaylist(
    database: MusicDatabase,
    repository: YouTubeRepository,
    id: String,
): Result<Unit> =
    playlistMutation {
        val entity = database.dao().findPlaylistEntity(id)
        val remoteId = remotePlaylistId(entity, id)
        if (remoteId == null && entity == null) throw NoSuchElementException()
        if (remoteId != null && (entity == null || entity.isEditable)) {
            if (repository.canManagePlaylists()) {
                repository.deletePlaylist(remoteId).getOrThrow()
            }
        }
        if (entity != null) {
            database.dao().clearPlaylist(entity.id)
            database.dao().delete(entity)
        }
        val normalizedId = id.removePrefix("VL")
        database.dao().clearPlaylist(id)
        database.dao().clearPlaylist(normalizedId)
        database.dao().deletePlaylistById(normalizedId)
        database.dao().deletePlaylistById(id)
        database.dao().deletePlaylistById("VL$normalizedId")
        LibraryDeletionTracker.trackDeletedPlaylist(id)
        if (remoteId != null) {
            LibraryDeletionTracker.trackDeletedPlaylist(remoteId)
        }
    }

internal fun remotePlaylistId(
    entity: PlaylistEntity?,
    requestedId: String,
): String? =
    when {
        entity != null && (entity.isLocal || entity.browseId == null) -> null
        entity == null && requestedId.startsWith("LP") -> null
        else -> (entity?.browseId ?: requestedId).removePrefix("VL")
    }

private suspend fun updateLocalPlaylist(
    database: MusicDatabase,
    entity: PlaylistEntity?,
    name: String,
    description: String?,
) {
    if (entity == null) return
    database.dao().update(
        entity.copy(
            name = name,
            description = description,
            lastUpdateTime = Clock.System.now().toLocalDateTime(TimeZone.UTC),
        ),
    )
}

private suspend fun playlistMutation(block: suspend () -> Unit): Result<Unit> =
    try {
        block()
        Result.success(Unit)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }
