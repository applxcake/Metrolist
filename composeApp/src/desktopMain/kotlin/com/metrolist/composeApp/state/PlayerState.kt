/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.composeApp.constants.RepeatMode
import com.metrolist.composeApp.utils.HistoryEntry
import com.metrolist.composeApp.utils.HistoryStat
import com.metrolist.composeApp.utils.ScrobbleManager
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import kotlinx.serialization.json.Json
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object PlayerState {
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    val player = MusicPlayer()
    val queue = MusicQueue()
    internal val scrobbleManager = ScrobbleManager(scope)

    var currentTrack: SongItem? by mutableStateOf(null)
    var isPlaying by mutableStateOf(false)
    var progress by mutableStateOf(0f)
    var volume by SettingsState::volume
    var crossfadeEnabled by SettingsState::crossfadeEnabled
    var crossfadeDuration by SettingsState::crossfadeDuration
    internal var crossfadeOutJob: Job? = null
    internal var crossfadeInJob: Job? = null
    internal var crossfadeOutTriggered = false

    var isExpanded by SettingsState::isExpanded
    var shuffleEnabled by SettingsState::shuffleEnabled
    var repeatMode by mutableStateOf(RepeatMode.OFF)

    internal var recommendationPool: List<SongItem> = emptyList()
    internal var recommendationCursor = 0
    internal val queuedSongIds = linkedSetOf<String>()

    var swapPlayerControls by SettingsState::swapPlayerControls
    var animatedGradient by SettingsState::animatedGradient

    // Liked songs
    var likedSongs by mutableStateOf(loadLikedSongs())
    var userPlaylists by mutableStateOf<List<PlaylistItem>>(emptyList())
    var showAddToPlaylistSong by mutableStateOf<SongItem?>(null)

    private fun loadLikedSongs(): List<SongItem> {
        val jsonString = AppSettings.settings.getString("LIKED_SONGS_JSON", "[]")
        return try {
            Json.decodeFromString<List<SongItem>>(jsonString)
        } catch (_: Exception) {
            val oldIds =
                AppSettings.settings.getString("LIKED_SONG_IDS", "")
                    .split(",")
                    .filter { it.isNotBlank() }
            oldIds.map { id ->
                SongItem(
                    id = id,
                    title = "Liked Song",
                    artists = listOf(),
                    thumbnail = "https://img.youtube.com/vi/$id/maxresdefault.jpg",
                    duration = null,
                    album = null,
                )
            }
        }
    }

    fun saveLikedSongs() {
        try {
            val jsonString = Json.encodeToString(likedSongs)
            AppSettings.settings.putString("LIKED_SONGS_JSON", jsonString)
        } catch (_: Exception) {
            val ids = likedSongs.map { it.id }.joinToString(",")
            AppSettings.settings.putString("LIKED_SONG_IDS", ids)
        }
    }

    fun isLiked(songId: String): Boolean = likedSongs.any { it.id == songId }

    // Sleep timer
    var sleepTimerEnabled by mutableStateOf(false)
    var sleepTimerTimeLeftMs by mutableStateOf(0L)
    var sleepTimerStopAfterCurrentSong by mutableStateOf(false)
    internal var sleepTimerJob: Job? = null
    internal var preSleepVolume: Float = 1f

    // Related songs for expanded player
    var relatedSongs by mutableStateOf<List<SongItem>>(emptyList())
    var isRelatedLoading by mutableStateOf(false)
    internal var lastRelatedFetchId: String? = null

    // Play history
    var historyEntries by mutableStateOf<List<HistoryEntry>>(emptyList())
    var topSongs by mutableStateOf<List<HistoryStat>>(emptyList())

    // Playback time tracking for YouTube sync
    internal var currentPlaybackSongId: String? = null
    internal var playbackStartTimeMs: Long = 0L
    internal var accumulatedPlayTimeMs: Long = 0L
    internal var isCurrentlyPlaying: Boolean = false
    internal var hasSyncedCurrentSongToYouTube: Boolean = false
    internal var youtubeSyncJob: Job? = null
    internal val YOUTUBE_SYNC_INTERVAL_MS = 5_000L

    // Miniplayer
    var showMiniplayer by SettingsState::showMiniplayer
    var miniplayerNightMode by SettingsState::miniplayerNightMode
    var miniplayerFocusMode by SettingsState::miniplayerFocusMode

    fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
        queue.toggleShuffle()
        SettingsState.toggleShuffle(shuffleEnabled)
    }

    fun cycleRepeatMode() {
        repeatMode =
            when (repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
    }

    fun setVolumeLevel(level: Float) {
        volume = level
        player.setVolume((level * 100).toInt())
        SettingsState.updateVolume(level)
    }

    fun toggleCrossfade(enabled: Boolean) {
        crossfadeEnabled = enabled
        SettingsState.updateCrossfade(enabled)
        if (!enabled) {
            crossfadeOutJob?.cancel()
            crossfadeInJob?.cancel()
            crossfadeOutTriggered = false
            player.setVolume((volume * 100).toInt())
        }
    }

    fun updateCrossfadeDuration(seconds: Float) {
        crossfadeDuration = seconds
        SettingsState.updateCrossfadeDuration(seconds)
    }

    internal fun triggerCrossfadeOut(remainingMs: Long) {
        crossfadeOutJob?.cancel()
        crossfadeOutJob =
            scope.launch {
                val steps = 20
                val startVolume = (volume * 100).toInt()
                val stepDelayMs = (remainingMs / steps).coerceAtLeast(50L)
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val eased = 1f - t * t
                    player.setVolume((startVolume * eased).toInt().coerceAtLeast(0))
                    delay(stepDelayMs)
                }
                player.setVolume(0)
            }
    }

    internal fun triggerCrossfadeIn() {
        crossfadeInJob?.cancel()
        crossfadeInJob =
            scope.launch {
                val steps = 20
                val targetVolume = (volume * 100).toInt()
                val stepDelayMs = (crossfadeDuration * 1000f / steps).toLong().coerceAtLeast(50L)
                player.setVolume(0)
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val eased = t * t
                    player.setVolume((targetVolume * eased).toInt())
                    delay(stepDelayMs)
                }
                player.setVolume(targetVolume)
            }
    }

    fun toggleSwapPlayerControls(enabled: Boolean) {
        swapPlayerControls = enabled
        SettingsState.toggleSwapPlayerControls(enabled)
    }

    fun toggleAnimatedGradient(enabled: Boolean) {
        animatedGradient = enabled
        SettingsState.toggleAnimatedGradient(enabled)
    }
}
