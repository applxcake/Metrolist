package com.metrolist.shared.playback

import androidx.compose.ui.graphics.ImageBitmap

/**
 * A native video player that handles high-quality video decoding and rendering.
 * Synchronizes frames to a master clock provided by [positionProvider].
 */
expect class VideoPlayer(
    onFrame: (ImageBitmap) -> Unit,
    onEnded: () -> Unit = {},
    onSeekLanded: ((Long) -> Unit)? = null,
    onVideoSizeChanged: (width: Int, height: Int) -> Unit = { _, _ -> },
    onRenderedFirstFrame: () -> Unit = {},
) {
    /** True if the loaded resource contains its own audio track. */
    val hasOwnAudio: Boolean

    /**
     * Loads a video stream.
     * @param url The video stream URL.
     * @param headers HTTP headers for the request.
     * @param positionProvider A function that returns the current master clock time in ms.
     * @return True if the video was successfully loaded and prepared.
     */
    fun load(
        url: String,
        headers: Map<String, String> = emptyMap(),
        positionProvider: () -> Long,
    ): Boolean

    fun load(
        source: SeekableMediaSource,
        positionProvider: () -> Long,
    ): Boolean

    /**
     * Starts decoding and rendering.
     * @param startPaused If true, the player will start in a paused state after the first frame is ready.
     */
    fun play(startPaused: Boolean = false)

    /** Pauses decoding and rendering. */
    fun pause()

    /** Resumes decoding and rendering. */
    fun resume()

    /** Seeks to a specific position in milliseconds. */
    fun seekTo(positionMs: Long)

    /** Sets the audio volume if [hasOwnAudio] is true. */
    fun setVolume(volume: Float)

    /** Sets a native surface for rendering (e.g., android.view.Surface on Android). */
    fun setSurface(surface: Any?)

    /** Releases all resources. */
    fun close()
}
