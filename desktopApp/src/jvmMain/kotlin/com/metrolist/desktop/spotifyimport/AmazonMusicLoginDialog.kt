package com.metrolist.desktop.spotifyimport

import androidx.compose.runtime.Composable
import com.metrolist.shared.amazonmusicimport.AmazonMusicImportManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.import_amazon_music_session_sign_in
import com.metrolist.shared.generated.resources.import_connect_amazon_music_account
import org.jetbrains.compose.resources.stringResource

@Composable
@Suppress("FunctionName")
internal fun AmazonMusicLoginDialog(
    onDismissRequest: () -> Unit,
    onSessionCookie: (String) -> Unit,
) {
    ProviderLoginDialog(
        title = stringResource(Res.string.import_connect_amazon_music_account),
        loginUrl = AMAZON_MUSIC_URL,
        signInHint = stringResource(Res.string.import_amazon_music_session_sign_in),
        onDismissRequest = onDismissRequest,
        extractCredentials = { state ->
            val url = state.lastLoadedUrl.orEmpty()
            if (!url.contains("music.amazon.") && !url.contains("amazon.")) {
                null
            } else {
                val cookies =
                    state.cookieManager.getCookies(AMAZON_MUSIC_URL) +
                        state.cookieManager.getCookies("https://www.amazon.com") +
                        state.cookieManager.getCookies("https://.amazon.com")
                val cookieHeader = cookies.joinToString("; ") { "${it.name}=${it.value}" }
                AmazonMusicImportManager.extractSessionCookie(cookieHeader)
            }
        },
        onAuthenticated = onSessionCookie,
    )
}

private const val AMAZON_MUSIC_URL = "https://music.amazon.com"
