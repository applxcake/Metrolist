package com.metrolist.android.ui.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.metrolist.android.LocalSharedTransitionScope
import com.metrolist.android.LocalSideMenuVisibilityScope
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.viewmodels.FriendsViewModel
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.ui.theme.MdSpacing
import com.metrolist.shared.viewmodels.FRIENDS_BACKGROUND_REFRESH_INTERVAL_MS
import com.metrolist.shared.viewmodels.FRIENDS_REFRESH_INTERVAL_MS
import com.metrolist.shared.viewmodels.FriendEntry
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SideMenu(
    progress: Float,
    isOpen: Boolean,
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val accountName = authManager.accountName
    val accountHandle = authManager.accountChannelHandle
    val accountImageUrl = authManager.accountThumbnail
    val isLoggedIn = authManager.isLoggedIn
    val palette = MaterialTheme.colorScheme
    val playerConnection = LocalPlayerConnection.current

    val friendsViewModel: FriendsViewModel = koinViewModel()
    val friendsState by friendsViewModel.uiState.collectAsState()
    // Re-assert the interval on every open/close AND foreground transition, so a
    // background/foreground cycle with the menu open keeps the fast refresh rate.
    LifecycleStartEffect(isOpen) {
        val interval =
            if (isOpen) {
                FRIENDS_REFRESH_INTERVAL_MS
            } else {
                FRIENDS_BACKGROUND_REFRESH_INTERVAL_MS
            }
        friendsViewModel.startPolling(interval)
        onStopOrDispose { }
    }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var horizontalSwipe by remember(isOpen) { mutableFloatStateOf(0f) }
    val swipeDismissThreshold = with(LocalDensity.current) { 72.dp.toPx() }
    val layoutDirection = LocalLayoutDirection.current
    val morphAvatar = isOpen
    val scrimColor = if (Settings.shared.pureBlack) Color.Black else palette.surfaceContainerLow
    val showWelcome = remember { !Settings.shared.sideMenuWelcomeSeen }
    val initialFocusRequester = remember { FocusRequester() }
    var selectedFriend by remember { mutableStateOf<FriendEntry?>(null) }
    var showListeningActivitySheet by remember { mutableStateOf(false) }

    RequestTvFocus(initialFocusRequester, isOpen, isLoggedIn)

    LaunchedEffect(Unit) {
        Settings.shared.sideMenuWelcomeSeen = true
    }

    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .background(scrimColor)
                .pointerInput(isOpen, swipeDismissThreshold) {
                    if (isOpen) {
                        detectHorizontalDragGestures(
                            onDragStart = { horizontalSwipe = 0f },
                            onDragCancel = { horizontalSwipe = 0f },
                            onDragEnd = {
                                if (horizontalSwipe >= swipeDismissThreshold) onClose()
                                horizontalSwipe = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                val outwardDrag = if (layoutDirection == LayoutDirection.Ltr) dragAmount else -dragAmount
                                horizontalSwipe = (horizontalSwipe + outwardDrag).coerceAtLeast(0f)
                                change.consume()
                            },
                        )
                    }
                }.verticalScroll(rememberScrollState())
                .focusGroup()
                .graphicsLayer { alpha = progress }
                .padding(top = 64.dp, bottom = 28.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val sharedScope = LocalSharedTransitionScope.current
                val menuVisibilityScope = LocalSideMenuVisibilityScope.current
                val avatarSharedModifier =
                    if (sharedScope != null && menuVisibilityScope != null && morphAvatar) {
                        with(sharedScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "profileAvatar"),
                                animatedVisibilityScope = menuVisibilityScope,
                                boundsTransform = { _, _ -> tween(durationMillis = 350) },
                            )
                        }
                    } else {
                        Modifier
                    }
                Box(modifier = Modifier.size(width = 104.dp, height = 88.dp)) {
                    Box(
                        modifier =
                            avatarSharedModifier
                                .align(Alignment.Center)
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(if (Settings.shared.pureBlack) Color.Black else palette.surfaceContainer)
                                .clickable {
                                    if (!isLoggedIn) {
                                        onClose()
                                        onNavigateToLogin()
                                    }
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoggedIn && accountImageUrl.isNotEmpty()) {
                            AsyncImage(
                                url = accountImageUrl,
                                contentDescription = accountName,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        } else {
                            Icon(
                                MetrolistIcons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = palette.onSurfaceVariant,
                                modifier = Modifier.size(48.dp),
                            )
                        }
                    }
                    if (isLoggedIn) {
                        FilledTonalIconButton(
                            onClick = {
                                onClose()
                                onNavigateToSwitchChannel()
                            },
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(40.dp)
                                    .tvFocusHighlight(CircleShape),
                        ) {
                            Icon(
                                MetrolistIcons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.switch_youtube_channel),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (isLoggedIn) {
                    IconButton(
                        onClick = { showLogoutDialog = true },
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .focusRequester(initialFocusRequester)
                                .tvFocusHighlight(CircleShape),
                    ) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Outlined.Logout,
                            contentDescription = stringResource(R.string.action_logout),
                            tint = palette.error,
                        )
                    }
                }
            }

            Spacer(Modifier.height(MdSpacing.sm))
            if (isLoggedIn) {
                Text(
                    text = accountName.ifBlank { stringResource(R.string.account) },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (accountHandle.isNotEmpty()) {
                    Spacer(Modifier.height(MdSpacing.xxs))
                    Text(
                        text = accountHandle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Text(
                    text = if (showWelcome) stringResource(R.string.side_menu_welcome) else stringResource(R.string.guest),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.onSurface,
                )
                Spacer(Modifier.height(MdSpacing.xxs))
                Text(
                    text = stringResource(R.string.side_menu_sign_in_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
                Spacer(Modifier.height(MdSpacing.sm))
                FilledTonalButton(
                    onClick = {
                        onClose()
                        onNavigateToLogin()
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(initialFocusRequester).tvFocusHighlight(RoundedCornerShape(14.dp)),
                    contentPadding = PaddingValues(vertical = MdSpacing.xs),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Outlined.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(MdSpacing.xs))
                    Text(
                        text = stringResource(R.string.login),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(MdSpacing.xs))
                TextButton(
                    onClick = {
                        onClose()
                        onNavigateToTokenLogin()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = MdSpacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.token_login_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
        }

        if (isLoggedIn) {
            Spacer(Modifier.height(MdSpacing.xs))
            SectionLabel(stringResource(R.string.account))
            SideMenuItem(
                icon = MetrolistIconsBrand.Token,
                iconTint = palette.onSurfaceVariant,
                label = stringResource(R.string.token_login_title),
                onClick = {
                    onClose()
                    onNavigateToTokenLogin()
                },
            )
            Spacer(Modifier.height(MdSpacing.xs))
            HorizontalDivider(
                color = palette.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = MdSpacing.md),
            )
            Spacer(Modifier.height(MdSpacing.xs))
        } else {
            Spacer(Modifier.height(MdSpacing.sm))
            HorizontalDivider(
                color = palette.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = MdSpacing.md),
            )
            Spacer(Modifier.height(MdSpacing.xs))
        }
        SectionLabel(stringResource(R.string.side_menu_section_app))
        SideMenuItem(
            icon = MetrolistIcons.Filled.History,
            iconTint = palette.onSurfaceVariant,
            label = stringResource(R.string.history),
            pinnableId = PinnableAppItem.HISTORY.id,
            onClick = {
                onClose()
                onNavigateToHistory()
            },
        )
        SideMenuItem(
            icon = MetrolistIcons.Filled.BarChart4Bars,
            iconTint = palette.onSurfaceVariant,
            label = stringResource(R.string.statistics),
            pinnableId = PinnableAppItem.STATISTICS.id,
            onClick = {
                onClose()
                onNavigateToStatistics()
            },
        )
        SideMenuItem(
            icon = MetrolistIcons.Outlined.Extension,
            iconTint = palette.onSurfaceVariant,
            label = stringResource(R.string.integrations),
            pinnableId = PinnableAppItem.INTEGRATIONS.id,
            onClick = {
                onClose()
                onNavigateToIntegrations()
            },
        )
        SideMenuItem(
            icon = MetrolistIcons.Outlined.Settings,
            iconTint = palette.onSurfaceVariant,
            label = stringResource(R.string.settings),
            pinnableId = PinnableAppItem.SETTINGS.id,
            onClick = {
                onClose()
                onNavigateToSettings()
            },
        )
        Spacer(Modifier.height(MdSpacing.xs))
        HorizontalDivider(
            color = palette.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(horizontal = MdSpacing.md),
        )
        Spacer(Modifier.height(MdSpacing.xs))
        if (Settings.shared.lastFmShowFriends) {
            FriendActivitySection(
                friends = friendsState.friends,
                isEnabled = friendsState.isEnabled,
                isLoading = friendsState.isLoading,
                error = friendsState.error,
                isVisible = isOpen,
                onFriendClick = { friend ->
                    if (friend.isSelf) {
                        showListeningActivitySheet = true
                    } else {
                        selectedFriend = friend
                    }
                },
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(R.string.action_logout)) },
            text = { Text(stringResource(R.string.logout_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                        onClose()
                    },
                ) {
                    Text(stringResource(R.string.action_logout), color = palette.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    selectedFriend?.let { friend ->
        FriendActivitySheet(
            friend = friend,
            onDismissRequest = { selectedFriend = null },
            onPlaySong = { song ->
                selectedFriend = null
                onClose()
                playerConnection?.playSong(song, "")
            },
        )
    }

    if (showListeningActivitySheet) {
        ListeningActivitySheet(
            selfEntry = friendsState.selfEntry,
            onDismissRequest = { showListeningActivitySheet = false },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 28.dp, bottom = 6.dp, top = 4.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideMenuItem(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    pinnableId: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    var showPinMenu by remember { mutableStateOf(false) }
    val isPinned = pinnableId?.let { PinnableAppItem.isPinned(it) } ?: false
    val pinLabel =
        if (isPinned) {
            stringResource(R.string.side_menu_unpin_from_app_bar)
        } else {
            stringResource(R.string.side_menu_pin_to_app_bar)
        }

    Box {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .tvFocusHighlight(RoundedCornerShape(percent = 50))
                    .clip(RoundedCornerShape(percent = 50))
                    .then(
                        if (pinnableId != null) {
                            Modifier.combinedClickable(
                                onClick = onClick,
                                onLongClick = { showPinMenu = true },
                            )
                        } else {
                            Modifier.clickable(onClick = onClick)
                        },
                    ).heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }

        if (pinnableId != null) {
            DropdownMenu(
                expanded = showPinMenu,
                onDismissRequest = { showPinMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text(pinLabel) },
                    leadingIcon = {
                        Icon(
                            MetrolistIcons.Filled.PushPin,
                            contentDescription = null,
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        PinnableAppItem.togglePinned(pinnableId)
                        showPinMenu = false
                    },
                )
            }
        }
    }
}
