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
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class AudioCacheManager(
    private val context: Context,
    private val database: MusicDatabase,
    private val scope: CoroutineScope,
) {
    private val client = OkHttpClient()
    private val activeDownloads = mutableSetOf<String>()

    suspend fun getCachedPlaybackResource(songId: String): PlaybackResource? =
        withContext(Dispatchers.IO) {
            val entry = database.dao().cachedAudio(songId) ?: return@withContext null
            val file = File(entry.filePath)
            if (!file.exists() || file.length() < MIN_AUDIO_BYTES) {
                database.dao().deleteCachedAudio(songId)
                database.dao().updateCachedInfo(songId, false)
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
        synchronized(activeDownloads) {
            if (!activeDownloads.add(song.id)) return
        }

        scope.launch(Dispatchers.IO) {
            try {
                storeAudioFile(song, resource, KIND_CACHE)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "audio cache failed songId=%s", song.id)
            } finally {
                synchronized(activeDownloads) {
                    activeDownloads.remove(song.id)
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

    fun cacheDirectory(): File = audioDirectory(KIND_CACHE)

    fun downloadDirectory(): File = audioDirectory(KIND_DOWNLOAD)

    fun cacheDirectoryLabel(): String = cacheDirectory().absolutePath

    fun downloadDirectoryLabel(): String = downloadDirectory().absolutePath

    suspend fun downloadSong(
        song: SongItem,
        resource: PlaybackResource,
    ) = withContext(Dispatchers.IO) {
        storeAudioFile(song, resource, KIND_DOWNLOAD)
    }

    private suspend fun storeAudioFile(
        song: SongItem,
        resource: PlaybackResource,
        kind: String,
    ) {
        val existing = database.dao().cachedAudio(song.id)
        if (existing?.kind == kind && File(existing.filePath).exists()) return
        if (kind == KIND_CACHE && existing?.kind == KIND_DOWNLOAD && File(existing.filePath).exists()) return

        val cacheDir = audioDirectory(kind)
        val safeId = song.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val tempFile = File(cacheDir, "$safeId.tmp")

        val requestBuilder = Request.Builder().url(resource.url)
        resource.headers.forEach { (name, value) -> requestBuilder.header(name, value) }
        val contentLength = resource.contentLengthBytes
        if (resource.requireBoundedRange && contentLength != null && contentLength > 0L) {
            requestBuilder.header("Range", "bytes=0-${contentLength - 1}")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body
            tempFile.outputStream().use { output ->
                body.byteStream().use { input -> input.copyTo(output) }
            }

            if (tempFile.length() < MIN_AUDIO_BYTES) {
                tempFile.delete()
                error("Downloaded audio is too small")
            }

            val mimeType = body.contentType()?.toString()?.substringBefore(';')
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

    private fun internalDirectory(kind: String): File =
        File(context.filesDir, if (kind == KIND_DOWNLOAD) "downloads" else "audio_cache")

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
            KIND_DOWNLOAD ->
                when (Settings.shared.downloadLocation) {
                    LOCATION_SHARED_MEDIA -> sharedMediaDirectory(kind)
                    else -> internalDirectory(kind)
                }

            else ->
                when (Settings.shared.audioCacheLocation) {
                    LOCATION_SHARED_MEDIA -> sharedMediaDirectory(kind)
                    else -> internalDirectory(kind)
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
        private const val MIN_AUDIO_BYTES = 1024L
        private const val TAG = "AudioCacheManager"
    }
}
