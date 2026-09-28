package com.metrolist.android.viewmodels

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.metrolist.android.R
import com.metrolist.shared.api.PlaylistPage
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.api.playlistSuggestions
import com.metrolist.shared.api.shouldLoadPlaylistPage
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.playlist.LibraryDeletionTracker
import com.metrolist.shared.playlist.deleteStoredPlaylist
import com.metrolist.shared.playlist.removeSongsFromStoredPlaylist
import com.metrolist.shared.playlist.renameStoredPlaylist
import com.metrolist.shared.playlist.updateStoredPlaylist
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class PlaylistViewModel(
    playlistId: String? = null,
    private val database: MusicDatabase,
    context: Context,
) : ViewModel() {
    private val resources = context.applicationContext.resources
    private val _playlistId = mutableStateOf(playlistId)
    val playlistId: State<String?> = _playlistId

    private val _playlistInfo = mutableStateOf<PlaylistItem?>(null)
    val playlistInfo: State<PlaylistItem?> = _playlistInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _page = mutableStateOf<PlaylistPage?>(null)
    val page: State<PlaylistPage?> = _page
    private val _isLoadingMore = mutableStateOf(false)
    val isLoadingMore: State<Boolean> = _isLoadingMore
    private var pageLoadJob: Job? = null
    private var searchLoadJob: Job? = null

    private val _suggestions = mutableStateOf<List<SongItem>>(emptyList())
    val suggestions: State<List<SongItem>> = _suggestions

    private val _playlistTrackCount = mutableStateOf(0)
    val playlistTrackCount: State<Int> = _playlistTrackCount

    private val _libraryPlaylists = mutableStateOf<List<PlaylistItem>>(emptyList())
    val libraryPlaylists: State<List<PlaylistItem>> = _libraryPlaylists

    private val _isFavorite = mutableStateOf(false)
    val isFavorite: State<Boolean> = _isFavorite

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    private val _operationState = mutableStateOf(PlaylistOperationState())
    val operationState: State<PlaylistOperationState> = _operationState

    private val _downloadedSongIds = mutableStateOf<Set<String>>(emptySet())
    val downloadedSongIds: State<Set<String>> = _downloadedSongIds

    private var pendingRemoteMove: PendingRemoteMove? = null
    private var pendingRemoteMoveCommit = false
    private var preparingRemoteMove = false
    private var remoteMovePreparationGeneration = 0L
    private val mutationMutex = Mutex()
    private val reorderMutex = mutationMutex
    private var playlistLoadJob: kotlinx.coroutines.Job? = null

    init {
        loadPlaylist()
        loadLibraryPlaylistsAsync()
        loadDownloadedSongIds()
    }

    fun loadPlaylist(playlistId: String? = _playlistId.value) {
        if (_playlistId.value != playlistId) {
            _playlistInfo.value = null
            _songs.value = emptyList()
            _suggestions.value = emptyList()
            _playlistTrackCount.value = 0
            _isFavorite.value = false
        }
        _playlistId.value = playlistId
        cancelSearchLoad()
        pageLoadJob?.cancel()
        _page.value = null
        playlistLoadJob?.cancel()
        playlistLoadJob =
            viewModelScope.launch {
                mutationMutex.withLock {
                    _isLoading.value = _playlistInfo.value == null && _songs.value.isEmpty()
                    _errorMessage.value = null
                    try {
                        val id = playlistId ?: return@launch

                        if (id == "liked") {
                            _playlistInfo.value =
                                PlaylistItem(
                                    id = "liked",
                                    title = resources.getString(R.string.liked_songs),
                                    author = resources.getString(R.string.you),
                                    thumbnail = SongLikeState.likedSongs.firstOrNull()?.thumbnail,
                                )
                            _playlistTrackCount.value = SongLikeState.likedSongs.size
                            _songs.value = BlockedContent.filterSongs(SongLikeState.likedSongs)
                            _suggestions.value = emptyList()
                            _isLoading.value = false
                            return@launch
                        }

                        val localEntity = database.dao().findPlaylistEntity(id)
                        if (localEntity != null && localEntity.browseId == null) {
                            loadLocalPlaylist(localEntity.id)
                            _suggestions.value = emptyList()
                            return@launch
                        }

                        val hadCachedPlaylist = loadLocalPlaylist(id, preferBrowseId = true)
                        if (!hadCachedPlaylist) {
                            _isLoading.value = true
                        }

                        println("PlaylistViewModel: Loading playlist $id")
                        val page =
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.getPlaylistPageData(id, applyContentFilters = false)
                            }
                        val data = page.sections
                        if (data.isEmpty()) {
                            if (!hadCachedPlaylist) _errorMessage.value = resources.getString(R.string.playlist_unavailable)
                            return@launch
                        }
                        println("PlaylistViewModel: Data received, keys: ${data.keys}")

                        // Extract playlist info from header
                        val playlistInfo =
                            data["header"]
                                ?.filterIsInstance<PlaylistItem>()
                                ?.firstOrNull()
                        _playlistInfo.value = playlistInfo
                        _page.value = page
                        println("PlaylistViewModel: Playlist info loaded")

                        val songs = data.playlistSongs()
                        _playlistTrackCount.value = songs.size
                        _songs.value = BlockedContent.filterSongs(songs)
                        _suggestions.value = BlockedContent.filterSongs(data.playlistSuggestions())
                        _isLoading.value = false
                        // Never replace a complete offline playlist with an unfinished page.
                        if (!page.hasMore) cachePlaylist(id, playlistInfo, songs)
                        println("PlaylistViewModel: Found ${songs.size} songs")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (playlistId == null || !loadLocalPlaylist(playlistId, preferBrowseId = true)) {
                            println("PlaylistViewModel: Error loading playlist: ${t.message}")
                            t.printStackTrace()
                            _errorMessage.value = t.message ?: resources.getString(R.string.error_unknown)
                        }
                    } finally {
                        _isLoading.value = false
                    }
                }
            }
    }

    fun loadForSearch() {
        if (searchLoadJob?.isActive == true || _page.value?.hasMore != true) return
        searchLoadJob =
            viewModelScope.launch {
                var searchPageJob: Job? = null
                try {
                    playlistLoadJob?.join()
                    pageLoadJob?.join()
                    var pagesLoaded = 0
                    while (_page.value?.hasMore == true && _errorMessage.value == null) {
                        if (pagesLoaded++ >= 50) {
                            _errorMessage.value = resources.getString(R.string.error_unknown)
                            break
                        }
                        searchPageJob = loadMore(Int.MAX_VALUE, retry = true) ?: break
                        if (!searchPageJob.joinSuccessfully()) {
                            _errorMessage.value = resources.getString(R.string.error_unknown)
                            break
                        }
                    }
                } finally {
                    searchPageJob?.cancel()
                }
            }
    }

    fun cancelSearchLoad() {
        searchLoadJob?.cancel()
    }

    fun loadMore(
        lastVisibleSongIndex: Int,
        retry: Boolean = false,
    ): Job? {
        val page = _page.value ?: return null
        if (!page.hasMore || pageLoadJob?.isActive == true || playlistLoadJob?.isActive == true) return null
        if (!retry && !shouldLoadPlaylistPage(lastVisibleSongIndex, _songs.value.size) && _songs.value.isNotEmpty()) return null
        pageLoadJob =
            viewModelScope.launch {
                _isLoadingMore.value = true
                _errorMessage.value = null
                try {
                    mutationMutex.withLock {
                        if (_page.value !== page) return@withLock
                        val next =
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.continuePlaylistPage(page, applyContentFilters = false)
                            }
                        if (_page.value !== page) return@withLock
                        _page.value = next
                        _playlistTrackCount.value = next.songs.size
                        _songs.value = BlockedContent.filterSongs(next.songs)
                        _suggestions.value = BlockedContent.filterSongs(next.sections.playlistSuggestions())
                        if (!next.hasMore) cachePlaylist(_playlistId.value ?: return@withLock, _playlistInfo.value, next.songs)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _errorMessage.value = resources.getString(R.string.error_unknown)
                } finally {
                    _isLoadingMore.value = false
                }
            }
        return pageLoadJob
    }

    private suspend fun completePage(): List<SongItem> {
        val initial = _page.value?.takeIf { it.hasMore } ?: return _songs.value
        val page =
            withContext(Dispatchers.IO) {
                GlobalYouTubeRepository.instance.completePlaylistPage(initial, applyContentFilters = false)
            }
        cachePlaylist(_playlistId.value ?: return _songs.value, _playlistInfo.value, page.songs)
        _page.value = page
        _songs.value = BlockedContent.filterSongs(page.songs)
        _playlistTrackCount.value = page.songs.size
        return _songs.value
    }

    fun withAllSongs(action: (List<SongItem>) -> Unit) {
        viewModelScope.launch {
            _isLoadingMore.value = true
            try {
                val songs = mutationMutex.withLock { completePage() }
                action(songs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _operationState.value = PlaylistOperationState(message = resources.getString(R.string.error_unknown))
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    private suspend fun loadLocalPlaylist(
        id: String,
        preferBrowseId: Boolean = false,
    ): Boolean {
        val playlist =
            database.dao().playlist(id).first()
                ?: (if (preferBrowseId) database.dao().playlistByBrowseId(id).first() else null)
                ?: return false
        val playlistSongs = database.dao().playlistSongs(playlist.id).first()
        _playlistTrackCount.value = playlistSongs.size
        _isFavorite.value = playlist.playlist.bookmarkedAt != null
        _playlistInfo.value =
            PlaylistItem(
                id = playlist.playlist.browseId ?: playlist.id,
                title = playlist.title,
                thumbnail = playlist.thumbnailUrl,
                author = resources.getString(R.string.you),
                songCount = playlist.songCount.toString(),
                isEditable = playlist.playlist.isEditable,
                description = playlist.playlist.description,
                isLocal = playlist.playlist.isLocal || playlist.playlist.browseId == null,
            )
        _songs.value =
            BlockedContent.filterSongs(
                playlistSongs.map { it.song.toSongItem().copy(playlistSetVideoId = it.map.setVideoId) },
            )
        return true
    }

    fun removeSong(song: SongItem) = removeSongs(listOf(song))

    fun removeSongs(songs: List<SongItem>) {
        val playlistId = _playlistId.value ?: return
        if (songs.isEmpty() || _operationState.value.inProgressSongIds.isNotEmpty()) return
        viewModelScope.launch {
            _operationState.value = PlaylistOperationState(inProgressSongIds = songs.mapTo(mutableSetOf()) { it.id })
            mutationMutex.withLock {
                try {
                    if (_page.value?.hasMore == true) completePage()
                    if (playlistId == "liked") {
                        songs.forEach { SongLikeState.removeLike(it.id) }
                        if (_playlistId.value == playlistId) {
                            _songs.value = BlockedContent.filterSongs(SongLikeState.likedSongs)
                        }
                    } else {
                        removeSongsFromStoredPlaylist(
                            database = database,
                            repository = GlobalYouTubeRepository.instance,
                            playlistId = playlistId,
                            songs = songs,
                        ).getOrThrow()

                        val localPlaylist = localPlaylistFor(playlistId)
                        if (localPlaylist != null) {
                            if (_playlistId.value == playlistId) loadLocalPlaylist(playlistId, preferBrowseId = true)
                        } else if (_playlistId.value == playlistId) {
                            val removedSongIds = songs.mapTo(mutableSetOf()) { it.id }
                            val setVideoIds = songs.mapNotNullTo(mutableSetOf()) { it.playlistSetVideoId }
                            _songs.value =
                                _songs.value.filterNot {
                                    (it.playlistSetVideoId != null && it.playlistSetVideoId in setVideoIds) ||
                                        it.id in removedSongIds
                                }
                        }
                    }
                    _operationState.value =
                        PlaylistOperationState(
                            message =
                                resources.getQuantityString(
                                    R.plurals.removed_songs_from_playlist,
                                    songs.size,
                                    songs.size,
                                ),
                        )
                } catch (e: CancellationException) {
                    _operationState.value = PlaylistOperationState()
                    throw e
                } catch (e: Exception) {
                    _operationState.value =
                        PlaylistOperationState(
                            message =
                                resources.getString(
                                    R.string.could_not_finish_removing_songs,
                                    e.message ?: resources.getString(R.string.error_unknown),
                                ),
                        )
                }
            }
        }
    }

    fun addSong(
        song: SongItem,
        allowDuplicate: Boolean = false,
    ) {
        val playlistId = _playlistId.value ?: return
        if (_operationState.value.inProgressSongIds.isNotEmpty()) return
        viewModelScope.launch {
            _operationState.value = PlaylistOperationState(inProgressSongIds = setOf(song.id))
            mutationMutex.withLock {
                try {
                    if (_page.value?.hasMore == true) completePage()
                    if (!allowDuplicate && _songs.value.any { it.id == song.id }) {
                        _operationState.value = PlaylistOperationState(message = resources.getString(R.string.skipped_duplicate))
                        return@withLock
                    }
                    if (playlistId == "liked") {
                        SongLikeState.addLike(song)
                        if (_playlistId.value == playlistId) {
                            _songs.value = BlockedContent.filterSongs(SongLikeState.likedSongs)
                        }
                    } else {
                        val playlist = localPlaylistFor(playlistId)
                        val remoteId = playlist?.playlist?.browseId ?: playlistId.takeUnless { it.startsWith("LP") }
                        if (playlist != null) {
                            val result = addSongToPlaylist(database, playlist, song, allowDuplicate)
                            if (result == AddSongToPlaylistResult.AlreadyPresent) {
                                _operationState.value = PlaylistOperationState(message = resources.getString(R.string.skipped_duplicate))
                                return@withLock
                            }
                            if (_playlistId.value == playlistId) loadLocalPlaylist(playlistId, preferBrowseId = true)
                        } else if (remoteId != null) {
                            GlobalYouTubeRepository.instance.addToPlaylist(remoteId, song.id).getOrThrow()
                        }
                        if (remoteId != null && _playlistId.value == playlistId) loadPlaylist(remoteId)
                    }
                    _operationState.value =
                        PlaylistOperationState(
                            message = resources.getString(R.string.added_song, song.title),
                        )
                } catch (e: CancellationException) {
                    _operationState.value = PlaylistOperationState()
                    throw e
                } catch (e: Exception) {
                    _operationState.value =
                        PlaylistOperationState(
                            message =
                                resources.getString(
                                    R.string.could_not_finish_adding_song,
                                    song.title,
                                    e.message ?: resources.getString(R.string.error_unknown),
                                ),
                        )
                }
            }
        }
    }

    fun consumeOperationMessage() {
        _operationState.value = _operationState.value.copy(message = null)
    }

    fun toggleFavorite() {
        val id = _playlistId.value ?: return
        val playlist = _playlistInfo.value ?: return
        val bookmarked = !_isFavorite.value
        _isFavorite.value = bookmarked
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dao = database.dao()
                val existing = dao.findPlaylistEntity(id)
                val bookmarkedAt =
                    if (bookmarked) Clock.System.now().toLocalDateTime(TimeZone.UTC) else null
                dao.upsert(
                    existing?.copy(
                        name = playlist.title,
                        browseId = existing.browseId ?: id.removePrefix("VL"),
                        thumbnailUrl = playlist.thumbnail ?: existing.thumbnailUrl,
                        remoteSongCount = if (_page.value?.hasMore == true) existing.remoteSongCount else _playlistTrackCount.value,
                        playEndpointParams = playlist.playEndpointParams,
                        radioEndpointParams = playlist.radioEndpointParams,
                        isEditable = playlist.isEditable,
                        description = playlist.description,
                        bookmarkedAt = bookmarkedAt,
                    ) ?: PlaylistEntity(
                        name = playlist.title,
                        browseId = id.removePrefix("VL"),
                        isEditable = playlist.isEditable,
                        bookmarkedAt = bookmarkedAt,
                        remoteSongCount = _playlistTrackCount.value.takeUnless { _page.value?.hasMore == true },
                        playEndpointParams = playlist.playEndpointParams,
                        thumbnailUrl = playlist.thumbnail,
                        radioEndpointParams = playlist.radioEndpointParams,
                        isAutoSync = true,
                        description = playlist.description,
                    ),
                )
                loadLibraryPlaylists()
            } catch (e: Exception) {
                _isFavorite.value = !bookmarked
            }
        }
    }

    fun moveSong(
        fromIndex: Int,
        toIndex: Int,
    ) {
        val playlistId = _playlistId.value ?: return
        val currentSongs = _songs.value
        if (fromIndex !in currentSongs.indices || toIndex !in currentSongs.indices || fromIndex == toIndex) return
        val reorderedSongs = currentSongs.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        _songs.value = reorderedSongs
        pendingRemoteMove = null
        pendingRemoteMoveCommit = false
        preparingRemoteMove = true
        val preparationGeneration = ++remoteMovePreparationGeneration

        val movingSetVideoId = currentSongs[fromIndex].playlistSetVideoId
        val directRemoteId = playlistId.takeUnless { it.startsWith("LP") }

        viewModelScope.launch {
            try {
                reorderMutex.withLock {
                    val playlist = localPlaylistFor(playlistId)
                    val playlistSongs = playlist?.let { database.dao().playlistSongs(it.id).first() }.orEmpty()
                    val movingSong = currentSongs[fromIndex]
                    val targetSong = currentSongs[toIndex]
                    val moving =
                        playlistSongs
                            .firstOrNull { entry ->
                                movingSong.playlistSetVideoId?.let { entry.map.setVideoId == it } ?: (entry.song.id == movingSong.id)
                            }?.map
                    val target =
                        playlistSongs
                            .firstOrNull { entry ->
                                targetSong.playlistSetVideoId?.let { entry.map.setVideoId == it } ?: (entry.song.id == targetSong.id)
                            }?.map
                    var successor = reorderedSongs.getOrNull(toIndex + 1)?.playlistSetVideoId
                    if (moving != null && target != null) {
                        val rawOrder = playlistSongs.map { it.map }.toMutableList()
                        val rawMovingIndex = rawOrder.indexOfFirst { it.setVideoId == moving.setVideoId }
                        if (rawMovingIndex >= 0) {
                            val rawMoving = rawOrder.removeAt(rawMovingIndex)
                            val adjustedTarget = rawOrder.indexOfFirst { it.setVideoId == target.setVideoId }
                            if (adjustedTarget >= 0) {
                                val insertionIndex = if (fromIndex > toIndex) adjustedTarget else adjustedTarget + 1
                                rawOrder.add(insertionIndex.coerceIn(0, rawOrder.size), rawMoving)
                                successor = rawOrder.getOrNull(rawOrder.indexOf(rawMoving) + 1)?.setVideoId
                            }
                        }
                    }
                    if (playlist != null && moving != null && target != null) {
                        database.dao().move(playlist.id, moving.position, target.position)
                    }

                    val remoteId = playlist?.playlist?.browseId ?: directRemoteId
                    val localMovingSetVideoId = moving?.setVideoId ?: movingSetVideoId
                    if (preparationGeneration == remoteMovePreparationGeneration && remoteId != null && localMovingSetVideoId != null) {
                        pendingRemoteMove = PendingRemoteMove(remoteId, localMovingSetVideoId, successor)
                    }
                }
            } finally {
                if (preparationGeneration == remoteMovePreparationGeneration) {
                    preparingRemoteMove = false
                    if (pendingRemoteMoveCommit) commitPreparedRemoteMove()
                }
            }
        }
    }

    fun commitPendingReorder() {
        viewModelScope.launch {
            pendingRemoteMoveCommit = true
            if (!preparingRemoteMove) commitPreparedRemoteMove()
        }
    }

    private suspend fun commitPreparedRemoteMove() {
        val move = pendingRemoteMove ?: return
        pendingRemoteMove = null
        pendingRemoteMoveCommit = false
        GlobalYouTubeRepository.instance.movePlaylistSong(move.playlistId, move.setVideoId, move.successorSetVideoId)
    }

    fun renamePlaylist(
        name: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val id =
            _playlistId.value
                ?: return onResult(Result.failure(IllegalStateException(resources.getString(R.string.playlist_unavailable))))
        viewModelScope.launch {
            val result = renameStoredPlaylist(database, GlobalYouTubeRepository.instance, id, name)
            result.onSuccess { _playlistInfo.value = _playlistInfo.value?.copy(title = name.trim()) }
            onResult(result)
        }
    }

    fun updatePlaylist(
        name: String,
        description: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val id =
            _playlistId.value
                ?: return onResult(Result.failure(IllegalStateException(resources.getString(R.string.playlist_unavailable))))
        val current =
            _playlistInfo.value
                ?: return onResult(Result.failure(IllegalStateException(resources.getString(R.string.playlist_metadata_unavailable))))
        viewModelScope.launch {
            val normalizedName = name.trim()
            val normalizedDescription = description.trim()
            if (normalizedName.isEmpty()) {
                onResult(Result.failure(IllegalArgumentException(resources.getString(R.string.error_playlist_name_empty))))
                return@launch
            }
            val result =
                updateStoredPlaylist(
                    database = database,
                    repository = GlobalYouTubeRepository.instance,
                    id = id,
                    currentName = current.title,
                    currentDescription = current.description,
                    name = normalizedName,
                    description = normalizedDescription,
                )
            if (result.isSuccess) {
                _playlistInfo.value =
                    current.copy(
                        title = normalizedName,
                        description = normalizedDescription.ifEmpty { null },
                    )
            }
            onResult(result)
        }
    }

    fun deletePlaylist(onResult: (Result<Unit>) -> Unit) {
        val id =
            _playlistId.value
                ?: return onResult(Result.failure(IllegalStateException(resources.getString(R.string.playlist_unavailable))))
        viewModelScope.launch {
            val result = deleteStoredPlaylist(database, GlobalYouTubeRepository.instance, id)
            result.onSuccess {
                _playlistInfo.value = null
                _songs.value = emptyList()
                _suggestions.value = emptyList()
            }
            onResult(result)
        }
    }

    private fun loadDownloadedSongIds() {
        viewModelScope.launch {
            database.dao().cachedAudioByKind(KIND_DOWNLOAD).collect { cached ->
                _downloadedSongIds.value = cached.map { it.songId }.toSet()
            }
        }
    }

    private suspend fun localPlaylistFor(id: String): Playlist? =
        database.dao().playlist(id).first() ?: database.dao().playlistByBrowseId(id).first()

    private suspend fun cachePlaylist(
        requestedId: String,
        playlistInfo: PlaylistItem?,
        songs: List<SongItem>,
    ) {
        if (playlistInfo == null) return
        val existing = localPlaylistFor(requestedId)?.playlist
        if (existing != null && existing.browseId == null) return
        val localId = existing?.id ?: requestedId
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        val entity =
            PlaylistEntity(
                id = localId,
                name = playlistInfo.title,
                browseId = requestedId.takeUnless { it.startsWith("LP") },
                createdAt = existing?.createdAt ?: now,
                lastUpdateTime = now,
                isEditable = playlistInfo.isEditable || existing?.isEditable == true,
                bookmarkedAt = existing?.bookmarkedAt,
                remoteSongCount = songs.size,
                thumbnailUrl = playlistInfo.thumbnail,
                isLocal = existing?.isLocal ?: false,
                isAutoSync = true,
                description = playlistInfo.description,
            )
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                if (existing == null) {
                    database.dao().insert(entity)
                } else {
                    database.dao().update(entity)
                }
                database.dao().clearPlaylist(localId)
                songs.forEachIndexed { index, song ->
                    upsertSong(song)
                    database.dao().insert(
                        PlaylistSongMap(
                            playlistId = localId,
                            songId = song.id,
                            position = index,
                            setVideoId = song.playlistSetVideoId,
                        ),
                    )
                }
            }
        }
    }

    private suspend fun upsertSong(song: SongItem) {
        database.dao().upsert(
            SongEntity(
                id = song.id,
                title = song.title,
                duration = song.duration?.toInt() ?: -1,
                thumbnailUrl = song.thumbnail,
                albumId = song.album?.id,
                albumName = song.album?.name,
                explicit = song.isExplicit,
                explicitness = song.artworkExplicitness,
                libraryAddToken = song.libraryAddToken,
                libraryRemoveToken = song.libraryRemoveToken,
                isUploaded = song.isUploaded,
                uploadEntityId = song.uploadEntityId,
                isVideo = isVideoType(song.musicVideoType),
            ),
        )
        song.artists.forEachIndexed { index, artist: ArtistTiny ->
            val artistId = artist.id ?: return@forEachIndexed
            database.dao().upsert(ArtistEntity(id = artistId, name = artist.name, thumbnailUrl = artist.thumbnail))
            database.dao().upsert(SongArtistMap(songId = song.id, artistId = artistId, position = index))
        }
    }

    private fun loadLibraryPlaylistsAsync() {
        viewModelScope.launch {
            loadLibraryPlaylists()
        }
    }

    private suspend fun loadLibraryPlaylists() {
        val localPlaylists =
            database.dao().bookmarkedPlaylists().first().map { playlist ->
                PlaylistItem(
                    id = playlist.browseId?.let { if (it.startsWith("VL")) it else "VL$it" } ?: playlist.id,
                    title = playlist.name,
                    thumbnail = playlist.thumbnailUrl,
                    author = resources.getString(R.string.you),
                    songCount = playlist.remoteSongCount?.toString(),
                    isEditable = playlist.isEditable,
                )
            }
        runCatching {
            localPlaylists +
                GlobalYouTubeRepository.instance
                    .getLibrary()
                    .items
                    .filterIsInstance<PlaylistItem>()
                    .filter { it.isEditable }
                    .filterNot { it.isHiddenLibraryPlaylist() }
        }.onSuccess { playlists ->
            _libraryPlaylists.value =
                deduplicatePlaylists(playlists)
                    .filterNot { LibraryDeletionTracker.isDeleted("playlist:${it.id.removePrefix("VL")}") }
        }.onFailure {
            _libraryPlaylists.value =
                localPlaylists.filterNot { LibraryDeletionTracker.isDeleted("playlist:${it.id.removePrefix("VL")}") }
        }
    }

    private fun PlaylistItem.isHiddenLibraryPlaylist(): Boolean =
        id.equals("LM", ignoreCase = true) ||
            id.equals("VLLM", ignoreCase = true) ||
            id.startsWith("LM:") ||
            id.equals("RDPN", ignoreCase = true) ||
            id.equals("VLRDPN", ignoreCase = true) ||
            id.equals("SE", ignoreCase = true) ||
            id.equals("VLSE", ignoreCase = true) ||
            title.equals("Liked Music", ignoreCase = true) ||
            title.equals("New Episodes", ignoreCase = true) ||
            title.equals("Episodes for Later", ignoreCase = true)
}

internal fun deduplicatePlaylists(playlists: List<PlaylistItem>): List<PlaylistItem> = playlists.distinctBy { it.id.removePrefix("VL") }

internal suspend fun Job.joinSuccessfully(): Boolean {
    join()
    return !isCancelled
}

data class PlaylistOperationState(
    val inProgressSongIds: Set<String> = emptySet(),
    val message: String? = null,
)

private data class PendingRemoteMove(
    val playlistId: String,
    val setVideoId: String,
    val successorSetVideoId: String?,
)
