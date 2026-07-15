package com.metrolist.shared.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class AlbumViewModel(
    albumId: String? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val _albumId = mutableStateOf(albumId)

    private val _albumPage = mutableStateOf<AlbumPage?>(null)
    val albumPage: State<AlbumPage?> = _albumPage

    private var unfilteredAlbumPage: AlbumPage? = null

    private val _albumInfo = mutableStateOf<AlbumItem?>(null)
    val albumInfo: State<AlbumItem?> = _albumInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    init {
        scope.launch {
            BlockedContent.version.drop(1).collect {
                applyBlockedContentFilter()
            }
        }
        loadAlbum()
    }

    fun loadAlbum(albumId: String? = _albumId.value) {
        if (albumId == null) return
        _albumId.value = albumId
        scope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val albumPage = GlobalYouTubeRepository.instance.getAlbum(albumId)
                setAlbumPage(albumPage)
            } catch (t: Throwable) {
                _errorMessage.value = t.message ?: "Unknown error"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refresh() {
        loadAlbum()
    }

    private fun setAlbumPage(albumPage: AlbumPage?) {
        unfilteredAlbumPage = albumPage
        val filteredPage = albumPage?.let(BlockedContent::filterAlbumPage)
        _albumPage.value = filteredPage
        _albumInfo.value = filteredPage?.album
        _songs.value = filteredPage?.songs ?: emptyList()
    }

    private fun applyBlockedContentFilter() {
        val filteredPage = unfilteredAlbumPage?.let(BlockedContent::filterAlbumPage)
        _albumPage.value = filteredPage
        _albumInfo.value = filteredPage?.album
        _songs.value = filteredPage?.songs ?: emptyList()
    }
}
