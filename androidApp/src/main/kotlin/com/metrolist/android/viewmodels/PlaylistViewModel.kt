package com.metrolist.android.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.viewmodels.toSongItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class PlaylistViewModel(
    playlistId: String? = null,
    private val database: MusicDatabase,
) : ViewModel() {
    private val _playlistId = mutableStateOf(playlistId)

    private val _playlistInfo = mutableStateOf<PlaylistItem?>(null)
    val playlistInfo: State<PlaylistItem?> = _playlistInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _libraryPlaylists = mutableStateOf<List<PlaylistItem>>(emptyList())
    val libraryPlaylists: State<List<PlaylistItem>> = _libraryPlaylists

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    private val _downloadedSongIds = mutableStateOf<Set<String>>(emptySet())
    val downloadedSongIds: State<Set<String>> = _downloadedSongIds

    private var pendingRemoteMove: PendingRemoteMove? = null

    init {
        loadPlaylist()
        loadLibraryPlaylistsAsync()
        loadDownloadedSongIds()
    }

    fun loadPlaylist(playlistId: String? = _playlistId.value) {
        _playlistId.value = playlistId
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val id = playlistId ?: return@launch

                if (id == "liked") {
                    _playlistInfo.value = PlaylistItem(
                        id = "liked",
                        title = "Liked Songs",
                        author = "You",
                        thumbnail = SongLikeState.likedSongs.firstOrNull()?.thumbnail
                    )
                    _songs.value = SongLikeState.likedSongs
                    _isLoading.value = false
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
                println("PlaylistViewModel: Playlist info: ${_playlistInfo.value?.title}")

                // Extract songs from Tracks section or any section containing songs
                val allItems = data.values.flatten()
                val songs = allItems.filterIsInstance<SongItem>()
                _songs.value = songs
                cachePlaylist(id, playlistInfo, songs)
                println("PlaylistViewModel: Found ${songs.size} songs")
            } catch (t: Throwable) {
                if (playlistId == null || !loadLocalPlaylist(playlistId, preferBrowseId = true)) {
                    println("PlaylistViewModel: Error loading playlist: ${t.message}")
                    t.printStackTrace()
                    _errorMessage.value = t.message ?: "Unknown error"
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun loadLocalPlaylist(
        id: String,
        preferBrowseId: Boolean = false,
    ): Boolean {
        val playlist = database.dao().playlist(id).first()
            ?: (if (preferBrowseId) database.dao().playlistByBrowseId(id).first() else null)
            ?: return false
        val playlistSongs = database.dao().playlistSongs(playlist.id).first()
        _playlistInfo.value = PlaylistItem(
            id = playlist.playlist.browseId ?: playlist.id,
            title = playlist.title,
            thumbnail = playlist.thumbnailUrl,
            author = "You",
            songCount = playlist.songCount.toString(),
            isEditable = playlist.playlist.isEditable,
        )
        _songs.value = playlistSongs.map { it.song.toSongItem().copy(playlistSetVideoId = it.map.setVideoId) }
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

    fun removeSong(song: SongItem) {
        val playlistId = _playlistId.value ?: return
        viewModelScope.launch {
            if (playlistId == "liked") {
                SongLikeState.removeLike(song.id)
                _songs.value = SongLikeState.likedSongs
                return@launch
            }

            val localPlaylist = localPlaylistFor(playlistId)
            val playlistSongs = localPlaylist?.let { database.dao().playlistSongs(it.id).first() }.orEmpty()
            val playlistSong = playlistSongs.firstOrNull {
                if (song.playlistSetVideoId != null) {
                    it.map.setVideoId == song.playlistSetVideoId
                } else {
                    it.map.songId == song.id
                }
            }
            _songs.value = _songs.value.filterNot {
                (song.playlistSetVideoId != null && it.playlistSetVideoId == song.playlistSetVideoId) || it.id == song.id
            }
            if (localPlaylist != null && playlistSong != null) {
                database.dao().delete(playlistSong.map)
                database.dao().decrementPositionsAfter(localPlaylist.id, playlistSong.map.position)
                loadLocalPlaylist(playlistId, preferBrowseId = true)
            }

            val remoteId = localPlaylist?.playlist?.browseId ?: playlistId.takeUnless { it.startsWith("LP") }
            val setVideoId = playlistSong?.map?.setVideoId ?: song.playlistSetVideoId
            if (remoteId != null && setVideoId != null) {
                GlobalYouTubeRepository.instance.removePlaylistSong(remoteId, setVideoId, song.id)
            }
        }
    }

    fun addSong(song: SongItem) {
        val playlistId = _playlistId.value ?: return
        viewModelScope.launch {
            if (playlistId == "liked") {
                SongLikeState.addLike(song)
                _songs.value = SongLikeState.likedSongs
                return@launch
            }

            val playlist = localPlaylistFor(playlistId)
            if (playlist != null && database.dao().checkInPlaylist(playlist.id, song.id) == 0) {
                upsertSong(song)
                database.dao().addSongToPlaylist(playlist, listOf(song.id))
                loadLocalPlaylist(playlistId, preferBrowseId = true)
            }
            val remoteId = playlist?.playlist?.browseId ?: playlistId.takeUnless { it.startsWith("LP") }
            if (remoteId != null) {
                GlobalYouTubeRepository.instance.addToPlaylist(remoteId, song.id)
                runCatching { loadPlaylist(remoteId) }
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

        val movingSetVideoId = currentSongs[fromIndex].playlistSetVideoId
        val successor = reorderedSongs.getOrNull(toIndex + 1)?.playlistSetVideoId
        val directRemoteId = playlistId.takeUnless { it.startsWith("LP") }
        if (directRemoteId != null && movingSetVideoId != null) {
            pendingRemoteMove = PendingRemoteMove(directRemoteId, movingSetVideoId, successor)
        }

        viewModelScope.launch {
            val playlist = localPlaylistFor(playlistId)
            val playlistSongs = playlist?.let { database.dao().playlistSongs(it.id).first() }.orEmpty()
            val moving = playlistSongs.getOrNull(fromIndex)?.map
            val target = playlistSongs.getOrNull(toIndex)?.map
            if (playlist != null && moving != null && target != null) {
                database.dao().move(playlist.id, moving.position, target.position)
                loadLocalPlaylist(playlistId, preferBrowseId = true)
            }

            val remoteId = playlist?.playlist?.browseId ?: directRemoteId
            val localMovingSetVideoId = moving?.setVideoId ?: movingSetVideoId
            if (remoteId != null && localMovingSetVideoId != null) {
                pendingRemoteMove = PendingRemoteMove(remoteId, localMovingSetVideoId, successor)
            }
        }
    }

    fun commitPendingReorder() {
        viewModelScope.launch {
            val move = pendingRemoteMove ?: return@launch
            pendingRemoteMove = null
            GlobalYouTubeRepository.instance.movePlaylistSong(move.playlistId, move.setVideoId, move.successorSetVideoId)
        }
    }

    fun sortSongs(sortType: PlaylistSongSortType) {
        val sorted = when (sortType) {
            PlaylistSongSortType.DATE_ADDED -> _songs.value
            PlaylistSongSortType.DATE_ADDED_REVERSED -> _songs.value.asReversed()
            PlaylistSongSortType.NAME -> _songs.value.sortedBy { it.title.lowercase() }
            PlaylistSongSortType.NAME_REVERSED -> _songs.value.sortedByDescending { it.title.lowercase() }
        }
        _songs.value = sorted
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
        val localId = existing?.id ?: requestedId
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        val entity = PlaylistEntity(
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
                isVideo = song.musicVideoType != null && song.musicVideoType != "MUSIC_VIDEO_TYPE_ATV",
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
        val localPlaylists = database.dao().bookmarkedPlaylists().first().map { playlist ->
            PlaylistItem(
                id = playlist.id,
                title = playlist.name,
                thumbnail = playlist.thumbnailUrl,
                author = "You",
                songCount = playlist.remoteSongCount?.toString(),
                isEditable = playlist.isEditable,
            )
        }
        runCatching {
            localPlaylists + GlobalYouTubeRepository.instance.getLibrary().items
                .filterIsInstance<PlaylistItem>()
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

enum class PlaylistSongSortType(val displayName: String) {
    DATE_ADDED("Date added"),
    DATE_ADDED_REVERSED("Date added reversed"),
    NAME("Alphabetical"),
    NAME_REVERSED("Alphabetical reversed"),
}

private data class PendingRemoteMove(
    val playlistId: String,
    val setVideoId: String,
    val successorSetVideoId: String?,
)
