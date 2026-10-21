package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.network.sharedOkHttpClient
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

/** Keeps a finite artwork clip for the lifetime of its player, without retaining it on the heap. */
internal class LoopingVideoInput(
    private val url: String,
    private val headers: Map<String, String>,
    private val maxBytes: Long = 32L * 1024 * 1024,
) : InputStream(),
    SeekableMediaInput {
    private val lock = Any()
    private var call: Call? = null
    private var file: File? = null
    private var reader: RandomAccessFile? = null
    private var closed = false

    override val mediaSize: Long?
        get() = synchronized(lock) { reader?.length() }
    override val mediaPosition: Long
        get() = synchronized(lock) { reader?.filePointer ?: 0L }
    override val bufferedBytePosition: Long
        get() = mediaSize ?: 0L

    fun prepare(): Boolean {
        val request =
            Request
                .Builder()
                .url(url)
                .apply { headers.forEach { (key, value) -> header(key, value) } }
                .build()
        val download = sharedOkHttpClient.newCall(request)
        download.timeout().timeout(15, TimeUnit.SECONDS)
        synchronized(lock) {
            if (closed) return false
            call = download
        }
        var temporary: File? = null
        try {
            download.execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body
                val contentType = body.contentType()?.toString().orEmpty()
                if (contentType.contains("mpegurl", ignoreCase = true) || body.contentLength() > maxBytes) return false
                temporary = File.createTempFile("metrolist-loop-", ".media")
                temporary!!.outputStream().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > maxBytes) return false
                            output.write(buffer, 0, count)
                        }
                        if (total == 0L) return false
                    }
                }
                synchronized(lock) {
                    if (closed) return false
                    reader = RandomAccessFile(temporary!!, "r")
                    file = temporary
                    temporary = null
                }
                return true
            }
        } catch (_: Exception) {
            return false
        } finally {
            synchronized(lock) { call = null }
            temporary?.delete()
        }
    }

    override fun read(): Int = synchronized(lock) { reader?.read() ?: -1 }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = synchronized(lock) { reader?.read(buffer, offset, length) ?: -1 }

    override fun readAtMediaPosition(
        position: Long,
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int =
        synchronized(lock) {
            val input = reader ?: return -1
            input.seek(position)
            input.read(buffer, offset, length)
        }

    override fun seekToMediaPosition(position: Long): Long =
        synchronized(lock) {
            val input = checkNotNull(reader)
            input.seek(position.coerceIn(0L, input.length()))
            input.filePointer
        }

    override fun updatePlaybackPosition(positionMs: Long) = Unit

    override fun close() {
        synchronized(lock) {
            closed = true
            call?.cancel()
            reader?.close()
            reader = null
            file?.delete()
            file = null
        }
    }
}
