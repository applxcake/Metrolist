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

    suspend fun refresh(needsAll: Boolean): Boolean {
        isLoading = true
        failed = false
        try {
            val limit = if (needsAll) Int.MAX_VALUE else maxOf(100, rows.size)
            rows = read(limit, null)
            hasMore = rows.size == limit && !needsAll
            return true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
            return false
        } finally {
            isLoading = false
        }
    }

    suspend fun loadMore(needsAll: Boolean) {
        if (!hasMore || loadingPage || isLoading || needsAll) return
        val last = rows.lastOrNull() ?: return
        loadingPage = true
        try {
            val page = read(100, HistoryCursor(last.playedAt, last.id))
            rows = rows + page
            hasMore = page.size == 100
            failed = false
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        } finally {
            loadingPage = false
        }
    }
}
