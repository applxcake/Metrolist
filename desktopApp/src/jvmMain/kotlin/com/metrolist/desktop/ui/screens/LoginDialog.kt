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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.metrolist.desktop.utils.prepareDesktopWebViewDataDirectory
import com.metrolist.shared.ui.hasAuthCookie
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.clearWebCookies
import io.github.kdroidfilter.webview.cookie.Cookie
import io.github.kdroidfilter.webview.web.LoadingState
import io.github.kdroidfilter.webview.web.WebView
import io.github.kdroidfilter.webview.web.rememberWebViewNavigator
import io.github.kdroidfilter.webview.web.rememberWebViewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun LoginDialog(
    onDismissRequest: () -> Unit,
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit,
) {
    var loginCompleted by remember { mutableStateOf(false) }
    var cleanupRequested by remember { mutableStateOf(false) }
    var cleanupError by remember { mutableStateOf<String?>(null) }
    var cleanupAttempt by remember { mutableStateOf(0) }
    val requestDismiss: () -> Unit = {
        if (loginCompleted) {
            onDismissRequest()
        } else {
            cleanupRequested = true
            cleanupError = null
            cleanupAttempt += 1
        }
    }

    DialogWindow(
        onCloseRequest = requestDismiss,
        title = "Sign In - YouTube Music",
        state = rememberDialogState(width = 600.dp, height = 700.dp),
        visible = true,
    ) {
        if (cleanupRequested) {
            LaunchedEffect(cleanupAttempt) {
                delay(250L)
                val result = withContext(Dispatchers.IO) { runCatching { clearWebCookies() } }
                result.onSuccess { onDismissRequest() }
                result.onFailure {
                    cleanupError = it.message ?: "The WebView login profile could not be removed."
                }
            }
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(12.dp),
            ) {
                Text(if (cleanupError == null) "Clearing the unfinished sign-in session..." else "Sign-in session cleanup failed.")
                cleanupError?.let { Text(it) }
                if (cleanupError != null) {
                    Button(
                        onClick = {
                            cleanupError = null
                            cleanupAttempt++
                        },
                    ) {
                        Text("Retry cleanup")
                    }
                }
            }
        } else {
            WebViewContent(
                onAuthDataExtracted = { cookie, visitorData, dataSyncId, authUser ->
                    loginCompleted = true
                    onAuthDataExtracted(cookie, visitorData, dataSyncId, authUser)
                },
                onDismissRequest = requestDismiss,
            )
        }
    }
}

@Composable
private fun WebViewContent(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String, authUser: String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val webViewDataDirectory =
        remember {
            runCatching { prepareDesktopWebViewDataDirectory().absolutePath }
        }
    webViewDataDirectory.exceptionOrNull()?.let { error ->
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("YouTube login cannot start because its WebView data directory is not writable.")
            Text(error.message ?: error::class.simpleName.orEmpty())
            Button(onClick = onDismissRequest) { Text("Close") }
        }
        return
    }
    val webViewState =
        rememberWebViewState("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com").apply {
            webSettings.desktopWebSettings.dataDirectory = webViewDataDirectory.getOrNull()
            webSettings.customUserAgentString = buildBrowserUserAgent()
        }
    val navigator = rememberWebViewNavigator()
    var hasCompletedLogin by remember { mutableStateOf(false) }
    var completionAttempt by remember { mutableStateOf(0) }

    LaunchedEffect(webViewState, navigator, completionAttempt) {
        snapshotFlow { webViewState.loadingState }
            .filterIsInstance<LoadingState.Finished>()
            .collect {
                if (hasCompletedLogin) return@collect

                val lastLoadedUrl = webViewState.lastLoadedUrl ?: return@collect
                if (!lastLoadedUrl.startsWith("https://music.youtube.com/") && lastLoadedUrl != "https://music.youtube.com") return@collect

                val maxAttempts = 8
                repeat(maxAttempts) { attempt ->
                    if (hasCompletedLogin) return@repeat
                    if (attempt > 0) delay(500L)

                    val urlCookies =
                        try {
                            val musicCookies = webViewState.cookieManager.getCookies("https://music.youtube.com")
                            val youtubeCookies = webViewState.cookieManager.getCookies("https://www.youtube.com")
                            val rootYoutubeCookies = webViewState.cookieManager.getCookies("https://youtube.com")
                            buildCookiePairs(musicCookies, youtubeCookies + rootYoutubeCookies)
                        } catch (e: Exception) {
                            println("Cookie manager failed (${e::class.simpleName})")
                            emptyList()
                        }
                    val nativeCookies =
                        if (OsUtil.isWindows && !hasAuthCookie(buildCookieString(urlCookies))) {
                            readNativeCookiePairs(webViewState.cookieManager)
                        } else {
                            emptyList()
                        }
                    val cookieString = buildCookieString(urlCookies + nativeCookies)
                    val visitorData =
                        normalizeJsValue(
                            evaluateJs(
                                navigator,
                                "(window.yt && window.yt.config_ && window.yt.config_.VISITOR_DATA) || ''",
                            ),
                        ).ifBlank { cookieValue(cookieString, "VISITOR_INFO1_LIVE") }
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

                    if (hasAuthCookie(cookieString) && visitorData.isNotBlank()) {
                        hasCompletedLogin = true
                        onAuthDataExtracted(cookieString, visitorData, dataSyncId, authUser)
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
        Button(
            onClick = { completionAttempt++ },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Text("Complete sign-in")
        }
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

private fun buildCookiePairs(
    primaryCookies: List<Cookie>,
    fallbackCookies: List<Cookie>,
): List<Pair<String, String>> {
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
    return cookieByName.map { it.key to it.value }
}

private fun buildCookieString(cookies: List<Pair<String, String>>): String =
    cookies
        .filter { it.first.isNotBlank() }
        .distinctBy { it.first }
        .joinToString(separator = "; ") { "${it.first}=${it.second}" }

private fun cookieValue(
    cookieString: String,
    name: String,
): String =
    cookieString
        .split(';')
        .asSequence()
        .map(String::trim)
        .firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')
        .orEmpty()

private suspend fun readNativeCookiePairs(cookieManager: Any): List<Pair<String, String>> =
    withContext(Dispatchers.IO) {
        runCatching {
            val panelField = cookieManager.javaClass.getDeclaredField("panel").apply { isAccessible = true }
            val panel = panelField.get(cookieManager) ?: return@runCatching emptyList()
            val cookies = panel.javaClass.getMethod("getCookies").invoke(panel) as? List<*> ?: return@runCatching emptyList()
            cookies.mapNotNull { cookie ->
                cookie ?: return@mapNotNull null
                val name = cookie.javaClass.getMethod("getName").invoke(cookie) as? String ?: return@mapNotNull null
                val value = cookie.javaClass.getMethod("getValue").invoke(cookie) as? String ?: return@mapNotNull null
                name to value
            }
        }.getOrDefault(emptyList())
    }
