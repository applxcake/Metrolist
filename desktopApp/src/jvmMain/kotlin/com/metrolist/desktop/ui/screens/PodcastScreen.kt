package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.ui.components.EpisodeContextMenu
import com.metrolist.desktop.ui.components.PodcastContextMenu
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.play_latest
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.saved
import com.metrolist.shared.generated.resources.unable_to_load_podcast_default
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun PodcastScreen(colorScheme: ColorScheme) {
    val page = PodcastState.page
    when {
        PodcastState.isLoading -> {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                ContainedLoadingIndicator()
            }
        }

        page == null -> {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(PodcastState.error ?: stringResource(Res.string.unable_to_load_podcast_default), color = colorScheme.error)
            }
        }

        else -> {
            val songs = page.episodes.map { it.toSongItem(page.podcast.title) }
            val podcastMenu = rememberCursorContextMenuState()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    androidx.compose.foundation.layout
                        .PaddingValues(32.dp, 24.dp, 32.dp, 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    BoxWithConstraints(Modifier.fillMaxWidth().cursorContextMenu(podcastMenu)) {
                        val compact = maxWidth < 620.dp
                        val artworkSize = if (compact) 160.dp else 220.dp
                        val details: @Composable (Modifier) -> Unit = { detailsModifier ->
                            Column(detailsModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(page.podcast.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                page.podcast.author?.let { Text(it, color = colorScheme.onSurfaceVariant) }
                                page.description?.let {
                                    Text(
                                        it,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = { songs.firstOrNull()?.let { PlayerState.playTrack(it, songs) } },
                                        enabled = songs.isNotEmpty(),
                                    ) {
                                        Icon(MetrolistIcons.Rounded.PlayArrow, null)
                                        Spacer(Modifier.size(8.dp))
                                        Text(stringResource(Res.string.play_latest))
                                    }
                                    FilledTonalButton(onClick = PodcastState::togglePodcastSaved) {
                                        Text(if (page.saved) stringResource(Res.string.saved) else stringResource(Res.string.save))
                                    }
                                    IconButton(onClick = podcastMenu::open) {
                                        Icon(MetrolistIcons.Default.MoreVert, "Podcast actions")
                                    }
                                }
                            }
                        }
                        if (compact) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                AsyncImage(
                                    url = page.podcast.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .sizeIn(
                                                maxWidth = artworkSize,
                                                maxHeight = artworkSize,
                                            ).fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp)),
                                )
                                details(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    url = page.podcast.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(artworkSize).clip(RoundedCornerShape(24.dp)),
                                )
                                details(Modifier.weight(1f))
                            }
                        }
                    }
                    PodcastContextMenu(
                        podcast = page.podcast,
                        songs = songs,
                        expanded = podcastMenu.expanded,
                        offset = podcastMenu.offset,
                        onDismiss = podcastMenu::dismiss,
                        isSaved = page.saved,
                        onToggleSaved = PodcastState::togglePodcastSaved,
                    )
                    Spacer(Modifier.height(20.dp))
                }
                itemsIndexed(page.episodes, key = { _, episode -> episode.id }) { index, episode ->
                    val episodeMenu = rememberCursorContextMenuState()
                    Box(Modifier.cursorContextMenu(episodeMenu)) {
                        Surface(
                            modifier =
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                                    PlayerState.playTrack(songs[index], songs)
                                },
                            color = colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                AsyncImage(
                                    url = episode.thumbnail,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(episode.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(episode.author?.name, episode.publishDateText).joinToString(" · "),
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(onClick = { PodcastState.toggleEpisodeSaved(episode) }) {
                                    Icon(MetrolistIcons.Outlined.LibraryAdd, if (episode.saved) "Remove saved episode" else "Save episode")
                                }
                                IconButton(onClick = episodeMenu::open) {
                                    Icon(MetrolistIcons.Default.MoreVert, "Episode actions")
                                }
                            }
                        }
                        EpisodeContextMenu(
                            episode = episode,
                            expanded = episodeMenu.expanded,
                            offset = episodeMenu.offset,
                            onDismiss = episodeMenu::dismiss,
                            onToggleSaved = { PodcastState.toggleEpisodeSaved(episode) },
                        )
                    }
                }
            }
        }
    }
}
