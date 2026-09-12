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
    isPlaying: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismiss: () -> Unit,
    onRefetch: (customTitle: String?, customArtist: String?) -> Unit,
    onLoadProviders: (customTitle: String?, customArtist: String?) -> Unit,
    onSelectProvider: (LyricsProviderResult) -> Unit,
    onOffsetChange: (Int) -> Unit,
    onSaveCustomLyrics: (String) -> Unit,
    onManualAiTranslationChange: ((Boolean) -> Unit)? = null,
) {
    LyricsMenu(
        song = song,
        lyricsUiState = lyricsUiState,
        isPlaying = isPlaying,
        isLiked = isLiked,
        onToggleLike = onToggleLike,
        onTogglePlayPause = onTogglePlayPause,
        onDismiss = onDismiss,
        onRefetch = onRefetch,
        onLoadProviders = onLoadProviders,
        onSelectProvider = onSelectProvider,
        onOffsetChange = onOffsetChange,
        onSaveCustomLyrics = onSaveCustomLyrics,
        onManualAiTranslationChange = onManualAiTranslationChange,
    )
}
