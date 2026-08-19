/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.layouts.LayoutConstants
import com.metrolist.desktop.ui.layouts.LayoutUtils
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.searchPresentation
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun SidebarContent(
    selectedNavIndex: Int,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    isSidebarExpanded: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    showSearchInSidebar: Boolean = false,
    searchText: String = "",
    onSearchChange: (String) -> Unit = {},
    onShowAccountPanel: () -> Unit = {},
) {
    val iconMap =
        mapOf(
            LayoutConstants.NavIds.HOME to (MetrolistIcons.Outlined.Home to MetrolistIcons.Default.Home),
            LayoutConstants.NavIds.LIBRARY to (MetrolistIcons.Outlined.LibraryMusic to MetrolistIcons.Default.LibraryMusic),
            LayoutConstants.NavIds.HISTORY to (MetrolistIcons.Outlined.History to MetrolistIcons.Default.History),
            LayoutConstants.NavIds.STATS to (MyStatsIcon to MyStatsIcon),
            LayoutConstants.NavIds.TOGETHER to (MyTogetherIcon to MyTogetherIcon),
        )

    val visibleItems by LayoutUtils.rememberVisibleNavItems()

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = if (isSidebarExpanded) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (isSidebarExpanded) {
            SidebarHeader(
                isSidebarExpanded = true,
                onToggleSidebar = onToggleSidebar,
                showSearchInSidebar = showSearchInSidebar,
                searchText = searchText,
                colorScheme = colorScheme,
            )
        }

        val defaultEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val defaultSpatialFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val defaultSpatialInt = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        val fastSpatialInt = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()

        AnimatedContent(
            targetState = LibraryState.isEditingSidebar,
            transitionSpec = {
                if (targetState) {
                    (
                        fadeIn(animationSpec = defaultEffects) +
                            slideInVertically(animationSpec = defaultSpatialInt) { it / 12 } +
                            scaleIn(animationSpec = defaultSpatialFloat, initialScale = 0.97f)
                    ).togetherWith(
                        fadeOut(animationSpec = fastEffects) +
                            slideOutVertically(animationSpec = fastSpatialInt) { -it / 12 },
                    )
                } else {
                    (
                        fadeIn(animationSpec = defaultEffects) +
                            slideInVertically(animationSpec = defaultSpatialInt) { -it / 12 } +
                            scaleIn(animationSpec = defaultSpatialFloat, initialScale = 0.97f)
                    ).togetherWith(
                        fadeOut(animationSpec = fastEffects) +
                            slideOutVertically(animationSpec = fastSpatialInt) { it / 12 },
                    )
                }
            },
            label = "SidebarEditTransition",
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { isEditing ->
            if (isEditing) {
                EditableSidebarNavigation(
                    iconMap = iconMap,
                    colorScheme = colorScheme,
                    onToggleSidebar = onToggleSidebar,
                )
            } else {
                SidebarNavigationRail(
                    visibleItems = visibleItems,
                    selectedNavIndex = selectedNavIndex,
                    iconMap = iconMap,
                    colorScheme = colorScheme,
                    onNavSelect = onNavSelect,
                    railExpanded = isSidebarExpanded,
                    onToggleSidebar = onToggleSidebar,
                    showSearchInSidebar = showSearchInSidebar,
                    searchText = searchText,
                )
            }
        }
    }
}

@Composable
private fun ExpressiveSidebarSearchFAB(
    isExpanded: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    var queryText by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableStateOf(-1) }
    val focusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    // Build the combined suggestion list exactly like FloatingSearchOverlay
    val historyItems = SearchState.searchHistory
    val remoteSuggestions = SearchState.searchSuggestions
    val presentation = searchPresentation(queryText, false, remoteSuggestions != null)

    val historyToDisplay =
        remember(queryText, historyItems) {
            if (queryText.isEmpty()) {
                historyItems.take(5)
            } else {
                historyItems.filter { it.contains(queryText, ignoreCase = true) && it.lowercase() != queryText.lowercase() }.take(3)
            }
        }

    val querySuggestions =
        remember(queryText, historyToDisplay, remoteSuggestions) {
            val history: List<Pair<String, Boolean>> = historyToDisplay.map { it to true }
            val remote: List<Pair<String, Boolean>> =
                remoteSuggestions
                    ?.queries
                    .orEmpty()
                    .filterNot { s -> history.any { it.first.equals(s, ignoreCase = true) } }
                    .map { it to false }
            (history + remote).take(8)
        }

    val totalItems = querySuggestions.size

    LaunchedEffect(isMenuOpen) {
        if (isMenuOpen) {
            UiState.isTextInputFocused = true
            delay(50)
            focusRequester.requestFocus()
        } else {
            UiState.isTextInputFocused = false
            queryText = ""
            selectedIndex = -1
        }
    }

    DisposableEffect(Unit) {
        onDispose { UiState.isTextInputFocused = false }
    }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            val targetPx = (selectedIndex * 48).coerceAtMost(scrollState.maxValue)
            scrollState.animateScrollTo(targetPx)
        }
    }

    val performSubmit = {
        val finalQuery =
            if (selectedIndex in querySuggestions.indices) {
                querySuggestions[selectedIndex].first
            } else {
                queryText
            }
        if (finalQuery.isNotBlank()) {
            PlayerState.exitFullscreen()
            UiState.showSignIn = false
            UiState.showSwitchChannel = false
            UiState.showSettings = false
            UiState.showIntegrations = false
            PlaylistAlbumState.selectedLocalPlaylist = null
            ArtistState.selectedArtistId = null
            PlaylistAlbumState.selectedPlaylistId = null
            PlaylistAlbumState.selectedPlaylistIdSetter = null
            PlaylistAlbumState.selectedAlbumId = null
            PlaylistAlbumState.selectedAlbumIdSetter = null
            BrowseState.clear()
            PodcastState.clear()
            SearchState.addSearchQuery(finalQuery)
            SearchState.search(finalQuery)
            isMenuOpen = false
        }
    }

    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = { isMenuOpen = !isMenuOpen },
            shape = CircleShape,
            color = colorScheme.primaryContainer,
            contentColor = colorScheme.onPrimaryContainer,
            shadowElevation = 1.dp,
            modifier =
                if (isExpanded) {
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp)
                } else {
                    Modifier
                        .size(56.dp)
                },
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Search,
                    contentDescription = "Search music",
                    modifier = Modifier.size(24.dp),
                )
                AnimatedVisibility(
                    visible = isExpanded,
                    enter =
                        fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()) +
                            expandHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
                    exit =
                        fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()) +
                            shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Search",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
            offset = DpOffset(if (isExpanded) 12.dp else 56.dp, 4.dp),
            modifier =
                Modifier
                    .width(320.dp)
                    .background(colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(16.dp))
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionDown -> {
                                    if (totalItems > 0) selectedIndex = (selectedIndex + 1).coerceAtMost(totalItems - 1)
                                    true
                                }

                                Key.DirectionUp -> {
                                    selectedIndex = (selectedIndex - 1).coerceAtLeast(-1)
                                    true
                                }

                                Key.Enter -> {
                                    performSubmit()
                                    true
                                }

                                Key.Escape -> {
                                    isMenuOpen = false
                                    true
                                }

                                else -> {
                                    false
                                }
                            }
                        } else {
                            false
                        }
                    },
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                // Search text field
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.Search,
                            contentDescription = "Search",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (queryText.isEmpty()) {
                                Text(
                                    "Search music...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.align(Alignment.CenterStart),
                                )
                            }
                            BasicTextField(
                                value = queryText,
                                onValueChange = {
                                    queryText = it
                                    selectedIndex = -1
                                    SearchState.onQueryChange(it)
                                },
                                textStyle =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        color = colorScheme.onSurface,
                                        fontWeight = FontWeight.Normal,
                                    ),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.CenterStart)
                                        .focusRequester(focusRequester)
                                        .onPreviewKeyEvent { event ->
                                            if (event.type == KeyEventType.KeyDown) {
                                                when (event.key) {
                                                    Key.DirectionDown -> {
                                                        if (totalItems > 0) {
                                                            selectedIndex = (selectedIndex + 1).coerceAtMost(totalItems - 1)
                                                        }
                                                        true
                                                    }

                                                    Key.DirectionUp -> {
                                                        if (totalItems > 0) {
                                                            selectedIndex = (selectedIndex - 1).coerceAtLeast(-1)
                                                        }
                                                        true
                                                    }

                                                    Key.Enter -> {
                                                        performSubmit()
                                                        true
                                                    }

                                                    Key.Escape -> {
                                                        isMenuOpen = false
                                                        true
                                                    }

                                                    else -> {
                                                        false
                                                    }
                                                }
                                            } else {
                                                false
                                            }
                                        },
                                singleLine = true,
                                cursorBrush = SolidColor(colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { performSubmit() }),
                                decorationBox = { inner -> inner() },
                            )
                        }
                        if (queryText.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    queryText = ""
                                    selectedIndex = -1
                                    SearchState.onQueryChange("")
                                },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Suggestions list (history + remote autocomplete)
                if (querySuggestions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (queryText.isNotBlank()) "Suggestions" else "Recent Searches",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurfaceVariant,
                        )
                        if (queryText.isBlank()) {
                            Text(
                                text = "Clear all",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.primary,
                                modifier = Modifier.clickable { SearchState.clearSearchHistory() },
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(modifier = Modifier.heightIn(max = 220.dp).verticalScroll(scrollState)) {
                        Column {
                            querySuggestions.forEachIndexed { index, suggestion ->
                                val (entry, isHistory) = suggestion
                                val isSelected = index == selectedIndex
                                val rowBg =
                                    if (isSelected) {
                                        colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        Color.Transparent
                                    }
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp, vertical = 1.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(rowBg)
                                            .clickable {
                                                PlayerState.exitFullscreen()
                                                UiState.showSignIn = false
                                                UiState.showSwitchChannel = false
                                                UiState.showSettings = false
                                                UiState.showIntegrations = false
                                                PlaylistAlbumState.selectedLocalPlaylist = null
                                                ArtistState.selectedArtistId = null
                                                PlaylistAlbumState.selectedPlaylistId = null
                                                PlaylistAlbumState.selectedPlaylistIdSetter = null
                                                PlaylistAlbumState.selectedAlbumId = null
                                                PlaylistAlbumState.selectedAlbumIdSetter = null
                                                BrowseState.clear()
                                                PodcastState.clear()
                                                SearchState.addSearchQuery(entry)
                                                SearchState.search(entry)
                                                isMenuOpen = false
                                            }.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (isHistory) MetrolistIcons.Default.History else MetrolistIcons.Default.Search,
                                        contentDescription = null,
                                        tint =
                                            if (isSelected) {
                                                colorScheme.onPrimaryContainer
                                            } else {
                                                colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                            },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        entry,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isHistory) {
                                        IconButton(
                                            onClick = { SearchState.removeSearchQuery(entry) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                MetrolistIcons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarHeader(
    isSidebarExpanded: Boolean,
    onToggleSidebar: () -> Unit,
    showSearchInSidebar: Boolean,
    searchText: String,
    colorScheme: ColorScheme,
) {
    val isEditing = LibraryState.isEditingSidebar

    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    Column(
        modifier = Modifier.fillMaxWidth().animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    if (isEditing) {
                        LibraryState.isEditingSidebar = false
                    }
                    onToggleSidebar()
                },
                modifier =
                    Modifier
                        .size(48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isEditing) "Cancel editing and collapse" else "Collapse navigation rail"
                        },
            ) {
                Icon(
                    imageVector = MetrolistIcons.AutoMirrored.Filled.MenuOpen,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }

            AnimatedContent(
                targetState = isEditing,
                transitionSpec = {
                    (
                        fadeIn(animationSpec = fastEffects) +
                            scaleIn(animationSpec = fastSpatial, initialScale = 0.8f)
                    ).togetherWith(
                        fadeOut(animationSpec = fastEffects) +
                            scaleOut(animationSpec = fastSpatial, targetScale = 0.8f),
                    )
                },
                label = "EditHeaderIconTransition",
            ) { editing ->
                IconButton(
                    onClick = { LibraryState.isEditingSidebar = !isEditing },
                    modifier =
                        Modifier
                            .size(40.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = if (editing) "Done editing navigation" else "Edit navigation items"
                            },
                ) {
                    Icon(
                        imageVector = if (editing) MetrolistIcons.Default.Check else MetrolistIcons.Default.Edit,
                        contentDescription = null,
                        tint = if (editing) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSearchInSidebar && !isEditing,
            enter =
                fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(), expandFrom = Alignment.Top),
            exit =
                fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Top),
        ) {
            ExpressiveSidebarSearchFAB(
                isExpanded = true,
                colorScheme = colorScheme,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ColumnScope.EditableSidebarNavigation(
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme,
    onToggleSidebar: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(colorScheme.surfaceContainer),
    ) {
        val lazyListState = rememberLazyListState()
        val reorderableState =
            rememberReorderableLazyListState(lazyListState) { from, to ->
                val newList = LibraryState.sidebarNavItems.toMutableList()
                val item = newList.removeAt(from.index)
                newList.add(to.index, item)
                LibraryState.saveSidebarNavItems(newList)
            }

        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            items(LibraryState.sidebarNavItems, key = { it.id }) { navItem ->
                val index = LibraryState.sidebarNavItems.indexOf(navItem)

                fun moveTo(target: Int) {
                    val newList = LibraryState.sidebarNavItems.toMutableList()
                    val moved = newList.removeAt(index)
                    newList.add(target, moved)
                    LibraryState.saveSidebarNavItems(newList)
                }
                ReorderableItem(reorderableState, key = navItem.id) {
                    val icons =
                        iconMap[navItem.id] ?: (MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark)
                    EditingSidebarNavItem(
                        navItem = navItem,
                        icon = icons.first,
                        onToggleVisibility = {
                            val newList =
                                LibraryState.sidebarNavItems.map {
                                    if (it.id == navItem.id) it.copy(visible = !it.visible) else it
                                }
                            LibraryState.saveSidebarNavItems(newList)
                        },
                        colorScheme = colorScheme,
                        modifier = Modifier.draggableHandle(),
                        onMoveUp = if (index > 0) ({ moveTo(index - 1) }) else null,
                        onMoveDown = if (index < LibraryState.sidebarNavItems.lastIndex) ({ moveTo(index + 1) }) else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarNavigationRail(
    visibleItems: List<NavItem>,
    selectedNavIndex: Int,
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    railExpanded: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    showSearchInSidebar: Boolean = false,
    searchText: String = "",
    onSearchChange: (String) -> Unit = {},
    isSearchFocused: Boolean = false,
    onSearchFocusChange: (Boolean) -> Unit = {},
) {
    val railState =
        rememberWideNavigationRailState(
            initialValue = if (railExpanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed,
        )
    LaunchedEffect(railExpanded) {
        if (railExpanded) {
            railState.expand()
        } else {
            railState.collapse()
        }
    }
    val railPaddingEnd by animateDpAsState(
        targetValue = if (railExpanded) 4.dp else 0.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "railPaddingEnd",
    )
    WideNavigationRail(
        state = railState,
        modifier = Modifier.fillMaxWidth(),
        windowInsets = WindowInsets(0),
        colors =
            WideNavigationRailDefaults.colors(
                containerColor = colorScheme.surfaceContainer,
            ),
        contentPadding =
            PaddingValues(
                start = 4.dp,
                end = railPaddingEnd.coerceAtLeast(0.dp),
            ),
    ) {
        // Collapsed Hamburger & Collapsed Search FAB inside rail
        if (!railExpanded) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = onToggleSidebar,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Expand navigation rail"
                            },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Menu,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = showSearchInSidebar,
                enter = fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                ExpressiveSidebarSearchFAB(
                    isExpanded = false,
                    colorScheme = colorScheme,
                )
            }
        }

        visibleItems.forEachIndexed { idx, navItem ->
            val icons =
                iconMap[navItem.id] ?: (MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark)
            val selected =
                selectedNavIndex == idx && !UiState.showSignIn && !UiState.showSwitchChannel && !UiState.showSettings &&
                    !UiState.showIntegrations && ArtistState.selectedArtistId == null &&
                    PlaylistAlbumState.selectedPlaylistId == null && PlaylistAlbumState.selectedAlbumId == null

            WideNavigationRailItem(
                selected = selected,
                onClick = {
                    PodcastState.clear()
                    onNavSelect(idx)
                },
                icon = {
                    Icon(
                        if (selected) icons.second else icons.first,
                        contentDescription = null,
                    )
                },
                label = { Text(navItem.label) },
                railExpanded = railExpanded,
                iconPosition = if (railExpanded) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top,
                modifier =
                    Modifier
                        .padding(vertical = 4.dp)
                        .semantics {
                            role = Role.Tab
                            contentDescription = navItem.label
                        },
            )
        }
    }
}

private val MyStatsIcon = MetrolistIcons.Outlined.BarChart4Bars
private val MyTogetherIcon = MetrolistIcons.Outlined.Group
