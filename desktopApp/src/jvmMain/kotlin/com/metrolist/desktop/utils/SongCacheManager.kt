/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import com.metrolist.shared.utils.XdgUtils

@Serializable
data class CachedSongEntry(
    val songId: String,
    val title: String,
    val artist: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val fileSize: Long,
    val cachedAt: Long,
) {
    fun toSongItem(): SongItem =
        SongItem(
            id = songId,
            title = title,
            artists =
                listOf(
                    com.metrolist.shared.model
                        .ArtistTiny(id = null, name = artist),
                ),
            thumbnail =
                thumbnailPath?.let {
                    java.io
                        .File(it)
                        .toURI()
                        .toString()
                },
            duration = null,
            album = null,
        )
}

enum class CacheStatus { IDLE, FETCHING_URL, DOWNLOADING, DONE, ERROR }

object SongCacheManager {
    private val client =
        HttpClient(CIO) {
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
            expectSuccess = false
        }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _cachedSongIds = MutableStateFlow<Set<String>>(emptySet())
    val cachedSongIds: StateFlow<Set<String>> = _cachedSongIds.asStateFlow()

    private val _cacheStatus = MutableStateFlow(CacheStatus.IDLE)
    val cacheStatus: StateFlow<CacheStatus> = _cacheStatus.asStateFlow()

    private val _cacheStatusMessage = MutableStateFlow("")
    val cacheStatusMessage: StateFlow<String> = _cacheStatusMessage.asStateFlow()

    private val settingsDir: File by lazy {
        val dir = File(XdgUtils.getXdgConfigHome(), "metrolist")
        if (!dir.exists()) dir.mkdirs()
        dir
    }

    private val cacheSettingsFile: File by lazy { File(settingsDir, "cache.properties") }

     val cacheDir: File by lazy {
         val dir = File(XdgUtils.getXdgCacheHome(), "metrolist/cache")
         if (!dir.exists()) dir.mkdirs()
         dir
     }

    private val json = Json { ignoreUnknownKeys = true }

    private const val DEFAULT_MAX_CACHE_SIZE_MB = 1024L
    private const val CACHE_INDEX_FILE_NAME = "cache_index_v1.json"

    init {
        loadCacheIndex()
    }

    fun getMaxCacheSizeMB(): Long =
        cacheSettingsFile
            .takeIf { it.exists() }
            ?.readText()
            ?.trim()
            ?.toLongOrNull()
            ?: DEFAULT_MAX_CACHE_SIZE_MB

    fun setMaxCacheSizeMB(sizeMB: Long) {
        cacheSettingsFile.writeText(sizeMB.toString())
    }

    fun isSongCached(songId: String): Boolean {
        val entry = getCacheEntry(songId) ?: return false
        val file = File(entry.filePath)
        return file.exists() && file.length() >= 1024
    }

    fun getCachedFilePath(songId: String): String? {
        if (!isSongCached(songId)) return null
        return getCacheEntry(songId)?.filePath
    }

    fun getCachedSongIds(): Set<String> = getCacheIndex().filter { isSongCached(it.songId) }.map { it.songId }.toSet()

    fun getCacheSizeBytes(): Long =
        getCacheIndex().sumOf { entry ->
            val audioSize = File(entry.filePath).let { if (it.exists()) it.length() else 0L }
            val thumbSize = entry.thumbnailPath?.let { File(it) }?.let { if (it.exists()) it.length() else 0L } ?: 0L
            audioSize + thumbSize
        }

    fun getCacheSizeMB(): Long = getCacheSizeBytes() / (1024 * 1024)

    fun getCachedSongs(): List<CachedSongEntry> =
        getCacheIndex()
            .filter { isSongCached(it.songId) }
            .sortedByDescending { it.cachedAt }

    fun cacheSong(song: SongItem) {
        scope.launch {
            _cacheStatus.value = CacheStatus.FETCHING_URL
            _cacheStatusMessage.value = "Fetching stream URL for ${song.title}..."

            try {
                val streamUrl = GlobalYouTubeRepository.instance.getStreamUrl(song.id)
                if (streamUrl == null) {
                    _cacheStatus.value = CacheStatus.ERROR
                    _cacheStatusMessage.value = "Failed to get stream URL for ${song.title}"
                    return@launch
                }

                _cacheStatus.value = CacheStatus.DOWNLOADING
                _cacheStatusMessage.value = "Downloading ${song.title}..."

                val basePath = File(cacheDir, song.id).absolutePath

                val response =
                    client.get(streamUrl) {
                        header("User-Agent", "Mozilla/5.0")
                    }

                if (!response.status.isSuccess()) {
                    _cacheStatus.value = CacheStatus.ERROR
                    _cacheStatusMessage.value = "Download failed: HTTP ${response.status.value}"
                    return@launch
                }
                val tempFile = File("$basePath.tmp")
                var totalBytes = 0L
                response.bodyAsChannel().toInputStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalBytes += bytesRead
                        }
                    }
                }

                if (tempFile.length() < 1024) {
                    tempFile.delete()
                    _cacheStatus.value = CacheStatus.ERROR
                    _cacheStatusMessage.value = "Downloaded file too small"
                    return@launch
                }

                val contentType = response.headers["Content-Type"]
                val ext = when (contentType?.split(";")?.firstOrNull()?.trim()?.lowercase()) {
                    "audio/webm" -> ".webm"
                    "audio/mpeg", "audio/mp3" -> ".mp3"
                    "audio/mp4", "audio/x-m4a", "audio/aac", "audio/mp4a-latm" -> ".m4a"
                    "audio/ogg", "audio/opus" -> ".ogg"
                    "audio/flac" -> ".flac"
                    "video/mp4" -> ".mp4"
                    else -> ".audio"
                }

                val finalFile = File("$basePath$ext")
                tempFile.renameTo(finalFile)

                var thumbnailPath: String? = null
                val songThumbnail = song.thumbnail
                if (!songThumbnail.isNullOrEmpty()) {
                    try {
                        val thumbBase = File(cacheDir, "${song.id}-thumb").absolutePath
                        val thumbTemp = File("$thumbBase.tmp")
                        val thumbResponse =
                            client.get(songThumbnail) {
                                header("User-Agent", "Mozilla/5.0")
                            }
                        if (thumbResponse.status.isSuccess()) {
                            thumbResponse.bodyAsChannel().toInputStream().use { input ->
                                thumbTemp.outputStream().use { output ->
                                    val buffer = ByteArray(8192)
                                    var bytesRead: Int
                                    while (input.read(buffer).also { bytesRead = it } != -1) {
                                        output.write(buffer, 0, bytesRead)
                                    }
                                }
                            }
                            if (thumbTemp.length() >= 256) {
                                val thumbContentType = thumbResponse.headers["Content-Type"]
                                val thumbExt = when (thumbContentType?.split(";")?.firstOrNull()?.trim()?.lowercase()) {
                                    "image/jpeg" -> ".jpg"
                                    "image/png" -> ".png"
                                    "image/webp" -> ".webp"
                                    "image/avif" -> ".avif"
                                    else -> ".jpg"
                                }
                                val thumbFile = File("$thumbBase$thumbExt")
                                thumbTemp.renameTo(thumbFile)
                                thumbnailPath = thumbFile.absolutePath
                            } else {
                                thumbTemp.delete()
                            }
                        }
                    } catch (_: Exception) {
                    }
                }

                val entry =
                    CachedSongEntry(
                        songId = song.id,
                        title = song.title,
                        artist = song.artists.firstOrNull()?.name ?: "Unknown",
                        filePath = finalFile.absolutePath,
                        thumbnailPath = thumbnailPath,
                        fileSize = finalFile.length(),
                        cachedAt = System.currentTimeMillis(),
                    )
                addCacheEntry(entry)
                evictIfNeeded()
                _cachedSongIds.value = getCachedSongIds()

                _cacheStatus.value = CacheStatus.DONE
                _cacheStatusMessage.value = "Cached: ${song.title} (${formatFileSize(finalFile.length())})"
            } catch (e: Exception) {
                e.printStackTrace()
                _cacheStatus.value = CacheStatus.ERROR
                _cacheStatusMessage.value = "Error: ${e.message}"
            }
        }
    }

    fun clearCacheStatus() {
        _cacheStatus.value = CacheStatus.IDLE
        _cacheStatusMessage.value = ""
    }

    fun removeSongFromCache(songId: String) {
        val entry = getCacheEntry(songId)
        if (entry != null) {
            File(entry.filePath).delete()
            entry.thumbnailPath?.let { File(it).delete() }
            removeCacheEntry(songId)
            _cachedSongIds.value = getCachedSongIds()
        }
    }

    fun clearCache() {
        val entries = getCacheIndex()
        for (entry in entries) {
            File(entry.filePath).delete()
            entry.thumbnailPath?.let { File(it).delete() }
        }
        saveCacheIndex(emptyList())
        _cachedSongIds.value = emptySet()
    }

    private fun evictIfNeeded() {
        val maxSizeBytes = getMaxCacheSizeMB() * 1024 * 1024
        if (getMaxCacheSizeMB() <= 0L) return

        var currentSize = getCacheSizeBytes()
        val entries = getCacheIndex().sortedBy { it.cachedAt }.toMutableList()

        while (currentSize > maxSizeBytes && entries.isNotEmpty()) {
            val oldest = entries.removeFirst()
            val file = File(oldest.filePath)
            if (file.exists()) {
                currentSize -= file.length()
                file.delete()
            }
            oldest.thumbnailPath?.let {
                val thumb = File(it)
                if (thumb.exists()) {
                    currentSize -= thumb.length()
                    thumb.delete()
                }
            }
            removeCacheEntry(oldest.songId)
        }
        _cachedSongIds.value = getCachedSongIds()
    }

    private fun getCacheIndex(): List<CachedSongEntry> {
        val indexFile = File(cacheDir, CACHE_INDEX_FILE_NAME)
        if (indexFile.exists()) {
            return try {
                val txt = indexFile.readText()
                json.decodeFromString<List<CachedSongEntry>>(txt)
            } catch (_: Exception) {
                emptyList()
            }
        }

        return emptyList()
    }

    private fun saveCacheIndex(entries: List<CachedSongEntry>) {
        val indexFile = File(cacheDir, CACHE_INDEX_FILE_NAME)
        val tmp = File(cacheDir, "$CACHE_INDEX_FILE_NAME.tmp")
        tmp.writeText(json.encodeToString(entries))
        tmp.renameTo(indexFile)
    }

    private fun getCacheEntry(songId: String): CachedSongEntry? = getCacheIndex().find { it.songId == songId }

    private fun addCacheEntry(entry: CachedSongEntry) {
        val entries = getCacheIndex().toMutableList()
        entries.removeAll { it.songId == entry.songId }
        entries.add(entry)
        saveCacheIndex(entries)
    }

    private fun removeCacheEntry(songId: String) {
        val entries = getCacheIndex().toMutableList()
        entries.removeAll { it.songId == songId }
        saveCacheIndex(entries)
    }

    private fun loadCacheIndex() {
        _cachedSongIds.value = getCachedSongIds()
    }

    fun release() {
        client.close()
        scope.cancel()
    }

    fun formatFileSize(bytes: Long): String =
        when {
            bytes >= 1_048_576 -> "${"%.1f".format(bytes / 1_048_576.0)} MB"
            bytes >= 1024 -> "${"%.0f".format(bytes / 1024.0)} KB"
            else -> "$bytes B"
        }
}
