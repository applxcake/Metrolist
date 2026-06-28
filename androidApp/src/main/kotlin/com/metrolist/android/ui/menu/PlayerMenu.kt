/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Comprehensive Player Menu - Exact Android app reference design
 */

package com.metrolist.android.ui.menu

import android.widget.Toast
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.component.NewAction
import com.metrolist.android.ui.component.NewActionGrid
import com.metrolist.android.ui.component.VolumeSlider
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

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
    val thumbnail = currentSong?.thumbnail
    val isPlaying = uiState.isPlaying
    val isLiked = uiState.isLiked
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Song header: album art + info + like/play buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Album art
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (thumbnail != null) {
                        AsyncImage(
                            url = thumbnail,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Song info
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = songTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Like button
                FilledIconButton(
                    onClick = { playerViewModel.toggleLike() },
                    modifier = Modifier.size(40.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                ) {
                    Icon(
                        imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Filled.FavoriteBorder,
                        contentDescription = "Like",
                        modifier = Modifier.size(20.dp),
                        tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Play/Pause button
                FilledIconButton(
                    onClick = { playerViewModel.togglePlayPause() },
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Volume slider in a card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                VolumeSlider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    accentColor = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            HorizontalDivider()

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(
                    bottom = 8.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
            ) {
                // Primary Action Grid
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    NewActionGrid(
                        actions = listOf(
                            NewAction(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Sensors,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                text = stringResource(R.string.start_radio),
                                onClick = { onDismiss() },
                            ),
                            NewAction(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                text = stringResource(R.string.add_to_playlist),
                                onClick = { onDismiss() },
                            ),
                            NewAction(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                text = stringResource(R.string.copy_link),
                                onClick = { onDismiss() },
                            ),
                        ),
                        columns = 3,
                    )
                }

                // Navigation Menu Group
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Material3MenuGroup(
                        items = listOf(
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("View Artist") },
                                description = { Text(artistName) },
                                onClick = {
                                    currentSong?.artists?.firstOrNull()?.id?.let { onNavigateToArtist(it) }
                                    onDismiss()
                                },
                            ),
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Album,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("View Album") },
                                onClick = { onDismiss() },
                            ),
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Song Details") },
                                onClick = { onDismiss() },
                            ),
                        ),
                    )
                }

                // Library & Download Group
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Material3MenuGroup(
                        items = listOf(
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.LibraryAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Add to Library") },
                                onClick = { onDismiss() },
                            ),
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Download") },
                                onClick = {
                                    currentSong?.let { song ->
                                        requireDownloadNotifications {
                                            coroutineScope.launch {
                                                val ok =
                                                    downloadManager.download(
                                                        SongItem(
                                                            id = song.id,
                                                            title = song.title,
                                                            thumbnail = song.thumbnail,
                                                            artists = song.artists,
                                                            album = song.album?.let { AlbumTiny(id = null, name = it) },
                                                            duration = song.duration,
                                                            isExplicit = song.isExplicit,
                                                        ),
                                                    )
                                                Toast.makeText(
                                                    context,
                                                    if (ok) "Downloaded ${song.title}" else "Download failed",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        }
                                    }
                                    onDismiss()
                                },
                            ),
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Block,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Block song") },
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
                    Spacer(modifier = Modifier.height(12.dp))
                    Material3MenuGroup(
                        items = listOf(
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Group,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Listen together") },
                                onClick = { onDismiss() },
                            ),
                        ),
                    )
                }

                // Additional Options
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Material3MenuGroup(
                        items = listOf(
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Equalizer,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Equalizer") },
                                onClick = { onDismiss() },
                            ),
                            Material3MenuItemData(
                                icon = {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                title = { Text("Tempo & pitch") },
                                onClick = { onDismiss() },
                            ),
                        ),
                    )
                }
            }
        }
    }
}
