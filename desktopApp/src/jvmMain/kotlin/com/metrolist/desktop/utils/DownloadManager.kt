/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.LibraryState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

enum class DownloadState { NOT_DOWNLOADED, QUEUED, DOWNLOADING, DOWNLOADED, FAILED }

@Serializable
data class DownloadedFile(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val audioFilePath: String,
    val thumbnailFilePath: String?,
    val duration: Long?,
    val downloadDate: Long,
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
            thumbnail = thumbnailUrl,
            duration = duration,
            album = null,
        )
}

object DownloadManager {
    private const val PROGRESS_STEP_BYTES = 256L * 1024
    private const val MAX_AUDIO_BYTES = 512L * 1024 * 1024
    private const val MAX_THUMBNAIL_BYTES = 16L * 1024 * 1024
    private const val MIN_AUDIO_BYTES = 1024L
    private const val MIN_THUMBNAIL_BYTES = 512L

    private val client =
        HttpClient(CIO) {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 10 * 60_000
                socketTimeoutMillis = 30_000
            }
            expectSuccess = false
        }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val downloadSemaphore = Semaphore(3)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val metadataLock = Any()
    private val json = Json { ignoreUnknownKeys = true }

    private val _downloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadState>> = _downloadStates.asStateFlow()
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()
    private val _downloadedFiles = MutableStateFlow<List<DownloadedFile>>(emptyList())
    val downloadedFiles: StateFlow<List<DownloadedFile>> = _downloadedFiles.asStateFlow()

    private val downloadBaseDir: File by lazy {
        File(XdgUtils.getXdgDataHome(), "metrolist/downloads").also { check(it.mkdirs() || it.isDirectory) }
    }
    private val downloadMetadataFile: File by lazy {
        val dir = File(XdgUtils.getXdgStateHome(), "metrolist").also { check(it.mkdirs() || it.isDirectory) }
        File(dir, "downloads.json")
    }

    init {
        val loaded =
            readMetadata().filter { entry ->
                isValidSongId(entry.songId) &&
                    safePersistedFile(entry.audioFilePath)?.let { it.isFile && it.length() >= MIN_AUDIO_BYTES } == true
            }
        _downloadedFiles.value = loaded
        _downloadStates.value = loaded.associate { it.songId to DownloadState.DOWNLOADED }
    }

    internal fun isValidSongId(songId: String): Boolean =
        songId.isNotBlank() && songId.length <= 128 && songId.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    private fun fileInDownloadDir(name: String): File {
        val base = downloadBaseDir.canonicalFile
        val file = File(base, name).canonicalFile
        require(file.parentFile == base) { "Invalid download path" }
        return file
    }

    private fun safePersistedFile(path: String): File? =
        runCatching {
            val base = downloadBaseDir.canonicalFile.toPath()
            File(path).canonicalFile.takeIf { it.toPath().startsWith(base) && it.parentFile?.toPath() == base }
        }.getOrNull()

    private fun mimeToExtension(
        mime: String?,
        isImage: Boolean,
    ): String =
        when (mime?.substringBefore(';')?.trim()?.lowercase()) {
            "audio/webm" -> ".webm"
            "audio/mpeg", "audio/mp3" -> ".mp3"
            "audio/mp4", "audio/x-m4a", "audio/aac", "audio/mp4a-latm" -> ".m4a"
            "audio/ogg", "audio/opus" -> ".ogg"
            "audio/flac" -> ".flac"
            "video/mp4" -> ".mp4"
            "image/jpeg" -> ".jpg"
            "image/png" -> ".png"
            "image/webp" -> ".webp"
            "image/avif" -> ".avif"
            else -> if (isImage) ".jpg" else ".audio"
        }

    internal fun promoteTempFile(
        temp: File,
        destination: File,
        minimumBytes: Long,
    ): Boolean {
        if (!temp.isFile || temp.length() < minimumBytes) return false
        return try {
            try {
                Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            destination.isFile && destination.length() >= minimumBytes && !temp.exists()
        } catch (_: IOException) {
            false
        }
    }

    private suspend fun downloadUrl(
        url: String,
        baseName: String,
        isImage: Boolean,
        headers: Map<String, String> = emptyMap(),
        onProgress: (
            (written: Long, total: Long?) -> Unit
        )? = null,
    ): String? =
        withContext(Dispatchers.IO) {
            if (url.isBlank()) return@withContext null
            var temp: File? = null
            try {
                val response =
                    client.get(url) {
                        headers.forEach { (key, value) -> this.headers.append(key, value) }
                    }
                if (!response.status.isSuccess()) return@withContext null
                val limit = if (isImage) MAX_THUMBNAIL_BYTES else MAX_AUDIO_BYTES
                val totalBytes = response.headers["Content-Length"]?.toLongOrNull()?.takeIf { it > 0 }
                totalBytes?.let { if (it > limit) return@withContext null }
                val destination = fileInDownloadDir(baseName + mimeToExtension(response.headers["Content-Type"], isImage))
                temp = fileInDownloadDir(destination.name + ".${System.nanoTime()}.tmp")
                if (downloadBaseDir.usableSpace <= (totalBytes ?: MIN_AUDIO_BYTES) + 1024 * 1024) {
                    return@withContext null
                }
                var written = 0L
                temp.outputStream().use { output ->
                    response.bodyAsChannel().toInputStream().use { input ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            written += count
                            if (written > limit || downloadBaseDir.usableSpace < count + 1024 * 1024L) {
                                throw IOException("Download limit or disk space exceeded")
                            }
                            output.write(buffer, 0, count)
                            onProgress?.invoke(written, totalBytes)
                        }
                    }
                    output.flush()
                }
                val minimum = if (isImage) MIN_THUMBNAIL_BYTES else MIN_AUDIO_BYTES
                if (!promoteTempFile(temp, destination, minimum)) return@withContext null
                destination.absolutePath
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("[DownloadManager] Download failed: ${e.message}")
                null
            } finally {
                temp?.delete()
            }
        }

    private fun updateState(
        songId: String,
        state: DownloadState,
    ) = _downloadStates.update { it + (songId to state) }

    private fun updateProgress(
        songId: String,
        progress: Float?,
    ) = _downloadProgress.update {
        if (progress == null) it - songId else it + (songId to progress.coerceIn(0f, 1f))
    }

    private fun readMetadata(): List<DownloadedFile> =
        synchronized(metadataLock) {
            if (!downloadMetadataFile.isFile) return@synchronized emptyList()
            runCatching { json.decodeFromString<List<DownloadedFile>>(downloadMetadataFile.readText()) }.getOrDefault(emptyList())
        }

    private fun persistMetadata(files: List<DownloadedFile>) {
        val temp = File(downloadMetadataFile.parentFile, "${downloadMetadataFile.name}.${System.nanoTime()}.tmp")
        try {
            temp.writeText(json.encodeToString(files))
            check(promoteTempFile(temp, downloadMetadataFile, 1)) { "Failed to save download metadata" }
        } finally {
            temp.delete()
        }
    }

    private fun mutateMetadata(block: (MutableList<DownloadedFile>) -> Unit) =
        synchronized(metadataLock) {
            val next = _downloadedFiles.value.toMutableList().also(block)
            persistMetadata(next)
            _downloadedFiles.value = next
        }

    fun isDownloaded(songId: String): Boolean = _downloadStates.value[songId] == DownloadState.DOWNLOADED

    fun getDownloadedFile(songId: String): DownloadedFile? =
        _downloadedFiles.value.find { it.songId == songId }?.takeIf {
            safePersistedFile(it.audioFilePath)?.isFile == true
        }

    fun getDownloadedFiles(): List<DownloadedFile> = _downloadedFiles.value

    private fun getDownloadMetadata(songId: String): DownloadedFile? = _downloadedFiles.value.find { it.songId == songId }

    fun removeDownloadMetadata(songId: String) {
        mutateMetadata { it.removeAll { file -> file.songId == songId } }
        updateState(songId, DownloadState.NOT_DOWNLOADED)
    }

    fun getLocalAudioPath(songId: String): String? =
        getDownloadMetadata(songId)?.let { metadata ->
            safePersistedFile(metadata.audioFilePath)?.takeIf { it.isFile && it.length() >= MIN_AUDIO_BYTES }?.absolutePath
        }

    private fun resolveAudioQuality(): AudioQuality =
        try {
            AudioQuality.valueOf(Settings.shared.audioQuality)
        } catch (_: Exception) {
            AudioQuality.AUTO
        }

    private suspend fun resolvePlaybackResource(song: SongItem): PlaybackResource? {
        val resolver = GlobalYouTubeRepository.streamResolver
        if (resolver != null) {
            return resolver.resolve(song.id, song.toContentHints(), resolveAudioQuality())
        }
        return GlobalYouTubeRepository.instance.getStreamUrl(song.id)?.let { url ->
            PlaybackResource(
                videoId = song.id,
                url = url,
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
            )
        }
    }

    fun download(song: SongItem) {
        if (!isValidSongId(song.id) || isDownloaded(song.id)) return
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                var audioPath: String? = null
                var thumbnailPath: String? = null
                try {
                    updateState(song.id, DownloadState.QUEUED)
                    downloadSemaphore.withPermit {
                        updateState(song.id, DownloadState.DOWNLOADING)
                        updateProgress(song.id, 0f)
                        val resource =
                            resolvePlaybackResource(song)
                                ?: throw IOException("Failed to resolve stream URL")
                        var lastProgressBytes = 0L
                        audioPath = downloadUrl(resource.url, song.id, false, resource.headers) { written, total ->
                            if (written - lastProgressBytes >= PROGRESS_STEP_BYTES) {
                                lastProgressBytes = written
                                if (total != null && total > 0) {
                                    updateProgress(song.id, (written.toFloat() / total).coerceIn(0f, 0.7f))
                                }
                            }
                        } ?: throw IOException("Failed to download audio")
                        updateProgress(song.id, 0.7f)
                        thumbnailPath = song.thumbnail?.takeIf { it.isNotBlank() }?.let { downloadUrl(it, "${song.id}-thumb", true) }
                        val entry =
                            DownloadedFile(
                                song.id,
                                song.title,
                                song.artists.firstOrNull()?.name ?: "Unknown Artist",
                                song.thumbnail,
                                audioPath,
                                thumbnailPath,
                                song.duration,
                                System.currentTimeMillis(),
                            )
                        synchronized(metadataLock) {
                            if (activeJobs[song.id] !== coroutineContext[Job]) throw CancellationException("Download removed")
                            mutateMetadata { files ->
                                files.removeAll { it.songId == entry.songId }
                                files.add(entry)
                            }
                            updateProgress(song.id, 1f)
                            updateState(song.id, DownloadState.DOWNLOADED)
                        }
                        withContext(Dispatchers.Main) {
                            LibraryState.downloadedFiles = _downloadedFiles.value
                            LibraryState.downloadStates = _downloadStates.value
                        }
                    }
                } catch (e: CancellationException) {
                    audioPath?.let { safePersistedFile(it)?.delete() }
                    thumbnailPath?.let { safePersistedFile(it)?.delete() }
                    throw e
                } catch (e: Exception) {
                    audioPath?.let { safePersistedFile(it)?.delete() }
                    thumbnailPath?.let { safePersistedFile(it)?.delete() }
                    updateState(song.id, DownloadState.FAILED)
                    println("[DownloadManager] ${e.message}")
                } finally {
                    activeJobs.remove(song.id, coroutineContext[Job])
                    updateProgress(song.id, null)
                }
            }
        if (activeJobs.putIfAbsent(song.id, job) == null) job.start() else job.cancel()
    }

    fun deleteDownload(songId: String) {
        synchronized(metadataLock) {
            activeJobs.remove(songId)?.cancel()
            getDownloadMetadata(songId)?.let { metadata ->
                safePersistedFile(metadata.audioFilePath)?.delete()
                metadata.thumbnailFilePath?.let { safePersistedFile(it)?.delete() }
            }
            removeDownloadMetadata(songId)
        }
        updateProgress(songId, null)
        LibraryState.downloadedFiles = _downloadedFiles.value
        LibraryState.downloadStates = _downloadStates.value
    }

    fun clearAllDownloads() {
        synchronized(metadataLock) {
            activeJobs.values.forEach { it.cancel() }
            activeJobs.clear()
            _downloadedFiles.value.forEach { entry ->
                safePersistedFile(entry.audioFilePath)?.delete()
                entry.thumbnailFilePath?.let { safePersistedFile(it)?.delete() }
            }
            persistMetadata(emptyList())
            _downloadedFiles.value = emptyList()
        }
        _downloadStates.value = emptyMap()
        _downloadProgress.value = emptyMap()
        LibraryState.downloadedFiles = emptyList()
        LibraryState.downloadStates = emptyMap()
    }

    fun release() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        scope.cancel()
        client.close()
    }
}
