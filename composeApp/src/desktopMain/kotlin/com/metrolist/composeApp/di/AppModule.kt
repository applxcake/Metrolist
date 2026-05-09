/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.di

import com.metrolist.composeApp.state.ArtistState
import com.metrolist.composeApp.state.AuthState
import com.metrolist.composeApp.state.DiscordRpcState
import com.metrolist.composeApp.state.HomeState
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.composeApp.state.ListenTogetherState
import com.metrolist.composeApp.state.LyricsState
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.state.SearchState
import com.metrolist.composeApp.state.SettingsState
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.utils.DownloadManager
import com.metrolist.composeApp.utils.SongCacheManager
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.state.NavigationState
import org.koin.dsl.module

val composeStateModule =
    module {
        single { PlayerState }
        single { SettingsState }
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
