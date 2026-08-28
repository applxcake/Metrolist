package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.metrolist.desktop.ui.WaylandDensityProvider
import com.metrolist.desktop.ui.components.WebViewUnavailableContent
import com.metrolist.desktop.ui.components.rememberLinuxWebKitAvailable
import com.metrolist.desktop.utils.prepareDesktopWebViewDataDirectory
import com.metrolist.shared.discord.DiscordAuthResult
import com.metrolist.shared.discord.DiscordAuthSession
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.discord_login_webview_unwritable
import com.metrolist.shared.generated.resources.discord_sign_in_unavailable
import com.metrolist.shared.generated.resources.sign_in_discord
import com.metrolist.shared.utils.OsUtil
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
fun DiscordLoginDialog(
    session: DiscordAuthSession,
    onDismissRequest: () -> Unit,
    onComplete: () -> Unit,
) {
    val webViewDataDirectory =
        remember {
            runCatching { prepareDesktopWebViewDataDirectory().absolutePath }
        }
    var hasCompleted by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val webKitAvailable = rememberLinuxWebKitAvailable()

    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = stringResource(Res.string.sign_in_discord),
        state = rememberDialogState(width = 600.dp, height = 700.dp),
        visible = true,
    ) {
        if (!webKitAvailable) {
            WebViewUnavailableContent(
                title = stringResource(Res.string.discord_sign_in_unavailable),
                onDismissRequest = onDismissRequest,
            )
            return@DialogWindow
        }
        if (webViewDataDirectory.isFailure) {
            Column(Modifier.fillMaxSize().padding(24.dp)) {
                Text(stringResource(Res.string.discord_login_webview_unwritable))
                Button(onClick = onDismissRequest) { Text(stringResource(Res.string.close)) }
            }
            return@DialogWindow
        }

        WaylandDensityProvider {
            val webViewState =
                rememberWebViewState(session.authorizeUrl).apply {
                    webSettings.desktopWebSettings.dataDirectory = webViewDataDirectory.getOrNull()
                    webSettings.customUserAgentString = buildBrowserUserAgent()
                }

            fun handleUrl(url: String) {
                if (hasCompleted) return

                if (url.startsWith(session.redirectUri)) {
                    hasCompleted = true

                    val uri = java.net.URI(url)
                    val query = uri.query ?: ""
                    val params =
                        query.split("&").filter { it.contains("=") }.associate {
                            val parts = it.split("=", limit = 2)
                            parts[0] to parts[1]
                        }

                    val code = params["code"]
                    val state = params["state"]

                    if (code != null && state != null) {
                        coroutineScope.launch {
                            try {
                                val result =
                                    withContext(Dispatchers.IO) {
                                        DiscordRpcManager.auth.exchangeCode(
                                            code = code,
                                            verifier = session.pkceVerifier,
                                            state = state,
                                            expectedState = session.state,
                                        )
                                    }
                                DiscordRpcManager.storeAndConnect(
                                    accessToken = result.accessToken,
                                    refreshToken = result.refreshToken,
                                    expiresInSec = result.expiresInSec,
                                )
                                onComplete()
                            } catch (e: Exception) {
                                e.printStackTrace()
                                onDismissRequest()
                            }
                        }
                    } else {
                        onDismissRequest()
                    }
                }
            }

            val navigator =
                rememberWebViewNavigator(
                    requestInterceptor =
                        object : io.github.kdroidfilter.webview.request.RequestInterceptor {
                            override fun onInterceptUrlRequest(
                                request: io.github.kdroidfilter.webview.request.WebRequest,
                                navigator: io.github.kdroidfilter.webview.web.WebViewNavigator,
                            ): io.github.kdroidfilter.webview.request.WebRequestInterceptResult {
                                if (request.url.startsWith(session.redirectUri)) {
                                    coroutineScope.launch {
                                        handleUrl(request.url)
                                    }
                                    return io.github.kdroidfilter.webview.request.WebRequestInterceptResult.Reject
                                }
                                return io.github.kdroidfilter.webview.request.WebRequestInterceptResult.Allow
                            }
                        },
                )

            LaunchedEffect(webViewState) {
                snapshotFlow { webViewState.lastLoadedUrl }
                    .collect { url ->
                        if (url != null) {
                            handleUrl(url)
                        }
                    }
            }

            Box(Modifier.fillMaxSize()) {
                WebView(
                    state = webViewState,
                    navigator = navigator,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun buildBrowserUserAgent(): String {
    val platformToken =
        when {
            OsUtil.isWindows -> "Windows NT 10.0; Win64; x64"
            OsUtil.isMac -> "Macintosh; Intel Mac OS X 10_15_7"
            else -> "X11; Linux x86_64"
        }
    if (OsUtil.isMac) {
        return "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.5 Safari/605.1.15"
    }
    return "Mozilla/5.0 ($platformToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
}
