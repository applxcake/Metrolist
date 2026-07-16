/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PlayerState

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.theme.ComponentShapes
import kotlin.math.roundToInt

@Composable
fun LyricsActionsMenuCard(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var respectAgentPositioning by remember { mutableStateOf(com.metrolist.shared.settings.Settings.shared.respectAgentPositioning) }
    var showIntervalIndicator by remember { mutableStateOf(true) }
    var romanizeChecked by remember { mutableStateOf(com.metrolist.shared.settings.Settings.shared.lyricsRomanizationEnabled) }
    var aiTranslationChecked by remember { mutableStateOf(com.metrolist.shared.settings.Settings.shared.lyricsAiTranslationEnabled) }

    // --- Edit Lyrics Dialog ---
    var showEditDialog by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    if (showEditDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { androidx.compose.material3.Text(PlayerState.currentTrack?.title ?: "Edit lyrics") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    singleLine = false,
                    label = { androidx.compose.material3.Text("Edit lyrics") },
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    PlayerState.currentTrack?.let { LyricsState.saveCustomLyrics(it, editText) }
                    showEditDialog = false
                }) { androidx.compose.material3.Text("Save") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showEditDialog = false }) { androidx.compose.material3.Text("Cancel") }
            },
        )
    }

    // --- Search Lyrics Dialog ---
    var showSearchDialog by remember { mutableStateOf(false) }
    var searchTitle by remember { mutableStateOf(PlayerState.currentTrack?.title.orEmpty()) }
    var searchArtist by remember { mutableStateOf(PlayerState.currentTrack?.artists?.joinToString { it.name }.orEmpty()) }
    if (showSearchDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { androidx.compose.material3.Text("Search lyrics") },
            text = {
                Column {
                    androidx.compose.material3.OutlinedTextField(
                        value = searchTitle,
                        onValueChange = { searchTitle = it },
                        singleLine = true,
                        label = { androidx.compose.material3.Text("Song title") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = searchArtist,
                        onValueChange = { searchArtist = it },
                        singleLine = true,
                        label = { androidx.compose.material3.Text("Song artists") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showSearchDialog = false
                    try {
                        java.awt.Desktop.getDesktop().browse(
                            java.net.URI("https://www.google.com/search?q=${java.net.URLEncoder.encode("$searchArtist $searchTitle lyrics", "UTF-8")}"),
                        )
                    } catch (_: Exception) { }
                }) { androidx.compose.material3.Text("Search online") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showSearchDialog = false }) { androidx.compose.material3.Text("Cancel") }
            },
        )
    }

    var showOffsetDialog by remember { mutableStateOf(false) }
    var pendingOffsetMs by remember(LyricsState.currentLyricsOffsetMs) {
        mutableIntStateOf(LyricsState.currentLyricsOffsetMs)
    }
    if (showOffsetDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text("Lyrics offset") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${pendingOffsetMs} ms", style = MaterialTheme.typography.headlineSmall)
                    Slider(
                        value = pendingOffsetMs.toFloat(),
                        onValueChange = { pendingOffsetMs = (it / 50f).roundToInt() * 50 },
                        valueRange = -3000f..3000f,
                        steps = 119,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Positive values delay lyrics", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    LyricsState.updateLyricsOffset(pendingOffsetMs)
                    showOffsetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showOffsetDialog = false }) { Text("Cancel") }
            },
        )
    }

    var showProviderDialog by remember { mutableStateOf(false) }
    if (showProviderDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text("Choose lyrics") },
            text = {
                when {
                    LyricsState.isProviderResultsLoading -> Text("Loading provider results...")
                    LyricsState.providerResults.isEmpty() -> Text(LyricsState.providerResultsError ?: "No provider results found")
                    else -> Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    ) {
                        LyricsState.providerResults.forEach { result ->
                            Surface(
                                onClick = {
                                    PlayerState.currentTrack?.let { LyricsState.selectProviderResult(it, result) }
                                    showProviderDialog = false
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                color = colorScheme.surfaceContainer,
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(result.providerName)
                                    Text(
                                        result.timingKind.name.lowercase().replace('_', ' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showProviderDialog = false }) { Text("Cancel") }
            },
        )
    }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-8, 8),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            modifier = modifier.width(320.dp).heightIn(max = 500.dp),
            shape = ComponentShapes.MenuExteriorShape,
            color = colorScheme.surfaceContainerLow,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Action grid: Edit, Refetch, Search, Copy
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LyricsActionChip(
                        icon = MetrolistIcons.Outlined.Edit,
                        label = "Edit",
                        colorScheme = colorScheme,
                        modifier = Modifier.weight(1f),
                    ) {
                        editText = LyricsState.currentLyrics.orEmpty()
                        showEditDialog = true
                    }
                    LyricsActionChip(
                        icon = MetrolistIcons.Outlined.Cached,
                        label = "Refetch",
                        colorScheme = colorScheme,
                        modifier = Modifier.weight(1f),
                    ) {
                        PlayerState.currentTrack?.let { LyricsState.fetchLyrics(it, skipCache = true) }
                        onDismiss()
                    }
                    LyricsActionChip(
                        icon = MetrolistIcons.Outlined.Search,
                        label = "Search",
                        colorScheme = colorScheme,
                        modifier = Modifier.weight(1f),
                    ) {
                        searchTitle = PlayerState.currentTrack?.title.orEmpty()
                        searchArtist = PlayerState.currentTrack?.artists?.joinToString { it.name }.orEmpty()
                        showSearchDialog = true
                    }
                    LyricsActionChip(
                        icon = MetrolistIcons.Outlined.ContentCopy,
                        label = "Copy",
                        colorScheme = colorScheme,
                        modifier = Modifier.weight(1f),
                    ) {
                        val text = LyricsState.currentLyrics.orEmpty()
                        if (text.isNotBlank()) {
                            AppState.copyToClipboard(text)
                        }
                        onDismiss()
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LyricsActionChip(
                        icon = MetrolistIcons.Outlined.Search,
                        label = "Sources",
                        colorScheme = colorScheme,
                        modifier = Modifier.weight(1f),
                    ) {
                        showProviderDialog = true
                        PlayerState.currentTrack?.let(LyricsState::fetchProviderResults)
                    }
                    if (LyricsState.currentLyricsEntries.any { it.time > 0L }) {
                        LyricsActionChip(
                            icon = MetrolistIcons.Default.Speed,
                            label = "Offset",
                            colorScheme = colorScheme,
                            modifier = Modifier.weight(1f),
                        ) {
                            pendingOffsetMs = LyricsState.currentLyricsOffsetMs
                            showOffsetDialog = true
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = colorScheme.onSurface.copy(alpha = 0.12f),
                )

                // Settings toggles
                LyricsToggleRow(
                    icon = MetrolistIcons.Outlined.Edit,
                    title = "Respect agent positioning",
                    subtitle = "Follow agent positioning hints",
                    checked = respectAgentPositioning,
                    colorScheme = colorScheme,
                    onCheckedChange = {
                        respectAgentPositioning = it
                        com.metrolist.shared.settings.Settings.shared.respectAgentPositioning = it
                    },
                )

                LyricsToggleRow(
                    icon = MetrolistIcons.Outlined.Edit,
                    title = "Show interval indicator",
                    subtitle = "Display gaps between lyric sections",
                    checked = showIntervalIndicator,
                    colorScheme = colorScheme,
                    onCheckedChange = { showIntervalIndicator = it },
                )

                LyricsToggleRow(
                    icon = MetrolistIcons.Outlined.Translate,
                    title = "AI translation",
                    subtitle = if (com.metrolist.shared.settings.Settings.shared.lyricsAiActivationMode == "Manual") "Manual: translate this track" else "Automatic mode",
                    checked = aiTranslationChecked,
                    enabled = com.metrolist.shared.settings.Settings.shared.lyricsAiTranslationEnabled,
                    colorScheme = colorScheme,
                    onCheckedChange = {
                        aiTranslationChecked = it
                        com.metrolist.shared.settings.Settings.shared.lyricsAiTranslationEnabled = it
                    },
                )

                LyricsToggleRow(
                    icon = MetrolistIcons.Outlined.Translate,
                    title = "Romanize track",
                    subtitle = "Add romanization below lyrics",
                    checked = romanizeChecked,
                    colorScheme = colorScheme,
                    onCheckedChange = {
                        romanizeChecked = it
                        com.metrolist.shared.settings.Settings.shared.lyricsRomanizationEnabled = it
                    },
                )
            }
        }
    }
}

@Composable
private fun LyricsActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun LyricsToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val contentAlpha = if (enabled) 1f else 0.5f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary.copy(alpha = contentAlpha),
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee()
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee()
            )
        }
        com.metrolist.shared.ui.components.ExpressiveSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
fun PlayerMenuPanel(
    colorScheme: ColorScheme,
    song: com.metrolist.shared.model.SongItem? = null,
    onDismiss: () -> Unit,
    onShowAddToPlaylistDialog: () -> Unit,
    onShowDetailsDialog: (() -> Unit)?,
    onShowSleepTimerDialog: (() -> Unit)?,
) {
    val currentTrack = song ?: PlayerState.currentTrack
    val listenTogetherManager = ListenTogetherState.listenTogetherManager
    val isInListenTogetherRoom by listenTogetherManager.isInRoom.collectAsState()
    val isListenTogetherHost by listenTogetherManager.isHost.collectAsState()
    val isListenTogetherGuest = isInListenTogetherRoom && !isListenTogetherHost

    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(-8, -8),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Card(
            modifier =
                Modifier
                    .width(320.dp)
                    .heightIn(max = 800.dp),
            shape = ComponentShapes.MenuExteriorShape,
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlayerMenuPrimaryActions(
                    actions = listOfNotNull(
                        currentTrack?.takeUnless { isListenTogetherGuest }?.let { track ->
                            PlayerMenuAction(MetrolistIcons.Outlined.Sensors, "Start radio") {
                                PlayerState.startRadio(track)
                                onDismiss()
                            }
                        },
                        currentTrack?.let {
                            PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist") {
                                onShowAddToPlaylistDialog()
                                onDismiss()
                            }
                        },
                        currentTrack?.let { track ->
                            PlayerMenuAction(MetrolistIcons.Outlined.Share, "Share") {
                                AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                                onDismiss()
                            }
                        },
                    ),
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    shape = ComponentShapes.MenuGroupShape,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        currentTrack?.let { track ->

                            track.artists.firstOrNull { it.id != null }?.let { artist ->
                                MenuActionRow(
                                    icon = MetrolistIcons.Outlined.Person,
                                    title = "View Artist",
                                    subtitle = track.artists.joinToString { it.name },
                                    colorScheme = colorScheme,
                                ) {
                                    ArtistState.fetchArtistData(requireNotNull(artist.id))
                                    onDismiss()
                                }
                            }

                            track.album?.takeIf { it.id != null }?.let { album ->
                                MenuActionRow(
                                    icon = MetrolistIcons.Outlined.Album,
                                    title = "View Album",
                                    subtitle = album.name,
                                    colorScheme = colorScheme,
                                ) {
                                    PlaylistAlbumState.fetchAlbumData(requireNotNull(album.id))
                                    onDismiss()
                                }
                            }

                            val isDisliked = PlayerState.isDisliked(track.id)
                            MenuActionRow(
                                icon = MetrolistIcons.Filled.Remove,
                                title = if (isDisliked) "Remove dislike" else "Dislike song",
                                subtitle = if (isDisliked) "Allow this song to be liked again" else "Dislike this song on YouTube Music",
                                colorScheme = colorScheme,
                            ) {
                                PlayerState.toggleDislike(track)
                                onDismiss()
                            }

                            track.artists.firstOrNull { it.id != null }?.let { artist ->
                                MenuActionRow(
                                    icon = MetrolistIcons.Outlined.Block,
                                    title = "Block artist",
                                    subtitle = artist.name,
                                    colorScheme = colorScheme,
                                ) {
                                    PlayerState.blockArtist(artist)
                                    onDismiss()
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    shape = ComponentShapes.MenuGroupShape,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (currentTrack != null) {
                            MenuActionRow(
                                icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                title = "Add to playlist",
                                colorScheme = colorScheme,
                            ) {
                                onShowAddToPlaylistDialog()
                                onDismiss()
                            }
                        }

                        if (onShowDetailsDialog != null) {
                            MenuActionRow(
                                icon = MetrolistIcons.Outlined.Info,
                                title = "Details",
                                subtitle = "View the song's information",
                                colorScheme = colorScheme,
                                onClick = onShowDetailsDialog,
                            )
                        }

                        val sleepActive = PlayerState.sleepTimerEnabled
                        if (sleepActive || onShowSleepTimerDialog != null) {
                            MenuActionRow(
                                icon = MetrolistIcons.Outlined.Bedtime,
                                title =
                                    if (sleepActive) {
                                        when {
                                            PlayerState.sleepTimerStopAfterCurrentSong -> "Stopping after current song"
                                            else -> "Sleep: ${formatSleepTime(PlayerState.sleepTimerTimeLeftMs)}"
                                        }
                                    } else {
                                        "Sleep Timer"
                                    },
                                subtitle = if (sleepActive) "Tap to modify or cancel" else "Stop music after a set time",
                                colorScheme = colorScheme,
                            ) {
                                if (sleepActive) {
                                    PlayerState.clearSleepTimer()
                                } else {
                                    onShowSleepTimerDialog?.invoke()
                                }
                            }
                        }

                        val isDownloaded =
                            currentTrack?.id?.let { LibraryState.downloadStates[it] == com.metrolist.desktop.utils.DownloadState.DOWNLOADED }
                                ?: false
                        val isDownloading =
                            currentTrack?.id?.let {
                                LibraryState.downloadStates[it] == com.metrolist.desktop.utils.DownloadState.DOWNLOADING
                            }
                                ?: false
                        if (isDownloading) {
                            val progress = LibraryState.downloadProgress[currentTrack.id] ?: 0f
                            MenuActionRow(
                                icon = MetrolistIcons.Outlined.Download,
                                title = "Downloading... ${(progress * 100).toInt()}%",
                                subtitle = "Save for offline listening",
                                colorScheme = colorScheme,
                                enabled = false,
                            ) {
                                onDismiss()
                            }
                        } else if (isDownloaded) {
                            MenuActionRow(
                                icon = MetrolistIcons.Outlined.Download,
                                title = "Remove Download",
                                subtitle = "Remove from offline listening",
                                colorScheme = colorScheme,
                            ) {
                                com.metrolist.desktop.utils.DownloadManager
                                    .deleteDownload(currentTrack.id)
                                LibraryState.downloadedFiles =
                                    com.metrolist.desktop.utils.DownloadManager
                                        .getDownloadedFiles()
                                LibraryState.downloadStates =
                                    com.metrolist.desktop.utils.DownloadManager.downloadStates.value
                                onDismiss()
                            }
                        } else if (currentTrack != null) {
                            MenuActionRow(
                                icon = MetrolistIcons.Outlined.Download,
                                title = "Download",
                                subtitle = "Save for offline listening",
                                colorScheme = colorScheme,
                            ) {
                                com.metrolist.desktop.utils.DownloadManager
                                    .download(currentTrack)
                                onDismiss()
                            }
                        }
                    }
                }

                if (isListenTogetherGuest && currentTrack != null) {
                    PlayerMenuActionGroup(
                        actions = listOf(
                            PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, "Suggest to host") {
                                listenTogetherManager.suggestTrack(
                                    TrackInfo(
                                        id = currentTrack.id,
                                        title = currentTrack.title,
                                        artist = currentTrack.artists.joinToString(", ") { it.name },
                                        album = currentTrack.album?.name,
                                        duration = currentTrack.duration?.times(1000) ?: 0L,
                                        thumbnail = currentTrack.thumbnail,
                                    ),
                                )
                                onDismiss()
                            },
                        ),
                    )
                }

                PlayerMenuActionGroup(
                    actions = listOf(
                        PlayerMenuAction(MetrolistIcons.Outlined.Group, "Listen together") {
                            UiState.pageKey = "together"
                            onDismiss()
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    title: String,
    colorScheme: ColorScheme,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    PlayerMenuActionGroup(
        actions = listOf(PlayerMenuAction(icon, title, subtitle, enabled, onClick)),
        modifier = modifier,
    )
}

private fun formatSleepTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}
