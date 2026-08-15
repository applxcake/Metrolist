package com.metrolist.android.playback

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.media3.common.AudioAttributes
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
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.ffmpeg.Frame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.nio.ByteBuffer

/**
 * A Media3 Player implementation that wraps our custom FFmpeg-based MusicPlayer.
 * This allows us to use the custom engine with MediaLibrarySession and other Media3 components.
 */
class FFmpegPlayer(private val musicPlayer: MusicPlayer) : Player {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val listeners = mutableListOf<Player.Listener>()

    private var videoSurface: Surface? = null
    private var videoBitmap: Bitmap? = null
    private val drawRect = Rect()

    init {
        scope.launch {
            musicPlayer.isPlaying.collectLatest { isPlaying ->
                listeners.forEach { it.onIsPlayingChanged(isPlaying) }
                listeners.forEach { it.onPlaybackStateChanged(if (isPlaying) Player.STATE_READY else Player.STATE_BUFFERING) }
            }
        }
        scope.launch {
            musicPlayer.currentSong.collectLatest { song ->
                listeners.forEach { it.onMediaItemTransition(getCurrentMediaItem(), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) }
            }
        }
        
        musicPlayer.videoFrameListener = videoFrame@{ anyFrame: Any ->
            val frame = anyFrame as? Frame ?: return@videoFrame
            val surface = videoSurface ?: return@videoFrame
            val buffer = frame.image?.get(0) as? ByteBuffer ?: return@videoFrame

            val width = frame.imageWidth
            val height = frame.imageHeight
            if (width <= 0 || height <= 0) return@videoFrame

            if (videoBitmap?.width != width || videoBitmap?.height != height) {
                videoBitmap?.recycle()
                videoBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val size = VideoSize(width, height)
                listeners.forEach { it.onVideoSizeChanged(size) }
            }

            val bitmap = videoBitmap ?: return@videoFrame
            buffer.rewind()
            bitmap.copyPixelsFromBuffer(buffer)

            try {
                val canvas = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    surface.lockHardwareCanvas()
                } else {
                    surface.lockCanvas(null)
                } ?: return@videoFrame
                
                // Maintain aspect ratio
                val canvasWidth = canvas.width.toFloat()
                val canvasHeight = canvas.height.toFloat()
                val bitmapWidth = width.toFloat()
                val bitmapHeight = height.toFloat()
                
                val canvasAspect = canvasWidth / canvasHeight
                val bitmapAspect = bitmapWidth / bitmapHeight
                
                if (bitmapAspect > canvasAspect) {
                    val h = canvasWidth / bitmapAspect
                    val y = (canvasHeight - h) / 2
                    drawRect.set(0, y.toInt(), canvasWidth.toInt(), (y + h).toInt())
                } else {
                    val w = canvasHeight * bitmapAspect
                    val x = (canvasWidth - w) / 2
                    drawRect.set(x.toInt(), 0, (x + w).toInt(), canvasHeight.toInt())
                }

                canvas.drawColor(android.graphics.Color.BLACK)
                canvas.drawBitmap(bitmap, null, drawRect, null)
                surface.unlockCanvasAndPost(canvas)
            } catch (e: Exception) {
                // Surface might be destroyed
            }
        }
    }

    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
    }

    override fun getApplicationLooper(): Looper = Looper.getMainLooper()

    override fun prepare() {
        // Already prepared by MusicPlayer
    }

    override fun play() {
        musicPlayer.resume()
    }

    override fun pause() {
        musicPlayer.pause()
    }

    override fun stop() {
        musicPlayer.stop()
    }

    override fun release() {
        musicPlayer.release()
    }

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        musicPlayer.seekTo(positionMs)
    }

    override fun getPlaybackState(): Int = if (musicPlayer.isPlaying.value) Player.STATE_READY else Player.STATE_BUFFERING

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) musicPlayer.resume() else musicPlayer.pause()
    }

    override fun getPlayWhenReady(): Boolean = musicPlayer.isPlaying.value

    override fun setRepeatMode(repeatMode: Int) {}

    override fun getRepeatMode(): Int = Player.REPEAT_MODE_OFF

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {}

    override fun getShuffleModeEnabled(): Boolean = false

    override fun isLoading(): Boolean = false

    override fun getDuration(): Long = musicPlayer.duration.value

    override fun getCurrentPosition(): Long = musicPlayer.currentPosition.value

    override fun getBufferedPosition(): Long = musicPlayer.currentPosition.value

    override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters(musicPlayer.playbackSpeed())

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        musicPlayer.setPlaybackSpeed(playbackParameters.speed)
    }

    override fun getCurrentTimeline(): Timeline = Timeline.EMPTY

    override fun getCurrentMediaItemIndex(): Int = 0

    override fun getMediaItemCount(): Int = 1

    override fun getMediaItemAt(index: Int): MediaItem = MediaItem.EMPTY

    override fun getTrackSelectionParameters(): TrackSelectionParameters = TrackSelectionParameters.DEFAULT_WITHOUT_CONTEXT
    override fun setTrackSelectionParameters(parameters: TrackSelectionParameters) {}
    override fun getCurrentTracks(): Tracks = Tracks.EMPTY
    override fun getMediaMetadata(): MediaMetadata = MediaMetadata.EMPTY
    override fun getPlaylistMetadata(): MediaMetadata = MediaMetadata.EMPTY
    override fun setPlaylistMetadata(mediaMetadata: MediaMetadata) {}
    override fun getCurrentCues(): CueGroup = CueGroup.EMPTY_TIME_ZERO
    override fun getDeviceInfo(): DeviceInfo = DeviceInfo.UNKNOWN
    override fun getDeviceVolume(): Int = 0
    override fun isDeviceMuted(): Boolean = false
    override fun setDeviceVolume(volume: Int, flags: Int) {}
    override fun setDeviceMuted(muted: Boolean, flags: Int) {}
    override fun getAudioAttributes(): AudioAttributes = AudioAttributes.DEFAULT
    override fun getVideoSize(): VideoSize {
        val bitmap = videoBitmap
        return if (bitmap != null) VideoSize(bitmap.width, bitmap.height) else VideoSize.UNKNOWN
    }
    override fun setVideoSurface(surface: Surface?) {
        this.videoSurface = surface
        musicPlayer.videoEnabled = surface != null
    }
    override fun setVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        setVideoSurface(surfaceHolder?.surface)
    }
    override fun clearVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        if (videoSurface === surfaceHolder?.surface) {
            setVideoSurface(null)
        }
    }
    override fun setVideoSurfaceView(surfaceView: SurfaceView?) {
        setVideoSurfaceHolder(surfaceView?.holder)
    }
    override fun clearVideoSurfaceView(surfaceView: SurfaceView?) {
        clearVideoSurfaceHolder(surfaceView?.holder)
    }
    override fun setVideoTextureView(textureView: TextureView?) {
        if (textureView != null) {
            setVideoSurface(Surface(textureView.surfaceTexture))
        } else {
            setVideoSurface(null)
        }
    }
    override fun clearVideoTextureView(textureView: TextureView?) {
        setVideoSurface(null)
    }
    override fun getCurrentPeriodIndex(): Int = 0
    override fun getNextMediaItemIndex(): Int = -1
    override fun getPreviousMediaItemIndex(): Int = -1
    override fun hasNextMediaItem(): Boolean = false
    override fun hasPreviousMediaItem(): Boolean = false
    override fun seekToNextMediaItem() {}
    override fun seekToPreviousMediaItem() {}
    override fun seekToNext() {}
    override fun seekToPrevious() {}
    override fun setPlaybackSpeed(speed: Float) {
        musicPlayer.setPlaybackSpeed(speed)
    }
    override fun setVolume(volume: Float) {
        musicPlayer.setVolume((volume * 100).toInt())
    }
    override fun getVolume(): Float = 1.0f
    override fun clearVideoSurface() {
        setVideoSurface(null)
    }
    override fun clearVideoSurface(surface: Surface?) {
        if (videoSurface === surface) {
            setVideoSurface(null)
        }
    }
    override fun getAvailableCommands(): Player.Commands = Player.Commands.EMPTY
    override fun isCommandAvailable(command: Int): Boolean = false
    override fun getBufferedPercentage(): Int = 0
    override fun getTotalBufferedDuration(): Long = 0
    override fun isCurrentMediaItemDynamic(): Boolean = false
    override fun isCurrentMediaItemLive(): Boolean = false
    override fun isCurrentMediaItemSeekable(): Boolean = true
    override fun isPlayingAd(): Boolean = false
    override fun getCurrentAdGroupIndex(): Int = -1
    override fun getCurrentAdIndexInAdGroup(): Int = -1
    override fun getContentDuration(): Long = getDuration()
    override fun getContentPosition(): Long = getCurrentPosition()
    override fun getContentBufferedPosition(): Long = getBufferedPosition()
    override fun setDeviceVolume(volume: Int) {}
    override fun setDeviceMuted(muted: Boolean) {}

    override fun seekToDefaultPosition() {
        seekTo(0, 0)
    }
    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        seekTo(mediaItemIndex, 0)
    }
    override fun seekTo(positionMs: Long) {
        seekTo(0, positionMs)
    }
    override fun getCurrentMediaItem(): MediaItem? = null
    override fun addMediaItem(mediaItem: MediaItem) {}
    override fun addMediaItem(index: Int, mediaItem: MediaItem) {}
    override fun addMediaItems(mediaItems: MutableList<MediaItem>) {}
    override fun addMediaItems(index: Int, mediaItems: MutableList<MediaItem>) {}
    override fun moveMediaItem(currentIndex: Int, newIndex: Int) {}
    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {}
    override fun removeMediaItem(index: Int) {}
    override fun removeMediaItems(fromIndex: Int, toIndex: Int) {}
    override fun clearMediaItems() {}
    override fun setMediaItem(mediaItem: MediaItem) {}
    override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) {}
    override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) {}
    override fun setMediaItems(mediaItems: MutableList<MediaItem>) {}
    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {}
    override fun setMediaItems(mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long) {}

    override fun replaceMediaItem(index: Int, mediaItem: MediaItem) {}
    override fun replaceMediaItems(fromIndex: Int, toIndex: Int, mediaItems: List<MediaItem>) {}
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
    override fun getCurrentWindowIndex(): Int = getCurrentMediaItemIndex()
    override fun getNextWindowIndex(): Int = getNextMediaItemIndex()
    override fun getPreviousWindowIndex(): Int = getPreviousMediaItemIndex()
    override fun isCurrentWindowDynamic(): Boolean = isCurrentMediaItemDynamic()
    override fun isCurrentWindowLive(): Boolean = isCurrentMediaItemLive()
    override fun getCurrentLiveOffset(): Long = 0L
    override fun isCurrentWindowSeekable(): Boolean = isCurrentMediaItemSeekable()
    override fun mute() { setVolume(0f) }
    override fun unmute() { setVolume(1f) }
    override fun getSurfaceSize(): androidx.media3.common.util.Size = androidx.media3.common.util.Size.UNKNOWN
    override fun increaseDeviceVolume() {}
    override fun increaseDeviceVolume(flags: Int) {}
    override fun decreaseDeviceVolume() {}
    override fun decreaseDeviceVolume(flags: Int) {}
    override fun setAudioAttributes(audioAttributes: AudioAttributes, handleAudioFocus: Boolean) {}
}
