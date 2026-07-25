/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.components
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.WindowScope
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.layouts.AccountMenu
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.DownloadState
import com.metrolist.desktop.utils.MacWindowUtils
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.desktop.utils.WindowRestore
import com.metrolist.desktop.window.jna.structure.isWindows10OrLater
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.NavigationState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.OsUtil

@Composable
fun WindowScope.CustomTitleBar(
    title: String,
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onMaximize: () -> Unit,
    isSidebarExpanded: Boolean = true,
    onToggleSidebar: () -> Unit = {},
    isEditingSidebar: Boolean = false,
    onToggleEdit: () -> Unit = {},
    selectedNavIndex: Int = 0,
    onNavSelect: (Int) -> Unit = {},
    hideSearch: Boolean = false,
    onRefresh: (() -> Unit)? = null,
) {
    var isSearchFocused by remember { mutableStateOf(false) }
    var showAccountPanel by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val searchWidth = 420.dp

    val useWaylandDrag = remember { OsUtil.isLinux && WaylandScale.isWayland() }
    val isMacOS = OsUtil.isMac

    val navItems: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                IconButton(
                    onClick = { showAccountPanel = !showAccountPanel },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        MetrolistIcons.Filled.MoreHoriz,
                        contentDescription = "Menu",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (showAccountPanel) {
                    AccountMenu(
                        colorScheme = colorScheme,
                        onDismiss = { showAccountPanel = false },
                    )
                }
            }

            NavigationButtons(colorScheme)
        }
    }

    val sidebarItems: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleSidebar,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    if (isSidebarExpanded) MetrolistIcons.AutoMirrored.Filled.MenuOpen else MetrolistIcons.Filled.Menu,
                    contentDescription = "Toggle Sidebar",
                    tint = if (isSidebarExpanded) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (isSidebarExpanded) {
                IconButton(
                    onClick = onToggleEdit,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        if (isEditingSidebar) MetrolistIcons.Default.Check else MetrolistIcons.Default.Edit,
                        contentDescription = if (isEditingSidebar) "Done editing" else "Edit sidebar",
                        tint = if (isEditingSidebar) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    val titlebarContent: @Composable () -> Unit = {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(colorScheme.surfaceContainer)
                    .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Start Content
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                if (isMacOS) {
                    Spacer(Modifier.width(12.dp))
                    sidebarItems()
                } else {
                    navItems()
                    sidebarItems()
                }
                onRefresh?.let { refresh ->
                    IconButton(onClick = refresh, modifier = Modifier.size(40.dp)) {
                        Icon(
                            MetrolistIcons.Outlined.Refresh,
                            contentDescription = "Refresh $title",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Search Area (Center)
            if (!hideSearch) {
                Box(
                    modifier = Modifier.weight(2f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.widthIn(max = searchWidth).fillMaxWidth()) {
                        BasicTextField(
                            value = searchText,
                            onValueChange = onSearchChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(32.dp)
                                    .semantics { contentDescription = "Search music" }
                                    .background(colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .onFocusChanged {
                                        if (Settings.shared.floatingSearch && it.isFocused) {
                                            UiState.showFloatingSearch = true
                                        } else {
                                            isSearchFocused = it.isFocused
                                            onSearchFocusChange(it.isFocused)
                                            UiState.isSearchFocused = it.isFocused
                                        }
                                    }.onKeyEvent {
                                        if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) {
                                            PlayerState.isExpanded = false
                                            SearchState.addSearchQuery(searchText)
                                            if (SearchState.search(searchText)) onSearchChange("")
                                            focusManager.clearFocus()
                                            false
                                        } else {
                                            false
                                        }
                                    },
                            singleLine = true,
                            cursorBrush = SolidColor(colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions =
                                KeyboardActions(onSearch = {
                                    PlayerState.isExpanded = false
                                    SearchState.addSearchQuery(searchText)
                                    if (SearchState.search(searchText)) onSearchChange("")
                                    focusManager.clearFocus()
                                }),
                            decorationBox = { innerTextField ->
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.Search,
                                        null,
                                        modifier = Modifier.size(18.dp),
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                        if (searchText.isEmpty()) {
                                            Text(
                                                "Search music...",
                                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                        innerTextField()
                                    }
                                    if (searchText.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                onSearchChange("")
                                                SearchState.reset()
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                MetrolistIcons.Default.Close,
                                                "Clear search",
                                                modifier = Modifier.size(16.dp),
                                                tint = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            },
                        )

                        DropdownMenu(
                            expanded = isSearchFocused && SearchState.searchHistory.isNotEmpty(),
                            onDismissRequest = { isSearchFocused = false },
                            properties =
                                androidx.compose.ui.window
                                    .PopupProperties(focusable = false),
                            modifier = Modifier.width(searchWidth).background(colorScheme.surfaceContainerHigh),
                        ) {
                            SearchState.searchHistory.forEach { query ->
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .clickable {
                                                    PlayerState.isExpanded = false
                                                    onSearchChange(query)
                                                    SearchState.addSearchQuery(query)
                                                    if (SearchState.search(query)) onSearchChange("")
                                                    isSearchFocused = false
                                                }.padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            MetrolistIcons.Default.History,
                                            null,
                                            modifier = Modifier.size(18.dp),
                                            tint = colorScheme.onSurfaceVariant,
                                        )
                                        Text(query, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    }
                                    IconButton(
                                        onClick = {
                                            SearchState.removeSearchQuery(query)
                                        },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            MetrolistIcons.Default.Close,
                                            "Remove $query from search history",
                                            modifier = Modifier.size(18.dp),
                                            tint = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(2f))
            }

            // End Content
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (isMacOS) {
                    navItems()
                }
            }
        }
    }

    if (isMacOS && Settings.shared.enableSystemWindowFrame) {
        // In native macOS fullscreen the traffic lights are hidden by the OS, so no offset is needed there.
        val isWindowFullscreen = (window as? androidx.compose.ui.awt.ComposeWindow)?.placement == androidx.compose.ui.window.WindowPlacement.Fullscreen
        val trafficLightOffset = if (isWindowFullscreen) 0.dp else 78.dp
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp).background(colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (trafficLightOffset > 0.dp) Spacer(Modifier.width(trafficLightOffset))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                titlebarContent()
            }
        }
    } else if (useWaylandDrag) {
        WindowRestore.WindowDragHandle(
            window = window,
            isMaximized = UiState.isMaximized,
            onRestoreFromMaximized = onMaximize,
            content = titlebarContent,
        )
    } else {
        // On macOS with system window frame, use WindowDragHandle which has a 120px dead zone
        // and an 8px slop threshold protecting native traffic lights from AWT interference.
        // WindowDraggableArea installs a raw AWT mousePressed listener with no exclusion zone,
        // which cancels AppKit's click recognition on notch Macs.
        if (isMacOS && Settings.shared.enableSystemWindowFrame) {
            WindowRestore.WindowDragHandle(
                window = window,
                isMaximized = UiState.isMaximized,
                onRestoreFromMaximized = onMaximize,
                content = titlebarContent,
            )
        } else {
            titlebarContent()
        }
    }
}

@Composable
fun WindowControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    color: Color,
    isClose: Boolean = false,
) {
    var isHovered by remember { mutableStateOf(false) }
    val backgroundColor =
        if (isHovered) {
            if (isClose) Color.Red.copy(alpha = 0.8f) else Color.LightGray.copy(alpha = 0.2f)
        } else {
            Color.Transparent
        }
    val contentColor = if (isHovered && isClose) Color.White else color

    Box(
        modifier =
            Modifier
                .size(46.dp, 32.dp)
                .background(backgroundColor)
                .clickable(onClick = onClick)
                .onPointerEvent(PointerEventType.Enter) { isHovered = true }
                .onPointerEvent(PointerEventType.Exit) { isHovered = false },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(16.dp),
            tint = contentColor,
        )
    }
}

@Composable
fun WindowScope.TopBarWithPlayer(
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onMaximized: () -> Unit,
    showSearchInTopBar: Boolean = true,
    showAccountPanel: Boolean = false,
    onShowAccountPanel: () -> Unit = {},
    onDismissAccountPanel: () -> Unit = {},
    onRefresh: (() -> Unit)? = null,
) {
    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    val position by PlayerState.player.currentPosition.collectAsState()
    val duration by PlayerState.player.duration.collectAsState()
    val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f
    val swapControls = PlayerState.swapPlayerControls
    val isMacOS = OsUtil.isMac
    val navItems: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onShowAccountPanel,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    MetrolistIcons.Filled.MoreHoriz,
                    contentDescription = "Menu",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            NavigationButtons(colorScheme)
        }
    }

    val backInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }
    val playPauseInteractionSource = remember { MutableInteractionSource() }

    val isBackPressed by backInteractionSource.collectIsPressedAsState()
    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

    val playPauseWeight by animateFloatAsState(
        targetValue =
            if (isPlayPausePressed) {
                2.2f
            } else if (isBackPressed || isNextPressed) {
                1.2f
            } else {
                1.8f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val backButtonWeight by animateFloatAsState(
        targetValue =
            if (isBackPressed) {
                0.65f
            } else if (isPlayPausePressed) {
                0.35f
            } else {
                0.45f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val nextButtonWeight by animateFloatAsState(
        targetValue =
            if (isNextPressed) {
                0.65f
            } else if (isPlayPausePressed) {
                0.35f
            } else {
                0.45f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val useWaylandDrag2 = remember { OsUtil.isLinux && WaylandScale.isWayland() }
    val titlebarContent2: @Composable () -> Unit = {
        val bgColor = colorScheme.surfaceContainer
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(bgColor).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isMacOS) {
                    navItems()
                }
                onRefresh?.let { refresh ->
                    IconButton(onClick = refresh, modifier = Modifier.size(40.dp)) {
                        Icon(
                            MetrolistIcons.Outlined.Refresh,
                            contentDescription = "Refresh Home",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (currentTrack != null) {
                Row(
                    modifier = Modifier.weight(2f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (swapControls) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = colorScheme.primaryContainer.copy(alpha = 0.9f),
                                ),
                            modifier = Modifier.weight(1.5f),
                        ) {
                            Column {
                                Row(
                                    modifier =
                                        Modifier.padding(
                                            start = 8.dp,
                                            end = 8.dp,
                                            top = 8.dp,
                                            bottom = 4.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                                        AsyncImage(
                                            url = currentTrack.thumbnail ?: "",
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            currentTrack.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = colorScheme.onPrimaryContainer,
                                            modifier = Modifier.basicMarquee(),
                                        )
                                        Text(
                                            currentTrack.artists.joinToString { it.name },
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.basicMarquee(),
                                        )
                                    }
                                }
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .background(colorScheme.onPrimaryContainer.copy(alpha = 0.2f)),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(progress)
                                                .background(colorScheme.onPrimaryContainer),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            FilledTonalButton(
                                onClick = { PlayerState.skipPrevious() },
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = backInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.surfaceContainerHighest,
                                        contentColor = colorScheme.onSurface,
                                    ),
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                modifier = Modifier.height(36.dp).weight(backButtonWeight),
                            ) {
                                Icon(MetrolistIcons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(18.dp))
                            }

                            Spacer(Modifier.width(4.dp))

                            FilledTonalButton(
                                onClick = { PlayerState.togglePlay() },
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = playPauseInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary,
                                    ),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                modifier = Modifier.height(36.dp).weight(playPauseWeight),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                        null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isPlaying) "Pause" else "Play",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Spacer(Modifier.width(4.dp))

                            FilledTonalButton(
                                onClick = { PlayerState.skipNext() },
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = nextInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.surfaceContainerHighest,
                                        contentColor = colorScheme.onSurface,
                                    ),
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                modifier = Modifier.height(36.dp).weight(nextButtonWeight),
                            ) {
                                Icon(MetrolistIcons.Rounded.SkipNext, "Next", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                        ) {
                            IconButton(
                                onClick = { PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = if (PlayerState.shuffleEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            FilledTonalButton(
                                onClick = { PlayerState.skipPrevious() },
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = backInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.surfaceContainerHighest,
                                        contentColor = colorScheme.onSurface,
                                    ),
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                modifier = Modifier.height(36.dp).weight(backButtonWeight),
                            ) {
                                Icon(MetrolistIcons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(18.dp))
                            }

                            Spacer(Modifier.width(4.dp))

                            FilledTonalButton(
                                onClick = { PlayerState.togglePlay() },
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = playPauseInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary,
                                    ),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                modifier = Modifier.height(36.dp).weight(playPauseWeight),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                        null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isPlaying) "Pause" else "Play",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Spacer(Modifier.width(4.dp))

                            FilledTonalButton(
                                onClick = { PlayerState.skipNext() },
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = nextInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.surfaceContainerHighest,
                                        contentColor = colorScheme.onSurface,
                                    ),
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                modifier = Modifier.height(36.dp).weight(nextButtonWeight),
                            ) {
                                Icon(MetrolistIcons.Rounded.SkipNext, "Next", modifier = Modifier.size(18.dp))
                            }

                            Spacer(Modifier.width(4.dp))

                            IconButton(
                                onClick = { PlayerState.cycleRepeatMode() },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    if (PlayerState.repeatMode ==
                                        RepeatMode.ONE
                                    ) {
                                        MetrolistIcons.Outlined.RepeatOne
                                    } else {
                                        MetrolistIcons.Outlined.Repeat
                                    },
                                    contentDescription = "Repeat",
                                    tint =
                                        if (PlayerState.repeatMode !=
                                            RepeatMode.OFF
                                        ) {
                                            colorScheme.primary
                                        } else {
                                            colorScheme.onSurfaceVariant
                                        },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = colorScheme.primaryContainer.copy(alpha = 0.9f),
                                ),
                            modifier = Modifier.weight(1.5f),
                        ) {
                            Column {
                                Row(
                                    modifier =
                                        Modifier.padding(
                                            start = 8.dp,
                                            end = 8.dp,
                                            top = 8.dp,
                                            bottom = 4.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                                        AsyncImage(
                                            url = currentTrack.thumbnail ?: "",
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            currentTrack.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = colorScheme.onPrimaryContainer,
                                            modifier = Modifier.basicMarquee(),
                                        )
                                        Text(
                                            currentTrack.artists.joinToString { it.name },
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.basicMarquee(),
                                        )
                                    }
                                }
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .background(colorScheme.onPrimaryContainer.copy(alpha = 0.2f)),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(progress)
                                                .background(colorScheme.onPrimaryContainer),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(4.dp))

                        val isLyricsOpen = UiState.showLyricsDrawer
                        IconButton(
                            onClick = {
                                UiState.showLyricsDrawer = !UiState.showLyricsDrawer
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.FormatAlignCenter,
                                contentDescription = "Lyrics",
                                tint = if (isLyricsOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        val isQueueOpen = UiState.showPersistentPlayerDrawer
                        IconButton(
                            onClick = {
                                UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                contentDescription = "Queue",
                                tint = if (isQueueOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        IconButton(
                            onClick = PlayerState::toggleFullscreen,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                if (UiState.isPlayerFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                                contentDescription = if (UiState.isPlayerFullscreen) "Exit fullscreen" else "Fullscreen",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(2f))
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isMacOS) {
                    navItems()
                }
            }
        }
    }

    if (isMacOS && Settings.shared.enableSystemWindowFrame) {
        // Traffic lights are hidden in macOS native fullscreen — use no offset there.
        val isWindowFullscreen = (window as? androidx.compose.ui.awt.ComposeWindow)?.placement == androidx.compose.ui.window.WindowPlacement.Fullscreen
        val trafficLightOffset = if (isWindowFullscreen) 0.dp else 78.dp
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp).background(colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (trafficLightOffset > 0.dp) Spacer(Modifier.width(trafficLightOffset))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                titlebarContent2()
            }
        }
    } else if (useWaylandDrag2) {
        WindowRestore.WindowDragHandle(
            window = window,
            isMaximized = UiState.isMaximized,
            onRestoreFromMaximized = onMaximized,
            content = titlebarContent2,
        )
    } else {
        WindowDraggableArea(content = titlebarContent2)
    }
}

@Composable
fun NavigationButtons(colorScheme: ColorScheme) {
    IconButton(
        onClick = {
            NavigationState.goBack()?.let { entry ->
                PlayerState.exitFullscreen()
                UiState.showSignIn = false
                UiState.showSettings = false
                UiState.showIntegrations = false
                entry.browseId?.let { browseId ->
                    BrowseState.fetchBrowseData(browseId, entry.browseParams, entry.browseTitle, addToHistory = false)
                } ?: BrowseState.clear()
                PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
                ArtistState.selectedArtistId = entry.artistId
                PlaylistAlbumState.selectedPlaylistId = entry.playlistId
                PlaylistAlbumState.selectedAlbumId = entry.albumId
                entry.podcastId?.let { PodcastState.fetch(it, addToHistory = false) } ?: PodcastState.clear()
            }
        },
        enabled = NavigationState.canGoBack,
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "Go back",
            tint =
                if (NavigationState.canGoBack) {
                    colorScheme.onSurfaceVariant
                } else {
                    colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                },
            modifier = Modifier.size(20.dp),
        )
    }
    IconButton(
        onClick = {
            NavigationState.goForward()?.let { entry ->
                PlayerState.exitFullscreen()
                UiState.showSignIn = false
                UiState.showSettings = false
                UiState.showIntegrations = false
                entry.browseId?.let { browseId ->
                    BrowseState.fetchBrowseData(browseId, entry.browseParams, entry.browseTitle, addToHistory = false)
                } ?: BrowseState.clear()
                PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
                ArtistState.selectedArtistId = entry.artistId
                PlaylistAlbumState.selectedPlaylistId = entry.playlistId
                PlaylistAlbumState.selectedAlbumId = entry.albumId
                entry.podcastId?.let { PodcastState.fetch(it, addToHistory = false) } ?: PodcastState.clear()
            }
        },
        enabled = NavigationState.canGoForward,
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Go forward",
            tint =
                if (NavigationState.canGoForward) {
                    colorScheme.onSurfaceVariant
                } else {
                    colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                },
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun rememberIsWindowFullscreen(window: java.awt.Window): Boolean {
    val composeWindow = window as? androidx.compose.ui.awt.ComposeWindow
    var isFullscreen by remember(window) {
        mutableStateOf(composeWindow?.placement == androidx.compose.ui.window.WindowPlacement.Fullscreen)
    }

    androidx.compose.runtime.DisposableEffect(window, composeWindow?.placement) {
        fun updateFullscreenState() {
            val placementFullscreen = composeWindow?.placement == androidx.compose.ui.window.WindowPlacement.Fullscreen
            val isNativeSpaceFullscreen =
                try {
                    val ge = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    val device = window.graphicsConfiguration?.device ?: ge.defaultScreenDevice
                    val bounds = device.defaultConfiguration.bounds
                    window.x == bounds.x &&
                        window.y == bounds.y &&
                        window.width >= bounds.width - 20 &&
                        window.height >= bounds.height - 60
                } catch (_: Exception) {
                    false
                }
            val awtFullscreen = window.graphicsConfiguration?.device?.fullScreenWindow === window
            val currentFullscreen =
                placementFullscreen ||
                    awtFullscreen ||
                    isNativeSpaceFullscreen ||
                    MacWindowUtils.isNativeFullscreen(window)
            if (isFullscreen != currentFullscreen) {
                isFullscreen = currentFullscreen
            }
        }

        updateFullscreenState()

        val componentListener =
            object : java.awt.event.ComponentAdapter() {
                override fun componentResized(e: java.awt.event.ComponentEvent?) = updateFullscreenState()

                override fun componentMoved(e: java.awt.event.ComponentEvent?) = updateFullscreenState()
            }
        val windowStateListener =
            java.awt.event.WindowStateListener {
                updateFullscreenState()
            }

        window.addComponentListener(componentListener)
        window.addWindowStateListener(windowStateListener)

        onDispose {
            window.removeComponentListener(componentListener)
            window.removeWindowStateListener(windowStateListener)
        }
    }

    return isFullscreen
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun M3ExpressiveSearchBar(
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    searchWidth: Dp = 420.dp,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableIntStateOf(-1) }
    val dropdownScrollState = rememberScrollState()

    DisposableEffect(Unit) {
        UiState.isInlineSearchAvailable = true
        onDispose { UiState.isInlineSearchAvailable = false }
    }

    LaunchedEffect(UiState.focusInlineSearchTrigger) {
        if (UiState.focusInlineSearchTrigger > 0) {
            if (isSearchFocused) {
                isSearchFocused = false
                focusManager.clearFocus()
            } else {
                focusRequester.requestFocus()
            }
        }
    }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            val targetPx = (selectedIndex * 40).coerceAtMost(dropdownScrollState.maxValue)
            dropdownScrollState.animateScrollTo(targetPx)
        } else {
            dropdownScrollState.animateScrollTo(0)
        }
    }

    LaunchedEffect(searchText) {
        selectedIndex = -1
        SearchState.onQueryChange(searchText)
        if (searchText.isNotBlank()) {
            kotlinx.coroutines.delay(300L)
            SearchState.search(searchText)
        } else {
            SearchState.reset()
        }
    }

    LaunchedEffect(isSearchFocused) {
        if (!isSearchFocused) {
            selectedIndex = -1
            if (!UiState.showFloatingSearch) {
                focusManager.clearFocus()
            }
        }
    }

    val animatedWidth by animateDpAsState(
        targetValue = if (isSearchFocused) searchWidth + 36.dp else searchWidth,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 350f),
    )
    val containerColor by animateColorAsState(
        targetValue = if (isSearchFocused) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
    )
    val borderColor by animateColorAsState(
        targetValue =
            if (isSearchFocused) {
                colorScheme.outlineVariant.copy(
                    alpha = 0.5f,
                )
            } else {
                colorScheme.outlineVariant.copy(alpha = 0.25f)
            },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
    )

    val shortcutBadgeText = if (OsUtil.isMac) "⌘K" else "Ctrl+K"

    Box(
        modifier =
            modifier
                .widthIn(max = animatedWidth)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            // Swallow double-tap on search bar to prevent titlebar maximize
                        },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = searchText,
            onValueChange = onSearchChange,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
            modifier =
                Modifier
                    .focusRequester(focusRequester)
                    .fillMaxWidth()
                    .height(36.dp)
                    .semantics { contentDescription = "Search music" }
                    .background(containerColor, CircleShape)
                    .border(BorderStroke(1.dp, borderColor), CircleShape)
                    .onFocusChanged {
                        if (Settings.shared.floatingSearch && it.isFocused) {
                            if (!UiState.showFloatingSearch) {
                                UiState.showFloatingSearch = true
                            }
                        } else {
                            isSearchFocused = it.isFocused
                            onSearchFocusChange(it.isFocused)
                            UiState.isSearchFocused = it.isFocused
                        }
                    }.onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            val history = SearchState.searchHistory
                            when (event.key) {
                                Key.DirectionDown -> {
                                    if (isSearchFocused && history.isNotEmpty()) {
                                        selectedIndex = (selectedIndex + 1).coerceAtMost(history.size - 1)
                                        true
                                    } else {
                                        false
                                    }
                                }

                                Key.DirectionUp -> {
                                    if (isSearchFocused && history.isNotEmpty()) {
                                        selectedIndex = (selectedIndex - 1).coerceAtLeast(-1)
                                        true
                                    } else {
                                        false
                                    }
                                }

                                Key.Enter -> {
                                    if (isSearchFocused) {
                                        PlayerState.exitFullscreen()
                                        val targetQuery = if (selectedIndex in history.indices) history[selectedIndex] else searchText
                                        if (targetQuery.isNotBlank()) {
                                            SearchState.addSearchQuery(targetQuery)
                                            if (SearchState.search(targetQuery)) onSearchChange("")
                                        }
                                        isSearchFocused = false
                                        focusManager.clearFocus()
                                        true
                                    } else {
                                        false
                                    }
                                }

                                Key.Escape -> {
                                    if (isSearchFocused) {
                                        isSearchFocused = false
                                        focusManager.clearFocus()
                                        true
                                    } else {
                                        false
                                    }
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
            keyboardActions =
                KeyboardActions(onSearch = {
                    PlayerState.exitFullscreen()
                    SearchState.addSearchQuery(searchText)
                    if (SearchState.search(searchText)) onSearchChange("")
                    focusManager.clearFocus()
                }),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        MetrolistIcons.Default.Search,
                        contentDescription = "Search",
                        modifier = Modifier.size(18.dp),
                        tint = if (isSearchFocused) colorScheme.primary else colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchText.isEmpty()) {
                            Text(
                                "Search music...",
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        innerTextField()
                    }
                    if (searchText.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onSearchChange("")
                                SearchState.reset()
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(16.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            modifier = Modifier.padding(start = 6.dp),
                        ) {
                            Text(
                                text = shortcutBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp),
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            },
        )

        DropdownMenu(
            expanded = isSearchFocused && SearchState.searchHistory.isNotEmpty(),
            onDismissRequest = {
                isSearchFocused = false
                focusManager.clearFocus()
            },
            offset = DpOffset(0.dp, 4.dp),
            properties =
                androidx.compose.ui.window
                    .PopupProperties(focusable = false),
            modifier = Modifier.width(animatedWidth).background(colorScheme.surfaceContainerHigh),
        ) {
            Box(
                modifier =
                    Modifier
                        .heightIn(max = 200.dp)
                        .verticalScroll(dropdownScrollState),
            ) {
                Column {
                    SearchState.searchHistory.forEachIndexed { index, query ->
                        val isSelected = index == selectedIndex
                        val bg = if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent
                        val contentColor = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface
                        val iconColor = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant

                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .clickable {
                                        PlayerState.exitFullscreen()
                                        onSearchChange(query)
                                        SearchState.addSearchQuery(query)
                                        if (SearchState.search(query)) onSearchChange("")
                                        isSearchFocused = false
                                    }.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.History,
                                    null,
                                    modifier = Modifier.size(18.dp),
                                    tint = iconColor,
                                )
                                Text(
                                    query,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            IconButton(
                                onClick = {
                                    SearchState.removeSearchQuery(query)
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.Close,
                                    "Remove $query from search history",
                                    modifier = Modifier.size(16.dp),
                                    tint = iconColor.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveMeatballsButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    colorScheme: ColorScheme,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isHovered by remember { mutableStateOf(false) }

    val buttonBgColor by animateColorAsState(
        targetValue =
            when {
                isSelected -> colorScheme.surfaceContainerHighest
                isHovered -> colorScheme.surfaceContainerHigh
                else -> Color.Transparent
            },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
    )
    val iconTint by animateColorAsState(
        targetValue =
            when {
                isSelected -> colorScheme.primary
                isHovered -> colorScheme.onSurface
                else -> colorScheme.onSurfaceVariant
            },
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
    )

    Box(
        modifier =
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(buttonBgColor)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ).onPointerEvent(PointerEventType.Enter) { isHovered = true }
                .onPointerEvent(PointerEventType.Exit) { isHovered = false },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Filled.MoreHoriz,
            contentDescription = "Menu",
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveDownloadIndicatorPill(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val states = LibraryState.downloadStates
    val progresses = LibraryState.downloadProgress
    val activeDownloads =
        remember(states) {
            states.filter { it.value == DownloadState.DOWNLOADING || it.value == DownloadState.QUEUED }
        }

    val isVisible = activeDownloads.isNotEmpty()

    val totalInQueue = activeDownloads.size
    val downloadingItems = activeDownloads.filter { it.value == DownloadState.DOWNLOADING }
    val currentSongProgress =
        if (downloadingItems.isNotEmpty()) {
            downloadingItems.keys
                .map { progresses[it] ?: 0f }
                .average()
                .toFloat()
        } else {
            0f
        }

    val sessionCompleted = LibraryState.sessionCompletedCount
    val sessionTotalRaw = LibraryState.sessionTotalCount
    val sessionTotal = sessionTotalRaw.coerceAtLeast(sessionCompleted + totalInQueue).coerceAtLeast(1)
    val completedCount = sessionCompleted.coerceAtLeast(sessionTotal - totalInQueue)

    val overallFraction = ((completedCount.toFloat() + currentSongProgress.coerceIn(0f, 1f)) / sessionTotal.toFloat()).coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = overallFraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
    )

    var showMenu by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = isVisible,
        enter =
            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                expandHorizontally(
                    expandFrom = Alignment.End,
                    animationSpec =
                        spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                ) +
                scaleIn(
                    initialScale = 0.8f,
                    animationSpec =
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                ),
        exit =
            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                shrinkHorizontally(
                    shrinkTowards = Alignment.End,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ) +
                scaleOut(
                    targetScale = 0.8f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ),
    ) {
        Box(modifier = modifier) {
            Surface(
                onClick = { showMenu = !showMenu },
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.85f),
                tonalElevation = 2.dp,
                modifier = Modifier.height(32.dp).padding(horizontal = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Download,
                        contentDescription = "Downloading",
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp),
                    )
                    Box(
                        modifier =
                            Modifier
                                .width(48.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colorScheme.onPrimaryContainer.copy(alpha = 0.2f)),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedProgress)
                                    .clip(CircleShape)
                                    .background(colorScheme.primary),
                        )
                    }
                    Text(
                        text = "$completedCount/$sessionTotal",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                modifier =
                    Modifier
                        .width(300.dp)
                        .heightIn(max = 320.dp)
                        .background(colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
                        .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Downloading ($totalInQueue)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface,
                        )
                        IconButton(
                            onClick = { showMenu = false },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = "Close",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        activeDownloads.entries.forEach { entry ->
                            val songId = entry.key
                            val state = entry.value
                            val songTitle = LibraryState.downloadTitles[songId] ?: songId
                            val progress = progresses[songId] ?: 0f
                            val animatedItemProgress by animateFloatAsState(
                                targetValue = progress,
                                animationSpec = spring(stiffness = Spring.StiffnessLow),
                            )
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colorScheme.surfaceContainer)
                                        .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        songTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        if (state == DownloadState.QUEUED) "Queued" else "${(animatedItemProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = colorScheme.primary,
                                    )
                                }
                                if (state == DownloadState.DOWNLOADING) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(colorScheme.primary.copy(alpha = 0.2f)),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(animatedItemProgress)
                                                    .clip(CircleShape)
                                                    .background(colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            DownloadManager.stopActiveDownloads()
                            showMenu = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.errorContainer.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = null,
                                tint = colorScheme.onErrorContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Stop Downloading",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}
