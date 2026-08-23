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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_cleaning_up
import com.metrolist.shared.generated.resources.account_downloading_update
import com.metrolist.shared.generated.resources.account_logout_webview_failed
import com.metrolist.shared.generated.resources.account_retry_cleanup
import com.metrolist.shared.generated.resources.account_update_available
import com.metrolist.shared.generated.resources.account_webview_remove_failed
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.AccountMenuContent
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
                            anchorBounds.left
                        } else {
                            anchorBounds.right - popupContentSize.width
                        }
                    val belowAnchor = anchorBounds.bottom + popupSpacing
                    val aboveAnchor = anchorBounds.top - popupSpacing - popupContentSize.height
                    val desiredY =
                        if (belowAnchor + popupContentSize.height <= windowSize.height) belowAnchor else aboveAnchor
                    val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                    val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                    return IntOffset(desiredX.coerceIn(0, maxX), desiredY.coerceIn(0, maxY))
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

    val animateDismiss: () -> Unit = { isVisible = false }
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
                        transformOrigin = TransformOrigin(0f, 0f),
                    ),
            exit =
                fadeOut(animationSpec = tween(150)) +
                    scaleOut(
                        animationSpec = tween(150),
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin(0f, 0f),
                    ),
        ) {
            Card(
                modifier = Modifier.width(360.dp).heightIn(max = maxMenuHeight),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                AccountMenuContent(
                    isSignedIn = AuthState.isSignedIn,
                    accountName =
                        GlobalYouTubeRepository.instance.lastAccountInfo?.name
                            ?: Settings.shared.accountName.takeIf { it.isNotBlank() },
                    accountSubtitle =
                        GlobalYouTubeRepository.instance.lastAccountInfo?.channelHandle
                            ?: Settings.shared.accountChannelHandle.takeIf { it.isNotBlank() }
                            ?: GlobalYouTubeRepository.instance.lastAccountInfo?.email
                            ?: Settings.shared.accountEmail.takeIf { it.isNotBlank() },
                    accountImageUrl = AuthState.profilePicUrl,
                    onDismiss = animateDismiss,
                    onSignIn = {
                        animateDismiss()
                        UiState.showSignIn = true
                        UiState.showSwitchChannel = false
                        UiState.showSettings = false
                        UiState.showIntegrations = false
                        PlayerState.exitFullscreen()
                    },
                    onTokenLogin = {
                        animateDismiss()
                        UiState.showTokenLogin = true
                    },
                    onSwitchChannel = {
                        animateDismiss()
                        UiState.showSwitchChannel = true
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
                        UiState.showIntegrationsSettings = true
                        UiState.showSettings = false
                        UiState.showSignIn = false
                        UiState.showSwitchChannel = false
                        PlayerState.exitFullscreen()
                    },
                    onNavigateToSettings = {
                        animateDismiss()
                        UiState.showSettings = true
                        UiState.showSignIn = false
                        UiState.showSwitchChannel = false
                        UiState.showIntegrations = false
                        PlayerState.exitFullscreen()
                    },
                    onLogout = performLogout,
                    isLoggingOut = isLoggingOut,
                    modifier = Modifier.padding(12.dp),
                    afterMenuContent = {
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
                                        Text(stringResource(Res.string.account_retry_cleanup))
                                    }
                                }
                            }
                        }
                        UiState.availableUpdate?.let { pendingUpdate ->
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
                                        contentDescription = null,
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
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}
