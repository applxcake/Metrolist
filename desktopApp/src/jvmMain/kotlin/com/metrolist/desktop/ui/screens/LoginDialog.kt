/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.metrolist.shared.utils.OsUtil
import io.github.kdroidfilter.webview.cookie.Cookie
import io.github.kdroidfilter.webview.web.LoadingState
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

// TODO: dont actually store the cookies after logging in

@Composable
fun LoginDialog(
    onDismissRequest: () -> Unit,
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = "Login",
        state = rememberDialogState(width = 600.dp, height = 700.dp),
        visible = true,
    ) {
        WebViewContent(onAuthDataExtracted)
    }
}

@Composable
private fun WebViewContent(onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit) {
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
            .filterIsInstance<LoadingState.Finished>()
            .collect {
                if (hasCompletedLogin) return@collect

                val lastLoadedUrl = webViewState.lastLoadedUrl ?: return@collect
                if (!lastLoadedUrl.startsWith("https://music.youtube.com/") && lastLoadedUrl != "https://music.youtube.com") return@collect

                var musicCookies: List<Cookie> = emptyList()
                var youtubeCookies: List<Cookie> = emptyList()
                var rootYoutubeCookies: List<Cookie> = emptyList()
                var hasSapisid = false

                val maxAttempts = if (OsUtil.isWindows) 6 else 2
                for (attempt in 1..maxAttempts) {
                    kotlinx.coroutines.delay(500.milliseconds)

                    try {
                        musicCookies = webViewState.cookieManager.getCookies("https://music.youtube.com")
                        youtubeCookies = webViewState.cookieManager.getCookies("https://www.youtube.com")
                        rootYoutubeCookies = webViewState.cookieManager.getCookies("https://youtube.com")
                    } catch (e: Exception) {
                        println("cookieManager attempt $attempt/$maxAttempts failed: ${e.message}")
                    }

                    hasSapisid =
                        buildCookieString(
                            primaryCookies = musicCookies,
                            fallbackCookies = youtubeCookies + rootYoutubeCookies,
                        ).contains("SAPISID")

                    if (hasSapisid) break
                }

                if (OsUtil.isWindows && !hasSapisid) {
                    try {
                        val iWebView =
                            webViewState.javaClass.getMethod("getWebView").invoke(webViewState)
                                ?: throw Exception("getWebView returned null")
                        val nativeWebView =
                            iWebView.javaClass.getMethod("getNativeWebView").invoke(iWebView)
                                ?: throw Exception("getNativeWebView returned null")
                        val getCookiesForUrl = nativeWebView.javaClass.getMethod("getCookiesForUrl", String::class.java)
                        musicCookies = invokeCookieGetter(getCookiesForUrl, nativeWebView, "https://music.youtube.com")
                        youtubeCookies = invokeCookieGetter(getCookiesForUrl, nativeWebView, "https://www.youtube.com")
                        rootYoutubeCookies = invokeCookieGetter(getCookiesForUrl, nativeWebView, "https://youtube.com")
                    } catch (e: Exception) {
                        println("nativeWebView fallback failed: ${e.message}")
                    }
                }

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
                val authUser =
                    normalizeJsValue(
                        evaluateJs(
                            navigator,
                            "(window.yt && window.yt.config_ && window.yt.config_.SESSION_INDEX) || '0'",
                        ),
                    ).ifBlank { "0" }

                val hasAuth =
                    cookieString.contains("SAPISID=") &&
                        cookieString.contains(Regex("\\bSID=")) &&
                        cookieString.contains("__Secure-3PAPISID=") &&
                        visitorData.isNotBlank()

                val stillValid =
                    cookieString.contains("SAPISID=") &&
                        cookieString.contains(Regex("\\bSID="))

                if (hasAuth && stillValid) {
                    kotlinx.coroutines.delay(100.milliseconds)

                    hasCompletedLogin = true

                    onAuthDataExtracted(
                        cookieString,
                        visitorData,
                        dataSyncId,
                        authUser,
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
    try {
        withTimeoutOrNull(2000L.milliseconds) {
            suspendCancellableCoroutine { continuation ->
                navigator.evaluateJavaScript(script) { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
            }
        } ?: ""
    } catch (e: Exception) {
        ""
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

private fun invokeCookieGetter(
    method: java.lang.reflect.Method,
    target: Any,
    url: String,
): List<Cookie> {
    val result = method.invoke(target, url) as? List<*> ?: return emptyList()
    return result.mapNotNull { item ->
        if (item == null) return@mapNotNull null
        if (item is Cookie) return@mapNotNull item
        try {
            val nameProp = item.javaClass.getMethod("getName").invoke(item) as? String ?: ""
            val valueProp = item.javaClass.getMethod("getValue").invoke(item) as? String ?: ""
            if (nameProp.isNotBlank()) {
                Cookie(name = nameProp, value = valueProp)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}
