package com.metrolist.android.playlistimport

import androidx.compose.runtime.Composable
import com.metrolist.shared.amazonmusicimport.AmazonMusicImportManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.amazon_music_login_failed
import com.metrolist.shared.generated.resources.import_connect_amazon_music_account

@Composable
@Suppress("FunctionName")
fun AmazonMusicLoginScreen(
    isAuthenticating: Boolean,
    authenticationError: String?,
    onClearAuthenticationError: () -> Unit,
    onSessionToken: (String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    ProviderLoginShell(
        titleRes = Res.string.import_connect_amazon_music_account,
        loginErrorRes = Res.string.amazon_music_login_failed,
        cookieUrl = "https://music.amazon.com",
        loginUrl = "https://music.amazon.com",
        logTag = "AmazonMusicImport",
        credentialLogMessage = "Amazon Music WebView session cookie",
        extractCredentials = { AmazonMusicImportManager.extractSessionCookie(it) },
        credentialKey = { it },
        isAuthenticating = isAuthenticating,
        authenticationError = authenticationError,
        onClearAuthenticationError = onClearAuthenticationError,
        onCredentials = onSessionToken,
        onNavigateBack = onNavigateBack,
    )
}
