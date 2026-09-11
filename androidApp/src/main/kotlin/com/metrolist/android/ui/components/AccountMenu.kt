package com.metrolist.android.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.AccountMenu as SharedAccountMenu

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
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    val initialFocusRequester = remember { FocusRequester() }
    RequestTvFocus(initialFocusRequester)

    SharedAccountMenu(
        isSignedIn = authManager.isLoggedIn,
        accountName = authManager.accountName.takeIf { it.isNotBlank() },
        accountSubtitle =
            authManager.accountChannelHandle
                .ifBlank { authManager.accountEmail }
                .takeIf { it.isNotBlank() },
        accountImageUrl = authManager.accountThumbnail.takeIf { it.isNotBlank() },
        onDismiss = onClose,
        onSignIn = onNavigateToLogin,
        onTokenLogin = onNavigateToTokenLogin,
        onSwitchChannel = onNavigateToSwitchChannel,
        onNavigateToHistory = onNavigateToHistory,
        onNavigateToStatistics = onNavigateToStatistics,
        onNavigateToIntegrations = onNavigateToIntegrations,
        onNavigateToSettings = onNavigateToSettings,
        onLogout = { onSuccess ->
            onLogout()
            onSuccess()
        },
        modal = true,
        menuMaxWidth = Dp.Infinity,
        initialFocusRequester = initialFocusRequester,
        focusModifier = { shape -> Modifier.tvFocusHighlight(shape) },
    )
}
