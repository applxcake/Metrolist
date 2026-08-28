/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.utils.ShowOffsetDialog
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveMediaMenuHeader
import com.metrolist.shared.ui.menu.MediaMenuHeader
import com.metrolist.shared.ui.menu.MediaMenuHeaderAction
import com.metrolist.shared.ui.theme.ComponentShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsMenu(
    lyrics: List<LyricsEntry>,
    rawLyrics: String? = null,
    songTitle: String,
    artistName: String,
    artworkUrl: String? = null,
    isLiked: Boolean = false,
    isPlaying: Boolean = false,
    volume: Float = 1f,
    lyricsOffsetMs: Int = 0,
    manualAiTranslationEnabled: Boolean = false,
    providerResults: List<LyricsProviderResult> = emptyList(),
    isProviderResultsLoading: Boolean = false,
    providerResultsError: String? = null,
    onDismiss: () -> Unit,
    onRefetchLyrics: ((title: String?, artist: String?) -> Unit)? = null,
    onLoadProviderResults: ((title: String?, artist: String?) -> Unit)? = null,
    onSelectProviderResult: ((LyricsProviderResult) -> Unit)? = null,
    onLyricsOffsetChange: ((Int) -> Unit)? = null,
    onManualAiTranslationChange: (Boolean) -> Unit = {},
    onEditLyrics: ((String) -> Unit)? = null,
    onToggleLike: () -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onVolumeChange: (Float) -> Unit = {},
    onNewAiTranslation: () -> Unit = {},
) {
    val context = LocalContext.current

    val titleFieldState = rememberTextFieldState(initialText = songTitle)
    val artistFieldState = rememberTextFieldState(initialText = artistName)

    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var editText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = rawLyrics.orEmpty())) }
    var showOffsetDialog by rememberSaveable { mutableStateOf(false) }
    var pendingOffsetMs by remember(lyricsOffsetMs) { mutableStateOf(lyricsOffsetMs) }
    var pendingOffsetValid by rememberSaveable { mutableStateOf(true) }
    var showProviderDialog by rememberSaveable { mutableStateOf(false) }

    // Toggle states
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
                            text = providerResultsError ?: stringResource(R.string.no_lyrics_provider_results),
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
            // Header: Title, Artist, Thumbnail, Like, Play/Pause
            item {
                ExpressiveMediaMenuHeader(
                    title = songTitle,
                    subtitle = artistName,
                    thumbnail = artworkUrl,
                    modifier = Modifier.padding(top = 12.dp),
                    actions =
                        listOf(
                            MediaMenuHeaderAction(
                                icon = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(if (isLiked) R.string.unlike else R.string.action_like),
                                onClick = onToggleLike,
                                isToggle = true,
                                isChecked = isLiked,
                            ),
                            MediaMenuHeaderAction(
                                icon = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                                onClick = onTogglePlayPause,
                                isPrimary = true,
                            ),
                        ),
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
                                    onClick = {
                                        refetch(null, null)
                                    },
                                )
                            },
                            onLoadProviderResults?.let { loadProviders ->
                                PlayerMenuAction(
                                    icon = MetrolistIcons.Outlined.Search,
                                    title = stringResource(R.string.sources),
                                    onClick = {
                                        val customTitle = titleFieldState.text.toString().trim()
                                        val customArtist = artistFieldState.text.toString().trim()
                                        loadProviders(
                                            customTitle.ifEmpty { null },
                                            customArtist.ifEmpty { null },
                                        )
                                        showProviderDialog = true
                                    },
                                )
                            },
                        ),
                )
            }

            // Settings toggles and relocated actions
            item {
                Material3MenuGroup(
                    items =
                        listOfNotNull(
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.ai_translation_for_track)) },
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
                            Material3MenuItemData(
                                title = { Text(stringResource(R.string.lyrics_romanize_title)) },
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
                            onLyricsOffsetChange?.takeIf { lyrics.any { it.time > 0L } }?.let {
                                Material3MenuItemData(
                                    title = { Text(stringResource(R.string.lyrics_offset)) },
                                    description = { Text("${lyricsOffsetMs}ms") },
                                    icon = {
                                        Icon(
                                            imageVector = MetrolistIcons.Outlined.FastForward,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        pendingOffsetMs = lyricsOffsetMs
                                        pendingOffsetValid = true
                                        showOffsetDialog = true
                                    },
                                )
                            },
                        ),
                )
            }

            // Volume Section
            item {
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.volume),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Slider(
                                value = volume,
                                onValueChange = onVolumeChange,
                                modifier = Modifier.weight(1f),
                                colors =
                                    SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                    ),
                            )

                            Icon(
                                imageVector = MetrolistIcons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Inline Search Section
            item {
                Text(
                    text = stringResource(R.string.search_lyrics),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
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
                            text = stringResource(R.string.search_lyrics),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )

                        val searchBarColors =
                            SearchBarDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SearchBar(
                                inputField = {
                                    SearchBarDefaults.InputField(
                                        state = titleFieldState,
                                        onSearch = {},
                                        expanded = true,
                                        onExpandedChange = {},
                                        modifier = Modifier.weight(1f),
                                        placeholder = { Text(stringResource(R.string.song_title)) },
                                        trailingIcon = {
                                            if (titleFieldState.text.isNotEmpty()) {
                                                IconButton(onClick = { titleFieldState.setTextAndPlaceCursorAtEnd("") }) {
                                                    Icon(MetrolistIcons.Default.Close, contentDescription = null)
                                                }
                                            }
                                        },
                                        colors = searchBarColors.inputFieldColors,
                                    )
                                },
                                expanded = false,
                                onExpandedChange = {},
                                modifier = Modifier.weight(1f),
                                colors = searchBarColors,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                windowInsets = WindowInsets(0),
                                content = {},
                            )
                            SearchBar(
                                inputField = {
                                    SearchBarDefaults.InputField(
                                        state = artistFieldState,
                                        onSearch = {},
                                        expanded = true,
                                        onExpandedChange = {},
                                        modifier = Modifier.weight(1f),
                                        placeholder = { Text(stringResource(R.string.song_artists)) },
                                        trailingIcon = {
                                            if (artistFieldState.text.isNotEmpty()) {
                                                IconButton(onClick = { artistFieldState.setTextAndPlaceCursorAtEnd("") }) {
                                                    Icon(MetrolistIcons.Default.Close, contentDescription = null)
                                                }
                                            }
                                        },
                                        colors = searchBarColors.inputFieldColors,
                                    )
                                },
                                expanded = false,
                                onExpandedChange = {},
                                modifier = Modifier.weight(1f),
                                colors = searchBarColors,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                windowInsets = WindowInsets(0),
                                content = {},
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.cancel))
                            }

                            FilledTonalButton(
                                onClick = {
                                    try {
                                        context.startActivitySafely(
                                            Intent(Intent.ACTION_WEB_SEARCH).apply {
                                                putExtra(
                                                    android.app.SearchManager.QUERY,
                                                    "${artistFieldState.text} ${titleFieldState.text} lyrics",
                                                )
                                            },
                                        )
                                    } catch (_: Exception) {
                                    }
                                },
                                modifier = Modifier.weight(1.5f),
                            ) {
                                Text(
                                    stringResource(R.string.search_online),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Button(
                                onClick = {
                                    // Trigger refetch with custom terms
                                    val customTitle = titleFieldState.text.toString().trim()
                                    val customArtist = artistFieldState.text.toString().trim()
                                    onRefetchLyrics?.invoke(
                                        customTitle.ifEmpty { null },
                                        customArtist.ifEmpty { null },
                                    )
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                            ) {
                                Text(stringResource(R.string.ok))
                            }
                        }
                    }
                }
            }
        }
    }
}
