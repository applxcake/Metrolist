package com.metrolist.android.playlistimport

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.android.R
import com.metrolist.shared.tidalimport.TidalImportManager
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.BlockScreenshots
import timber.log.Timber

private const val TAG = "TidalImport"
private const val TIDAL_URL = "https://listen.tidal.com"
private const val TIDAL_LOGIN_URL = "https://listen.tidal.com/login"

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TidalLoginScreen(
    isAuthenticating: Boolean,
    authenticationError: String?,
    onClearAuthenticationError: () -> Unit,
    onSessionAuthenticated: (sessionId: String, userId: String) -> Unit,
    onNavigateBack: () -> Unit,
) {
    BlockScreenshots()
    val resources = LocalResources.current
    val currentOnSessionAuthenticated by rememberUpdatedState(onSessionAuthenticated)
    var webView by remember { mutableStateOf<WebView?>(null) }
    var isPageLoading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var submittedSessionId by remember { mutableStateOf<String?>(null) }

    fun submitCredentialsIfAvailable() {
        val cookieHeader = CookieManager.getInstance().getCookie(TIDAL_URL) ?: return
        val (sessionId, userId) = TidalImportManager.extractSessionCredentials(cookieHeader) ?: return
        if (sessionId == submittedSessionId) return
        submittedSessionId = sessionId
        Timber.tag(TAG).i("Tidal WebView session credentials detected")
        currentOnSessionAuthenticated(sessionId, userId)
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                removeAllViews()
                destroy()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.import_connect_tidal_account)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { paddingValues ->
        Box(Modifier.fillMaxSize().padding(paddingValues)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { webViewContext ->
                    WebView(webViewContext).apply webView@{
                        webView = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(this@webView, true)
                        }
                        webViewClient =
                            object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    isPageLoading = true
                                    pageError = null
                                    submitCredentialsIfAvailable()
                                }

                                override fun onPageFinished(
                                    view: WebView,
                                    url: String?,
                                ) {
                                    isPageLoading = false
                                    submitCredentialsIfAvailable()
                                }

                                override fun onLoadResource(
                                    view: WebView?,
                                    url: String?,
                                ) {
                                    super.onLoadResource(view, url)
                                    submitCredentialsIfAvailable()
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: WebResourceError,
                                ) {
                                    if (!request.isForMainFrame) return
                                    isPageLoading = false
                                    pageError = resources.getString(R.string.tidal_login_failed)
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean = request.isForMainFrame && request.url.scheme !in setOf("http", "https")
                            }
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            allowFileAccess = false
                            allowContentAccess = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                            userAgentString =
                                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        }
                        webChromeClient = WebChromeClient()
                        loadUrl(TIDAL_LOGIN_URL)
                    }
                },
            )
            if ((isPageLoading || isAuthenticating) && pageError == null && authenticationError == null) {
                ContainedLoadingIndicator(Modifier.align(Alignment.Center))
            }
            (authenticationError ?: pageError)?.let { error ->
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(text = error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                        Button(
                            onClick = {
                                submittedSessionId = null
                                pageError = null
                                onClearAuthenticationError()
                                webView?.reload()
                            },
                            modifier = Modifier.padding(top = 16.dp),
                        ) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            }
        }
    }

    BackHandler {
        if (webView?.canGoBack() == true && authenticationError == null && pageError == null) {
            webView?.goBack()
        } else {
            onNavigateBack()
        }
    }
}
