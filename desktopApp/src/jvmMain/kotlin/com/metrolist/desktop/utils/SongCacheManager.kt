/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.metrolist.desktop.utils

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cache_cached
import com.metrolist.shared.generated.resources.cache_downloading
import com.metrolist.shared.generated.resources.cache_fetching_stream
import com.metrolist.shared.generated.resources.error_with_message
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.jvm.javaio.toInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.getString
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import com.metrolist.shared.utils.formatFileSize as sharedFormatFileSize

@Serializable
data class CachedSongEntry(
    val songId: String,
    val title: String,
    val artist: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val fileSize: Long,
    val cachedAt: Long,
    val explicitness: Boolean? = null,
) {
    fun toSongItem(): SongItem =
        SongItem(
            id = songId,
            title = title,
            artists =
                listOf(
                    ArtistTiny(id = null, name = artist),
                ),
            thumbnail = thumbnailPath?.let { File(it).toURI().toString() },
            duration = null,
            album = null,
            isExplicit = explicitness == true,
            explicitness = explicitness,
        )
}

enum class CacheStatus { IDLE, FETCHING_URL, DOWNLOADING, DONE, ERROR }

internal fun cacheEvictionCount(
    oldestEntrySizes: List<Long>,
    currentBytes: Long,
    maximumBytes: Long,
    reservedBytes: Long,
): Int {
    if (maximumBytes < 0L) return 0
    var remainingBytes = currentBytes
    oldestEntrySizes.forEachIndexed { index, size ->
        if (remainingBytes + reservedBytes <= maximumBytes) return index
        remainingBytes -= size
    }
    return oldestEntrySizes.size
}

object SongCacheManager {
    private const val DEFAULT_MAX_CACHE_SIZE_MB = 1024L
    private const val CACHE_INDEX_FILE_NAME = "cache_index_v1.json"
    private const val MAX_AUDIO_BYTES = 512L * 1024 * 1024
    private const val MAX_THUMBNAIL_BYTES = 16L * 1024 * 1024
    private val client by lazy {
        HttpClient(CIO) {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 10 * 60_000
                socketTimeoutMillis = 30_000
            }
            expectSuccess = false
        }
    }
    private val scope by lazy { CoroutineScope(Dispatchers.IO + SupervisorJob()) }
    private val jobs = ConcurrentHashMap<String, Job>()
    private val indexLock = Any()
    private val downloadMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private val _cachedSongIds = MutableStateFlow<Set<String>>(emptySet())
    val cachedSongIds: StateFlow<Set<String>> = _cachedSongIds.asStateFlow()
    private val _cachedSongs = MutableStateFlow<List<CachedSongEntry>>(emptyList())
    val cachedSongs: StateFlow<List<CachedSongEntry>> = _cachedSongs.asStateFlow()
    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()
    private val _cacheStatus = MutableStateFlow(CacheStatus.IDLE)
    val cacheStatus: StateFlow<CacheStatus> = _cacheStatus.asStateFlow()
    private val _cacheStatusMessage = MutableStateFlow("")
    val cacheStatusMessage: StateFlow<String> = _cacheStatusMessage.asStateFlow()

    private val settingsDir by lazy { File(XdgUtils.getXdgConfigHome(), "metrolist").also { check(it.mkdirs() || it.isDirectory) } }
    private val cacheSettingsFile by lazy { File(settingsDir, "cache.properties") }
    val cacheDir: File by lazy { File(XdgUtils.getXdgCacheHome(), "metrolist/cache").also { check(it.mkdirs() || it.isDirectory) } }
    private val indexFile by lazy { File(cacheDir, CACHE_INDEX_FILE_NAME) }

    init {
        publishIndex(readIndex())
    }

    private fun safeFile(path: String): File? =
        runCatching {
            val base = cacheDir.canonicalFile.toPath()
            File(path).canonicalFile.takeIf { it.toPath().startsWith(base) && it.parentFile?.toPath() == base }
        }.getOrNull()

    private fun cacheFile(name: String): File {
        val base = cacheDir.canonicalFile
        return File(base, name).canonicalFile.also { require(it.parentFile == base) }
    }

    private fun readIndex(): List<CachedSongEntry> =
        synchronized(indexLock) {
            if (!indexFile.isFile) {
                emptyList()
            } else {
                runCatching {
                    json.decodeFromString<List<CachedSongEntry>>(indexFile.readText()).filter {
                        DownloadManager.isValidSongId(it.songId) &&
                            safeFile(it.filePath) != null &&
                            (it.thumbnailPath == null || safeFile(it.thumbnailPath) != null)
                    }
                }.getOrDefault(emptyList())
            }
        }

    private fun publishIndex(entries: List<CachedSongEntry>) {
        _cachedSongs.value = entries.sortedByDescending { it.cachedAt }
        _cachedSongIds.value =
            entries
                .filter {
                    safeFile(it.filePath)?.let { file ->
                        file.isFile && file.length() >= 1024
                    } == true
                }.mapTo(mutableSetOf()) { it.songId }
        _cacheSizeBytes.value =
            entries.sumOf { entry ->
                (safeFile(entry.filePath)?.takeIf { it.exists() }?.length() ?: 0L) +
                    (
                        entry.thumbnailPath
                            ?.let(::safeFile)
                            ?.takeIf { it.exists() }
                            ?.length() ?: 0L
                    )
            }
    }

    private fun saveAndPublish(entries: List<CachedSongEntry>) =
        synchronized(indexLock) {
            val temp = File(indexFile.parentFile, "$CACHE_INDEX_FILE_NAME.${System.nanoTime()}.tmp")
            try {
                temp.writeText(json.encodeToString(entries))
                check(DownloadManager.promoteTempFile(temp, indexFile, 1)) { "Failed to save cache index" }
                publishIndex(entries)
            } finally {
                temp.delete()
            }
        }

    private fun mutateIndex(block: (MutableList<CachedSongEntry>) -> Unit) =
        synchronized(indexLock) {
            saveAndPublish(_cachedSongs.value.toMutableList().also(block))
        }

    fun getMaxCacheSizeMB(): Long =
        cacheSettingsFile
            .takeIf { it.exists() }
            ?.readText()
            ?.trim()
            ?.toLongOrNull() ?: DEFAULT_MAX_CACHE_SIZE_MB

    fun setMaxCacheSizeMB(sizeMB: Long) {
        cacheSettingsFile.writeText(sizeMB.toString())
    }

    fun isSongCached(songId: String): Boolean = songId in _cachedSongIds.value

    fun getCachedFilePath(songId: String): String? =
        _cachedSongs.value
            .find { it.songId == songId }
            ?.takeIf { isSongCached(songId) }
            ?.filePath

    fun getCachedSongIds(): Set<String> = _cachedSongIds.value

    fun getCacheSizeBytes(): Long = _cacheSizeBytes.value

    fun getCacheSizeMB(): Long = getCacheSizeBytes() / (1024 * 1024)

    fun getCachedSongs(): List<CachedSongEntry> = _cachedSongs.value.filter { it.songId in _cachedSongIds.value }

    private fun extension(
        contentType: String?,
        image: Boolean,
    ) = when (contentType?.substringBefore(';')?.trim()?.lowercase()) {
        "audio/webm" -> ".webm"
        "audio/mpeg", "audio/mp3" -> ".mp3"
        "audio/mp4", "audio/x-m4a", "audio/aac", "audio/mp4a-latm" -> ".m4a"
        "audio/ogg", "audio/opus" -> ".ogg"
        "audio/flac" -> ".flac"
        "video/mp4" -> ".mp4"
        "image/png" -> ".png"
        "image/webp" -> ".webp"
        "image/avif" -> ".avif"
        else -> if (image) ".jpg" else ".audio"
    }

    internal suspend fun fetch(
        url: String,
        baseName: String,
        image: Boolean,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Long = if (image) MAX_THUMBNAIL_BYTES else MAX_AUDIO_BYTES,
    ): File? {
        var temp: File? = null
        try {
            return client
                .prepareGet(url) {
                    if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                        header("User-Agent", "Mozilla/5.0")
                    }
                    headers.forEach { (name, value) -> header(name, value) }
                }.execute { response ->
                    if (!response.status.isSuccess()) return@execute null
                    val limit = minOf(if (image) MAX_THUMBNAIL_BYTES else MAX_AUDIO_BYTES, maxBytes)
                    if (limit <= 0L) return@execute null
                    val expected = response.headers["Content-Length"]?.toLongOrNull()
                    if (expected != null && expected > limit) return@execute null
                    if (cacheDir.usableSpace <= (expected ?: 1024L) + 1024 * 1024) return@execute null
                    val destination = cacheFile(baseName + extension(response.headers["Content-Type"], image))
                    val pendingFile = cacheFile("$baseName.${System.nanoTime()}.tmp")
                    temp = pendingFile
                    var total = 0L
                    response.bodyAsChannel().toInputStream().use { input ->
                        pendingFile.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > limit ||
                                    cacheDir.usableSpace < count + 1024 * 1024L
                                ) {
                                    throw IOException("Download limit or disk space exceeded")
                                }
                                output.write(buffer, 0, count)
                            }
                            output.flush()
                        }
                    }
                    val minimumBytes = if (image) 256L else 1024L
                    if (total < minimumBytes || (expected != null && total != expected)) return@execute null
                    if (!DownloadManager.promoteTempFile(pendingFile, destination, minimumBytes)) return@execute null
                    if (!image && reserveCacheBytes(total) < total) {
                        destination.delete()
                        return@execute null
                    }
                    destination
                }
        } catch (e: CancellationException) {
            throw e
        } finally {
            temp?.delete()
        }
    }

    fun cacheSong(
        song: SongItem,
        resource: PlaybackResource? = null,
    ) {
        if (resource != null && !resource.isDirectFile) return
        val mvId = resource?.musicVideoId
        val targetSong =
            if (mvId != null && mvId != song.id) {
                song.copy(id = mvId)
            } else {
                song
            }
        if (!DownloadManager.isValidSongId(targetSong.id) || isSongCached(targetSong.id)) return
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                downloadMutex.withLock {
                    var audio: File? = null
                    var thumbnail: File? = null
                    try {
                        _cacheStatus.value = CacheStatus.FETCHING_URL
                        _cacheStatusMessage.value = getString(Res.string.cache_fetching_stream, targetSong.title)
                        val cacheResource =
                            resource?.takeIf { candidate ->
                                candidate.expiresAt?.let { it > Clock.System.now() + 60.seconds } != false
                            }
                                ?: runCatching {
                                    val quality =
                                        try {
                                            AudioQuality.valueOf(Settings.shared.audioQuality)
                                        } catch (_: Exception) {
                                            AudioQuality.AUTO
                                        }
                                    val hints = targetSong.toContentHints().copy(playbackClientOverrideId = null, sabrFirst = false)
                                    GlobalYouTubeRepository.streamResolver?.refresh(targetSong.id, hints, quality)
                                }.getOrNull()
                                ?: throw IOException("Failed to get stream URL")
                        if (!cacheResource.isDirectFile) {
                            clearCacheStatus()
                            return@withLock
                        }
                        _cacheStatus.value = CacheStatus.DOWNLOADING
                        _cacheStatusMessage.value = getString(Res.string.cache_downloading, targetSong.title)
                        val maximumCacheBytes = getMaxCacheSizeMB() * 1024 * 1024
                        val cacheBudget = if (maximumCacheBytes < 0L) MAX_AUDIO_BYTES else minOf(MAX_AUDIO_BYTES, maximumCacheBytes)
                        audio =
                            fetch(cacheResource.url, targetSong.id, false, cacheResource.headers, cacheBudget)
                                ?: throw IOException("Audio download failed")
                        val thumbnailBudget =
                            if (maximumCacheBytes < 0L) {
                                MAX_THUMBNAIL_BYTES
                            } else {
                                (maximumCacheBytes - getCacheSizeBytes() - audio.length()).coerceAtLeast(0L)
                            }
                        thumbnail =
                            targetSong.thumbnail?.takeIf { it.isNotBlank() }?.let {
                                try {
                                    fetch(it, "${targetSong.id}-thumb", true, maxBytes = thumbnailBudget)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    null
                                }
                            }
                        val unknownArtistLabel = getString(Res.string.unknown_artist)
                        synchronized(indexLock) {
                            if (jobs[targetSong.id] !== coroutineContext[Job]) throw CancellationException("Cache entry removed")
                            mutateIndex { entries ->
                                entries.removeAll { it.songId == targetSong.id }
                                entries.add(
                                    CachedSongEntry(
                                        targetSong.id,
                                        targetSong.title,
                                        targetSong.artists.firstOrNull()?.name ?: unknownArtistLabel,
                                        audio.absolutePath,
                                        thumbnail?.absolutePath,
                                        audio.length(),
                                        System.currentTimeMillis(),
                                        targetSong.artworkExplicitness,
                                    ),
                                )
                            }
                            evictIfNeeded()
                        }
                        _cacheStatus.value = CacheStatus.DONE
                        _cacheStatusMessage.value = getString(Res.string.cache_cached, targetSong.title, formatFileSize(audio.length()))
                    } catch (e: CancellationException) {
                        audio?.delete()
                        thumbnail?.delete()
                        throw e
                    } catch (e: Exception) {
                        audio?.delete()
                        thumbnail?.delete()
                        _cacheStatus.value = CacheStatus.ERROR
                        _cacheStatusMessage.value = getString(Res.string.error_with_message, e.message ?: "")
                    } finally {
                        jobs.remove(targetSong.id, coroutineContext[Job])
                    }
                }
            }
        if (jobs.putIfAbsent(targetSong.id, job) == null) job.start() else job.cancel()
    }

    fun clearCacheStatus() {
        _cacheStatus.value = CacheStatus.IDLE
        _cacheStatusMessage.value = ""
    }

    fun removeSongFromCache(songId: String) {
        synchronized(indexLock) {
            jobs.remove(songId)?.cancel()
            _cachedSongs.value.find { it.songId == songId }?.let { entry ->
                safeFile(entry.filePath)?.delete()
                entry.thumbnailPath?.let(::safeFile)?.delete()
            }
            mutateIndex { it.removeAll { entry -> entry.songId == songId } }
        }
    }

    fun clearCache() {
        synchronized(indexLock) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            _cachedSongs.value.forEach { entry ->
                safeFile(entry.filePath)?.delete()
                entry.thumbnailPath?.let(::safeFile)?.delete()
            }
            saveAndPublish(emptyList())
        }
    }

    private fun reserveCacheBytes(requestedBytes: Long): Long =
        synchronized(indexLock) {
            val maximum = getMaxCacheSizeMB() * 1024 * 1024
            if (maximum < 0L) return@synchronized requestedBytes
            if (requestedBytes > maximum) return@synchronized 0L
            if (_cacheSizeBytes.value + requestedBytes <= maximum) {
                return@synchronized maximum - _cacheSizeBytes.value
            }
            val entries = _cachedSongs.value.sortedBy { it.cachedAt }
            val evictionCount =
                cacheEvictionCount(
                    entries.map { entry ->
                        (safeFile(entry.filePath)?.length() ?: 0L) +
                            (entry.thumbnailPath?.let(::safeFile)?.length() ?: 0L)
                    },
                    _cacheSizeBytes.value,
                    maximum,
                    requestedBytes,
                )
            if (evictionCount > 0) {
                entries.take(evictionCount).forEach { entry ->
                    safeFile(entry.filePath)?.delete()
                    entry.thumbnailPath?.let(::safeFile)?.delete()
                }
                saveAndPublish(entries.drop(evictionCount))
            }
            (maximum - _cacheSizeBytes.value).coerceAtLeast(0L)
        }

    private fun evictIfNeeded() {
        reserveCacheBytes(0L)
    }

    fun release() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        client.close()
        scope.cancel()
    }

    fun formatFileSize(bytes: Long): String = sharedFormatFileSize(bytes)
}
