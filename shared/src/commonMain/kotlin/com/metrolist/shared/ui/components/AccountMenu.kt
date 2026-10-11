package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_login_with_token
import com.metrolist.shared.generated.resources.account_login_with_token_hint
import com.metrolist.shared.generated.resources.account_logout_confirm
import com.metrolist.shared.generated.resources.account_menu_license
import com.metrolist.shared.generated.resources.account_menu_title
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.account_user_icon
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.stats_title
import com.metrolist.shared.generated.resources.switch_youtube_channel
import com.metrolist.shared.settings.HomeActionPlacement
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationEnterTransition
import com.metrolist.shared.ui.navigation.navigationExitTransition
import com.metrolist.shared.ui.settings.SettingsNavigationRow
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AccountMenu(
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToStatistics: (() -> Unit)? = null,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: (onSuccess: () -> Unit) -> Unit,
    onNavigateToHistory: (() -> Unit)? = null,
    onNavigateToListenTogether: (() -> Unit)? = null,
    isLoggingOut: Boolean = false,
    showStatistics: Boolean = true,
    showIntegrations: Boolean = true,
    alignToAnchorEnd: Boolean = false,
    modal: Boolean = false,
    menuMaxWidth: Dp = 360.dp,
    initialFocusRequester: FocusRequester? = null,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    var isVisible by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    val popupSpacing = with(density) { 4.dp.roundToPx() }
    val windowWidth = with(density) { windowSize.width.toDp() }
    val windowHeight = with(density) { windowSize.height.toDp() }
    val menuWidth = (windowWidth - 16.dp).coerceAtMost(menuMaxWidth)
    val maxMenuHeight = (windowHeight - 64.dp).coerceIn(240.dp, 640.dp)
    val popupPositionProvider =
        remember(popupSpacing, alignToAnchorEnd, modal) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    if (modal) return IntOffset.Zero
                    val anchorToRight =
                        if (alignToAnchorEnd) {
                            layoutDirection == LayoutDirection.Ltr
                        } else {
                            layoutDirection == LayoutDirection.Rtl
                        }
                    val desiredX =
                        if (anchorToRight) {
                            anchorBounds.right - popupContentSize.width
                        } else {
                            anchorBounds.left
                        }
                    val belowAnchor = anchorBounds.bottom + popupSpacing
                    val aboveAnchor = anchorBounds.top - popupSpacing - popupContentSize.height
                    val desiredY =
                        if (belowAnchor + popupContentSize.height <= windowSize.height) {
                            belowAnchor
                        } else {
                            aboveAnchor
                        }
                    return IntOffset(
                        desiredX.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                        desiredY.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
                    )
                }
            }
        }

    LaunchedEffect(Unit) { isVisible = true }
    LaunchedEffect(isVisible) {
        if (!isVisible) {
            kotlinx.coroutines.delay(200.milliseconds)
            onDismiss()
        }
    }

    val animateDismiss = { isVisible = false }
    val menuContent: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = isVisible,
            enter = navigationEnterTransition(),
            exit = navigationExitTransition(),
        ) {
            Card(
                modifier =
                    Modifier
                        .width(menuWidth)
                        .heightIn(max = maxMenuHeight)
                        .then(if (modal) Modifier.pointerInput(Unit) { detectTapGestures {} } else Modifier),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                AccountMenuContent(
                    isSignedIn = isSignedIn,
                    accountName = accountName,
                    accountSubtitle = accountSubtitle,
                    accountImageUrl = accountImageUrl,
                    onDismiss = animateDismiss,
                    onSignIn = {
                        animateDismiss()
                        onSignIn()
                    },
                    onTokenLogin = {
                        animateDismiss()
                        onTokenLogin()
                    },
                    onSwitchChannel = {
                        animateDismiss()
                        onSwitchChannel()
                    },
                    onNavigateToStatistics =
                        onNavigateToStatistics?.let { navigate ->
                            {
                                animateDismiss()
                                navigate()
                            }
                        },
                    onNavigateToIntegrations = {
                        animateDismiss()
                        onNavigateToIntegrations()
                    },
                    onNavigateToSettings = {
                        animateDismiss()
                        onNavigateToSettings()
                    },
                    onNavigateToHistory = onNavigateToHistory,
                    onNavigateToListenTogether = onNavigateToListenTogether,
                    onLogout = { onLogout(animateDismiss) },
                    isLoggingOut = isLoggingOut,
                    showStatistics = showStatistics,
                    showIntegrations = showIntegrations,
                    modifier = Modifier.padding(14.dp),
                    initialFocusRequester = initialFocusRequester,
                    focusModifier = focusModifier,
                    afterMenuContent = afterMenuContent,
                )
            }
        }
    }
    val dismissRequest = { if (!isLoggingOut) animateDismiss() }
    if (modal) {
        Popup(
            popupPositionProvider = popupPositionProvider,
            onDismissRequest = dismissRequest,
            properties = PopupProperties(focusable = true),
        ) {
            Box(
                modifier = Modifier.size(windowWidth, windowHeight),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                        .focusProperties { canFocus = false }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = dismissRequest,
                        ),
                )
                menuContent()
            }
        }
    } else {
        Popup(
            popupPositionProvider = popupPositionProvider,
            onDismissRequest = dismissRequest,
            properties = PopupProperties(focusable = true),
            content = menuContent,
        )
    }
}

@Composable
internal fun AccountMenuContent(
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToStatistics: (() -> Unit)? = null,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToHistory: (() -> Unit)? = null,
    onNavigateToListenTogether: (() -> Unit)? = null,
    isLoggingOut: Boolean = false,
    showStatistics: Boolean = true,
    showIntegrations: Boolean = true,
    modifier: Modifier = Modifier,
    initialFocusRequester: FocusRequester? = null,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showLogoutDialog by remember { mutableStateOf(false) }
    val showHistory = onNavigateToHistory != null && Settings.shared.historyActionPlacement == HomeActionPlacement.ACCOUNT_MENU
    val showListenTogether =
        onNavigateToListenTogether != null && Settings.shared.listenTogetherActionPlacement == HomeActionPlacement.ACCOUNT_MENU
    val statisticsVisible =
        showStatistics && onNavigateToStatistics != null && Settings.shared.statisticsActionPlacement == HomeActionPlacement.ACCOUNT_MENU

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).then(modifier),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(Res.string.account_menu_title, BuildConfig.APP_VERSION),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp).then(focusModifier(CircleShape)),
            ) {
                Icon(
                    MetrolistIcons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = colorScheme.primary,
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SettingsNavigationRow(
                title =
                    if (isSignedIn) {
                        accountName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.account_user_icon)
                    } else {
                        stringResource(Res.string.account_sign_in)
                    },
                icon = MetrolistIcons.Outlined.AccountCircle,
                subtitle = accountSubtitle?.takeIf { isSignedIn && it.isNotBlank() },
                customIcon =
                    if (isSignedIn && !accountImageUrl.isNullOrBlank()) {
                        { tint ->
                            AsyncImage(
                                url = accountImageUrl,
                                modifier = Modifier.size(36.dp).clip(CircleShape),
                                shape = CircleShape,
                            )
                        }
                    } else {
                        null
                    },
                iconSize = 28.dp,
                iconTint = colorScheme.primary,
                first = true,
                last = false,
                modifier =
                    if (!isSignedIn && initialFocusRequester != null) {
                        Modifier.focusRequester(initialFocusRequester)
                    } else {
                        Modifier
                    },
                trailingContent = {
                    if (isSignedIn) {
                        OutlinedButton(
                            onClick = { showLogoutDialog = true },
                            enabled = !isLoggingOut,
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = colorScheme.surfaceContainer,
                                    contentColor = colorScheme.onSurface,
                                ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier =
                                Modifier
                                    .height(36.dp)
                                    .then(initialFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                                    .then(focusModifier(RoundedCornerShape(18.dp))),
                        ) {
                            Text(
                                stringResource(Res.string.action_logout),
                            )
                        }
                    }
                },
                onClick = {
                    onDismiss()
                    if (isSignedIn) {
                        onNavigateToSettings()
                    } else {
                        onSignIn()
                    }
                },
                focusModifier = focusModifier,
            )
            SettingsNavigationRow(
                title =
                    stringResource(
                        if (isSignedIn) Res.string.account_login_with_token_hint else Res.string.account_login_with_token,
                    ),
                icon = MetrolistIcons.Outlined.Token,
                iconSize = 28.dp,
                iconTint = colorScheme.primary,
                trailingContent = null,
                first = false,
                last = !isSignedIn,
                onClick = {
                    onDismiss()
                    onTokenLogin()
                },
                focusModifier = focusModifier,
            )
            if (isSignedIn) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.switch_youtube_channel),
                    icon = MetrolistIcons.Outlined.SwitchAccount,
                    iconSize = 28.dp,
                    iconTint = colorScheme.primary,
                    trailingContent = null,
                    first = false,
                    last = true,
                    onClick = {
                        onDismiss()
                        onSwitchChannel()
                    },
                    focusModifier = focusModifier,
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showHistory) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.menu_history),
                    icon = MetrolistIcons.Filled.MusicHistory,
                    iconSize = 28.dp,
                    iconTint = colorScheme.primary,
                    trailingContent = null,
                    first = true,
                    last = false,
                    onClick = {
                        onDismiss()
                        onNavigateToHistory()
                    },
                    focusModifier = focusModifier,
                )
            }
            if (showListenTogether) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.listen_together),
                    icon = MetrolistIcons.Outlined.Group,
                    iconSize = 28.dp,
                    iconTint = colorScheme.primary,
                    trailingContent = null,
                    first = !showHistory,
                    last = false,
                    onClick = {
                        onDismiss()
                        onNavigateToListenTogether()
                    },
                    focusModifier = focusModifier,
                )
            }
            if (statisticsVisible) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.stats_title),
                    icon = MetrolistIcons.Filled.SsidChart,
                    iconSize = 28.dp,
                    iconTint = colorScheme.primary,
                    trailingContent = null,
                    first = !showHistory && !showListenTogether,
                    last = false,
                    onClick = {
                        onDismiss()
                        onNavigateToStatistics()
                    },
                    focusModifier = focusModifier,
                )
            }
            if (showIntegrations) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.integrations),
                    icon = MetrolistIcons.Outlined.Api,
                    iconSize = 28.dp,
                    iconTint = colorScheme.primary,
                    trailingContent = null,
                    first = !showHistory && !showListenTogether && !statisticsVisible,
                    last = false,
                    onClick = {
                        onDismiss()
                        onNavigateToIntegrations()
                    },
                    focusModifier = focusModifier,
                )
            }
            SettingsNavigationRow(
                title = stringResource(Res.string.settings),
                icon = MetrolistIcons.Outlined.Settings,
                iconSize = 28.dp,
                iconTint = colorScheme.primary,
                trailingContent = null,
                first = !showHistory && !showListenTogether && !statisticsVisible && !showIntegrations,
                last = true,
                onClick = {
                    onDismiss()
                    onNavigateToSettings()
                },
                focusModifier = focusModifier,
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            stringResource(Res.string.account_menu_license),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            textAlign = TextAlign.Center,
        )

        afterMenuContent?.invoke(this)
        Spacer(Modifier.height(6.dp))
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(Res.string.action_logout)) },
            text = { Text(stringResource(Res.string.account_logout_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                ) {
                    Text(stringResource(Res.string.action_logout), color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}
