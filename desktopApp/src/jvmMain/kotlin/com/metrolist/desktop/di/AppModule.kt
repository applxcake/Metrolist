/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.di

import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.state.NavigationState
import org.koin.dsl.module

val composeStateModule =
    module {
        single<MusicDatabase> { getDatabaseBuilder().build() }
        single<DatabaseDao> { get<MusicDatabase>().dao() }
        single { PlayerState }
        single { AuthState }
        single { AlbumLikeState }
        single { ArtistState }
        single { DiscordRpcState }
        single { HomeState }
        single { LibraryState }
        single { ListenTogetherState }
        single { LyricsState }
        single { NavigationState }
        single { PlaylistAlbumState }
        single { SearchState }
        single { UiState }
        single { SongCacheManager }
        single { DownloadManager }
    }
