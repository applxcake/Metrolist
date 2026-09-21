package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.AlbumViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import timber.log.Timber
import kotlin.time.Clock

class AlbumViewModel(
    val albumId: String? = null,
    private val database: MusicDatabase,
    private val downloadManager: SongDownloadManager,
) : ViewModel() {
    private val sharedViewModel =
        AlbumViewModel(albumId, viewModelScope)

    val albumPage = sharedViewModel.albumPage
    val albumInfo = sharedViewModel.albumInfo
    val songs = sharedViewModel.songs
    val isLoading = sharedViewModel.isLoading
    val isLoadingMore = sharedViewModel.isLoadingMore
    val errorMessage = sharedViewModel.errorMessage
    val selectedAlbumId = sharedViewModel.selectedAlbumId
    private val _isFavorite = MutableStateFlow(false)
    val isFavorite = _isFavorite.asStateFlow()

    init {
        albumId?.let(::refreshFavorite)
    }

    fun loadAlbum() = sharedViewModel.loadAlbum()

    fun loadAlbum(albumId: String) {
        sharedViewModel.loadAlbum(albumId)
        refreshFavorite(albumId)
    }

    fun refresh() = sharedViewModel.refresh()

    fun loadMore(lastVisibleSongIndex: Int) = sharedViewModel.loadMore(lastVisibleSongIndex)

    suspend fun allSongs(): List<SongItem> = sharedViewModel.allSongs()

    fun toggleFavorite(
        album: AlbumItem,
        songs: List<SongItem>,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val dao = database.dao()
            val existing = dao.album(album.id).first()?.album
            val bookmarkedAt =
                if (existing?.bookmarkedAt == null) {
                    Clock.System.now().toLocalDateTime(TimeZone.UTC)
                } else {
                    null
                }
            dao.upsert(
                (
                    existing ?: AlbumEntity(
                        id = album.id,
                        playlistId = album.playlistId,
                        title = album.title,
                        year = album.year?.toIntOrNull(),
                        thumbnailUrl = album.thumbnail,
                        songCount = songs.size,
                        duration = songs.sumOf { it.duration ?: 0L }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        explicit = album.isExplicit,
                    )
                ).copy(bookmarkedAt = bookmarkedAt),
            )
            _isFavorite.value = bookmarkedAt != null
            if (shouldAutoDownloadLikedAlbum(bookmarkedAt != null, Settings.shared.autoDownloadOnLike, songs.size)) {
                try {
                    downloadManager.downloadAll(sharedViewModel.allSongs())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w("Unable to load album for automatic download type=%s", e::class.simpleName)
                }
            }
        }
    }

    private fun refreshFavorite(albumId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isFavorite.value = database
                .dao()
                .album(albumId)
                .first()
                ?.album
                ?.bookmarkedAt != null
        }
    }
}

internal fun shouldAutoDownloadLikedAlbum(
    isLiked: Boolean,
    autoDownloadOnLike: Boolean,
    songCount: Int,
): Boolean = isLiked && autoDownloadOnLike && songCount > 0
