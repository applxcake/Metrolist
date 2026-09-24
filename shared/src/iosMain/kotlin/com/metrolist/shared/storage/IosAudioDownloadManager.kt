package com.metrolist.shared.storage

import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.playback.iosPlaybackAudioQuality
import com.metrolist.shared.playback.resolveIosAudioResource
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.toCachedFormatEntity
import com.metrolist.shared.youtube.playback.withCachedFormat
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileSystemFreeSize
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDomainMask
import platform.Foundation.closeFile
import platform.Foundation.create
import platform.Foundation.fileHandleForWritingAtPath
import kotlin.time.Clock

/** Keep one manager for the app lifetime, using the app-owned coroutine scope. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosAudioDownloadManager(
    private val database: MusicDatabase,
    private val scope: CoroutineScope,
) {
    private val fileManager = NSFileManager.defaultManager
    private val managerJob = SupervisorJob(scope.coroutineContext[Job])
    private val managerScope = CoroutineScope(scope.coroutineContext + managerJob)
    private val queueMutex = Mutex()

    // ponytail: one lock serializes cache/download writes; use per-song locks if cache misses block downloads.
    private val storageMutex = Mutex()
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private val httpClient =
        HttpClient(Darwin) {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 60_000
            }
        }
    private val activeTransfers = mutableMapOf<String, Deferred<Unit>>()
    private val ready = CompletableDeferred<Unit>()
    private var processor: Job? = null
    private var started = false

    private val downloadsDirectory: String by lazy {
        val support =
            NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
                .firstOrNull() as? String ?: error("Application Support directory unavailable")
        "$support/metrolist/downloads"
    }
    private val cacheDirectory: String by lazy {
        val caches =
            NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true)
                .firstOrNull() as? String ?: error("Caches directory unavailable")
        "$caches/metrolist/audio"
    }

    init {
        start()
    }

    /** Starts recovery and the auto-download-on-like consumer. Safe to call more than once. */
    fun start() {
        if (!managerJob.isActive || started) return
        started = true
        managerScope.launch {
            try {
                reconcileStorage()
                queueMutex.withLock {
                    val recovered =
                        readQueue().map { request ->
                            if (request.state == IosDownloadQueueState.RUNNING) {
                                request.copy(state = recoverInterruptedAudioDownload(request.state), updatedAt = now())
                            } else {
                                request
                            }
                        }
                    writeQueue(recovered)
                    ready.complete(Unit)
                    startProcessorLocked()
                }
                managerScope.launch {
                    SongLikeState.newLikes.collect { song ->
                        if (Settings.shared.autoDownloadOnLike) download(song)
                    }
                }
                syncTrackedPlaylists()
            } catch (error: Exception) {
                ready.completeExceptionally(error)
                throw error
            }
        }
    }

    fun close() {
        ready.cancel()
        managerJob.cancel()
        httpClient.close()
    }

    suspend fun download(song: SongItem): Boolean = enqueueAll(listOf(song)) > 0

    suspend fun downloadAll(songs: List<SongItem>): Int = enqueueAll(songs)

    suspend fun downloadPlaylist(playlistId: String): Int {
        trackPlaylist(playlistId)
        val songs = GlobalYouTubeRepository.instance.getPlaylist(playlistId).playlistSongs()
        return enqueueAll(songs)
    }

    fun trackPlaylist(playlistId: String) {
        val normalizedId = playlistId.removePrefix("VL")
        if (!normalizedId.startsWith("PL") && normalizedId != "LM") return
        val existing =
            runCatching { json.decodeFromString<Set<String>>(Settings.shared.keepDownloadedPlaylistsJson) }
                .getOrDefault(emptySet())
        Settings.shared.keepDownloadedPlaylistsJson = json.encodeToString(existing + normalizedId)
    }

    fun stopTrackingPlaylist(playlistId: String) {
        val normalizedId = playlistId.removePrefix("VL")
        val existing =
            runCatching { json.decodeFromString<Set<String>>(Settings.shared.keepDownloadedPlaylistsJson) }
                .getOrDefault(emptySet())
        Settings.shared.keepDownloadedPlaylistsJson = json.encodeToString(existing - normalizedId)
    }

    suspend fun syncTrackedPlaylists() {
        val playlistIds =
            runCatching { json.decodeFromString<Set<String>>(Settings.shared.keepDownloadedPlaylistsJson) }
                .getOrDefault(emptySet())
        for (playlistId in playlistIds) {
            try {
                val songs = GlobalYouTubeRepository.instance.getPlaylist(playlistId).playlistSongs()
                enqueueAll(songs, preserveBlockedRequests = true)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Keep the persisted playlist so a later startup can retry it.
            }
        }
    }

    suspend fun pauseAll() {
        ready.await()
        val active =
            queueMutex.withLock {
                val queue =
                    readQueue().map { request ->
                        if (request.state == IosDownloadQueueState.QUEUED || request.state == IosDownloadQueueState.RUNNING) {
                            request.copy(state = IosDownloadQueueState.PAUSED, updatedAt = now(), downloadedBytes = 0L, totalBytes = null)
                        } else {
                            request
                        }
                    }
                writeQueue(queue)
                activeTransfers.values.toList().also { jobs -> jobs.forEach { it.cancel() } }
            }
        active.forEach { it.join() }
    }

    suspend fun resumeAll() {
        ready.await()
        queueMutex.withLock {
            val queue =
                readQueue().map { request ->
                    if (request.state == IosDownloadQueueState.PAUSED) {
                        request.copy(state = IosDownloadQueueState.QUEUED, updatedAt = now(), lastError = null)
                    } else {
                        request
                    }
                }
            writeQueue(queue)
            startProcessorLocked()
        }
    }

    suspend fun cancel(songId: String) {
        ready.await()
        queueMutex.withLock {
            updateRequestLocked(songId) {
                val state = cancelAudioDownload(it.state)
                it.copy(state = state, updatedAt = if (state == it.state) it.updatedAt else now())
            }
            activeTransfers[songId]?.cancel()
        }
    }

    suspend fun invalidateCachedAudio(
        songId: String,
        failedResourceUrl: String,
    ) {
        ready.await()
        withContext(Dispatchers.Default) {
            storageMutex.withLock {
                val entry = database.dao().cachedAudio(songId) ?: return@withLock
                val failedPath = NSURL.URLWithString(failedResourceUrl)?.path ?: return@withLock
                if (!matchesAudioFile(entry, failedPath)) return@withLock
                when (entry.kind) {
                    KIND_DOWNLOAD -> {
                        database.withDatabaseTransaction {
                            database.dao().upsert(quarantineAudioDownload(entry))
                            database.dao().updateDownloadedInfo(songId, false, null)
                        }
                    }

                    KIND_CACHE -> {
                        deleteManagedFile(entry.filePath)
                        database.dao().deleteCachedAudio(songId)
                        database.dao().updateCachedInfo(songId, false)
                    }

                    else -> {
                        Unit
                    }
                }
            }
        }
    }

    suspend fun removeDownload(songId: String): Boolean {
        ready.await()
        val active =
            queueMutex.withLock {
                updateRequestLocked(songId) { it.copy(state = IosDownloadQueueState.CANCELLED, updatedAt = now()) }
                activeTransfers[songId]?.also { it.cancel() }
            }
        active?.join()
        return withContext(Dispatchers.Default) {
            storageMutex.withLock {
                val entry = database.dao().cachedAudio(songId)?.takeIf { it.kind == KIND_DOWNLOAD } ?: return@withLock false
                deleteManagedFile(entry.filePath)
                database.dao().deleteCachedAudio(songId)
                database.dao().updateDownloadedInfo(songId, false, null)
                true
            }
        }
    }

    suspend fun clearDownloads() {
        ready.await()
        val active =
            queueMutex.withLock {
                val queue =
                    readQueue().map { request ->
                        val cancelledState = cancelAudioDownload(request.state)
                        if (cancelledState == request.state) request else request.copy(state = cancelledState, updatedAt = now())
                    }
                writeQueue(queue)
                activeTransfers.values.toList().also { jobs -> jobs.forEach { it.cancel() } }
            }
        active.forEach { it.join() }
        withContext(Dispatchers.Default) {
            storageMutex.withLock {
                database.dao().cachedAudioByLastAccessed(KIND_DOWNLOAD).forEach { entry ->
                    deleteManagedFile(entry.filePath)
                    database.dao().updateDownloadedInfo(entry.songId, false, null)
                }
                database.dao().clearCachedAudio(KIND_DOWNLOAD)
                removeDirectoryFiles(downloadsDirectory)
            }
        }
    }

    suspend fun clearCache() {
        ready.await()
        withContext(Dispatchers.Default) {
            storageMutex.withLock {
                database.dao().cachedAudioByLastAccessed(KIND_CACHE).forEach { entry ->
                    deleteManagedFile(entry.filePath)
                    database.dao().updateCachedInfo(entry.songId, false)
                }
                database.dao().clearCachedAudio(KIND_CACHE)
                removeDirectoryFiles(cacheDirectory)
            }
        }
    }

    fun downloadedAudioFlow(): Flow<List<CachedAudioEntity>> =
        database.dao().cachedAudioByKind(KIND_DOWNLOAD).map { entries -> entries.filter(::isAvailableDownload) }

    fun cachedAudioFlow(): Flow<List<CachedAudioEntity>> = database.dao().cachedAudioByKind(KIND_CACHE)

    suspend fun isDownloadInProgress(songId: String): Boolean {
        ready.await()
        return queueMutex.withLock {
            readQueue().any {
                it.song.id == songId &&
                    (it.state == IosDownloadQueueState.QUEUED || it.state == IosDownloadQueueState.RUNNING)
            }
        }
    }

    suspend fun isDownloaded(songId: String): Boolean {
        ready.await()
        return withContext(Dispatchers.Default) {
            val entry = database.dao().cachedAudio(songId) ?: return@withContext false
            canUseDownloadedAudio(entry, isValidAudio(entry.filePath, KIND_DOWNLOAD))
        }
    }

    suspend fun getCachedPlaybackResource(song: SongItem): PlaybackResource? {
        ready.await()
        return withContext(Dispatchers.Default) {
            val entry = database.dao().cachedAudio(song.id) ?: return@withContext null
            if (isQuarantinedDownload(entry)) return@withContext null
            if (!isValidAudio(entry.filePath, entry.kind)) {
                deleteManagedFile(entry.filePath)
                database.dao().deleteCachedAudio(song.id)
                if (entry.kind == KIND_DOWNLOAD) {
                    database.dao().updateDownloadedInfo(song.id, false, null)
                } else {
                    database.dao().updateCachedInfo(song.id, false)
                }
                return@withContext null
            }
            val dao = database.dao()
            val size = audioSize(entry.filePath)
            val format = dao.format(song.id).first()
            dao.updateCachedAudioLastAccessed(song.id, now())
            PlaybackResource(
                videoId = song.id,
                url = requireNotNull(NSURL.fileURLWithPath(entry.filePath).absoluteString),
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
                contentLengthBytes = size,
                mimeType = entry.mimeType,
                clientName = "local",
                profileId = "cached-audio",
                requireBoundedRange = false,
                allowPlaybackTrackingFallback = !song.isLocal && !song.isUploaded && !song.isPodcast && !song.id.startsWith("local_"),
            ).withCachedFormat(format)
        }
    }

    suspend fun enforceCacheLimit() {
        ready.await()
        evictCache()
    }

    suspend fun cacheSong(
        song: SongItem,
        resource: PlaybackResource? = null,
    ) {
        ready.await()
        if (!Settings.shared.songCacheEnabled || Settings.shared.maxSongCacheSize == 0 || song.id.isBlank()) return
        val alreadyStored =
            withContext(Dispatchers.Default) {
                database.dao().cachedAudio(song.id)?.let { entry ->
                    (entry.kind == KIND_DOWNLOAD && (isQuarantinedDownload(entry) || isValidAudio(entry.filePath, KIND_DOWNLOAD))) ||
                        (entry.kind == KIND_CACHE && isValidAudio(entry.filePath, KIND_CACHE))
                } == true
            }
        if (alreadyStored) return
        val directResource = resource ?: resolvePlaybackResource(song, refresh = false)
        saveAudio(song, directResource, KIND_CACHE)
        evictCache()
    }

    suspend fun storageUsage(): IosStorageUsage {
        ready.await()
        return withContext(Dispatchers.Default) {
            IosStorageUsage(
                cacheBytes = directorySize(cacheDirectory),
                downloadBytes = directorySize(downloadsDirectory),
            )
        }
    }

    suspend fun reconcileStorage() =
        withContext(Dispatchers.Default) {
            storageMutex.withLock {
                ensureDirectories()
                listOf(downloadsDirectory, cacheDirectory).forEach(::removePartialFiles)
                listOf(KIND_DOWNLOAD, KIND_CACHE).forEach { kind ->
                    val directory = if (kind == KIND_DOWNLOAD) downloadsDirectory else cacheDirectory
                    val entries = database.dao().cachedAudioByLastAccessed(kind)
                    entries.forEach { entry ->
                        if (!shouldRetainAudioFile(entry, isValidAudio(entry.filePath, kind))) {
                            deleteManagedFile(entry.filePath)
                            database.dao().deleteCachedAudio(entry.songId)
                            if (kind == KIND_DOWNLOAD) {
                                database.dao().updateDownloadedInfo(entry.songId, false, null)
                            } else {
                                database.dao().updateCachedInfo(entry.songId, false)
                            }
                        }
                    }
                    val knownPaths =
                        entries
                            .filter { shouldRetainAudioFile(it, isValidAudio(it.filePath, kind)) }
                            .mapTo(mutableSetOf()) { it.filePath }
                    fileManager
                        .contentsOfDirectoryAtPath(directory, error = null)
                        ?.filterIsInstance<String>()
                        ?.map { "$directory/$it" }
                        ?.filterNot { it in knownPaths }
                        ?.forEach(::deleteManagedFile)
                }
                evictCacheLocked()
            }
        }

    private suspend fun enqueueAll(
        songs: List<SongItem>,
        preserveBlockedRequests: Boolean = false,
    ): Int {
        ready.await()
        val candidates = songs.filter { !it.isLocal && it.id.isNotBlank() }.distinctBy(SongItem::id)
        var enqueued = 0
        queueMutex.withLock {
            val queue = readQueue().toMutableList()
            candidates.forEach { song ->
                val existing = queue.firstOrNull { it.song.id == song.id }
                if (existing?.state == IosDownloadQueueState.RUNNING || existing?.state == IosDownloadQueueState.QUEUED) return@forEach
                if (preserveBlockedRequests && existing?.let { shouldKeepTrackedPlaylistRequest(it.state) } == true) return@forEach
                if (existing?.state == IosDownloadQueueState.COMPLETED && isDownloaded(song.id)) return@forEach
                if (isDownloaded(song.id)) return@forEach
                queue.removeAll { it.song.id == song.id }
                queue += IosDownloadQueueRequest(song = song, enqueuedAt = now())
                enqueued++
            }
            if (enqueued > 0) {
                writeQueue(queue)
                startProcessorLocked()
            }
        }
        return enqueued
    }

    private fun startProcessorLocked() {
        if (managerJob.isActive && processor?.isActive != true) processor = managerScope.launch { processQueue() }
    }

    private suspend fun processQueue() {
        val thisJob = currentCoroutineContext()[Job]
        try {
            while (true) {
                val next =
                    queueMutex.withLock {
                        val request =
                            readQueue().filter { it.state == IosDownloadQueueState.QUEUED }.minByOrNull { it.enqueuedAt }
                                ?: return
                        updateRequestLocked(
                            request.song.id,
                        ) { it.copy(state = IosDownloadQueueState.RUNNING, updatedAt = now(), lastError = null) }
                        val transfer = managerScope.async(start = CoroutineStart.LAZY) { downloadWithRefresh(request.song) }
                        activeTransfers[request.song.id] = transfer
                        request to transfer
                    }
                try {
                    next.second.start()
                    next.second.await()
                    queueMutex.withLock {
                        updateRequestLocked(next.first.song.id) {
                            if (it.state ==
                                IosDownloadQueueState.RUNNING
                            ) {
                                it.copy(state = IosDownloadQueueState.COMPLETED, updatedAt = now())
                            } else {
                                it
                            }
                        }
                    }
                } catch (error: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    queueMutex.withLock {
                        updateRequestLocked(next.first.song.id) {
                            if (it.state ==
                                IosDownloadQueueState.RUNNING
                            ) {
                                it.copy(state = IosDownloadQueueState.QUEUED, updatedAt = now())
                            } else {
                                it
                            }
                        }
                    }
                } catch (error: Exception) {
                    queueMutex.withLock {
                        updateRequestLocked(next.first.song.id) {
                            if (it.state == IosDownloadQueueState.RUNNING) {
                                it.copy(
                                    state = IosDownloadQueueState.FAILED,
                                    updatedAt = now(),
                                    attemptCount = it.attemptCount + 1,
                                    lastError = error.message,
                                )
                            } else {
                                it
                            }
                        }
                    }
                } finally {
                    queueMutex.withLock {
                        if (activeTransfers[next.first.song.id] == next.second) activeTransfers.remove(next.first.song.id)
                    }
                }
            }
        } finally {
            queueMutex.withLock {
                if (processor === thisJob) {
                    processor = null
                    if (readQueue().any { it.state == IosDownloadQueueState.QUEUED }) startProcessorLocked()
                }
            }
        }
    }

    private suspend fun downloadWithRefresh(song: SongItem) {
        var lastFailure: Exception? = null
        repeat(2) { attempt ->
            val resource =
                try {
                    resolvePlaybackResource(song, refresh = attempt > 0)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    lastFailure = error
                    return@repeat
                }
            try {
                saveAudio(song, resource, KIND_DOWNLOAD)
                return
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastFailure = error
            }
        }
        throw lastFailure ?: IllegalStateException("No direct audio resource available")
    }

    private suspend fun resolvePlaybackResource(
        song: SongItem,
        refresh: Boolean,
    ): PlaybackResource {
        val resolver = GlobalYouTubeRepository.streamResolver ?: error("Audio stream resolver unavailable")
        val hints =
            song
                .toContentHints()
                .copy(wantVideo = false, playbackClientOverrideId = null, sabrFirst = false)
                .withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = false)
        val quality = iosPlaybackAudioQuality(Settings.shared.audioQuality)
        return resolveIosAudioResource(quality, refresh) { requestedQuality, isRefresh ->
            if (isRefresh) {
                resolver.refresh(song.id, hints, requestedQuality, sourceSong = song)
            } else {
                resolver.resolve(song.id, hints, requestedQuality, sourceSong = song)
            }
        }
    }

    private suspend fun saveAudio(
        song: SongItem,
        resource: PlaybackResource,
        kind: String,
    ) = withContext(Dispatchers.Default) {
        storageMutex.withLock {
            require(resource.isDirectFile && !resource.isSabr) { "Resolved audio is not a downloadable file" }
            require(resource.url.startsWith("https://", ignoreCase = true)) { "Audio resource must use HTTPS" }
            ensureDirectories()
            val directory = if (kind == KIND_DOWNLOAD) downloadsDirectory else cacheDirectory
            val previous = database.dao().cachedAudio(song.id)
            if (previous?.kind == kind && isValidAudio(previous.filePath, kind) &&
                (kind != KIND_DOWNLOAD || canUseDownloadedAudio(previous, fileIsValid = true))
            ) {
                return@withLock
            }
            if (kind == KIND_CACHE && previous != null &&
                shouldKeepDownloadInsteadOfCache(previous, isValidAudio(previous.filePath, KIND_DOWNLOAD))
            ) {
                return@withLock
            }

            val id = safeAudioFileId(song.id)
            val unique = NSUUID.UUID().UUIDString
            val temporaryPath = "$directory/.$id-$unique.part"
            var finalPath: String? = null
            try {
                val (mimeType, size) = streamToFile(resource, temporaryPath)
                val storedMimeType =
                    mimeType ?: resource.mimeType
                        ?.substringBefore(';')
                        ?.trim()
                        ?.lowercase()
                require(isIosPlayableAudioMimeType(storedMimeType)) { "Resolved audio format is not supported by iOS playback" }
                val extension = audioExtension(storedMimeType)
                val publishedPath = "$directory/$id-$unique$extension"
                finalPath = publishedPath
                check(fileManager.moveItemAtPath(temporaryPath, toPath = publishedPath, error = null)) { "Could not publish audio file" }
                if (kind == KIND_DOWNLOAD) excludeFromBackup(publishedPath)
                val currentTime = now()
                replaceAudioAfterCommit(previous?.filePath, {
                    database.withDatabaseTransaction {
                        val dao = database.dao()
                        if (dao.getSongById(song.id) == null) {
                            dao.upsert(
                                SongEntity(
                                    id = song.id,
                                    title = song.canonicalTitle ?: song.title,
                                    customTitle = song.customTitle,
                                    customArtist = song.customArtist,
                                    duration = song.duration?.toInt() ?: -1,
                                    thumbnailUrl = song.thumbnail,
                                    albumId = song.album?.id,
                                    albumName = song.album?.name,
                                    explicit = song.isExplicit,
                                    explicitness = song.artworkExplicitness,
                                    year = song.year,
                                    libraryAddToken = song.libraryAddToken,
                                    libraryRemoveToken = song.libraryRemoveToken,
                                    isLocal = song.isLocal,
                                    isUploaded = song.isUploaded,
                                    isVideo = song.isVideoSong,
                                    isEpisode = song.isPodcast,
                                    uploadEntityId = song.uploadEntityId,
                                ),
                            )
                            (song.canonicalArtists ?: song.artists).forEachIndexed { index, artist ->
                                val artistId = artist.id ?: ArtistEntity.generateArtistId()
                                dao.upsert(
                                    dao.getArtistById(artistId)?.copy(
                                        name = artist.name,
                                        thumbnailUrl = artist.thumbnail ?: dao.getArtistById(artistId)?.thumbnailUrl,
                                    ) ?: ArtistEntity(
                                        id = artistId,
                                        name = artist.name,
                                        thumbnailUrl = artist.thumbnail,
                                        isLocal = artist.id == null,
                                    ),
                                )
                                dao.upsert(SongArtistMap(song.id, artistId, index))
                            }
                        }
                        val format =
                            resource.toCachedFormatEntity(
                                id = song.id,
                                mimeType = storedMimeType,
                                contentLengthBytes = resource.contentLengthBytes?.takeIf { it > 0L } ?: size,
                            )
                        if (format != null) {
                            dao.upsert(format)
                        } else {
                            dao.deleteFormat(song.id)
                        }
                        dao.upsert(
                            CachedAudioEntity(
                                songId = song.id,
                                title = song.title,
                                artist =
                                    (song.canonicalArtists ?: song.artists)
                                        .joinToString(
                                            ", ",
                                        ) { it.name }
                                        .ifBlank { song.customArtist.orEmpty() },
                                album = song.album?.name,
                                thumbnailUrl = song.thumbnail,
                                filePath = publishedPath,
                                mimeType = storedMimeType,
                                fileSize = size,
                                cachedAt = currentTime,
                                lastAccessedAt = currentTime,
                                cacheLocation = if (kind == KIND_DOWNLOAD) IOS_DOWNLOAD_LOCATION else IOS_CACHE_LOCATION,
                                kind = kind,
                            ),
                        )
                        if (kind == KIND_DOWNLOAD) {
                            dao.updateDownloadedInfo(song.id, true, Clock.System.now().toLocalDateTime(TimeZone.UTC))
                            dao.updateCachedInfo(song.id, false)
                        } else {
                            dao.updateCachedInfo(song.id, true)
                        }
                    }
                    publishedPath to Unit
                }, ::deleteManagedFile)
            } catch (error: Exception) {
                deleteManagedFile(temporaryPath)
                finalPath?.let(::deleteManagedFile)
                throw error
            }
        }
    }

    private suspend fun streamToFile(
        resource: PlaybackResource,
        path: String,
    ): Pair<String?, Long> {
        val availableBytes = availableSpace(path.substringBeforeLast('/'))
        var url = resource.url
        require(isTrustedAudioDownloadUrl(url)) { "Audio resource is not a trusted media endpoint" }
        var redirectCount = 0
        while (true) {
            var redirectTarget: String? = null
            val output =
                clientPrepare(resource, url, includeResourceHeaders = redirectCount == 0).execute { response ->
                    if (response.status.value in 300..399) {
                        val location = response.headers[HttpHeaders.Location]
                        response.bodyAsChannel().cancel(null)
                        val target =
                            location
                                ?.let { NSURL.URLWithString(it, NSURL.URLWithString(url))?.absoluteURL?.absoluteString }
                                ?: error("Audio redirect location is missing or invalid")
                        redirectTarget = target
                        return@execute null
                    }
                    check(response.status == HttpStatusCode.OK) { "Audio request failed with HTTP ${response.status.value}" }
                    val contentLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                    val expectedBytes = contentLength ?: resource.contentLengthBytes
                    if (expectedBytes != null) {
                        check(
                            expectedBytes >= MINIMUM_AUDIO_BYTES &&
                                canWriteAudioChunk(0, expectedBytes, availableBytes, STORAGE_RESERVE_BYTES),
                        ) {
                            "Audio file exceeds available storage"
                        }
                    }
                    val mimeType =
                        response.headers[HttpHeaders.ContentType]
                            ?.substringBefore(';')
                            ?.trim()
                            ?.lowercase()
                            ?.takeIf(String::isNotBlank)
                    check(fileManager.createFileAtPath(path, contents = null, attributes = null)) { "Could not create audio file" }
                    val file = NSFileHandle.fileHandleForWritingAtPath(path) ?: error("Could not open audio file")
                    val channel = response.bodyAsChannel()
                    val buffer = ByteArray(STREAM_BUFFER_BYTES)
                    var writtenBytes = 0L
                    try {
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = channel.readAvailable(buffer, 0, buffer.size)
                            if (read < 0) break
                            if (read == 0) continue
                            check(canWriteAudioChunk(writtenBytes, read.toLong(), availableBytes, STORAGE_RESERVE_BYTES)) {
                                "Audio file exceeds available storage"
                            }
                            writeChunk(file, buffer, read)
                            writtenBytes += read
                        }
                        check(isCompleteAudioDownload(writtenBytes, expectedBytes)) { "Downloaded audio is incomplete or too small" }
                    } finally {
                        channel.cancel(null)
                        file.closeFile()
                    }
                    mimeType to writtenBytes
                }
            val nextUrl = redirectTarget ?: return requireNotNull(output)
            check(canFollowAudioDownloadRedirect(redirectCount, nextUrl)) {
                "Audio redirect is untrusted or exceeded the redirect limit"
            }
            redirectCount++
            url = nextUrl
        }
    }

    private suspend fun evictCache() = withContext(Dispatchers.Default) { storageMutex.withLock { evictCacheLocked() } }

    private suspend fun evictCacheLocked() {
        val maxMb = Settings.shared.maxSongCacheSize
        if (maxMb < 0) return
        val maxBytes = maxMb.toLong() * BYTES_PER_MEGABYTE
        var used = totalAudioSize(database.dao().cachedAudioByLastAccessed(KIND_CACHE).map { audioSize(it.filePath) })
        for (entry in database.dao().cachedAudioByLastAccessed(KIND_CACHE)) {
            if (used <= maxBytes) break
            val size = audioSize(entry.filePath)
            deleteManagedFile(entry.filePath)
            database.dao().deleteCachedAudio(entry.songId)
            database.dao().updateCachedInfo(entry.songId, false)
            used = (used - size).coerceAtLeast(0L)
        }
    }

    private suspend fun updateRequestLocked(
        songId: String,
        transform: (IosDownloadQueueRequest) -> IosDownloadQueueRequest,
    ) {
        val queue = readQueue()
        val index = queue.indexOfFirst { it.song.id == songId }
        if (index >= 0) writeQueue(queue.toMutableList().also { it[index] = transform(it[index]) })
    }

    private fun readQueue(): List<IosDownloadQueueRequest> =
        runCatching {
            val encoded = Settings.shared.downloadQueueJson
            if (encoded.isBlank()) emptyList() else json.decodeFromString<List<IosDownloadQueueRequest>>(encoded)
        }.getOrDefault(emptyList())

    private fun writeQueue(queue: List<IosDownloadQueueRequest>) {
        Settings.shared.downloadQueueJson = if (queue.isEmpty()) "" else json.encodeToString(queue)
    }

    private fun ensureDirectories() {
        check(fileManager.createDirectoryAtPath(downloadsDirectory, withIntermediateDirectories = true, attributes = null, error = null)) {
            "Could not create downloads directory"
        }
        check(fileManager.createDirectoryAtPath(cacheDirectory, withIntermediateDirectories = true, attributes = null, error = null)) {
            "Could not create audio cache directory"
        }
        check(excludeFromBackup(downloadsDirectory)) { "Could not exclude downloads from iCloud backup" }
    }

    private fun excludeFromBackup(path: String): Boolean =
        NSURL.fileURLWithPath(path).setResourceValue(true, NSURLIsExcludedFromBackupKey, error = null)

    private fun availableSpace(path: String): Long {
        val value = fileManager.attributesOfFileSystemForPath(path, error = null)?.get(NSFileSystemFreeSize) as? NSNumber
        return requireNotNull(value?.longLongValue?.takeIf { it >= 0L }) { "Could not determine available storage" }
    }

    private fun isValidAudio(
        path: String,
        kind: String,
    ): Boolean =
        isManagedPath(path, if (kind == KIND_DOWNLOAD) downloadsDirectory else cacheDirectory) && audioSize(path) >= MINIMUM_AUDIO_BYTES

    private fun audioSize(path: String): Long =
        (fileManager.attributesOfItemAtPath(path, error = null)?.get(NSFileSize) as? NSNumber)?.longLongValue?.coerceAtLeast(0L)
            ?: 0L

    private fun directorySize(path: String): Long {
        val entries = fileManager.contentsOfDirectoryAtPath(path, error = null)?.filterIsInstance<String>().orEmpty()
        return totalAudioSize(entries.map { audioSize("$path/$it") })
    }

    private fun isManagedPath(
        path: String,
        directory: String,
    ): Boolean {
        if (!path.startsWith("$directory/")) return false
        val name = path.removePrefix("$directory/")
        return name.isNotBlank() && '/' !in name && name != "." && name != ".."
    }

    private fun deleteManagedFile(path: String) {
        if ((isManagedPath(path, downloadsDirectory) || isManagedPath(path, cacheDirectory)) && fileManager.fileExistsAtPath(path)) {
            fileManager.removeItemAtPath(path, error = null)
        }
    }

    private fun removePartialFiles(directory: String) {
        fileManager
            .contentsOfDirectoryAtPath(directory, error = null)
            ?.filterIsInstance<String>()
            ?.filter { it.endsWith(".part") }
            ?.forEach { fileManager.removeItemAtPath("$directory/$it", error = null) }
    }

    private fun removeDirectoryFiles(directory: String) {
        fileManager
            .contentsOfDirectoryAtPath(directory, error = null)
            ?.filterIsInstance<String>()
            ?.forEach { name -> deleteManagedFile("$directory/$name") }
    }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private fun audioExtension(mimeType: String?): String =
        when (mimeType?.substringBefore(';')?.lowercase()) {
            "audio/mp4", "audio/aac", "audio/x-m4a" -> ".m4a"
            "audio/mpeg", "audio/mp3" -> ".mp3"
            "audio/wav", "audio/x-wav" -> ".wav"
            else -> ".audio"
        }

    private fun writeChunk(
        file: NSFileHandle,
        bytes: ByteArray,
        length: Int,
    ) {
        val data = bytes.usePinned { NSData.create(it.addressOf(0), length.toULong()) }
        check(file.writeData(data, error = null)) { "Could not write audio file" }
    }

    private suspend fun clientPrepare(
        resource: PlaybackResource,
        url: String,
        includeResourceHeaders: Boolean,
    ) = httpClient.prepareGet(url) {
        if (includeResourceHeaders) resource.headers.forEach { (name, value) -> header(name, value) }
    }

    companion object {
        private const val STREAM_BUFFER_BYTES = 64 * 1024
        private const val STORAGE_RESERVE_BYTES = 16L * 1024L * 1024L
        private const val BYTES_PER_MEGABYTE = 1_048_576L
        private const val IOS_DOWNLOAD_LOCATION = "IOS_APPLICATION_SUPPORT"
        private const val IOS_CACHE_LOCATION = "IOS_CACHES"
    }
}

data class IosStorageUsage(
    val cacheBytes: Long,
    val downloadBytes: Long,
) {
    val totalBytes: Long get() = totalAudioSize(listOf(cacheBytes, downloadBytes))
}

@Serializable
private data class IosDownloadQueueRequest(
    val song: SongItem,
    val state: IosDownloadQueueState = IosDownloadQueueState.QUEUED,
    val enqueuedAt: Long,
    val updatedAt: Long = enqueuedAt,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val attemptCount: Int = 0,
    val lastError: String? = null,
)

private typealias IosDownloadQueueState = AudioDownloadState
