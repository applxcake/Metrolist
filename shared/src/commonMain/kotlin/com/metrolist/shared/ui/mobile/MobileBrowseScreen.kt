@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.api.toPlaylistBrowseId
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.screens.BrowseContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal data class MobileBrowseDestination(
    val id: String,
    val params: String?,
    val title: String,
)

internal fun YTItem.mobileBrowseDestination(): MobileBrowseDestination? {
    val browseId =
        when (this) {
            is PlaylistItem -> id.takeIf { it.isNotBlank() && !isLocal && !it.startsWith("LP") }?.toPlaylistBrowseId()
            is AlbumItem, is ArtistItem, is PodcastItem, is BrowseItem -> id.takeIf(String::isNotBlank)
            is SongItem, is EpisodeItem -> null
        } ?: return null
    return MobileBrowseDestination(
        id = browseId,
        params = (this as? BrowseItem)?.params,
        title = title,
    )
}

@Composable
internal fun MobileBrowseScreen(
    destination: MobileBrowseDestination,
    onBack: () -> Unit,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    modifier: Modifier = Modifier,
    onSongMenu: ((YTItem) -> Unit)? = null,
) {
    val scope = key(destination) { rememberCoroutineScope() }
    val blockedVersion by BlockedContent.version.collectAsState()
    val loadErrorText = stringResource(Res.string.error)
    var page by remember(destination) { mutableStateOf(BrowsePageData(title = destination.title)) }
    var isLoading by remember(destination) { mutableStateOf(true) }
    var isLoadingMore by remember(destination) { mutableStateOf(false) }
    var initialError by remember(destination) { mutableStateOf<String?>(null) }
    var loadMoreError by remember(destination) { mutableStateOf<String?>(null) }
    var reloadKey by remember(destination) { mutableIntStateOf(0) }

    LaunchedEffect(destination, reloadKey) {
        isLoading = true
        initialError = null
        try {
            page = GlobalYouTubeRepository.instance.getBrowsePageData(destination.id, destination.params, destination.title)
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            initialError = loadErrorText
        } finally {
            isLoading = false
        }
    }

    fun loadMore() {
        val continuation = page.continuation ?: return
        if (isLoadingMore) return
        isLoadingMore = true
        loadMoreError = null
        scope.launch {
            try {
                val (sections, next) =
                    GlobalYouTubeRepository.instance.getHomeSectionsContinuation(
                        continuation,
                        isPersonal =
                            destination.id.startsWith("FEmusic_library_") ||
                                destination.id.startsWith("FEmusic_moods_and_genres") ||
                                destination.id == "VLSE" ||
                                destination.id == "VLRDPN",
                    )
                page = page.copy(sections = page.sections + sections, continuation = next)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                loadMoreError = loadErrorText
            } finally {
                isLoadingMore = false
            }
        }
    }

    BrowseContent(
        page = remember(page, blockedVersion) { page.copy(sections = BlockedContent.filterSections(page.sections)) },
        browseId = destination.id,
        isLoading = isLoading,
        isLoadingMore = isLoadingMore,
        onBackClick = onBack,
        onItemClick = onItemClick,
        onItemLongClick = onSongMenu,
        onLoadMore = ::loadMore,
        modifier = modifier,
        hasMore = page.continuation != null,
        error = initialError,
        onRetry = { reloadKey++ },
        loadMoreError = loadMoreError,
        onLoadMoreRetry = ::loadMore,
    )
}

@Composable
internal fun MobileLocalShelfScreen(
    title: String,
    items: List<YTItem>,
    onBack: () -> Unit,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    onSongMenu: ((YTItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val blockedVersion by BlockedContent.version.collectAsState()
    val page =
        remember(title, items, blockedVersion) {
            BrowsePageData(title = title, sections = BlockedContent.filterSections(listOf(HomeSection(title, items))))
        }
    BrowseContent(
        page = page,
        isLoading = false,
        isLoadingMore = false,
        onBackClick = onBack,
        onItemClick = onItemClick,
        onItemLongClick = onSongMenu,
        onLoadMore = {},
        hasMore = false,
        modifier = modifier,
    )
}
