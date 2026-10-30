package com.metrolist.desktop.state.content

import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal data class PlaylistSongReorder(
    val sections: Map<String, List<YTItem>>,
    val setVideoId: String?,
    val successorSetVideoId: String?,
    val localMappingId: Int? = null,
    val successorLocalMappingId: Int? = null,
)

internal fun Map<String, List<YTItem>>.reorderPlaylistSong(
    song: SongItem,
    target: SongItem,
    afterTarget: Boolean,
): PlaylistSongReorder? {
    val local = song.playlistLocalMappingId != null

    fun SongItem.matches(other: SongItem): Boolean =
        if (local) playlistLocalMappingId == other.playlistLocalMappingId else playlistSetVideoId == other.playlistSetVideoId
    if (local) {
        if (target.playlistLocalMappingId == null) return null
    } else if (song.playlistSetVideoId == null || target.playlistSetVideoId == null) {
        return null
    }
    if (song.matches(target)) return null
    val songs = playlistSongs().toMutableList()
    val from = songs.indexOfFirst { it.matches(song) }
    if (from < 0 || songs.none { it.matches(target) }) return null
    val moving = songs.removeAt(from)
    val targetIndex = songs.indexOfFirst { it.matches(target) }
    val insertionIndex = targetIndex + if (afterTarget) 1 else 0
    songs.add(insertionIndex, moving)
    val sections = filterKeys { it.equals("header", ignoreCase = true) || it.contains("suggest", ignoreCase = true) }
    return PlaylistSongReorder(
        sections = sections + ("songs" to songs),
        setVideoId = song.playlistSetVideoId,
        localMappingId = song.playlistLocalMappingId,
        successorLocalMappingId = songs.getOrNull(insertionIndex + 1)?.playlistLocalMappingId,
        successorSetVideoId = songs.getOrNull(insertionIndex + 1)?.playlistSetVideoId,
    )
}

internal suspend fun commitRemotePlaylistReorder(
    database: MusicDatabase,
    playlistId: String,
    move: PlaylistSongReorder,
    remoteMove: suspend () -> Result<Unit>,
): Result<Unit> =
    try {
        remoteMove().getOrThrow()
        // Once accepted remotely, finish the local update even if the view goes away.
        withContext(NonCancellable) {
            database.withDatabaseTransaction {
                val dao = database.dao()
                val local =
                    dao.findPlaylistEntity(playlistId)
                        ?: dao.findPlaylistEntity("VL${playlistId.removePrefix("VL")}")
                        ?: dao.findPlaylistEntity(playlistId.removePrefix("VL"))
                if (local != null) {
                    val mappings = dao.playlistSongMaps(local.id, 0)
                    val from = mappings.indexOfFirst { it.setVideoId == move.setVideoId }
                    val to =
                        if (move.successorSetVideoId != null) {
                            val successor = mappings.indexOfFirst { it.setVideoId == move.successorSetVideoId }
                            if (successor >= 0) (if (from < successor) successor - 1 else successor) else -1
                        } else {
                            mappings.lastIndex
                        }
                    if (from >= 0 && to >= 0 && from != to) dao.move(local.id, mappings[from].position, mappings[to].position)
                }
            }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
