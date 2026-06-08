/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Comprehensive Player Menu - Exact Android app reference design
 */

package com.metrolist.android.ui.menu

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
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.component.NewAction
import com.metrolist.android.ui.component.NewActionGrid
import com.metrolist.android.ui.component.VolumeSlider
import com.metrolist.android.viewmodels.PlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerMenu(
    playerViewModel: PlayerViewModel,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    onNavigateToArtist: (String) -> Unit = {},
) {
    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val songTitle = currentSong?.title ?: "Unknown"
    val artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        // Volume slider row (no EQ button)
        VolumeSlider(
            value = volume,
            onValueChange = onVolumeChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 24.dp, bottom = 6.dp),
            accentColor = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.height(20.dp))

        HorizontalDivider()

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
            ),
        ) {
            // Header with song info
            item {
                PlayerMenuHeader(
                    songTitle = songTitle,
                    artistName = artistName,
                )
            }

            // Primary Action Grid
            item {
                Spacer(modifier = Modifier.height(16.dp))
                NewActionGrid(
                    actions = listOf(
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Radio,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = stringResource(R.string.start_radio),
                            onClick = {
                                // TODO: Start radio
                                onDismiss()
                            },
                        ),
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.PlaylistAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = stringResource(R.string.add_to_playlist),
                            onClick = {
                                // TODO: Add to playlist
                                onDismiss()
                            },
                        ),
                        NewAction(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            text = stringResource(R.string.copy_link),
                            onClick = {
                                // TODO: Copy link
                                onDismiss()
                            },
                        ),
                    ),
                    columns = 3,
                )
            }

            // Navigation Menu Group
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3MenuGroup(
                    items = listOf(
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("View Artist") },
                            description = { Text(artistName) },
                            onClick = {
                                currentSong
                                    ?.artists
                                    ?.firstOrNull()
                                    ?.id
                                    ?.let { onNavigateToArtist(it) }
                                onDismiss()
                            },
                        ),
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Album,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("View Album") },
                            onClick = {
                                // TODO: Navigate to album
                                onDismiss()
                            },
                        ),
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Song Details") },
                            onClick = {
                                // TODO: Song details
                                onDismiss()
                            },
                        ),
                    ),
                )
            }

            // Library & Download Group
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Material3MenuGroup(
                    items = listOf(
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.LibraryAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Add to Library") },
                            description = { Text("Save to your library") },
                            onClick = {
                                onDismiss()
                            },
                        ),
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Download") },
                            description = { Text("Save for offline listening") },
                            onClick = {
                                onDismiss()
                            },
                        ),
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Block song") },
                            description = { Text("Auto-skip this song and dislike it on YouTube Music") },
                            onClick = {
                                playerViewModel.blockCurrentSong()
                                onDismiss()
                            },
                        ),
                    ),
                )
            }

            // Listen Together
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Material3MenuGroup(
                    items = listOf(
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Listen together") },
                            onClick = {
                                onDismiss()
                            },
                        ),
                    ),
                )
            }

            // Additional Options
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Material3MenuGroup(
                    items = listOf(
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Equalizer,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Equalizer") },
                            description = { Text("Equalizer and audio effects") },
                            onClick = {
                                onDismiss()
                            },
                        ),
                        Material3MenuItemData(
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            },
                            title = { Text("Tempo & pitch") },
                            description = { Text("Change the song's tempo and pitch") },
                            onClick = {
                                onDismiss()
                            },
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun PlayerMenuHeader(
    songTitle: String,
    artistName: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = songTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = artistName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
