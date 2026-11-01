package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.navigation.LocalUseDesktopUi

private val AccountPopupMaxWidth = 480.dp

/**
 * A floating account dialog shown at the top of the screen when the profile button in the top
 * app bar is tapped. Mirrors the legacy Metrolist design: full-width surface anchored near the
 * top with a 28dp corner radius, an 8dp tonal elevation and identical safe padding.
 */
@Composable
fun AccountPopupDialog(
    onDismiss: () -> Unit,
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: (onSuccess: () -> Unit) -> Unit,
    onNavigateToHistory: (() -> Unit)? = null,
    isLoggingOut: Boolean = false,
    showStatistics: Boolean = true,
    showIntegrations: Boolean = true,
    initialFocusRequester: FocusRequester? = null,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (LocalUseDesktopUi.current) {
        AccountMenu(
            onDismiss = onDismiss,
            isSignedIn = isSignedIn,
            accountName = accountName,
            accountSubtitle = accountSubtitle,
            accountImageUrl = accountImageUrl,
            onSignIn = onSignIn,
            onTokenLogin = onTokenLogin,
            onSwitchChannel = onSwitchChannel,
            onNavigateToStatistics = onNavigateToStatistics,
            onNavigateToIntegrations = onNavigateToIntegrations,
            onNavigateToSettings = onNavigateToSettings,
            onLogout = onLogout,
            onNavigateToHistory = onNavigateToHistory,
            isLoggingOut = isLoggingOut,
            showStatistics = showStatistics,
            showIntegrations = showIntegrations,
            initialFocusRequester = initialFocusRequester,
            focusModifier = focusModifier,
            afterMenuContent = afterMenuContent,
            alignToAnchorEnd = true,
        )
        return
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = true,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onDismiss() })
                    },
            contentAlignment = Alignment.Center,
        ) {
            val entrance = remember { Animatable(0f) }
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            LaunchedEffect(Unit) { entrance.animateTo(1f, spatial) }
            Surface(
                modifier =
                    Modifier
                        .padding(16.dp)
                        // Cap the width so landscape screens don't get an edge-to-edge dialog.
                        .widthIn(max = AccountPopupMaxWidth)
                        .fillMaxWidth()
                        .graphicsLayer {
                            // Spring open from the top edge, where the account button sits.
                            val value = entrance.value
                            alpha = value.coerceIn(0f, 1f)
                            scaleX = 0.85f + 0.15f * value
                            scaleY = 0.85f + 0.15f * value
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }.clip(RoundedCornerShape(28.dp)),
                shape = MaterialTheme.shapes.large,
                // Same background as the settings screen (colorScheme.surface). Rows inside
                // already use surfaceContainer, matching the settings containers.
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                AccountMenuContent(
                    isSignedIn = isSignedIn,
                    accountName = accountName,
                    accountSubtitle = accountSubtitle,
                    accountImageUrl = accountImageUrl,
                    onDismiss = onDismiss,
                    onSignIn = onSignIn,
                    onTokenLogin = onTokenLogin,
                    onSwitchChannel = onSwitchChannel,
                    onNavigateToHistory = onNavigateToHistory,
                    onNavigateToStatistics = onNavigateToStatistics,
                    onNavigateToIntegrations = onNavigateToIntegrations,
                    onNavigateToSettings = onNavigateToSettings,
                    onLogout = { onLogout { onDismiss() } },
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
}
