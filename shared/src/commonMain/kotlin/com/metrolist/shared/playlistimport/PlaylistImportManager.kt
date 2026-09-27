package com.metrolist.shared.playlistimport

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.ImportTrackMatch
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.favorites
import com.metrolist.shared.generated.resources.imported_playlist
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.state.SongLikeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

private fun uriScheme(value: String): String? = Regex("^([A-Za-z][A-Za-z0-9+.-]*):").find(value)?.groupValues?.get(1)

class PlaylistImportManager(
    private val database: MusicDatabase,
    private val repository: YouTubeRepository,
) {
    suspend fun resolveCsvTracks(
        tracks: List<CsvTrack>,
        onProgress: (resolved: Int, total: Int) -> Unit = { _, _ -> },
    ): List<SongItem> = resolveCsvTracksVerbose(tracks) { r, t, _ -> onProgress(r, t) }

    suspend fun resolveCsvTracksVerbose(
        tracks: List<CsvTrack>,
        onProgress: (resolved: Int, total: Int, currentTrack: CsvTrack?) -> Unit = { _, _, _ -> },
    ): List<SongItem> = resolveImportTracks(tracks, null, null, onProgress).map { it.second }.distinctBy(SongItem::id)

    suspend fun resolveImportTracks(
        tracks: List<CsvTrack>,
        destination: Destination?,
        provider: ImportSourceType?,
        onProgress: (resolved: Int, total: Int, currentTrack: CsvTrack?) -> Unit = { _, _, _ -> },
    ): List<Pair<CsvTrack, SongItem>> =
        coroutineScope {
            val importTracks = tracks.take(MAX_PLAYLIST_TRACKS)
            val playlist = (destination as? Destination.EXISTING)?.playlist
            val cached =
                if (playlist != null && provider != null) {
                    val matches = database.importTrackMatchDao().importTrackMatches(playlist.id, provider.name)
                    database
                        .dao()
                        .getSongsByIds(matches.map(ImportTrackMatch::songId))
                        .associateBy { it.id }
                        .let { songs ->
                            matches
                                .mapNotNull { match ->
                                    songs[match.songId]?.let { match.trackKey to it.toSongItem() }
                                }.toMap()
                        }
                } else {
                    emptyMap()
                }
            val semaphore = Semaphore(RESOLVE_CONCURRENCY)
            val progressMutex = Mutex()
            var completed = 0
            importTracks
                .map { track ->
                    async {
                        val song = cached[track.matchKey()] ?: semaphore.withPermit { resolveTrack(track) }
                        progressMutex.withLock {
                            completed++
                            onProgress(completed, importTracks.size, track)
                        }
                        song?.let { track to it }
                    }
                }.awaitAll()
                .filterNotNull()
        }

    suspend fun importResolvedTracks(
        name: String,
        matches: List<Pair<CsvTrack, SongItem>>,
        destination: Destination,
        provider: ImportSourceType?,
        onProgress: (imported: Int, total: Int, currentSong: SongItem?) -> Unit = { _, _, _ -> },
    ): Result<ImportResult> {
        val songs = matches.map { it.second }.distinctBy(SongItem::id)
        val existing = destination as? Destination.EXISTING
        val existingIds = existing?.let { database.dao().playlistSongMaps(it.playlist.id, 0).mapTo(mutableSetOf()) { map -> map.songId } }
        val newSongs =
            if (existingIds == null ||
                !existing.playlist.isEditable
            ) {
                songs
            } else {
                songs.filterNot { it.id in existingIds }
            }
        val result =
            if (songs.isNotEmpty() && newSongs.isEmpty() && existing?.playlist?.isEditable == true && name.isNotBlank()) {
                Result.success(ImportResult(existing.playlist, 0))
            } else {
                importVerbose(name, newSongs, destination, onProgress)
            }
        val playlist = result.getOrNull()?.playlist ?: (result.exceptionOrNull() as? IncompleteImportException)?.playlist
        if (provider != null && playlist != null) {
            val importedIds = database.dao().playlistSongMaps(playlist.id, 0).mapTo(mutableSetOf()) { it.songId }
            database.importTrackMatchDao().upsert(
                matches
                    .filter { it.second.id in importedIds }
                    .map { (track, song) ->
                        ImportTrackMatch(playlist.id, provider.name, track.matchKey(), song.id)
                    }.distinctBy(ImportTrackMatch::trackKey),
            )
        }
        return result
    }

    private fun CsvTrack.matchKey(): String =
        listOf(title.trim().lowercase(), artist.trim().lowercase(), directReference.orEmpty()).joinToString("\u0000")

    suspend fun loadYouTubePlaylist(
        input: String,
        fallbackTitle: String? = null,
    ): Result<Pair<String, List<SongItem>>> =
        try {
            val playlistId = parsePlaylistId(input) ?: error("Enter a valid YouTube or YouTube Music playlist URL")
            val sections = repository.getPlaylist(playlistId, applyContentFilters = false)
            val items = sections.values.flatten()
            val title =
                items.filterIsInstance<PlaylistItem>().firstOrNull()?.title ?: fallbackTitle ?: getString(Res.string.imported_playlist)
            val songs = items.filterIsInstance<SongItem>().distinctBy { it.id }
            check(songs.isNotEmpty()) { "The playlist has no importable songs" }
            Result.success(title to songs.take(MAX_PLAYLIST_TRACKS))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }

    suspend fun import(
        name: String,
        songs: List<SongItem>,
        destination: Destination,
        onProgress: (imported: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<ImportResult> = importVerbose(name, songs, destination) { imp, tot, _ -> onProgress(imp, tot) }

    suspend fun importVerbose(
        name: String,
        songs: List<SongItem>,
        destination: Destination,
        onProgress: (imported: Int, total: Int, currentSong: SongItem?) -> Unit = { _, _, _ -> },
    ): Result<ImportResult> {
        var createdRemotePlaylistId: String? = null
        var importedSongCount = 0
        var resumablePlaylist: PlaylistEntity? = null
        return try {
            if (name.isBlank()) throw ImportException(ImportErrorKey.EmptyInput)
            if (songs.isEmpty()) throw ImportException(ImportErrorKey.NoTracksToImport)
            if (destination is Destination.EXISTING && !destination.playlist.isEditable) {
                throw ImportException(ImportErrorKey.Generic)
            }
            val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
            val uniqueSongs = songs.distinctBy { it.id }
            val remoteDestination =
                destination == Destination.NewSynced ||
                    (destination is Destination.EXISTING && !destination.playlist.isLocal)
            if (remoteDestination && uniqueSongs.any(SongItem::isLocal)) {
                throw ImportException(ImportErrorKey.LocalFilesRequireLocalPlaylist)
            }

            if (destination == Destination.Favorites) {
                val playlist =
                    PlaylistEntity(
                        id = "favorites",
                        name = name.ifBlank { getString(Res.string.favorites) },
                        isLocal = true,
                    )
                resumablePlaylist = playlist
                val songsToLike =
                    uniqueSongs.filter {
                        database
                            .dao()
                            .getSongById(it.id)
                            ?.song
                            ?.liked != true
                    }

                val persistedLikes = mutableListOf<SongItem>()
                try {
                    suspend fun persistLikedSong(song: SongItem) {
                        val persisted =
                            database.useWriterConnection { connection ->
                                connection.immediateTransaction { persistSongToFavorites(song, now) }
                            }
                        if (persisted) {
                            importedSongCount++
                            persistedLikes += song
                        }
                        onProgress(importedSongCount, uniqueSongs.size, song)
                    }

                    val remoteSongs = songsToLike.filterNot(SongItem::isLocal)
                    val remoteById = remoteSongs.associateBy(SongItem::id)
                    val voteResult =
                        repository.likeVideos(remoteSongs.map(SongItem::id)) { id ->
                            remoteById[id]?.let { persistLikedSong(it) }
                        }
                    if (!voteResult.authenticated) remoteSongs.forEach { persistLikedSong(it) }
                    songsToLike.filter(SongItem::isLocal).forEach { persistLikedSong(it) }
                    val failedSongCount = if (voteResult.authenticated) remoteSongs.size - voteResult.succeededIds.size else 0
                    if (failedSongCount > 0) {
                        return Result.failure(
                            IncompleteImportException(playlist, importedSongCount, failedSongCount, null),
                        )
                    }
                    return Result.success(ImportResult(playlist, importedSongCount))
                } finally {
                    SongLikeState.appendLikes(persistedLikes)
                }
            }

            val firstThumbnail = uniqueSongs.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
            val playlist =
                when (destination) {
                    Destination.NewLocal -> {
                        PlaylistEntity(
                            name = name.trim(),
                            isLocal = true,
                            bookmarkedAt = now,
                            createdAt = now,
                            lastUpdateTime = now,
                            thumbnailUrl = firstThumbnail,
                            remoteSongCount = uniqueSongs.size,
                        )
                    }

                    Destination.NewSynced -> {
                        val remoteId = repository.createPlaylist(name).getOrThrow().removePrefix("VL")
                        createdRemotePlaylistId = remoteId
                        PlaylistEntity(
                            name = name.trim(),
                            browseId = remoteId,
                            bookmarkedAt = now,
                            createdAt = now,
                            lastUpdateTime = now,
                            isEditable = true,
                            isAutoSync = true,
                            isLocal = false,
                            thumbnailUrl = firstThumbnail,
                            remoteSongCount = uniqueSongs.size,
                        )
                    }

                    is Destination.EXISTING -> {
                        destination.playlist
                    }

                    Destination.Favorites -> {
                        error("Favorites handled above")
                    }
                }
            val remoteId = playlist.browseId?.removePrefix("VL")?.takeUnless { playlist.isLocal }
            resumablePlaylist = playlist.takeIf { remoteId != null }
            val remoteSongIds =
                if (shouldLoadRemotePlaylistSongs(remoteId, createdRemotePlaylistId)) {
                    repository.playlistSongIds(requireNotNull(remoteId)).toMutableSet()
                } else {
                    mutableSetOf()
                }
            if (remoteId == null) {
                val batchSize = 250
                uniqueSongs.chunked(batchSize).forEachIndexed { batchIndex, chunk ->
                    database.useWriterConnection { connection ->
                        connection.immediateTransaction {
                            if (batchIndex == 0) {
                                database.dao().upsert(playlist)
                            }
                            chunk.forEach { song ->
                                if (persistSong(playlist, song)) importedSongCount++
                                onProgress(importedSongCount, uniqueSongs.size, song)
                            }
                        }
                    }
                }
            } else {
                database.dao().upsert(playlist)
                var failedSongCount = 0
                var firstFailure: Throwable? = null
                uniqueSongs.forEachIndexed { index, song ->
                    if (database.dao().checkInPlaylist(playlist.id, song.id) == 0) {
                        if (remoteSongIds.add(song.id)) {
                            val addResult = addRemoteSong(remoteId, song.id)
                            if (addResult.isFailure) {
                                remoteSongIds.remove(song.id)
                                failedSongCount++
                                if (firstFailure == null) firstFailure = addResult.exceptionOrNull()
                                onProgress(importedSongCount, uniqueSongs.size, song)
                                return@forEachIndexed
                            }
                        }
                        val persisted =
                            database.useWriterConnection { connection ->
                                connection.immediateTransaction { persistSong(playlist, song) }
                            }
                        if (persisted) importedSongCount++
                    }
                    onProgress(importedSongCount, uniqueSongs.size, song)
                }
                if (failedSongCount > 0) {
                    return Result.failure(
                        IncompleteImportException(
                            playlist = playlist,
                            importedSongCount = importedSongCount,
                            failedSongCount = failedSongCount,
                            cause = firstFailure,
                        ),
                    )
                }
            }
            Result.success(ImportResult(playlist, importedSongCount))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val partial = resumablePlaylist
            Result.failure(
                if (partial != null && error !is IncompleteImportException) {
                    IncompleteImportException(
                        playlist = partial,
                        importedSongCount = importedSongCount,
                        failedSongCount = (songs.distinctBy { it.id }.size - importedSongCount).coerceAtLeast(1),
                        cause = error,
                    )
                } else {
                    error
                },
            )
        }
    }

    private suspend fun resolveTrack(track: CsvTrack): SongItem? {
        if (track.isResolvedLocalReference) {
            val uri = track.directReference ?: return null
            return SongItem(
                id = uri,
                title = track.title,
                thumbnail = null,
                artists =
                    track.artist
                        .takeIf(String::isNotBlank)
                        ?.let { listOf(ArtistTiny(null, it)) }
                        .orEmpty(),
                album = null,
                endpointParams = uri,
                isLocal = true,
            )
        }
        val searchQuery = resolutionSearchQuery(track) ?: return null
        repeat(RESOLVE_RETRIES) { attempt ->
            try {
                return track.videoId?.let { repository.getSongMetadata(it) }
                    ?: repository
                        .searchFiltered(searchQuery, SearchFilter.SONG)
                        .items
                        .filterIsInstance<SongItem>()
                        .firstOrNull()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (!shouldRetryTrackResolution(attempt)) return null
                delay((RESOLVE_RETRY_DELAY_MILLIS * (attempt + 1)).milliseconds)
            }
        }
        return null
    }

    private suspend fun addRemoteSong(
        playlistId: String,
        songId: String,
    ): Result<Unit> {
        var failure: Result<Unit> = repository.addToPlaylist(playlistId, songId)
        repeat(REMOTE_ADD_RETRIES) { attempt ->
            if (failure.isSuccess) return failure
            val remoteSongIds =
                try {
                    Result.success(repository.playlistSongIds(playlistId))
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Result.failure(error)
                }
            if (remoteSongIds.getOrNull()?.contains(songId) == true) return Result.success(Unit)
            if (!shouldRetryRemoteAdd(attempt, remoteSongIds.isSuccess)) return failure
            delay((REMOTE_ADD_RETRY_DELAY_MILLIS * (attempt + 1)).milliseconds)
            failure = repository.addToPlaylist(playlistId, songId)
        }
        return failure
    }

    private suspend fun persistSong(
        playlist: PlaylistEntity,
        song: SongItem,
    ): Boolean {
        val dao = database.dao()
        if (dao.checkInPlaylist(playlist.id, song.id) > 0) return false
        if (dao.getSongById(song.id) == null) {
            dao.upsert(song.toEntity())
            song.artists.forEachIndexed { artistIndex, artist ->
                val artistId = artist.id ?: ArtistEntity.generateArtistId()
                if (dao.getArtistById(artistId) == null) {
                    dao.upsert(
                        ArtistEntity(id = artistId, name = artist.name, thumbnailUrl = artist.thumbnail, isLocal = artist.id == null),
                    )
                }
                dao.upsert(SongArtistMap(song.id, artistId, artistIndex))
            }
        }
        val nextPosition = dao.playlistSongMaps(playlist.id, 0).maxOfOrNull { it.position }?.plus(1) ?: 0
        dao.insert(PlaylistSongMap(playlistId = playlist.id, songId = song.id, position = nextPosition))
        dao.updatePlaylistLastUpdated(playlist.id)
        return true
    }

    private suspend fun persistSongToFavorites(
        song: SongItem,
        now: LocalDateTime,
    ): Boolean {
        val dao = database.dao()
        val existing = dao.getSongById(song.id)?.song
        if (existing?.liked == true) return false
        val entity =
            existing?.copy(
                title = song.title,
                duration = song.duration?.toInt() ?: existing.duration,
                thumbnailUrl = song.thumbnail ?: existing.thumbnailUrl,
                albumId = song.album?.id ?: existing.albumId,
                albumName = song.album?.name ?: existing.albumName,
                explicit = song.isExplicit,
                explicitness = song.artworkExplicitness,
                inLibrary = now,
                liked = true,
                likedDate = now,
                isLocal = song.isLocal,
            ) ?: song.toEntity().copy(
                inLibrary = now,
                liked = true,
                likedDate = now,
            )
        dao.upsert(entity)
        song.artists.forEachIndexed { artistIndex, artist ->
            val artistId = artist.id ?: ArtistEntity.generateArtistId()
            if (dao.getArtistById(artistId) == null) {
                dao.upsert(
                    ArtistEntity(id = artistId, name = artist.name, thumbnailUrl = artist.thumbnail, isLocal = artist.id == null),
                )
            }
            dao.upsert(SongArtistMap(song.id, artistId, artistIndex))
        }
        return true
    }

    sealed interface Destination {
        data object NewLocal : Destination

        data object NewSynced : Destination

        data object Favorites : Destination

        data class EXISTING(
            val playlist: PlaylistEntity,
        ) : Destination
    }

    data class ImportResult(
        val playlist: PlaylistEntity,
        val importedSongCount: Int,
    )

    class IncompleteImportException(
        val playlist: PlaylistEntity,
        val importedSongCount: Int,
        val failedSongCount: Int,
        cause: Throwable?,
    ) : Exception(cause?.message, cause)

    data class CsvTrack(
        val title: String,
        val artist: String,
        val videoId: String?,
        val directReference: String? = null,
        val isResolvedLocalReference: Boolean = false,
    )

    companion object {
        const val MAX_CSV_CHARACTERS = 50 * 1024 * 1024
        const val MAX_PLAYLIST_TRACKS = 100_000
        private const val RESOLVE_CONCURRENCY = 4
        private const val RESOLVE_RETRIES = 3
        private const val RESOLVE_RETRY_DELAY_MILLIS = 500L
        private const val REMOTE_ADD_RETRIES = 2
        private const val REMOTE_ADD_RETRY_DELAY_MILLIS = 500L

        internal fun shouldRetryTrackResolution(attempt: Int): Boolean = attempt < RESOLVE_RETRIES - 1

        internal fun shouldRetryRemoteAdd(
            attempt: Int,
            verificationSucceeded: Boolean,
        ): Boolean = verificationSucceeded && attempt < REMOTE_ADD_RETRIES

        internal fun shouldLoadRemotePlaylistSongs(
            remoteId: String?,
            createdRemotePlaylistId: String?,
        ): Boolean = remoteId != null && createdRemotePlaylistId == null

        fun parsePlaylistId(input: String): String? {
            val trimmed = input.trim()
            val fromQuery = Regex("[?&]list=([^&#]+)").find(trimmed)?.groupValues?.get(1)
            return (fromQuery ?: trimmed.takeIf { it.matches(Regex("[A-Za-z0-9_-]{10,}")) })?.removePrefix("VL")
        }

        fun isLocalReference(input: String): Boolean {
            val value = input.trim()
            if (value.startsWith("//") || value.startsWith("\\\\") || value.startsWith("/") || value.startsWith("\\")) {
                return true
            }
            if (value.length >= 3 && value[0].isLetter() && value[1] == ':' && value[2] in setOf('\\', '/')) return true
            val scheme = uriScheme(value)
            return scheme == null || scheme.equals("file", ignoreCase = true)
        }

        internal fun resolutionSearchQuery(track: CsvTrack): String? {
            if (
                track.directReference != null &&
                (isLocalReference(track.directReference) || track.title.isBlank() || track.artist.isBlank())
            ) {
                return null
            }
            return listOf(track.title, track.artist).filter(String::isNotBlank).joinToString(" ")
        }

        fun parseCsv(
            text: String,
            resolveLocalReference: (String) -> String? = { null },
        ): List<CsvTrack> {
            require(text.length <= MAX_CSV_CHARACTERS) { "CSV file is too large" }
            val rows = parseRows(text).filter { row -> row.any(String::isNotBlank) }
            if (rows.isEmpty()) return emptyList()
            val headers = rows.first().map { it.trim().lowercase() }
            val titleIndex = headers.indexOfFirst { it in setOf("title", "track", "track name", "song", "song title", "name") }
            val artistIndex = headers.indexOfFirst { it in setOf("artist", "artists", "artist name", "artist names") }
            val idIndex = headers.indexOfFirst { it in setOf("video id", "videoid", "youtube id", "url", "uri", "link") }
            val hasHeader = titleIndex >= 0 || artistIndex >= 0 || idIndex >= 0
            val effectiveTitleIndex = titleIndex.takeIf { it >= 0 } ?: 0
            val effectiveArtistIndex = artistIndex.takeIf { it >= 0 } ?: 1
            return rows
                .drop(if (hasHeader) 1 else 0)
                .take(MAX_PLAYLIST_TRACKS)
                .mapNotNull { row ->
                    val title = row.getOrNull(effectiveTitleIndex)?.trim().orEmpty()
                    val artist = row.getOrNull(effectiveArtistIndex)?.trim().orEmpty()
                    val rawId = row.getOrNull(idIndex)?.trim().orEmpty()
                    if (title.isBlank() && rawId.isBlank()) return@mapNotNull null
                    val videoId = parseVideoId(rawId)
                    val resolvedLocal = rawId.takeIf { videoId == null }?.let(resolveLocalReference)
                    val directReference =
                        when {
                            resolvedLocal != null -> resolvedLocal
                            videoId == null && rawId.looksLikeDirectReference() -> rawId
                            else -> null
                        }
                    CsvTrack(title, artist, videoId, directReference, resolvedLocal != null)
                }
        }

        private fun parseVideoId(input: String): String? = UniversalPlaylistParser.extractVideoId(input)

        private fun String.looksLikeDirectReference(): Boolean =
            startsWith(".") || startsWith("/") || startsWith("\\") || contains('/') || contains('\\') ||
                uriScheme(this) != null

        private fun parseRows(text: String): List<List<String>> {
            val rows = mutableListOf<MutableList<String>>()
            var row = mutableListOf<String>()
            val cell = StringBuilder()
            var quoted = false
            var index = 0
            while (index < text.length) {
                val character = text[index]
                when {
                    character == '"' && quoted && text.getOrNull(index + 1) == '"' -> {
                        cell.append('"')
                        index++
                    }

                    character == '"' -> {
                        quoted = !quoted
                    }

                    character == ',' && !quoted -> {
                        row += cell.toString()
                        cell.clear()
                    }

                    (character == '\n' || character == '\r') && !quoted -> {
                        if (character == '\r' && text.getOrNull(index + 1) == '\n') index++
                        row += cell.toString()
                        rows += row
                        row = mutableListOf()
                        cell.clear()
                    }

                    else -> {
                        cell.append(character)
                    }
                }
                index++
            }
            if (cell.isNotEmpty() || row.isNotEmpty()) {
                row += cell.toString()
                rows += row
            }
            return rows
        }
    }
}

private fun SongItem.toEntity() =
    SongEntity(
        id = id,
        title = title,
        duration = duration?.toInt() ?: -1,
        thumbnailUrl = thumbnail,
        albumId = album?.id,
        albumName = album?.name,
        explicit = isExplicit,
        explicitness = artworkExplicitness,
        libraryAddToken = libraryAddToken,
        libraryRemoveToken = libraryRemoveToken,
        isUploaded = isUploaded,
        isLocal = isLocal,
        uploadEntityId = uploadEntityId,
        isVideo = isVideoType(musicVideoType),
        isEpisode = musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
    )
