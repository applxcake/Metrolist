package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.menu.LyricsMenu
import com.metrolist.shared.viewmodels.LyricsUiState

@Composable
fun MobileLyricsMenu(
    song: SongItem,
    lyricsUiState: LyricsUiState,
    onDismiss: () -> Unit,
    onRefetch: (customTitle: String?, customArtist: String?) -> Unit,
    onLoadProviders: (customTitle: String?, customArtist: String?) -> Unit,
    onSelectProvider: (LyricsProviderResult) -> Unit,
    onShowLyricsOffset: () -> Unit,
    onSaveCustomLyrics: (String) -> Unit,
    onManualAiTranslationChange: ((Boolean) -> Unit)? = null,
) {
    LyricsMenu(
        song = song,
        lyricsUiState = lyricsUiState,
        onDismiss = onDismiss,
        onRefetch = onRefetch,
        onLoadProviders = onLoadProviders,
        onSelectProvider = onSelectProvider,
        onShowLyricsOffset = onShowLyricsOffset,
        onSaveCustomLyrics = onSaveCustomLyrics,
        onManualAiTranslationChange = onManualAiTranslationChange,
    )
}
