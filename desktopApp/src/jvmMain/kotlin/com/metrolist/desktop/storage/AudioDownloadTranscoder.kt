package com.metrolist.desktop.storage

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ffmpeg.FFmpegLogCallback
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.bytedeco.ffmpeg.global.avutil.AV_LOG_WARNING
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FFmpegFrameRecorder
import java.io.File
import java.io.IOException

internal object AudioDownloadTranscoder {
    private const val AAC_BITRATE = 192_000

    suspend fun transcodeToM4a(
        source: File,
        destination: File,
        song: SongItem,
        onProgress: (Float) -> Unit = {},
    ) {
        val context = currentCoroutineContext()
        context.ensureActive()
        FFmpegLogCallback.set()
        FFmpegLogCallback.setLevel(AV_LOG_WARNING)
        val temp = File(destination.parentFile, ".${destination.name}.${System.nanoTime()}.tmp.m4a")
        val grabber = FFmpegFrameGrabber(source)
        var recorder: FFmpegFrameRecorder? = null
        var grabberStarted = false
        var recorderStarted = false
        try {
            grabber.start()
            grabberStarted = true
            val sampleRate = grabber.sampleRate.takeIf { it > 0 } ?: throw IOException("Audio sample rate is unavailable")
            val channels = grabber.audioChannels.takeIf { it > 0 } ?: throw IOException("Audio channel count is unavailable")
            val durationMicros = grabber.lengthInTime.takeIf { it > 0 }

            recorder =
                FFmpegFrameRecorder(temp, channels).apply {
                    format = "ipod"
                    audioCodecName = "aac"
                    audioBitrate = AAC_BITRATE
                    this.sampleRate = sampleRate
                    audioChannels = channels
                    setMetadata("title", song.title)
                    song.artists
                        .joinToString(", ") { it.name }
                        .takeIf(String::isNotBlank)
                        ?.let { setMetadata("artist", it) }
                    song.album
                        ?.name
                        ?.takeIf(String::isNotBlank)
                        ?.let { setMetadata("album", it) }
                    song.year?.let { setMetadata("date", it.toString()) }
                    song.genre?.takeIf(String::isNotBlank)?.let { setMetadata("genre", it) }
                    song.trackNumber?.let { track ->
                        val value = song.totalTrackCount?.let { "$track/$it" } ?: track.toString()
                        setMetadata("track", value)
                    }
                    val origin = "https://music.youtube.com/watch?v=${song.id}"
                    setMetadata("comment", origin)
                    setMetadata("purl", origin)
                }
            recorder.start()
            recorderStarted = true

            while (true) {
                context.ensureActive()
                val frame = grabber.grabSamples() ?: break
                recorder.record(frame)
                val progress = durationMicros?.let { (grabber.timestamp.toFloat() / it).coerceIn(0f, 1f) } ?: 0f
                onProgress(progress)
            }

            recorder.stop()
            recorderStarted = false
            context.ensureActive()
            check(DownloadManager.promoteTempFile(temp, destination, minimumBytes = 1024)) {
                "Failed to finalize M4A download"
            }
            onProgress(1f)
        } finally {
            if (recorderStarted) runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            if (grabberStarted) runCatching { grabber.stop() }
            runCatching { grabber.release() }
            temp.delete()
        }
    }
}
