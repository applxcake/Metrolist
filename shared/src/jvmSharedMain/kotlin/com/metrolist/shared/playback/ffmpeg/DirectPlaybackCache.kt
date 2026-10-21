package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

/** Temporary, exact-resource captures. Only validated HTTP ranges may be recorded. */
object DirectPlaybackCache {
    private data class Key(
        val url: String,
        val headers: Map<String, String>,
        val size: Long,
    )

    private val captures = LinkedHashMap<Key, Capture>()
    private val initializedDirectories = mutableSetOf<File>()

    private fun prepareDirectory(directory: File) =
        synchronized(initializedDirectories) {
            if (initializedDirectories.add(directory)) {
                directory.mkdirs()
                directory.listFiles()?.filter { it.name.startsWith("playback-") && it.extension == "part" }?.forEach { it.delete() }
            }
        }

    @Synchronized
    fun begin(
        resource: PlaybackResource,
        directory: File,
        budgetBytes: Long,
    ): Capture? {
        val size = resource.contentLengthBytes ?: return null
        if (!resource.isDirectFile || !resource.url.startsWith("https://") ||
            size !in 1024..minOf(budgetBytes, 512L * 1024 * 1024)
        ) {
            return null
        }
        val key = Key(resource.url, resource.headers, size)
        captures[key]?.let { if (it.isReusable()) return null else captures.remove(key) }
        // Bound both abandoned captures and disk reservations, including paused sources.
        while (captures.isNotEmpty() && (captures.size >= 4 || captures.values.sumOf { it.size } + size > budgetBytes)) {
            val oldest = captures.keys.first()
            captures.remove(oldest)?.discard()
        }
        return Capture(directory, size).also { captures[key] = it }
    }

    @Synchronized
    fun clear() {
        captures.values.forEach { it.discard() }
        captures.clear()
    }

    suspend fun awaitCompletion(resource: PlaybackResource) {
        find(resource)?.finished?.await()
    }

    suspend fun copyComplete(
        resource: PlaybackResource,
        destination: File,
    ): Boolean =
        withContext(Dispatchers.IO) {
            find(resource)?.copyTo(destination) == true
        }

    @Synchronized
    private fun find(resource: PlaybackResource): Capture? =
        resource.contentLengthBytes?.let { captures[Key(resource.url, resource.headers, it)] }

    class Capture internal constructor(
        private val directory: File,
        internal val size: Long,
    ) {
        internal val finished = CompletableDeferred<Unit>()
        private val ranges = mutableListOf<LongRange>()
        private var file: File? = null
        private var output: RandomAccessFile? = null
        private var stopped = false
        private var complete = false
        private var spaceRemaining = 0L

        @Synchronized
        internal fun isReusable(): Boolean = !stopped || complete

        @Synchronized
        fun record(
            start: Long,
            bytes: ByteArray,
            totalSize: Long,
        ) {
            if (stopped) return
            if (totalSize != size || start < 0 || bytes.size > size - start) {
                discard()
                return
            }
            try {
                if (output == null) {
                    prepareDirectory(directory)
                    file = File.createTempFile("playback-", ".part", directory)
                    output = RandomAccessFile(file, "rw")
                }
                if (spaceRemaining < bytes.size) {
                    spaceRemaining = minOf(8L * 1024 * 1024, directory.usableSpace - 1024 * 1024)
                }
                check(spaceRemaining >= bytes.size)
                output!!.seek(start)
                output!!.write(bytes)
                spaceRemaining -= bytes.size
                var first = start
                var last = start + bytes.size - 1
                val iterator = ranges.iterator()
                while (iterator.hasNext()) {
                    val range = iterator.next()
                    if (range.first <= last + 1 && range.last + 1 >= first) {
                        first = minOf(first, range.first)
                        last = maxOf(last, range.last)
                        iterator.remove()
                    }
                }
                ranges.add(first..last)
                ranges.sortBy { it.first }
                if (ranges.size == 1 && ranges[0] == 0L until size && output!!.length() == size) {
                    complete = true
                    stopped = true
                    output!!.close()
                    output = null
                    finished.complete(Unit)
                }
            } catch (_: Exception) {
                discard()
            }
        }

        @Synchronized
        fun close() {
            if (!complete) discard()
        }

        @Synchronized
        internal fun copyTo(destination: File): Boolean {
            if (!complete || file?.length() != size) return false
            return try {
                if (!file!!.renameTo(destination)) file!!.copyTo(destination, overwrite = true)
                discard()
                true
            } catch (_: Exception) {
                destination.delete()
                false
            }
        }

        @Synchronized
        internal fun discard() {
            stopped = true
            complete = false
            runCatching { output?.close() }
            output = null
            file?.delete()
            file = null
            finished.complete(Unit)
        }
    }
}
