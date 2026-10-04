package com.metrolist.android.viewmodels

import android.app.Application
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.theme.extractThemeColor
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.utils.canonicalArtworkUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@UnstableApi
class PlaybackViewModel(
    application: Application,
    private val imageLoader: ImageLoader,
    val playerConnection: PlayerConnection,
) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "PlaybackViewModel"
    }

    private val initStartTime: Long = SystemClock.elapsedRealtime()

    init {
        Timber.tag(TAG).d("PlayerConnection ready elapsed=%dms", SystemClock.elapsedRealtime() - initStartTime)
    }

    val isPlaying: StateFlow<Boolean> = playerConnection.isPlaying
    val currentSong: StateFlow<SongItem?> = playerConnection.currentSong
    val currentPosition: StateFlow<Long> = playerConnection.currentPosition
    val duration: StateFlow<Long> = playerConnection.duration
    val progress: StateFlow<Float> = playerConnection.progress

    val canSkipPrevious: StateFlow<Boolean> = playerConnection.canSkipPrevious
    val canSkipNext: StateFlow<Boolean> = playerConnection.canSkipNext

    val repeatMode: StateFlow<Int> = playerConnection.repeatMode
    val shuffleModeEnabled: StateFlow<Boolean> = playerConnection.shuffleModeEnabled

    val playbackState: StateFlow<PlayerConnection.PlaybackState> = playerConnection.playbackState

    private val _seedColor = MutableStateFlow(DefaultThemeColor)
    val seedColor: StateFlow<Color> = _seedColor.asStateFlow()
    private var colorExtractionJob: Job? = null

    val hasMedia: StateFlow<Boolean> =
        currentSong
            .map { it != null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        viewModelScope.launch {
            var promotedThumbnail: String? = null
            combine(
                currentSong,
                playerConnection.crossfadeState,
            ) { song, crossfade ->
                val progress = crossfade?.progress ?: 0f
                val nextThumb = crossfade?.nextSong?.thumbnail
                if (progress >= 0.5f && nextThumb != null) {
                    promotedThumbnail = nextThumb
                    nextThumb
                } else if (crossfade == null && promotedThumbnail != null) {
                    if (song?.thumbnail == promotedThumbnail) {
                        promotedThumbnail = null
                    }
                    promotedThumbnail ?: song?.thumbnail
                } else {
                    promotedThumbnail = null
                    song?.thumbnail
                }
            }.distinctUntilChanged()
                .collectLatest { url ->
                    if (url != null) {
                        extractColor(url)
                    } else {
                        _seedColor.value = DefaultThemeColor
                    }
                }
        }
    }

    private fun extractColor(url: String) {
        colorExtractionJob?.cancel()
        colorExtractionJob =
            viewModelScope.launch {
                try {
                    val request =
                        ImageRequest
                            .Builder(getApplication())
                            .data(canonicalArtworkUrl(url))
                            .size(128, 128)
                            .allowHardware(false)
                            .build()
                    val result = imageLoader.execute(request)
                    if (result is SuccessResult) {
                        val bitmap = result.image.toBitmap()
                        val color =
                            withContext(Dispatchers.Default) {
                                bitmap.extractThemeColor()
                            }
                        _seedColor.value = color
                    }
                } catch (e: Exception) {
                    // Fallback handled by extractThemeColor
                }
            }
    }

    fun togglePlayPause() = playerConnection.togglePlayPause()

    fun seekTo(position: Long) = playerConnection.seekTo(position)

    fun skipToNext() = playerConnection.skipToNext()

    fun skipToPrevious() = playerConnection.skipToPrevious()

    fun setRepeatMode(mode: Int) = playerConnection.setRepeatMode(mode)

    fun toggleShuffle() = playerConnection.toggleShuffle()

    fun cycleRepeatMode() {
        val nextMode =
            when (repeatMode.value) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
                else -> Player.REPEAT_MODE_OFF
            }
        setRepeatMode(nextMode)
    }
}
