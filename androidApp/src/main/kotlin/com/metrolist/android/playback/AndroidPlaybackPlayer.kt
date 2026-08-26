package com.metrolist.android.playback

import android.content.Context
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.PlaybackFailure
import com.metrolist.shared.playback.QueuePlaybackRequest
import com.metrolist.shared.playback.SeekableMediaSource
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Android playback surface shared by the native and Media3 engines. */
interface AndroidPlaybackPlayer {
    val currentSong: StateFlow<SongItem?>
    val isPlaying: StateFlow<Boolean>
    val volume: StateFlow<Float>
    val playbackSpeed: StateFlow<Float>
    val currentPosition: StateFlow<Long>
    val duration: StateFlow<Long>
    val currentPlaybackResource: StateFlow<PlaybackResource?>
    val songQueue: StateFlow<List<SongItem>>
    val currentMediaItemIndex: StateFlow<Int>
    val queuePlaybackRequests: SharedFlow<QueuePlaybackRequest>
    val latestQueuePlaybackRequestId: Long
    val onEOFPlaybackInstance: SharedFlow<Long>
    val streamFailure: SharedFlow<PlaybackFailure>
    val isShuffleEnabled: Boolean
    val currentPlaybackInstanceId: Long
    val loadError: StateFlow<String?>
    var videoEnabled: Boolean
    var videoFrameListener: ((Any) -> Unit)?

    fun play(
        song: SongItem,
        url: String,
    )

    fun play(
        song: SongItem,
        resource: PlaybackResource,
    )

    fun pause()

    fun resume()

    fun stop()

    fun seekTo(position: Long)

    fun setVolume(level: Int)

    fun playbackSpeed(): Float

    fun setPlaybackSpeed(speed: Float)

    fun setQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        startPlaying: Boolean = false,
    )

    fun addToQueue(
        song: SongItem,
        playNext: Boolean = false,
    )

    fun removeQueueItem(index: Int)

    fun skipToNext()

    fun skipToPrevious()

    fun skipToQueueItem(index: Int)

    fun toggleShuffle(): Boolean

    fun restoreShuffleMode(enabled: Boolean)

    fun setPreferredDevice(device: Any?)

    fun getAudioSessionId(): Int

    fun release()

    fun retryPendingQueuePlayback(): Boolean

    fun finishInterruptedPlayback(
        playbackInstanceId: Long,
        positionMs: Long,
    )

    suspend fun prepareAndPlay(
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long = 0L,
        resumePlayback: Boolean = true,
        shouldCommit: () -> Boolean = { true },
        onPrepareFailure: (Throwable?) -> Unit = {},
        recoveryPlaybackInstanceId: Long? = null,
        replaceCurrentQueueItem: Boolean = false,
    ): Boolean

    fun prepareNextTrack(
        resource: PlaybackResource,
        expectedCurrentPlaybackInstanceId: Long = currentPlaybackInstanceId,
        expectedCurrentVideoId: String? = currentPlaybackResource.value?.videoId,
        startPaused: Boolean = false,
    ): PlaybackPreloadToken?

    fun swapToPreloadedQueueNext(
        token: PlaybackPreloadToken,
        resource: PlaybackResource,
    ): Boolean

    fun cancelNext()

    fun invalidateActiveStreamForNetworkChange()

    suspend fun refreshPlaybackResource(wantVideo: Boolean): Boolean

    fun createSabrVideoSource(resource: PlaybackResource): SeekableMediaSource?

    data class PlaybackPreloadToken(
        val generation: Long,
        val playerInstanceId: Long,
        val videoId: String,
    )
}

internal class NativeAndroidPlaybackPlayer(
    context: Context,
    private val delegate: MusicPlayer,
) : AndroidPlaybackPlayer {
    private val audioFocus = AndroidAudioFocus(context, delegate.isPlaying, delegate::pause, delegate::resume)
    override val currentSong = delegate.currentSong
    override val isPlaying = delegate.isPlaying
    override val volume = delegate.volume
    override val playbackSpeed = delegate.playbackSpeed
    override val currentPosition = delegate.currentPosition
    override val duration = delegate.duration
    override val currentPlaybackResource = delegate.currentPlaybackResource
    override val songQueue = delegate.songQueue
    override val currentMediaItemIndex = delegate.currentMediaItemIndex
    override val queuePlaybackRequests = delegate.queuePlaybackRequests
    override val latestQueuePlaybackRequestId get() = delegate.latestQueuePlaybackRequestId
    override val onEOFPlaybackInstance = delegate.onEOFPlaybackInstance
    override val streamFailure = delegate.streamFailure
    override val isShuffleEnabled get() = delegate.isShuffleEnabled
    override val currentPlaybackInstanceId get() = delegate.currentPlaybackInstanceId
    override val loadError = delegate.loadError
    override var videoEnabled
        get() = delegate.videoEnabled
        set(value) {
            delegate.videoEnabled = value
        }
    override var videoFrameListener
        get() = delegate.videoFrameListener
        set(value) {
            delegate.videoFrameListener = value
        }

    override fun play(
        song: SongItem,
        url: String,
    ) {
        if (audioFocus.request()) delegate.play(song, url)
    }

    override fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (audioFocus.request()) delegate.play(song, resource)
    }

    override fun pause() {
        delegate.pause()
        audioFocus.pause()
    }

    override fun resume() {
        if (audioFocus.request()) delegate.resume()
    }

    override fun stop() {
        delegate.stop()
        audioFocus.pause()
    }

    override fun seekTo(position: Long) = delegate.seekTo(position)

    override fun setVolume(level: Int) = delegate.setVolume(level)

    override fun playbackSpeed() = delegate.playbackSpeed()

    override fun setPlaybackSpeed(speed: Float) = delegate.setPlaybackSpeed(speed)

    override fun setQueue(
        songs: List<SongItem>,
        startIndex: Int,
        startPlaying: Boolean,
    ) = delegate.setQueue(songs, startIndex, startPlaying)

    override fun addToQueue(
        song: SongItem,
        playNext: Boolean,
    ) = delegate.addToQueue(song, playNext)

    override fun removeQueueItem(index: Int) = delegate.removeQueueItem(index)

    override fun skipToNext() = delegate.skipToNext()

    override fun skipToPrevious() = delegate.skipToPrevious()

    override fun skipToQueueItem(index: Int) = delegate.skipToQueueItem(index)

    override fun toggleShuffle() = delegate.toggleShuffle()

    override fun restoreShuffleMode(enabled: Boolean) = delegate.restoreShuffleMode(enabled)

    override fun setPreferredDevice(device: Any?) = delegate.setPreferredDevice(device)

    override fun getAudioSessionId() = delegate.getAudioSessionId()

    override fun release() {
        audioFocus.release()
        delegate.release()
    }

    override fun retryPendingQueuePlayback() = delegate.retryPendingQueuePlayback()

    override fun finishInterruptedPlayback(
        playbackInstanceId: Long,
        positionMs: Long,
    ) = delegate.finishInterruptedPlayback(playbackInstanceId, positionMs)

    override suspend fun prepareAndPlay(
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long,
        resumePlayback: Boolean,
        shouldCommit: () -> Boolean,
        onPrepareFailure: (Throwable?) -> Unit,
        recoveryPlaybackInstanceId: Long?,
        replaceCurrentQueueItem: Boolean,
    ): Boolean {
        val prepared =
            delegate.prepareAndPlay(
                song,
                resource,
                positionMs,
                resumePlayback && audioFocus.request(),
                shouldCommit,
                onPrepareFailure,
                recoveryPlaybackInstanceId,
                replaceCurrentQueueItem,
            )
        if (!prepared && !delegate.isPlaying.value) audioFocus.pause()
        return prepared
    }

    override fun prepareNextTrack(
        resource: PlaybackResource,
        expectedCurrentPlaybackInstanceId: Long,
        expectedCurrentVideoId: String?,
        startPaused: Boolean,
    ) = delegate.prepareNextTrack(resource, expectedCurrentPlaybackInstanceId, expectedCurrentVideoId, startPaused)?.let {
        AndroidPlaybackPlayer.PlaybackPreloadToken(it.generation, it.playerInstanceId, it.videoId)
    }

    override fun swapToPreloadedQueueNext(
        token: AndroidPlaybackPlayer.PlaybackPreloadToken,
        resource: PlaybackResource,
    ): Boolean {
        if (!audioFocus.request()) return false
        val swapped =
            delegate.swapToPreloadedQueueNext(
                MusicPlayer.PlaybackPreloadToken(token.generation, token.playerInstanceId, token.videoId),
                resource,
            )
        if (!swapped && !delegate.isPlaying.value) audioFocus.pause()
        return swapped
    }

    override fun cancelNext() = delegate.cancelNext()

    override fun invalidateActiveStreamForNetworkChange() = delegate.invalidateActiveStreamForNetworkChange()

    override suspend fun refreshPlaybackResource(wantVideo: Boolean) = delegate.refreshPlaybackResource(wantVideo)

    override fun createSabrVideoSource(resource: PlaybackResource) = delegate.createSabrVideoSource(resource)
}
