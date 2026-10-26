@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.edit_song
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.ui.components.AlertDialog
import org.jetbrains.compose.resources.stringResource

@Composable
fun EditSongDialog(
    title: String,
    artist: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editedTitle by remember(title) { mutableStateOf(title) }
    var editedArtist by remember(artist) { mutableStateOf(artist) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.edit_song)) },
        text = {
            Column {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text(stringResource(Res.string.title)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = editedArtist,
                    onValueChange = { editedArtist = it },
                    label = { Text(stringResource(Res.string.artist)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = editedTitle.isNotBlank() && editedArtist.isNotBlank(),
                onClick = { onSave(editedTitle.trim(), editedArtist.trim()) },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) } },
    )
}
