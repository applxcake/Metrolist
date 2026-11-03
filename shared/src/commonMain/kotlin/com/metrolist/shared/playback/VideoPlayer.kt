package com.metrolist.shared.playback

data class VideoPlayerStats(
    val videoId: String = "",
    val cpn: String = "",
    val videoCodec: String = "",
    val audioCodec: String = "",
    val containerFormat: String = "",
    val videoResolution: String = "",
    val optimalResolution: String = "",
    val viewportResolution: String = "",
    val fps: Double = 0.0,
    val targetFps: Double = 0.0,
    val videoBitrateKbps: Long = 0L,
    val audioBitrateKbps: Long = 0L,
    val audioSampleRate: Int = 0,
    val audioChannels: Int = 0,
    val pixelFormat: String = "",
    val colorSpace: String = "",
    val colorConversion: String = "",
    val decodedFrames: Long = 0L,
    val renderedFrames: Long = 0L,
    val droppedFrames: Long = 0L,
    val videoPtsMs: Long = 0L,
    val audioClockMs: Long = 0L,
    val avSyncOffsetMs: Long = 0L,
    val renderDurationMs: Double = 0.0,
    val streamSource: String = "",
    val mediaSizeBytes: Long = 0L,
    val streamPositionBytes: Long = 0L,
    val bufferHealthMs: Long = 0L,
    val volume: Float = 1.0f,
    val isPaused: Boolean = false,
    val isResolving: Boolean = false,
    val counterpartSource: String = "",
)

expect class VideoFrame

/**
 * A native video player that handles high-quality video decoding and rendering.
 * Synchronizes frames to a master clock provided by [positionProvider].
 */
expect class VideoPlayer(
    onFrame: (VideoFrame) -> Unit,
    onEnded: () -> Unit = {},
    onSeekLanded: ((Long) -> Unit)? = null,
    onVideoSizeChanged: (width: Int, height: Int) -> Unit = { _, _ -> },
    onRenderedFirstFrame: () -> Unit = {},
    /** Restarts the loaded media from the beginning when it reaches the end. */
    looping: Boolean = false,
) {
    /** True if the loaded resource contains its own audio track. */
    val hasOwnAudio: Boolean

    /** Optional provider for the master audio stream's broadcast PTS in milliseconds (for live streams). */
    var audioPtsProvider: (() -> Long?)?

    /** Returns comprehensive real-time playback and decoding statistics. */
    fun getStats(): VideoPlayerStats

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
