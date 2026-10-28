package com.metrolist.desktop.state.content

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.unable_to_load_podcast
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.viewmodels.collectPodcastPages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext

object PodcastState {
    private var loadJob: Job? = null
    private var pageRequests = Channel<Unit>(Channel.CONFLATED)
    var selectedPodcastId by mutableStateOf<String?>(null)
    var page by mutableStateOf<PodcastPage?>(null)
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun fetch(
        podcastId: String,
        addToHistory: Boolean = true,
    ) {
        val partial = page?.takeIf { it.podcast.id == podcastId && it.continuation != null }
        if (addToHistory) DesktopNavigation.navigate(Screen.Podcast(podcastId))
        PlayerState.exitExpanded()
        selectedPodcastId = podcastId
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        BrowseState.clear()
        loadJob?.cancel()
        pageRequests.close()
        val requests = Channel<Unit>(Channel.CONFLATED).also { pageRequests = it }
        page = null
        isLoading = true
        error = null
        loadJob =
            AppState.scope.launch {
                try {
                    val database = GlobalContext.get().get<MusicDatabase>()
                    val saved =
                        database.dao().savedPodcastEpisodesByCreateDateAsc().first().map {
                            EpisodeItem(id = it.id, title = it.title, thumbnail = it.thumbnailUrl, saved = true)
                        }
                    collectPodcastPages(
                        GlobalYouTubeRepository.instance.getPodcastPages(podcastId, saved),
                        { requests.receive() },
                    ) { delta ->
                        page = delta.copy(episodes = page?.episodes.orEmpty() + delta.episodes, saved = page?.saved ?: delta.saved)
                        isLoading = false
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Logger.w("PodcastState", "Podcast loading failed", failure)
                    error = getString(Res.string.unable_to_load_podcast)
                } finally {
                    if (pageRequests === requests) isLoading = false
                }
            }
    }

    fun loadMore() {
        pageRequests.trySend(Unit)
    }

    fun playAll() {
        val current = page ?: return
        AppState.scope.launch {
            val complete =
                if (current.continuation == null) {
                    current
                } else {
                    withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getPodcast(current.podcast.id) }
                }
            val songs = complete?.episodes?.map { it.toSongItem(current.podcast.title) }.orEmpty()
            songs.firstOrNull()?.let { PlayerState.playTrack(it, songs) }
        }
    }

    fun togglePodcastSaved() {
        val current = page ?: return
        AppState.scope.launch {
            val saved = !current.saved
            if (GlobalYouTubeRepository.instance.setPodcastSaved(current.podcast.id, saved)) {
                val latest = page?.takeIf { it.podcast.id == current.podcast.id } ?: return@launch
                page = latest.copy(saved = saved)
            }
        }
    }

    fun toggleEpisodeSaved(episode: EpisodeItem) {
        val current = page ?: return
        AppState.scope.launch {
            val database = GlobalContext.get().get<MusicDatabase>()
            PodcastLibrary.setEpisodeSaved(database, episode, !episode.saved).onSuccess { updated ->
                val latest = page?.takeIf { it.podcast.id == current.podcast.id } ?: return@onSuccess
                page = latest.copy(episodes = latest.episodes.map { if (it.id == updated.id) updated else it })
            }
        }
    }

    fun clear() {
        loadJob?.cancel()
        loadJob = null
        pageRequests.close()
        isLoading = false
        selectedPodcastId = null
        page = null
        error = null
    }
}
