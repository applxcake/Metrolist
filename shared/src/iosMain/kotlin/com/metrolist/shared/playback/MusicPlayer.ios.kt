package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.addPeriodicTimeObserverForInterval
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.removeTimeObserver
import platform.AVFoundation.seekToTime
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.volume
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol

@OptIn(ExperimentalForeignApi::class)
actual class MusicPlayer actual constructor() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var avPlayer: AVPlayer? = null
    private var timeObserverToken: Any? = null
    private var endObserverToken: NSObjectProtocol? = null

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    actual val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1f)
    actual val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    actual val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _bufferedPosition = MutableStateFlow(0L)
    actual val bufferedPosition: StateFlow<Long> = _bufferedPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    actual val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _currentPlaybackResource = MutableStateFlow<PlaybackResource?>(null)
    actual val currentPlaybackResource: StateFlow<PlaybackResource?> = _currentPlaybackResource.asStateFlow()

    private val _queuePlaybackRequests =
        MutableSharedFlow<QueuePlaybackRequest>(
            replay = 0,
            extraBufferCapacity = 64,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    actual val queuePlaybackRequests: SharedFlow<QueuePlaybackRequest> = _queuePlaybackRequests.asSharedFlow()

    private var _latestQueuePlaybackRequestId: Long = 0L
    actual val latestQueuePlaybackRequestId: Long
        get() = _latestQueuePlaybackRequestId

    private val _onEOF =
        MutableSharedFlow<Unit>(
            replay = 0,
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    actual val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    actual val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private val queue = MusicQueue()
    actual val songQueue: StateFlow<List<SongItem>> = queue.songs
    actual val currentMediaItemIndex: StateFlow<Int> = queue.currentIndex

    actual var videoEnabled: Boolean = false
    actual var videoFrameListener: ((Any) -> Unit)? = null

    actual val isShuffleEnabled: Boolean
        get() = queue.isShuffled

    init {
        configureAudioSession()

        scope.launch {
            while (isActive) {
                val player = avPlayer
                if (player != null) {
                    val isRendering = player.timeControlStatus == AVPlayerTimeControlStatusPlaying
                    _isPlaying.value = isRendering

                    val currentSec = CMTimeGetSeconds(player.currentTime())
                    if (!currentSec.isNaN()) {
                        _currentPosition.value = (currentSec * 1000).toLong().coerceAtLeast(0L)
                    }

                    val currentItem = player.currentItem
                    if (currentItem != null) {
                        val durSec = CMTimeGetSeconds(currentItem.duration)
                        if (!durSec.isNaN() && durSec > 0) {
                            val durMs = (durSec * 1000).toLong()
                            _duration.value = durMs
                            _bufferedPosition.value = durMs
                            queue.updateCurrentDuration((durMs + 999L) / 1000L)?.let { updatedSong ->
                                if (_currentSong.value?.id == updatedSong.id) {
                                    _currentSong.value = updatedSong
                                }
                            }
                        }
                    }
                }
                delay(100)
            }
        }
    }

    private fun configureAudioSession() {
        runCatching {
            val session = AVAudioSession.sharedInstance()
            session.setCategory(AVAudioSessionCategoryPlayback, error = null)
            session.setActive(true, error = null)
        }
    }

    actual fun play(
        song: SongItem,
        url: String,
    ) {
        _loadError.value = null
        _currentSong.value = song
        _currentPlaybackResource.value = null

        val nsUrl = NSURL.URLWithString(url) ?: run {
            _loadError.value = "Invalid URL: $url"
            return
        }

        cleanupPlayer()

        val playerItem = AVPlayerItem(uRL = nsUrl)
        val player = AVPlayer(playerItem = playerItem)
        avPlayer = player

        endObserverToken =
            NSNotificationCenter.defaultCenter.addObserverForName(
                name = AVPlayerItemDidPlayToEndTimeNotification,
                `object` = playerItem,
                queue = NSOperationQueue.mainQueue,
            ) { _ ->
                _onEOF.tryEmit(Unit)
            }

        player.volume = _volume.value
        player.play()
        _isPlaying.value = true
    }

    actual fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        _currentPlaybackResource.value = resource
        play(song, resource.url)
    }

    actual fun pause() {
        avPlayer?.pause()
        _isPlaying.value = false
    }

    actual fun resume() {
        avPlayer?.play()
        _isPlaying.value = true
    }

    actual fun stop() {
        cleanupPlayer()
        _isPlaying.value = false
        _currentPosition.value = 0L
    }

    actual fun seekTo(position: Long) {
        val seconds = position.toDouble() / 1000.0
        val targetTime = CMTimeMakeWithSeconds(seconds, 600)
        avPlayer?.seekToTime(targetTime)
        _currentPosition.value = position
    }

    actual fun setVolume(level: Int) {
        val clamped = (level.coerceIn(0, 100).toFloat() / 100f)
        _volume.value = clamped
        avPlayer?.volume = clamped
    }

    actual fun playbackSpeed(): Float = _playbackSpeed.value

    actual fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startIndex: Int,
        startPlaying: Boolean,
    ) {
        queue.setQueue(songs, startIndex)
        if (startPlaying && startIndex in songs.indices) {
            emitQueuePlayback(songs[startIndex])
        }
    }

    actual fun addToQueue(
        song: SongItem,
        playNext: Boolean,
    ) {
        if (playNext) {
            queue.playNext(song)
        } else {
            queue.addToQueue(song)
        }
    }

    actual fun removeQueueItem(index: Int) {
        queue.removeQueueItem(index)
    }

    actual fun skipToNext() {
        queue.next()?.let { song ->
            emitQueuePlayback(song)
        }
    }

    actual fun skipToPrevious() {
        if (_currentPosition.value > 3000L) {
            seekTo(0L)
            return
        }
        queue.previous()?.let { song ->
            emitQueuePlayback(song)
        }
    }

    actual fun skipToQueueItem(index: Int) {
        queue.skipTo(index)?.let { song ->
            emitQueuePlayback(song)
        }
    }

    actual fun toggleShuffle(): Boolean {
        queue.toggleShuffle()
        return queue.isShuffled
    }

    actual fun restoreShuffleMode(enabled: Boolean) {
        queue.restoreShuffleMode(enabled)
    }

    actual fun setPreferredDevice(device: Any?) {}

    actual fun getAudioSessionId(): Int = 0

    actual fun release() {
        cleanupPlayer()
        scope.cancel()
    }

    private fun emitQueuePlayback(song: SongItem) {
        _latestQueuePlaybackRequestId++
        _queuePlaybackRequests.tryEmit(
            QueuePlaybackRequest(
                requestId = _latestQueuePlaybackRequestId,
                song = song,
            ),
        )
    }

    private fun cleanupPlayer() {
        endObserverToken?.let {
            NSNotificationCenter.defaultCenter.removeObserver(it)
            endObserverToken = null
        }
        timeObserverToken?.let {
            avPlayer?.removeTimeObserver(it)
            timeObserverToken = null
        }
        avPlayer?.pause()
        avPlayer = null
    }
}
