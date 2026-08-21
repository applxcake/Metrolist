package com.metrolist.android.di

import android.app.Application
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.android.viewmodels.AboutArtistViewModel
import com.metrolist.android.viewmodels.AccountViewModel
import com.metrolist.android.viewmodels.AlbumViewModel
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.android.viewmodels.FriendsViewModel
import com.metrolist.android.viewmodels.HistoryViewModel
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.android.viewmodels.PlaybackViewModel
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.android.viewmodels.PlaylistViewModel
import com.metrolist.android.viewmodels.PrivacyViewModel
import com.metrolist.android.viewmodels.SearchViewModel
import com.metrolist.android.viewmodels.SettingsViewModel
import com.metrolist.android.viewmodels.StatsViewModel
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.artwork.AppleMusicArtworkService
import com.metrolist.shared.api.musicvideo.CounterpartResolution
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelsModule =
    module {
        singleOf(::PlayHistoryRepository)
        singleOf(::AnimatedArtworkService)
        singleOf(::AppleMusicArtworkService)

        viewModelOf(::StatsViewModel)

        // List of viewmodels
        // There's two HomeViewModels for some reason :|
        viewModel { params ->
            AlbumViewModel(
                params.getOrNull(),
                get(),
            )
        }

        viewModel { params ->
            ArtistViewModel(
                params.getOrNull(),
            )
        }

        viewModel { params ->
            AboutArtistViewModel(
                params.get(),
                params.get(),
            )
        }

        viewModel {
            PlaybackViewModel(
                androidContext().applicationContext as Application,
                get(),
                get(),
            )
        }

        viewModelOf(::AccountViewModel)
        viewModelOf(::HistoryViewModel)
        viewModelOf(::LibraryViewModel)
        viewModelOf(::FriendsViewModel)

        viewModel {
            HomeViewModel(
                get(),
            )
        }

        viewModelOf(::SearchViewModel)
        viewModelOf(::SettingsViewModel)

        viewModel { params ->
            PlaylistViewModel(
                params.getOrNull(),
                get(),
                androidContext(),
            )
        }

        viewModel {
            PlayerViewModel(
                get(),
                get(),
                androidContext().applicationContext as Application,
                get(),
                get(),
                get(),
                CounterpartResolution,
            )
        }

        viewModel {
            PrivacyViewModel(
                get(),
                get(),
            )
        }
    }
