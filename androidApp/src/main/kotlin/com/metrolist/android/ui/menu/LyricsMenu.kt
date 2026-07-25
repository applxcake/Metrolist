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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.ExpressiveSwitch
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.component.NewAction
import com.metrolist.android.ui.component.NewActionGrid
import com.metrolist.android.ui.utils.ShowOffsetDialog
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons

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
    val resources = LocalResources.current

    var showSearchDialog by rememberSaveable { mutableStateOf(false) }
    var searchTitleField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = songTitle)) }
    var searchArtistField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = artistName)) }

    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var editText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = rawLyrics.orEmpty())) }
    var showOffsetDialog by rememberSaveable { mutableStateOf(false) }
    var pendingOffsetMs by remember(lyricsOffsetMs) { mutableStateOf(lyricsOffsetMs) }
    var pendingOffsetValid by rememberSaveable { mutableStateOf(true) }
    var showProviderDialog by rememberSaveable { mutableStateOf(false) }

    // Toggle states
    var respectAgentPositioning by remember { mutableStateOf(Settings.shared.respectAgentPositioning) }
    var romanizationEnabled by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var manualAiTranslationChecked by remember(manualAiTranslationEnabled) { mutableStateOf(manualAiTranslationEnabled) }

    if (showOffsetDialog) {
        AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text(stringResource(R.string.lyrics_offset)) },
            text = {
                ShowOffsetDialog(
                    initialOffsetMs = lyricsOffsetMs,
                    onOffsetChange = { pendingOffsetMs = it },
                    onValidityChange = { pendingOffsetValid = it },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onLyricsOffsetChange?.invoke(pendingOffsetMs)
                        showOffsetDialog = false
                    },
                    enabled = pendingOffsetValid,
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOffsetDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showProviderDialog) {
        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text(stringResource(R.string.choose_lyrics)) },
            text = {
                when {
                    isProviderResultsLoading -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ContainedLoadingIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text(
                                stringResource(R.string.lyrics_providers_loading),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    providerResults.isEmpty() -> {
                        Text(providerResultsError ?: stringResource(R.string.no_lyrics_provider_results))
                    }

                    else -> {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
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
                                            result.timingKind.name
                                                .lowercase()
                                                .replace('_', ' '),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (!isProviderResultsLoading && providerResults.isEmpty() && onOpenProviderChooser != null) {
                    TextButton(onClick = onOpenProviderChooser) { Text(stringResource(R.string.retry)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showProviderDialog = false }) { Text(stringResource(R.string.cancel)) }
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
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    singleLine = false,
                    label = { Text(stringResource(R.string.edit_lyrics)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEditLyrics?.invoke(editText.text)
                    showEditDialog = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    // --- Search Lyrics Dialog ---
    if (showSearchDialog) {
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text(stringResource(R.string.search_lyrics)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = searchTitleField,
                        onValueChange = { searchTitleField = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.song_title)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchArtistField,
                        onValueChange = { searchArtistField = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.song_artists)) },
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
                    } catch (_: Exception) {
                    }
                }) { Text(stringResource(R.string.search_online)) }
            },
            dismissButton = {
                TextButton(onClick = { showSearchDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    // --- Main Bottom Sheet ---
    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            contentPadding =
                PaddingValues(
                    bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
        ) {
            // Action row: Edit, Refetch, Search, Copy
            item {
                NewActionGrid(
                    actions =
                        listOfNotNull(
                            onEditLyrics?.let {
                                NewAction(
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    text = stringResource(R.string.edit),
                                    onClick = {
                                        editText = TextFieldValue(rawLyrics.orEmpty())
                                        showEditDialog = true
                                    },
                                )
                            },
                            onRefetchLyrics?.let { refetch ->
                                NewAction(
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.Cached,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    text = stringResource(R.string.refetch),
                                    onClick = {
                                        refetch()
                                        onDismiss()
                                    },
                                )
                            },
                            onOpenProviderChooser?.let { openChooser ->
                                NewAction(
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.AccountTree,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    text = stringResource(R.string.lyrics_sources),
                                    onClick = {
                                        showProviderDialog = true
                                        openChooser()
                                    },
                                )
                            },
                            onLyricsOffsetChange?.takeIf { lyrics.any { it.time > 0L } }?.let {
                                NewAction(
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Default.Speed,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    text = stringResource(R.string.lyrics_offset_short),
                                    onClick = {
                                        pendingOffsetMs = lyricsOffsetMs
                                        pendingOffsetValid = true
                                        showOffsetDialog = true
                                    },
                                )
                            },
                            NewAction(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                text = stringResource(R.string.search),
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
                                text = stringResource(R.string.copy),
                                onClick = {
                                    val text = lyrics.joinToString("\n") { it.text }
                                    if (text.isNotBlank()) {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Lyrics", text))
                                        Toast
                                            .makeText(
                                                context,
                                                resources.getString(R.string.copied_to_clipboard),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                    }
                                    onDismiss()
                                },
                            ),
                            NewAction(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                text = stringResource(R.string.share_lyrics),
                                onClick = {
                                    val text = lyrics.joinToString("\n") { it.text }.trim()
                                    if (text.isNotEmpty()) {
                                        val intent =
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "$songTitle - $artistName")
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                        context.startActivity(
                                            Intent.createChooser(intent, resources.getString(R.string.share_lyrics)),
                                        )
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
                    items =
                        listOfNotNull(
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.lyrics_romanize_title)) },
                                description = { Text(stringResource(R.string.romanize_current_track)) },
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Translate,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    romanizationEnabled = !romanizationEnabled
                                    Settings.shared.lyricsRomanizationEnabled = romanizationEnabled
                                },
                                trailingContent = {
                                    ExpressiveSwitch(
                                        checked = romanizationEnabled,
                                        onCheckedChange = {
                                            romanizationEnabled = it
                                            Settings.shared.lyricsRomanizationEnabled = it
                                        },
                                    )
                                },
                            ),
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.lyrics_respect_agent_positioning)) },
                                description = { Text(stringResource(R.string.lyrics_respect_agent_positioning_description)) },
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
                                title = { Text(stringResource(R.string.ai_translation_for_track)) },
                                description = {
                                    Text(
                                        if (Settings.shared.lyricsAiActivationMode == "Manual") {
                                            stringResource(R.string.ai_translation_manual_mode_description)
                                        } else {
                                            stringResource(R.string.ai_translation_automatic_mode_description)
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
                            onNavigateToLyricsSettings?.let { navigate ->
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.lyrics_settings)) },
                                    description = { Text(stringResource(R.string.lyrics_settings_description)) },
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
                                )
                            },
                        ),
                )
            }
        }
    }
}
