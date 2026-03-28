/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.music.ui.screens.AccountUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        loadAccountStats()
    }

    private fun loadAccountStats() {
        viewModelScope.launch {
            // In a real implementation, these would come from database queries
            _uiState.value = AccountUiState(
                totalSongs = generateMockStat(50, 500),
                totalPlaylists = generateMockStat(5, 25),
                totalHours = generateMockStat(20, 200)
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            try {
                // Clear authentication-related preferences
                val sharedPrefs = context.getSharedPreferences("metrolist_prefs", Context.MODE_PRIVATE)
                with(sharedPrefs.edit()) {
                    remove("account_name")
                    remove("account_email")
                    remove("account_channel_handle")
                    remove("inner_tube_cookie")
                    remove("visitor_data")
                    remove("data_sync_id")
                    apply()
                }

                // Clear any cached user data
                clearUserSpecificData()

                // Reset UI state
                _uiState.value = AccountUiState()

            } catch (e: Exception) {
                // Handle logout error
                e.printStackTrace()
            }
        }
    }

    fun clearLocalData() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isClearing = true)

                // In a real implementation, this would:
                // 1. Clear database (listening history, cached songs, etc.)
                // 2. Clear app cache directories
                // 3. Reset user preferences (excluding login info)
                // 4. Clear downloaded content

                // Mock clearing process
                kotlinx.coroutines.delay(1000)

                // Reset stats
                _uiState.value = AccountUiState()

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _uiState.value = _uiState.value.copy(isClearing = false)
            }
        }
    }

    fun exportAccountData() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isExporting = true)

                // In a real implementation, this would:
                // 1. Gather user data (playlists, history, preferences)
                // 2. Create JSON/CSV export file
                // 3. Save to Downloads folder or share via intent
                // 4. Notify user of completion

                // Mock export process
                kotlinx.coroutines.delay(2000)

                // For now, just show a success message
                // In production, would trigger file creation and sharing

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _uiState.value = _uiState.value.copy(isExporting = false)
            }
        }
    }

    private fun clearUserSpecificData() {
        // Clear any user-specific cached data
        // This could include:
        // - Thumbnails cache
        // - Search history
        // - Recently played
        // - Downloaded songs
    }

    private fun generateMockStat(min: Int, max: Int): Int {
        return (min..max).random()
    }

    fun refreshStats() {
        loadAccountStats()
    }

    fun getAccountSummary(): String {
        val state = _uiState.value
        return buildString {
            appendLine("Account Summary")
            appendLine("===============")
            appendLine("Songs Played: ${state.totalSongs}")
            appendLine("Playlists: ${state.totalPlaylists}")
            appendLine("Hours Listened: ${state.totalHours}")
            appendLine("Generated on: ${java.util.Date()}")
        }
    }
}