/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import com.metrolist.shared.db.daos.DatabaseDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class PrivacyViewModel(
    private val dao: DatabaseDao,
    private val scope: CoroutineScope,
) : ViewModel() {
    fun clearListenHistory() {
        scope.launch {
            dao.clearListenHistory()
        }
    }

    fun clearSearchHistory() {
        scope.launch {
            dao.clearSearchHistory()
        }
    }
}
