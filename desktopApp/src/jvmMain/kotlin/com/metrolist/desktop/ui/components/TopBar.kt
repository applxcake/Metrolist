/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.components
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.WindowScope
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.layouts.AccountMenu
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.desktop.utils.WindowRestore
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
    onClose: () -> Unit,
    onMinimize: () -> Unit,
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
                    if (!Settings.shared.enableSystemWindowFrame) {
                        WindowControls(
                            onClose = onClose,
                            onMinimize = onMinimize,
                            onMaximize = onMaximize,
                            colorScheme = colorScheme,
                        )
                        Spacer(Modifier.width(12.dp))
                    }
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
                } else if (!Settings.shared.enableSystemWindowFrame) {
                    WindowControlButton(MetrolistIcons.Default.HorizontalRule, "Minimize window", onMinimize, colorScheme.onSurfaceVariant)
                    WindowControlButton(MetrolistIcons.Default.CropSquare, "Maximize window", onMaximize, colorScheme.onSurfaceVariant)
                    WindowControlButton(MetrolistIcons.Default.Close, "Close window", onClose, colorScheme.error, isClose = true)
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
        androidx.compose.runtime.DisposableEffect(window) {
            var lastClickTime = 0L
            val listener =
                object : java.awt.event.MouseAdapter() {
                    private fun handleDoubleClick(e: java.awt.event.MouseEvent) {
                        val now = System.currentTimeMillis()
                        val isTrafficLightZone = isMacOS && e.x <= 120
                        if (e.button == java.awt.event.MouseEvent.BUTTON1 && e.y in 0..48 && !isTrafficLightZone) {
                            if (e.clickCount >= 2 || (now - lastClickTime < 350)) {
                                onMaximize()
                                lastClickTime = 0L
                            } else {
                                lastClickTime = now
                            }
                        }
                    }

                    override fun mousePressed(e: java.awt.event.MouseEvent) {
                        if (e.clickCount >= 2) handleDoubleClick(e)
                    }

                    override fun mouseClicked(e: java.awt.event.MouseEvent) {
                        handleDoubleClick(e)
                    }
                }
            window.addMouseListener(listener)
            onDispose { window.removeMouseListener(listener) }
        }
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
            WindowDraggableArea(content = titlebarContent)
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
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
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
                    .background(bgColor)
                    .let { mod ->
                        if (!useWaylandDrag2 && !(isMacOS && Settings.shared.enableSystemWindowFrame)) {
                            mod.then(
                                WindowRestore.dragModifier(window, UiState.isMaximized, onMaximize),
                            )
                        } else {
                            mod
                        }
                    }.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isMacOS) {
                    if (!Settings.shared.enableSystemWindowFrame) {
                        WindowControls(
                            onClose = onClose,
                            onMinimize = onMinimize,
                            onMaximize = onMaximize,
                            colorScheme = colorScheme,
                        )
                    }
                    // When enableSystemWindowFrame the outer Row wrapper already insets
                    // by 110dp (or 0dp in fullscreen), so no extra spacer needed here.
                } else {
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
                            onClick = { PlayerState.isExpanded = !PlayerState.isExpanded },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                if (PlayerState.isExpanded) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                                contentDescription = if (PlayerState.isExpanded) "Exit fullscreen" else "Fullscreen",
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
                } else if (!Settings.shared.enableSystemWindowFrame) {
                    Spacer(Modifier.weight(1f))
                    WindowControlButton(
                        MetrolistIcons.Default.HorizontalRule,
                        "Minimize window",
                        onMinimize,
                        colorScheme.onSurfaceVariant,
                    )
                    WindowControlButton(
                        MetrolistIcons.Default.CropSquare,
                        "Maximize window",
                        onMaximize,
                        colorScheme.onSurfaceVariant,
                    )
                    WindowControlButton(MetrolistIcons.Default.Close, "Close window", onClose, colorScheme.error, isClose = true)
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
            onRestoreFromMaximized = onMaximize,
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
                PlayerState.isExpanded = false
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
                PlayerState.isExpanded = false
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
