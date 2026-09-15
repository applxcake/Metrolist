package com.metrolist.android.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.Player
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.model.RadioQueueChip
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

val LocalPlayerConnection = staticCompositionLocalOf<PlayerConnection?> { null }

data class ListenTogetherPlaybackRequest(
    val song: SongItem,
    val queue: List<SongItem> = emptyList(),
    val startIndex: Int = 0,
    val queueTitle: String? = null,
)

internal fun preparePlayerDismissal(
    currentRequestId: () -> Long?,
    stop: () -> Unit,
): () -> Unit {
    val expectedRequestId = currentRequestId()
    return {
        if (expectedRequestId != null && expectedRequestId == currentRequestId()) stop()
    }
}

class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private var musicService: MusicService? = null
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()
    private val _listenTogetherPlaybackRequests = MutableSharedFlow<ListenTogetherPlaybackRequest>(extraBufferCapacity = 1)
    val listenTogetherPlaybackRequests: SharedFlow<ListenTogetherPlaybackRequest> = _listenTogetherPlaybackRequests

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _playbackSpeedFlow = MutableStateFlow(1f)
    val playbackSpeedFlow: StateFlow<Float> = _playbackSpeedFlow.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _bufferedPosition = MutableStateFlow(0L)
    val bufferedPosition: StateFlow<Long> = _bufferedPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _shuffleModeEnabled = MutableStateFlow(false)
    val shuffleModeEnabled: StateFlow<Boolean> = _shuffleModeEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(0)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _bufferedProgress = MutableStateFlow(0f)
    val bufferedProgress: StateFlow<Float> = _bufferedProgress.asStateFlow()

    private val _queueSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val queueSongs: StateFlow<List<SongItem>> = _queueSongs.asStateFlow()

    private val _currentMediaItemIndex = MutableStateFlow(-1)
    val currentMediaItemIndex: StateFlow<Int> = _currentMediaItemIndex.asStateFlow()

    private val _isQueueLoading = MutableStateFlow(false)
    val isQueueLoading: StateFlow<Boolean> = _isQueueLoading.asStateFlow()

    private val _isPlaybackLoading = MutableStateFlow(false)
    val isPlaybackLoading: StateFlow<Boolean> = _isPlaybackLoading.asStateFlow()

    private val _queueTitle = MutableStateFlow<String?>(null)
    val queueTitle: StateFlow<String?> = _queueTitle.asStateFlow()

    private val _queueChips = MutableStateFlow<List<RadioQueueChip>>(emptyList())
    val queueChips: StateFlow<List<RadioQueueChip>> = _queueChips.asStateFlow()

    private val _isVideoModeActive = MutableStateFlow(false)
    val isVideoModeActive: StateFlow<Boolean> = _isVideoModeActive.asStateFlow()

    private val _isVideoModeResolving = MutableStateFlow(false)
    val isVideoModeResolving: StateFlow<Boolean> = _isVideoModeResolving.asStateFlow()

    private val _effectiveArtworkUrl = MutableStateFlow<String?>(null)
    val effectiveArtworkUrl: StateFlow<String?> = _effectiveArtworkUrl.asStateFlow()

    private val _currentPlaybackResource = MutableStateFlow<PlaybackResource?>(null)
    val currentPlaybackResource: StateFlow<PlaybackResource?> = _currentPlaybackResource.asStateFlow()

    private val crossfadeStateValue = MutableStateFlow<AndroidCrossfadeState?>(null)
    internal val crossfadeState: StateFlow<AndroidCrossfadeState?> = crossfadeStateValue.asStateFlow()

    private val _isVideoViewerVisible = MutableStateFlow(Settings.shared.videoViewerVisible)
    val isVideoViewerVisible: StateFlow<Boolean> = _isVideoViewerVisible.asStateFlow()

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _castDevices = MutableStateFlow<List<CastDevice>>(emptyList())
    val castDevices: StateFlow<List<CastDevice>> = _castDevices.asStateFlow()

    private val _castState = MutableStateFlow(CastState())
    val castState: StateFlow<CastState> = _castState.asStateFlow()

    val videoPlayer: androidx.media3.common.Player?
        get() = musicService?.media3Player

    val audioSessionId: Int
        get() = musicService?.player?.getAudioSessionId() ?: 0

    val canSkipPrevious = MutableStateFlow(true)
    val canSkipNext = MutableStateFlow(true)

    enum class PlaybackState {
        IDLE,
        BUFFERING,
        READY,
        ENDED,
    }

    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                val binder = service as MusicService.MusicBinder
                val s = binder.getService()
                musicService = s
                _isConnected.value = true

                observeService(s)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                musicService = null
                crossfadeStateValue.value = null
                _isConnected.value = false
            }
        }

    init {
        val intent =
            Intent(context, MusicService::class.java).apply {
                putExtra("internal_bind", true)
            }
        context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun observeService(service: MusicService) {
        val player = service.player
        _shuffleModeEnabled.value = player.isShuffleEnabled
        _repeatMode.value = service.repeatMode.value
        scope.launch {
            player.currentSong.collect { song ->
                if (_currentSong.value?.id != song?.id) _effectiveArtworkUrl.value = null
                _currentSong.value = song
            }
        }
        scope.launch {
            player.isPlaying.collect {
                if (!_castState.value.isConnected) _isPlaying.value = it
            }
        }
        scope.launch {
            player.volume.collect {
                if (!_castState.value.isConnected) _volume.value = it
            }
        }
        scope.launch {
            player.playbackSpeed.collect { _playbackSpeedFlow.value = it }
        }
        scope.launch {
            player.currentPosition.collect {
                if (!_castState.value.isConnected) {
                    _currentPosition.value = it
                    updateProgress()
                }
            }
        }
        scope.launch {
            player.duration.collect {
                if (!_castState.value.isConnected) {
                    _duration.value = it
                    updateProgress()
                }
            }
        }
        scope.launch {
            player.bufferedPosition.collect {
                if (!_castState.value.isConnected) {
                    _bufferedPosition.value = it
                    updateProgress()
                }
            }
        }
        scope.launch {
            service.castManager.devices.collect { _castDevices.value = it }
        }
        scope.launch {
            service.castManager.state.collect { state ->
                _castState.value = state
                if (state.isConnected) {
                    _isPlaying.value = state.isPlaying
                    _volume.value = state.volume
                    _currentPosition.value = state.positionMs
                    _duration.value = state.durationMs
                    updateProgress()
                }
            }
        }
        scope.launch {
            player.songQueue.collect { _queueSongs.value = it }
        }
        scope.launch {
            service.repeatMode.collect { _repeatMode.value = it }
        }
        scope.launch {
            player.currentMediaItemIndex.collect { _currentMediaItemIndex.value = it }
        }
        scope.launch {
            service.isQueueLoading.collect { _isQueueLoading.value = it }
        }
        scope.launch {
            service.isPlaybackLoading.collect { _isPlaybackLoading.value = it }
        }
        scope.launch {
            service.queueTitle.collect { _queueTitle.value = it }
        }
        scope.launch {
            service.queueChips.collect { _queueChips.value = it }
        }
        scope.launch {
            player.currentPlaybackResource.collect { _currentPlaybackResource.value = it }
        }
        scope.launch {
            service.crossfadeState.collect { crossfadeStateValue.value = it }
        }
        scope.launch {
            service.isVideoModeActive.collect {
                _isVideoModeActive.value = it
                updateProgress()
            }
        }
        scope.launch {
            service.isVideoModeResolving.collect { _isVideoModeResolving.value = it }
        }
        scope.launch {
            service.isVideoViewerVisible.collect {
                _isVideoViewerVisible.value = it
                updateProgress()
            }
        }
        scope.launch {
            service.sleepTimerController.state.collect { _sleepTimerState.value = it }
        }
    }

    private fun updateProgress() {
        val dur = _duration.value
        if (dur > 0) {
            _progress.value = (_currentPosition.value.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val inVideoMode = _isVideoModeActive.value || _isVideoViewerVisible.value
            _bufferedProgress.value =
                if (inVideoMode) {
                    (_bufferedPosition.value.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
        } else {
            _progress.value = 0f
            _bufferedProgress.value = 0f
        }
    }

    fun playSong(
        song: SongItem,
        url: String,
    ) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
            _listenTogetherPlaybackRequests.tryEmit(ListenTogetherPlaybackRequest(song = song))
            return
        }
        playSongInternal(song, url)
    }

    private fun playSongInternal(
        song: SongItem,
        url: String,
    ) {
        Settings.shared.androidMiniPlayerVisible = true
        if (url.isBlank()) {
            musicService?.playMix(song)
        } else {
            musicService?.player?.play(song, url)
        }
    }

    fun playNext(song: SongItem) {
        addToQueue(song, playNext = true)
    }

    fun playNext(index: Int) {
        val currentIndex = currentQueueIndex() ?: return
        val currentQueue = _queueSongs.value
        if (index !in currentQueue.indices || index == currentIndex) return
        val targetIndex = if (index < currentIndex) currentIndex else (currentIndex + 1).coerceAtMost(currentQueue.size - 1)
        val song = currentQueue.getOrNull(index) ?: return
        val isSuggested = song.queueSourceTitle.isRecommendedQueueSource() && index > currentIndex
        val updatedSong = if (isSuggested) song.copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY) else null
        if (index == targetIndex && updatedSong == null) return
        moveQueueItem(index, targetIndex, updatedSong)
    }

    fun playQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
        finite: Boolean = false,
    ) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
            val selectedSong = songs.getOrElse(startIndex) { songs.firstOrNull() } ?: return
            _listenTogetherPlaybackRequests.tryEmit(
                ListenTogetherPlaybackRequest(
                    song = selectedSong,
                    queue = songs,
                    startIndex = startIndex,
                    queueTitle = queueTitle,
                ),
            )
            return
        }
        playQueueInternal(songs, startIndex, queueTitle, finite)
    }

    private fun playQueueInternal(
        songs: List<SongItem>,
        startIndex: Int,
        queueTitle: String?,
        finite: Boolean,
    ) {
        Settings.shared.androidMiniPlayerVisible = true
        musicService?.playQueue(songs, startIndex, queueTitle = queueTitle, finite = finite)
    }

    fun togglePlayPause() {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val service = musicService ?: return
        if (_castState.value.isConnected) {
            service.toggleCastPlayback()
        } else if (service.player.wantsPlayback) {
            service.player.pause()
        } else if (service.player.retryPendingQueuePlayback()) {
            return
        } else {
            service.player.resume()
        }
    }

    fun seekTo(position: Long) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        seekToInternal(position)
    }

    private fun seekToInternal(position: Long) {
        val service = musicService ?: return
        if (_castState.value.isConnected) {
            service.seekCastTo(position)
        } else {
            service.updatePendingRestorePosition(position)
            service.player.seekTo(position)
        }
    }

    fun setVolume(volume: Float) {
        val service = musicService ?: return
        if (_castState.value.isConnected) service.setCastVolume(volume) else service.player.setVolume((volume * 100).toInt())
    }

    fun startCastDiscovery() = musicService?.startCastDiscovery()

    fun stopCastDiscovery() = musicService?.stopCastDiscovery()

    fun castTo(device: CastDevice) = musicService?.castTo(device)

    fun disconnectCast() = musicService?.disconnectCast()

    fun skipToNext() {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        skipToNextInternal()
    }

    private fun skipToNextInternal() {
        val player = musicService?.player ?: return
        val mode = _repeatMode.value
        val index = player.currentMediaItemIndex.value
        val lastIndex = player.songQueue.value.lastIndex
        if (mode == Player.REPEAT_MODE_ALL && index == lastIndex && lastIndex >= 0) {
            player.skipToQueueItem(0)
        } else {
            player.skipToNext()
        }
    }

    fun skipToPrevious() {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        skipToPreviousInternal()
    }

    private fun skipToPreviousInternal() {
        musicService?.player?.skipToPrevious()
    }

    fun skipToQueueItem(index: Int) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        musicService?.player?.skipToQueueItem(index)
    }

    fun setPlaybackSpeed(speed: Float) {
        musicService?.player?.setPlaybackSpeed(speed)
    }

    fun setRepeatMode(mode: Int) {
        musicService?.media3Player?.repeatMode = mode
        _repeatMode.value = mode
    }

    fun cycleRepeatMode() {
        val nextMode = (_repeatMode.value + 1) % 3
        setRepeatMode(nextMode)
    }

    fun toggleShuffle() {
        val service = musicService
        _shuffleModeEnabled.value =
            if (service != null) {
                service.player.toggleShuffle()
            } else {
                !_shuffleModeEnabled.value
            }
    }

    fun startSleepTimer(
        durationMs: Long,
        fadeOut: Boolean,
    ) {
        musicService?.sleepTimerController?.start(durationMs, fadeOut)
    }

    fun stopAfterCurrentSong(fadeOut: Boolean) {
        musicService?.sleepTimerController?.stopAfterCurrentSong(fadeOut)
    }

    fun cancelSleepTimer() {
        musicService?.sleepTimerController?.cancel()
    }

    fun startRadio(song: SongItem) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
            _listenTogetherPlaybackRequests.tryEmit(ListenTogetherPlaybackRequest(song = song))
            return
        }
        musicService?.playMix(song)
    }

    fun selectQueueChip(chipId: String) {
        musicService?.selectQueueChip(chipId)
    }

    fun addToQueue(index: Int) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val currentIndex = currentQueueIndex() ?: return
        val currentQueue = _queueSongs.value
        val song = currentQueue.getOrNull(index) ?: return
        val isSuggested = song.queueSourceTitle.isRecommendedQueueSource() && index > currentIndex
        if (isSuggested) {
            val firstSuggestedIndex =
                currentQueue.indices.firstOrNull {
                    it > currentIndex &&
                        currentQueue[it].queueSourceTitle.isRecommendedQueueSource()
                }
                    ?: currentQueue.size
            val updatedSong = song.copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY)
            val targetIndex = firstSuggestedIndex.coerceAtMost(currentQueue.size - 1)
            moveQueueItem(index, targetIndex, updatedSong)
        } else {
            addToQueue(song)
        }
    }

    fun addToQueue(
        song: SongItem,
        playNext: Boolean = false,
    ) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val currentQueue = _queueSongs.value
        val currentIndex = currentQueueIndex() ?: -1
        val existingIndex =
            currentQueue.indices.firstOrNull { index ->
                index > currentIndex &&
                    currentQueue[index].id == song.id &&
                    currentQueue[index].queueSourceTitle.isRecommendedQueueSource()
            }
        if (existingIndex != null) {
            if (playNext) {
                playNext(existingIndex)
            } else {
                addToQueue(existingIndex)
            }
            return
        }
        val preparedSong =
            if (song.queueSourceTitle.isRecommendationGeneratedQueueSource()) {
                song.copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY)
            } else {
                song
            }
        musicService?.player?.addToQueue(preparedSong, playNext)
    }

    fun removeQueueItems(indices: Set<Int>): QueueRemoval? {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return null
        return musicService?.player?.removeQueueItems(indices)
    }

    fun restoreQueueItems(removal: QueueRemoval) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        musicService?.player?.restoreQueueItems(removal)
    }

    fun moveQueueItem(
        from: Int,
        to: Int,
        updatedItem: SongItem? = null,
    ) {
        if (AndroidListenTogetherManager.isGuestPlaybackLocked) return
        musicService?.player?.moveQueueItem(from, to, updatedItem)
    }

    fun onSongDisliked(songId: String) {
    }

    fun blockArtist(artistId: String) {
    }

    fun setEffectiveArtworkUrl(
        songId: String,
        url: String,
    ) {
        if (_currentSong.value?.id == songId) _effectiveArtworkUrl.value = url
    }

    fun getCurrentPlaybackResource(): PlaybackResource? = _currentPlaybackResource.value

    fun clearEffectiveArtworkUrl(songId: String? = null) {
        if (songId == null || _currentSong.value?.id == songId) _effectiveArtworkUrl.value = null
    }

    fun changeMusicVideoResolution(quality: MusicVideoQuality) {
        musicService?.changeMusicVideoResolution(quality)
    }

    fun toggleVideoMode() {
        musicService?.toggleVideoMode()
    }

    fun setVideoMode(wantVideo: Boolean) {
        musicService?.setVideoMode(wantVideo)
    }

    fun stop() {
        musicService?.player?.stop()
    }

    fun prepareDismissal(): () -> Unit {
        val player = musicService?.player
        return preparePlayerDismissal(
            currentRequestId = { player?.takeIf { it === musicService?.player }?.latestQueuePlaybackRequestId },
            stop = { player?.stop() },
        )
    }

    fun applyAudioPreferences() {
    }

    fun currentPositionMs(): Long = _currentPosition.value

    fun currentQueueIndex(): Int? = _currentMediaItemIndex.value.takeIf { it >= 0 }

    fun playbackSpeed(): Float = _playbackSpeedFlow.value

    fun playQueueFromRemote(
        songs: List<SongItem>,
        startIndex: Int,
        title: String?,
    ) {
        playQueueInternal(songs, startIndex, title, finite = true)
    }

    fun replaceUpcomingQueueFromRemote(songs: List<SongItem>) {
        musicService?.player?.replaceUpcomingQueue(songs)
    }

    fun addToQueueFromRemote(song: SongItem) {
        addToQueue(song)
    }

    fun skipToNextFromRemote() {
        skipToNextInternal()
    }

    fun skipToPreviousFromRemote() {
        skipToPreviousInternal()
    }

    fun setPlayingFromRemote(playing: Boolean) {
        if (playing) musicService?.player?.resume() else musicService?.player?.pause()
    }

    fun seekToFromRemote(positionMs: Long) {
        seekToInternal(positionMs)
    }

    fun setPlaybackSpeedFromRemote(speed: Float) {
        musicService?.player?.setPlaybackSpeed(speed)
    }

    fun setVolumeFromRemote(volume: Float) {
        musicService?.player?.setVolume((volume * 100).toInt())
    }
}
