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
import androidx.compose.ui.text.style.TextOverflow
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
import com.metrolist.shared.generated.resources.account_menu_title
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.account_user_icon
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.credits_license_desc
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.stats_title
import com.metrolist.shared.generated.resources.switch_youtube_channel
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationEnterTransition
import com.metrolist.shared.ui.navigation.navigationExitTransition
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
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: (onSuccess: () -> Unit) -> Unit,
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
                    onNavigateToStatistics = {
                        animateDismiss()
                        onNavigateToStatistics()
                    },
                    onNavigateToIntegrations = {
                        animateDismiss()
                        onNavigateToIntegrations()
                    },
                    onNavigateToSettings = {
                        animateDismiss()
                        onNavigateToSettings()
                    },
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
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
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

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).then(modifier),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    modifier = Modifier.size(18.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AccountSettingsItem(
                icon = MetrolistIcons.Outlined.AccountCircle,
                leadingContent =
                    if (isSignedIn) {
                        {
                            if (!accountImageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    url = accountImageUrl,
                                    modifier = Modifier.size(40.dp).clip(CircleShape),
                                    shape = CircleShape,
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(
                                accountName?.takeIf { it.isNotBlank() }
                                    ?: stringResource(Res.string.account_user_icon),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        null
                    },
                label = if (!isSignedIn) stringResource(Res.string.account_sign_in) else null,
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
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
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
                isFirst = true,
                isLast = false,
                focusModifier = focusModifier,
            )
            AccountSettingsItem(
                icon = MetrolistIcons.Outlined.Token,
                label =
                    stringResource(
                        if (isSignedIn) Res.string.account_login_with_token_hint else Res.string.account_login_with_token,
                    ),
                onClick = {
                    onDismiss()
                    onTokenLogin()
                },
                isFirst = false,
                isLast = !isSignedIn,
                focusModifier = focusModifier,
            )
            if (isSignedIn) {
                AccountSettingsItem(
                    icon = MetrolistIcons.Outlined.SwitchAccount,
                    label = stringResource(Res.string.switch_youtube_channel),
                    enabled = isSignedIn,
                    onClick = {
                        onDismiss()
                        onSwitchChannel()
                    },
                    isFirst = false,
                    isLast = true,
                    focusModifier = focusModifier,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showStatistics) {
                AccountSettingsItem(
                    icon = MetrolistIcons.Filled.SsidChart,
                    label = stringResource(Res.string.stats_title),
                    onClick = {
                        onDismiss()
                        onNavigateToStatistics()
                    },
                    isFirst = true,
                    isLast = !showIntegrations,
                    focusModifier = focusModifier,
                )
            }
            if (showIntegrations) {
                AccountSettingsItem(
                    icon = MetrolistIcons.Outlined.Api,
                    label = stringResource(Res.string.integrations),
                    onClick = {
                        onDismiss()
                        onNavigateToIntegrations()
                    },
                    isFirst = !showStatistics,
                    isLast = !showStatistics && !showIntegrations,
                    focusModifier = focusModifier,
                )
            }
            AccountSettingsItem(
                icon = MetrolistIcons.Outlined.Settings,
                label = stringResource(Res.string.settings),
                onClick = {
                    onDismiss()
                    onNavigateToSettings()
                },
                isFirst = !showStatistics && !showIntegrations,
                isLast = true,
                focusModifier = focusModifier,
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            stringResource(Res.string.credits_license_desc),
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

@Composable
private fun AccountSettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    label: String? = null,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
    focusModifier: @Composable (Shape) -> Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape =
        when {
            isFirst && isLast -> RoundedCornerShape(24.dp)
            isFirst -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
            isLast -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
            else -> RoundedCornerShape(6.dp)
        }
    val alpha = if (enabled) 1f else 0.38f
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(focusModifier(shape))
                .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        colors =
            CardDefaults.cardColors(
                containerColor = colorScheme.surfaceContainerLow,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (icon != null) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.primary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = colorScheme.primary.copy(alpha = 0.9f * alpha),
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
            }
            if (label != null) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface.copy(alpha = alpha),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (trailingContent != null) {
                Spacer(Modifier.width(8.dp))
                trailingContent()
            }
        }
    }
}
