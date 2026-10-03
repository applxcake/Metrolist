/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.utils.shareLyricsImage
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.components.lyrics.LyricsShareDialog
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveMediaMenuHeader
import com.metrolist.shared.ui.menu.LyricsSearchDialog
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.ui.utils.setText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenu(
    lyrics: List<LyricsEntry>,
    songId: String,
    rawLyrics: String? = null,
    songTitle: String,
    artistName: String,
    searchTitle: String = songTitle,
    searchArtist: String = artistName,
    artworkUrl: String? = null,
    lyricsOffsetMs: Int = 0,
    manualAiTranslationEnabled: Boolean = false,
    providerResults: List<LyricsProviderResult> = emptyList(),
    isProviderResultsLoading: Boolean = false,
    onDismiss: () -> Unit,
    onRefetchLyrics: ((title: String?, artist: String?) -> Unit)? = null,
    onLoadProviderResults: ((title: String?, artist: String?) -> Unit)? = null,
    onSelectProviderResult: ((LyricsProviderResult) -> Unit)? = null,
    onShowLyricsOffset: (() -> Unit)? = null,
    onManualAiTranslationChange: (Boolean) -> Unit = {},
    onEditLyrics: ((String) -> Unit)? = null,
    onNewAiTranslation: () -> Unit = {},
) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.copied)
    val shareTitle = stringResource(R.string.share_lyrics)
    var showShareDialog by remember(songId) { mutableStateOf(false) }
    if (showShareDialog) {
        LyricsShareDialog(
            lyrics = lyrics,
            songId = songId,
            title = songTitle,
            artist = artistName,
            artworkUrl = artworkUrl,
            exportLabel = stringResource(R.string.share),
            onExport = { shareLyricsImage(context, it, shareTitle) },
            onShareText = { text ->
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        },
                        shareTitle,
                    ),
                )
            },
            onDismiss = { showShareDialog = false },
        )
    }

    var showSearchDialog by rememberSaveable { mutableStateOf(false) }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var editText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = rawLyrics.orEmpty())) }
    var showProviderDialog by rememberSaveable { mutableStateOf(false) }

    if (showSearchDialog) {
        LyricsSearchDialog(
            initialTitle = searchTitle,
            initialArtist = searchArtist,
            onDismiss = { showSearchDialog = false },
            onSearch = { title, artist ->
                onLoadProviderResults?.invoke(title, artist)
                showSearchDialog = false
                showProviderDialog = true
            },
        )
    }

    // Toggle states
    var romanizationEnabled by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var manualAiTranslationChecked by remember(manualAiTranslationEnabled) { mutableStateOf(manualAiTranslationEnabled) }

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

    // --- Choose Lyrics / Sources Dialog ---
    if (showProviderDialog) {
        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text(stringResource(R.string.choose_lyrics)) },
            text = {
                when {
                    isProviderResultsLoading && providerResults.isEmpty() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = stringResource(R.string.lyrics_providers_loading),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    providerResults.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.no_lyrics_provider_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isProviderResultsLoading) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = stringResource(R.string.lyrics_providers_loading),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            providerResults.forEach { result ->
                                Card(
                                    onClick = {
                                        onSelectProviderResult?.invoke(result)
                                        showProviderDialog = false
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors =
                                        CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = result.providerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text =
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
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showProviderDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    // --- Main Bottom Sheet ---
    val menuCardColors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = ComponentShapes.BottomSheetShape,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding =
                PaddingValues(
                    bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
        ) {
            // Header: Title, Artist, Thumbnail
            item {
                ExpressiveMediaMenuHeader(
                    title = songTitle,
                    subtitle = artistName,
                    thumbnail = artworkUrl,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            // Action row: Edit, Refetch, Sources
            item {
                PlayerMenuPrimaryActions(
                    actions =
                        listOfNotNull(
                            onEditLyrics?.let {
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Edit,
                                    title = stringResource(R.string.edit),
                                    onClick = {
                                        editText = TextFieldValue(rawLyrics.orEmpty())
                                        showEditDialog = true
                                    },
                                )
                            },
                            onRefetchLyrics?.let { refetch ->
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Cached,
                                    title = stringResource(R.string.refetch),
                                    onClick = { refetch(searchTitle, searchArtist) },
                                )
                            },
                            onLoadProviderResults?.let {
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Search,
                                    title = stringResource(R.string.sources),
                                    onClick = {
                                        showSearchDialog = true
                                    },
                                )
                            },
                            PlayerMenuAction(
                                icon = MetrolistIcons.Outlined.ContentCopy,
                                title = stringResource(R.string.copy),
                                onClick = {
                                    scope.launch {
                                        clipboard.setText(LyricsUtils.toPlainText(lyrics))
                                        Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
                                    }
                                },
                            ),
                        ),
                )
            }

            // Settings toggles and relocated actions
            item {
                Material3MenuGroup(
                    items =
                        listOfNotNull(
                            if (lyrics.any { it.text.isNotBlank() }) {
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.share_lyrics)) },
                                    cardColors = menuCardColors,
                                    icon = { Icon(MetrolistIcons.Outlined.Share, contentDescription = null) },
                                    onClick = { showShareDialog = true },
                                )
                            } else {
                                null
                            },
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.ai_translation_for_track)) },
                                cardColors = menuCardColors,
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
                            if (manualAiTranslationChecked) {
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.ai_translation_new_title)) },
                                    description = { Text(stringResource(R.string.ai_translation_new_desc)) },
                                    cardColors = menuCardColors,
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.Cached,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        onNewAiTranslation()
                                    },
                                )
                            } else {
                                null
                            },
                            if (lyrics.any { !it.translatedText.isNullOrBlank() }) {
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.lyrics_show_translations)) },
                                    cardColors = menuCardColors,
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.Translate,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        Settings.shared.lyricsShowTranslations = !Settings.shared.lyricsShowTranslations
                                    },
                                    trailingContent = {
                                        ExpressiveSwitch(
                                            checked = Settings.shared.lyricsShowTranslations,
                                            onCheckedChange = { Settings.shared.lyricsShowTranslations = it },
                                        )
                                    },
                                )
                            } else {
                                null
                            },
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.lyrics_romanize_title)) },
                                cardColors = menuCardColors,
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
                            onShowLyricsOffset?.takeIf { lyrics.any { it.time > 0L } }?.let { showOffset ->
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.lyrics_offset)) },
                                    description = { Text("${lyricsOffsetMs}ms") },
                                    cardColors = menuCardColors,
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.FastForward,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        onDismiss()
                                        showOffset()
                                    },
                                )
                            },
                        ),
                )
            }
        }
    }
}
