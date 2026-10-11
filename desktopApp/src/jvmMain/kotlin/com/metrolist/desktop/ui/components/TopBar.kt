/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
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
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.desktop.state.content.ArtistState
import com.metrolist.desktop.state.content.BrowseState
import com.metrolist.desktop.state.content.LibraryState
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.desktop.state.content.PodcastState
import com.metrolist.desktop.state.content.SearchState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.storage.DownloadManager
import com.metrolist.desktop.storage.DownloadState
import com.metrolist.desktop.ui.layouts.AccountMenu
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.desktop.utils.WindowRestore
import com.metrolist.desktop.window.jna.structure.isWindows10OrLater
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cd_account_menu
import com.metrolist.shared.generated.resources.cd_devtools
import com.metrolist.shared.generated.resources.clear_search
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.done_editing
import com.metrolist.shared.generated.resources.downloading
import com.metrolist.shared.generated.resources.downloading_count
import com.metrolist.shared.generated.resources.edit_sidebar
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.go_back
import com.metrolist.shared.generated.resources.go_forward
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.queued
import com.metrolist.shared.generated.resources.refresh
import com.metrolist.shared.generated.resources.remove_from_search_history
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_music
import com.metrolist.shared.generated.resources.search_placeholder
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.stop_downloading
import com.metrolist.shared.generated.resources.toggle_sidebar
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.NavigationId
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.PlayerControlAction
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.theme.uiEnhanced
import com.metrolist.shared.utils.OsUtil
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

val LocalCaptionBarInsets = staticCompositionLocalOf { WindowInsets(0) }

@Composable
fun WindowScope.CustomTitleBar(
    title: String,
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onMaximize: () -> Unit,
    requestBackgroundFocus: () -> Unit,
    selectedNavIndex: Int = 0,
    onNavSelect: (Int) -> Unit = {},
    hideSearch: Boolean = false,
    onRefresh: (() -> Unit)? = null,
) {
    var showAccountPanel by remember { mutableStateOf(false) }

    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val isWindowTight = adaptiveInfo.windowSizeClass.minWidthDp < 960
    val searchWidth =
        when {
            isWindowTight -> 280.dp
            else -> 420.dp
        }

    val useWaylandDrag =
        remember {
            OsUtil.isLinux && WaylandScale.isWayland() && !Settings.shared.enableSystemWindowFrame
        }
    val isMacOS = OsUtil.isMac

    val navItems: @Composable () -> Unit = {
        ConnectedTopBarNavButtons(
            onRefresh = onRefresh,
        )
    }
    val navigateToNavItem: (String) -> Unit = { navId ->
        LibraryState.sidebarNavItems
            .filter { it.visible }
            .indexOfFirst { it.id == navId }
            .takeIf { it >= 0 }
            ?.let(onNavSelect)
    }

    val titlebarContent: @Composable () -> Unit = {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(colorScheme.surfaceContainer)
                    .windowInsetsPadding(LocalCaptionBarInsets.current.only(WindowInsetsSides.Right))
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
                }
                AccountMenuButton(
                    showAccountMenu = showAccountPanel,
                    onToggleAccountMenu = { showAccountPanel = !showAccountPanel },
                    onDismissAccountMenu = { showAccountPanel = false },
                    colorScheme = colorScheme,
                    onNavigateToStatistics = { navigateToNavItem(NavigationId.STATISTICS) },
                )
                navItems()
                DevtoolsButton(colorScheme)
            }

            // Search Area (Center) — Box always holds weight(2f); only alpha animates to prevent layout shift
            val searchAlpha by animateFloatAsState(
                targetValue = if (!hideSearch) 1f else 0f,
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "searchAlpha",
            )
            Box(
                modifier = Modifier.weight(2f).graphicsLayer(alpha = searchAlpha),
                contentAlignment = Alignment.Center,
            ) {
                if (!hideSearch || searchAlpha > 0f) {
                    M3ExpressiveSearchBar(
                        searchText = searchText,
                        onSearchChange = onSearchChange,
                        onSearchFocusChange = onSearchFocusChange,
                        requestBackgroundFocus = requestBackgroundFocus,
                        colorScheme = colorScheme,
                        searchWidth = searchWidth,
                    )
                }
            }

            // End Content
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                ExpressiveDownloadIndicatorPill(colorScheme)
            }
        }
    }

    if (isMacOS && !Settings.shared.enableSystemWindowFrame) {
        // In native macOS fullscreen the traffic lights are hidden by the OS, so no offset is needed there.
        val trafficLightOffset =
            if (UiState.isNativeFullscreen) {
                0.dp
            } else {
                78.dp
            }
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
    } else if (OsUtil.isLinux && !Settings.shared.enableSystemWindowFrame) {
        WindowDraggableArea(content = titlebarContent)
    } else {
        titlebarContent()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WindowScope.TopBarWithPlayer(
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    showSearchInTopBar: Boolean = true,
    onNavSelect: (Int) -> Unit = {},
    onRefresh: (() -> Unit)? = null,
) {
    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    val position by PlayerState.playbackPosition.collectAsState()
    val duration by PlayerState.playbackDuration.collectAsState()
    val deviceConnectState by DesktopDeviceConnect.manager.remote.state
        .collectAsState()
    val progress =
        if (duration > 0) {
            position.toFloat() / duration.toFloat()
        } else {
            0f
        }
    val swapControls = PlayerState.swapPlayerControls
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val isMacOS = OsUtil.isMac
    var showAccountPanel by remember { mutableStateOf(false) }
    val navItems: @Composable () -> Unit = {
        ConnectedTopBarNavButtons(
            onRefresh = onRefresh,
        )
    }
    val navigateToNavItem: (String) -> Unit = { navId ->
        LibraryState.sidebarNavItems
            .filter { it.visible }
            .indexOfFirst { it.id == navId }
            .takeIf { it >= 0 }
            ?.let(onNavSelect)
    }

    val backInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }
    val playPauseInteractionSource = remember { MutableInteractionSource() }

    val isBackPressed by backInteractionSource.collectIsPressedAsState()
    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

    val adaptiveInfo =
        currentWindowAdaptiveInfoV2()
    val isWindowTight = adaptiveInfo.windowSizeClass.minWidthDp < 960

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
    val useWaylandDrag2 =
        remember {
            OsUtil.isLinux && WaylandScale.isWayland() && !Settings.shared.enableSystemWindowFrame
        }
    val titlebarContent2: @Composable () -> Unit = {
        val bgColor = colorScheme.surfaceContainer
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(bgColor)
                    .windowInsetsPadding(LocalCaptionBarInsets.current.only(WindowInsetsSides.Right))
                    .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccountMenuButton(
                    showAccountMenu = showAccountPanel,
                    onToggleAccountMenu = { showAccountPanel = !showAccountPanel },
                    onDismissAccountMenu = { showAccountPanel = false },
                    colorScheme = colorScheme,
                    onNavigateToStatistics = { navigateToNavItem(NavigationId.STATISTICS) },
                )
                navItems()
                DevtoolsButton(colorScheme)
            }

            if (currentTrack != null) {
                Row(
                    modifier = Modifier.weight(2f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val controlsRow: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (!isWindowTight) {
                                IconButton(
                                    onClick = { PlayerState.toggleShuffle() },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.Shuffle,
                                        contentDescription = stringResource(Res.string.shuffle),
                                        tint = if (PlayerState.shuffleEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                Spacer(Modifier.width(4.dp))
                            }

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
                                Icon(
                                    MetrolistIcons.Rounded.SkipPrevious,
                                    stringResource(Res.string.previous),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            FilledTonalButton(
                                onClick = { PlayerState.togglePlay() },
                                enabled = !PlayerState.isPlaybackLoading,
                                shape = RoundedCornerShape(18.dp),
                                interactionSource = playPauseInteractionSource,
                                colors =
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary,
                                    ),
                                contentPadding = PaddingValues(horizontal = if (isWindowTight) 8.dp else 16.dp),
                                modifier = Modifier.height(36.dp).weight(playPauseWeight),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val loadingText = stringResource(Res.string.loading)
                                    if (PlayerState.isPlaybackLoading) {
                                        LoadingIndicator(
                                            modifier =
                                                Modifier.size(18.dp).semantics {
                                                    if (isWindowTight) contentDescription = loadingText
                                                },
                                            color = LocalContentColor.current,
                                        )
                                    } else {
                                        Icon(
                                            if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                            null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (!isWindowTight) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (PlayerState.isPlaybackLoading) {
                                                loadingText
                                            } else if (isPlaying) {
                                                stringResource(Res.string.pause)
                                            } else {
                                                stringResource(Res.string.play)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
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
                                Icon(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next), modifier = Modifier.size(18.dp))
                            }

                            if (!isWindowTight) {
                                Spacer(Modifier.width(4.dp))

                                IconButton(
                                    onClick = { PlayerState.cycleRepeatMode() },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        if (PlayerState.repeatMode == RepeatMode.ONE) {
                                            MetrolistIcons.Outlined.RepeatOne
                                        } else {
                                            MetrolistIcons.Outlined.Repeat
                                        },
                                        contentDescription = stringResource(Res.string.repeat),
                                        tint =
                                            if (PlayerState.repeatMode != RepeatMode.OFF) {
                                                colorScheme.primary
                                            } else {
                                                colorScheme.onSurfaceVariant
                                            },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    val songCard: @Composable () -> Unit = {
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
                                    Box(
                                        modifier =
                                            Modifier
                                                .songThumbSize(
                                                    currentTrack,
                                                    32.dp,
                                                ).clip(RoundedCornerShape(uiEnhanced(4.dp, 8.dp))),
                                    ) {
                                        AsyncImage(
                                            url = PlayerState.currentArtworkUrl ?: "",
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
                                            currentTrack.artists.joinToString { it.displayName },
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
                    }

                    val actionButtons: @Composable () -> Unit = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val isLyricsOpen = UiState.showLyricsDrawer
                            IconButton(
                                onClick = {
                                    LyricsState.toggleLyricsDrawer()
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.FormatAlignCenter,
                                    contentDescription = stringResource(Res.string.lyrics),
                                    tint = if (isLyricsOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            val isQueueOpen = UiState.showPersistentPlayerDrawer
                            IconButton(
                                onClick = UiState::togglePersistentPlayerDrawer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                    contentDescription = stringResource(Res.string.queue),
                                    tint = if (isQueueOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            val isDeviceConnectActive =
                                UiState.showDeviceConnectPanel || deviceConnectState.sessionId != null
                            IconButton(
                                onClick = UiState::toggleDeviceConnectPanel,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector =
                                        if (isDeviceConnectActive) {
                                            MetrolistIcons.Filled.Devices
                                        } else {
                                            MetrolistIcons.Outlined.Devices
                                        },
                                    contentDescription = stringResource(Res.string.device_connect_title),
                                    tint =
                                        if (isDeviceConnectActive) {
                                            colorScheme.primary
                                        } else {
                                            colorScheme.onSurfaceVariant
                                        },
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            IconButton(
                                onClick = toggleWindowFullscreen,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector =
                                        if (UiState.isPlayerExpanded) {
                                            MetrolistIcons.Outlined.FullscreenExit
                                        } else {
                                            MetrolistIcons.Outlined.Fullscreen
                                        },
                                    contentDescription =
                                        if (UiState.isPlayerExpanded) {
                                            stringResource(
                                                Res.string.exit_fullscreen,
                                            )
                                        } else {
                                            stringResource(Res.string.fullscreen)
                                        },
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (swapControls) {
                        songCard()
                        if (!isListenTogetherGuest) {
                            controlsRow()
                        }
                        actionButtons()
                    } else {
                        if (!isListenTogetherGuest) {
                            controlsRow()
                        }
                        songCard()
                        Spacer(Modifier.width(4.dp))
                        actionButtons()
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
                ExpressiveDownloadIndicatorPill(colorScheme)
            }
        }
    }

    if (isMacOS && !Settings.shared.enableSystemWindowFrame) {
        // Traffic lights are hidden in macOS native fullscreen — use no offset there.
        val trafficLightOffset =
            if (UiState.isNativeFullscreen) {
                0.dp
            } else {
                78.dp
            }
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
    } else if (OsUtil.isWindows) {
        // The native frame owns blank-caption dragging and double-click maximize.
        // Keeping Compose's draggable area out of this branch leaves child controls as HTCLIENT.
        titlebarContent2()
    } else {
        WindowDraggableArea(content = titlebarContent2)
    }
}

@Composable
fun ConnectedTopBarNavButtons(onRefresh: (() -> Unit)? = null) {
    val iconSize = 20.dp
    val navigator = LocalNavigator.current

    val navActions =
        listOfNotNull(
            PlayerControlAction(
                MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft,
                stringResource(Res.string.go_back),
                { navigator.goBack() },
                enabled = navigator.canGoBack,
            ),
            PlayerControlAction(
                MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                stringResource(Res.string.go_forward),
                { navigator.goForward() },
                enabled = navigator.canGoForward,
            ),
            onRefresh?.let {
                PlayerControlAction(MetrolistIcons.Outlined.Refresh, stringResource(Res.string.refresh), it)
            },
        )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        navActions.forEach { action ->
            IconButton(
                onClick = { action.onClick() },
                enabled = action.enabled,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    action.icon,
                    contentDescription = action.contentDescription,
                    modifier = Modifier.size(iconSize),
                    tint =
                        if (action.enabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                                .copy(
                                    alpha = 0.38f,
                                )
                        },
                )
            }
        }
    }
}

@Composable
private fun DevtoolsButton(colorScheme: ColorScheme) {
    if (!Settings.shared.devtoolsUnlocked) return

    IconButton(
        onClick = {
            UiState.showThemeSettings = false
            UiState.openDevtoolsSettingsRequested = true
            UiState.showSettings = true
        },
        modifier = Modifier.size(40.dp),
    ) {
        Icon(
            MetrolistIcons.Outlined.Adb,
            contentDescription = stringResource(Res.string.cd_devtools),
            modifier = Modifier.size(20.dp),
            tint = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AccountMenuButton(
    showAccountMenu: Boolean,
    onToggleAccountMenu: () -> Unit,
    onDismissAccountMenu: () -> Unit,
    colorScheme: ColorScheme,
    onNavigateToStatistics: () -> Unit,
) {
    Box {
        IconButton(
            onClick = onToggleAccountMenu,
            modifier = Modifier.size(40.dp),
        ) {
            val profilePicUrl = AuthState.profilePicUrl
            if (AuthState.isSignedIn && !profilePicUrl.isNullOrBlank()) {
                AsyncImage(
                    url = profilePicUrl,
                    modifier = Modifier.size(28.dp).clip(CircleShape),
                )
            } else {
                Icon(
                    MetrolistIcons.Outlined.AccountCircle,
                    contentDescription = stringResource(Res.string.cd_account_menu),
                    modifier = Modifier.size(24.dp),
                    tint = if (showAccountMenu) colorScheme.primary else colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showAccountMenu) {
            AccountMenu(
                onDismiss = onDismissAccountMenu,
                onNavigateToStatistics = onNavigateToStatistics,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun M3ExpressiveSearchBar(
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
    requestBackgroundFocus: () -> Unit,
    modifier: Modifier = Modifier,
    searchWidth: Dp = 420.dp,
) {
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
                requestBackgroundFocus()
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
            kotlinx.coroutines.delay(300L.milliseconds)
            SearchState.previewSearch(searchText)
        } else {
            SearchState.reset()
        }
    }

    LaunchedEffect(isSearchFocused) {
        if (isSearchFocused) {
            if (searchText.isEmpty()) SearchState.refreshSearchHistory()
        } else {
            selectedIndex = -1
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

    val shortcutBadgeText =
        if (OsUtil.isMac) {
            "⌘K"
        } else {
            "Ctrl+K"
        }

    val searchMusicDesc = stringResource(Res.string.search_music)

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
                    .semantics { contentDescription = searchMusicDesc }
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
                                        PlayerState.exitExpanded()
                                        val targetQuery =
                                            if (selectedIndex in history.indices) {
                                                history[selectedIndex]
                                            } else {
                                                searchText
                                            }
                                        if (targetQuery.isNotBlank()) {
                                            if (SearchState.search(targetQuery)) onSearchChange("")
                                        }
                                        isSearchFocused = false
                                        requestBackgroundFocus()
                                        true
                                    } else {
                                        false
                                    }
                                }

                                Key.Escape -> {
                                    if (isSearchFocused) {
                                        isSearchFocused = false
                                        requestBackgroundFocus()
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
                    PlayerState.exitExpanded()
                    if (SearchState.search(searchText)) onSearchChange("")
                    requestBackgroundFocus()
                }),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        MetrolistIcons.Default.Search,
                        contentDescription = stringResource(Res.string.search),
                        modifier = Modifier.size(18.dp),
                        tint = if (isSearchFocused) colorScheme.primary else colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchText.isEmpty()) {
                            Text(
                                stringResource(Res.string.search_placeholder),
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
                                contentDescription = stringResource(Res.string.clear_search),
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
            expanded = isSearchFocused && SearchState.searchHistory.isNotEmpty() && searchText.isEmpty(),
            onDismissRequest = {
                isSearchFocused = false
                requestBackgroundFocus()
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
                        val bg =
                            if (isSelected) {
                                colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                Color.Transparent
                            }
                        val contentColor =
                            if (isSelected) {
                                colorScheme.onPrimaryContainer
                            } else {
                                colorScheme.onSurface
                            }
                        val iconColor =
                            if (isSelected) {
                                colorScheme.onPrimaryContainer
                            } else {
                                colorScheme.onSurfaceVariant
                            }

                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .clickable {
                                        PlayerState.exitExpanded()
                                        onSearchChange(query)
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
                                    stringResource(Res.string.remove_from_search_history, query),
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
                        contentDescription = stringResource(Res.string.downloading),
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
                            stringResource(Res.string.downloading_count, totalInQueue),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface,
                        )
                        IconButton(
                            onClick = { showMenu = false },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = stringResource(Res.string.close),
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
                                        if (state ==
                                            DownloadState.QUEUED
                                        ) {
                                            stringResource(Res.string.queued)
                                        } else {
                                            "${(animatedItemProgress * 100).toInt()}%"
                                        },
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
                                stringResource(Res.string.stop_downloading),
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
