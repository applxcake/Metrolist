package com.metrolist.desktop.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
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
    var startWebView by remember { mutableStateOf(false) }

    var visible by remember {
        mutableStateOf(true)
    }

    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Additional resources may need to be downloaded",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Metrolist Desktop needs to start Kotlin implementation of CEF\n(Chrome Embedded Framework) in order to display the Login webview.\n\nThis may start to download if you haven't downloaded it earlier\nand take up some data.",
                fontSize = 16.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Continue?",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Button(
                onClick = {
                    visible = false
                    startWebView = true
                }
            ) {
                Text("Start WebView/CEF")
            }
        }
    }

    if (startWebView) {
        KCEFInit(onAuthDataExtracted)
    }
}

@Composable
fun KCEFInit(
    onAuthDataExtracted: (cookie: String, visitorData: String, dataSyncId: String) -> Unit
) {
    var downloading by remember { mutableStateOf(0) }
    var initialized by remember { mutableStateOf(false) }
    val browserUserAgent = remember { buildBrowserUserAgent() }
    var progressText by remember { mutableStateOf("Starting the webview...") }

    /* TODO: dont actually store the cookies after logging in */
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            KCEF.init(builder = {
                installDir(File("kcef-bundle"))

                progress {
                    onDownloading {
                        progressText = "Downloading the webview, progress: ${downloading}%"
                        downloading = max(it.toInt(), 0)
                    }
                    onInitialized {
                        initialized = true
                    }
                }
                settings {
                    userAgent = browserUserAgent
                    locale = "en-CA"
                }
            }, onError = {
                it?.printStackTrace()
            }, onRestartRequired = {
                progressText = "Please restart to continue."
            })
        }
    }

    when {
        !initialized -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(progressText, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))

                LinearProgressIndicator()
            }
        }

        initialized -> {
            webView(onAuthDataExtracted)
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
        WebView(
            state = webViewState,
            modifier = Modifier.fillMaxSize(),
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
