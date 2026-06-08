/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.metrolist.android.ui.component.ExpressiveSwitch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.component.NewAction
import com.metrolist.android.ui.component.NewActionGrid
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenu(
    lyrics: List<LyricsEntry>,
    songTitle: String,
    artistName: String,
    onDismiss: () -> Unit,
    onNavigateToLyricsSettings: () -> Unit = {},
    onRefetchLyrics: () -> Unit = {},
    onEditLyrics: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current

    var showSearchDialog by rememberSaveable { mutableStateOf(false) }
    var searchTitleField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = songTitle)) }
    var searchArtistField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = artistName)) }

    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var editText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = lyrics.joinToString("\n") { it.text })) }

    // Toggle states
    var respectAgentPositioning by remember { mutableStateOf(Settings.shared.respectAgentPositioning) }
    var showIntervalIndicator by remember { mutableStateOf(true) }
    var isRomanizationChecked by remember { mutableStateOf(true) }
    var lyricsOffset by rememberSaveable { mutableStateOf(0) }

    // --- Edit Lyrics Dialog ---
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(songTitle) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                    singleLine = false,
                    label = { Text("Edit lyrics") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEditLyrics?.invoke(editText.text)
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            },
        )
    }

    // --- Search Lyrics Dialog ---
    if (showSearchDialog) {
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Search lyrics") },
            text = {
                Column {
                    OutlinedTextField(
                        value = searchTitleField,
                        onValueChange = { searchTitleField = it },
                        singleLine = true,
                        label = { Text("Song title") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchArtistField,
                        onValueChange = { searchArtistField = it },
                        singleLine = true,
                        label = { Text("Song artists") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSearchDialog = false
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_WEB_SEARCH).apply {
                                putExtra(
                                    android.app.SearchManager.QUERY,
                                    "${searchArtistField.text} ${searchTitleField.text} lyrics",
                                )
                            },
                        )
                    } catch (_: Exception) { }
                }) { Text("Search online") }
            },
            dismissButton = {
                TextButton(onClick = { showSearchDialog = false }) { Text("Cancel") }
            },
        )
    }

    // --- Main Bottom Sheet ---
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            // Action row: Edit, Refetch, Search, Copy
            item {
                NewActionGrid(
                    actions = listOf(
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Edit",
                            onClick = {
                                editText = TextFieldValue(lyrics.joinToString("\n") { it.text })
                                showEditDialog = true
                            },
                        ),
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Cached,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Refetch",
                            onClick = {
                                onRefetchLyrics()
                                onDismiss()
                            },
                        ),
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Search",
                            onClick = {
                                searchTitleField = TextFieldValue(text = songTitle)
                                searchArtistField = TextFieldValue(text = artistName)
                                showSearchDialog = true
                            },
                        ),
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Copy",
                            onClick = {
                                val text = lyrics.joinToString("\n") { it.text }
                                if (text.isNotBlank()) {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Lyrics", text))
                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                                onDismiss()
                            },
                        ),
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
                    columns = 4,
                )
            }

            // Settings toggles
            item {
                Material3MenuGroup(
                    items = listOf(
                        Material3MenuItemData(
                            title = { Text("Respect agent positioning") },
                            description = { Text("Follow agent positioning hints in lyrics") },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                respectAgentPositioning = !respectAgentPositioning
                                Settings.shared.respectAgentPositioning = respectAgentPositioning
                            },
                            trailingContent = {
                                ExpressiveSwitch(
                                    checked = respectAgentPositioning,
                                    onCheckedChange = {
                                        respectAgentPositioning = it
                                        Settings.shared.respectAgentPositioning = it
                                    },
                                )
                            },
                        ),
                        Material3MenuItemData(
                            title = { Text("Show interval indicator") },
                            description = { Text("Display gaps between lyric sections") },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showIntervalIndicator = !showIntervalIndicator
                            },
                            trailingContent = {
                                ExpressiveSwitch(
                                    checked = showIntervalIndicator,
                                    onCheckedChange = { showIntervalIndicator = it },
                                )
                            },
                        ),
                        Material3MenuItemData(
                            title = { Text("Lyrics offset") },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.FastForward,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                onDismiss()
                            },
                            trailingContent = {
                                Text(
                                    text = "${if (lyricsOffset >= 0) "+" else ""}${lyricsOffset}ms",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        ),
                        Material3MenuItemData(
                            title = { Text("Romanize current track") },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Translate,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                isRomanizationChecked = !isRomanizationChecked
                            },
                            trailingContent = {
                                ExpressiveSwitch(
                                    checked = isRomanizationChecked,
                                    onCheckedChange = { isRomanizationChecked = it },
                                )
                            },
                        ),
                    ),
                )
            }
        }
    }
}
