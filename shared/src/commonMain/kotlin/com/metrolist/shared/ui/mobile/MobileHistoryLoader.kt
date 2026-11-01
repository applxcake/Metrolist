package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.db.HistoryCursor
import com.metrolist.shared.db.StoredHistoryRow
import kotlinx.coroutines.CancellationException

internal class MobileHistoryLoader(
    private val read: suspend (Int, HistoryCursor?) -> List<StoredHistoryRow>,
) {
    var rows by mutableStateOf(emptyList<StoredHistoryRow>())
        private set
    var hasMore by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(true)
        private set
    var loadingPage by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    private var generation = 0L

    suspend fun refresh(needsAll: Boolean): Boolean {
        val requestGeneration = ++generation
        loadingPage = false
        isLoading = true
        failed = false
        try {
            val limit = if (needsAll) Int.MAX_VALUE else maxOf(100, rows.size)
            val refreshed = read(limit, null)
            if (requestGeneration != generation) return false
            rows = refreshed
            hasMore = rows.size == limit && !needsAll
            return true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (requestGeneration == generation) failed = true
            return false
        } finally {
            if (requestGeneration == generation) isLoading = false
        }
    }

    suspend fun loadMore(needsAll: Boolean) {
        if (!hasMore || loadingPage || isLoading || needsAll) return
        val last = rows.lastOrNull() ?: return
        val requestGeneration = generation
        loadingPage = true
        try {
            val page = read(100, HistoryCursor(last.playedAt, last.id, last.remoteOrder))
            if (requestGeneration != generation) return
            rows = rows + page
            hasMore = page.size == 100
            failed = false
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            if (requestGeneration == generation) failed = true
        } finally {
            if (requestGeneration == generation) loadingPage = false
        }
    }
}
