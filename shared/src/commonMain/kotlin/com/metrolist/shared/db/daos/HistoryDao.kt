package com.metrolist.shared.db.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.EventWithSong
import com.metrolist.shared.db.entities.RecognitionHistory
import com.metrolist.shared.db.entities.SearchHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    // ==================== EVENT & HISTORY QUERIES ====================

    @Transaction
    @Query("SELECT * FROM event ORDER BY rowId DESC")
    fun events(): Flow<List<EventWithSong>>

    @Transaction
    @Query("SELECT * FROM event ORDER BY rowId ASC LIMIT 1")
    fun firstEvent(): Flow<EventWithSong?>

    @Query("SELECT COUNT(*) FROM event")
    fun eventCount(): Flow<Int>

    @Transaction
    @Query("DELETE FROM event")
    suspend fun clearListenHistory()

    @Transaction
    @Query("SELECT * FROM search_history WHERE `query` LIKE :query || '%' ORDER BY id DESC")
    fun searchHistory(query: String = ""): Flow<List<SearchHistory>>

    @Transaction
    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // ==================== RECOGNITION HISTORY ====================

    @Transaction
    @Query("SELECT * FROM recognition_history ORDER BY recognizedAt DESC")
    fun recognitionHistory(): Flow<List<RecognitionHistory>>

    @Transaction
    @Query("SELECT * FROM recognition_history WHERE id = :id")
    fun recognitionHistoryById(id: Long): Flow<RecognitionHistory?>

    @Transaction
    @Query(
        "SELECT * FROM recognition_history WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' ORDER BY recognizedAt DESC",
    )
    fun searchRecognitionHistory(query: String): Flow<List<RecognitionHistory>>

    @Transaction
    @Query("DELETE FROM recognition_history")
    suspend fun clearRecognitionHistory()

    @Transaction
    @Query("DELETE FROM recognition_history WHERE id = :id")
    suspend fun deleteRecognitionHistoryById(id: Long)

    @Transaction
    @Query("UPDATE recognition_history SET liked = :liked WHERE id = :id")
    suspend fun updateRecognitionHistoryLiked(
        id: Long,
        liked: Boolean,
    )

    @Transaction
    @Query(
        "UPDATE recognition_history SET liked = :liked WHERE trackId = :trackId OR (youtubeVideoId IS NOT NULL AND youtubeVideoId = :trackId)",
    )
    suspend fun updateRecognitionHistoryLikedByTrack(
        trackId: String,
        liked: Boolean,
    )

    @Transaction
    @Query(
        "UPDATE recognition_history SET youtubeVideoId = :youtubeVideoId WHERE trackId = :trackId AND (youtubeVideoId IS NULL OR youtubeVideoId = '')",
    )
    suspend fun updateRecognitionHistoryVideoId(
        trackId: String,
        youtubeVideoId: String,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recognitionHistory: RecognitionHistory): Long

    @Delete
    suspend fun delete(recognitionHistory: RecognitionHistory)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: Event)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(searchHistory: SearchHistory)

    @Delete
    suspend fun delete(searchHistory: SearchHistory)

    @Delete
    suspend fun delete(event: Event)
}
