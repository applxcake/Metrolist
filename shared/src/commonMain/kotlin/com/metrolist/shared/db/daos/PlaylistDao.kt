package com.metrolist.shared.db.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.metrolist.shared.constants.PlaylistSortType
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSong
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.extensions.reversed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

data class PlaylistLibraryStats(
    val playlistId: String,
    val songCount: Int,
    val playtime: Long?,
)

@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlist_song_map WHERE playlistId = :playlistId ORDER BY position")
    fun playlistSongs(playlistId: String): Flow<List<PlaylistSong>>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY rowId",
    )
    fun playlistsByCreateDateAsc(): Flow<List<Playlist>>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY lastUpdateTime",
    )
    fun playlistsByUpdatedDateAsc(): Flow<List<Playlist>>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY name",
    )
    fun playlistsByNameAsc(): Flow<List<Playlist>>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE isEditable AND bookmarkedAt IS NOT NULL ORDER BY name",
    )
    fun editablePlaylistsByNameAsc(): Flow<List<Playlist>>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY songCount",
    )
    fun playlistsBySongCountAsc(): Flow<List<Playlist>>

    fun playlists(
        sortType: PlaylistSortType,
        descending: Boolean,
    ): Flow<List<Playlist>> =
        when (sortType) {
            PlaylistSortType.CREATE_DATE -> playlistsByCreateDateAsc()
            PlaylistSortType.NAME -> playlistsByNameAsc()
            PlaylistSortType.SONG_COUNT -> playlistsBySongCountAsc()
            PlaylistSortType.LAST_UPDATED -> playlistsByUpdatedDateAsc()
        }.map { it.reversed(descending) }

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE id = :playlistId",
    )
    fun playlist(playlistId: String): Flow<Playlist?>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE isEditable AND bookmarkedAt IS NOT NULL ORDER BY rowId",
    )
    fun editablePlaylistsByCreateDateAsc(): Flow<List<Playlist>>

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE browseId = :browseId",
    )
    fun playlistByBrowseId(browseId: String): Flow<Playlist?>

    @Transaction
    @Query("SELECT COUNT(*) from playlist_song_map WHERE playlistId = :playlistId AND songId = :songId LIMIT 1")
    suspend fun checkInPlaylist(
        playlistId: String,
        songId: String,
    ): Int

    @Query("SELECT songId from playlist_song_map WHERE playlistId = :playlistId AND songId IN (:songIds)")
    suspend fun playlistDuplicates(
        playlistId: String,
        songIds: List<String>,
    ): List<String>

    @Query("UPDATE playlist SET lastUpdateTime = :now WHERE id = :playlistId")
    suspend fun updatePlaylistLastUpdated(
        playlistId: String,
        now: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.UTC),
    )

    @Transaction
    suspend fun addSongToPlaylist(
        playlist: Playlist,
        songIds: List<String>,
    ) {
        var position = localPlaylistSongCount(playlist.id)
        songIds.forEach { id ->
            insert(
                PlaylistSongMap(
                    songId = id,
                    playlistId = playlist.id,
                    position = position++,
                ),
            )
        }
        updatePlaylistLastUpdated(playlist.id)
    }

    @Query("SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = :playlistId")
    suspend fun localPlaylistSongCount(playlistId: String): Int

    @Query(
        """
        SELECT playlist.id AS playlistId,
               COUNT(playlist_song_map.position) AS songCount,
               CASE WHEN COUNT(playlist_song_map.position) = 0 THEN NULL
                    ELSE SUM(CASE WHEN song.totalPlayTime > 0 THEN song.totalPlayTime ELSE 0 END)
               END AS playtime
        FROM playlist
        LEFT JOIN playlist_song_map ON playlist_song_map.playlistId = playlist.id
        LEFT JOIN song ON song.id = playlist_song_map.songId
        WHERE playlist.id IN (:playlistIds)
        GROUP BY playlist.id
        """,
    )
    suspend fun playlistLibraryStats(playlistIds: List<String>): List<PlaylistLibraryStats>

    @Transaction
    @Query(
        """
        UPDATE playlist_song_map SET position =
            CASE
                WHEN position < :fromPosition THEN position + 1
                WHEN position > :fromPosition THEN position - 1
                ELSE :toPosition
            END
        WHERE playlistId = :playlistId AND position BETWEEN MIN(:fromPosition, :toPosition) AND MAX(:fromPosition, :toPosition)
    """,
    )
    suspend fun move(
        playlistId: String,
        fromPosition: Int,
        toPosition: Int,
    )

    @Transaction
    @Query("DELETE FROM playlist_song_map WHERE playlistId = :playlistId")
    suspend fun clearPlaylist(playlistId: String)

    @Transaction
    @Query("UPDATE playlist_song_map SET position = position - 1 WHERE playlistId = :playlistId AND position > :fromPosition")
    suspend fun decrementPositionsAfter(
        playlistId: String,
        fromPosition: Int,
    )

    @Transaction
    @Query("SELECT * FROM playlist_song_map WHERE songId = :songId")
    suspend fun playlistSongMaps(songId: String): List<PlaylistSongMap>

    @Transaction
    @Query("SELECT * FROM playlist_song_map WHERE playlistId = :playlistId AND position >= :from ORDER BY position")
    suspend fun playlistSongMaps(
        playlistId: String,
        from: Int,
    ): List<PlaylistSongMap>

    @Query(
        "DELETE FROM playlist WHERE id = :id OR browseId = :id OR browseId = :normalizedId OR browseId = 'VL' || :normalizedId",
    )
    suspend fun deletePlaylistById(
        id: String,
        normalizedId: String = id.removePrefix("VL"),
    )

    @Query(
        "SELECT * FROM playlist WHERE id = :id OR browseId = :id OR browseId = :normalizedId OR browseId = 'VL' || :normalizedId LIMIT 1",
    )
    suspend fun findPlaylistEntity(
        id: String,
        normalizedId: String = id.removePrefix("VL"),
    ): PlaylistEntity?

    @Transaction
    @Query(
        "SELECT *, COALESCE(NULLIF((SELECT COUNT(*) FROM playlist_song_map WHERE playlistId = playlist.id), 0), remoteSongCount, 0) AS songCount FROM playlist WHERE name LIKE '%' || :query || '%' LIMIT :previewSize",
    )
    fun searchPlaylists(
        query: String,
        previewSize: Int = Int.MAX_VALUE,
    ): Flow<List<Playlist>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(playlist: PlaylistEntity)

    @Upsert
    suspend fun upsert(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(map: PlaylistSongMap)

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Delete
    suspend fun delete(playlist: PlaylistEntity)

    @Delete
    suspend fun delete(playlistSongMap: PlaylistSongMap)

    @Query("SELECT * FROM playlist WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findPlaylistByName(name: String): PlaylistEntity?

    @Query("SELECT COUNT(*) FROM playlist WHERE name = :name COLLATE NOCASE")
    suspend fun countPlaylistsByName(name: String): Int

    @Query("SELECT * FROM playlist ORDER BY name")
    fun allPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist WHERE bookmarkedAt IS NOT NULL ORDER BY name")
    fun bookmarkedPlaylists(): Flow<List<PlaylistEntity>>
}
