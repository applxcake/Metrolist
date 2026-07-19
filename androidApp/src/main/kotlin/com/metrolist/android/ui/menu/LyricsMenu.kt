/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.component.ExpressiveSwitch
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.component.NewAction
import com.metrolist.android.ui.component.NewActionGrid
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.ui.utils.ShowOffsetDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenu(
    lyrics: List<LyricsEntry>,
    rawLyrics: String? = null,
    songTitle: String,
    artistName: String,
    lyricsOffsetMs: Int = 0,
    providerResults: List<LyricsProviderResult> = emptyList(),
    isProviderResultsLoading: Boolean = false,
    providerResultsError: String? = null,
    manualAiTranslationEnabled: Boolean = false,
    onDismiss: () -> Unit,
    onNavigateToLyricsSettings: (() -> Unit)? = null,
    onRefetchLyrics: (() -> Unit)? = null,
    onOpenProviderChooser: (() -> Unit)? = null,
    onSelectProviderResult: ((LyricsProviderResult) -> Unit)? = null,
    onLyricsOffsetChange: ((Int) -> Unit)? = null,
    onManualAiTranslationChange: (Boolean) -> Unit = {},
    onEditLyrics: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current

    var showSearchDialog by rememberSaveable { mutableStateOf(false) }
    var searchTitleField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = songTitle)) }
    var searchArtistField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = artistName)) }

    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var editText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = rawLyrics.orEmpty())) }
    var showOffsetDialog by rememberSaveable { mutableStateOf(false) }
    var pendingOffsetMs by remember(lyricsOffsetMs) { mutableStateOf(lyricsOffsetMs) }
    var showProviderDialog by rememberSaveable { mutableStateOf(false) }

    // Toggle states
    var respectAgentPositioning by remember { mutableStateOf(Settings.shared.respectAgentPositioning) }
    var manualAiTranslationChecked by remember(manualAiTranslationEnabled) { mutableStateOf(manualAiTranslationEnabled) }

    if (showOffsetDialog) {
        AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text("Lyrics offset") },
            text = {
                ShowOffsetDialog(
                    initialOffsetMs = lyricsOffsetMs,
                    onOffsetChange = { pendingOffsetMs = it },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onLyricsOffsetChange?.invoke(pendingOffsetMs)
                    showOffsetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showOffsetDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showProviderDialog) {
        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text("Choose lyrics") },
            text = {
                when {
                    isProviderResultsLoading -> ContainedLoadingIndicator()
                    providerResults.isEmpty() -> Text(providerResultsError ?: "No provider results found")
                    else -> LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(providerResults.size) { index ->
                            val result = providerResults[index]
                            TextButton(
                                onClick = {
                                    onSelectProviderResult?.invoke(result)
                                    showProviderDialog = false
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(result.providerName)
                                    Text(
                                        result.timingKind.name.lowercase().replace('_', ' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showProviderDialog = false }) { Text("Cancel") }
            },
        )
    }

    // --- Edit Lyrics Dialog ---
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(songTitle) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().height(360.dp),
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
                        context.startActivitySafely(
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
    AdaptiveModalBottomSheet(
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
                    actions = listOfNotNull(
                        onEditLyrics?.let { NewAction(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Edit",
                            onClick = {
                                editText = TextFieldValue(rawLyrics.orEmpty())
                                showEditDialog = true
                            },
                        ) },
                        onRefetchLyrics?.let { refetch -> NewAction(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Cached,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Refetch",
                            onClick = {
                                refetch()
                                onDismiss()
                            },
                        ) },
                        onOpenProviderChooser?.let { openChooser -> NewAction(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Sources",
                            onClick = {
                                showProviderDialog = true
                                openChooser()
                            },
                        ) },
                        onLyricsOffsetChange?.takeIf { lyrics.any { it.time > 0L } }?.let { NewAction(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Default.Speed,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = "Offset",
                            onClick = {
                                pendingOffsetMs = lyricsOffsetMs
                                showOffsetDialog = true
                            },
                        ) },
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Search,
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
                                    imageVector = MetrolistIcons.Outlined.ContentCopy,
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
                    items = listOfNotNull(
                        Material3MenuItemData(
                            title = { Text("Respect agent positioning") },
                            description = { Text("Follow agent positioning hints in lyrics") },
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Edit,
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
                            title = { Text("AI translation for this track") },
                            description = {
                                Text(
                                    if (Settings.shared.lyricsAiActivationMode == "Manual") {
                                        "Manual mode: translate or hide this track"
                                    } else {
                                        "Automatic mode still uses cached translations first"
                                    },
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Translate,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                if (Settings.shared.lyricsAiTranslationEnabled) {
                                    manualAiTranslationChecked = !manualAiTranslationChecked
                                    onManualAiTranslationChange(manualAiTranslationChecked)
                                }
                            },
                            trailingContent = {
                                ExpressiveSwitch(
                                    checked = manualAiTranslationChecked,
                                    enabled = Settings.shared.lyricsAiTranslationEnabled,
                                    onCheckedChange = {
                                        manualAiTranslationChecked = it
                                        onManualAiTranslationChange(it)
                                    },
                                )
                            },
                        ),
                        onNavigateToLyricsSettings?.let { navigate -> Material3MenuItemData(
                            title = { Text("Lyrics settings") },
                            description = { Text("Providers, translation, and romanization") },
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Settings,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                navigate()
                                onDismiss()
                            },
                        ) },
                    ),
                )
            }
        }
    }
}
