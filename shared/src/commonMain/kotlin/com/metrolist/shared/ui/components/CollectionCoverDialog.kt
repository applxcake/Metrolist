package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_from_library
import com.metrolist.shared.generated.resources.edit_playlist_cover
import com.metrolist.shared.generated.resources.playlist_cover_update_failed
import com.metrolist.shared.generated.resources.remove_custom_image
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionCoverDialog(
    hasCover: Boolean,
    busy: Boolean,
    failed: Boolean,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(Res.string.edit_playlist_cover)) },
        text = {
            Column {
                TextButton(onClick = onChoose, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.choose_from_library))
                }
                if (hasCover) {
                    TextButton(onClick = onRemove, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.remove_custom_image))
                    }
                }
                if (failed) Text(stringResource(Res.string.playlist_cover_update_failed))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
