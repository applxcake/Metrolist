/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PodcastState

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import com.metrolist.shared.settings.NavItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import com.metrolist.desktop.constants.SideRailCollapsedWidth
import com.metrolist.desktop.constants.SideRailExpandThreshold
import com.metrolist.desktop.constants.SideRailWidth
import java.awt.Cursor
import kotlin.math.abs
import com.metrolist.shared.state.NavigationState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.SearchState

object LayoutUtils {
    var currentPageKey: String = LayoutConstants.PageKeys.HOME
    var contentRefreshKey by mutableIntStateOf(0)
        private set

    fun refreshCurrentPage() {
        when (currentPageKey) {
            LayoutConstants.PageKeys.ARTIST -> ArtistState.selectedArtistId?.let { ArtistState.fetchArtistData(it, addToHistory = false) }
            LayoutConstants.PageKeys.PLAYLIST -> PlaylistAlbumState.selectedPlaylistId?.let {
                PlaylistAlbumState.fetchPlaylistData(it, PlaylistAlbumState.pendingPlaylistThumbnail, addToHistory = false)
            }
            LayoutConstants.PageKeys.ALBUM -> PlaylistAlbumState.selectedAlbumId?.let { PlaylistAlbumState.fetchAlbumData(it, addToHistory = false) }
            "browse" -> BrowseState.selectedBrowseId?.let {
                BrowseState.fetchBrowseData(it, BrowseState.selectedBrowseParams, BrowseState.selectedBrowseTitle, addToHistory = false)
            }
            "podcast" -> PodcastState.selectedPodcastId?.let { PodcastState.fetch(it, addToHistory = false) }
            LayoutConstants.PageKeys.SEARCH -> SearchState.selectedSearchFilter?.let(SearchState::updateSearchFilter)
                ?: SearchState.currentSearchQuery.takeIf { it.isNotBlank() }?.let(SearchState::search)
            LayoutConstants.PageKeys.HOME -> HomeState.refresh()
            LayoutConstants.NavIds.LIBRARY -> HomeState.fetchLibraryData()
            LayoutConstants.NavIds.HISTORY -> contentRefreshKey++
            else -> contentRefreshKey++
        }
    }

    @Composable
    fun rememberExpansionProgress(sidebarWidth: Float): State<Float> =
        remember(sidebarWidth) {
            derivedStateOf {
                (
                    (sidebarWidth - SideRailCollapsedWidth.value) /
                        (SideRailWidth.value - SideRailCollapsedWidth.value)
                ).coerceIn(0f, 1f)
            }
        }

    fun isSidebarExpanded(sidebarWidth: Float): Boolean = sidebarWidth > SideRailExpandThreshold.value

    @Composable
    fun currentWidthClass(): LayoutConstants.WidthClass =
        when (currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp) {
            in 0 until 600 -> LayoutConstants.WidthClass.COMPACT
            in 600 until 840 -> LayoutConstants.WidthClass.MEDIUM
            in 840 until 1200 -> LayoutConstants.WidthClass.EXPANDED
            in 1200 until 1600 -> LayoutConstants.WidthClass.LARGE
            else -> LayoutConstants.WidthClass.EXTRA_LARGE
        }

    @Composable
    fun rememberVisibleNavItems(): State<List<NavItem>> =
        remember {
            derivedStateOf {
                if (LibraryState.isEditingSidebar) {
                    LibraryState.sidebarNavItems
                } else {
                    LibraryState.sidebarNavItems.filter { it.visible }
                }
            }
        }

    @Composable
    fun rememberPageKey(
        searchText: String,
        visibleItems: List<NavItem>,
        selectedNavIndex: Int,
    ): State<String> =
        remember(
            searchText,
            UiState.showSignIn,
            UiState.showIntegrations,
            PlaylistAlbumState.selectedLocalPlaylist,
            ArtistState.selectedArtistId,
            PlaylistAlbumState.selectedPlaylistId,
            PlaylistAlbumState.selectedAlbumId,
            BrowseState.selectedBrowseId,
            PodcastState.selectedPodcastId,
            SearchState.searchSummaryPage,
            SearchState.searchResultPage,
            visibleItems,
            selectedNavIndex,
        ) {
            derivedStateOf {
                when {
                    UiState.showIntegrations -> LayoutConstants.PageKeys.INTEGRATIONS

                    PlaylistAlbumState.selectedLocalPlaylist != null -> LayoutConstants.PageKeys.LOCAL_PLAYLIST

                    ArtistState.selectedArtistId != null -> LayoutConstants.PageKeys.ARTIST

                    PlaylistAlbumState.selectedPlaylistId != null -> LayoutConstants.PageKeys.PLAYLIST

                    PlaylistAlbumState.selectedAlbumId != null -> LayoutConstants.PageKeys.ALBUM

                    BrowseState.selectedBrowseId != null -> "browse"

                    PodcastState.selectedPodcastId != null -> "podcast"

                    searchText.isNotEmpty() || SearchState.searchSummaryPage != null ||
                        SearchState.searchResultPage != null -> LayoutConstants.PageKeys.SEARCH

                    else -> visibleItems.getOrNull(selectedNavIndex)?.id ?: LayoutConstants.PageKeys.HOME
                }
            }
        }

    @Composable
    fun rememberCurrentTitle(
        visibleItems: List<NavItem>,
        selectedNavIndex: Int,
    ): State<String> =
        remember(
            PlaylistAlbumState.selectedLocalPlaylist,
            ArtistState.selectedArtistId,
            PlaylistAlbumState.selectedPlaylistId,
            PlaylistAlbumState.selectedAlbumId,
            BrowseState.selectedBrowseId,
            BrowseState.selectedBrowseTitle,
            PodcastState.selectedPodcastId,
            UiState.showIntegrations,
            visibleItems,
            selectedNavIndex,
        ) {
            derivedStateOf {
                when {
                    UiState.showIntegrations -> "Integrations"

                    PodcastState.selectedPodcastId != null -> PodcastState.page?.podcast?.title ?: "Podcast"

                    BrowseState.selectedBrowseId != null &&
                        PlaylistAlbumState.selectedLocalPlaylist == null &&
                        ArtistState.selectedArtistId == null &&
                        PlaylistAlbumState.selectedPlaylistId == null &&
                        PlaylistAlbumState.selectedAlbumId == null -> BrowseState.selectedBrowseTitle ?: "Browse"

                    else -> when (PlaylistAlbumState.selectedLocalPlaylist) {
                        LayoutConstants.PlaylistTypes.TOP50 -> {
                            LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.TOP50] ?: "Top 50"
                        }

                        LayoutConstants.PlaylistTypes.DOWNLOADED -> {
                            LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.DOWNLOADED] ?: "Downloaded"
                        }

                        LayoutConstants.PlaylistTypes.CACHED -> {
                            LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.CACHED] ?: "Cached"
                        }

                        LayoutConstants.PlaylistTypes.UPLOADED -> {
                            LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.UPLOADED] ?: "Uploaded"
                        }

                        else -> visibleItems.getOrNull(selectedNavIndex)?.label ?: "Metrolist"
                    }
                }
            }
        }

    fun clearNavigationAndReturn(
        mainTabIndex: Int? = null,
        clearSearch: () -> Unit = {},
        clearFocus: () -> Unit = {},
    ) {
        PlayerState.isExpanded = false
        UiState.showSignIn = false
        UiState.showSettings = false
        UiState.showIntegrations = false
        PlaylistAlbumState.selectedLocalPlaylist = null
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedPlaylistIdSetter = null
        PlaylistAlbumState.selectedAlbumId = null
        PlaylistAlbumState.selectedAlbumIdSetter = null
        BrowseState.clear()
        SearchState.reset()
        clearSearch()
        clearFocus()
        mainTabIndex?.let { NavigationState.navigateTo(mainTabIndex = it) }
    }
}

@Composable
fun SidebarDragHandle(
    sidebarWidth: Float,
    onWidthChange: (Float) -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    var isHovering by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val currentSidebarWidth by rememberUpdatedState(sidebarWidth)
    val currentOnWidthChange by rememberUpdatedState(onWidthChange)
    var dragStartWidth by remember { mutableFloatStateOf(sidebarWidth) }

    Box(
        modifier =
            modifier
                .fillMaxHeight()
                .width(12.dp)
                .offset(x = (-6).dp)
                .onFocusChanged { isFocused = it.isFocused }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val targetWidth =
                        when (event.key) {
                            Key.DirectionLeft -> currentSidebarWidth - 8f
                            Key.DirectionRight -> currentSidebarWidth + 8f
                            Key.MoveHome -> SideRailCollapsedWidth.value
                            Key.MoveEnd -> SideRailWidth.value
                            else -> return@onKeyEvent false
                        }
                    currentOnWidthChange(targetWidth.coerceIn(SideRailCollapsedWidth.value, SideRailWidth.value))
                    true
                }
                .semantics {
                    contentDescription = "Resize navigation sidebar"
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(
                            current = sidebarWidth,
                            range = SideRailCollapsedWidth.value..SideRailWidth.value,
                        )
                    setProgress { targetWidth ->
                        currentOnWidthChange(targetWidth.coerceIn(SideRailCollapsedWidth.value, SideRailWidth.value))
                        true
                    }
                }
                .focusable()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            when (event.type) {
                                PointerEventType.Enter -> {
                                    isHovering = true
                                }

                                PointerEventType.Exit -> {
                                    isHovering = false
                                }

                                else -> {}
                            }
                        }
                    }
                }.pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
                .drawBehind {
                    if (isHovering || isFocused) {
                        val lineX = size.width / 2
                        drawLine(
                            color = colorScheme.primary,
                            start = Offset(lineX, size.height * 0.3f),
                            end = Offset(lineX, size.height * 0.7f),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }.pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            dragStartWidth = currentSidebarWidth
                        },
                        onDrag = { _, dragAmount ->
                            dragStartWidth += dragAmount.x
                            currentOnWidthChange(
                                dragStartWidth.coerceIn(
                                    SideRailCollapsedWidth.value,
                                    SideRailWidth.value,
                                ),
                            )
                        },
                        onDragEnd = {
                            val snapThreshold = 15.dp.value
                            currentOnWidthChange(
                                when {
                                    abs(dragStartWidth - SideRailCollapsedWidth.value) <= snapThreshold -> {
                                        SideRailCollapsedWidth.value
                                    }

                                    abs(dragStartWidth - SideRailWidth.value) <= snapThreshold -> {
                                        SideRailWidth.value
                                    }

                                    else -> {
                                        dragStartWidth.coerceIn(
                                            SideRailCollapsedWidth.value,
                                            SideRailWidth.value,
                                        )
                                    }
                                },
                            )
                        },
                    )
                },
    )
}
