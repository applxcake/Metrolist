package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.R
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.BlockedContent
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
    val context = LocalContext.current
    val pin = rememberSpeedDialToggle(artist)
    val isBlocked = BlockedContent.isArtistBlocked(artist.id)
    val model =
        artistMediaMenuModel(
            artist = artist,
            onDismiss = onDismiss,
            isPinned = pin.isPinned,
            isBlocked = isBlocked,
            onPlay = onPlay,
            onShuffle = onShuffle,
            onShare = onShare,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onTogglePin = pin.toggle,
            onBlock = {
                if (isBlocked) {
                    BlockedContent.unblockArtist(artist.id)
                    Toast.makeText(context, R.string.unblock, Toast.LENGTH_SHORT).show()
                } else {
                    BlockedContent.blockArtist(id = artist.id, name = artist.title, thumbnail = artist.thumbnail)
                    Toast
                        .makeText(
                            context,
                            context.resources.getQuantityString(R.plurals.blocked_artists_count, 1, 1),
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            },
            onHideFromLibrary = onHideFromLibrary,
        )
    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuSheetContent(model)
    }
}
