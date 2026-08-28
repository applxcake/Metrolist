package com.metrolist.android.ui.menu

import androidx.compose.runtime.Composable
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.artistMediaMenuModel

@Composable
fun ArtistMenu(
    artist: ArtistItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
) {
    val pin = rememberSpeedDialToggle(artist)
    val model =
        artistMediaMenuModel(
            artist = artist,
            onDismiss = onDismiss,
            isPinned = pin.isPinned,
            onPlay = onPlay,
            onShuffle = onShuffle,
            onShare = onShare,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onTogglePin = pin.toggle,
            onHideFromLibrary = onHideFromLibrary,
        )
    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuSheetContent(model)
    }
}
