/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.music.R
import com.metrolist.music.constants.LyricsEnabledProvidersKey
import com.metrolist.music.constants.LyricsProviderOrderKey
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.theme.DefaultThemeColor
import com.metrolist.music.ui.theme.extractGradientColors
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.get
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerViewModel(
    private val playerConnection: PlayerConnection,
    private val imageLoader: ImageLoader,
    private val context: Context,
    private val lyricsRepository: com.metrolist.shared.repository.LyricsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        // Collect current song
        playerConnection.currentSong
            .onEach { song ->
                _uiState.value =
                    _uiState.value.copy(
                        currentSong =
                            song?.let {
                                SongUiModel(
                                    id = it.id,
                                    title = it.title,
                                    artists = it.artists,
                                    thumbnail = it.thumbnail,
                                    duration = it.duration.toDurationMillis(),
                                    isExplicit = it.isExplicit,
                                    isLiked = it.libraryRemoveToken != null,
                                )
                            },
                    )
                // Extract dominant color when song changes
                song?.thumbnail?.let { extractDominantColor(it) }

                // Load lyrics when song changes
                /* TODO: dont do this since this is a pretty bad idea and only do this when button is clicked */
                song?.let {
                    loadLyrics(
                        songId = it.id,
                        title = it.title,
                        artist = it.artists.firstOrNull()?.name ?: "Unknown",
                        duration = it.duration.toDurationMillis(),
                        album = it.album?.name
                    )
                }
            }.launchIn(viewModelScope)

        // Collect playback state
        playerConnection.isPlaying
            .onEach { isPlaying ->
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            }.launchIn(viewModelScope)

        // Collect progress
        playerConnection.progress
            .onEach { progress ->
                _uiState.value = _uiState.value.copy(progress = progress)
            }.launchIn(viewModelScope)

        // Collect duration
        playerConnection.duration
            .onEach { duration ->
                _uiState.value = _uiState.value.copy(duration = duration)
            }.launchIn(viewModelScope)

        playerConnection.queueSongs
            .onEach { queueSongs ->
                val queueUiItems = queueSongs.map { it.toQueueItemUiModel() }
                _uiState.value = _uiState.value.copy(queueItems = queueUiItems)
            }.launchIn(viewModelScope)

        playerConnection.currentMediaItemIndex
            .onEach { queueIndex ->
                _uiState.value = _uiState.value.copy(currentQueueIndex = queueIndex)
            }.launchIn(viewModelScope)

        playerConnection.isQueueLoading
            .onEach { isLoading ->
                _uiState.value = _uiState.value.copy(isQueueLoading = isLoading)
            }.launchIn(viewModelScope)

        playerConnection.queueTitle
            .onEach { queueTitle ->
                _uiState.value = _uiState.value.copy(queueTitle = queueTitle)
            }.launchIn(viewModelScope)

        // Collect repeat mode
        playerConnection.repeatMode
            .onEach { repeatMode ->
                _uiState.value = _uiState.value.copy(repeatMode = repeatMode)
            }.launchIn(viewModelScope)

        // Collect shuffle mode
        playerConnection.shuffleModeEnabled
            .onEach { isShuffleOn ->
                _uiState.value = _uiState.value.copy(isShuffleOn = isShuffleOn)
            }.launchIn(viewModelScope)

        // TODO: Collect lyrics from lyrics providers
        // TODO: Collect like status from database
    }

    private fun extractDominantColor(thumbnailUrl: String) {
        viewModelScope.launch {
            try {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(thumbnailUrl)
                        .size(100, 100)
                        .build()

                val result = imageLoader.execute(request)
                if (result is SuccessResult) {
                    val bitmap = result.image.toBitmap()
                    val palette =
                        withContext(Dispatchers.Default) {
                            Palette
                                .from(bitmap)
                                .maximumColorCount(8)
                                .generate()
                        }

                    val primaryColorInt =
                        palette.dominantSwatch?.rgb ?: palette.vibrantSwatch?.rgb
                            ?: palette.mutedSwatch?.rgb
                    val primaryColor = primaryColorInt?.let { Color(it) } ?: DefaultThemeColor

                    val gradientColors = bitmap.extractGradientColors(primaryColor)
                    _uiState.value =
                        _uiState.value.copy(
                            dominantColor = primaryColor,
                            gradientColors = gradientColors,
                        )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(dominantColor = DefaultThemeColor)
            }
        }
    }

    fun togglePlayPause() {
        playerConnection.togglePlayPause()
    }

    fun next() {
        playerConnection.skipToNext()
    }

    fun previous() {
        playerConnection.skipToPrevious()
    }

    fun playQueueItem(index: Int) {
        if (index < 0) return
        playerConnection.skipToQueueItem(index)
    }

    fun seekTo(progress: Float) {
        val position = (progress * _uiState.value.duration).toLong()
        playerConnection.seekTo(position)
    }

    fun seekToPosition(positionMs: Long) {
        playerConnection.seekTo(positionMs)
    }

    fun retry() {
        // Retry playback - could reload the current song or restart the player
        _uiState.value = _uiState.value.copy(error = null)
        // Attempt to resume playback
        if (!_uiState.value.isPlaying) {
            playerConnection.togglePlayPause()
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun toggleLike() {
        // TODO: Implement like/unlike functionality with database
        val currentIsLiked = _uiState.value.isLiked
        _uiState.value = _uiState.value.copy(isLiked = !currentIsLiked)
    }

    fun shareSong() {
        // TODO: Implement share functionality
        _uiState.value.currentSong ?: return
        // Create share intent with song URL
    }

    fun toggleShuffle() {
        playerConnection.toggleShuffle()
    }

    fun toggleRepeat() {
        playerConnection.cycleRepeatMode()
    }

    fun removeQueueItems(indices: Set<Int>) {
        val sorted = indices.sortedDescending()
        sorted.forEach { index ->
            playerConnection.removeQueueItem(index)
        }
    }

    fun moveQueueItem(
        fromIndex: Int,
        toIndex: Int,
    ) {
        playerConnection.moveQueueItem(fromIndex, toIndex)
    }

    fun playNext(index: Int) {
        playerConnection.playNext(index)
    }

    fun getQueueSongAt(index: Int): SongItem? {
        return playerConnection.queueSongs.value.getOrNull(index)
    }

    fun loadLyrics(
        songId: String,
        title: String,
        artist: String,
        duration: Long,
        album: String? = null,
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLyricsLoading = true)

            val orderStr = context.dataStore.get(LyricsProviderOrderKey) ?: "BetterLyrics,SimpMusic,LrcLib,KuGou,LyricsPlus,YouTubeSubtitle,YouTube"
            val enabledStr = context.dataStore.get(LyricsEnabledProvidersKey) ?: "BetterLyrics,SimpMusic,LrcLib,KuGou,LyricsPlus,YouTubeSubtitle,YouTube"
            
            val order = com.metrolist.shared.api.lyrics.LyricsProviderRegistry.deserializeProviderOrder(orderStr)
            val enabled = enabledStr.split(",").toSet()
            
            val providers = order.filter { it in enabled }.mapNotNull { name ->
                com.metrolist.shared.model.LyricsProvider.entries.find { it.name.equals(name, ignoreCase = true) }
            }

            val result = lyricsRepository.getLyrics(
                videoId = songId,
                title = title,
                artist = artist,
                duration = duration,
                album = album,
                preferredProviders = providers.ifEmpty { listOf(com.metrolist.shared.model.LyricsProvider.YOUTUBE) }
            )

            if (_uiState.value.currentSong?.id != songId) return@launch

            val parsedLyrics = result?.lyrics?.let { com.metrolist.shared.api.lyrics.LyricsUtils.parseLyrics(it) } ?: emptyList()

            _uiState.value =
                _uiState.value.copy(
                    lyrics = parsedLyrics,
                    isLyricsLoading = false,
                    currentLyricLine = 0,
                    lyricsProvider = result?.provider
                )
        }
    }

    fun updateCurrentLyricLine(positionMs: Long) {
        val lyrics = _uiState.value.lyrics
        if (lyrics.isEmpty()) return

        val lineIndex = com.metrolist.shared.api.lyrics.LyricsUtils.findCurrentLineIndex(lyrics, positionMs)

        if (lineIndex != _uiState.value.currentLyricLine) {
            _uiState.value = _uiState.value.copy(currentLyricLine = lineIndex)
        }
    }

    data class PlayerUiState(
        val currentSong: SongUiModel? = null,
        val isPlaying: Boolean = false,
        val progress: Float = 0f,
        val duration: Long = 0L,
        val error: String? = null,
        val lyrics: List<LyricsEntry> = emptyList(),
        val isLyricsLoading: Boolean = false,
        val lyricsProvider: String? = null,
        val currentLyricLine: Int = 0,
        val dominantColor: Color = Color(0xFF4ECDC4),
        val gradientColors: List<Color> = emptyList(),
        val isLiked: Boolean = false,
        val repeatMode: Int = 0,
        val isShuffleOn: Boolean = false,
        val queueItems: List<QueueItemUiModel> = emptyList(),
        val currentQueueIndex: Int = -1,
        val isQueueLoading: Boolean = false,
        val queueTitle: String? = null,
    )

    data class SongUiModel(
        val id: String,
        val title: String,
        val artists: List<ArtistTiny>,
        val thumbnail: String?,
        val duration: Long,
        val isExplicit: Boolean = false,
        val isLiked: Boolean = false,
    )

    data class LyricLineUiModel(
        val timeMs: Long,
        val text: String,
    )

    data class QueueItemUiModel(
        val id: String,
        val title: String,
        val artists: String,
        val thumbnail: String?,
        val duration: Long,
        val isExplicit: Boolean = false,
        val isLiked: Boolean = false,
    )

    private fun SongItem.toQueueItemUiModel(): QueueItemUiModel =
        QueueItemUiModel(
            id = id,
            title = title,
            artists = artists.joinToString(", ") { it.name }.ifBlank { context.getString(R.string.unknown) },
            thumbnail = thumbnail,
            duration = duration.toDurationMillis(),
            isExplicit = isExplicit,
            isLiked = libraryRemoveToken != null,
        )

    private fun Long?.toDurationMillis(): Long = (this ?: 0L).coerceAtLeast(0L) * 1000L

    companion object {
        fun fromLyricsEntry(entry: LyricsEntry): LyricLineUiModel =
            LyricLineUiModel(
                timeMs = entry.time,
                text = entry.text,
            )
    }
}
