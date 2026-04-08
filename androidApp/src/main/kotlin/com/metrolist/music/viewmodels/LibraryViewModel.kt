package com.metrolist.music.viewmodels

import androidx.lifecycle.ViewModel
import com.metrolist.shared.db.entities.Album
import com.metrolist.shared.db.entities.Artist
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.Song
import org.koin.core.annotation.KoinViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@KoinViewModel
class LibraryViewModel : ViewModel() {
        val songs: Flow<List<Song>> = flowOf(emptyList())
        val albums: Flow<List<Album>> = flowOf(emptyList())
        val artists: Flow<List<Artist>> = flowOf(emptyList())
        val playlists: Flow<List<Playlist>> = flowOf(emptyList())
    }
