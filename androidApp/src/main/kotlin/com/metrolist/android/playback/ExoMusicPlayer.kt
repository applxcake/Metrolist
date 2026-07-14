package com.metrolist.android.playback

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.pow
import java.util.concurrent.ConcurrentHashMap

@UnstableApi
class ExoMusicPlayer {
    companion object {
        private const val TAG = "ExoMusicPlayer"
        private const val MIN_RANGE_CHUNK_SIZE_BYTES = 256L * 1024L
    }

    data class StreamFailure(
        val videoId: String,
        val clientName: String?,
        val profileId: String?,
        val responseCode: Int,
        val urlHost: String?,
        val rangeHeader: String?,
    )

    private var exoPlayer: ExoPlayer? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _effectiveArtworkUrl = MutableStateFlow<String?>(null)
    val effectiveArtworkUrl: StateFlow<String?> = _effectiveArtworkUrl.asStateFlow()

    @Volatile
    private var _effectiveArtworkSongId: String? = null
    val effectiveArtworkSongId: String? get() = _effectiveArtworkSongId

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    private var currentResource: PlaybackResource? = null
    val currentPlaybackResource: PlaybackResource? get() = currentResource
    private val resourcesByVideoId = ConcurrentHashMap<String, PlaybackResource>()
    private val knownSongsByVideoId = ConcurrentHashMap<String, SongItem>()
    private var lastResolvedRangeHeader: String? = null
    private var lastRangeRecoveryKey: String? = null
    private var queueListenerAdded = false

    // Store song mapping for queue playback
    private val _songQueue = MutableStateFlow<List<SongItem>>(emptyList())
    val songQueue: StateFlow<List<SongItem>> = _songQueue.asStateFlow()

    var onStreamExpired: ((failure: StreamFailure) -> Unit)? = null
    var onPlaybackStatsReady: ((eventTime: AnalyticsListener.EventTime, playbackStats: PlaybackStats) -> Unit)? = null
    private var playbackStatsListener: PlaybackStatsListener? = null

    fun initialize(context: Context) {
        if (exoPlayer != null) return

        val defaultHttpDataSourceFactory =
            DefaultHttpDataSource
                .Factory()
                .setConnectTimeoutMs(30_000)
                .setReadTimeoutMs(30_000)

        val httpDataSourceFactory =
            DataSource.Factory {
                val httpDataSource = defaultHttpDataSourceFactory.createDataSource()
                object : DataSource by httpDataSource {
                    override fun open(dataSpec: DataSpec): Long {
                        return httpDataSource.open(dataSpec)
                    }
                }
            }

        val resolvingDataSourceFactory =
            ResolvingDataSource.Factory(
                DefaultDataSource.Factory(context, httpDataSourceFactory),
            ) { dataSpec ->
                val videoId = dataSpec.uri.host
                val res =
                    if (dataSpec.uri.scheme == "metrolist" && !videoId.isNullOrBlank()) {
                        resourcesByVideoId[videoId] ?: currentResource?.takeIf { it.videoId == videoId }
                    } else {
                        null
                    }
                if (res != null) {
                    val requestHeaders = linkedMapOf<String, String>()
                    requestHeaders.putAll(dataSpec.httpRequestHeaders)
                    requestHeaders.putAll(res.headers)

                    val start = dataSpec.position.coerceAtLeast(0L)
                    val chunkSize =
                        res.rangeChunkSizeBytes
                            .coerceAtLeast(MIN_RANGE_CHUNK_SIZE_BYTES)
                    val shouldUseBoundedRange = res.requireBoundedRange
                    val contentLength = res.contentLengthBytes
                    if (shouldUseBoundedRange) {
                        val requestedEnd =
                            if (contentLength != null && contentLength > 0L) {
                                // When content length is known, request the full remaining span in one shot.
                                // This avoids mid-track rollover to a new bounded chunk that some GVS URLs reject.
                                contentLength - 1L
                            } else if (dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length > 0L) {
                                start + dataSpec.length - 1L
                            } else {
                                // googlevideo often rejects open-ended ranges such as bytes=0-
                                start + chunkSize - 1L
                            }
                        val boundedEnd =
                            contentLength?.let { length ->
                                if (start >= length) -1L else minOf(requestedEnd, length - 1L)
                            } ?: requestedEnd
                        if (boundedEnd >= start) {
                            requestHeaders["Range"] = "bytes=$start-$boundedEnd"
                            lastResolvedRangeHeader = requestHeaders["Range"]
                        }
                    }

                    dataSpec
                        .buildUpon()
                        .setUri(res.url)
                        .setHttpRequestHeaders(requestHeaders)
                        .build()
                } else {
                    dataSpec
                }
            }

        exoPlayer =
            ExoPlayer
                .Builder(context, StableAudioRenderersFactory(context))
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    true,
                ).setMediaSourceFactory(DefaultMediaSourceFactory(resolvingDataSourceFactory))
                .build()
                .apply {
                    setHandleAudioBecomingNoisy(true)
                    addListener(
                        object : Player.Listener {
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                _isPlaying.value = isPlaying
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                when (playbackState) {
                                    Player.STATE_ENDED -> {
                                        _onEOF.tryEmit(Unit)
                                    }

                                    Player.STATE_READY -> {
                                        _duration.value = duration.coerceAtLeast(0L)
                                    }

                                    else -> {}
                                }
                            }

                            override fun onPositionDiscontinuity(
                                oldPosition: Player.PositionInfo,
                                newPosition: Player.PositionInfo,
                                reason: Int,
                            ) {
                                _currentPosition.value = newPosition.positionMs.coerceAtLeast(0L)
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                Timber.tag(TAG).e(error, "player error code=%d message=%s", error.errorCode, error.message)
                                if (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                                    val cause = error.cause as? HttpDataSource.InvalidResponseCodeException
                                    if (cause != null &&
                                        (cause.responseCode == 403 || cause.responseCode == 410 || cause.responseCode == 416)
                                    ) {
                                        val mediaId = exoPlayer?.currentMediaItem?.mediaId
                                        val activeResource =
                                            mediaId?.let { resourcesByVideoId[it] }
                                                ?: currentResource?.takeIf { it.videoId == mediaId }
                                                ?: currentResource
                                        activeResource?.let { resource ->
                                            if (cause.responseCode == 416 && resource.requireBoundedRange) {
                                                val recoveryKey = "${resource.videoId}:${resource.profileId}:${_currentPosition.value}"
                                                if (lastRangeRecoveryKey != recoveryKey) {
                                                    lastRangeRecoveryKey = recoveryKey
                                                    val currentSong = _currentSong.value
                                                    if (currentSong != null) {
                                                        Timber.tag(TAG).w(
                                                            "range strategy 416 detected, retrying once unbounded videoId=%s client=%s profile=%s position=%d prevRange=%s",
                                                            resource.videoId,
                                                            resource.clientName,
                                                            resource.profileId,
                                                            _currentPosition.value,
                                                            lastResolvedRangeHeader ?: "unknown",
                                                        )
                                                        play(
                                                            song = currentSong,
                                                            resource = resource.copy(requireBoundedRange = false),
                                                            startPositionMs = _currentPosition.value,
                                                        )
                                                        return
                                                    }
                                                }
                                            }
                                            val failure =
                                                StreamFailure(
                                                    videoId = resource.videoId,
                                                    clientName = resource.clientName,
                                                    profileId = resource.profileId,
                                                    responseCode = cause.responseCode,
                                                    urlHost = kotlin.runCatching { resource.url.toUri().host }.getOrNull(),
                                                    rangeHeader =
                                                        cause.headerFields["content-range"]?.firstOrNull() ?: lastResolvedRangeHeader,
                                                )
                                            Timber.tag(TAG).w(
                                                "stream profile failed videoId=%s client=%s profile=%s host=%s httpCode=%d range=%s",
                                                failure.videoId,
                                                failure.clientName ?: "unknown",
                                                failure.profileId ?: "unknown",
                                                failure.urlHost ?: "unknown",
                                                failure.responseCode,
                                                failure.rangeHeader ?: "unknown",
                                            )
                                            onStreamExpired?.invoke(failure)
                                        }
                                    }
                                }
                            }
                        },
                    )

                    // Add AnalyticsListener for playback stats
                    playbackStatsListener = PlaybackStatsListener(false) { eventTime, playbackStats ->
                        onPlaybackStatsReady?.invoke(eventTime, playbackStats)
                    }
                    playbackStatsListener?.let { addAnalyticsListener(it) }
                }

        // Start position polling
        scope.launch {
            while (isActive) {
                exoPlayer?.let { player ->
                    if (player.duration > 0) {
                        _duration.value = player.duration.coerceAtLeast(0L)
                    }
                    _currentPosition.value = player.currentPosition.coerceAtLeast(0L)
                }
                delay(100)
            }
        }
    }

    fun play(
        song: SongItem,
        resource: PlaybackResource,
        startPositionMs: Long = 0,
    ) {
        rememberPlaybackResource(resource)
        currentResource = resource
        lastResolvedRangeHeader = null
        if (resource.requireBoundedRange) {
            lastRangeRecoveryKey = null
        }
        _currentSong.value = song
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _songQueue.value = listOf(song)
        knownSongsByVideoId[song.id] = song
        exoPlayer?.let(::ensureQueueListener)

        exoPlayer?.let { player ->
            val mediaItem =
                MediaItem
                    .Builder()
                    .setMediaId(song.id)
                    .setUri(
                        if (resource.url.startsWith("file:")) {
                            resource.url
                        } else {
                            "metrolist://${resource.videoId}"
                        },
                    )
                    .setMediaMetadata(
                        androidx.media3.common.MediaMetadata
                            .Builder()
                            .setTitle(song.title)
                            .setArtist(song.artists.joinToString(", ") { it.name })
                            .setAlbumTitle(song.album?.name)
                            .setArtworkUri(song.thumbnail?.toUri())
                            .build(),
                    ).build()

            player.setMediaItem(mediaItem, startPositionMs)
            player.prepare()
            player.play()

            if (Settings.shared.audioNormalization) {
                resource.loudnessDb?.let { db ->
                    val gain = 10f.pow(-db.toFloat() / 20f)
                    // Preserve user volume setting while applying normalization.
                    val baseVolume = player.volume.coerceIn(0f, 1f)
                    player.volume = (baseVolume * gain).coerceIn(0f, 1f)
                    Timber.tag(TAG).d("applied loudness normalization db=%.2f gain=%.3f", db, gain)
                }
            }
        }
    }

    fun playSongs(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        if (songs.isEmpty()) return
        val seen = mutableSetOf<String>()
        val deduped = songs.filter { seen.add(it.id) }
        _songQueue.value = deduped
        deduped.forEach { knownSongsByVideoId[it.id] = it }
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = deduped.getOrNull(startIndex)
        exoPlayer?.let(::ensureQueueListener)
    }

    fun rememberExternalQueueSongs(songs: List<SongItem>) {
        songs.forEach { knownSongsByVideoId[it.id] = it }
    }

    fun showPendingPlayback(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        if (songs.isEmpty()) return
        val seen = mutableSetOf<String>()
        val deduped = songs.filter { seen.add(it.id) }
        _songQueue.value = deduped
        deduped.forEach { knownSongsByVideoId[it.id] = it }
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = deduped.getOrNull(startIndex.coerceIn(0, deduped.lastIndex))
        _currentPosition.value = 0L
        _duration.value = deduped.getOrNull(startIndex.coerceIn(0, deduped.lastIndex))?.duration?.times(1000L) ?: 0L
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun resume() {
        exoPlayer?.play()
    }

    fun stop() {
        exoPlayer?.stop()
        _songQueue.value = emptyList()
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = null
        _isPlaying.value = false
        _currentPosition.value = 0L
        _duration.value = 0L
        currentResource = null
        resourcesByVideoId.clear()
        knownSongsByVideoId.clear()
        lastResolvedRangeHeader = null
        lastRangeRecoveryKey = null
    }

    fun rememberPlaybackResource(resource: PlaybackResource) {
        resourcesByVideoId[resource.videoId] = resource
    }

    fun hasPlaybackResource(videoId: String): Boolean =
        currentResource?.videoId == videoId || resourcesByVideoId.containsKey(videoId)

    fun playbackResource(videoId: String): PlaybackResource? =
        resourcesByVideoId[videoId] ?: currentResource?.takeIf { it.videoId == videoId }

    fun seekTo(position: Long) {
        exoPlayer?.seekTo(position.coerceAtLeast(0L))
        _currentPosition.value = position.coerceAtLeast(0L)
    }

    fun setVolume(level: Int) {
        exoPlayer?.volume = level / 100f
    }

    fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
        // Queue management is handled by MusicQueue class
    }

    fun release() {
        Timber.tag(TAG).d("release player")
        scope.cancel()
        exoPlayer?.release()
        exoPlayer = null
        queueListenerAdded = false
    }

    // Additional methods for queue support
    fun playQueueItems(
        items: List<MediaItem>,
        songs: List<SongItem>,
        startIndex: Int = 0,
        startPositionMs: Long = 0,
        playWhenReady: Boolean = true,
    ) {
        // Dedup: keep only the first occurrence of each song ID
        val seen = mutableSetOf<String>()
        val dedupedPairs = items.zip(songs).filter { (_, song) ->
            seen.add(song.id)
        }
        val dedupedItems = dedupedPairs.map { it.first }
        val dedupedSongs = dedupedPairs.map { it.second }
        val adjustedStart = startIndex.coerceAtMost(dedupedSongs.lastIndex)

        _songQueue.value = dedupedSongs
        dedupedSongs.forEach { knownSongsByVideoId[it.id] = it }
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = dedupedSongs.getOrNull(adjustedStart)

        exoPlayer?.let { player ->
            ensureQueueListener(player)
            player.setMediaItems(dedupedItems, adjustedStart, startPositionMs)
            player.prepare()
            if (playWhenReady) {
                player.play()
            } else {
                player.pause()
            }
        }
    }

    fun addToQueue(
        item: MediaItem,
        song: SongItem,
        index: Int? = null,
    ) {
        val currentSongs = _songQueue.value
        // Skip if song is already in queue
        if (currentSongs.any { it.id == song.id }) return
        val mutableSongs = currentSongs.toMutableList()
        if (index != null && index in 0..mutableSongs.size) {
            exoPlayer?.addMediaItem(index, item)
            mutableSongs.add(index, song)
        } else {
            exoPlayer?.addMediaItem(item)
            mutableSongs.add(song)
        }
        knownSongsByVideoId[song.id] = song
        _songQueue.value = mutableSongs
    }

    fun addToQueue(
        items: List<MediaItem>,
        songs: List<SongItem>,
        index: Int? = null,
    ) {
        if (items.isEmpty() || songs.isEmpty()) return
        val currentSongs = _songQueue.value
        val existingIds = currentSongs.map { it.id }.toSet()
        // Filter out songs already in the queue
        val pairs = items.zip(songs).filter { (_, song) ->
            song.id !in existingIds
        }
        if (pairs.isEmpty()) return
        val cappedSongs = pairs.map { it.second }
        val cappedItems = pairs.map { it.first }
        val mutableSongs = currentSongs.toMutableList()
        if (index != null && index in 0..mutableSongs.size) {
            exoPlayer?.addMediaItems(index, cappedItems)
            mutableSongs.addAll(index, cappedSongs)
        } else {
            exoPlayer?.addMediaItems(cappedItems)
            mutableSongs.addAll(cappedSongs)
        }
        cappedSongs.forEach { knownSongsByVideoId[it.id] = it }
        _songQueue.value = mutableSongs
    }

    fun playNext(index: Int) {
        val currentIndex = currentMediaItemIndex
        if (index == currentIndex) return
        val targetIndex = if (index < currentIndex) currentIndex else currentIndex + 1
        moveQueueItem(index, targetIndex.coerceAtMost(_songQueue.value.size - 1))
    }

    private fun ensureQueueListener(player: ExoPlayer) {
        if (queueListenerAdded) return
        queueListenerAdded = true
        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    val index = player.currentMediaItemIndex
                    val mediaId = mediaItem?.mediaId
                    currentResource =
                        mediaId?.let { resourcesByVideoId[it] }
                            ?: currentResource?.takeIf { it.videoId == mediaId }
                    _effectiveArtworkUrl.value = null
                    _effectiveArtworkSongId = null
                    _currentSong.value = _songQueue.value.getOrNull(index)
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    val synchronizedSongs =
                        (0 until timeline.windowCount).mapNotNull { index ->
                            val mediaId = player.getMediaItemAt(index).mediaId
                            knownSongsByVideoId[mediaId] ?: _songQueue.value.firstOrNull { it.id == mediaId }
                        }
                    if (synchronizedSongs.size == timeline.windowCount) {
                        _songQueue.value = synchronizedSongs
                        syncCurrentSongFromPlayer()
                    }
                }
            },
        )
    }

    fun clearQueue() {
        exoPlayer?.clearMediaItems()
        _songQueue.value = emptyList()
        resourcesByVideoId.clear()
        knownSongsByVideoId.clear()
        currentResource = null
    }

    fun skipToNext() {
        exoPlayer?.seekToNext()
    }

    fun skipToPrevious() {
        exoPlayer?.seekToPrevious()
    }

    fun skipToQueueItem(index: Int) {
        exoPlayer?.seekToDefaultPosition(index)
    }

    val currentMediaItemIndex: Int
        get() = exoPlayer?.currentMediaItemIndex ?: -1

    val mediaItemCount: Int
        get() = exoPlayer?.mediaItemCount ?: 0

    fun getMediaItemAt(index: Int): MediaItem? =
        try {
            exoPlayer?.getMediaItemAt(index)
        } catch (_: Exception) {
            null
        }

    fun setRepeatMode(repeatMode: Int) {
        exoPlayer?.repeatMode = repeatMode
    }

    fun setShuffleModeEnabled(enabled: Boolean) {
        exoPlayer?.shuffleModeEnabled = enabled
    }

    fun removeQueueItem(index: Int) {
        val mutableSongs = _songQueue.value.toMutableList()
        if (index in mutableSongs.indices) {
            exoPlayer?.removeMediaItem(index)
            mutableSongs.removeAt(index)
            _songQueue.value = mutableSongs
            syncCurrentSongFromPlayer()
        }
    }

    fun moveQueueItem(
        fromIndex: Int,
        toIndex: Int,
    ) {
        val mutableSongs = _songQueue.value.toMutableList()
        if (fromIndex in mutableSongs.indices && toIndex in mutableSongs.indices) {
            exoPlayer?.moveMediaItem(fromIndex, toIndex)
            val item = mutableSongs.removeAt(fromIndex)
            mutableSongs.add(toIndex, item)
            _songQueue.value = mutableSongs
            syncCurrentSongFromPlayer()
        }
    }

    private fun syncCurrentSongFromPlayer() {
        val index = currentMediaItemIndex
        val mediaId = exoPlayer?.currentMediaItem?.mediaId
        currentResource =
            mediaId?.let { resourcesByVideoId[it] }
                ?: currentResource?.takeIf { it.videoId == mediaId }
        _currentSong.value = _songQueue.value.getOrNull(index)
    }

    val exoPlayerInstance: ExoPlayer?
        get() = exoPlayer

    fun setEffectiveArtworkUrl(songId: String, url: String) {
        _effectiveArtworkSongId = songId
        _effectiveArtworkUrl.value = url
    }

    fun clearEffectiveArtworkUrl() {
        _effectiveArtworkSongId = null
        _effectiveArtworkUrl.value = null
    }
}
