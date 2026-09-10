package com.metrolist.android.playback

import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.core.net.toUri
import androidx.media3.common.AdPlaybackState
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.shared.utils.canonicalArtworkUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * A Media3 Player implementation that exposes the active Android audio/video backend.
 * Replicates the behavior expected by MediaLibrarySession for persistent notifications.
 */
@UnstableApi
@Suppress("OVERRIDE_DEPRECATION")
class MediaSessionPlayer(
    private val musicPlayer: AndroidPlaybackPlayer,
    private val repeatMode: MutableStateFlow<Int>,
    private val isPlaybackLockedProvider: () -> Boolean = { AndroidListenTogetherManager.isGuestPlaybackLocked },
    private val isPlaybackLockedFlow: StateFlow<Boolean> = AndroidListenTogetherManager.isGuestPlaybackLockedFlow,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) : Player {
    companion object {
        const val TAG = "MediaSessionPlayer"
        private val WINDOW_UID = Any()
    }

    private val listeners = mutableListOf<Player.Listener>()

    init {
        scope.launch {
            combine(musicPlayer.isPlaying, musicPlayer.currentSong) { isPlaying, currentSong ->
                isPlaying to (currentSong != null)
            }.collectLatest { (isPlaying, hasSong) ->
                val state =
                    when {
                        !hasSong -> Player.STATE_IDLE
                        else -> Player.STATE_READY
                    }

                listeners.forEach {
                    it.onIsPlayingChanged(isPlaying)
                    it.onPlaybackStateChanged(state)
                    it.onPlayWhenReadyChanged(musicPlayer.wantsPlayback, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                }
            }
        }
        scope.launch {
            musicPlayer.currentSong.collectLatest { song ->
                listeners.forEach {
                    it.onMediaItemTransition(getCurrentMediaItem(), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
                    it.onMediaMetadataChanged(getMediaMetadata())
                    it.onTimelineChanged(getCurrentTimeline(), Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE)
                }
            }
        }
        scope.launch {
            musicPlayer.duration.collectLatest { duration ->
                if (duration > 0) {
                    listeners.forEach {
                        it.onTimelineChanged(getCurrentTimeline(), Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE)
                    }
                }
            }
        }
        scope.launch {
            isPlaybackLockedFlow.collectLatest {
                listeners.forEach {
                    it.onAvailableCommandsChanged(getAvailableCommands())
                    it.onTimelineChanged(getCurrentTimeline(), Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE)
                }
            }
        }
    }

    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
        musicPlayer.addPlayerListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
        musicPlayer.removePlayerListener(listener)
    }

    override fun getApplicationLooper(): Looper = Looper.getMainLooper()

    override fun prepare() { }

    override fun play() {
        if (isPlaybackLockedProvider()) return
        if (!musicPlayer.retryPendingQueuePlayback()) musicPlayer.resume()
    }

    override fun pause() {
        if (isPlaybackLockedProvider()) return
        musicPlayer.pause()
    }

    override fun stop() {
        if (isPlaybackLockedProvider()) return
        musicPlayer.stop()
    }

    override fun release() {
        musicPlayer.release()
    }

    override fun seekTo(
        mediaItemIndex: Int,
        positionMs: Long,
    ) {
        if (isPlaybackLockedProvider()) return
        musicPlayer.seekTo(positionMs)
    }

    override fun getPlaybackState(): Int =
        when {
            musicPlayer.currentSong.value == null -> Player.STATE_IDLE
            else -> Player.STATE_READY
        }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (isPlaybackLockedProvider()) return
        if (playWhenReady) musicPlayer.resume() else musicPlayer.pause()
    }

    override fun getPlayWhenReady(): Boolean = musicPlayer.wantsPlayback

    override fun setRepeatMode(repeatMode: Int) {
        if (isPlaybackLockedProvider()) return
        if (this.repeatMode.value == repeatMode) return
        this.repeatMode.value = repeatMode
        listeners.forEach { it.onRepeatModeChanged(repeatMode) }
    }

    override fun getRepeatMode(): Int = repeatMode.value

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        if (isPlaybackLockedProvider()) return
        if (musicPlayer.isShuffleEnabled == shuffleModeEnabled) return
        musicPlayer.toggleShuffle()
        listeners.forEach { it.onShuffleModeEnabledChanged(shuffleModeEnabled) }
    }

    override fun getShuffleModeEnabled(): Boolean = musicPlayer.isShuffleEnabled

    override fun isLoading(): Boolean = false

    override fun getDuration(): Long = musicPlayer.duration.value

    override fun getCurrentPosition(): Long = musicPlayer.currentPosition.value

    override fun getBufferedPosition(): Long = musicPlayer.bufferedPosition.value

    override fun getBufferedPercentage(): Int {
        val dur = musicPlayer.duration.value
        return if (dur > 0L) {
            ((musicPlayer.bufferedPosition.value.toFloat() / dur.toFloat()) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }
    }

    override fun getTotalBufferedDuration(): Long =
        (musicPlayer.bufferedPosition.value - musicPlayer.currentPosition.value)
            .coerceAtLeast(0L)

    override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters(musicPlayer.playbackSpeed())

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        if (isPlaybackLockedProvider()) return
        musicPlayer.setPlaybackSpeed(playbackParameters.speed)
    }

    override fun getCurrentTimeline(): Timeline =
        object : Timeline() {
            override fun getWindowCount(): Int = if (musicPlayer.currentSong.value != null) 1 else 0

            override fun getWindow(
                windowIndex: Int,
                window: Window,
                defaultPositionProjectionUs: Long,
            ): Window {
                val durationMs = musicPlayer.duration.value
                window.set(
                    WINDOW_UID,
                    getCurrentMediaItem(),
                    null,
                    C.TIME_UNSET,
                    C.TIME_UNSET,
                    C.TIME_UNSET,
                    !isPlaybackLockedProvider(), // isSeekable
                    false, // isDynamic
                    null, // liveConfiguration
                    0,
                    durationMs,
                    0,
                    0,
                    0,
                )
                return window
            }

            override fun getPeriodCount(): Int = if (musicPlayer.currentSong.value != null) 1 else 0

            override fun getPeriod(
                periodIndex: Int,
                period: Period,
                setIdentifiers: Boolean,
            ): Period {
                val durationMs = musicPlayer.duration.value
                period.set(WINDOW_UID, WINDOW_UID, 0, Util.msToUs(durationMs), 0, AdPlaybackState.NONE, false)
                return period
            }

            override fun getIndexOfPeriod(uid: Any): Int = if (uid == WINDOW_UID) 0 else C.INDEX_UNSET

            override fun getUidOfPeriod(periodIndex: Int): Any = WINDOW_UID
        }

    override fun getCurrentMediaItemIndex(): Int = 0

    override fun getMediaItemCount(): Int = if (musicPlayer.currentSong.value != null) 1 else 0

    override fun getMediaItemAt(index: Int): MediaItem = getCurrentMediaItem() ?: MediaItem.EMPTY

    override fun getCurrentMediaItem(): MediaItem? {
        val song = musicPlayer.currentSong.value ?: return null
        return MediaItem
            .Builder()
            .setMediaId(song.id)
            .setMediaMetadata(getMediaMetadata())
            .build()
    }

    override fun getMediaMetadata(): MediaMetadata {
        val song = musicPlayer.currentSong.value ?: return MediaMetadata.EMPTY
        return MediaMetadata
            .Builder()
            .setTitle(song.title)
            .setArtist(song.artists.joinToString { it.name })
            .setAlbumTitle(song.album?.name)
            .setArtworkUri(song.thumbnail?.let(::canonicalArtworkUrl)?.toUri())
            .build()
    }

    override fun getPlaylistMetadata(): MediaMetadata = MediaMetadata.EMPTY

    override fun setPlaylistMetadata(mediaMetadata: MediaMetadata) { }

    override fun getTrackSelectionParameters(): TrackSelectionParameters = TrackSelectionParameters.DEFAULT

    override fun setTrackSelectionParameters(parameters: TrackSelectionParameters) { }

    override fun getCurrentTracks(): Tracks = Tracks.EMPTY

    override fun getCurrentCues(): CueGroup = CueGroup.EMPTY_TIME_ZERO

    override fun getDeviceInfo(): DeviceInfo = DeviceInfo.UNKNOWN

    override fun getDeviceVolume(): Int = 0

    override fun isDeviceMuted(): Boolean = false

    override fun setDeviceVolume(
        volume: Int,
        flags: Int,
    ) { }

    override fun setDeviceMuted(
        muted: Boolean,
        flags: Int,
    ) { }

    override fun getAudioAttributes(): AudioAttributes = AudioAttributes.DEFAULT

    override fun getVideoSize(): VideoSize = musicPlayer.getVideoSize()

    override fun setVideoSurface(surface: Surface?) {
        musicPlayer.setVideoSurface(surface)
    }

    override fun setVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        musicPlayer.setVideoSurface(surfaceHolder)
    }

    override fun clearVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        musicPlayer.clearVideoSurface(surfaceHolder)
    }

    override fun setVideoSurfaceView(surfaceView: SurfaceView?) {
        musicPlayer.setVideoSurface(surfaceView)
    }

    override fun clearVideoSurfaceView(surfaceView: SurfaceView?) {
        musicPlayer.clearVideoSurface(surfaceView)
    }

    override fun setVideoTextureView(textureView: TextureView?) {
        musicPlayer.setVideoSurface(textureView)
    }

    override fun clearVideoTextureView(textureView: TextureView?) {
        musicPlayer.clearVideoSurface(textureView)
    }

    override fun clearVideoSurface() {
        musicPlayer.clearVideoSurface(null)
    }

    override fun clearVideoSurface(surface: Surface?) {
        musicPlayer.clearVideoSurface(surface)
    }

    override fun getCurrentPeriodIndex(): Int = 0

    override fun getNextMediaItemIndex(): Int = -1

    override fun getPreviousMediaItemIndex(): Int = -1

    override fun hasNextMediaItem(): Boolean = false

    override fun hasPreviousMediaItem(): Boolean = false

    override fun seekToNext() {
        if (isPlaybackLockedProvider()) return
        val mode = repeatMode.value
        val index = musicPlayer.currentMediaItemIndex.value
        val lastIndex = musicPlayer.songQueue.value.lastIndex
        if (mode == Player.REPEAT_MODE_ALL && index == lastIndex && lastIndex >= 0) {
            musicPlayer.skipToQueueItem(0)
        } else {
            musicPlayer.skipToNext()
        }
    }

    override fun seekToPrevious() {
        if (isPlaybackLockedProvider()) return
        musicPlayer.skipToPrevious()
    }

    override fun seekToNextMediaItem() {
        if (isPlaybackLockedProvider()) return
        val mode = repeatMode.value
        val index = musicPlayer.currentMediaItemIndex.value
        val lastIndex = musicPlayer.songQueue.value.lastIndex
        if (mode == Player.REPEAT_MODE_ALL && index == lastIndex && lastIndex >= 0) {
            musicPlayer.skipToQueueItem(0)
        } else {
            musicPlayer.skipToNext()
        }
    }

    override fun seekToPreviousMediaItem() {
        if (isPlaybackLockedProvider()) return
        musicPlayer.skipToPrevious()
    }

    override fun setPlaybackSpeed(speed: Float) {
        if (isPlaybackLockedProvider()) return
        musicPlayer.setPlaybackSpeed(speed)
    }

    override fun setVolume(volume: Float) {
        musicPlayer.setVolume((volume * 100).toInt())
    }

    override fun getVolume(): Float = musicPlayer.volume.value

    override fun getAvailableCommands(): Player.Commands {
        val builder =
            Player.Commands
                .Builder()
                .addAll(
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                    Player.COMMAND_SET_VIDEO_SURFACE,
                    Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                    Player.COMMAND_GET_VOLUME,
                    Player.COMMAND_SET_VOLUME,
                    Player.COMMAND_GET_TIMELINE,
                )
        if (!isPlaybackLockedProvider()) {
            builder.addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            )
        }
        return builder.build()
    }

    override fun isCommandAvailable(command: Int): Boolean = getAvailableCommands().contains(command)

    override fun isCurrentMediaItemDynamic(): Boolean = false

    override fun isCurrentMediaItemLive(): Boolean = false

    override fun isCurrentMediaItemSeekable(): Boolean = !isPlaybackLockedProvider() && musicPlayer.currentSong.value != null

    override fun isPlayingAd(): Boolean = false

    override fun isCurrentWindowSeekable(): Boolean = !isPlaybackLockedProvider() && musicPlayer.currentSong.value != null

    override fun getCurrentAdGroupIndex(): Int = -1

    override fun getCurrentAdIndexInAdGroup(): Int = -1

    override fun getContentDuration(): Long = getDuration()

    override fun getContentPosition(): Long = getCurrentPosition()

    override fun getContentBufferedPosition(): Long = getBufferedPosition()

    override fun setDeviceVolume(volume: Int) { }

    override fun setDeviceMuted(muted: Boolean) { }

    override fun seekToDefaultPosition() {
        if (isPlaybackLockedProvider()) return
        seekTo(0, 0)
    }

    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        if (isPlaybackLockedProvider()) return
        seekTo(mediaItemIndex, 0)
    }

    override fun seekTo(positionMs: Long) {
        if (isPlaybackLockedProvider()) return
        seekTo(0, positionMs)
    }

    override fun addMediaItem(mediaItem: MediaItem) { }

    override fun addMediaItem(
        index: Int,
        mediaItem: MediaItem,
    ) { }

    override fun addMediaItems(mediaItems: MutableList<MediaItem>) { }

    override fun addMediaItems(
        index: Int,
        mediaItems: MutableList<MediaItem>,
    ) { }

    override fun moveMediaItem(
        currentIndex: Int,
        newIndex: Int,
    ) {
        if (isPlaybackLockedProvider()) return
        musicPlayer.moveQueueItem(currentIndex, newIndex)
    }

    override fun moveMediaItems(
        fromIndex: Int,
        toIndex: Int,
        newIndex: Int,
    ) { }

    override fun removeMediaItem(index: Int) {
        if (isPlaybackLockedProvider()) return
        musicPlayer.removeQueueItem(index)
    }

    override fun removeMediaItems(
        fromIndex: Int,
        toIndex: Int,
    ) { }

    override fun clearMediaItems() { }

    override fun setMediaItem(mediaItem: MediaItem) { }

    override fun setMediaItem(
        mediaItem: MediaItem,
        startPositionMs: Long,
    ) { }

    override fun setMediaItem(
        mediaItem: MediaItem,
        resetPosition: Boolean,
    ) { }

    override fun setMediaItems(mediaItems: MutableList<MediaItem>) { }

    override fun setMediaItems(
        mediaItems: MutableList<MediaItem>,
        resetPosition: Boolean,
    ) { }

    override fun setMediaItems(
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ) { }

    override fun replaceMediaItem(
        index: Int,
        mediaItem: MediaItem,
    ) { }

    override fun replaceMediaItems(
        fromIndex: Int,
        toIndex: Int,
        mediaItems: List<MediaItem>,
    ) { }

    override fun canAdvertiseSession(): Boolean = true

    override fun getPlaybackSuppressionReason(): Int = Player.PLAYBACK_SUPPRESSION_REASON_NONE

    override fun isPlaying(): Boolean = musicPlayer.isPlaying.value

    override fun getPlayerError(): PlaybackException? = null

    override fun getSeekBackIncrement(): Long = 5000L

    override fun seekBack() {
        seekTo(maxOf(0, getCurrentPosition() - getSeekBackIncrement()))
    }

    override fun getSeekForwardIncrement(): Long = 5000L

    override fun seekForward() {
        seekTo(minOf(getDuration(), getCurrentPosition() + getSeekForwardIncrement()))
    }

    override fun getMaxSeekToPreviousPosition(): Long = 3000L

    override fun getCurrentManifest(): Any? = null

    override fun getCurrentWindowIndex(): Int = 0

    override fun getNextWindowIndex(): Int = -1

    override fun getPreviousWindowIndex(): Int = -1

    override fun isCurrentWindowDynamic(): Boolean = false

    override fun isCurrentWindowLive(): Boolean = false

    override fun getCurrentLiveOffset(): Long = 0L

    override fun mute() {
        setVolume(0f)
    }

    override fun unmute() {
        setVolume(1f)
    }

    override fun getSurfaceSize(): androidx.media3.common.util.Size = androidx.media3.common.util.Size.UNKNOWN

    override fun increaseDeviceVolume() { }

    override fun increaseDeviceVolume(flags: Int) { }

    override fun decreaseDeviceVolume() { }

    override fun decreaseDeviceVolume(flags: Int) { }

    override fun setAudioAttributes(
        audioAttributes: AudioAttributes,
        handleAudioFocus: Boolean,
    ) { }
}
