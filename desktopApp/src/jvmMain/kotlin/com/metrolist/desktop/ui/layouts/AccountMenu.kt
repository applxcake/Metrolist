/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.ColorScheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.account_cleaning_up
import com.metrolist.desktop.generated.resources.account_downloading_update
import com.metrolist.desktop.generated.resources.account_integrations
import com.metrolist.desktop.generated.resources.account_log_out
import com.metrolist.desktop.generated.resources.account_logging_out
import com.metrolist.desktop.generated.resources.account_login_with_token
import com.metrolist.desktop.generated.resources.account_login_with_token_hint
import com.metrolist.desktop.generated.resources.account_logout_confirm
import com.metrolist.desktop.generated.resources.account_logout_webview_failed
import com.metrolist.desktop.generated.resources.account_not_signed_in
import com.metrolist.desktop.generated.resources.account_retry_cleanup
import com.metrolist.desktop.generated.resources.account_settings
import com.metrolist.desktop.generated.resources.account_sign_in
import com.metrolist.desktop.generated.resources.account_switch_channel
import com.metrolist.desktop.generated.resources.account_update_available
import com.metrolist.desktop.generated.resources.account_user_icon
import com.metrolist.desktop.generated.resources.account_webview_remove_failed
import com.metrolist.desktop.generated.resources.cancel
import com.metrolist.desktop.generated.resources.nav_history
import com.metrolist.desktop.generated.resources.stats_title
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun AccountMenu(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onNavigateToHistory: () -> Unit = {},
    onNavigateToStatistics: () -> Unit = {},
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var logoutError by remember { mutableStateOf<String?>(null) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val webViewRemoveFailed = stringResource(Res.string.account_webview_remove_failed)
    val density = LocalDensity.current
    val popupSpacing = with(density) { 4.dp.roundToPx() }
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val windowHeight = with(density) { windowHeightPx.toDp() }
    val maxMenuHeight = (windowHeight - 64.dp).coerceIn(240.dp, 640.dp)
    val popupPositionProvider =
        remember(popupSpacing) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: androidx.compose.ui.unit.IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    val desiredX =
                        if (layoutDirection == LayoutDirection.Ltr) {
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
                    val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                    val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                    return IntOffset(desiredX.coerceIn(0, maxX), desiredY.coerceIn(0, maxY))
                }
            }
        }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    LaunchedEffect(isVisible) {
        if (!isVisible) {
            kotlinx.coroutines.delay(160L)
            onDismiss()
        }
    }

    val animateDismiss: () -> Unit = {
        isVisible = false
    }
    val performLogout: () -> Unit = {
        if (!isLoggingOut) {
            isLoggingOut = true
            scope.launch {
                val failure = AuthState.signOut()
                isLoggingOut = false
                if (failure == null) {
                    animateDismiss()
                } else {
                    logoutError = failure.message ?: webViewRemoveFailed
                }
            }
        }
    }

    Popup(
        popupPositionProvider = popupPositionProvider,
        onDismissRequest = { if (!isLoggingOut) animateDismiss() },
        properties =
            androidx.compose.ui.window
                .PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter =
                fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) +
                    scaleIn(
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 350f),
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ),
            exit =
                fadeOut(animationSpec = tween(150)) +
                    scaleOut(
                        animationSpec = tween(150),
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ),
        ) {
            Card(
                modifier =
                    Modifier
                        .width(360.dp)
                        .heightIn(max = maxMenuHeight),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Metrolist",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                        )
                        IconButton(onClick = animateDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                null,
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
                            if (AuthState.isSignedIn && AuthState.profilePicUrl != null) {
                                AsyncImage(
                                    url = AuthState.profilePicUrl ?: "",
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
                                        null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                if (AuthState.isSignedIn) {
                                    Text(
                                        text =
                                            GlobalYouTubeRepository.instance.lastAccountInfo?.name
                                                ?: Settings.shared.accountName.takeIf { it.isNotBlank() }
                                                ?: stringResource(Res.string.account_user_icon),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val accountSubtitle =
                                        GlobalYouTubeRepository.instance.lastAccountInfo?.channelHandle
                                            ?: Settings.shared.accountChannelHandle.takeIf { it.isNotBlank() }
                                            ?: GlobalYouTubeRepository.instance.lastAccountInfo?.email
                                            ?: Settings.shared.accountEmail.takeIf { it.isNotBlank() }
                                    if (accountSubtitle != null) {
                                        Text(
                                            text = accountSubtitle,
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
                            if (AuthState.isSignedIn) {
                                OutlinedButton(
                                    onClick = { showLogoutDialog = true },
                                    enabled = !isLoggingOut,
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        if (isLoggingOut) {
                                            stringResource(Res.string.account_logging_out)
                                        } else {
                                            stringResource(Res.string.account_log_out)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = {
                                        animateDismiss()
                                        UiState.showSignIn = true
                                        UiState.showSwitchChannel = false
                                        UiState.showSettings = false
                                        UiState.showIntegrations = false
                                        PlayerState.exitFullscreen()
                                    },
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                ) {
                                    Text(stringResource(Res.string.account_sign_in), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    logoutError?.let { error ->
                        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.errorContainer) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(Res.string.account_logout_webview_failed),
                                    color = colorScheme.onErrorContainer,
                                )
                                Text(error, style = MaterialTheme.typography.bodySmall, color = colorScheme.onErrorContainer)
                                FilledTonalButton(
                                    onClick = {
                                        logoutError = null
                                        performLogout()
                                    },
                                    enabled = !isLoggingOut,
                                ) {
                                    Text(
                                        if (isLoggingOut) {
                                            stringResource(Res.string.account_cleaning_up)
                                        } else {
                                            stringResource(Res.string.account_retry_cleanup)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
                        Column {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onDismiss()
                                            UiState.showTokenLogin = true
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.VpnKey,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text =
                                        if (!AuthState.isSignedIn) {
                                            stringResource(Res.string.account_login_with_token)
                                        } else {
                                            stringResource(Res.string.account_login_with_token_hint)
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = AuthState.isSignedIn) {
                                            animateDismiss()
                                            UiState.showSwitchChannel = true
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val enabledAlpha = if (AuthState.isSignedIn) 1f else 0.4f
                                Icon(
                                    MetrolistIcons.Outlined.AccountCircle,
                                    null,
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = enabledAlpha),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    stringResource(Res.string.account_switch_channel),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    color = colorScheme.onSurface.copy(alpha = enabledAlpha),
                                )
                            }
                        }
                    }

                    Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
                        Column {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            onNavigateToHistory()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Filled.History,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    stringResource(Res.string.nav_history),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            onNavigateToStatistics()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Filled.BarChart4Bars,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    stringResource(Res.string.stats_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            UiState.showIntegrationsSettings = true
                                            UiState.showSettings =
                                                false
                                            UiState.showSignIn = false
                                            UiState.showSwitchChannel = false
                                            PlayerState.exitFullscreen()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Extension,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    stringResource(Res.string.account_integrations),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            UiState.showSettings = true
                                            UiState.showSignIn =
                                                false
                                            UiState.showSwitchChannel = false
                                            UiState.showIntegrations = false
                                            PlayerState.exitFullscreen()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Settings,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    stringResource(Res.string.account_settings),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    val pendingUpdate = UiState.availableUpdate
                    if (pendingUpdate != null) {
                        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            AppState.installUpdate()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Upgrade,
                                    null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    if (UiState.isDownloadingUpdate) {
                                        stringResource(Res.string.account_downloading_update, pendingUpdate)
                                    } else {
                                        stringResource(Res.string.account_update_available, pendingUpdate)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(Res.string.account_log_out)) },
            text = { Text(stringResource(Res.string.account_logout_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        performLogout()
                    },
                ) {
                    Text(stringResource(Res.string.account_log_out), color = colorScheme.error)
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
