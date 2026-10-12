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
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext

object PodcastState {
    private var loadJob: Job? = null
    var selectedPodcastId by mutableStateOf<String?>(null)
    var page by mutableStateOf<PodcastPage?>(null)
    var isLoading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun fetch(
        podcastId: String,
        addToHistory: Boolean = true,
    ) {
        if (addToHistory) DesktopNavigation.navigate(Screen.Podcast(podcastId))
        PlayerState.exitExpanded()
        selectedPodcastId = podcastId
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        BrowseState.clear()
        isLoading = true
        error = null
        loadJob?.cancel()
        loadJob =
            AppState.scope.launch {
                val result = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getPodcast(podcastId) }
                if (selectedPodcastId != podcastId) return@launch
                page = result
                if (result == null) error = getString(Res.string.unable_to_load_podcast)
                isLoading = false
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
        selectedPodcastId = null
        page = null
        error = null
    }
}
