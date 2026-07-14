/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PlayerState

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
                    LyricsState.currentLyrics = editText.ifBlank { null }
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

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-8, 8),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            modifier = modifier.width(320.dp).heightIn(max = 500.dp),
            shape = RoundedCornerShape(12.dp),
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
    onShowDetailsDialog: () -> Unit,
    onShowSleepTimerDialog: () -> Unit,
) {
    val currentTrack = song ?: PlayerState.currentTrack
    val scope = rememberCoroutineScope()
    var radioClicked by remember { mutableStateOf(false) }
    var copyLinkClicked by remember { mutableStateOf(false) }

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
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AndroidStyleActionButton(
                        modifier = Modifier.weight(1f),
                        icon = if (radioClicked) MetrolistIcons.Filled.Check else MetrolistIcons.Outlined.Radio,
                        text = if (radioClicked) "Started" else "Start Radio",
                        backgroundColor = if (radioClicked) colorScheme.primaryContainer else colorScheme.surfaceVariant,
                        contentColor = if (radioClicked) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    ) {
                        currentTrack?.let { PlayerState.startRadio(it) }
                        radioClicked = true
                        scope.launch {
                            delay(1500)
                            onDismiss()
                        }
                    }

                    AndroidStyleActionButton(
                        modifier = Modifier.weight(1f),
                        icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                        text = "Add to playlist",
                        backgroundColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                    ) {
                        onShowAddToPlaylistDialog()
                        onDismiss()
                    }

                    AndroidStyleActionButton(
                        modifier = Modifier.weight(1f),
                        icon = if (copyLinkClicked) MetrolistIcons.Filled.Check else MetrolistIcons.Outlined.Link,
                        text = if (copyLinkClicked) "Copied!" else "Copy Link",
                        backgroundColor = if (copyLinkClicked) colorScheme.primaryContainer else colorScheme.secondaryContainer,
                        contentColor = if (copyLinkClicked) colorScheme.onPrimaryContainer else colorScheme.onSecondaryContainer,
                    ) {
                        currentTrack?.let { track ->
                            AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                        }
                        copyLinkClicked = true
                        scope.launch {
                            delay(1500)
                            onDismiss()
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        currentTrack?.let { track ->

                            if (track.artists.isNotEmpty()) {
                                MenuActionRow(
                                    icon = MetrolistIcons.Outlined.Person,
                                    title = "View Artist",
                                    subtitle = track.artists.joinToString { it.name },
                                    colorScheme = colorScheme,
                                ) {
                                    val artistId = track.artists.firstOrNull()?.id
                                    if (artistId != null) {
                                        ArtistState.fetchArtistData(artistId)
                                    }
                                    onDismiss()
                                }
                            }

                            track.album?.let { album ->
                                MenuActionRow(
                                    icon = MetrolistIcons.Outlined.Album,
                                    title = "View Album",
                                    subtitle = album.name,
                                    colorScheme = colorScheme,
                                ) {
                                    PlaylistAlbumState.fetchAlbumData(album.id ?: "")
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
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MenuActionRow(
                            icon = MetrolistIcons.Outlined.Info,
                            title = "Details",
                            subtitle = "View the song's information",
                            colorScheme = colorScheme,
                        ) {
                            onShowDetailsDialog()
                        }

                        val sleepActive = PlayerState.sleepTimerEnabled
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
                                onShowSleepTimerDialog()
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
                                    .removeDownloadMetadata(currentTrack.id)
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
            }
        }
    }
}

@Composable
private fun AndroidStyleActionButton(
    icon: ImageVector,
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = text,
                style =
                    if (text.length > 12) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
            )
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
    val contentAlpha = if (enabled) 1f else 0.6f
    val contentColor by animateColorAsState(
        targetValue = colorScheme.onSurface.copy(alpha = contentAlpha),
        label = "contentColor",
    )
    val subtitleColor by animateColorAsState(
        targetValue = colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
        label = "subtitleColor",
    )

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled) { onClick() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(24.dp),
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatSleepTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}
