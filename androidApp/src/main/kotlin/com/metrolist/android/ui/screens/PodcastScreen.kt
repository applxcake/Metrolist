package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.screens.settings.SettingsSubScreen
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PodcastScreen(
    podcastId: String,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val playerConnection = LocalPlayerConnection.current
    val database: MusicDatabase = koinInject()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadPermission = rememberDownloadPermissionGate()
    var page by remember(podcastId) { mutableStateOf<PodcastPage?>(null) }
    var isLoading by remember(podcastId) { mutableStateOf(true) }
    var isSaving by remember(podcastId) { mutableStateOf(false) }
    var error by remember(podcastId) { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun load() {
        scope.launch {
            isLoading = true
            error = null
            page = GlobalYouTubeRepository.instance.getPodcast(podcastId)
            if (page == null) error = resources.getString(R.string.unable_to_load_podcast)
            isLoading = false
        }
    }

    LaunchedEffect(podcastId) { load() }

    SettingsSubScreen(
        title = page?.podcast?.title ?: stringResource(R.string.podcast),
        onNavigateBack = onNavigateBack,
        contentScrollable = false,
    ) {
        Box(Modifier.fillMaxSize()) {
            when {
                isLoading -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ContainedLoadingIndicator()
                    }
                }

                error != null -> {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = ::load, modifier = Modifier.tvFocusHighlight()) { Text(stringResource(R.string.retry)) }
                    }
                }

                page != null -> {
                    val currentPage = page!!
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            PodcastHeader(
                                page = currentPage,
                                isSaving = isSaving,
                                onToggleSaved = {
                                    scope.launch {
                                        val newValue = !currentPage.saved
                                        isSaving = true
                                        val result = PodcastLibrary.setPodcastSaved(database, currentPage.podcast, newValue)
                                        isSaving = false
                                        result
                                            .onSuccess {
                                                page = page?.copy(saved = newValue)
                                                snackbarHostState.showSnackbar(
                                                    resources.getString(
                                                        if (newValue) R.string.saved_to_library else R.string.removed_from_library,
                                                    ),
                                                )
                                            }.onFailure {
                                                snackbarHostState.showSnackbar(
                                                    it.message ?: resources.getString(R.string.unable_to_update_podcast),
                                                )
                                            }
                                    }
                                },
                                onPlay = {
                                    val songs = currentPage.episodes.map { it.toSongItem(currentPage.podcast.title) }
                                    if (songs.isNotEmpty()) playerConnection?.playQueue(songs, 0, currentPage.podcast.title)
                                },
                            )
                        }
                        items(currentPage.episodes, key = { it.id }) { episode ->
                            EpisodeRow(
                                episode = episode,
                                onClick = { playerConnection?.playSong(episode.toSongItem(currentPage.podcast.title), "") },
                                onToggleSaved = {
                                    scope.launch {
                                        PodcastLibrary.setEpisodeSaved(database, episode, !episode.saved).onSuccess { updated ->
                                            page =
                                                page?.let { latest ->
                                                    latest.copy(episodes = latest.episodes.map { if (it.id == updated.id) updated else it })
                                                }
                                        }
                                    }
                                },
                                onPlayNext = {
                                    playerConnection?.addToQueue(
                                        episode.toSongItem(currentPage.podcast.title),
                                        playNext = true,
                                    )
                                },
                                onAddToQueue = { playerConnection?.addToQueue(episode.toSongItem(currentPage.podcast.title)) },
                                onDownload = {
                                    requireDownloadPermission {
                                        scope.launch { downloadManager.download(episode.toSongItem(currentPage.podcast.title)) }
                                    }
                                },
                                onShare = {
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${episode.id}")
                                            },
                                            null,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }
            SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun PodcastHeader(
    page: PodcastPage,
    isSaving: Boolean,
    onToggleSaved: () -> Unit,
    onPlay: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
            model = page.podcast.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(220.dp).clip(RoundedCornerShape(28.dp)),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            page.podcast.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        page.podcast.author?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        page.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onPlay, enabled = page.episodes.isNotEmpty(), modifier = Modifier.tvFocusHighlight()) {
                Text(stringResource(R.string.play_latest))
            }
            FilledTonalButton(onClick = onToggleSaved, enabled = !isSaving, modifier = Modifier.tvFocusHighlight()) {
                if (isSaving) {
                    ContainedLoadingIndicator(modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                }
                Text(stringResource(if (page.saved) R.string.saved else R.string.save))
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: EpisodeItem,
    onClick: () -> Unit,
    onToggleSaved: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                ).tvFocusHighlight(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(
                model = episode.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
            )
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
                        episode.duration?.let {
                            formatDuration(it)
                        },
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
                episode.description
                    ?.takeIf {
                        it.isNotBlank()
                    }?.let {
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
                IconButton(onClick = { showMenu = true }, modifier = Modifier.tvFocusHighlight(RoundedCornerShape(50))) {
                    Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(R.string.episode_actions))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (episode.saved) R.string.remove_from_saved_episodes else R.string.save_episode)) },
                        leadingIcon = { Icon(MetrolistIcons.Outlined.LibraryAdd, null) },
                        onClick = {
                            showMenu = false
                            onToggleSaved()
                        },
                    )
                    DropdownMenuItem(text = { Text(stringResource(R.string.play_next)) }, onClick = {
                        showMenu = false
                        onPlayNext()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_to_queue)) }, onClick = {
                        showMenu = false
                        onAddToQueue()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.action_download)) }, onClick = {
                        showMenu = false
                        onDownload()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.share)) }, onClick = {
                        showMenu = false
                        onShare()
                    })
                }
            }
        }
    }
}

private fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs) else "%d:%02d".format(minutes, secs)
}
