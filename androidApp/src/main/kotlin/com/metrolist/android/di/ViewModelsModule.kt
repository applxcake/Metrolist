package com.metrolist.android.di

import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.android.viewmodels.AccountViewModel
import com.metrolist.android.viewmodels.AlbumViewModel
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.android.viewmodels.HistoryViewModel
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.android.viewmodels.PlaybackViewModel
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.android.viewmodels.PlaylistViewModel
import com.metrolist.android.viewmodels.PrivacyViewModel
import com.metrolist.android.viewmodels.SearchViewModel
import com.metrolist.android.viewmodels.SettingsViewModel
import com.metrolist.android.viewmodels.StatsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelsModule =
    module {
        singleOf(::PlayHistoryRepository)

        viewModelOf(::StatsViewModel)

        // List of viewmodels
        // There's two HomeViewModels for some reason :|
        viewModel { params ->
            AlbumViewModel(
                params.getOrNull(),
            )
        }

        viewModel { params ->
            ArtistViewModel(
                params.getOrNull(),
            )
        }

        viewModel {
            PlaybackViewModel(
                androidContext(),
                get(),
            )
        }

        viewModelOf(::AccountViewModel)
        viewModelOf(::HistoryViewModel)
        viewModelOf(::LibraryViewModel)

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
            )
        }

        viewModel {
            PlayerViewModel(
                get(),
                get(),
                androidContext(),
                get(),
            )
        }

        viewModel {
            PrivacyViewModel(
                get(),
                get(),
            )
        }
    }
