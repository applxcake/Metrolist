package com.metrolist.shared.viewmodels

import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.AlbumArtistMap
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.preserveKnownPlaylistEditability
import com.metrolist.shared.db.refreshHistoryPlaylists
import com.metrolist.shared.db.syncRemotePlaylists
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.librarySearchKey
import com.metrolist.shared.playlist.LibraryDeletionTracker
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

const val LIBRARY_REFRESH_TTL_MILLIS = 5 * 60 * 1000L
const val LIBRARY_SEARCH_DEBOUNCE_MILLIS = 300L
const val LIBRARY_CONTENT_SEARCH_LIMIT = 500

fun shouldRefreshLibrary(
    nowEpochMillis: Long,
    lastRefreshEpochMillis: Long,
): Boolean = lastRefreshEpochMillis <= 0L || nowEpochMillis - lastRefreshEpochMillis >= LIBRARY_REFRESH_TTL_MILLIS

fun mergeLibraryItems(
    local: List<YTItem>,
    remote: List<YTItem>,
    downloadedKeys: Set<String> = emptySet(),
): List<YTItem> {
    val localByKey = local.associateBy(::libraryItemKey)
    return (remote + local)
        .distinctBy(::libraryItemKey)
        .map { item -> item.withLibraryMetadata(localByKey[libraryItemKey(item)]).withDownloadedState(downloadedKeys) }
}

// Account playlists and albums are not bookmarked locally, so they only match by their downloaded collection key.
private fun YTItem.withDownloadedState(downloadedKeys: Set<String>): YTItem =
    when {
        this is PlaylistItem && !isDownloaded && "playlist:${id.removePrefix("VL")}" in downloadedKeys -> copy(isDownloaded = true)
        this is AlbumItem && !isDownloaded && "album:$id" in downloadedKeys -> copy(isDownloaded = true)
        else -> this
    }

private fun YTItem.withLibraryMetadata(local: YTItem?): YTItem =
    when {
        this is ArtistItem && local is ArtistItem -> {
            copy(
                songCount = local.songCount ?: songCount,
                playtime = local.playtime ?: playtime,
                libraryAddedAt = local.libraryAddedAt,
                libraryUpdatedAt = local.libraryUpdatedAt,
            )
        }

        this is AlbumItem && local is AlbumItem -> {
            copy(
                artists = artists.ifEmpty { local.artists },
                isDownloaded = local.isDownloaded,
                songCount = local.songCount ?: songCount,
                duration = local.duration ?: duration,
                playtime = local.playtime ?: playtime,
                libraryAddedAt = local.libraryAddedAt,
                libraryUpdatedAt = local.libraryUpdatedAt,
            )
        }

        this is PlaylistItem && local is PlaylistItem -> {
            copy(
                isDownloaded = local.isDownloaded,
                author = author ?: local.author,
                songCount = local.songCount ?: songCount,
                playtime = local.playtime ?: playtime,
                libraryAddedAt = local.libraryAddedAt,
                libraryUpdatedAt = local.libraryUpdatedAt,
            )
        }

        this is PodcastItem && local is PodcastItem -> {
            copy(
                libraryAddedAt = local.libraryAddedAt,
                libraryUpdatedAt = local.libraryUpdatedAt,
            )
        }

        else -> {
            this
        }
    }

@OptIn(FlowPreview::class)
class LibraryViewModel(
    private val scope: CoroutineScope,
    private val database: MusicDatabase? = null,
    private val downloadedSongIds: Flow<Set<String>>? = null,
) {
    private val _uiState = MutableStateFlow(LibraryUiState(isLoading = database != null))
    private var downloadedKeys: Set<String> = emptySet()
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    val presentation = LibraryPresentation()
    private val localReloads = Channel<Unit>(Channel.CONFLATED)
    private val searchQuery = MutableStateFlow("")
    private val _contentMatchedSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val contentMatchedSongs: StateFlow<List<SongItem>> = _contentMatchedSongs.asStateFlow()
    private var hasRefreshedAfterHomeLoaded = false
    private var refreshInProgress = false
    private var pendingRefresh = false
    private var refreshGeneration = 0L
    private var playlistDeletionVersion = 0L
    private var cachedRemoteItems: List<YTItem> = emptyList()

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun onItemDeleted(item: YTItem) {
        if (item is PlaylistItem) {
            onPlaylistDeleted(item.id)
            return
        }
        val key = libraryItemKey(item)
        cachedRemoteItems = cachedRemoteItems.filterNot { libraryItemKey(it) == key }
        _uiState.update { current ->
            current.copy(items = current.items.filterNot { libraryItemKey(it) == key })
        }
    }

    fun onPlaylistDeleted(id: String) {
        playlistDeletionVersion++
        val normalizedId = id.removePrefix("VL")
        cachedRemoteItems =
            cachedRemoteItems.filterNot {
                it is PlaylistItem && it.id.removePrefix("VL") == normalizedId
            }
        _uiState.update { current ->
            current.copy(
                items =
                    current.items.filterNot {
                        it is PlaylistItem && it.id.removePrefix("VL") == normalizedId
                    },
            )
        }
    }

    init {
        scope.launch {
            localReloads.receiveAsFlow().debounce(100.milliseconds).collect { loadLocal() }
        }
        scope.launch {
            val accountKey = currentLibraryAccountKey()
            val cachedAccount = Settings.shared.lastLibraryRefreshAccount
            val accountChanged = cachedAccount.isNotBlank() && cachedAccount != accountKey
            if (!accountChanged) {
                localReloads.trySend(Unit)
            } else {
                LibraryDeletionTracker.clear()
                cachedRemoteItems = emptyList()
                Settings.shared.lastLibraryRefreshEpoch = 0L
                _uiState.update { it.copy(isLoading = true, items = emptyList()) }
            }
            if (cachedAccount.isBlank()) Settings.shared.lastLibraryRefreshAccount = accountKey
            refresh(force = accountChanged)
        }
        scope.launch {
            PodcastLibrary.libraryChanges.collect {
                localReloads.trySend(Unit)
            }
        }
        scope.launch {
            database?.dao()?.allPlaylists()?.distinctUntilChanged()?.collect {
                localReloads.trySend(Unit)
            }
        }
        scope.launch {
            val dao = database?.dao() ?: return@launch
            if (downloadedSongIds == null) {
                dao.downloadedCollectionKeys().distinctUntilChanged().collect { localReloads.trySend(Unit) }
            } else {
                downloadedSongIds.collectLatest { ids ->
                    dao.downloadedCollectionKeys(ids.toList()).distinctUntilChanged().collect { localReloads.trySend(Unit) }
                }
            }
        }
        scope.launch {
            snapshotFlow { Settings.shared.historyPlaylistsEnabled }
                .drop(1)
                .collect { localReloads.trySend(Unit) }
        }
        scope.launch {
            searchQuery
                .debounce(LIBRARY_SEARCH_DEBOUNCE_MILLIS.milliseconds)
                .distinctUntilChanged()
                .collectLatest { query ->
                    _contentMatchedSongs.value =
                        database?.let { contentMatchedSongs(it, query) }.orEmpty()
                }
        }
    }

    fun refresh(force: Boolean = true) {
        val accountKey = currentLibraryAccountKey()
        val accountChanged = Settings.shared.lastLibraryRefreshAccount.let { it.isNotBlank() && it != accountKey }
        if (refreshInProgress) {
            if (accountChanged) _uiState.update { it.copy(items = emptyList(), isLoading = true, isRefreshing = false) }
            if (force || accountChanged) pendingRefresh = true
            return
        }
        if (accountChanged) {
            LibraryDeletionTracker.clear()
            Settings.shared.lastLibraryRefreshEpoch = 0L
            _uiState.update { it.copy(items = emptyList(), isLoading = true) }
        }
        if (!force && !accountChanged &&
            !shouldRefreshLibrary(Clock.System.now().toEpochMilliseconds(), Settings.shared.lastLibraryRefreshEpoch)
        ) {
            return
        }
        refreshInProgress = true
        val generation = ++refreshGeneration
        val deletionVersion = playlistDeletionVersion
        scope.launch {
            _uiState.update { it.copy(isLoading = it.items.isEmpty(), isRefreshing = it.items.isNotEmpty(), error = null) }
            try {
                val repository = GlobalYouTubeRepository.instance
                val canReconcile = repository.canManagePlaylists()
                val musicResult = repository.getCompleteLibraryItemsResult()
                val podcastsResult =
                    runCatching {
                        if (canReconcile) repository.getLibraryPodcastsForSync() else repository.getLibraryPodcasts()
                    }
                val episodesResult =
                    runCatching {
                        if (canReconcile) repository.getSavedEpisodesForSync() else repository.getSavedEpisodes()
                    }
                if (musicResult.items.isEmpty() && podcastsResult.isFailure && episodesResult.isFailure) {
                    throw podcastsResult.exceptionOrNull() ?: episodesResult.exceptionOrNull()
                        ?: IllegalStateException("Library refresh failed")
                }
                val podcasts = podcastsResult.getOrDefault(emptyList())
                val episodes = episodesResult.getOrDefault(emptyList())
                if (generation != refreshGeneration || currentLibraryAccountKey() != accountKey) {
                    pendingRefresh = true
                    return@launch
                }
                val musicItems =
                    database?.preserveKnownPlaylistEditability(
                        musicResult.items,
                        musicResult.unresolvedPlaylistEditabilityIds,
                    ) ?: musicResult.items
                val resolvedMusicItems = repository.resolveMissingPlaylistCounts(musicItems)
                val remote =
                    (resolvedMusicItems + podcasts + episodes)
                        .let(LibraryDeletionTracker::filterDeleted)
                        .distinctBy(::libraryItemKey)
                if (generation != refreshGeneration || currentLibraryAccountKey() != accountKey) {
                    pendingRefresh = true
                    return@launch
                }
                val completeRefresh = musicResult.complete && podcastsResult.isSuccess && episodesResult.isSuccess
                if (canReconcile && completeRefresh) {
                    val allRemoteKeys = (resolvedMusicItems + podcasts + episodes).mapTo(mutableSetOf(), ::libraryItemKey)
                    LibraryDeletionTracker.reconcile(allRemoteKeys)
                }
                database?.let { synchronizeRemote(it, remote, podcasts, episodes, reconcile = canReconcile && completeRefresh) }
                if (generation != refreshGeneration || currentLibraryAccountKey() != accountKey) {
                    pendingRefresh = true
                    return@launch
                }
                val hydratedRemote = database?.let { hydrateSongLibraryTimestamps(it, remote) } ?: remote
                val loadedLocal = database?.let { loadLocalItemsWithHistory(it) }.orEmpty().let(LibraryDeletionTracker::filterDeleted)
                val currentRemote = hydratedRemote.let(LibraryDeletionTracker::filterDeleted)
                val local =
                    if ((canReconcile && completeRefresh) || accountChanged) {
                        filterReconciledLocalItems(loadedLocal, currentRemote)
                    } else {
                        loadedLocal
                    }
                if (!publishRefreshedItems(mergeLibraryItems(local, currentRemote, downloadedKeys), deletionVersion)) {
                    pendingRefresh = true
                    return@launch
                }
                cachedRemoteItems = currentRemote
                Settings.shared.lastLibraryRefreshEpoch = Clock.System.now().toEpochMilliseconds()
                Settings.shared.lastLibraryRefreshAccount = accountKey
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = e.message) }
            } finally {
                refreshInProgress = false
                if (pendingRefresh || currentLibraryAccountKey() != accountKey) {
                    pendingRefresh = false
                    refresh(force = true)
                }
            }
        }
    }

    fun refreshAfterHomeLoaded() {
        if (!hasRefreshedAfterHomeLoaded) {
            hasRefreshedAfterHomeLoaded = true
            refresh(force = false)
        }
    }

    internal fun publishRefreshedItems(
        items: List<YTItem>,
        deletionVersion: Long,
    ): Boolean {
        if (deletionVersion != playlistDeletionVersion) return false
        _uiState.value = LibraryUiState(items = LibraryDeletionTracker.filterDeleted(items))
        return true
    }

    private suspend fun loadLocal() {
        val deletionVersion = playlistDeletionVersion
        val local = database?.let { loadLocalItemsWithHistory(it) }.orEmpty().let(LibraryDeletionTracker::filterDeleted)
        if (deletionVersion != playlistDeletionVersion) return
        _uiState.update { current ->
            val items =
                if (cachedRemoteItems.isNotEmpty()) {
                    mergeLibraryItems(local, cachedRemoteItems.let(LibraryDeletionTracker::filterDeleted), downloadedKeys)
                } else {
                    local
                }
            current.copy(items = items, isLoading = false)
        }
    }

    private suspend fun loadLocalItemsWithHistory(database: MusicDatabase): List<YTItem> =
        withContext(Dispatchers.Default) {
            database.refreshHistoryPlaylists()
            loadLocalItems(database)
        }

    internal suspend fun loadLocalItems(database: MusicDatabase): List<YTItem> {
        val dao = database.dao()
        val autoPlaylistIds =
            buildSet {
                add(PlaylistEntity.LIKED_PLAYLIST_ID)
                add(PlaylistEntity.DOWNLOADED_PLAYLIST_ID)
                if (!Settings.shared.historyPlaylistsEnabled) {
                    add(PlaylistEntity.WEEKLY_MOST_PLAYLIST_ID)
                    add(PlaylistEntity.MONTHLY_MOST_PLAYLIST_ID)
                }
            }
        val playlistEntities =
            dao
                .allPlaylists()
                .first()
                .filter { entity ->
                    entity.id !in autoPlaylistIds && (entity.bookmarkedAt != null || entity.isLocal)
                }
        downloadedKeys =
            (
                downloadedSongIds?.first()?.let { dao.downloadedCollectionKeys(it.toList()) }
                    ?: dao.downloadedCollectionKeys()
            ).first().toSet()
        val playlistStats =
            playlistEntities
                .takeIf { it.isNotEmpty() }
                ?.let { dao.playlistLibraryStats(it.map(PlaylistEntity::id)) }
                .orEmpty()
                .associateBy { it.playlistId }
        val previews =
            playlistEntities
                .filter { it.isLocal || it.browseId == null }
                .map { it.id }
                .let { dao.playlistPreviewThumbnails(it) }
                .groupBy({ it.playlistId }, { it.thumbnailUrl })
        val playlists =
            playlistEntities.map { entity ->
                val stats = playlistStats[entity.id]
                PlaylistItem(
                    id = entity.browseId ?: entity.id,
                    isDownloaded = "playlist:${entity.browseId ?: entity.id}" in downloadedKeys,
                    title = entity.name,
                    thumbnail = entity.customThumbnailUrl ?: entity.thumbnailUrl,
                    author = if (entity.isLocal || entity.browseId == null) "You" else null,
                    songCount =
                        if (entity.isLocal || entity.browseId == null) {
                            stats?.songCount?.toString()
                        } else {
                            (
                                entity.remoteSongCount?.takeIf { it > 0 }
                                    ?: stats?.songCount?.takeIf { it > 0 }
                                    ?: entity.remoteSongCount
                            )?.toString()
                        },
                    playtime = stats?.playtime,
                    libraryAddedAt = (entity.bookmarkedAt ?: entity.createdAt).toEpochMilliseconds(),
                    libraryUpdatedAt = entity.lastUpdateTime.toEpochMilliseconds(),
                    playEndpointParams = entity.playEndpointParams,
                    radioEndpointParams = entity.radioEndpointParams,
                    isEditable = entity.isEditable,
                    description = entity.description,
                    isLocal = entity.isLocal || entity.browseId == null,
                    artworkThumbnails =
                        previews[entity.id].orEmpty(),
                    customThumbnail = entity.customThumbnailUrl,
                )
            }
        val episodes =
            dao.savedPodcastEpisodesByCreateDateAsc().first().asReversed().map { song ->
                EpisodeItem(
                    id = song.song.id,
                    title = song.song.title,
                    thumbnail = song.song.thumbnailUrl,
                    author = song.orderedArtists.firstOrNull()?.let { ArtistTiny(it.id, it.name, it.thumbnailUrl) },
                    duration =
                        song.song.duration
                            .takeIf { it > 0 }
                            ?.toLong(),
                    podcastId = song.song.albumId,
                    saved = true,
                    libraryAddedAt = song.song.inLibrary.toEpochMilliseconds(),
                    libraryUpdatedAt = song.song.inLibrary.toEpochMilliseconds(),
                )
            }
        val artists =
            dao.artistsBookmarkedByCreateDateAsc().first().map {
                ArtistItem(
                    id = it.artist.id,
                    title = it.artist.name,
                    channelId = it.artist.channelId,
                    thumbnail = it.artist.thumbnailUrl,
                    isSubscribed = true,
                    songCount = it.songCount,
                    playtime = it.timeListened,
                    libraryAddedAt = it.artist.bookmarkedAt.toEpochMilliseconds(),
                    libraryUpdatedAt = it.artist.lastUpdateTime.toEpochMilliseconds(),
                )
            }
        val albums =
            dao.albumsLikedByCreateDateAsc().first().map {
                AlbumItem(
                    id = it.album.id,
                    isDownloaded = "album:${it.album.id}" in downloadedKeys,
                    title = it.album.title,
                    thumbnail = it.album.thumbnailUrl,
                    artists =
                        it.artists.map { artist ->
                            ArtistTiny(artist.id.takeUnless { artist.isLocal }, artist.name, artist.thumbnailUrl)
                        },
                    year = it.album.year?.toString(),
                    playlistId = it.album.playlistId,
                    isExplicit = it.album.explicit,
                    songCount = it.album.songCount.takeIf { count -> count > 0 },
                    duration =
                        it.album.duration
                            .takeIf { duration -> duration > 0 }
                            ?.toLong(),
                    playtime = it.timeListened,
                    libraryAddedAt = it.album.bookmarkedAt.toEpochMilliseconds(),
                    libraryUpdatedAt = it.album.lastUpdateTime.toEpochMilliseconds(),
                )
            }
        val podcasts =
            dao.subscribedPodcasts().first().map {
                PodcastItem(
                    it.id,
                    it.title,
                    it.thumbnailUrl,
                    author = it.author,
                    channelId = it.channelId,
                    libraryAddedAt = it.bookmarkedAt.toEpochMilliseconds(),
                    libraryUpdatedAt = it.lastUpdateTime.toEpochMilliseconds(),
                )
            }
        return (playlists + episodes + artists + albums + podcasts).distinctBy(::libraryItemKey)
    }

    private suspend fun synchronizeRemote(
        database: MusicDatabase,
        items: List<YTItem>,
        podcasts: List<PodcastItem>,
        episodes: List<EpisodeItem>,
        reconcile: Boolean,
    ) {
        val dao = database.dao()
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        PodcastLibrary.synchronize(database, podcasts, episodes)
        database.syncRemotePlaylists(items.filterIsInstance<PlaylistItem>())
        for (item in items) {
            when (item) {
                is PlaylistItem -> {
                    continue
                }

                is SongItem -> {
                    val existing = dao.getSongById(item.id)?.song
                    dao.upsert(
                        existing?.copy(
                            title = item.title,
                            duration = item.duration?.toInt() ?: existing.duration,
                            thumbnailUrl = item.thumbnail ?: existing.thumbnailUrl,
                            albumId = item.album?.id ?: existing.albumId,
                            albumName = item.album?.name ?: existing.albumName,
                            explicit = item.isExplicit,
                            explicitness = item.artworkExplicitness,
                            inLibrary = existing.inLibrary ?: now,
                            libraryAddToken = item.libraryAddToken,
                            libraryRemoveToken = item.libraryRemoveToken,
                            isUploaded = existing.isUploaded || item.isUploaded,
                            isLocal = item.isLocal,
                            uploadEntityId = item.uploadEntityId ?: existing.uploadEntityId,
                        ) ?: SongEntity(
                            id = item.id,
                            title = item.title,
                            duration = item.duration?.toInt() ?: -1,
                            thumbnailUrl = item.thumbnail,
                            albumId = item.album?.id,
                            albumName = item.album?.name,
                            explicit = item.isExplicit,
                            explicitness = item.artworkExplicitness,
                            inLibrary = now,
                            libraryAddToken = item.libraryAddToken,
                            libraryRemoveToken = item.libraryRemoveToken,
                            isUploaded = item.isUploaded,
                            isLocal = item.isLocal,
                            uploadEntityId = item.uploadEntityId,
                        ),
                    )
                    item.artists.forEachIndexed { index, artist ->
                        val artistId = artist.id ?: return@forEachIndexed
                        val old = dao.getArtistById(artistId)
                        dao.upsert(
                            old?.copy(name = artist.name, thumbnailUrl = artist.thumbnail ?: old.thumbnailUrl)
                                ?: ArtistEntity(artistId, artist.name, artist.thumbnail),
                        )
                        dao.upsert(SongArtistMap(item.id, artistId, index))
                    }
                }

                is ArtistItem -> {
                    val old = dao.getArtistById(item.id)
                    dao.upsert(
                        old?.copy(
                            name = item.title,
                            thumbnailUrl = item.thumbnail ?: old.thumbnailUrl,
                            bookmarkedAt =
                                old.bookmarkedAt ?: now,
                        )
                            ?: ArtistEntity(item.id, item.title, item.thumbnail, bookmarkedAt = now),
                    )
                }

                is AlbumItem -> {
                    val old = dao.album(item.id).first()?.album
                    dao.upsert(
                        old?.copy(
                            playlistId = item.playlistId,
                            title = item.title,
                            year = item.year?.toIntOrNull(),
                            thumbnailUrl = item.thumbnail ?: old.thumbnailUrl,
                            explicit = item.isExplicit,
                            bookmarkedAt = old.bookmarkedAt ?: now,
                        ) ?: AlbumEntity(
                            id = item.id,
                            playlistId = item.playlistId,
                            title = item.title,
                            year = item.year?.toIntOrNull(),
                            thumbnailUrl = item.thumbnail,
                            songCount = 0,
                            duration = 0,
                            explicit = item.isExplicit,
                            bookmarkedAt = now,
                        ),
                    )
                    item.artists.forEachIndexed { index, artist ->
                        val artistId = artist.id?.takeIf(String::isNotBlank) ?: "LA:${item.id}:$index"
                        val existingArtist = dao.getArtistById(artistId)
                        dao.upsert(
                            existingArtist?.copy(name = artist.name, thumbnailUrl = artist.thumbnail ?: existingArtist.thumbnailUrl)
                                ?: ArtistEntity(artistId, artist.name, artist.thumbnail, isLocal = artist.id.isNullOrBlank()),
                        )
                        dao.upsert(AlbumArtistMap(item.id, artistId, index))
                    }
                }

                is PodcastItem, is EpisodeItem, is BrowseItem -> {}
            }
        }
        if (reconcile) {
            val previousRemoteKeys =
                runCatching {
                    Json.decodeFromString<Set<String>>(Settings.shared.lastRemoteLibraryItemKeysJson)
                }.getOrDefault(emptySet())
            val previousPendingRemovals =
                runCatching {
                    Json.decodeFromString<Set<String>>(Settings.shared.pendingRemoteLibraryRemovalKeysJson)
                }.getOrDefault(emptySet())
            val currentRemoteKeys = items.mapTo(mutableSetOf(), ::libraryItemKey)
            val absentRemoteKeys = previousRemoteKeys - currentRemoteKeys
            val confirmedRemovals = absentRemoteKeys intersect previousPendingRemovals
            val remotePlaylistIds = items.filterIsInstance<PlaylistItem>().mapTo(mutableSetOf()) { it.id.removePrefix("VL") }
            dao.allPlaylists().first().forEach { playlist ->
                val remoteId = playlist.browseId?.removePrefix("VL")
                if (!playlist.isLocal && playlist.bookmarkedAt != null && remoteId != null &&
                    "playlist:$remoteId" in confirmedRemovals && remoteId !in remotePlaylistIds
                ) {
                    dao.update(playlist.copy(bookmarkedAt = null))
                }
            }

            val remoteSongIds = items.filterIsInstance<SongItem>().mapTo(mutableSetOf()) { it.id }
            remoteSongIds += episodes.map { it.id }
            dao.songsByCreateDateAsc().first().forEach { song ->
                val key = if (song.song.isEpisode) "episode:${song.song.id}" else "song:${song.song.id}"
                if (!song.song.isLocal && !song.song.isUploaded && key in confirmedRemovals && song.song.id !in remoteSongIds) {
                    dao.inLibrary(song.song.id, null)
                }
            }

            val remoteArtistIds = items.filterIsInstance<ArtistItem>().mapTo(mutableSetOf()) { it.id }
            dao.artistsBookmarkedByCreateDateAsc().first().forEach { artist ->
                if ("artist:${artist.artist.id}" in confirmedRemovals && artist.artist.id !in remoteArtistIds) {
                    dao.upsert(artist.artist.copy(bookmarkedAt = null))
                }
            }

            val remoteAlbumIds = items.filterIsInstance<AlbumItem>().mapTo(mutableSetOf()) { it.id }
            dao.albumsLikedByCreateDateAsc().first().forEach { album ->
                if ("album:${album.album.id}" in confirmedRemovals && album.album.id !in remoteAlbumIds) {
                    dao.upsert(album.album.copy(bookmarkedAt = null))
                }
            }

            val remotePodcastIds = podcasts.mapTo(mutableSetOf()) { it.id }
            dao.subscribedPodcasts().first().forEach { podcast ->
                if ("podcast:${podcast.id}" in confirmedRemovals && podcast.id !in remotePodcastIds) {
                    dao.upsert(podcast.copy(bookmarkedAt = null))
                }
            }
            Settings.shared.lastRemoteLibraryItemKeysJson =
                Json.encodeToString((previousRemoteKeys - confirmedRemovals) + currentRemoteKeys)
            Settings.shared.pendingRemoteLibraryRemovalKeysJson = Json.encodeToString(absentRemoteKeys - confirmedRemovals)
        }
    }

    data class LibraryUiState(
        val items: List<YTItem> = emptyList(),
        val isLoading: Boolean = false,
        val isRefreshing: Boolean = false,
        val error: String? = null,
    )
}

internal fun libraryAccountKey(
    dataSyncId: String,
    accountEmail: String,
    authUser: String,
): String = "${dataSyncId.ifBlank { accountEmail.ifBlank { "signed-out" } }}|$authUser"

private fun currentLibraryAccountKey(): String =
    libraryAccountKey(
        Settings.shared.dataSyncId,
        Settings.shared.accountEmail,
        Settings.shared.innerTubeAuthUser,
    )

private fun filterReconciledLocalItems(
    local: List<YTItem>,
    remote: List<YTItem>,
): List<YTItem> {
    val trackedRemoteKeys =
        runCatching {
            Json.decodeFromString<Set<String>>(Settings.shared.lastRemoteLibraryItemKeysJson)
        }.getOrDefault(emptySet())
    val currentRemoteKeys = remote.mapTo(mutableSetOf(), ::libraryItemKey)
    return local.filter { item ->
        val key = libraryItemKey(item)
        key !in trackedRemoteKeys || key in currentRemoteKeys
    }
}

private fun libraryItemKey(item: YTItem): String = item.librarySearchKey()

private fun LocalDateTime?.toEpochMilliseconds(): Long? = this?.toInstant(TimeZone.UTC)?.toEpochMilliseconds()

internal suspend fun hydrateSongLibraryTimestamps(
    database: MusicDatabase,
    items: List<YTItem>,
): List<YTItem> {
    val ids = items.filter { it is SongItem || it is EpisodeItem }.map(YTItem::id)
    if (ids.isEmpty()) return items
    val timestamps =
        database
            .dao()
            .getSongsByIds(ids)
            .mapNotNull { song ->
                song.song.inLibrary
                    .toEpochMilliseconds()
                    ?.let { song.id to it }
            }.toMap()
    return items.map { item ->
        val timestamp = timestamps[item.id] ?: return@map item
        when (item) {
            is SongItem -> {
                item.copy(
                    libraryAddedAt = item.libraryAddedAt ?: timestamp,
                    libraryUpdatedAt = item.libraryUpdatedAt ?: timestamp,
                )
            }

            is EpisodeItem -> {
                item.copy(
                    libraryAddedAt = item.libraryAddedAt ?: timestamp,
                    libraryUpdatedAt = item.libraryUpdatedAt ?: timestamp,
                )
            }

            else -> {
                item
            }
        }
    }
}

// Songs whose title, album, or artist matches the query, surfaced directly in library search.
internal suspend fun contentMatchedSongs(
    database: MusicDatabase,
    query: String,
): List<SongItem> =
    withContext(Dispatchers.Default) {
        val term = query.trim()
        if (term.length < 2) return@withContext emptyList()
        val dao = database.dao()
        val ids = dao.contentMatchedSongIds(term, LIBRARY_CONTENT_SEARCH_LIMIT)
        if (ids.isEmpty()) return@withContext emptyList()
        dao.getSongsByIds(ids).map { it.toSongItem() }.sortedBy { it.title.lowercase() }
    }
