/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Comprehensive Player Menu - Exact Android app reference design
 */

package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HideSource
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.ui.component.Material3CardItem
import com.metrolist.android.ui.component.Material3CardsGroup
import com.metrolist.android.viewmodels.PlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerMenu(
    playerViewModel: PlayerViewModel,
    onDismiss: () -> Unit,
    onNavigateToArtist: (String) -> Unit = {},
) {
    val uiState by playerViewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // Header with song info
            // TODO: add song image right next to the song label/artist, while also adding a heart and play icon towards the end in line with project sketch
            item {
                PlayerMenuHeader(
                    songTitle = currentSong?.title ?: "Unknown",
                    artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist",
                )
            }

            // Primary Action Grid
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), // Gap between buttons
                ) {
                    PlayerMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Sensors,
                        title = "Start Radio",
                        onClick = { /* TODO: Start radio */ },
                    )
                    PlayerMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                        title = "Add to Playlist",
                        onClick = { /* TODO: Add to playlist */ },
                    )
                    PlayerMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Share,
                        title = "Share",
                        onClick = { /* TODO: Sharing link */ },
                    )
                }
            }

            // Navigation Menu Group
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.Person,
                                title = { Text("View Artist") },
                                description = { Text("${currentSong?.artists?.firstOrNull()?.name}") },
                                onClick = {
                                    currentSong
                                        ?.artists
                                        ?.firstOrNull()
                                        ?.id
                                        ?.let { onNavigateToArtist(it) }
                                },
                            ),
                            Material3CardItem(
                                icon = Icons.Outlined.Album,
                                title = { Text("View Album") },
                                onClick = { /* TODO: Navigate to album */ },
                            ),
                            Material3CardItem(
                                icon = Icons.Outlined.Info,
                                title = { Text("Song Details") },
                                onClick = { /* TODO: Song details */ },
                            ),
                        ),
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.LibraryAdd,
                                title = { Text("Add to Library") },
                                description = { Text("Save to your library") },
                                onClick = { /* TODO: Add to library */ },
                            ),
                            Material3CardItem(
                                icon = Icons.Outlined.Download,
                                title = { Text("Download") },
                                description = { Text("Save for offline listening") },
                                onClick = { /* TODO: Add downloading support */ },
                            ),
                            Material3CardItem(
                                icon = Icons.Outlined.HideSource,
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
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.Group,
                                title = { Text("Listen together") },
                                onClick = { /* TODO: Add support for Listen Together */ },
                            ),
                        ),
                )
            }

            // Additional Options
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.Equalizer,
                                title = { Text("Equalizer") },
                                description = { Text("Equalizer and audio effects") },
                                onClick = { /* TODO: Audio Settings */ },
                            ),
                            Material3CardItem(
                                icon = Icons.Outlined.Tune,
                                title = { Text("Tempo & pitch") },
                                description = { Text("Change the song's tempo and pitch") },
                                onClick = { /* TODO: Tempo/pitch */ },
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

@Composable
private fun PlayerMenuActionButton(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(top = 14.dp, start = 17.dp, bottom = 14.dp, end = 17.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = null,
            )

            Spacer(Modifier.height(4.dp))

            Text(
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                fontSize = 12.sp,
                text = title,
            )
        }
    }
}
