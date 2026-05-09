/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.layouts

import com.metrolist.composeApp.state.ArtistState
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.state.PlayerState

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.constants.SideRailCollapsedWidth
import com.metrolist.composeApp.constants.SideRailExpandThreshold
import com.metrolist.composeApp.constants.SideRailWidth
import com.metrolist.composeApp.state.AppState
import java.awt.Cursor
import kotlin.math.abs
import com.metrolist.shared.state.NavigationState
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.composeApp.state.SearchState

object LayoutUtils {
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
    fun rememberVisibleNavItems(): State<List<com.metrolist.composeApp.state.NavItem>> =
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
        visibleItems: List<com.metrolist.composeApp.state.NavItem>,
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
            SearchState.searchSummaryPage,
            SearchState.searchResultPage,
            visibleItems,
            selectedNavIndex,
        ) {
            derivedStateOf {
                when {
                    UiState.showSignIn -> LayoutConstants.PageKeys.SIGN_IN

                    UiState.showIntegrations -> LayoutConstants.PageKeys.INTEGRATIONS

                    PlaylistAlbumState.selectedLocalPlaylist != null -> LayoutConstants.PageKeys.LOCAL_PLAYLIST

                    ArtistState.selectedArtistId != null -> LayoutConstants.PageKeys.ARTIST

                    PlaylistAlbumState.selectedPlaylistId != null -> LayoutConstants.PageKeys.PLAYLIST

                    PlaylistAlbumState.selectedAlbumId != null -> LayoutConstants.PageKeys.ALBUM

                    searchText.isNotEmpty() || SearchState.searchSummaryPage != null ||
                        SearchState.searchResultPage != null -> LayoutConstants.PageKeys.SEARCH

                    else -> visibleItems.getOrNull(selectedNavIndex)?.id ?: LayoutConstants.PageKeys.HOME
                }
            }
        }

    @Composable
    fun rememberCurrentTitle(
        visibleItems: List<com.metrolist.composeApp.state.NavItem>,
        selectedNavIndex: Int,
    ): State<String> =
        remember(PlaylistAlbumState.selectedLocalPlaylist, UiState.showIntegrations) {
            derivedStateOf {
                when (PlaylistAlbumState.selectedLocalPlaylist) {
                    LayoutConstants.PlaylistTypes.TOP50 -> {
                        LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.TOP50]!!
                    }

                    LayoutConstants.PlaylistTypes.DOWNLOADED -> {
                        LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.DOWNLOADED]!!
                    }

                    LayoutConstants.PlaylistTypes.CACHED -> {
                        LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.CACHED]!!
                    }

                    LayoutConstants.PlaylistTypes.UPLOADED -> {
                        LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.UPLOADED]!!
                    }

                    else -> {
                        if (UiState.showIntegrations) {
                            "Integrations"
                        } else {
                            visibleItems.getOrNull(selectedNavIndex)?.label ?: "Metrolist"
                        }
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
        SearchState.searchSummaryPage = null
        SearchState.searchResultPage = null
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
    var dragStartWidth by remember { mutableFloatStateOf(sidebarWidth) }

    Box(
        modifier =
            modifier
                .fillMaxHeight()
                .width(12.dp)
                .offset(x = (-6).dp)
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
                    if (isHovering) {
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
                            dragStartWidth = sidebarWidth
                        },
                        onDrag = { _, dragAmount ->
                            dragStartWidth += dragAmount.x
                            onWidthChange(
                                dragStartWidth.coerceIn(
                                    SideRailCollapsedWidth.value,
                                    SideRailWidth.value,
                                ),
                            )
                        },
                        onDragEnd = {
                            val snapThreshold = 15.dp.value
                            onWidthChange(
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
