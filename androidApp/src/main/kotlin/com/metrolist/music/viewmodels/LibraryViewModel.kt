package com.metrolist.music.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Album
import com.metrolist.shared.db.entities.Artist
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor() : ViewModel() {
        val songs: Flow<List<Song>> = flowOf(emptyList())
        val albums: Flow<List<Album>> = flowOf(emptyList())
        val artists: Flow<List<Artist>> = flowOf(emptyList())
        val playlists: Flow<List<Playlist>> = flowOf(emptyList())
    }
