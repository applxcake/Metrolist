package com.metrolist.shared.playback.ffmpeg

expect class AudioRenderer(
    sampleRate: Int,
    channelCount: Int,
) {
    fun writePcmData(data: ByteArray?)

    fun pause()

    fun resume()

    fun flush()

    fun drain(shouldContinue: () -> Boolean): Boolean

    fun setPlaybackSpeed(speed: Float)

    fun setVolume(volume: Float)

    fun getVolume(): Float

    fun getAudioSessionId(): Int

    fun isPlaying(): Boolean

    fun setPreferredDevice(device: Any?)

    fun close()

    /**
     * Milliseconds of audio actually played through the line since [mediaMs] was anchored.
     */
    fun getPlayedPositionMs(): Long

    fun resetPosition(mediaMs: Long)
}
