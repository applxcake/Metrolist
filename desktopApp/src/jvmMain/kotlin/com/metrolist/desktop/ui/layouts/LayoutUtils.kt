package com.metrolist.desktop.ui.layouts

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ColorScheme
import java.awt.Cursor
import kotlin.math.abs
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.constants.*

/**
 * Shared utilities for layout components to reduce duplication
 */
object LayoutUtils {

    /**
     * Calculates sidebar expansion progress efficiently
     */
    @Composable
    fun rememberExpansionProgress(sidebarWidth: Float): State<Float> {
        return remember(sidebarWidth) {
            derivedStateOf {
                ((sidebarWidth - SideRailCollapsedWidth.value) /
                 (SideRailWidth.value - SideRailCollapsedWidth.value)).coerceIn(0f, 1f)
            }
        }
    }

    /**
     * Determines if sidebar is expanded based on width
     */
    fun isSidebarExpanded(sidebarWidth: Float): Boolean =
        sidebarWidth > SideRailExpandThreshold.value

    /**
     * Gets filtered visible navigation items efficiently
     */
    @Composable
    fun rememberVisibleNavItems(): State<List<com.metrolist.desktop.state.NavItem>> {
        return remember {
            derivedStateOf {
                if (AppState.isEditingSidebar) {
                    AppState.sidebarNavItems
                } else {
                    AppState.sidebarNavItems.filter { it.visible }
                }
            }
        }
    }

    /**
     * Generates page key based on current app state
     */
    @Composable
    fun rememberPageKey(
        searchText: String,
        visibleItems: List<com.metrolist.desktop.state.NavItem>,
        selectedNavIndex: Int
    ): State<String> {
        return remember(searchText, AppState.showSignIn, AppState.showIntegrations,
                       AppState.selectedLocalPlaylist, AppState.selectedArtistId,
                       AppState.selectedPlaylistId, AppState.selectedAlbumId,
                       AppState.searchSummaryPage, AppState.searchResultPage,
                       visibleItems, selectedNavIndex) {
            derivedStateOf {
                when {
                    AppState.showSignIn -> LayoutConstants.PageKeys.SIGN_IN
                    AppState.showIntegrations -> LayoutConstants.PageKeys.INTEGRATIONS
                    AppState.selectedLocalPlaylist != null -> LayoutConstants.PageKeys.LOCAL_PLAYLIST
                    AppState.selectedArtistId != null -> LayoutConstants.PageKeys.ARTIST
                    AppState.selectedPlaylistId != null -> LayoutConstants.PageKeys.PLAYLIST
                    AppState.selectedAlbumId != null -> LayoutConstants.PageKeys.ALBUM
                    searchText.isNotEmpty() || AppState.searchSummaryPage != null ||
                    AppState.searchResultPage != null -> LayoutConstants.PageKeys.SEARCH
                    else -> visibleItems.getOrNull(selectedNavIndex)?.id ?: LayoutConstants.PageKeys.HOME
                }
            }
        }
    }

    /**
     * Gets current title based on app state
     */
    @Composable
    fun rememberCurrentTitle(
        visibleItems: List<com.metrolist.desktop.state.NavItem>,
        selectedNavIndex: Int
    ): State<String> {
        return remember(AppState.selectedLocalPlaylist, AppState.showIntegrations) {
            derivedStateOf {
                when (AppState.selectedLocalPlaylist) {
                    LayoutConstants.PlaylistTypes.TOP50 -> LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.TOP50]!!
                    LayoutConstants.PlaylistTypes.DOWNLOADED -> LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.DOWNLOADED]!!
                    LayoutConstants.PlaylistTypes.CACHED -> LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.CACHED]!!
                    LayoutConstants.PlaylistTypes.UPLOADED -> LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.UPLOADED]!!
                    else -> if (AppState.showIntegrations) "Integrations"
                            else visibleItems.getOrNull(selectedNavIndex)?.label ?: "Metrolist"
                }
            }
        }
    }

    /**
     * Centralized navigation clearing logic to avoid duplication
     */
    fun clearNavigationAndReturn(
        mainTabIndex: Int? = null,
        clearSearch: () -> Unit = {},
        clearFocus: () -> Unit = {}
    ) {
        AppState.isExpanded = false
        AppState.showSignIn = false
        AppState.showSettings = false
        AppState.showIntegrations = false
        AppState.selectedLocalPlaylist = null
        AppState.selectedArtistId = null
        AppState.selectedPlaylistId = null
        AppState.selectedAlbumId = null
        AppState.searchSummaryPage = null
        AppState.searchResultPage = null
        clearSearch()
        clearFocus()
        mainTabIndex?.let { AppState.navigateTo(mainTabIndex = it) }
    }
}

/**
 * Reusable sidebar drag handle component to eliminate duplication
 */
@Composable
fun SidebarDragHandle(
    sidebarWidth: Float,
    onWidthChange: (Float) -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    var isHovering by remember { mutableStateOf(false) }
    var dragStartWidth by remember { mutableFloatStateOf(sidebarWidth) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(12.dp)
            .offset(x = (-6).dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter -> isHovering = true
                            PointerEventType.Exit -> isHovering = false
                            else -> {}
                        }
                    }
                }
            }
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
            .drawBehind {
                if (isHovering) {
                    val lineX = size.width / 2
                    drawLine(
                        color = colorScheme.primary,
                        start = Offset(lineX, size.height * 0.3f),
                        end = Offset(lineX, size.height * 0.7f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        dragStartWidth = sidebarWidth
                    },
                    onDrag = { _, dragAmount ->
                        dragStartWidth += dragAmount.x
                        onWidthChange(
                            dragStartWidth.coerceIn(
                                SideRailCollapsedWidth.value,
                                SideRailWidth.value
                            )
                        )
                    },
                    onDragEnd = {
                        val snapThreshold = 15.dp.value
                        onWidthChange(
                            when {
                                abs(dragStartWidth - SideRailCollapsedWidth.value) <= snapThreshold ->
                                    SideRailCollapsedWidth.value
                                abs(dragStartWidth - SideRailWidth.value) <= snapThreshold ->
                                    SideRailWidth.value
                                else -> dragStartWidth.coerceIn(
                                    SideRailCollapsedWidth.value,
                                    SideRailWidth.value
                                )
                            }
                        )
                    }
                )
            }
    )
}