/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Comprehensive Player Menu - Exact Android app reference design
 */

package com.metrolist.music.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.music.viewmodels.PlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerMenu(
    playerViewModel: PlayerViewModel,
    onDismiss: () -> Unit
) {
    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Header with song info
            item {
                PlayerMenuHeader(
                    songTitle = currentSong?.title ?: "Unknown",
                    artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist"
                )
            }

            // Primary Action Grid
            item {
                Spacer(modifier = Modifier.height(24.dp))
                PlayerMenuSection(title = "Actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        PlayerMenuActionButton(
                            icon = Icons.Rounded.Radio,
                            title = "Start Radio",
                            onClick = { /* TODO: Start radio */ }
                        )
                        PlayerMenuActionButton(
                            icon = Icons.Rounded.PlaylistAdd,
                            title = "Add to Playlist",
                            onClick = { /* TODO: Add to playlist */ }
                        )
                        PlayerMenuActionButton(
                            icon = Icons.Rounded.Link,
                            title = "Copy Link",
                            onClick = { /* TODO: Copy link */ }
                        )
                    }
                }
            }

            // Navigation Menu Group
            item {
                Spacer(modifier = Modifier.height(24.dp))
                PlayerMenuSection(title = "Navigate") {
                    Column {
                        PlayerMenuItem(
                            icon = Icons.Rounded.Person,
                            title = "View Artist",
                            subtitle = currentSong?.artists?.firstOrNull()?.name,
                            onClick = { /* TODO: Navigate to artist */ }
                        )

                        PlayerMenuItem(
                            icon = Icons.Rounded.Album,
                            title = "View Album",
                            subtitle = "Show album details",
                            onClick = { /* TODO: Navigate to album */ }
                        )

                        PlayerMenuItem(
                            icon = Icons.Rounded.LibraryAdd,
                            title = "Add to Library",
                            subtitle = "Save to your library",
                            onClick = { /* TODO: Add to library */ }
                        )
                    }
                }
            }

            // Download Menu Group
            item {
                Spacer(modifier = Modifier.height(24.dp))
                PlayerMenuSection(title = "Download") {
                    Column {
                        PlayerMenuItem(
                            icon = Icons.Rounded.Download,
                            title = "Download",
                            subtitle = "Save for offline listening",
                            onClick = { /* TODO: Download song */ }
                        )
                    }
                }
            }

            // Additional Options
            item {
                Spacer(modifier = Modifier.height(24.dp))
                PlayerMenuSection(title = "More Options") {
                    Column {
                        PlayerMenuItem(
                            icon = Icons.Rounded.Share,
                            title = "Share",
                            subtitle = "Share with friends",
                            onClick = { playerViewModel.shareSong() }
                        )

                        PlayerMenuItem(
                            icon = Icons.Rounded.Schedule,
                            title = "Sleep Timer",
                            subtitle = "Set automatic stop time",
                            onClick = { /* TODO: Sleep timer */ }
                        )

                        PlayerMenuItem(
                            icon = Icons.Rounded.Tune,
                            title = "Audio Settings",
                            subtitle = "Equalizer and audio effects",
                            onClick = { /* TODO: Audio settings */ }
                        )

                        PlayerMenuItem(
                            icon = Icons.Rounded.Info,
                            title = "Song Details",
                            subtitle = "View song information",
                            onClick = { /* TODO: Song details */ }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerMenuHeader(
    songTitle: String,
    artistName: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Drag handle
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(4.dp)
                .background(
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    RoundedCornerShape(2.dp)
                )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = songTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = artistName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerMenuSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        content()
    }
}

@Composable
private fun PlayerMenuActionButton(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FloatingActionButton(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            Icon(icon, contentDescription = title, modifier = Modifier.size(24.dp))
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        leadingContent = {
            Icon(
                icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}