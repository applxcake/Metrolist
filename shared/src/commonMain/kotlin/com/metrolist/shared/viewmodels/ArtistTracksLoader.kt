package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.viewmodels.ArtistViewModel.ArtistUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Track metadata and carousel pagination shared by the artist hosts. */
class ArtistTracksLoader(
    private val artistId: String?,
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<ArtistUiState>,
    private val repository: () -> YouTubeRepository = { GlobalYouTubeRepository.instance },
) {
    private var loadGeneration = 0L
    private val requestedMetadata = mutableSetOf<String>()
    private val metadataRequests = Semaphore(2)
    private val sectionTokens = mutableMapOf<String, MutableSet<String>>()

    fun reset(): Set<String> {
        loadGeneration++
        sectionTokens.clear()
        return requestedMetadata.toSet().also { requestedMetadata.clear() }
    }

    fun loadSection(title: String) {
        val state = uiState.value
        if (state.isLoading || title in state.loadingSections || title !in state.loadableSections) return
        val (browseId, params) = state.sectionBrowseIds[title] ?: return
        if (browseId == null) return
        val generation = loadGeneration
        val continuation = state.sectionContinuations[title]
        uiState.update { it.copy(loadingSections = it.loadingSections + title, failedSections = it.failedSections - title) }
        scope.launch {
            try {
                val (sections, next) =
                    withContext(Dispatchers.Default) {
                        if (continuation == null) {
                            repository()
                                .getBrowsePageData(
                                    browseId,
                                    params,
                                    title,
                                ).let { it.sections to it.continuation }
                        } else {
                            repository().getHomeSectionsContinuation(continuation, isPersonal = true)
                        }
                    }
                if (generation != loadGeneration) return@launch
                val seen = sectionTokens.getOrPut(title) { mutableSetOf() }
                if (continuation != null) seen += continuation
                val additions = sections.flatMap { it.items }.filterIsInstance<SongItem>()
                uiState.update { current ->
                    val unfiltered =
                        current.unfilteredSections +
                            (title to (current.unfilteredSections[title].orEmpty() + additions).distinctBy { it.id })
                    current.copy(
                        unfilteredSections = unfiltered,
                        sections = visibleArtistSections(unfiltered, artistId),
                        sectionContinuations = current.sectionContinuations + (title to next?.takeUnless { it in seen }),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (generation == loadGeneration) uiState.update { it.copy(failedSections = it.failedSections + title) }
            } finally {
                if (generation == loadGeneration) uiState.update { it.copy(loadingSections = it.loadingSections - title) }
            }
        }
    }

    fun loadItemMetadata(items: List<YTItem>) {
        val pending =
            items.filter { item ->
                when (item) {
                    is SongItem -> item.duration == null
                    else -> false
                } && requestedMetadata.add(item.id)
            }
        if (pending.isEmpty()) return
        val generation = loadGeneration
        scope.launch {
            val updates =
                withContext(Dispatchers.Default) {
                    metadataRequests.withPermit {
                        val repository = repository()
                        val durations =
                            repository
                                .getSongsMetadata(
                                    pending.filterIsInstance<SongItem>().map { it.id },
                                ).associateBy { it.id }
                        pending
                            .map { item ->
                                when (item) {
                                    is SongItem -> {
                                        item.copy(duration = durations[item.id]?.duration ?: item.duration)
                                    }

                                    else -> {
                                        item
                                    }
                                }
                            }.associateBy { it.id }
                    }
                }
            if (generation != loadGeneration) return@launch
            uiState.update { state ->
                val sections =
                    state.unfilteredSections.mapValues { (_, entries) ->
                        entries.map { item ->
                            when (item) {
                                is SongItem -> item.copy(duration = (updates[item.id] as? SongItem)?.duration ?: item.duration)
                                else -> item
                            }
                        }
                    }
                state.copy(unfilteredSections = sections, sections = visibleArtistSections(sections, artistId))
            }
        }
    }
}
