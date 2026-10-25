package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.move_down
import com.metrolist.shared.generated.resources.move_up
import com.metrolist.shared.generated.resources.playlist_reorder
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ReorderMenu(
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { expanded = true }, modifier = Modifier.tvFocusHighlight(CircleShape)) {
            Icon(MetrolistIcons.Outlined.DragIndicator, stringResource(Res.string.playlist_reorder))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.move_up)) },
                modifier = Modifier.tvFocusHighlight(),
                enabled = onMoveUp != null,
                onClick = {
                    expanded = false
                    onMoveUp?.invoke()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.move_down)) },
                modifier = Modifier.tvFocusHighlight(),
                enabled = onMoveDown != null,
                onClick = {
                    expanded = false
                    onMoveDown?.invoke()
                },
            )
        }
    }
}
