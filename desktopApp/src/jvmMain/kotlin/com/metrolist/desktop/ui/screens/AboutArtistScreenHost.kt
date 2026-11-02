package com.metrolist.desktop.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.metrolist.desktop.state.content.ArtistState
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.screens.AboutArtistContent
import com.metrolist.shared.viewmodels.AboutArtistViewModel
import com.metrolist.shared.viewmodels.artistCatalogTitles

@Composable
fun AboutArtistScreenHost(
    artistId: String,
    artistName: String,
) {
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val viewModel = remember(artistId, artistName) { AboutArtistViewModel(artistId, artistName, scope) }
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel, ArtistState.isArtistLoading, Settings.shared.lastResolvedContentLanguage) {
        if (!ArtistState.isArtistLoading) viewModel.load(artistCatalogTitles(ArtistState.artistData))
    }
    AboutArtistContent(
        artistName = artistName,
        info = ArtistState.artistData["header"]?.firstOrNull() as? ArtistItem,
        uiState = uiState,
        onBackClick = { navigator.goBack() },
    )
}
