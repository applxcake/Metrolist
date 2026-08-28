package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_login_with_token
import com.metrolist.shared.generated.resources.account_login_with_token_hint
import com.metrolist.shared.generated.resources.account_logout_confirm
import com.metrolist.shared.generated.resources.account_not_signed_in
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.account_user_icon
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.history
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.stats_title
import com.metrolist.shared.generated.resources.switch_youtube_channel
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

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
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: (onSuccess: () -> Unit) -> Unit,
    isLoggingOut: Boolean = false,
    alignToAnchorEnd: Boolean = false,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    var isVisible by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val windowSize = LocalWindowInfo.current.containerSize
    val popupSpacing = with(density) { 4.dp.roundToPx() }
    val windowWidth = with(density) { windowSize.width.toDp() }
    val windowHeight = with(density) { windowSize.height.toDp() }
    val menuWidth = (windowWidth - 16.dp).coerceAtMost(360.dp)
    val maxMenuHeight = (windowHeight - 64.dp).coerceIn(240.dp, 640.dp)
    val expandsFromRight =
        if (alignToAnchorEnd) {
            layoutDirection == LayoutDirection.Ltr
        } else {
            layoutDirection == LayoutDirection.Rtl
        }
    val transformOrigin = TransformOrigin(if (expandsFromRight) 1f else 0f, 0f)
    val popupPositionProvider =
        remember(popupSpacing, alignToAnchorEnd) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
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
            kotlinx.coroutines.delay(160L)
            onDismiss()
        }
    }

    val animateDismiss = { isVisible = false }
    Popup(
        popupPositionProvider = popupPositionProvider,
        onDismissRequest = { if (!isLoggingOut) animateDismiss() },
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter =
                fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) +
                    scaleIn(
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 350f),
                        initialScale = 0.88f,
                        transformOrigin = transformOrigin,
                    ),
            exit =
                fadeOut(animationSpec = tween(150)) +
                    scaleOut(
                        animationSpec = tween(150),
                        targetScale = 0.90f,
                        transformOrigin = transformOrigin,
                    ),
        ) {
            Card(
                modifier = Modifier.width(menuWidth).heightIn(max = maxMenuHeight),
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
                    onNavigateToHistory = {
                        animateDismiss()
                        onNavigateToHistory()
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
                    modifier = Modifier.padding(12.dp),
                    focusModifier = focusModifier,
                    afterMenuContent = afterMenuContent,
                )
            }
        }
    }
}

@Composable
private fun AccountMenuContent(
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    isLoggingOut: Boolean = false,
    modifier: Modifier = Modifier,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(Res.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp).then(focusModifier(CircleShape)),
            ) {
                Icon(
                    MetrolistIcons.Default.Close,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainerHighest) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isSignedIn && !accountImageUrl.isNullOrBlank()) {
                    AsyncImage(
                        url = accountImageUrl,
                        modifier = Modifier.size(46.dp).clip(CircleShape),
                        shape = CircleShape,
                    )
                } else {
                    Box(
                        modifier = Modifier.size(46.dp).background(colorScheme.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.AccountCircle,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (isSignedIn) {
                        Text(
                            text = accountName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.account_user_icon),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        accountSubtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            stringResource(Res.string.account_not_signed_in),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (isSignedIn) {
                    OutlinedButton(
                        onClick = { showLogoutDialog = true },
                        enabled = !isLoggingOut,
                        modifier = Modifier.height(32.dp).then(focusModifier(RoundedCornerShape(16.dp))),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    ) {
                        Text(stringResource(Res.string.action_logout), style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onSignIn,
                        modifier = Modifier.height(32.dp).then(focusModifier(RoundedCornerShape(16.dp))),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    ) {
                        Text(stringResource(Res.string.account_sign_in), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
            Column {
                AccountMenuRow(
                    icon = MetrolistIcons.Outlined.VpnKey,
                    label =
                        stringResource(
                            if (isSignedIn) Res.string.account_login_with_token_hint else Res.string.account_login_with_token,
                        ),
                    onClick = onTokenLogin,
                    focusModifier = focusModifier,
                )
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                AccountMenuRow(
                    icon = MetrolistIcons.Outlined.AccountCircle,
                    label = stringResource(Res.string.switch_youtube_channel),
                    enabled = isSignedIn,
                    onClick = onSwitchChannel,
                    focusModifier = focusModifier,
                )
            }
        }

        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
            Column {
                AccountMenuRow(
                    icon = MetrolistIcons.Filled.History,
                    label = stringResource(Res.string.history),
                    onClick = onNavigateToHistory,
                    focusModifier = focusModifier,
                )
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                AccountMenuRow(
                    icon = MetrolistIcons.Filled.BarChart4Bars,
                    label = stringResource(Res.string.stats_title),
                    onClick = onNavigateToStatistics,
                    focusModifier = focusModifier,
                )
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                AccountMenuRow(
                    icon = MetrolistIcons.Outlined.Extension,
                    label = stringResource(Res.string.integrations),
                    onClick = onNavigateToIntegrations,
                    focusModifier = focusModifier,
                )
                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                AccountMenuRow(
                    icon = MetrolistIcons.Outlined.Settings,
                    label = stringResource(Res.string.settings),
                    onClick = onNavigateToSettings,
                    focusModifier = focusModifier,
                )
            }
        }

        afterMenuContent?.invoke(this)
        Spacer(Modifier.height(4.dp))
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
private fun AccountMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    focusModifier: @Composable (Shape) -> Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(focusModifier(RoundedCornerShape(12.dp)))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = alpha),
            modifier = Modifier.size(20.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurface.copy(alpha = alpha),
            modifier = Modifier.weight(1f),
        )
        Icon(
            MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = alpha),
            modifier = Modifier.size(20.dp),
        )
    }
}
