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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back_to_categories_cd
import com.metrolist.shared.generated.resources.clear_search_cd
import com.metrolist.shared.generated.resources.close_cd
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_ellipsis
import com.metrolist.shared.generated.resources.searching_for
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/**
 * Metadata for a section shown in the overlay navigation rail.
 *
 * Keep composable content at the call site. Compose function getters in cross-file models can
 * produce incompatible JVM arities during incremental compilation.
 */
data class OverlaySection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

/**
 * Lampcord-style overlay dialog shared by Settings and Integrations: a left navigation sidebar
 * with search and section list, and a rounded content pane.
 */
@Composable
fun OverlayScaffold(
    title: String,
    onDismiss: () -> Unit,
    sections: List<OverlaySection>,
    colorScheme: ColorScheme,
    initialSectionIndex: Int = 0,
    searchLabel: String = stringResource(Res.string.search),
    searchEnabled: Boolean = true,
    sectionVisible: (Int) -> Boolean = { true },
    maxWidth: Dp = 1080.dp,
    maxHeight: Dp = 720.dp,
    content: @Composable (index: Int) -> Unit,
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

/** Desktop layout: sidebar with settings sections and search input, and a rounded content pane. */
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
    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Row
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(start = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
            ) {
                Icon(
                    MetrolistIcons.Default.Close,
                    contentDescription = stringResource(Res.string.close_cd),
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Main Body Row (Sidebar & Content Card share exact top y-offset)
        Row(modifier = Modifier.fillMaxSize()) {
            // Sidebar Navigation
            Column(
                modifier =
                    Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                        .background(colorScheme.surfaceContainerLowest)
                        .padding(horizontal = 16.dp),
            ) {
                if (searchEnabled) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(Res.string.search_ellipsis),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                                    cursorBrush = SolidColor(colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.Close,
                                        contentDescription = stringResource(Res.string.clear_search_cd),
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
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
                                        onClick = { onSectionSelected(index) },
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
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Main Content Area Surface
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 12.dp, bottom = 12.dp),
                shape = MaterialTheme.shapes.medium,
                color = colorScheme.surfaceContainerLow,
            ) {
                OverlayContentPane(
                    selectedIndex = selectedIndex,
                    searchEnabled = searchEnabled,
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    colorScheme = colorScheme,
                    content = content,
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
                            contentDescription = stringResource(Res.string.close_cd),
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
                                placeholder = { Text(stringResource(Res.string.search_ellipsis)) },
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
                                                contentDescription = stringResource(Res.string.clear_search_cd),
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
                        contentDescription = stringResource(Res.string.back_to_categories_cd),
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
    searchEnabled: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    colorScheme: ColorScheme,
    content: @Composable (Int) -> Unit,
    topPadding: Dp = 0.dp,
) {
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
                        stringResource(Res.string.searching_for, searchQuery),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onPrimaryContainer,
                    )
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(20.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.clear_search_cd),
                            modifier = Modifier.size(14.dp),
                            tint = colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}
