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
import com.metrolist.shared.playback.VideoPlayer
import com.metrolist.shared.utils.canonicalArtworkUrl
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * A Media3 Player implementation that exposes the active Android audio backend.
 * Replicates the behavior expected by MediaLibrarySession for persistent notifications.
 */
@UnstableApi
@Suppress("OVERRIDE_DEPRECATION")
class MediaSessionPlayer(
    private val musicPlayer: AndroidPlaybackPlayer,
) : Player {
    companion object {
        const val TAG = "MediaSessionPlayer"
        private val WINDOW_UID = Any()
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val listeners = mutableListOf<Player.Listener>()

    private var videoSurface: Any? = null
    private val videoMode = MutableStateFlow(false)
    private var videoPlayer: VideoPlayer? = null
    private var activeVideoUrl: String? = null
    private var activeVideoResource: PlaybackResource? = null
    private var currentVideoSize = VideoSize.UNKNOWN

    init {
        scope.launch {
            combine(musicPlayer.isPlaying, musicPlayer.currentSong) { isPlaying, currentSong ->
                isPlaying to (currentSong != null)
            }.collectLatest { (isPlaying, hasSong) ->
                if (isPlaying) videoPlayer?.resume() else videoPlayer?.pause()

                val state =
                    when {
                        !hasSong -> Player.STATE_IDLE
                        else -> Player.STATE_READY
                    }

                listeners.forEach {
                    it.onIsPlayingChanged(isPlaying)
                    it.onPlaybackStateChanged(state)
                    it.onPlayWhenReadyChanged(isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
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
            combine(videoMode, musicPlayer.currentPlaybackResource) { mode, resource ->
                mode to resource
            }.collectLatest { (mode, resource) ->
                manageVideoSource(resource.takeIf { mode })
            }
        }
    }

    private fun manageVideoSource(resource: PlaybackResource?) {
        val url = resource?.videoUrl
        if (url.isNullOrBlank() || !videoMode.value) {
            videoPlayer?.close()
            videoPlayer = null
            activeVideoUrl = null
            activeVideoResource = null
            currentVideoSize = VideoSize.UNKNOWN
            return
        }
        if (resource === activeVideoResource && videoPlayer != null) {
            if (musicPlayer.isPlaying.value) videoPlayer?.resume() else videoPlayer?.pause()
            return
        }
        videoPlayer?.close()

        val player =
            VideoPlayer(
                onFrame = { },
                onEnded = { },
                onSeekLanded = { },
                onVideoSizeChanged = { width, height ->
                    currentVideoSize = VideoSize(width, height)
                    listeners.forEach { it.onVideoSizeChanged(currentVideoSize) }
                },
                onRenderedFirstFrame = { listeners.forEach { it.onRenderedFirstFrame() } },
            )
        player.setSurface(videoSurface)
        videoPlayer = player
        activeVideoUrl = url
        activeVideoResource = resource

        val loaded =
            if (resource.hasSabrVideo) {
                musicPlayer.createSabrVideoSource(resource)?.let { source ->
                    player.load(source) { musicPlayer.getRealtimePositionMs() }
                } ?: false
            } else {
                player.load(url, resource.headers) { musicPlayer.getRealtimePositionMs() }
            }
        if (videoPlayer === player && loaded) {
            player.play(startPaused = !musicPlayer.isPlaying.value)
        } else if (!loaded) {
            player.close()
            if (videoPlayer === player) videoPlayer = null
            if (activeVideoResource === resource) activeVideoResource = null
            activeVideoUrl = null
        }
    }

    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
    }

    override fun getApplicationLooper(): Looper = Looper.getMainLooper()

    override fun prepare() { }

    override fun play() {
        if (!musicPlayer.retryPendingQueuePlayback()) musicPlayer.resume()
    }

    override fun pause() {
        musicPlayer.pause()
    }

    override fun stop() {
        musicPlayer.stop()
        videoPlayer?.close()
        videoPlayer = null
        activeVideoUrl = null
        activeVideoResource = null
    }

    override fun release() {
        musicPlayer.release()
        videoPlayer?.close()
        videoPlayer = null
        activeVideoUrl = null
        activeVideoResource = null
    }

    override fun seekTo(
        mediaItemIndex: Int,
        positionMs: Long,
    ) {
        musicPlayer.seekTo(positionMs)
        videoPlayer?.seekTo(positionMs)
    }

    override fun getPlaybackState(): Int =
        when {
            musicPlayer.currentSong.value == null -> Player.STATE_IDLE
            else -> Player.STATE_READY
        }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) musicPlayer.resume() else musicPlayer.pause()
    }

    override fun getPlayWhenReady(): Boolean = musicPlayer.isPlaying.value

    override fun setRepeatMode(repeatMode: Int) { }

    override fun getRepeatMode(): Int = Player.REPEAT_MODE_OFF

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        if (musicPlayer.isShuffleEnabled == shuffleModeEnabled) return
        musicPlayer.toggleShuffle()
        listeners.forEach { it.onShuffleModeEnabledChanged(shuffleModeEnabled) }
    }

    override fun getShuffleModeEnabled(): Boolean = musicPlayer.isShuffleEnabled

    override fun isLoading(): Boolean = false

    override fun getDuration(): Long = musicPlayer.duration.value

    override fun getCurrentPosition(): Long = musicPlayer.currentPosition.value

    override fun getBufferedPosition(): Long = musicPlayer.currentPosition.value

    override fun getBufferedPercentage(): Int = 0

    override fun getTotalBufferedDuration(): Long = 0

    override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters(musicPlayer.playbackSpeed())

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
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
                    true, // isSeekable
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

    override fun getVideoSize(): VideoSize = currentVideoSize

    override fun setVideoSurface(surface: Surface?) {
        this.videoSurface = surface
        videoPlayer?.setSurface(surface)
        videoMode.value = surface != null
    }

    override fun setVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        this.videoSurface = surfaceHolder
        videoPlayer?.setSurface(surfaceHolder)
        videoMode.value = surfaceHolder != null
    }

    override fun clearVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        if (videoSurface === surfaceHolder) setVideoSurface(null)
    }

    override fun setVideoSurfaceView(surfaceView: SurfaceView?) {
        this.videoSurface = surfaceView
        videoPlayer?.setSurface(surfaceView)
        videoMode.value = surfaceView != null
    }

    override fun clearVideoSurfaceView(surfaceView: SurfaceView?) {
        if (videoSurface === surfaceView) setVideoSurface(null)
    }

    override fun setVideoTextureView(textureView: TextureView?) {
        this.videoSurface = textureView
        videoPlayer?.setSurface(textureView)
        videoMode.value = textureView != null
    }

    override fun clearVideoTextureView(textureView: TextureView?) {
        if (videoSurface === textureView) setVideoSurface(null)
    }

    override fun getCurrentPeriodIndex(): Int = 0

    override fun getNextMediaItemIndex(): Int = -1

    override fun getPreviousMediaItemIndex(): Int = -1

    override fun hasNextMediaItem(): Boolean = false

    override fun hasPreviousMediaItem(): Boolean = false

    override fun seekToNext() {
        musicPlayer.skipToNext()
    }

    override fun seekToPrevious() {
        musicPlayer.skipToPrevious()
    }

    override fun seekToNextMediaItem() {
        musicPlayer.skipToNext()
    }

    override fun seekToPreviousMediaItem() {
        musicPlayer.skipToPrevious()
    }

    override fun setPlaybackSpeed(speed: Float) {
        musicPlayer.setPlaybackSpeed(speed)
    }

    override fun setVolume(volume: Float) {
        musicPlayer.setVolume((volume * 100).toInt())
    }

    override fun getVolume(): Float = musicPlayer.volume.value

    override fun clearVideoSurface() {
        setVideoSurface(null)
    }

    override fun clearVideoSurface(surface: Surface?) {
        if (videoSurface === surface) setVideoSurface(null)
    }

    override fun getAvailableCommands(): Player.Commands =
        Player.Commands
            .Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_SET_VIDEO_SURFACE,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                Player.COMMAND_GET_VOLUME,
                Player.COMMAND_SET_VOLUME,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
            ).build()

    override fun isCommandAvailable(command: Int): Boolean = getAvailableCommands().contains(command)

    override fun isCurrentMediaItemDynamic(): Boolean = false

    override fun isCurrentMediaItemLive(): Boolean = false

    override fun isCurrentMediaItemSeekable(): Boolean = musicPlayer.currentSong.value != null

    override fun isPlayingAd(): Boolean = false

    override fun isCurrentWindowSeekable(): Boolean = musicPlayer.currentSong.value != null

    override fun getCurrentAdGroupIndex(): Int = -1

    override fun getCurrentAdIndexInAdGroup(): Int = -1

    override fun getContentDuration(): Long = getDuration()

    override fun getContentPosition(): Long = getCurrentPosition()

    override fun getContentBufferedPosition(): Long = getBufferedPosition()

    override fun setDeviceVolume(volume: Int) { }

    override fun setDeviceMuted(muted: Boolean) { }

    override fun seekToDefaultPosition() {
        seekTo(0, 0)
    }

    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        seekTo(mediaItemIndex, 0)
    }

    override fun seekTo(positionMs: Long) {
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
    ) { }

    override fun moveMediaItems(
        fromIndex: Int,
        toIndex: Int,
        newIndex: Int,
    ) { }

    override fun removeMediaItem(index: Int) { }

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
