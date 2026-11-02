package com.metrolist.android.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.metrolist.android.viewmodels.AboutArtistViewModel
import com.metrolist.android.viewmodels.ArtistViewModel
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.screens.AboutArtistContent
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun AboutArtistScreen(
    artistId: String,
    artistName: String,
    onBackClick: () -> Unit,
    initialInfo: ArtistItem? = null,
    artistViewModel: ArtistViewModel =
        koinViewModel(
            key = "about_artist_yt_$artistId",
            parameters = { parametersOf(artistId) },
        ),
    aboutViewModel: AboutArtistViewModel =
        koinViewModel(
            key = "about_artist_lfm_$artistId",
            parameters = { parametersOf(artistId, artistName) },
        ),
) {
    BackHandler { onBackClick() }

    val artistUiState by artistViewModel.shared.uiState.collectAsState()
    val info = artistUiState.artistInfo ?: initialInfo
    val uiState by aboutViewModel.shared.uiState.collectAsState()
    LaunchedEffect(info, artistUiState.errorMessage, Settings.shared.lastResolvedContentLanguage) {
        if (info != null || artistUiState.errorMessage != null) {
            aboutViewModel.shared.load()
        }
    }
    AboutArtistContent(
        artistName = artistName,
        info = info,
        uiState = uiState,
        onBackClick = onBackClick,
    )
}
