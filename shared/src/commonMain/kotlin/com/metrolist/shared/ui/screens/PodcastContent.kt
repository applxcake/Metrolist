package com.metrolist.shared.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.episode_actions
import com.metrolist.shared.generated.resources.play_latest
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.podcast
import com.metrolist.shared.generated.resources.podcast_actions
import com.metrolist.shared.generated.resources.remove_from_saved_episodes
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.save_episode
import com.metrolist.shared.generated.resources.saved
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.unable_to_load_podcast
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.SongThumbnailPlayingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.onSecondaryClick
import com.metrolist.shared.ui.theme.uiEnhanced
import com.metrolist.shared.utils.formatDuration
import org.jetbrains.compose.resources.stringResource

@Composable
fun PodcastContent(
    page: PodcastPage?,
    isLoading: Boolean,
    isSaving: Boolean,
    error: String?,
    onBackClick: (() -> Unit)?,
    onRetry: () -> Unit,
    onPlay: () -> Unit,
    onToggleSaved: () -> Unit,
    onPodcastMenuClick: () -> Unit,
    onEpisodeClick: (EpisodeItem) -> Unit,
    onToggleEpisodeSaved: (EpisodeItem) -> Unit,
    onPlayNext: (EpisodeItem) -> Unit,
    onAddToQueue: (EpisodeItem) -> Unit,
    onDownload: ((EpisodeItem) -> Unit)?,
    onShare: (EpisodeItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentEpisodeId: String? = null,
    isPlaying: Boolean = false,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        page?.podcast?.title ?: stringResource(Res.string.podcast),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                        }
                    }
                },
            )
        },
    ) { scaffoldPadding ->
        when {
            isLoading && page == null -> {
                Box(Modifier.fillMaxSize().padding(scaffoldPadding), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
            }

            page == null -> {
                Column(
                    Modifier.fillMaxSize().padding(scaffoldPadding).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(error ?: stringResource(Res.string.unable_to_load_podcast), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry) { Text(stringResource(Res.string.retry)) }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            top = scaffoldPadding.calculateTopPadding() + contentPadding.calculateTopPadding() + 8.dp,
                            end = 16.dp,
                            bottom = scaffoldPadding.calculateBottomPadding() + contentPadding.calculateBottomPadding() + 16.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "podcast_header") {
                        PodcastHeader(
                            page = page,
                            isSaving = isSaving,
                            onPlay = onPlay,
                            onToggleSaved = onToggleSaved,
                            onMenuClick = onPodcastMenuClick,
                        )
                    }
                    items(page.episodes, key = { it.id }) { episode ->
                        EpisodeRow(
                            episode = episode,
                            isActive = episode.id == currentEpisodeId,
                            isPlaying = isPlaying,
                            onClick = { onEpisodeClick(episode) },
                            onToggleSaved = { onToggleEpisodeSaved(episode) },
                            onPlayNext = { onPlayNext(episode) },
                            onAddToQueue = { onAddToQueue(episode) },
                            onDownload = onDownload?.let { { it(episode) } },
                            onShare = { onShare(episode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastHeader(
    page: PodcastPage,
    isSaving: Boolean,
    onPlay: () -> Unit,
    onToggleSaved: () -> Unit,
    onMenuClick: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 620.dp
        val details: @Composable (Modifier) -> Unit = { detailsModifier ->
            Column(detailsModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    page.podcast.title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                page.podcast.author?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                page.description?.takeIf(String::isNotBlank)?.let {
                    Text(it, maxLines = 5, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onPlay, enabled = page.episodes.isNotEmpty()) {
                        Icon(MetrolistIcons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.play_latest))
                    }
                    FilledTonalButton(onClick = onToggleSaved, enabled = !isSaving) {
                        if (isSaving) {
                            ContainedLoadingIndicator(Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(if (page.saved) Res.string.saved else Res.string.save))
                    }
                    IconButton(onClick = onMenuClick) {
                        Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.podcast_actions))
                    }
                }
            }
        }
        if (compact) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PodcastArtwork(page, 200)
                details(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                PodcastArtwork(page, 220)
                details(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PodcastArtwork(
    page: PodcastPage,
    size: Int,
) {
    AsyncImage(
        url = page.podcast.thumbnail,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(uiEnhanced(8.dp, 24.dp))),
    )
}

@Composable
private fun EpisodeRow(
    episode: EpisodeItem,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleSaved: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: (() -> Unit)?,
    onShare: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).onSecondaryClick { showMenu = true },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(uiEnhanced(16.dp, 20.dp)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box {
                AsyncImage(
                    url = episode.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(uiEnhanced(6.dp, 16.dp))),
                )
                SongThumbnailPlayingIndicator(
                    isActive = isActive && !Settings.shared.uiEnhancements,
                    isPlaying = isPlaying,
                    shape = RoundedCornerShape(6.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    episode.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val metadata =
                    listOfNotNull(
                        episode.author?.name,
                        episode.publishDateText,
                        episode.duration?.let { formatDuration(it * 1000) },
                    ).joinToString(" • ")
                if (metadata.isNotBlank()) {
                    Text(
                        metadata,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                episode.description?.takeIf(String::isNotBlank)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.episode_actions))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    EpisodeAction(stringResource(if (episode.saved) Res.string.remove_from_saved_episodes else Res.string.save_episode)) {
                        showMenu = false
                        onToggleSaved()
                    }
                    EpisodeAction(stringResource(Res.string.play_next)) {
                        showMenu = false
                        onPlayNext()
                    }
                    EpisodeAction(stringResource(Res.string.add_to_queue)) {
                        showMenu = false
                        onAddToQueue()
                    }
                    if (onDownload != null) {
                        EpisodeAction(stringResource(Res.string.action_download)) {
                            showMenu = false
                            onDownload()
                        }
                    }
                    EpisodeAction(stringResource(Res.string.share)) {
                        showMenu = false
                        onShare()
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeAction(
    text: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(text = { Text(text) }, onClick = onClick)
}
