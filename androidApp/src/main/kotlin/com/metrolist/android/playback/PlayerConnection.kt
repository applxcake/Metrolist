package com.metrolist.android.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.metrolist.android.R
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.playback.sabr.SabrPlaybackTelemetry
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
class PlayerConnection(
    private val context: Context,
    private val scope: CoroutineScope,
) : ServiceConnection {
    private var service: MusicService? = null
    private var binder: MusicService.MusicBinder? = null
    private var isBound = false
    private var stateCollectionJobs: List<Job> = emptyList()
    private var bindStartTime: Long = 0L
    private var pendingArtworkSongId: String? = null
    private var pendingArtworkUrl: String? = null
    private var radioJob: Job? = null
    private var radioGeneration = 0L
    private var activeVideoSurfaceCount = 0

    val isConnected = MutableStateFlow(false)

    // Playback state
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    val currentSong: StateFlow<SongItem?> = _currentSong

    private val _currentPlaybackResource = MutableStateFlow<PlaybackResource?>(null)
    val currentPlaybackResource: StateFlow<PlaybackResource?> = _currentPlaybackResource

    private val _effectiveArtworkUrl = MutableStateFlow<String?>(null)
    val effectiveArtworkUrl: StateFlow<String?> = _effectiveArtworkUrl

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition

    val audioSessionId = MutableStateFlow(0)

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration

    private val _queueSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val queueSongs: StateFlow<List<SongItem>> = _queueSongs

    private val _isQueueLoading = MutableStateFlow(false)
    private val radioLoadingState = MutableStateFlow(false)
    val isQueueLoading: StateFlow<Boolean> =
        combine(_isQueueLoading, radioLoadingState) { queueLoading, radioLoading -> queueLoading || radioLoading }
            .stateIn(scope, SharingStarted.Eagerly, false)

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState

    val progress: StateFlow<Float> =
        combine(currentPosition, duration) { pos, dur ->
            if (dur > 0) pos.toFloat() / dur.toFloat() else 0f
        }.stateIn(scope, SharingStarted.Lazily, 0f)

    val playbackState = MutableStateFlow(PlaybackState.IDLE)

    // Queue state
    val queue = MusicQueue()
    val queueTitle = MutableStateFlow<String?>(null)
    val currentMediaItemIndex = MutableStateFlow(-1)

    val canSkipPrevious = MutableStateFlow(false)
    val canSkipNext = MutableStateFlow(true)

    val repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val shuffleModeEnabled = MutableStateFlow(false)

    val volume = MutableStateFlow(1f)
    val playbackSpeed = MutableStateFlow(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))

    val isVideoViewerActive = MutableStateFlow(false)
    val isVideoModeActive = MutableStateFlow(false)
    val isVideoModeResolving = MutableStateFlow(false)
    val isVideoViewerVisible = MutableStateFlow(true)

    init {
        bindService()
    }

    private fun bindService() {
        bindStartTime = SystemClock.elapsedRealtime()
        val intent =
            Intent(context, MusicService::class.java).apply {
                putExtra("internal_bind", true)
            }
        context.bindService(intent, this, Context.BIND_AUTO_CREATE)
    }

    override fun onServiceConnected(
        name: ComponentName?,
        service: IBinder?,
    ) {
        binder = service as MusicService.MusicBinder
        this.service = binder?.getService()
        isConnected.value = true
        isBound = true

        setupPlayerListeners()
        startCollectingPlayerState()
        this.service?.setVideoViewerActive(isVideoViewerActive.value)

        // Re-send any artwork URL that was set before the service bound
        pendingArtworkUrl?.let { url ->
            pendingArtworkSongId?.let { songId ->
                this.service?.player?.setEffectiveArtworkUrl(songId, url)
            }
        }
        pendingArtworkSongId = null
        pendingArtworkUrl = null
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        stateCollectionJobs.forEach { it.cancel() }
        stateCollectionJobs = emptyList()
        pendingArtworkSongId = null
        pendingArtworkUrl = null
        service = null
        binder = null
        isConnected.value = false
        isBound = false
        _queueSongs.value = emptyList()
        _isQueueLoading.value = false
        _sleepTimerState.value = SleepTimerState()
        queueTitle.value = null
        currentMediaItemIndex.value = -1
        isVideoModeActive.value = false
        isVideoModeResolving.value = false
    }

    private fun startCollectingPlayerState() {
        val currentService = service ?: return
        val player = currentService.player

        stateCollectionJobs =
            listOf(
                scope.launch { player.isPlaybackRequested.collect { _isPlaying.value = it } },
                scope.launch {
                    player.currentSong.collect { song ->
                        _currentSong.value = song
                    }
                },
                scope.launch { player.currentPlaybackResource.collect { _currentPlaybackResource.value = it } },
                scope.launch { player.currentPosition.collect { _currentPosition.value = it } },
                scope.launch { currentService.player.audioSessionId.collect { audioSessionId.value = it } },
                scope.launch { player.duration.collect { _duration.value = it } },
                scope.launch { player.songQueue.collect { _queueSongs.value = it } },
                scope.launch { currentService.isQueueLoading.collect { _isQueueLoading.value = it } },
                scope.launch { currentService.queueTitle.collect { queueTitle.value = it } },
                scope.launch { player.effectiveArtworkUrl.collect { _effectiveArtworkUrl.value = it } },
                scope.launch { currentService.sleepTimerState.collect { _sleepTimerState.value = it } },
                scope.launch { currentService.isVideoModeActive.collect { isVideoModeActive.value = it } },
                scope.launch { currentService.isVideoModeResolving.collect { isVideoModeResolving.value = it } },
            )

        currentMediaItemIndex.value = player.currentMediaItemIndex
        _currentPlaybackResource.value = currentService.player.currentPlaybackResource.value
        updateCanSkip()
    }

    private fun setupPlayerListeners() {
        val player = service?.player?.exoPlayerInstance ?: return

        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    currentMediaItemIndex.value = player.currentMediaItemIndex
                    updateCanSkip()
                }

                override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                    playbackSpeed.value = playbackParameters.speed
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    currentMediaItemIndex.value = player.currentMediaItemIndex
                    updateCanSkip()
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    this@PlayerConnection.repeatMode.value = repeatMode
                    updateCanSkip()
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    this@PlayerConnection.shuffleModeEnabled.value = shuffleModeEnabled
                    updateCanSkip()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    this@PlayerConnection.playbackState.value =
                        when (playbackState) {
                            Player.STATE_IDLE -> PlaybackState.IDLE
                            Player.STATE_BUFFERING -> PlaybackState.BUFFERING
                            Player.STATE_READY -> PlaybackState.READY
                            Player.STATE_ENDED -> PlaybackState.ENDED
                            else -> PlaybackState.IDLE
                        }
                }
            },
        )
    }

    private fun updateCanSkip() {
        val player = service?.player?.exoPlayerInstance ?: return
        canSkipPrevious.value = player.hasPreviousMediaItem()
        canSkipNext.value = player.hasNextMediaItem() || repeatMode.value != Player.REPEAT_MODE_OFF
    }

    // Playback controls
    private fun isGuestPlaybackLocked(): Boolean = AndroidListenTogetherManager.isGuestPlaybackLocked

    fun playSong(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (isGuestPlaybackLocked()) return
        cancelPendingRadio()
        service?.playSong(song, resource)
    }

    fun playSong(
        song: SongItem,
        url: String,
    ) {
        if (isGuestPlaybackLocked()) return
        cancelPendingRadio()
        service?.playSong(song, url)
    }

    fun playQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
        finite: Boolean? = null,
        transientMix: Boolean = false,
    ) {
        if (isGuestPlaybackLocked()) return
        cancelPendingRadio()
        service?.playQueue(songs, startIndex, queueTitle, finite, transientMix)
    }

    fun playQueueFromRemote(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
    ) {
        cancelPendingRadio()
        service?.playQueue(songs, startIndex, queueTitle, finite = true)
    }

    fun startRadio(song: SongItem) {
        if (isGuestPlaybackLocked()) return
        radioJob?.cancel()
        val generation = ++radioGeneration
        radioLoadingState.value = true
        radioJob =
            scope.launch {
                try {
                    val songs = GlobalYouTubeRepository.instance.startRadio(song.id)
                    if (generation != radioGeneration) return@launch
                    if (songs.isEmpty()) error(context.getString(R.string.radio_empty_error))
                    val seedIndex = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                    withContext(Dispatchers.Main.immediate) {
                        if (generation == radioGeneration) {
                            val mixSongs =
                                songs.map { radioSong ->
                                    if (radioSong.id == song.id) {
                                        radioSong
                                    } else {
                                        radioSong.copy(queueSourceTitle = QUEUE_SOURCE_AUTO_MIX)
                                    }
                                }
                            service?.playQueue(
                                mixSongs,
                                seedIndex,
                                context.getString(R.string.song_mix_title, song.title),
                                finite = false,
                                transientMix = true,
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation == radioGeneration) {
                        Toast.makeText(context, e.message ?: context.getString(R.string.radio_load_error), Toast.LENGTH_LONG).show()
                    }
                } finally {
                    if (generation == radioGeneration) radioLoadingState.value = false
                }
            }
    }

    private fun cancelPendingRadio() {
        radioGeneration++
        radioJob?.cancel()
        radioJob = null
        radioLoadingState.value = false
    }

    fun togglePlayPause() {
        if (isGuestPlaybackLocked()) return
        val player = service?.player ?: return
        if (_isPlaying.value) {
            player.pause()
        } else {
            player.resume()
        }
    }

    fun setPlayingFromRemote(playing: Boolean) {
        val player = service?.player ?: return
        if (playing) {
            player.resume()
        } else {
            player.pause()
        }
        _isPlaying.value = playing
    }

    fun stop() {
        if (isGuestPlaybackLocked()) return
        service?.stopPlayback()
    }

    fun startSleepTimer(
        durationMs: Long,
        fadeOut: Boolean,
    ) {
        service?.startSleepTimer(durationMs, fadeOut)
    }

    fun stopAfterCurrentSong(fadeOut: Boolean) {
        service?.stopAfterCurrentSong(fadeOut)
    }

    fun cancelSleepTimer() {
        service?.cancelSleepTimer()
    }

    fun seekTo(position: Long) {
        if (isGuestPlaybackLocked()) return
        service?.player?.seekTo(position)
    }

    fun seekToFromRemote(position: Long) {
        service?.player?.seekTo(position)
        _currentPosition.value = position.coerceAtLeast(0L)
    }

    fun playbackSpeed(): Float =
        service
            ?.player
            ?.exoPlayerInstance
            ?.playbackParameters
            ?.speed ?: 1f

    fun currentPositionMs(): Long = service?.player?.exoPlayerInstance?.currentPosition ?: _currentPosition.value

    fun currentQueueIndex(): Int? = service?.player?.exoPlayerInstance?.currentMediaItemIndex

    fun setPlaybackSpeedFromRemote(speed: Float) {
        service?.player?.setPlaybackSpeed(speed)
    }

    fun setPlaybackSpeed(speed: Float) {
        val normalizedSpeed = speed.coerceIn(0.5f, 2f)
        Settings.shared.playbackSpeed = normalizedSpeed
        playbackSpeed.value = normalizedSpeed
        service?.player?.setPlaybackSpeed(normalizedSpeed)
    }

    fun skipToNext() {
        if (isGuestPlaybackLocked()) return
        service?.skipToNext()
    }

    fun skipToPrevious() {
        if (isGuestPlaybackLocked()) return
        service?.skipToPrevious()
    }

    fun skipToNextFromRemote() {
        service?.skipToNext()
    }

    fun skipToPreviousFromRemote() {
        service?.skipToPrevious()
    }

    fun skipToQueueItem(index: Int) {
        if (isGuestPlaybackLocked()) return
        service?.skipToQueueItem(index)
    }

    fun setRepeatMode(mode: Int) {
        if (isGuestPlaybackLocked()) return
        val player = service?.player ?: return
        if (repeatMode.value != mode) {
            repeatMode.value = mode
            updateCanSkip()
        }
        player.setRepeatMode(mode)
    }

    fun cycleRepeatMode() {
        val currentMode = repeatMode.value
        val nextMode =
            when (currentMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
                else -> Player.REPEAT_MODE_OFF
            }
        setRepeatMode(nextMode)
    }

    fun toggleShuffle() {
        if (isGuestPlaybackLocked()) return
        val player = service?.player ?: return
        player.setShuffleModeEnabled(!shuffleModeEnabled.value)
    }

    fun changeMusicVideoResolution(quality: MusicVideoQuality) {
        if (isGuestPlaybackLocked()) return
        service?.changeMusicVideoResolution(quality)
    }

    fun toggleVideoMode() {
        if (isGuestPlaybackLocked()) return
        service?.toggleVideoMode()
    }

    fun toggleVideoViewer() {
        isVideoViewerVisible.value = !isVideoViewerVisible.value
    }

    fun setVolume(volume: Float) {
        service?.player?.setVolume((volume * 100).toInt())
        this.volume.value = volume
    }

    fun setVideoViewerActive(active: Boolean) {
        activeVideoSurfaceCount = (activeVideoSurfaceCount + if (active) 1 else -1).coerceAtLeast(0)
        val hasActiveViewer = activeVideoSurfaceCount > 0
        if (isVideoViewerActive.value == hasActiveViewer) return
        isVideoViewerActive.value = hasActiveViewer
        service?.setVideoViewerActive(hasActiveViewer)
    }

    fun setVolumeFromRemote(volume: Float) {
        setVolume(volume)
    }

    fun applyAudioPreferences() {
        service?.applyAudioPreferences()
    }

    fun getCurrentPlaybackResource(): PlaybackResource? = service?.player?.currentPlaybackResource?.value

    val videoPlayer: ExoPlayer?
        get() = service?.player?.exoPlayerInstance

    fun exoPlayer(): Player? = service?.player?.exoPlayerInstance

    fun getSabrTelemetry(videoId: String): SabrPlaybackTelemetry? = service?.player?.sabrTelemetry(videoId)

    suspend fun startPlaybackClientBenchmarkCase(
        probe: PlaybackClientBenchmarkProbe,
        clientId: String,
        observer: PlaybackClientBenchmarkObserver,
    ): PlaybackClientBenchmarkResolved =
        checkNotNull(service) { "Music service is not connected" }
            .startPlaybackClientBenchmarkCase(probe, clientId, observer)

    fun beginPlaybackClientBenchmark() {
        checkNotNull(service) { "Music service is not connected" }.beginPlaybackClientBenchmark()
    }

    fun finishPlaybackClientBenchmarkCase() {
        service?.finishPlaybackClientBenchmarkCase()
    }

    suspend fun finishPlaybackClientBenchmark() = service?.finishPlaybackClientBenchmark()

    fun removeQueueItem(index: Int) {
        if (isGuestPlaybackLocked()) return
        service?.removeQueueItems(setOf(index))
    }

    fun removeQueueItems(indices: Set<Int>): List<RemovedQueueItem> {
        if (isGuestPlaybackLocked()) return emptyList()
        return service?.removeQueueItems(indices).orEmpty()
    }

    fun restoreQueueItems(items: List<RemovedQueueItem>) {
        if (isGuestPlaybackLocked()) return
        service?.restoreQueueItems(items)
    }

    fun moveQueueItem(
        fromIndex: Int,
        toIndex: Int,
    ) {
        if (isGuestPlaybackLocked()) return
        service?.player?.moveQueueItem(fromIndex, toIndex)
    }

    fun playNext(index: Int) {
        if (isGuestPlaybackLocked()) return
        service?.playNext(index)
    }

    fun addToQueue(
        song: SongItem,
        playNext: Boolean = false,
    ) {
        if (isGuestPlaybackLocked()) return
        service?.addToQueue(song, playNext)
    }

    fun addToQueueFromRemote(song: SongItem) {
        service?.addToQueue(song)
    }

    fun replaceUpcomingQueueFromRemote(songs: List<SongItem>) {
        service?.replaceUpcomingQueueFromRemote(songs)
    }

    fun onSongDisliked(songId: String) {
        if (isGuestPlaybackLocked()) return
        service?.onSongDisliked(songId)
    }

    fun blockArtist(artistId: String) {
        if (isGuestPlaybackLocked()) return
        service?.blockArtist(artistId)
    }

    fun release() {
        radioJob?.cancel()
        if (isBound) {
            context.unbindService(this)
            isBound = false
        }
    }

    fun setEffectiveArtworkUrl(
        songId: String,
        url: String,
    ) {
        val player = service?.player
        if (player != null) {
            player.setEffectiveArtworkUrl(songId, url)
        } else {
            pendingArtworkSongId = songId
            pendingArtworkUrl = url
        }
    }

    fun clearEffectiveArtworkUrl() {
        pendingArtworkSongId = null
        pendingArtworkUrl = null
        service?.player?.clearEffectiveArtworkUrl()
    }

    enum class PlaybackState {
        IDLE,
        BUFFERING,
        READY,
        ENDED,
    }
}

val LocalPlayerConnection = staticCompositionLocalOf<PlayerConnection?> { null }
