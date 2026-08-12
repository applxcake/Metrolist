/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch

/** A section shown in the navigation rail of a Lampcord-style overlay dialog. */
data class OverlaySection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val content: @Composable (ColorScheme) -> Unit,
)

/**
 * Lampcord-style overlay dialog shared by Settings and Integrations: a centered title bar,
 * a wide M3E navigation rail with a search FAB, and a rounded content pane.
 */
@Composable
fun OverlayScaffold(
    title: String,
    onDismiss: () -> Unit,
    sections: List<OverlaySection>,
    colorScheme: ColorScheme,
    initialSectionIndex: Int = 0,
    searchLabel: String = "Search settings",
    searchEnabled: Boolean = true,
    sectionVisible: (Int) -> Boolean = { true },
    maxWidth: Dp = 1080.dp,
    maxHeight: Dp = 720.dp,
    content: @Composable (index: Int) -> Unit = { index -> sections[index].content(colorScheme) },
) {
    var selectedIndex by remember { mutableStateOf(initialSectionIndex) }
    var searchQuery by remember { mutableStateOf("") }

    CompositionLocalProvider(LocalSettingsSearchQuery provides searchQuery) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Card(
                modifier =
                    Modifier
                        .padding(16.dp)
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxHeight)
                        .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val compact = maxWidth < 720.dp
                    if (compact) {
                        CompactOverlay(
                            title = title,
                            onDismiss = onDismiss,
                            sections = sections,
                            selectedIndex = selectedIndex,
                            onSectionSelected = { selectedIndex = it },
                            searchLabel = searchLabel,
                            searchEnabled = searchEnabled,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            sectionVisible = sectionVisible,
                            colorScheme = colorScheme,
                            content = content,
                        )
                    } else {
                        DesktopOverlay(
                            title = title,
                            onDismiss = onDismiss,
                            sections = sections,
                            selectedIndex = selectedIndex,
                            onSectionSelected = { selectedIndex = it },
                            searchLabel = searchLabel,
                            searchEnabled = searchEnabled,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            sectionVisible = sectionVisible,
                            colorScheme = colorScheme,
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

/** Desktop layout: centered title bar, wide navigation rail, and a rounded content pane. */
@Composable
private fun DesktopOverlay(
    title: String,
    onDismiss: () -> Unit,
    sections: List<OverlaySection>,
    selectedIndex: Int,
    onSectionSelected: (Int) -> Unit,
    searchLabel: String,
    searchEnabled: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sectionVisible: (Int) -> Boolean,
    colorScheme: ColorScheme,
    content: @Composable (Int) -> Unit,
) {
    val railState = rememberWideNavigationRailState(initialValue = WideNavigationRailValue.Expanded)
    val scope = rememberCoroutineScope()
    val railExpanded = railState.currentValue == WideNavigationRailValue.Expanded
    var searchActive by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Title bar
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 16.dp, end = 16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    MetrolistIcons.Default.Close,
                    contentDescription = "Close",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Wide navigation rail
            WideNavigationRail(
                state = railState,
                colors =
                    WideNavigationRailDefaults.colors(
                        containerColor = colorScheme.surfaceContainerLowest,
                    ),
                windowInsets = WindowInsets(0.dp),
                contentPadding = PaddingValues(0.dp),
                header = {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp),
                    ) {
                        IconButton(
                            onClick = { scope.launch { railState.toggle() } },
                        ) {
                            Icon(
                                imageVector =
                                    if (railExpanded) {
                                        MetrolistIcons.AutoMirrored.Filled.MenuOpen
                                    } else {
                                        MetrolistIcons.Filled.Menu
                                    },
                                contentDescription =
                                    if (railExpanded) {
                                        "Collapse settings navigation"
                                    } else {
                                        "Expand settings navigation"
                                    },
                            )
                        }

                        if (searchEnabled) {
                            ExtendedFloatingActionButton(
                                onClick = { searchActive = !searchActive },
                                expanded = railExpanded,
                                icon = {
                                    Icon(
                                        MetrolistIcons.Outlined.Search,
                                        contentDescription = null,
                                    )
                                },
                                text = { Text(searchLabel) },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                },
            ) {
                sections.forEachIndexed { index, section ->
                    if (sectionVisible(index)) {
                        WideNavigationRailItem(
                            selected = selectedIndex == index,
                            railExpanded = railExpanded,
                            onClick = { onSectionSelected(index) },
                            icon = {
                                Icon(
                                    section.icon,
                                    contentDescription = section.title,
                                )
                            },
                            label = {
                                Text(
                                    section.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }

            // Main content area
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 8.dp, bottom = 8.dp),
                shape = MaterialTheme.shapes.medium,
                color = colorScheme.surfaceContainerLow,
            ) {
                OverlayContentPane(
                    selectedIndex = selectedIndex,
                    searchLabel = searchLabel,
                    searchEnabled = searchEnabled,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    colorScheme = colorScheme,
                    content = content,
                    searchActive = searchActive,
                    onSearchActiveChange = { searchActive = it },
                )
            }
        }
    }
}

/** Compact layout: section list on the left, with a full-width detail pane for the selected section. */
@Composable
private fun CompactOverlay(
    title: String,
    onDismiss: () -> Unit,
    sections: List<OverlaySection>,
    selectedIndex: Int,
    onSectionSelected: (Int) -> Unit,
    searchLabel: String,
    searchEnabled: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sectionVisible: (Int) -> Boolean,
    colorScheme: ColorScheme,
    content: @Composable (Int) -> Unit,
) {
    var showCompactDetail by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxSize()) {
        if (!showCompactDetail) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .background(colorScheme.surfaceContainerLowest)
                        .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            MetrolistIcons.Default.Close,
                            contentDescription = "Close",
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (searchEnabled) {
                    val searchBarColors =
                        SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = searchQuery,
                                onQueryChange = onSearchQueryChange,
                                onSearch = {},
                                expanded = false,
                                onExpandedChange = {},
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("$searchLabel...") },
                                leadingIcon = {
                                    Icon(
                                        MetrolistIcons.Outlined.Search,
                                        contentDescription = null,
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(
                                                MetrolistIcons.Default.Close,
                                                contentDescription = "Clear search",
                                            )
                                        }
                                    }
                                },
                                colors = searchBarColors.inputFieldColors,
                            )
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier.fillMaxWidth(),
                        colors = searchBarColors,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        windowInsets = WindowInsets(0),
                        content = {},
                    )

                    Spacer(Modifier.height(16.dp))
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(sections.indices.toList(), key = { it }) { index ->
                        if (!sectionVisible(index)) return@items
                        val section = sections[index]
                        val isSelected = selectedIndex == index

                        val animatedIconColor by animateColorAsState(
                            targetValue = if (isSelected) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh,
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                            label = "iconBgColor",
                        )
                        val animatedIconTint by animateColorAsState(
                            targetValue = if (isSelected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                            label = "iconTint",
                        )

                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.Tab,
                                        onClick = {
                                            onSectionSelected(index)
                                            onSearchQueryChange("")
                                            showCompactDetail = true
                                        },
                                    ).padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = animatedIconColor,
                            ) {
                                Icon(
                                    section.icon,
                                    contentDescription = section.title,
                                    tint = animatedIconTint,
                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    section.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCompactDetail) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                OverlayContentPane(
                    selectedIndex = selectedIndex,
                    searchLabel = searchLabel,
                    searchEnabled = searchEnabled,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    colorScheme = colorScheme,
                    content = content,
                    topPadding = 56.dp,
                )

                IconButton(
                    onClick = { showCompactDetail = false },
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to categories",
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayContentPane(
    selectedIndex: Int,
    searchLabel: String,
    searchEnabled: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    colorScheme: ColorScheme,
    content: @Composable (Int) -> Unit,
    topPadding: Dp = 0.dp,
    searchActive: Boolean = false,
    onSearchActiveChange: (Boolean) -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (searchEnabled) {
            AnimatedVisibility(
                visible = searchActive,
                enter = fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(200)) { -it },
                exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(animationSpec = tween(150)) { -it },
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                OverlaySearchInput(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    searchLabel = searchLabel,
                    onClose = { onSearchActiveChange(false) },
                    colorScheme = colorScheme,
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize().padding(top = topPadding),
        ) {
            AnimatedContent(
                targetState = selectedIndex,
                transitionSpec = {
                    val isForward = targetState > initialState
                    (
                        slideInVertically(
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                            initialOffsetY = { if (isForward) it else -it },
                        ) + fadeIn(animationSpec = tween(300))
                    ) togetherWith (
                        slideOutVertically(
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                            targetOffsetY = { if (isForward) -it else it },
                        ) + fadeOut(animationSpec = tween(200))
                    )
                },
                label = "overlayContent",
            ) { index ->
                content(index)
            }

            if (searchEnabled && searchQuery.isNotEmpty()) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "Searching: \"$searchQuery\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onPrimaryContainer,
                        )
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.size(20.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(14.dp),
                                tint = colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Search input shown over the content pane when the rail's search FAB is active. */
@Composable
private fun OverlaySearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    searchLabel: String,
    onClose: () -> Unit,
    colorScheme: ColorScheme,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        SearchBarDefaults.InputField(
            query = query,
            onQueryChange = onQueryChange,
            onSearch = {},
            expanded = false,
            onExpandedChange = {},
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            placeholder = { Text("$searchLabel...") },
            leadingIcon = {
                Icon(
                    MetrolistIcons.Outlined.Search,
                    contentDescription = null,
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = {
                        if (query.isNotEmpty()) {
                            onQueryChange("")
                        } else {
                            onClose()
                        }
                    },
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = "Clear search",
                    )
                }
            },
            colors = SearchBarDefaults.colors(containerColor = colorScheme.surfaceContainerHigh).inputFieldColors,
        )
    }
}
