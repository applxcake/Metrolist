package com.metrolist.music.di

import com.metrolist.android.HomeViewModel
import com.metrolist.music.viewmodels.AccountViewModel
import com.metrolist.music.viewmodels.AlbumViewModel
import com.metrolist.music.viewmodels.ArtistViewModel
import com.metrolist.music.viewmodels.HistoryViewModel
import com.metrolist.music.viewmodels.PlaybackViewModel
import com.metrolist.music.viewmodels.PlayerViewModel
import com.metrolist.music.viewmodels.PlaylistViewModel
import com.metrolist.music.viewmodels.PrivacyViewModel
import com.metrolist.music.viewmodels.SearchViewModel
import com.metrolist.music.viewmodels.SettingsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelsModule = module {
    // List of viewmodels
    // There's two HomeViewModels for some reason :|
    viewModel { (id: String) ->
        AlbumViewModel(
            id
        )
    }

    viewModel { (id: String) ->
        ArtistViewModel(
            id
        )
    }

    viewModel {
        PlaybackViewModel(
            androidContext(),
            get()
        )
    }

    viewModelOf(::AccountViewModel)
    viewModelOf(::HistoryViewModel)

    viewModel {
        HomeViewModel(
            get()
        )
    }

    viewModelOf(::SearchViewModel)
    viewModelOf(::SettingsViewModel)

    viewModel { (id: String) ->
        PlaylistViewModel(
            id
        )
    }

    viewModel {
        PlayerViewModel(
            get(),
            get(),
            androidContext()
        )
    }

    viewModel {
        PrivacyViewModel(
            get(),
            get()
        )
    }
}