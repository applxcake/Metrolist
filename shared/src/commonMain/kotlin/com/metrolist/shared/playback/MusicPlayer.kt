package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

expect class MusicPlayer() {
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

    val songQueue: StateFlow<List<SongItem>>
    val currentMediaItemIndex: StateFlow<Int>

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

    fun moveQueueItem(
        from: Int,
        to: Int,
    )

    fun replaceUpcomingQueue(songs: List<SongItem>)

    fun skipToNext()

    fun skipToPrevious()

    fun skipToQueueItem(index: Int)

    fun toggleShuffle(): Boolean

    fun restoreShuffleMode(enabled: Boolean)

    val isShuffleEnabled: Boolean

    fun setPreferredDevice(device: Any?)

    fun getAudioSessionId(): Int

    fun release()

    val currentSong: StateFlow<SongItem?>
    val isPlaying: StateFlow<Boolean>
    val volume: StateFlow<Float>
    val playbackSpeed: StateFlow<Float>
    val currentPosition: StateFlow<Long>
    val bufferedPosition: StateFlow<Long>
    val duration: StateFlow<Long>
    val currentPlaybackResource: StateFlow<PlaybackResource?>
    val queuePlaybackRequests: SharedFlow<QueuePlaybackRequest>
    val latestQueuePlaybackRequestId: Long
    val onEOF: SharedFlow<Unit>
    val loadError: StateFlow<String?>

    var videoEnabled: Boolean
    var videoFrameListener: ((Any) -> Unit)?
}

data class QueuePlaybackRequest(
    val requestId: Long,
    val song: SongItem,
)
