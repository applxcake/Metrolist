package com.metrolist.android.discord

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import timber.log.Timber

private const val TAG = "DiscordTokenExtractor"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DiscordLoginDialog(
    onDismiss: () -> Unit,
    onTokenCaptured: (String) -> Unit,
) {
    val context = LocalContext.current
    val tokenManager = remember { DiscordTokenManager(context) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Login to Discord",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }

                var webViewRef by remember { mutableStateOf<WebView?>(null) }

                AndroidView(
                    factory = { ctx ->
                        val webView =
                            createDiscordWebView(
                                ctx,
                                onTokenCaptured,
                                { _ -> },
                            )
                        webViewRef = webView
                        webView
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                )

                DisposableEffect(Unit) {
                    onDispose {
                        try {
                            webViewRef?.stopLoading()
                            webViewRef?.clearHistory()
                            webViewRef?.clearCache(true)
                            webViewRef?.removeJavascriptInterface("Android")
                            webViewRef?.destroy()
                        } catch (_: Exception) {
                        }
                        CookieManager.getInstance().removeAllCookies(null)
                        CookieManager.getInstance().flush()
                        try {
                            WebStorage.getInstance().deleteAllData()
                        } catch (_: Exception) {
                        }
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier.navigationBarsPadding().padding(16.dp),
                ) {
                    Text(
                        text = "If the page stays blank, cancel and use the token input option in settings instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(16.dp))

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createDiscordWebView(
    context: Context,
    onTokenCaptured: (String) -> Unit,
    onError: (String) -> Unit,
): WebView {
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
    try {
        WebStorage.getInstance().deleteAllData()
    } catch (_: Exception) {
    }

    val webView =
        WebView(context).apply {
            layoutParams =
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )

            clearCache(true)
            clearHistory()
            clearFormData()

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(false)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.userAgentString =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

            addJavascriptInterface(
                object {
                    @android.webkit.JavascriptInterface
                    fun onTokenCaptured(token: String) {
                        val cleaned = token.trim().removeSurrounding("\"")
                        if (DiscordTokenManager.hasBasicTokenStructure(cleaned)) {
                            post { onTokenCaptured(cleaned) }
                        } else {
                            post { onError("Invalid token format") }
                        }
                    }
                },
                "Android",
            )

            webChromeClient =
                object : android.webkit.WebChromeClient() {
                    override fun onConsoleMessage(cm: android.webkit.ConsoleMessage?): Boolean {
                        cm?.let { Timber.tag(TAG).d("WebView Console: ${it.message()}") }
                        return true
                    }
                }

            webViewClient =
                object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        val url = request.url.toString()
                        Timber.tag(TAG).d("Navigating to: $url")
                        if (url.contains("/app") || url.contains("/channels")) {
                            injectTokenScript(view)
                        }
                        return false
                    }

                    override fun onPageFinished(
                        view: WebView,
                        url: String?,
                    ) {
                        Timber.tag(TAG).d("Page finished: $url")
                        if (url?.contains("/app") == true || url?.contains("/channels") == true) {
                            injectTokenScript(view)
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView,
                        handler: SslErrorHandler,
                        error: SslError,
                    ) {
                        Timber.tag(TAG).w("SSL error: ${error.primaryError} for ${error.url}")
                        handler.cancel()
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame) {
                            Timber.tag(TAG).e("WebView error ${error.errorCode}: ${error.description} at ${request.url}")
                        }
                    }

                    private fun injectTokenScript(view: WebView) {
                        val script =
                            """
                            (function() {
                                try {
                                    var token = localStorage.getItem('token');
                                    if (token) {
                                        token = token.replace(/^"|"$/g, '');
                                        Android.onTokenCaptured(token);
                                        return;
                                    }
                                } catch(e) { console.log('Token check failed: ' + e); }

                                var origOpen = XMLHttpRequest.prototype.open;
                                var origSetHeader = XMLHttpRequest.prototype.setRequestHeader;

                                XMLHttpRequest.prototype.open = function() {
                                    this._method = arguments[0];
                                    origOpen.apply(this, arguments);
                                };

                                XMLHttpRequest.prototype.setRequestHeader = function(header, value) {
                                    if (header.toLowerCase() === 'authorization') {
                                        Android.onTokenCaptured(value);
                                    }
                                    origSetHeader.apply(this, arguments);
                                };
                            })();
                            """.trimIndent()
                        view.evaluateJavascript(script, null)
                    }
                }

            loadUrl("https://discord.com/login")
        }
    return webView
}
