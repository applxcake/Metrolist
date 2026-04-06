package com.metrolist.music.discord

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.util.Log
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
import java.io.File
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DiscordTokenExtractor"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DiscordLoginDialog(
    onDismiss: () -> Unit,
    onTokenCaptured: (String) -> Unit
) {
    var manualToken by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showInstructions by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val tokenManager = remember { DiscordTokenManager(context) }
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Login to Discord",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }

                Text(
                    text = "If the page stays blank, use the manual input below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                var webViewRef by remember { mutableStateOf<WebView?>(null) }

                AndroidView(
                    factory = { ctx ->
                        val webView = createDiscordWebView(ctx, onTokenCaptured) { error ->
                            errorMessage = error
                        }
                        webViewRef = webView
                        webView
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Or paste your token manually",
                        style = MaterialTheme.typography.labelLarge
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Open Discord Desktop → Ctrl+Shift+I → Application → Local Storage → token",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = manualToken,
                        onValueChange = { manualToken = it },
                        label = { Text("Paste token here") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = errorMessage != null,
                        supportingText = {
                            errorMessage?.let { Text(it) }
                        },
                        trailingIcon = {
                            TextButton(onClick = {
                                try {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                                    if (!text.isNullOrBlank()) {
                                        manualToken = text
                                    }
                                } catch (_: Exception) {
                                }
                            }) {
                                Text("Paste")
                            }
                        }
                    )

                    Spacer(Modifier.height(8.dp))

                    TextButton(onClick = { showInstructions = !showInstructions }) {
                        Text(
                            text = if (showInstructions) "Hide detailed instructions" else "How to get my token?",
                            textDecoration = TextDecoration.Underline
                        )
                    }

                    if (showInstructions) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                listOf(
                                    "1. Open Discord on desktop and log in",
                                    "2. Press Ctrl+Shift+I (or Cmd+Option+I on Mac)",
                                    "3. Click the 'Application' tab in DevTools",
                                    "4. Expand 'Local Storage' → 'https://discord.com'",
                                    "5. Find the 'token' key and copy its value",
                                    "6. Paste it in the field above"
                                ).forEach { step ->
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.com/login"))
                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Open Discord in Browser")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = {
                            val cleaned = manualToken.trim().removeSurrounding("\"")
                            if (cleaned.isBlank()) {
                                errorMessage = "Token cannot be empty"
                                return@Button
                            }
                            if (!DiscordTokenManager.hasBasicTokenStructure(cleaned)) {
                                errorMessage = "Invalid token format"
                                return@Button
                            }
                            isVerifying = true
                            errorMessage = null
                            scope.launch(Dispatchers.IO) {
                                val result = tokenManager.verifyToken(cleaned)
                                withContext(Dispatchers.Main) {
                                    isVerifying = false
                                    when (result) {
                                        is TokenValidationResult.Valid -> {
                                            onTokenCaptured(cleaned)
                                        }
                                        is TokenValidationResult.Invalid -> {
                                            errorMessage = "Invalid token (rejected by Discord)"
                                        }
                                        is TokenValidationResult.RateLimited -> {
                                            errorMessage = "Rate limited. Try again in a moment."
                                        }
                                        is TokenValidationResult.NoInternet -> {
                                            errorMessage = "No internet connection"
                                        }
                                        is TokenValidationResult.UnknownError -> {
                                            errorMessage = "Verification failed (code: ${result.code})" +
                                                result.message?.let { " - $it" }.orEmpty()
                                        }
                                        is TokenValidationResult.InvalidFormat -> {
                                            errorMessage = "Invalid token format"
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = manualToken.isNotBlank() && !isVerifying
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save Token")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createDiscordWebView(
    context: Context,
    onTokenCaptured: (String) -> Unit,
    onError: (String) -> Unit
): WebView {
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
    try {
        WebStorage.getInstance().deleteAllData()
    } catch (_: Exception) {
    }

    val webView = WebView(context).apply {
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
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
        settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        addJavascriptInterface(
            object {
                @android.webkit.JavascriptInterface
                fun onTokenCaptured(token: String) {
                    val cleaned = token.trim().removeSurrounding("\"")
                    Log.d(TAG, "Token captured via JS, length: ${cleaned.length}")
                    if (DiscordTokenManager.hasBasicTokenStructure(cleaned)) {
                        post { onTokenCaptured(cleaned) }
                    } else {
                        post { onError("Invalid token format") }
                    }
                }
            },
            "Android"
        )

        webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onConsoleMessage(cm: android.webkit.ConsoleMessage?): Boolean {
                cm?.let { Log.d(TAG, "WebView Console: ${it.message()}") }
                return true
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                Log.d(TAG, "Navigating to: $url")
                if (url.contains("/app") || url.contains("/channels")) {
                    injectTokenScript(view)
                }
                return false
            }

            override fun onPageFinished(view: WebView, url: String?) {
                Log.d(TAG, "Page finished: $url")
                if (url?.contains("/app") == true || url?.contains("/channels") == true) {
                    injectTokenScript(view)
                }
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                Log.w(TAG, "SSL error: ${error.primaryError} for ${error.url}")
                handler.cancel()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    Log.e(TAG, "WebView error ${error.errorCode}: ${error.description} at ${request.url}")
                }
            }

            private fun injectTokenScript(view: WebView) {
                val script = """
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
