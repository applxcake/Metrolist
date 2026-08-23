/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.core.net.toUri
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.network.AndroidNetworkInspector
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

class AudioCacheManager(
    private val context: Context,
    private val database: MusicDatabase,
    private val scope: CoroutineScope,
) {
    private val client =
        OkHttpClient
            .Builder()
            .apply { AndroidNetworkInspector.configure(this) }
            .build()
    private val activeDownloads = mutableSetOf<String>()

    suspend fun getCachedPlaybackResource(songId: String): PlaybackResource? =
        withContext(Dispatchers.IO) {
            val entry = database.dao().cachedAudio(songId) ?: return@withContext null
            val file = File(entry.filePath)
            if (!file.exists() || file.length() < MIN_AUDIO_BYTES) {
                database.dao().deleteCachedAudio(songId)
                if (entry.kind == KIND_DOWNLOAD) {
                    database.dao().updateDownloadedInfo(songId, false, null)
                } else {
                    database.dao().updateCachedInfo(songId, false)
                }
                return@withContext null
            }

            database.dao().updateCachedAudioLastAccessed(songId, System.currentTimeMillis())
            PlaybackResource(
                videoId = songId,
                url = file.toUri().toString(),
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
                contentLengthBytes = file.length(),
                clientName = "local",
                profileId = "cached-audio",
                requireBoundedRange = false,
            )
        }

    fun cacheInBackground(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (!Settings.shared.songCacheEnabled || Settings.shared.maxSongCacheSize == 0) return
        if (resource.url.startsWith("file:")) return
        val mvId = resource.musicVideoId
        val targetSong =
            if (mvId != null && mvId != song.id) {
                song.copy(id = mvId)
            } else {
                song
            }
        synchronized(activeDownloads) {
            if (!activeDownloads.add(targetSong.id)) return
        }

        scope.launch(Dispatchers.IO) {
            try {
                storeAudioFile(targetSong, resource, KIND_CACHE)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "audio cache failed songId=%s", targetSong.id)
            } finally {
                synchronized(activeDownloads) {
                    activeDownloads.remove(targetSong.id)
                }
            }
        }
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) { database.dao().cachedAudioSize(KIND_CACHE) }

    suspend fun getDownloadSizeBytes(): Long = withContext(Dispatchers.IO) { database.dao().cachedAudioSize(KIND_DOWNLOAD) }

    suspend fun clearCache() =
        withContext(Dispatchers.IO) {
            database.dao().cachedAudioByLastAccessed(KIND_CACHE).forEach { entry ->
                File(entry.filePath).delete()
                database.dao().updateCachedInfo(entry.songId, false)
            }
            database.dao().clearCachedAudio(KIND_CACHE)
        }

    suspend fun clearDownloads() =
        withContext(Dispatchers.IO) {
            database.dao().cachedAudioByLastAccessed(KIND_DOWNLOAD).forEach { entry ->
                File(entry.filePath).delete()
                database.dao().updateDownloadedInfo(entry.songId, false, null)
            }
            database.dao().clearCachedAudio(KIND_DOWNLOAD)
        }

    suspend fun removeDownload(songId: String): Boolean =
        withContext(Dispatchers.IO) {
            val entry = database.dao().cachedAudio(songId)?.takeIf { it.kind == KIND_DOWNLOAD } ?: return@withContext false
            File(entry.filePath).delete()
            database.dao().deleteCachedAudio(songId)
            database.dao().updateDownloadedInfo(songId, false, null)
            true
        }

    suspend fun removeCache(songId: String): Boolean =
        withContext(Dispatchers.IO) {
            val entry = database.dao().cachedAudio(songId)?.takeIf { it.kind == KIND_CACHE } ?: return@withContext false
            File(entry.filePath).delete()
            database.dao().deleteCachedAudio(songId)
            database.dao().updateCachedInfo(songId, false)
            true
        }

    suspend fun reconcileStorage() =
        withContext(Dispatchers.IO) {
            listOf(KIND_CACHE, KIND_DOWNLOAD).forEach { kind ->
                database.dao().cachedAudioByLastAccessed(kind).forEach { entry ->
                    val file = File(entry.filePath)
                    if (!file.exists() || file.length() < MIN_AUDIO_BYTES) {
                        database.dao().deleteCachedAudio(entry.songId)
                        if (kind == KIND_DOWNLOAD) {
                            database.dao().updateDownloadedInfo(entry.songId, false, null)
                        } else {
                            database.dao().updateCachedInfo(entry.songId, false)
                        }
                    }
                }
            }
        }

    fun cacheDirectory(): File = audioDirectory(KIND_CACHE)

    fun downloadDirectory(): File = audioDirectory(KIND_DOWNLOAD)

    fun cacheDirectoryLabel(): String = cacheDirectory().absolutePath

    fun downloadDirectoryLabel(): String = downloadDirectory().absolutePath

    suspend fun downloadSong(
        song: SongItem,
        resource: PlaybackResource,
        control: AudioDownloadControl? = null,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        storeAudioFile(song, resource, KIND_DOWNLOAD, control, onProgress)
    }

    private suspend fun storeAudioFile(
        song: SongItem,
        resource: PlaybackResource,
        kind: String,
        control: AudioDownloadControl? = null,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
    ) {
        val existing = database.dao().cachedAudio(song.id)
        if (existing?.kind == kind && File(existing.filePath).exists()) return
        if (kind == KIND_CACHE && existing?.kind == KIND_DOWNLOAD && File(existing.filePath).exists()) return

        val cacheDir = audioDirectory(kind)
        val safeId = song.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val tempFile = File(cacheDir, "$safeId.tmp")

        try {
            val mimeType =
                if (kind == KIND_DOWNLOAD || resource.useRangeChunks) {
                    downloadWithRanges(resource, tempFile, control, onProgress)
                } else {
                    null
                } ?: downloadSingleStream(resource, tempFile, control, onProgress)

            if (tempFile.length() < MIN_AUDIO_BYTES) {
                tempFile.delete()
                error("Downloaded audio is too small")
            }

            val finalFile = File(cacheDir, "$safeId${extensionForMimeType(mimeType)}")
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            existing?.filePath?.let { oldPath ->
                if (oldPath != finalFile.absolutePath) File(oldPath).delete()
            }

            val now = System.currentTimeMillis()
            if (database.dao().getSongById(song.id) == null) {
                database.dao().upsert(
                    SongEntity(
                        id = song.id,
                        title = song.title,
                        duration = song.duration?.toInt() ?: -1,
                        thumbnailUrl = song.thumbnail,
                        albumId = song.album?.id,
                        albumName = song.album?.name,
                        isCached = true,
                    ),
                )
            }
            database.dao().upsert(
                CachedAudioEntity(
                    songId = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown" },
                    album = song.album?.name,
                    thumbnailUrl = song.thumbnail,
                    filePath = finalFile.absolutePath,
                    mimeType = mimeType,
                    fileSize = finalFile.length(),
                    cachedAt = now,
                    lastAccessedAt = now,
                    cacheLocation = audioLocation(kind),
                    kind = kind,
                ),
            )
            if (kind == KIND_DOWNLOAD) {
                database.dao().updateDownloadedInfo(song.id, true, Clock.System.now().toLocalDateTime(TimeZone.UTC))
                database.dao().updateCachedInfo(song.id, false)
            } else {
                database.dao().updateCachedInfo(song.id, true)
                evictIfNeeded()
            }
            scanIfShared(finalFile, mimeType, kind)
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    private fun buildRequest(
        resource: PlaybackResource,
        range: String? = null,
    ): Request {
        val builder = Request.Builder().url(resource.url)
        resource.headers.forEach { (name, value) -> builder.header(name, value) }
        if (range != null) builder.header("Range", range)
        return builder.build()
    }

    private suspend fun downloadSingleStream(
        resource: PlaybackResource,
        tempFile: File,
        control: AudioDownloadControl?,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): String {
        val contentLength = resource.contentLengthBytes
        val boundedRange =
            if (resource.requireBoundedRange && contentLength != null && contentLength > 0L) {
                "bytes=0-${contentLength - 1}"
            } else {
                null
            }
        contentLength?.let { validateDownloadSize(tempFile, it) }
        client.newCall(buildRequest(resource, boundedRange)).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body
            val totalBytes = contentLength ?: body.contentLength().takeIf { it > 0L }
            totalBytes?.let { validateDownloadSize(tempFile, it) }
            tempFile.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    var downloadedBytes = 0L
                    var lastProgressBytes = 0L
                    while (true) {
                        control?.awaitIfPaused()
                        if (control?.isCancelled == true) error("Download cancelled")
                        val read = input.read(buffer)
                        if (read == -1) break
                        check(downloadedBytes + read <= (contentLength ?: MAX_AUDIO_BYTES)) {
                            "Audio download exceeded the expected size"
                        }
                        check(tempFile.parentFile?.usableSpace ?: 0L > read + MIN_FREE_SPACE_BYTES) {
                            "Insufficient space for audio download"
                        }
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (downloadedBytes - lastProgressBytes >= PROGRESS_STEP_BYTES) {
                            lastProgressBytes = downloadedBytes
                            onProgress(downloadedBytes, totalBytes)
                        }
                    }
                    onProgress(downloadedBytes, totalBytes)
                }
            }
            return body.contentType()?.toString()?.substringBefore(';') ?: "application/octet-stream"
        }
    }

    private suspend fun downloadWithRanges(
        resource: PlaybackResource,
        tempFile: File,
        control: AudioDownloadControl?,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): String? {
        val probe = probeRange(resource)
        val totalBytes = resource.contentLengthBytes ?: probe?.totalBytes ?: return null
        if (totalBytes <= 0L) return null
        validateDownloadSize(tempFile, totalBytes)

        val chunkSize =
            if (resource.useRangeChunks) {
                resource.rangeChunkSizeBytes.coerceAtLeast(1L)
            } else {
                resource.rangeChunkSizeBytes.coerceAtLeast(MIN_RANGE_CHUNK_BYTES)
            }
        val chunkCount = (totalBytes + chunkSize - 1) / chunkSize
        if (chunkCount <= 1) return null

        Timber.tag(TAG).d("range download start videoId=%s bytes=%d chunks=%d", resource.videoId, totalBytes, chunkCount)
        withContext(Dispatchers.IO) {
            RandomAccessFile(tempFile, "rw").use { it.setLength(totalBytes) }
        }
        val downloadedBytes = AtomicLong(0L)
        val mimeType = arrayOf(probe?.mimeType)

        coroutineScope {
            var batchStart = 0L
            while (batchStart < totalBytes) {
                val batch =
                    buildList {
                        repeat(PARALLEL_RANGE_DOWNLOADS) { offset ->
                            val start = batchStart + offset * chunkSize
                            if (start < totalBytes) add(start to minOf(start + chunkSize - 1, totalBytes - 1))
                        }
                    }
                batch
                    .map { (start, end) ->
                        async(Dispatchers.IO) {
                            downloadRangeChunk(
                                resource = resource,
                                tempFile = tempFile,
                                start = start,
                                end = end,
                                totalBytes = totalBytes,
                                downloadedBytes = downloadedBytes,
                                control = control,
                                onProgress = onProgress,
                            )?.let { chunkMimeType ->
                                if (mimeType[0] == null) mimeType[0] = chunkMimeType
                            }
                        }
                    }.awaitAll()
                batchStart += PARALLEL_RANGE_DOWNLOADS * chunkSize
            }
        }
        onProgress(totalBytes, totalBytes)
        return mimeType[0]
    }

    private fun probeRange(resource: PlaybackResource): RangeProbe? =
        try {
            client.newCall(buildRequest(resource, "bytes=0-0")).execute().use { response ->
                if (response.code != 206) return null
                val contentRange = response.header("Content-Range") ?: return null
                val totalBytes = contentRange.substringAfter('/').toLongOrNull() ?: return null
                RangeProbe(
                    totalBytes = totalBytes,
                    mimeType =
                        response.body
                            .contentType()
                            ?.toString()
                            ?.substringBefore(';'),
                )
            }
        } catch (e: Exception) {
            Timber.tag(TAG).d(e, "range probe failed videoId=%s", resource.videoId)
            null
        }

    private suspend fun downloadRangeChunk(
        resource: PlaybackResource,
        tempFile: File,
        start: Long,
        end: Long,
        totalBytes: Long,
        downloadedBytes: AtomicLong,
        control: AudioDownloadControl?,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): String? {
        client.newCall(buildRequest(resource, "bytes=$start-$end")).execute().use { response ->
            if (response.code != 206) error("HTTP ${response.code}")
            val body = response.body
            val expectedBytes = end - start + 1
            val contentRange = response.header("Content-Range") ?: error("Missing Content-Range")
            val rangeMatch = CONTENT_RANGE.matchEntire(contentRange) ?: error("Invalid Content-Range")
            check(rangeMatch.groupValues[1].toLong() == start)
            check(rangeMatch.groupValues[2].toLong() == end)
            check(rangeMatch.groupValues[3].toLong() == totalBytes)
            check(body.contentLength().let { it < 0L || it <= expectedBytes }) { "Range response exceeded requested size" }
            RandomAccessFile(tempFile, "rw").use { output ->
                output.seek(start)
                body.byteStream().use { input ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    var lastProgressBytes = downloadedBytes.get()
                    var chunkBytes = 0L
                    while (true) {
                        control?.awaitIfPaused()
                        if (control?.isCancelled == true) error("Download cancelled")
                        val read = input.read(buffer)
                        if (read == -1) break
                        check(chunkBytes + read <= expectedBytes) { "Range response exceeded requested size" }
                        check(tempFile.parentFile?.usableSpace ?: 0L > read + MIN_FREE_SPACE_BYTES) {
                            "Insufficient space for audio download"
                        }
                        output.write(buffer, 0, read)
                        chunkBytes += read
                        val currentBytes = downloadedBytes.addAndGet(read.toLong())
                        if (currentBytes - lastProgressBytes >= PROGRESS_STEP_BYTES) {
                            lastProgressBytes = currentBytes
                            onProgress(currentBytes.coerceAtMost(totalBytes), totalBytes)
                        }
                    }
                    check(chunkBytes == expectedBytes) { "Incomplete range response" }
                }
            }
            return body.contentType()?.toString()?.substringBefore(';')
        }
    }

    private data class RangeProbe(
        val totalBytes: Long,
        val mimeType: String?,
    )

    private fun validateDownloadSize(
        file: File,
        bytes: Long,
    ) {
        check(bytes in 1..MAX_AUDIO_BYTES) { "Invalid audio download size" }
        check(file.parentFile?.usableSpace ?: 0L > bytes + MIN_FREE_SPACE_BYTES) {
            "Insufficient space for audio download"
        }
    }

    private suspend fun evictIfNeeded() {
        val maxMb = Settings.shared.maxSongCacheSize
        if (maxMb <= 0) return

        val maxBytes = maxMb * 1024L * 1024L
        var currentSize = database.dao().cachedAudioSize(KIND_CACHE)
        if (currentSize <= maxBytes) return

        database.dao().cachedAudioByLastAccessed(KIND_CACHE).forEach { entry ->
            if (currentSize <= maxBytes) return
            val file = File(entry.filePath)
            if (file.exists()) currentSize -= file.length()
            file.delete()
            database.dao().deleteCachedAudio(entry.songId)
            database.dao().updateCachedInfo(entry.songId, false)
        }
    }

    private fun internalDirectory(kind: String): File = File(context.filesDir, if (kind == KIND_DOWNLOAD) "downloads" else "audio_cache")

    @Suppress("DEPRECATION")
    private fun sharedMediaDirectory(kind: String): File {
        val base = context.externalMediaDirs.firstOrNull { it != null } ?: context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        return File(base ?: internalDirectory(kind), if (kind == KIND_DOWNLOAD) "Metrolist/Downloads" else "Metrolist/Cache")
    }

    private fun audioLocation(kind: String): String =
        when (kind) {
            KIND_DOWNLOAD -> "DOWNLOAD_${Settings.shared.downloadLocation}"
            else -> Settings.shared.audioCacheLocation
        }

    private fun audioDirectory(kind: String): File =
        when (kind) {
            KIND_DOWNLOAD -> {
                when (Settings.shared.downloadLocation) {
                    LOCATION_SHARED_MEDIA -> sharedMediaDirectory(kind)
                    else -> internalDirectory(kind)
                }
            }

            else -> {
                when (Settings.shared.audioCacheLocation) {
                    LOCATION_SHARED_MEDIA -> sharedMediaDirectory(kind)
                    else -> internalDirectory(kind)
                }
            }
        }.also { it.mkdirs() }

    private fun isShared(kind: String): Boolean =
        when (kind) {
            KIND_DOWNLOAD -> Settings.shared.downloadLocation == LOCATION_SHARED_MEDIA
            else -> Settings.shared.audioCacheLocation == LOCATION_SHARED_MEDIA
        }

    private fun scanIfShared(
        file: File,
        mimeType: String?,
        kind: String,
    ) {
        if (!isShared(kind)) return
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
    }

    private fun extensionForMimeType(mimeType: String?): String =
        when (mimeType?.lowercase()) {
            "audio/webm" -> ".webm"
            "audio/mpeg", "audio/mp3" -> ".mp3"
            "audio/mp4", "audio/x-m4a", "audio/aac", "audio/mp4a-latm" -> ".m4a"
            "audio/ogg", "audio/opus" -> ".ogg"
            "audio/flac" -> ".flac"
            else -> ".audio"
        }

    companion object {
        const val LOCATION_INTERNAL = "INTERNAL"
        const val LOCATION_SHARED_MEDIA = "SHARED_MEDIA"
        private const val DOWNLOAD_BUFFER_BYTES = 64 * 1024
        private const val MIN_RANGE_CHUNK_BYTES = 1024 * 1024L
        private const val PARALLEL_RANGE_DOWNLOADS = 4
        private const val PROGRESS_STEP_BYTES = 256 * 1024L
        private const val MIN_AUDIO_BYTES = 1024L
        private const val MAX_AUDIO_BYTES = 512L * 1024 * 1024
        private const val MIN_FREE_SPACE_BYTES = 16L * 1024 * 1024
        private val CONTENT_RANGE = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")
        private const val TAG = "AudioCacheManager"
    }
}

class AudioDownloadControl {
    @Volatile
    var isPaused: Boolean = false
        private set

    @Volatile
    var isCancelled: Boolean = false
        private set

    fun pause() {
        isPaused = true
    }

    fun resume() {
        isPaused = false
    }

    fun cancel() {
        isCancelled = true
        isPaused = false
    }

    suspend fun awaitIfPaused() {
        while (isPaused && !isCancelled) {
            delay(250.milliseconds)
        }
    }
}
