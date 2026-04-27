package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.metrolist.desktop.ui.components.webViewFactory
import com.multiplatform.webview.jsbridge.rememberWebViewJsBridge
import com.multiplatform.webview.cookie.Cookie
import com.multiplatform.webview.web.LoadingState
import com.multiplatform.webview.web.WebView
import com.multiplatform.webview.web.rememberWebViewNavigator
import com.multiplatform.webview.web.rememberWebViewState
import dev.datlag.kcef.KCEF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

@Composable
fun LoginScreen(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String) -> Unit
) {
    var restartRequired by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(0F) }
    var initialized by remember { mutableStateOf(false) }
    val browserUserAgent = remember { buildBrowserUserAgent() }

    /* TODO: dont actually store the cookies after logging in */
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            KCEF.init(builder = {
                installDir(File("kcef-bundle"))

                progress {
                    onDownloading {
                        downloading = max(it, 0F)
                    }
                    onInitialized {
                        initialized = true
                    }
                }
                settings {
                    cachePath = File("cache").absolutePath
                    persistSessionCookies = true
                    userAgent = browserUserAgent
                    locale = "en-CA"

                }
            }, onError = {
                it?.printStackTrace()
            }, onRestartRequired = {
                restartRequired = true
            })
        }
    }

    if (restartRequired) {
        Text(text = "Restart required.")
    } else {
        if (initialized) {
            webView(onAuthDataExtracted)
        } else {
            Text(text = "Downloading $downloading%")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            KCEF.disposeBlocking()
        }
    }
}

@Composable
fun webView(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String) -> Unit
) {
    val webViewState =
        rememberWebViewState("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
    var hasCompletedLogin by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        webViewState.webSettings.apply {
            isJavaScriptEnabled = true
            customUserAgentString = buildBrowserUserAgent()
        }

        onDispose { }
    }

    val navigator = rememberWebViewNavigator()
    rememberWebViewJsBridge(navigator)

    LaunchedEffect(webViewState) {
        snapshotFlow { webViewState.loadingState }
            .filter { it is LoadingState.Finished }
            .collect {
                if (hasCompletedLogin) return@collect
                val lastLoadedUrl = webViewState.lastLoadedUrl ?: return@collect
                if (!lastLoadedUrl.startsWith("https://music.youtube.com")) return@collect

                val musicCookies = webViewState.cookieManager.getCookies("https://music.youtube.com")
                val youtubeCookies = webViewState.cookieManager.getCookies("https://www.youtube.com")
                val cookieString = buildCookieString(musicCookies, youtubeCookies)

                val visitorData = normalizeJsValue(
                    webViewState.nativeWebView.evaluateJavaScript("window.yt.config_.VISITOR_DATA"),
                )
                val dataSyncId = normalizeJsValue(
                    webViewState.nativeWebView.evaluateJavaScript("window.yt.config_.DATASYNC_ID"),
                ).substringBefore("||")

                if (cookieString.contains("SAPISID") && visitorData.isNotBlank()) {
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
        val text = webViewState.let {
            "${it.pageTitle ?: ""} ${it.loadingState} ${it.lastLoadedUrl ?: ""}"
        }
        Text(text)
        WebView(
            state = webViewState,
            modifier = Modifier.fillMaxSize(),
            navigator = navigator,
            factory = { param -> webViewFactory(param) }
        )
    }
}

private fun normalizeJsValue(value: String?): String {
    val raw = value?.trim()?.trim('"') ?: ""
    return if (raw == "null" || raw == "undefined") "" else raw
}

private fun buildBrowserUserAgent(): String {
    val osName = System.getProperty("os.name")?.lowercase().orEmpty()
    val platformToken = when {
        osName.contains("win") -> "Windows NT 10.0; Win64; x64"
        osName.contains("mac") -> "Macintosh; Intel Mac OS X 10_15_7"
        else -> "X11; Linux x86_64"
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
