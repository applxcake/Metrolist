package com.metrolist.android.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.PodcastMenu
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.removed_from_library
import com.metrolist.shared.generated.resources.saved_to_library
import com.metrolist.shared.generated.resources.unable_to_load_podcast
import com.metrolist.shared.generated.resources.unable_to_update_podcast
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.ui.screens.PodcastContent
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.viewmodels.collectPodcastPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

@Composable
fun PodcastScreen(
    podcastId: String,
    onNavigateBack: () -> Unit,
    onChannelClick: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val database: MusicDatabase = koinInject()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadPermission = rememberDownloadPermissionGate()
    var page by remember(podcastId) { mutableStateOf<PodcastPage?>(null) }
    var isLoading by remember(podcastId) { mutableStateOf(true) }
    var isSaving by remember(podcastId) { mutableStateOf(false) }
    var error by remember(podcastId) { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var showPodcastMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val loadMore = remember(podcastId, reloadKey) { Channel<Unit>(Channel.CONFLATED) }
    LaunchedEffect(podcastId, reloadKey) {
        page = null
        isLoading = true
        error = null
        try {
            val saved =
                database.dao().savedPodcastEpisodesByCreateDateAsc().first().map {
                    EpisodeItem(id = it.id, title = it.title, thumbnail = it.thumbnailUrl, saved = true)
                }
            collectPodcastPages(GlobalYouTubeRepository.instance.getPodcastPages(podcastId, saved), { loadMore.receive() }) { delta ->
                page = delta.copy(episodes = page?.episodes.orEmpty() + delta.episodes, saved = page?.saved ?: delta.saved)
                isLoading = false
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (throwable: Exception) {
            Logger.w("PodcastScreen", "Podcast loading failed", throwable)
            error = getString(Res.string.unable_to_load_podcast)
        } finally {
            isLoading = false
        }
    }

    fun withAllEpisodes(action: (List<SongItem>) -> Unit) {
        scope.launch {
            try {
                val songs = mutableListOf<SongItem>()
                GlobalYouTubeRepository.instance.getPodcastPages(podcastId).collect { delta ->
                    songs += delta.episodes.map { it.toSongItem(delta.podcast.title) }
                }
                action(songs)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Logger.w("PodcastScreen", "Podcast loading failed", failure)
                snackbarHostState.showSnackbar(getString(Res.string.unable_to_load_podcast))
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        val currentPage = page
        val currentSong by playerConnection?.currentSong?.collectAsState() ?: remember { mutableStateOf(null) }
        val isPlaying by playerConnection?.isPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
        PodcastContent(
            page = currentPage,
            isLoading = isLoading,
            isSaving = isSaving,
            error = error,
            onBackClick = onNavigateBack,
            onChannelClick = onChannelClick,
            onRetry = { reloadKey++ },
            onLoadMore = { loadMore.trySend(Unit) },
            currentEpisodeId = currentSong?.id,
            isPlaying = isPlaying,
            onPlay = { withAllEpisodes { playerConnection?.playQueue(it, queueTitle = currentPage?.podcast?.title, finite = true) } },
            onToggleSaved = {
                currentPage?.let { loaded ->
                    scope.launch {
                        val saved = !loaded.saved
                        isSaving = true
                        PodcastLibrary
                            .setPodcastSaved(database, loaded.podcast, saved)
                            .onSuccess {
                                page = page?.copy(saved = saved)
                                snackbarHostState.showSnackbar(
                                    getString(if (saved) Res.string.saved_to_library else Res.string.removed_from_library),
                                )
                            }.onFailure {
                                snackbarHostState.showSnackbar(
                                    it.message ?: getString(Res.string.unable_to_update_podcast),
                                )
                            }
                        isSaving = false
                    }
                }
            },
            onPodcastMenuClick = { showPodcastMenu = true },
            onEpisodeClick = { episode ->
                playerConnection?.playSong(episode.toSongItem(currentPage?.podcast?.title), "")
            },
            onToggleEpisodeSaved = { episode ->
                scope.launch {
                    PodcastLibrary.setEpisodeSaved(database, episode, !episode.saved).onSuccess { updated ->
                        page =
                            page?.let { latest ->
                                latest.copy(episodes = latest.episodes.map { if (it.id == updated.id) updated else it })
                            }
                    }
                }
            },
            onPlayNext = { playerConnection?.addToQueue(it.toSongItem(currentPage?.podcast?.title), playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(it.toSongItem(currentPage?.podcast?.title)) },
            onDownload = { episode ->
                requireDownloadPermission {
                    scope.launch { downloadManager.download(episode.toSongItem(currentPage?.podcast?.title)) }
                }
            },
            onShare = { episode ->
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
            contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
        )
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))

        if (showPodcastMenu && currentPage != null) {
            PodcastMenu(
                podcast = currentPage.podcast,
                onDismiss = { showPodcastMenu = false },
                onPlay = { withAllEpisodes { playerConnection?.playQueue(it, queueTitle = currentPage.podcast.title, finite = true) } },
                onShuffle = { withAllEpisodes { playerConnection?.shuffleQueue(it, currentPage.podcast.title, finite = true) } },
                onPlayNext = { withAllEpisodes { playerConnection?.addToQueue(it, playNext = true) } },
                onAddToQueue = { withAllEpisodes { playerConnection?.addToQueue(it) } },
                onShare = {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/browse/${currentPage.podcast.id}")
                            },
                            null,
                        ),
                    )
                },
            )
        }
    }
}
