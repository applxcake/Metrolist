/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import androidx.lifecycle.ViewModel
import com.metrolist.shared.db.daos.DatabaseDao
import org.koin.core.annotation.KoinViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.metrolist.music.di.ApplicationScope
import org.koin.core.annotation.InjectedParam

@KoinViewModel
class PrivacyViewModel constructor(
    private val dao: DatabaseDao,
    @param:ApplicationScope private val scope: CoroutineScope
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
