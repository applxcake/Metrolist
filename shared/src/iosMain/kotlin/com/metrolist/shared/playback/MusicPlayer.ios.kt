package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.playback.preferredPlaybackDurationMs
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeErrorKey
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.automaticallyWaitsToMinimizeStalling
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.error
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.status
import platform.AVFoundation.timeControlStatus
import platform.AVFoundation.volume
import platform.CoreGraphics.CGSizeMake
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSUnderlyingErrorKey
import platform.Foundation.dataWithContentsOfURL
import platform.MediaPlayer.MPChangePlaybackPositionCommandEvent
import platform.MediaPlayer.MPMediaItemArtwork
import platform.MediaPlayer.MPMediaItemPropertyAlbumTitle
import platform.MediaPlayer.MPMediaItemPropertyArtist
import platform.MediaPlayer.MPMediaItemPropertyArtwork
import platform.MediaPlayer.MPMediaItemPropertyPlaybackDuration
import platform.MediaPlayer.MPMediaItemPropertyTitle
import platform.MediaPlayer.MPNowPlayingInfoCenter
import platform.MediaPlayer.MPNowPlayingInfoPropertyElapsedPlaybackTime
import platform.MediaPlayer.MPNowPlayingInfoPropertyMediaType
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackQueueCount
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackQueueIndex
import platform.MediaPlayer.MPNowPlayingInfoPropertyPlaybackRate
import platform.MediaPlayer.MPRemoteCommand
import platform.MediaPlayer.MPRemoteCommandCenter
import platform.MediaPlayer.MPRemoteCommandHandlerStatusCommandFailed
import platform.MediaPlayer.MPRemoteCommandHandlerStatusSuccess
import platform.MediaPlayer.MPSkipIntervalCommandEvent
import platform.UIKit.UIImage
import platform.darwin.NSObjectProtocol
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalForeignApi::class)
actual class MusicPlayer actual constructor() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val playbackReporter = YouTubePlaybackReporter(scope, GlobalYouTubeRepository.instance)

    private val player: AVPlayer =
        AVPlayer().apply {
            automaticallyWaitsToMinimizeStalling = true
        }
    private var nextPlaybackInstanceId = 0L
    private var playbackInstanceId = 0L
    private var wantsPlayback = false
    private var wasPlayingBeforeInterruption = false
    private var endObserverToken: NSObjectProtocol? = null
    private var failObserverToken: NSObjectProtocol? = null
    private var interruptionObserverToken: NSObjectProtocol? = null
    private var routeChangeObserverToken: NSObjectProtocol? = null
    private val remoteTargets = mutableListOf<Pair<MPRemoteCommand, Any>>()
    private var publishedDurationMs = -1L
    private var metadataDurationSeconds: Long? = null
    private var artworkJob: Job? = null
    private var nowPlayingArtwork: MPMediaItemArtwork? = null
    private var didEmitEof = false
    private var isQueueTransitionPending = false

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()
    private val playbackInstanceFlow = MutableStateFlow<Pair<Long, SongItem>?>(null)
    internal val playbackInstance: StateFlow<Pair<Long, SongItem>?> = playbackInstanceFlow.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    actual val volume: StateFlow<Float> = _volume.asStateFlow()
    private var sleepTimerGain: Float = 1f

    fun setSleepTimerGain(gain: Float) {
        sleepTimerGain = gain.coerceIn(0f, 1f)
        player.volume = _volume.value * sleepTimerGain
    }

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

    private val nextTrackRequestFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    internal val nextTrackRequests: SharedFlow<Unit> = nextTrackRequestFlow.asSharedFlow()
    private val previousTrackRequestFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    internal val previousTrackRequests: SharedFlow<Unit> = previousTrackRequestFlow.asSharedFlow()
    private val seekRequestFlow =
        MutableSharedFlow<Pair<Long, Boolean>>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    internal val seekRequests: SharedFlow<Pair<Long, Boolean>> = seekRequestFlow.asSharedFlow()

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
        observeAudioSessionNotifications()
        configureRemoteCommands()

        scope.launch {
            var lastPublishedRendering: Boolean? = null
            while (isActive) {
                val isRendering = player.timeControlStatus == AVPlayerTimeControlStatusPlaying
                // Read position once to avoid two CMTimeGetSeconds calls per iteration
                val rawCurrentSec = CMTimeGetSeconds(player.currentTime())
                val currentSec = if (!rawCurrentSec.isNaN() && rawCurrentSec >= 0.0) rawCurrentSec else null

                val currentItem = player.currentItem
                if (currentItem != null) {
                    if (currentItem.status == AVPlayerItemStatusFailed) {
                        handlePlaybackFailed()
                    } else {
                        val durSec = CMTimeGetSeconds(currentItem.duration)
                        val actualDurMs = if (!durSec.isNaN() && durSec > 0) (durSec * 1000).toLong() else 0L
                        val durationMs = updatePlaybackDuration(actualDurMs)
                        if (durationMs > 0L) {
                            val currentMs = currentSec?.let { (it * 1000).toLong() } ?: 0L
                            if (wantsPlayback &&
                                ((!isRendering && currentMs >= (durationMs - 1500L).coerceAtLeast(0L)) || currentMs >= durationMs)
                            ) {
                                notifyPlaybackEnded()
                            }
                        }
                    }
                }

                if (currentItem != null && currentSec != null) {
                    _currentPosition.value =
                        (currentSec * 1000)
                            .toLong()
                            .coerceAtLeast(0L)
                            .coerceAtMost(_duration.value.takeIf { it > 0L } ?: Long.MAX_VALUE)
                }

                // Refresh Now Playing whenever rendering state changes (handles stall recovery)
                if (lastPublishedRendering != isRendering) {
                    lastPublishedRendering = isRendering
                    if (wantsPlayback || !isRendering) updateNowPlayingInfo()
                }

                playbackReporter.onPlaybackSample(
                    playbackInstanceId = playbackInstanceId,
                    resource = _currentPlaybackResource.value,
                    positionMs = _currentPosition.value,
                    isRendering = isRendering,
                    wantsPlayback = wantsPlayback,
                    playbackSpeed = _playbackSpeed.value,
                )
                delay(100.milliseconds)
            }
        }
    }

    internal fun updatePlaybackDuration(nativeDurationMs: Long): Long {
        val durationMs = preferredPlaybackDurationMs(metadataDurationSeconds, nativeDurationMs)
        if (durationMs <= 0L) return durationMs
        _duration.value = durationMs
        _bufferedPosition.value = durationMs
        if (publishedDurationMs != durationMs) updateNowPlayingInfo()
        if (metadataDurationSeconds == null && nativeDurationMs > 0L && !isQueueTransitionPending &&
            queue.currentItem()?.id == _currentSong.value?.id
        ) {
            queue.updateCurrentDuration((durationMs + 999L) / 1000L)?.let { updatedSong ->
                _currentSong.value = updatedSong
                playbackInstanceFlow.value = playbackInstanceFlow.value?.let { it.first to updatedSong }
            }
        }
        return durationMs
    }

    private fun configureAudioSession() {
        runCatching {
            val session = AVAudioSession.sharedInstance()
            session.setCategory(AVAudioSessionCategoryPlayback, error = null)
            session.setActive(true, error = null)
        }
    }

    private fun observeAudioSessionNotifications() {
        val center = NSNotificationCenter.defaultCenter
        interruptionObserverToken =
            center.addObserverForName(
                name = AVAudioSessionInterruptionNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) { notification ->
                val userInfo = notification?.userInfo ?: return@addObserverForName
                val typeNumber = userInfo[AVAudioSessionInterruptionTypeKey] as? NSNumber ?: return@addObserverForName
                if (typeNumber.unsignedLongValue == AVAudioSessionInterruptionTypeBegan) {
                    if (wantsPlayback) {
                        wasPlayingBeforeInterruption = true
                        pause()
                    }
                } else if (typeNumber.unsignedLongValue == AVAudioSessionInterruptionTypeEnded) {
                    val optionsNumber = userInfo[AVAudioSessionInterruptionOptionKey] as? NSNumber
                    val options = optionsNumber?.unsignedLongValue ?: 0UL
                    val shouldResume = (options and AVAudioSessionInterruptionOptionShouldResume) != 0UL
                    if (wasPlayingBeforeInterruption) {
                        wasPlayingBeforeInterruption = false
                        if (shouldResume) {
                            configureAudioSession()
                            resume()
                        }
                    }
                }
            }

        routeChangeObserverToken =
            center.addObserverForName(
                name = AVAudioSessionRouteChangeNotification,
                `object` = null,
                queue = NSOperationQueue.mainQueue,
            ) { notification ->
                val userInfo = notification?.userInfo ?: return@addObserverForName
                val reasonNumber = userInfo[AVAudioSessionRouteChangeReasonKey] as? NSNumber ?: return@addObserverForName
                if (reasonNumber.unsignedLongValue == AVAudioSessionRouteChangeReasonOldDeviceUnavailable) {
                    if (wantsPlayback) {
                        pause()
                    }
                }
            }
    }

    actual fun play(
        song: SongItem,
        url: String,
    ) {
        play(song, url, emptyMap(), resource = null)
    }

    private fun play(
        song: SongItem,
        url: String,
        headers: Map<String, String>,
        resource: PlaybackResource?,
    ) {
        _loadError.value = null

        val nsUrl =
            NSURL.URLWithString(url) ?: run {
                _loadError.value = "invalid-playback-url"
                return
            }

        finishPlaybackReporting()
        cleanupItemObservers()
        playbackInstanceId = ++nextPlaybackInstanceId
        _currentPlaybackResource.value = resource
        _currentSong.value = song
        playbackInstanceFlow.value = playbackInstanceId to song
        _currentPosition.value = 0L
        metadataDurationSeconds = song.duration?.takeIf { it > 0L } ?: resource?.durationSeconds?.takeIf { it > 0L }
        _duration.value = preferredPlaybackDurationMs(metadataDurationSeconds, nativeDurationMs = 0L)
        _bufferedPosition.value = 0L
        publishedDurationMs = -1L
        didEmitEof = false
        // Don't carry over interrupted state from the previous track
        wasPlayingBeforeInterruption = false
        loadNowPlayingArtwork(song)

        configureAudioSession()

        val asset =
            AVURLAsset(
                uRL = nsUrl,
                options = headers.takeIf { it.isNotEmpty() }?.let { mapOf("AVURLAssetHTTPHeaderFieldsKey" to it) },
            )
        val playerItem = AVPlayerItem(asset = asset)

        endObserverToken =
            NSNotificationCenter.defaultCenter.addObserverForName(
                name = AVPlayerItemDidPlayToEndTimeNotification,
                `object` = playerItem,
                queue = NSOperationQueue.mainQueue,
            ) { _ ->
                notifyPlaybackEnded()
            }

        failObserverToken =
            NSNotificationCenter.defaultCenter.addObserverForName(
                name = AVPlayerItemFailedToPlayToEndTimeNotification,
                `object` = playerItem,
                queue = NSOperationQueue.mainQueue,
            ) { notification ->
                handlePlaybackFailed(notification?.userInfo?.get(AVPlayerItemFailedToPlayToEndTimeErrorKey) as? NSError ?: playerItem.error)
            }

        player.replaceCurrentItemWithPlayerItem(playerItem)
        isQueueTransitionPending = false
        player.volume = _volume.value * sleepTimerGain
        player.play()
        if (_playbackSpeed.value != 1f) {
            player.rate = _playbackSpeed.value
        }
        wantsPlayback = true
        _isPlaying.value = true
        updateNowPlayingInfo()
    }

    actual fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        require(!resource.isSabr && !resource.requireBoundedRange) { "Unsupported iOS playback transport" }
        play(song, resource.url, resource.headers, resource)
    }

    actual fun pause() {
        player.pause()
        wantsPlayback = false
        _isPlaying.value = false
        playbackReporter.onPlaybackSample(
            playbackInstanceId = playbackInstanceId,
            resource = _currentPlaybackResource.value,
            positionMs = _currentPosition.value,
            isRendering = false,
            wantsPlayback = false,
            playbackSpeed = _playbackSpeed.value,
        )
        updateNowPlayingInfo()
    }

    internal fun suspendForQueueTransition() {
        isQueueTransitionPending = true
        pause()
    }

    actual fun resume() {
        if (isQueueTransitionPending) return
        if (_currentPlaybackResource.value == null) {
            _currentSong.value?.let { emitQueuePlayback(it) }
            return
        }
        configureAudioSession()
        player.play()
        if (_playbackSpeed.value != 1f) {
            player.rate = _playbackSpeed.value
        }
        wantsPlayback = true
        _isPlaying.value = true
        updateNowPlayingInfo()
    }

    actual fun stop() {
        isQueueTransitionPending = false
        finishPlaybackReporting()
        cleanupItemObservers()
        player.replaceCurrentItemWithPlayerItem(null)
        _currentPlaybackResource.value = null
        player.pause()
        wantsPlayback = false
        _isPlaying.value = false
        _currentPosition.value = 0L
        artworkJob?.cancel()
        artworkJob = null
        nowPlayingArtwork = null
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
    }

    actual fun seekTo(position: Long) {
        didEmitEof = false
        playbackReporter.onSeek(
            playbackInstanceId = playbackInstanceId,
            fromPositionMs = _currentPosition.value,
            toPositionMs = position,
            continuePlaying = wantsPlayback,
        )
        val seconds = position.toDouble() / 1000.0
        val targetTime = CMTimeMakeWithSeconds(seconds, 600)
        // Use zero tolerance for frame-accurate seeking
        val zeroCMTime = CMTimeMakeWithSeconds(0.0, 600)
        player.seekToTime(
            targetTime,
            toleranceBefore = zeroCMTime,
            toleranceAfter = zeroCMTime,
        ) { _ ->
            // After seek completes, restore playback rate in case AVPlayer reset it
            if (wantsPlayback && _playbackSpeed.value != 1f) {
                player.rate = _playbackSpeed.value
            }
        }
        _currentPosition.value = position
        updateNowPlayingInfo()
    }

    actual fun setVolume(level: Int) {
        val clamped = (level.coerceIn(0, 100).toFloat() / 100f)
        _volume.value = clamped
        player.volume = clamped * sleepTimerGain
    }

    actual fun playbackSpeed(): Float = _playbackSpeed.value

    actual fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2f)
        _playbackSpeed.value = clamped
        if (_isPlaying.value) player.rate = clamped
        updateNowPlayingInfo()
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startIndex: Int,
        startPlaying: Boolean,
    ) {
        restoreQueue(MusicQueueSnapshot(songs, songs, startIndex, isShuffled = false))
        if (startPlaying && startIndex in songs.indices) {
            emitQueuePlayback(songs[startIndex])
        }
    }

    internal fun queueSnapshot(): MusicQueueSnapshot = queue.snapshot()

    internal fun <T> editQueue(edit: MusicQueue.() -> T): T = queue.edit().also { updateNowPlayingInfo() }

    internal fun restoreQueue(snapshot: MusicQueueSnapshot) {
        queue.restore(snapshot)
        queue.currentItem()?.let { song ->
            _currentSong.value = song
            metadataDurationSeconds = song.duration?.takeIf { it > 0L }
            val durationMs = preferredPlaybackDurationMs(metadataDurationSeconds, nativeDurationMs = 0L)
            _duration.value = durationMs
            _bufferedPosition.value = durationMs
            loadNowPlayingArtwork(song)
            updateNowPlayingInfo()
        }
    }

    actual fun addToQueue(
        song: SongItem,
        playNext: Boolean,
    ) {
        if (playNext) {
            queue.playNext(song, Settings.shared.preventDuplicateTracksInQueue)
        } else {
            queue.addToQueue(song, Settings.shared.preventDuplicateTracksInQueue)
        }
    }

    actual fun removeQueueItem(index: Int) {
        removeQueueItems(setOf(index))
    }

    internal fun removeQueueItems(indices: Set<Int>): QueueRemoval? {
        val removal = queue.removeAt(indices - queue.currentIndex.value) ?: return null
        updateNowPlayingInfo()
        return removal
    }

    internal fun restoreQueueItems(removals: List<QueueRemoval>) {
        queue.restore(removals)
        updateNowPlayingInfo()
    }

    actual fun moveQueueItem(
        from: Int,
        to: Int,
    ) {
        queue.move(from, to)
    }

    actual fun replaceUpcomingQueue(songs: List<SongItem>) {
        queue.replaceUpcomingQueue(songs)
    }

    fun syncQueue(
        songs: List<SongItem>,
        index: Int,
    ) {
        editQueue { syncQueue(songs, index, Settings.shared.persistentShuffleAcrossQueues) }
    }

    actual fun skipToNext() {
        nextTrackRequestFlow.tryEmit(Unit)
    }

    actual fun skipToPrevious() {
        previousTrackRequestFlow.tryEmit(Unit)
    }

    actual fun skipToQueueItem(index: Int) {
        queue.skipTo(index)?.let { song ->
            emitQueuePlayback(song)
        }
    }

    actual fun toggleShuffle(): Boolean {
        queue.toggleShuffle()
        updateNowPlayingInfo()
        return queue.isShuffled
    }

    actual fun restoreShuffleMode(enabled: Boolean) {
        queue.restoreShuffleMode(enabled)
    }

    actual fun setPreferredDevice(device: Any?) {}

    actual fun getAudioSessionId(): Int = 0

    actual fun release() {
        finishPlaybackReporting()
        cleanupItemObservers()
        interruptionObserverToken?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        interruptionObserverToken = null
        routeChangeObserverToken?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        routeChangeObserverToken = null
        player.replaceCurrentItemWithPlayerItem(null)
        player.pause()
        remoteTargets.forEach { (command, target) -> command.removeTarget(target) }
        remoteTargets.clear()
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
        scope.cancel()
    }

    internal fun handlePlaybackFailed(error: NSError? = player.currentItem?.error) {
        if (_loadError.value == null) {
            _loadError.value =
                generateSequence(error) { it.userInfo[NSUnderlyingErrorKey] as? NSError }
                    .take(4)
                    .joinToString(prefix = "playback-failed", separator = "") { " ${it.domain}:${it.code}" }
            player.pause()
            wantsPlayback = false
            _isPlaying.value = false
            finishPlaybackReporting()
            updateNowPlayingInfo()
        }
    }

    internal fun notifyPlaybackEnded() {
        if (didEmitEof) return
        didEmitEof = true
        playbackReporter.onPlaybackEnded(playbackInstanceId, _currentPosition.value)
        playbackInstanceId = 0L
        playbackInstanceFlow.value = null
        wantsPlayback = false
        _isPlaying.value = false
        updateNowPlayingInfo()
        _onEOF.tryEmit(Unit)
    }

    private fun configureRemoteCommands() {
        val center = MPRemoteCommandCenter.sharedCommandCenter()
        register(center.playCommand) {
            resume()
            MPRemoteCommandHandlerStatusSuccess
        }
        register(center.pauseCommand) {
            pause()
            MPRemoteCommandHandlerStatusSuccess
        }
        register(center.togglePlayPauseCommand) {
            if (_isPlaying.value) pause() else resume()
            MPRemoteCommandHandlerStatusSuccess
        }
        register(center.nextTrackCommand) { handleRemoteSkip(next = true) }
        register(center.previousTrackCommand) { handleRemoteSkip(next = false) }
        updateRemoteSkipAvailability(canSkipNext = false, canSkipPrevious = false)
        center.skipForwardCommand.preferredIntervals = listOf(15.0)
        register(center.skipForwardCommand) { event ->
            val interval = (event as? MPSkipIntervalCommandEvent)?.interval ?: 15.0
            requestSeek((interval * 1000).toLong(), relative = true)
            MPRemoteCommandHandlerStatusSuccess
        }
        center.skipBackwardCommand.preferredIntervals = listOf(15.0)
        register(center.skipBackwardCommand) { event ->
            val interval = (event as? MPSkipIntervalCommandEvent)?.interval ?: 15.0
            requestSeek((-interval * 1000).toLong(), relative = true)
            MPRemoteCommandHandlerStatusSuccess
        }
        register(center.changePlaybackPositionCommand) { event ->
            val position =
                (event as? MPChangePlaybackPositionCommandEvent)?.positionTime
                    ?: return@register MPRemoteCommandHandlerStatusCommandFailed
            requestSeek((position * 1000).toLong())
            MPRemoteCommandHandlerStatusSuccess
        }
    }

    internal fun requestSeek(
        positionMs: Long,
        relative: Boolean = false,
    ) {
        seekRequestFlow.tryEmit(positionMs to relative)
    }

    internal fun updateRemoteSkipAvailability(
        canSkipNext: Boolean,
        canSkipPrevious: Boolean,
    ) {
        val center = MPRemoteCommandCenter.sharedCommandCenter()
        center.nextTrackCommand.enabled = canSkipNext
        center.previousTrackCommand.enabled = canSkipPrevious
    }

    internal fun handleRemoteSkip(next: Boolean): Long {
        val center = MPRemoteCommandCenter.sharedCommandCenter()
        val command = if (next) center.nextTrackCommand else center.previousTrackCommand
        if (!command.enabled) return MPRemoteCommandHandlerStatusCommandFailed
        if (next) skipToNext() else skipToPrevious()
        return MPRemoteCommandHandlerStatusSuccess
    }

    private fun register(
        command: MPRemoteCommand,
        handler: (Any?) -> Long,
    ) {
        command.enabled = true
        remoteTargets += command to command.addTargetWithHandler(handler)
    }

    private fun updateNowPlayingInfo() {
        val song = _currentSong.value ?: return
        publishedDurationMs = _duration.value
        val queueList = queue.songs.value
        val queueIndex = queue.currentIndex.value
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo =
            mutableMapOf<Any?, Any?>(
                MPMediaItemPropertyTitle to song.title,
                MPMediaItemPropertyArtist to song.artists.joinToString { it.name },
                MPMediaItemPropertyPlaybackDuration to _duration.value / 1000.0,
                MPNowPlayingInfoPropertyElapsedPlaybackTime to _currentPosition.value / 1000.0,
                MPNowPlayingInfoPropertyPlaybackRate to if (_isPlaying.value) _playbackSpeed.value else 0f,
                MPNowPlayingInfoPropertyMediaType to 1L,
                MPNowPlayingInfoPropertyPlaybackQueueIndex to if (queueIndex >= 0) queueIndex else 0,
                MPNowPlayingInfoPropertyPlaybackQueueCount to queueList.size,
            ).apply {
                song.album?.name?.let { put(MPMediaItemPropertyAlbumTitle, it) }
                nowPlayingArtwork?.let { put(MPMediaItemPropertyArtwork, it) }
            }
    }

    private fun loadNowPlayingArtwork(song: SongItem) {
        artworkJob?.cancel()
        nowPlayingArtwork = null
        val artworkUrl = song.thumbnail ?: return
        artworkJob =
            scope.launch {
                val image =
                    withContext(Dispatchers.IO) {
                        NSURL
                            .URLWithString(artworkUrl)
                            ?.let(NSData::dataWithContentsOfURL)
                            ?.let(UIImage::imageWithData)
                    } ?: return@launch
                if (_currentSong.value?.id != song.id) return@launch
                nowPlayingArtwork = MPMediaItemArtwork(CGSizeMake(600.0, 600.0)) { image }
                updateNowPlayingInfo()
            }
    }

    private fun emitQueuePlayback(song: SongItem) {
        suspendForQueueTransition()
        _latestQueuePlaybackRequestId++
        _queuePlaybackRequests.tryEmit(
            QueuePlaybackRequest(
                requestId = _latestQueuePlaybackRequestId,
                song = song,
            ),
        )
    }

    private fun finishPlaybackReporting() {
        if (playbackInstanceId > 0L) {
            playbackReporter.onPlaybackStopped(playbackInstanceId, _currentPosition.value)
            playbackInstanceId = 0L
        }
        playbackInstanceFlow.value = null
    }

    private fun cleanupItemObservers() {
        endObserverToken?.let {
            NSNotificationCenter.defaultCenter.removeObserver(it)
            endObserverToken = null
        }
        failObserverToken?.let {
            NSNotificationCenter.defaultCenter.removeObserver(it)
            failObserverToken = null
        }
    }
}
