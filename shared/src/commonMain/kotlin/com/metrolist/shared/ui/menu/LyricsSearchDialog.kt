@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_lyrics
import com.metrolist.shared.generated.resources.search_online
import com.metrolist.shared.generated.resources.song_artists
import com.metrolist.shared.generated.resources.song_title
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import io.ktor.http.URLBuilder
import org.jetbrains.compose.resources.stringResource

@Composable
fun LyricsSearchDialog(
    initialTitle: String,
    initialArtist: String,
    onDismiss: () -> Unit,
    onSearch: (title: String, artist: String?) -> Unit,
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var artist by remember(initialArtist) { mutableStateOf(initialArtist) }
    val uriHandler = LocalUriHandler.current
    val lyricsLabel = stringResource(Res.string.lyrics)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.search_lyrics)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 360.dp).verticalScrollWithDrag(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.song_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(stringResource(Res.string.song_artists)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = {
                        val url =
                            URLBuilder("https://www.google.com/search")
                                .apply {
                                    parameters.append("q", "${artist.trim()} ${title.trim()} $lyricsLabel")
                                }.buildString()
                        uriHandler.openUri(url)
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.search_online)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSearch(title.trim(), artist.trim().ifEmpty { null })
            }, enabled = title.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.search))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
        },
    )
}
