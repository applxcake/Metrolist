package com.metrolist.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.screens.settings.SettingsSubScreenGroup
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountMenu(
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

    // Always poll at high rate when the menu is active
    LifecycleStartEffect(Unit) {
        friendsViewModel.startPolling(FRIENDS_REFRESH_INTERVAL_MS)
        onStopOrDispose {
            friendsViewModel.startPolling(FRIENDS_BACKGROUND_REFRESH_INTERVAL_MS)
        }
    }

    var showLogoutDialog by remember { mutableStateOf(false) }
    val showWelcome = remember { !Settings.shared.sideMenuWelcomeSeen }
    val initialFocusRequester = remember { FocusRequester() }
    var selectedFriend by remember { mutableStateOf<FriendEntry?>(null) }
    var showListeningActivitySheet by remember { mutableStateOf(false) }

    RequestTvFocus(initialFocusRequester, true, isLoggedIn)

    LaunchedEffect(Unit) {
        Settings.shared.sideMenuWelcomeSeen = true
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(modifier = Modifier.size(width = 104.dp, height = 88.dp)) {
                    Box(
                        modifier =
                            Modifier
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
            SettingsSubScreenGroup(
                title = stringResource(R.string.account),
            ) {
                AccountMenuItem(
                    icon = MetrolistIconsBrand.Token,
                    label = stringResource(R.string.token_login_title),
                    isFirst = true,
                    isLast = true,
                    onClick = {
                        onClose()
                        onNavigateToTokenLogin()
                    },
                )
            }
        }
        SettingsSubScreenGroup(
            title = stringResource(R.string.side_menu_section_app),
        ) {
            Column(
                verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(4.dp),
            ) {
                AccountMenuItem(
                    icon = MetrolistIcons.Filled.History,
                    label = stringResource(R.string.history),
                    pinnableId = PinnableAppItem.HISTORY.id,
                    isFirst = true,
                    onClick = {
                        onClose()
                        onNavigateToHistory()
                    },
                )
                AccountMenuItem(
                    icon = MetrolistIcons.Filled.BarChart4Bars,
                    label = stringResource(R.string.statistics),
                    pinnableId = PinnableAppItem.STATISTICS.id,
                    onClick = {
                        onClose()
                        onNavigateToStatistics()
                    },
                )
                AccountMenuItem(
                    icon = MetrolistIcons.Outlined.Extension,
                    label = stringResource(R.string.integrations),
                    pinnableId = PinnableAppItem.INTEGRATIONS.id,
                    onClick = {
                        onClose()
                        onNavigateToIntegrations()
                    },
                )
                AccountMenuItem(
                    icon = MetrolistIcons.Outlined.Settings,
                    label = stringResource(R.string.settings),
                    pinnableId = PinnableAppItem.SETTINGS.id,
                    isLast = true,
                    onClick = {
                        onClose()
                        onNavigateToSettings()
                    },
                )
            }
        }
        if (Settings.shared.lastFmShowFriends && friendsState.isEnabled) {
            FriendActivitySection(
                friends = friendsState.friends,
                isEnabled = friendsState.isEnabled,
                isLoading = friendsState.isLoading,
                error = friendsState.error,
                isVisible = true,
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
                playerConnection?.playQueue(listOf(song), finite = true)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountMenuItem(
    icon: ImageVector,
    label: String,
    pinnableId: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    isFirst: Boolean = false,
    isLast: Boolean = false,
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

    val cornerRadius = 20.dp
    val reducedRadius = 5.dp

    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) cornerRadius else reducedRadius,
            topEnd = if (isFirst) cornerRadius else reducedRadius,
            bottomStart = if (isLast) cornerRadius else reducedRadius,
            bottomEnd = if (isLast) cornerRadius else reducedRadius,
        )

    val showIconContainer = LocalShowIconContainer.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val backgroundColor by animateColorAsState(
        targetValue =
            if (isPressed) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        label = "backgroundColor",
    )

    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(
                        color = backgroundColor,
                        shape = shape,
                    ).tvFocusHighlight(shape)
                    .clip(shape)
                    .then(
                        if (pinnableId != null) {
                            Modifier.combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onClick,
                                onLongClick = { showPinMenu = true },
                            )
                        } else {
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onClick,
                            )
                        },
                    ).heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showIconContainer) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = label,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.W500,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        letterSpacing = 0.15.sp,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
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
