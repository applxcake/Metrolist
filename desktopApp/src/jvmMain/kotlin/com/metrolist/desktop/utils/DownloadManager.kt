/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.desktop.state.LibraryState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.request.get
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.prefs.Preferences
import com.metrolist.shared.utils.XdgUtils

enum class DownloadState {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED,
}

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
    private val client =
        HttpClient(CIO) {
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            }
            expectSuccess = false
        }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val maxConcurrentDownloads = 3
    private val downloadSemaphore = Semaphore(maxConcurrentDownloads)

    private val _downloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadState>> = _downloadStates.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, kotlinx.coroutines.Job>()

     private val downloadBaseDir: File by lazy {
         val dir = File(XdgUtils.getXdgDataHome(), "metrolist/downloads")
         if (!dir.exists()) dir.mkdirs()
         dir
     }

    private suspend fun downloadFile(
        url: String,
        destinationPath: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            try {
                println("[DownloadManager] Starting download: $url -> $destinationPath")
                val response = client.get(url)
                if (!response.status.isSuccess()) {
                    println("[DownloadManager] Download failed: HTTP ${response.status.value}")
                    return@withContext false
                }

                val file = File(destinationPath)
                val tempFile = File("$destinationPath.tmp")

                response.bodyAsChannel().toInputStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                        }
                    }
                }

                tempFile.renameTo(file)
                if (!file.exists() || file.length() < 1024) {
                    println("[DownloadManager] Downloaded file is missing or too small: ${file.absolutePath}")
                    return@withContext false
                }
                println("[DownloadManager] Download completed: ${file.absolutePath} (${file.length()} bytes)")
                return@withContext true
            } catch (e: Exception) {
                println("[DownloadManager] Exception during download: ${e.message}")
                e.printStackTrace()
                return@withContext false
            }
        }

    private fun updateState(
        songId: String,
        state: DownloadState,
    ) {
    }

    private fun updateProgress(
        songId: String,
        progress: Float?,
    ) {
    }

    private suspend fun getAudioStreamUrl(songId: String): String = GlobalYouTubeRepository.instance.getStreamUrl(songId) ?: ""

    init {

        scope.launch {
            loadDownloadedFiles()
        }
    }

    private fun getDownloadDirectory(): File = downloadBaseDir

    private fun getAudioBasePath(songId: String): String = File(getDownloadDirectory(), songId).absolutePath

    private fun getThumbnailBasePath(songId: String): String = File(getDownloadDirectory(), "$songId-thumb").absolutePath

    private fun mimeToExtension(mime: String?, isImage: Boolean = false): String {
        if (mime == null) return if (isImage) ".jpg" else ".audio"
        val t = mime.split(";").firstOrNull()?.trim()?.lowercase() ?: return if (isImage) ".jpg" else ".audio"
        return when (t) {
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
    }

    private suspend fun downloadUrlToFinalPath(url: String, basePath: String, isImage: Boolean = false): String? =
        withContext(Dispatchers.IO) {
            try {
                val response = client.get(url)
                if (!response.status.isSuccess()) return@withContext null

                val contentType = response.headers["Content-Type"]
                val ext = mimeToExtension(contentType, isImage)
                val finalPath = "$basePath$ext"
                val file = File(finalPath)
                val tempFile = File("$finalPath.tmp")

                response.bodyAsChannel().toInputStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                        }
                    }
                }

                if (!tempFile.exists() || tempFile.length() < 512) {
                    tempFile.delete()
                    return@withContext null
                }

                tempFile.renameTo(file)
                return@withContext file.absolutePath
            } catch (e: Exception) {
                println("[DownloadManager] Exception during downloadUrlToFinalPath: ${e.message}")
                return@withContext null
            }
        }

    fun isDownloaded(songId: String): Boolean = _downloadStates.value[songId] == DownloadState.DOWNLOADED

    fun getDownloadedFile(songId: String): DownloadedFile? {
        val metadata = getDownloadMetadata(songId) ?: return null
        val audioFile = File(metadata.audioFilePath)
        return if (audioFile.exists()) metadata else null
    }

    fun getDownloadedFiles(): List<DownloadedFile> {
        val metadataJson =
            Preferences
                .userNodeForPackage(DownloadManager::class.java)
                .get("DOWNLOADED_FILES_V1", "")
        if (metadataJson.isBlank()) return emptyList()

        return try {
            Json.decodeFromString<List<DownloadedFile>>(metadataJson)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveDownloadedFiles(files: List<DownloadedFile>) {
        val metadataJson = Json.encodeToString(files)
        Preferences.userNodeForPackage(DownloadManager::class.java).put("DOWNLOADED_FILES_V1", metadataJson)
    }

    private fun loadDownloadedFiles() {
        val files = getDownloadedFiles()
        val states = files.associate { it.songId to DownloadState.DOWNLOADED }
        _downloadStates.value = states
    }

    private fun getDownloadMetadata(songId: String): DownloadedFile? = getDownloadedFiles().find { it.songId == songId }

    private fun addDownloadMetadata(file: DownloadedFile) {
        val currentFiles = getDownloadedFiles().toMutableList()
        currentFiles.removeAll { it.songId == file.songId }
        currentFiles.add(file)
        saveDownloadedFiles(currentFiles)
    }

    fun removeDownloadMetadata(songId: String) {
        val currentFiles = getDownloadedFiles().toMutableList()
        currentFiles.removeAll { it.songId == songId }
        saveDownloadedFiles(currentFiles)
    }

    fun getLocalAudioPath(songId: String): String? {
        val metadata = getDownloadMetadata(songId) ?: return null
        val audioFile = File(metadata.audioFilePath)
        if (!audioFile.exists()) {
            println("[DownloadManager] Local audio file not found: ${audioFile.absolutePath}")
            return null
        }
        if (audioFile.length() < 1024) {
            println("[DownloadManager] Local audio file too small: ${audioFile.absolutePath}")
            return null
        }
        return metadata.audioFilePath
    }

    fun download(song: SongItem) {
        if (activeJobs.containsKey(song.id) || isDownloaded(song.id)) return

        val job =
            scope.launch {
                try {
                    updateState(song.id, DownloadState.QUEUED)
                    downloadSemaphore.withPermit {
                        updateState(song.id, DownloadState.DOWNLOADING)
                        updateProgress(song.id, 0f)

                        val audioUrl = getAudioStreamUrl(song.id)
                        val audioFinalPath = downloadUrlToFinalPath(audioUrl, getAudioBasePath(song.id), false)
                            ?: throw Exception("Failed to download audio")

                        updateProgress(song.id, 0.7f)

                        var thumbnailPath: String? = null
                        val songThumbnail = song.thumbnail
                        if (!songThumbnail.isNullOrEmpty()) {
                            thumbnailPath = downloadUrlToFinalPath(songThumbnail, getThumbnailBasePath(song.id), true)
                        }

                        updateProgress(song.id, 1f)

                        val downloadedFile =
                            DownloadedFile(
                                songId = song.id,
                                title = song.title,
                                artist = song.artists.firstOrNull()?.name ?: "Unknown Artist",
                                thumbnailUrl = song.thumbnail,
                                audioFilePath = audioFinalPath,
                                thumbnailFilePath = thumbnailPath,
                                duration = song.duration,
                                downloadDate = System.currentTimeMillis(),
                            )
                        addDownloadMetadata(downloadedFile)
                        updateState(song.id, DownloadState.DOWNLOADED)

                        withContext(Dispatchers.Main) {
                            LibraryState.downloadedFiles = getDownloadedFiles()
                            LibraryState.downloadStates = downloadStates.value
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    updateState(song.id, DownloadState.FAILED)
                } finally {
                    activeJobs.remove(song.id)

                    kotlinx.coroutines.delay(2000)
                    updateProgress(song.id, null)
                }
            }

        activeJobs[song.id] = job
    }

    fun deleteDownload(songId: String) {
        activeJobs[songId]?.cancel()
        activeJobs.remove(songId)

        getDownloadMetadata(songId)?.let { metadata ->

            File(metadata.audioFilePath).delete()

            metadata.thumbnailFilePath?.let { File(it).delete() }

            removeDownloadMetadata(songId)
        }

        updateState(songId, DownloadState.NOT_DOWNLOADED)
    }

    // Clear all downloaded songs and their metadata
    fun release() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        scope.cancel()
        client.close()
        try {
            Preferences.userNodeForPackage(DownloadManager::class.java).flush()
        } catch (_: Exception) { }
    }

    fun clearAllDownloads() {
        scope.launch {
            val downloaded = getDownloadedFiles()
            downloaded.forEach { df -> deleteDownload(df.songId) }
            // Refresh AppState cache listing
            withContext(Dispatchers.Main) {
                LibraryState.downloadedFiles = getDownloadedFiles()
                _downloadStates.value = emptyMap()
                _downloadProgress.value = emptyMap()
            }
        }
    }
}
