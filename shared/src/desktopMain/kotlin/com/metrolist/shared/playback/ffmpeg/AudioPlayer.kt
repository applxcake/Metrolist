package com.metrolist.shared.playback.ffmpeg

internal fun playDecodedFrames(
    isRunning: () -> Boolean,
    readFrame: () -> ByteArray?,
    writeFrame: (ByteArray) -> Unit,
): Boolean {
    while (isRunning()) {
        val data = readFrame() ?: return isRunning()
        writeFrame(data)
    }
    return false
}

class AudioPlayer(
    private val onPlaybackCompleted: () -> Unit = {},
) {
    private var decoder: AudioDecoder? = null
    private var renderer: AudioRenderer? = null
    private var thread: Thread? = null

    @Volatile
    private var isRunning = false

    private var currentVolume = 1.0f

    fun loadFile(path: String) {
        close()
        try {
            val d = AudioDecoder(path)
            val r = AudioRenderer(d.audioFormat)
            r.setVolume(currentVolume)
            decoder = d
            renderer = r
            play()
        } catch (e: Exception) {
            e.printStackTrace()
            isRunning = false
        }
    }

    fun play() {
        if (thread?.isAlive == true) return

        val d = decoder ?: return
        val r = renderer ?: return

        isRunning = true

        thread = Thread {
            var reachedEnd = false
            try {
                reachedEnd = playDecodedFrames({ isRunning }, d::readPCMFrame, r::writePcmData)
            } catch (_: InterruptedException) {
                // Stopped
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                r.close()
                isRunning = false
                if (reachedEnd) onPlaybackCompleted()
            }
        }.apply {
            priority = Thread.MAX_PRIORITY
            name = "AudioPlayer-Thread"
            start()
        }
    }

    fun pause() {
        decoder?.pause()
        renderer?.pause()
    }

    fun resume() {
        decoder?.resume()
        renderer?.resume()
    }

    fun seekTo(position: Long) {
        if (position <= getDuration()) {
            val wasRunning = isRunning
            pause()
            try {
                decoder?.seekTo(position)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (wasRunning) resume()
            }
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume
        renderer?.setVolume(volume)
    }

    fun getVolume(): Float = renderer?.getVolume() ?: 1.0f

    fun getDuration(): Long = decoder?.duration ?: 0L

    fun getCurrentPosition(): Long = decoder?.getCurrentPosition() ?: 0L

    fun isPlaying(): Boolean = renderer?.isPlaying() ?: false

    fun close() {
        isRunning = false
        thread?.interrupt()
        try {
            thread?.join(500)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }

        renderer?.close()
        decoder?.close()

        renderer = null
        decoder = null
        thread = null
    }
}
