package com.metrolist.android.viewmodels

import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.R
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.api.playlistSuggestions
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.viewmodels.toSongItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
                        val data = GlobalYouTubeRepository.instance.getPlaylist(id)
                        if (data.isEmpty() && hadCachedPlaylist) {
                            return@launch
                        }
                        println("PlaylistViewModel: Data received, keys: ${data.keys}")

                        // Extract playlist info from header
                        val playlistInfo =
                            data["header"]
                                ?.filterIsInstance<PlaylistItem>()
                                ?.firstOrNull()
                        _playlistInfo.value = playlistInfo
                        println("PlaylistViewModel: Playlist info loaded")

                        val songs = data.playlistSongs()
                        _playlistTrackCount.value = songs.size
                        _songs.value = BlockedContent.filterSongs(songs)
                        _suggestions.value = BlockedContent.filterSongs(data.playlistSuggestions())
                        cachePlaylist(id, playlistInfo, songs)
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
            )
        _songs.value =
            BlockedContent.filterSongs(
                playlistSongs.map { it.song.toSongItem().copy(playlistSetVideoId = it.map.setVideoId) },
            )
        return true
    }

    fun removeLocalSongAt(index: Int) {
        val playlistId = _playlistId.value ?: return

        viewModelScope.launch {
            val localPlaylist = localPlaylistFor(playlistId) ?: return@launch
            val playlistSongs = database.dao().playlistSongs(localPlaylist.id).first()
            val map = playlistSongs.getOrNull(index)?.map ?: return@launch
            database.dao().delete(map)
            database.dao().decrementPositionsAfter(localPlaylist.id, map.position)
            loadLocalPlaylist(playlistId, preferBrowseId = true)
        }
    }

    fun removeSong(song: SongItem) = removeSongs(listOf(song))

    fun removeSongs(songs: List<SongItem>) {
        val playlistId = _playlistId.value ?: return
        if (songs.isEmpty() || _operationState.value.inProgressSongIds.isNotEmpty()) return
        viewModelScope.launch {
            _operationState.value = PlaylistOperationState(inProgressSongIds = songs.mapTo(mutableSetOf()) { it.id })
            mutationMutex.withLock {
                try {
                    if (playlistId == "liked") {
                        songs.forEach { SongLikeState.removeLike(it.id) }
                        if (_playlistId.value == playlistId) {
                            _songs.value = BlockedContent.filterSongs(SongLikeState.likedSongs)
                        }
                    } else {
                        val localPlaylist = localPlaylistFor(playlistId)
                        val playlistSongs = localPlaylist?.let { database.dao().playlistSongs(it.id).first() }.orEmpty()
                        val available = playlistSongs.toMutableList()
                        val sourceSongs = _songs.value
                        val matched =
                            songs.mapNotNull { song ->
                                val occurrence =
                                    song.playlistSetVideoId?.let { setVideoId ->
                                        available.firstOrNull { it.map.setVideoId == setVideoId }
                                    } ?: sourceSongs
                                        .indexOfFirst { it === song }
                                        .takeIf { it >= 0 }
                                        ?.let(playlistSongs::getOrNull)
                                        ?.takeIf { it in available && it.map.songId == song.id }
                                        ?: available.firstOrNull { it.map.songId == song.id }
                                occurrence?.also { available.remove(it) }
                            }
                        val remoteId = localPlaylist?.playlist?.browseId ?: playlistId.takeUnless { it.startsWith("LP") }
                        if (remoteId != null) {
                            val remoteSongs =
                                songs.map { song ->
                                    val setVideoId =
                                        matched
                                            .firstOrNull { it.map.songId == song.id && it.map.setVideoId == song.playlistSetVideoId }
                                            ?.map
                                            ?.setVideoId ?: song.playlistSetVideoId
                                    checkNotNull(setVideoId) {
                                        resources.getString(R.string.song_missing_youtube_playlist_identifier)
                                    } to song.id
                                }
                            GlobalYouTubeRepository.instance.removePlaylistSongs(remoteId, remoteSongs).getOrThrow()
                        }

                        if (localPlaylist != null && matched.isNotEmpty()) {
                            matched.sortedByDescending { it.map.position }.forEach { entry ->
                                database.dao().delete(entry.map)
                                database.dao().decrementPositionsAfter(localPlaylist.id, entry.map.position)
                            }
                            if (_playlistId.value == playlistId) loadLocalPlaylist(playlistId, preferBrowseId = true)
                        } else if (_playlistId.value == playlistId) {
                            val setVideoIds = songs.mapNotNullTo(mutableSetOf()) { it.playlistSetVideoId }
                            _songs.value = _songs.value.filterNot { it.playlistSetVideoId in setVideoIds }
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
                        remoteSongCount = _playlistTrackCount.value,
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
                        remoteSongCount = _playlistTrackCount.value,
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
            val result = GlobalYouTubeRepository.instance.renamePlaylist(id, name)
            result.onSuccess {
                localPlaylistFor(id)?.playlist?.let { entity ->
                    database.dao().update(
                        entity.copy(
                            name = name.trim(),
                            lastUpdateTime = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                        ),
                    )
                }
                _playlistInfo.value = _playlistInfo.value?.copy(title = name.trim())
            }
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
            val renameResult =
                if (normalizedName != current.title) {
                    GlobalYouTubeRepository.instance.renamePlaylist(id, normalizedName)
                } else {
                    Result.success(Unit)
                }
            if (renameResult.isFailure) {
                onResult(renameResult)
                return@launch
            }
            if (normalizedName != current.title) {
                localPlaylistFor(id)?.playlist?.let { entity ->
                    database.dao().update(
                        entity.copy(
                            name = normalizedName,
                            lastUpdateTime = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                        ),
                    )
                }
                _playlistInfo.value = current.copy(title = normalizedName)
            }
            val descriptionResult =
                if (normalizedDescription != current.description.orEmpty()) {
                    GlobalYouTubeRepository.instance.setPlaylistDescription(id, normalizedDescription)
                } else {
                    Result.success(Unit)
                }
            if (descriptionResult.isSuccess) {
                localPlaylistFor(id)?.playlist?.let { entity ->
                    database.dao().update(
                        entity.copy(
                            name = normalizedName,
                            description = normalizedDescription.ifEmpty { null },
                            lastUpdateTime = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                        ),
                    )
                }
                _playlistInfo.value = _playlistInfo.value?.copy(description = normalizedDescription.ifEmpty { null })
            }
            onResult(descriptionResult)
        }
    }

    fun deletePlaylist(onResult: (Result<Unit>) -> Unit) {
        val id =
            _playlistId.value
                ?: return onResult(Result.failure(IllegalStateException(resources.getString(R.string.playlist_unavailable))))
        viewModelScope.launch {
            val result = GlobalYouTubeRepository.instance.deletePlaylist(id)
            result.onSuccess {
                localPlaylistFor(id)?.playlist?.let { database.dao().delete(it) }
                _playlistInfo.value = null
                _songs.value = emptyList()
                _suggestions.value = emptyList()
            }
            onResult(result)
        }
    }

    private fun loadDownloadedSongIds() {
        viewModelScope.launch {
            database.dao().cachedAudioByKind(com.metrolist.shared.db.entities.KIND_DOWNLOAD).collect { cached ->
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
                    id = playlist.id,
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
            _libraryPlaylists.value = playlists.distinctBy { it.id }
        }.onFailure {
            _libraryPlaylists.value = localPlaylists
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

data class PlaylistOperationState(
    val inProgressSongIds: Set<String> = emptySet(),
    val message: String? = null,
)

private data class PendingRemoteMove(
    val playlistId: String,
    val setVideoId: String,
    val successorSetVideoId: String?,
)
