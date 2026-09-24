package com.metrolist.shared.db.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.FormatEntity
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.db.entities.SetVideoIdEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheDao {
    @Transaction
    @Query("SELECT * FROM set_video_id WHERE videoId = :videoId")
    suspend fun getSetVideoId(videoId: String): SetVideoIdEntity?

    @Transaction
    @Query("SELECT * FROM format WHERE id = :id")
    fun format(id: String?): Flow<FormatEntity?>

    @Transaction
    @Query("SELECT * FROM lyrics WHERE id = :id")
    fun lyrics(id: String?): Flow<LyricsEntity?>

    @Query("SELECT * FROM lyrics WHERE id = :id")
    suspend fun cachedLyrics(id: String): LyricsEntity?

    @Transaction
    suspend fun cacheLyricsIfUnchanged(
        lyrics: LyricsEntity,
        expected: LyricsEntity?,
    ): LyricsEntity? {
        val current = cachedLyrics(lyrics.id)
        // An offset-only row may appear while the first lyrics fetch is in flight.
        val previous = expected ?: LyricsEntity(id = lyrics.id, lyrics = "")
        if (current != expected && (current?.lyrics != previous.lyrics || current.provider != previous.provider)) return current
        val updated = lyrics.copy(offsetMs = current?.offsetMs ?: lyrics.offsetMs)
        upsert(updated)
        return updated
    }

    @Query("SELECT offsetMs FROM lyrics WHERE id = :id")
    suspend fun lyricsOffset(id: String): Int?

    @Query("SELECT lyricsOffset FROM song WHERE id = :id")
    suspend fun legacyLyricsOffset(id: String): Int?

    @Query("UPDATE lyrics SET offsetMs = :offsetMs WHERE id = :id")
    suspend fun updateLyricsOffset(
        id: String,
        offsetMs: Int,
    ): Int

    @Transaction
    suspend fun saveLyrics(lyrics: LyricsEntity) {
        val offsetMs = lyricsOffset(lyrics.id) ?: legacyLyricsOffset(lyrics.id) ?: lyrics.offsetMs
        upsert(lyrics.copy(offsetMs = offsetMs))
    }

    @Transaction
    suspend fun setLyricsOffset(
        id: String,
        offsetMs: Int,
    ) {
        if (updateLyricsOffset(id, offsetMs) == 0) {
            upsert(LyricsEntity(id = id, lyrics = "", offsetMs = offsetMs))
        }
    }

    @Transaction
    @Query("SELECT * FROM cached_audio WHERE songId = :songId")
    suspend fun cachedAudio(songId: String): CachedAudioEntity?

    @Transaction
    @Query("SELECT * FROM cached_audio WHERE kind = :kind ORDER BY cachedAt DESC")
    fun cachedAudioByKind(kind: String): Flow<List<CachedAudioEntity>>

    @Transaction
    @Query("SELECT * FROM cached_audio ORDER BY cachedAt DESC")
    fun cachedAudio(): Flow<List<CachedAudioEntity>>

    @Transaction
    @Query("SELECT * FROM cached_audio WHERE kind = :kind ORDER BY lastAccessedAt ASC")
    suspend fun cachedAudioByLastAccessed(kind: String): List<CachedAudioEntity>

    @Query("SELECT COALESCE(SUM(fileSize), 0) FROM cached_audio WHERE kind = :kind")
    suspend fun cachedAudioSize(kind: String): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(setVideoIdEntity: SetVideoIdEntity)

    @Delete
    suspend fun delete(lyrics: LyricsEntity)

    @Upsert
    suspend fun upsert(lyrics: LyricsEntity)

    @Upsert
    suspend fun upsert(format: FormatEntity)

    @Upsert
    suspend fun upsert(cachedAudio: CachedAudioEntity)

    @Query("UPDATE cached_audio SET lastAccessedAt = :timestamp WHERE songId = :songId")
    suspend fun updateCachedAudioLastAccessed(
        songId: String,
        timestamp: Long,
    )

    @Query("DELETE FROM cached_audio WHERE songId = :songId")
    suspend fun deleteCachedAudio(songId: String)

    @Query("DELETE FROM format WHERE id = :id")
    suspend fun deleteFormat(id: String)

    @Query("DELETE FROM cached_audio WHERE kind = :kind")
    suspend fun clearCachedAudio(kind: String)
}
