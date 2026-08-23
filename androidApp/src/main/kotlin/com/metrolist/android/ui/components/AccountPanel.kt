package com.metrolist.android.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.AccountMenuContent

@Composable
fun AccountPanel(
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        AccountMenuContent(
            isSignedIn = isLoggedIn,
            accountName = authManager.accountName,
            accountSubtitle = authManager.accountChannelHandle.ifBlank { authManager.accountEmail },
            accountImageUrl = authManager.accountThumbnail,
            onDismiss = onDismiss,
            onSignIn = {
                onDismiss()
                onNavigateToLogin()
            },
            onTokenLogin = {
                onDismiss()
                onNavigateToTokenLogin()
            },
            onSwitchChannel = {
                onDismiss()
                onNavigateToSwitchChannel()
            },
            onNavigateToHistory = {
                onDismiss()
                onNavigateToHistory()
            },
            onNavigateToStatistics = {
                onDismiss()
                onNavigateToStatistics()
            },
            onNavigateToIntegrations = {
                onDismiss()
                onNavigateToIntegrations()
            },
            onNavigateToSettings = {
                onDismiss()
                onNavigateToSettings()
            },
            onLogout = onLogout,
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp),
        )
    }
}
