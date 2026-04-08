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
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

val viewModelsModule = module {
    // List of view models
    viewModel<AlbumViewModel>()
    viewModel<ArtistViewModel>()
    viewModel<PlaybackViewModel>()
    viewModel<AccountViewModel>()
    viewModel<HistoryViewModel>()
    viewModel {
        HomeViewModel(
            get()
        )
    }
    viewModel<SearchViewModel>()
    viewModel<SettingsViewModel>()
    viewModel<PlaylistViewModel>()
    viewModel {
        com.metrolist.music.viewmodels.HomeViewModel(
            get(),
            get()
        )
    }

    viewModel {
        PlayerViewModel(
            get(),
            get(),
            get()
        )
    }

    viewModel {
        PrivacyViewModel(
            get(),
            get()
        )
    }
}