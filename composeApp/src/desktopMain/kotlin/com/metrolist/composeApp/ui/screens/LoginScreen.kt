/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import io.github.kdroidfilter.webview.cookie.Cookie
import io.github.kdroidfilter.webview.web.LoadingState
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

// TODO: dont actually store the cookies after logging in

@Composable
fun LoginScreen(onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String) -> Unit) {
    WebViewContent(onAuthDataExtracted)
}

@Composable
private fun WebViewContent(onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String) -> Unit) {
    val userAgent = remember { buildBrowserUserAgent() }
    val webViewState =
        rememberWebViewState(
            url = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com",
        ) {
            isJavaScriptEnabled = true
            customUserAgentString = userAgent
        }
    val navigator = rememberWebViewNavigator()
    var hasCompletedLogin by remember { mutableStateOf(false) }

    LaunchedEffect(webViewState, navigator) {
        snapshotFlow { webViewState.loadingState }
            .filter { it is LoadingState.Finished }
            .collect {
                if (hasCompletedLogin) return@collect

                val lastLoadedUrl = webViewState.lastLoadedUrl ?: return@collect
                if (!lastLoadedUrl.startsWith("https://music.youtube.com")) return@collect

                val musicCookies =
                    webViewState.cookieManager.getCookies("https://music.youtube.com")
                val youtubeCookies =
                    webViewState.cookieManager.getCookies("https://www.youtube.com")

                val rootYoutubeCookies =
                    webViewState.cookieManager.getCookies("https://youtube.com")

                var cookieString =
                    buildCookieString(
                        primaryCookies = musicCookies,
                        fallbackCookies = youtubeCookies + rootYoutubeCookies,
                    )

                if (cookieString.isBlank() || !cookieString.contains("SAPISID")) {
                    val jsCookie =
                        normalizeJsValue(
                            evaluateJs(navigator, "document.cookie"),
                        )

                    if (jsCookie.isNotBlank()) {
                        cookieString = jsCookie
                    }
                }

                val visitorData =
                    normalizeJsValue(
                        evaluateJs(
                            navigator,
                            "(window.yt && window.yt.config_ && window.yt.config_.VISITOR_DATA) || ''",
                        ),
                    )

                val dataSyncId =
                    normalizeJsValue(
                        evaluateJs(
                            navigator,
                            "(window.yt && window.yt.config_ && window.yt.config_.DATASYNC_ID) || ''",
                        ),
                    ).substringBefore("||")

                val hasAuth =
                    cookieString.contains("SAPISID=") &&
                        cookieString.contains(Regex("\\bSID=")) &&
                        cookieString.contains("__Secure-3PAPISID=") &&
                        visitorData.isNotBlank()

                val stillValid =
                    cookieString.contains("SAPISID=") &&
                        cookieString.contains(Regex("\\bSID="))

                if (hasAuth && stillValid) {
                    kotlinx.coroutines.delay(100)

                    hasCompletedLogin = true

                    onAuthDataExtracted(
                        cookieString,
                        visitorData,
                        dataSyncId,
                    )
                }
            }
    }

    Column(Modifier.fillMaxSize()) {
        WebView(
            state = webViewState,
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun normalizeJsValue(value: String?): String {
    val raw = value?.trim()?.trim('"') ?: ""
    return if (raw == "null" || raw == "undefined") "" else raw
}

private suspend fun evaluateJs(
    navigator: io.github.kdroidfilter.webview.web.WebViewNavigator,
    script: String,
): String =
    suspendCancellableCoroutine { continuation ->
        navigator.evaluateJavaScript(script) { result ->
            if (continuation.isActive) {
                continuation.resume(result)
            }
        }
    }

private fun buildBrowserUserAgent(): String {
    val osName = System.getProperty("os.name")?.lowercase().orEmpty()
    val platformToken =
        when {
            osName.contains("win") -> "Windows NT 10.0; Win64; x64"
            osName.contains("mac") -> "Macintosh; Intel Mac OS X 10_15_7"
            else -> "X11; Linux x86_64"
        }
    // this works for mac, probably could be fixed for better in the future but im lazy
    if (osName.contains(
            "mac",
        )
    ) {
        return "Mozilla/5.0 (Macintosh; Intel Mac OS X 10.15; rv:150.0) Gecko/20100101 Firefox/150.0"
    }
    return "Mozilla/5.0 ($platformToken) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
}

private fun buildCookieString(
    primaryCookies: List<Cookie>,
    fallbackCookies: List<Cookie>,
): String {
    val cookieByName = LinkedHashMap<String, String>()
    for (cookie in primaryCookies) {
        if (cookie.name.isNotBlank()) {
            cookieByName[cookie.name] = cookie.value
        }
    }
    for (cookie in fallbackCookies) {
        if (cookie.name.isNotBlank() && !cookieByName.containsKey(cookie.name)) {
            cookieByName[cookie.name] = cookie.value
        }
    }
    return cookieByName.entries.joinToString(separator = "; ") { "${it.key}=${it.value}" }
}
