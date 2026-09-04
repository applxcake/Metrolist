package com.metrolist.desktop.spotifyimport

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.metrolist.desktop.ui.components.WebViewUnavailableContent
import com.metrolist.desktop.ui.components.rememberLinuxWebKitAvailable
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.import_connect_tidal_account
import com.metrolist.shared.generated.resources.import_tidal_session_sign_in
import com.metrolist.shared.generated.resources.spotify_login_unavailable
import com.metrolist.shared.tidalimport.TidalImportManager
import com.metrolist.shared.utils.OsUtil
import io.github.kdroidfilter.webview.web.LoadingState
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TidalLoginDialog(
    onDismissRequest: () -> Unit,
    onSessionAuthenticated: (sessionId: String, userId: String) -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = stringResource(Res.string.import_connect_tidal_account),
        state = rememberDialogState(width = 720.dp, height = 760.dp),
        visible = true,
    ) {
        val webKitAvailable = rememberLinuxWebKitAvailable()
        if (!webKitAvailable && !OsUtil.isWindows && !OsUtil.isMac) {
            WebViewUnavailableContent(
                title = stringResource(Res.string.spotify_login_unavailable),
                onDismissRequest = onDismissRequest,
            )
        } else {
            TidalWebViewContent(onDismissRequest, onSessionAuthenticated)
        }
    }
}

@Composable
private fun TidalWebViewContent(
    onDismissRequest: () -> Unit,
    onSessionAuthenticated: (sessionId: String, userId: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val webViewState =
        rememberWebViewState(TIDAL_LOGIN_URL).apply {
            webSettings.customUserAgentString = buildTidalBrowserUserAgent()
        }
    val navigator = rememberWebViewNavigator()
    var completed by remember { mutableStateOf(false) }

    LaunchedEffect(webViewState) {
        snapshotFlow { webViewState.loadingState }
            .filterIsInstance<LoadingState.Finished>()
            .collect {
                if (completed) return@collect
                val url = webViewState.lastLoadedUrl.orEmpty()
                if (!url.contains("listen.tidal.com") && !url.contains("tidal.com")) return@collect
                runCatching {
                    val cookies =
                        webViewState.cookieManager.getCookies("https://listen.tidal.com") +
                            webViewState.cookieManager.getCookies("https://tidal.com")
                    val cookieHeader = cookies.joinToString("; ") { "${it.name}=${it.value}" }
                    TidalImportManager.extractSessionCredentials(cookieHeader)
                }.onSuccess { credentials ->
                    if (credentials != null) {
                        completed = true
                        onSessionAuthenticated(credentials.first, credentials.second)
                    }
                }
            }
    }

    Box(Modifier.fillMaxSize()) {
        WebView(
            state = webViewState,
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            tonalElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.import_tidal_session_sign_in),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onDismissRequest) { Text(stringResource(Res.string.cancel)) }
            }
        }
    }
}

private fun buildTidalBrowserUserAgent(): String {
    val platformToken =
        when {
            OsUtil.isMac -> "Macintosh; Intel Mac OS X 10_15_7"
            else -> "X11; Linux x86_64"
        }
    return "Mozilla/5.0 ($platformToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
}

private const val TIDAL_URL = "https://listen.tidal.com"
private const val TIDAL_LOGIN_URL = "https://listen.tidal.com/login"
