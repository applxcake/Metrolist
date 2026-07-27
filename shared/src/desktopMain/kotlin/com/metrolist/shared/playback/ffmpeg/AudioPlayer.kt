package com.metrolist.shared.playback.ffmpeg

class AudioPlayer {
    private var decoder: AudioDecoder? = null
    private var renderer: AudioRenderer? = null
    private var thread: Thread? = null

    @Volatile
    private var isRunning = false

    fun loadFile(path: String, isUrl: Boolean = false) {
        close()
        try {
            val d = AudioDecoder(path, isUrl)
            val r = AudioRenderer(d.audioFormat)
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
            try {
                while (isRunning) {
                    val data = d.readPCMFrame() ?: break
                    r.writePcmData(data)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } catch (e: InterruptedException) {
                // Stopped
            } finally {
                r.close()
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
            decoder?.seekTo(position)
            if (wasRunning) resume()
        }
    }

    fun setVolume(volume: Float) {
        renderer?.setVolume(volume)
    }

    fun getVolume(): Float = renderer?.getVolume() ?: 1.0f

    fun getDuration(): Long = decoder?.duration ?: 0L

    fun getCurrentPosition(): Long = decoder?.getCurrentPosition() ?: 0L

    fun isPlaying(): Boolean = renderer?.isPlaying() ?: false

    fun isRunning(): Boolean = isRunning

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
