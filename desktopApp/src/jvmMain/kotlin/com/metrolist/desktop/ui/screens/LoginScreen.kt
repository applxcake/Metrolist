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
                    userAgent =
                        "Mozilla/5.0 (X11; Linux x86_64; rv:149.0) Gecko/20100101 Firefox/149.0"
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

    DisposableEffect(Unit) {
        webViewState.webSettings.apply {
            isJavaScriptEnabled = true
            customUserAgentString =
                "Mozilla/5.0 (X11; Linux x86_64; rv:149.0) Gecko/20100101 Firefox/149.0"
        }

        onDispose { }
    }

    var syncId: String?
    var visitorData: String?
    val navigator = rememberWebViewNavigator()
    rememberWebViewJsBridge(navigator)

    LaunchedEffect(webViewState.lastLoadedUrl?.contains("https://music.youtube.com")) {
        snapshotFlow { webViewState.loadingState }
            .filter { it is LoadingState.Finished }
            .collect {
                val chocolateChipCookies = webViewState.cookieManager.getCookies("https://music.youtube.com")

                visitorData = webViewState.nativeWebView.evaluateJavaScript("window.yt.config_.VISITOR_DATA") ?: ""
                syncId = webViewState.nativeWebView.evaluateJavaScript("window.yt.config_.DATASYNC_ID") ?: ""

                /* TODO: remove these test logs once login is actually implemented properly */
                println(
                    chocolateChipCookies.filter { it.name.contains("\\b(__Secure|APISID|HSID|LOGIN_INFO|PREF|SID|SIDCC|SOCS|SSID|VISITOR_PRIVACY_METADATA)\\b".toRegex()) }
                        .joinToString(separator = "; ") { "${it.name}=${it.value}" }
                )

                println(
                    visitorData
                )

                println(
                    syncId
                )

                onAuthDataExtracted(
                    chocolateChipCookies.filter { it.name.contains("\\b(__Secure|APISID|HSID|LOGIN_INFO|PREF|SID|SIDCC|SOCS|SSID|VISITOR_PRIVACY_METADATA)\\b".toRegex()) }
                        .joinToString(separator = "; ") { "${it.name}=${it.value}" },
                    visitorData,
                    syncId
                )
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