package com.metrolist.shared.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.deselect_all
import com.metrolist.shared.generated.resources.done
import com.metrolist.shared.generated.resources.n_selected
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.remove_from_playlist
import com.metrolist.shared.generated.resources.select_all
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun SongSelectionControls(
    selectedCount: Int,
    allSelected: Boolean,
    onDone: () -> Unit,
    onSelectAll: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(pluralStringResource(Res.plurals.n_selected, selectedCount, selectedCount))
        TextButton(onClick = onDone) { Text(stringResource(Res.string.done)) }
        TextButton(onClick = onSelectAll) { Text(stringResource(if (allSelected) Res.string.deselect_all else Res.string.select_all)) }
        TextButton(onClick = onPlayNext, enabled = selectedCount > 0) { Text(stringResource(Res.string.play_next)) }
        TextButton(onClick = onAddToQueue, enabled = selectedCount > 0) { Text(stringResource(Res.string.add_to_queue)) }
        TextButton(onClick = onDownload, enabled = selectedCount > 0) { Text(stringResource(Res.string.action_download)) }
        TextButton(onClick = onAddToPlaylist, enabled = selectedCount > 0) { Text(stringResource(Res.string.add_to_playlist)) }
        onRemove?.let {
            TextButton(onClick = it, enabled = selectedCount > 0) { Text(stringResource(Res.string.remove_from_playlist)) }
        }
    }
}
