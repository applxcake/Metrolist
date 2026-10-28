@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.delete_playlist_question
import com.metrolist.shared.generated.resources.playlist_name
import com.metrolist.shared.generated.resources.playlist_update_failed
import com.metrolist.shared.generated.resources.rename_playlist
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.ui.components.AlertDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal class MobilePlaylistEditor(
    private val scope: CoroutineScope,
    private val rename: suspend (String, String) -> Result<Unit>,
    private val delete: suspend (String) -> Result<Unit>,
    private val canEditRemote: () -> Boolean = { false },
) {
    var playlist by mutableStateOf<PlaylistItem?>(null)
        private set
    var deleting by mutableStateOf(false)
        private set
    var name by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun show(
        playlist: PlaylistItem,
        deleting: Boolean,
    ) {
        if (busy || (!playlist.isLocal && (!playlist.isEditable || !canEditRemote()))) return
        this.playlist = playlist
        this.deleting = deleting
        name = playlist.title
        failed = false
    }

    fun dismiss() {
        if (!busy) playlist = null
    }

    fun confirm() {
        val selected = playlist ?: return
        if (!selected.isLocal && !canEditRemote()) {
            failed = true
            return
        }
        val requestedName = name.trim()
        if (busy || (!deleting && requestedName.isEmpty())) return
        val deleteRequested = deleting
        busy = true
        failed = false
        scope.launch {
            try {
                val result = if (deleteRequested) delete(selected.id) else rename(selected.id, requestedName)
                if (result.isSuccess) playlist = null else failed = true
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun MobilePlaylistEditDialog(editor: MobilePlaylistEditor) {
    val playlist = editor.playlist ?: return
    AlertDialog(
        onDismissRequest = editor::dismiss,
        title = { Text(stringResource(if (editor.deleting) Res.string.delete_playlist_question else Res.string.rename_playlist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editor.deleting) {
                    Text(playlist.title)
                } else {
                    OutlinedTextField(
                        value = editor.name,
                        onValueChange = { editor.name = it },
                        label = { Text(stringResource(Res.string.playlist_name)) },
                        singleLine = true,
                        enabled = !editor.busy,
                    )
                }
                if (editor.failed) {
                    Text(stringResource(Res.string.playlist_update_failed), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !editor.busy && (editor.deleting || editor.name.isNotBlank()),
                onClick = editor::confirm,
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(if (editor.deleting) Res.string.delete else Res.string.save)) }
        },
        dismissButton = {
            TextButton(
                enabled = !editor.busy,
                onClick = editor::dismiss,
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.cancel)) }
        },
    )
}
