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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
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
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-8, 8),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            modifier = modifier.width(280.dp),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceContainer,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                MenuActionRow(
                    icon = MetrolistIcons.Outlined.Refresh,
                    title = "Refetch",
                    colorScheme = colorScheme,
                ) {
                    PlayerState.currentTrack?.let { LyricsState.fetchLyrics(it, skipCache = true) }
                    onDismiss()
                }
            }
        }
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
                    .heightIn(max = 500.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false,
                ) {
                    item {
                        AndroidStyleActionButton(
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
                    }

                    item {
                        AndroidStyleActionButton(
                            icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                            text = "Add to playlist",
                            backgroundColor = colorScheme.primaryContainer,
                            contentColor = colorScheme.onPrimaryContainer,
                        ) {
                            onShowAddToPlaylistDialog()
                            onDismiss()
                        }
                    }

                    item {
                        AndroidStyleActionButton(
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
