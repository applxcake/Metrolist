package com.metrolist.shared.ui.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.ai_translation_for_track
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_lyrics
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.decrease
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.edit_lyrics
import com.metrolist.shared.generated.resources.increase
import com.metrolist.shared.generated.resources.loading_provider_results
import com.metrolist.shared.generated.resources.lyrics_offset
import com.metrolist.shared.generated.resources.lyrics_offset_invalid_format
import com.metrolist.shared.generated.resources.lyrics_offset_out_of_range
import com.metrolist.shared.generated.resources.lyrics_providers_loading
import com.metrolist.shared.generated.resources.lyrics_romanize_title
import com.metrolist.shared.generated.resources.lyrics_timing_line_synced
import com.metrolist.shared.generated.resources.lyrics_timing_unsynced
import com.metrolist.shared.generated.resources.lyrics_timing_word_synced
import com.metrolist.shared.generated.resources.ms_unit
import com.metrolist.shared.generated.resources.no_provider_results_found
import com.metrolist.shared.generated.resources.offset_ms
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.refetch
import com.metrolist.shared.generated.resources.reset
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.search_lyrics
import com.metrolist.shared.generated.resources.song_artists
import com.metrolist.shared.generated.resources.song_title
import com.metrolist.shared.generated.resources.sources
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.Material3MenuGroup
import com.metrolist.shared.ui.components.Material3MenuItemData
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.viewmodels.LyricsUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenu(
    song: SongItem,
    lyricsUiState: LyricsUiState,
    isPlaying: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismiss: () -> Unit,
    onRefetch: (customTitle: String?, customArtist: String?) -> Unit,
    onLoadProviders: (customTitle: String?, customArtist: String?) -> Unit,
    onSelectProvider: (LyricsProviderResult) -> Unit,
    onOffsetChange: (Int) -> Unit,
    onSaveCustomLyrics: (String) -> Unit,
    onManualAiTranslationChange: ((Boolean) -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    var showOffsetDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showProviderDialog by remember { mutableStateOf(false) }

    var customTitleText by remember(song.id) { mutableStateOf(song.title) }
    var customArtistText by remember(song.id) { mutableStateOf(song.artists.joinToString { it.name }) }
    var editText by remember(lyricsUiState.rawLyrics) { mutableStateOf(TextFieldValue(lyricsUiState.rawLyrics.orEmpty())) }
    var isCopied by remember { mutableStateOf(false) }
    var romanizationEnabled by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var manualAiTranslationChecked by remember(lyricsUiState.manualAiTranslationEnabled) {
        mutableStateOf(lyricsUiState.manualAiTranslationEnabled)
    }

    // --- Offset Dialog ---
    if (showOffsetDialog) {
        LyricsOffsetDialog(
            initialOffsetMs = lyricsUiState.timingOffsetMs,
            onDismiss = { showOffsetDialog = false },
            onSave = {
                onOffsetChange(it)
                showOffsetDialog = false
            },
        )
    }

    // --- Edit Dialog ---
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(Res.string.edit_lyrics)) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 360.dp),
                    label = { Text(song.title) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveCustomLyrics(editText.text)
                        showEditDialog = false
                    },
                ) {
                    Text(stringResource(Res.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    // --- Choose Provider Dialog ---
    if (showProviderDialog) {
        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text(stringResource(Res.string.choose_lyrics)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (lyricsUiState.isProviderResultsLoading && lyricsUiState.providerResults.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = stringResource(Res.string.lyrics_providers_loading),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else if (lyricsUiState.providerResults.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.no_provider_results_found),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        if (lyricsUiState.isProviderResultsLoading) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = stringResource(Res.string.loading_provider_results),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        lyricsUiState.providerResults.forEach { result ->
                            Surface(
                                onClick = {
                                    onSelectProvider(result)
                                    showProviderDialog = false
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = result.providerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text =
                                            stringResource(
                                                when (result.timingKind) {
                                                    LyricsTimingKind.UNSYNCED -> Res.string.lyrics_timing_unsynced
                                                    LyricsTimingKind.LINE_SYNCED -> Res.string.lyrics_timing_line_synced
                                                    LyricsTimingKind.WORD_SYNCED -> Res.string.lyrics_timing_word_synced
                                                },
                                            ),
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
                TextButton(onClick = { showProviderDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }

    // --- Main Bottom Sheet ---
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = ComponentShapes.BottomSheetShape,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            ExpressiveMediaMenuHeader(
                title = song.title,
                subtitle = song.artists.joinToString { it.name },
                thumbnail = song.thumbnail,
                actions =
                    listOf(
                        MediaMenuHeaderAction(
                            icon = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                            onClick = onToggleLike,
                            isToggle = true,
                            isChecked = isLiked,
                        ),
                        MediaMenuHeaderAction(
                            icon = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                            onClick = onTogglePlayPause,
                            isPrimary = true,
                        ),
                    ),
            )

            // Primary actions: Edit, Refetch, Sources
            PlayerMenuPrimaryActions(
                actions =
                    listOf(
                        PlayerMenuAction(
                            icon = MetrolistIcons.Outlined.Edit,
                            title = stringResource(Res.string.edit),
                            onClick = {
                                editText = TextFieldValue(lyricsUiState.rawLyrics.orEmpty())
                                showEditDialog = true
                            },
                        ),
                        PlayerMenuAction(
                            icon = MetrolistIcons.Outlined.Cached,
                            title = stringResource(Res.string.refetch),
                            onClick = {
                                onRefetch(null, null)
                                onDismiss()
                            },
                        ),
                        PlayerMenuAction(
                            icon = MetrolistIcons.Outlined.Search,
                            title = stringResource(Res.string.sources),
                            onClick = {
                                val queryTitle = customTitleText.trim().ifEmpty { null }
                                val queryArtist = customArtistText.trim().ifEmpty { null }
                                onLoadProviders(queryTitle, queryArtist)
                                showProviderDialog = true
                            },
                        ),
                    ),
            )

            // Settings toggles & options in Material3MenuGroup
            Material3MenuGroup(
                items =
                    listOfNotNull(
                        if (Settings.shared.lyricsAiTranslationEnabled) {
                            Material3MenuItemData(
                                title = { Text(stringResource(Res.string.ai_translation_for_track)) },
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Translate,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    manualAiTranslationChecked = !manualAiTranslationChecked
                                    onManualAiTranslationChange?.invoke(manualAiTranslationChecked)
                                },
                                trailingContent = {
                                    ExpressiveSwitch(
                                        checked = manualAiTranslationChecked,
                                        onCheckedChange = {
                                            manualAiTranslationChecked = it
                                            onManualAiTranslationChange?.invoke(it)
                                        },
                                    )
                                },
                            )
                        } else {
                            null
                        },
                        Material3MenuItemData(
                            title = { Text(stringResource(Res.string.lyrics_romanize_title)) },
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
                        if (lyricsUiState.lyrics.any { it.time > 0L }) {
                            Material3MenuItemData(
                                title = { Text(stringResource(Res.string.lyrics_offset)) },
                                description = {
                                    val sign = if (lyricsUiState.timingOffsetMs > 0) "+" else ""
                                    Text(sign + stringResource(Res.string.offset_ms, lyricsUiState.timingOffsetMs))
                                },
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.FastForward,
                                        contentDescription = null,
                                    )
                                },
                                onClick = { showOffsetDialog = true },
                            )
                        } else {
                            null
                        },
                        Material3MenuItemData(
                            title = { Text(stringResource(Res.string.copy)) },
                            description = {
                                if (isCopied) {
                                    Text(stringResource(Res.string.copied), color = MaterialTheme.colorScheme.primary)
                                } else {
                                    Text(
                                        lyricsUiState.lyrics.firstOrNull()?.text ?: "",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.ContentCopy,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                val textToCopy =
                                    lyricsUiState.rawLyrics
                                        ?: lyricsUiState.lyrics.joinToString("\n") { it.text }
                                clipboard.setText(AnnotatedString(textToCopy))
                                isCopied = true
                                coroutineScope.launch {
                                    delay(1200)
                                    isCopied = false
                                }
                            },
                        ),
                    ),
            )

            // Inline Search Section matching Android design
            Text(
                text = stringResource(Res.string.search_lyrics),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = stringResource(Res.string.search_lyrics),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )

                    OutlinedTextField(
                        value = customTitleText,
                        onValueChange = { customTitleText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(Res.string.song_title)) },
                        trailingIcon = {
                            if (customTitleText.isNotEmpty()) {
                                IconButton(onClick = { customTitleText = "" }) {
                                    Icon(MetrolistIcons.Default.Close, contentDescription = null)
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                    )

                    OutlinedTextField(
                        value = customArtistText,
                        onValueChange = { customArtistText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(Res.string.song_artists)) },
                        trailingIcon = {
                            if (customArtistText.isNotEmpty()) {
                                IconButton(onClick = { customArtistText = "" }) {
                                    Icon(MetrolistIcons.Default.Close, contentDescription = null)
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(Res.string.cancel))
                        }

                        Button(
                            onClick = {
                                val queryTitle = customTitleText.trim().ifEmpty { null }
                                val queryArtist = customArtistText.trim().ifEmpty { null }
                                onRefetch(queryTitle, queryArtist)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                        ) {
                            Text(stringResource(Res.string.ok))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun LyricsOffsetDialog(
    initialOffsetMs: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var lyricsOffset by remember(initialOffsetMs) { mutableIntStateOf(initialOffsetMs.coerceIn(-3000, 3000)) }
    var textFieldValue by remember(initialOffsetMs) { mutableStateOf(initialOffsetMs.toString()) }
    val parsedOffset = textFieldValue.toIntOrNull()
    val inputError =
        when {
            parsedOffset == null -> stringResource(Res.string.lyrics_offset_invalid_format)
            parsedOffset !in -3000..3000 -> stringResource(Res.string.lyrics_offset_out_of_range)
            else -> null
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(Res.string.lyrics_offset),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextField(
                        value = textFieldValue,
                        onValueChange = { newText ->
                            textFieldValue = newText
                            newText.toIntOrNull()?.takeIf { it in -3000..3000 }?.let {
                                lyricsOffset = it
                            }
                        },
                        isError = inputError != null,
                        supportingText =
                            inputError?.let { error ->
                                { Text(text = error, style = MaterialTheme.typography.bodySmall) }
                            },
                        singleLine = true,
                        textStyle =
                            MaterialTheme.typography.displaySmall.copy(
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                            ),
                        modifier = Modifier.widthIn(min = 120.dp, max = 160.dp),
                        colors =
                            TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = stringResource(Res.string.ms_unit),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )

                    if (lyricsOffset != 0) {
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                lyricsOffset = 0
                                textFieldValue = "0"
                            },
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.Default.Refresh,
                                tint = MaterialTheme.colorScheme.primary,
                                contentDescription = stringResource(Res.string.reset),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = {
                            lyricsOffset = (lyricsOffset - 50).coerceIn(-3000, 3000)
                            textFieldValue = lyricsOffset.toString()
                        },
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Remove,
                            contentDescription = stringResource(Res.string.decrease),
                        )
                    }

                    Slider(
                        value = lyricsOffset.toFloat(),
                        onValueChange = { newValue ->
                            val rounded = (newValue / 50).toInt() * 50
                            lyricsOffset = rounded.coerceIn(-3000, 3000)
                            textFieldValue = lyricsOffset.toString()
                        },
                        valueRange = -3000f..3000f,
                        modifier = Modifier.weight(1f),
                    )

                    IconButton(
                        onClick = {
                            lyricsOffset = (lyricsOffset + 50).coerceIn(-3000, 3000)
                            textFieldValue = lyricsOffset.toString()
                        },
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Add,
                            contentDescription = stringResource(Res.string.increase),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.offset_ms, -3000),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(Res.string.offset_ms, 3000),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(lyricsOffset) },
                enabled = inputError == null,
            ) {
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
