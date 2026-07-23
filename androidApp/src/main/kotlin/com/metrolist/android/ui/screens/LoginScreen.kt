package com.metrolist.android.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.metrolist.android.LocalIsTv
import com.metrolist.android.R
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.BlockScreenshots
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginScreen(
    onNavigateBack: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
) {
    BlockScreenshots()

    val context = LocalContext.current
    val resources = LocalResources.current
    val authManager = AuthManager()
    val coroutineScope = rememberCoroutineScope()
    var hasCompletedLogin by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val isTv = LocalIsTv.current
    var tvWarningAccepted by remember { mutableStateOf(!isTv) }

    val jsInterface = remember { LoginJsInterface() }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sign_in_to_youtube_music)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
            )
        },
    ) { paddingValues ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
        ) {
            if (tvWarningAccepted) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { webViewContext ->
                        WebView(webViewContext).apply {
                            webViewRef = this
                            webViewClient =
                                object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?,
                                    ) {
                                        super.onPageStarted(view, url, favicon)
                                        isLoading = true
                                    }

                                    override fun onPageFinished(
                                        view: WebView,
                                        url: String?,
                                    ) {
                                        isLoading = false
                                        val pageUri = url?.toUri()
                                        if (
                                            pageUri?.scheme == "https" &&
                                            pageUri.host == "music.youtube.com" &&
                                            !hasCompletedLogin
                                        ) {
                                            hasCompletedLogin = true

                                            val cookie = CookieManager.getInstance().getCookie(url)

                                            val visitorDataDeferred = CompletableDeferred<String?>()
                                            val dataSyncIdDeferred = CompletableDeferred<String?>()
                                            val authUserDeferred = CompletableDeferred<String?>()

                                            jsInterface.onVisitorDataReceived = { vData ->
                                                if (!visitorDataDeferred.isCompleted) {
                                                    visitorDataDeferred.complete(vData)
                                                }
                                            }
                                            jsInterface.onDataSyncIdReceived = { dSyncId ->
                                                if (!dataSyncIdDeferred.isCompleted) {
                                                    dataSyncIdDeferred.complete(dSyncId)
                                                }
                                            }
                                            jsInterface.onAuthUserReceived = { authUser ->
                                                if (!authUserDeferred.isCompleted) {
                                                    authUserDeferred.complete(authUser)
                                                }
                                            }

                                            loadUrl("javascript:Android.onRetrieveVisitorData(window.yt.config_.VISITOR_DATA)")
                                            loadUrl("javascript:Android.onRetrieveDataSyncId(window.yt.config_.DATASYNC_ID)")
                                            loadUrl("javascript:Android.onRetrieveAuthUser(window.yt.config_.SESSION_INDEX)")

                                            coroutineScope.launch {
                                                val visitorData = visitorDataDeferred.await() ?: ""
                                                val dataSyncId = (dataSyncIdDeferred.await() ?: "").substringBefore("||")
                                                val authUser = authUserDeferred.await() ?: "0"

                                                if (cookie.isNullOrEmpty() || visitorData.isEmpty()) {
                                                    errorMessage = resources.getString(R.string.authentication_data_extraction_failed)
                                                    hasCompletedLogin = false
                                                    return@launch
                                                }

                                                try {
                                                    authManager.saveCredentials(
                                                        cookie = cookie,
                                                        visitorData = visitorData,
                                                        dataSyncId = dataSyncId,
                                                        accountInfo = AccountInfo("", null, null, null),
                                                        authUser = authUser,
                                                    )

                                                    authManager.fetchAndSaveAccountInfo()

                                                    delay(300.milliseconds)

                                                    webViewRef?.apply {
                                                        stopLoading()
                                                        clearHistory()
                                                        clearCache(true)
                                                        clearFormData()
                                                    }

                                                    context.packageManager
                                                        .getLaunchIntentForPackage(context.packageName)
                                                        ?.apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                                        }?.let(context::startActivitySafely)
                                                } catch (e: Exception) {
                                                    errorMessage = resources.getString(R.string.login_failed_with_error, e.message)
                                                    hasCompletedLogin = false
                                                }
                                            }
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView,
                                        request: android.webkit.WebResourceRequest?,
                                        error: android.webkit.WebResourceError,
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        android.util.Log.e(
                                            "LoginScreen",
                                            "WebView error: ${error.description} (${error.errorCode}) for ${request?.url?.host}",
                                        )
                                        errorMessage = resources.getString(R.string.page_load_failed_with_error, error.description)
                                        isLoading = false
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView,
                                        request: android.webkit.WebResourceRequest,
                                    ): Boolean {
                                        if (!request.isForMainFrame) return false
                                        return handleNavigation(request.url)
                                    }

                                    @Deprecated("Used for Android 6 WebView")
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView,
                                        url: String,
                                    ): Boolean = handleNavigation(url.toUri())

                                    private fun handleNavigation(uri: android.net.Uri): Boolean {
                                        val host = uri.host.orEmpty().lowercase()
                                        val trusted =
                                            uri.scheme == "https" &&
                                                (
                                                    host == "google.com" ||
                                                        host.endsWith(".google.com") ||
                                                        host == "youtube.com" ||
                                                        host.endsWith(".youtube.com")
                                                )
                                        if (trusted) return false
                                        if (uri.scheme == "http" || uri.scheme == "https") {
                                            webViewContext.startActivitySafely(Intent(Intent.ACTION_VIEW, uri))
                                        }
                                        return true
                                    }
                                }
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                allowFileAccess = false
                                allowContentAccess = false
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                cacheMode = WebSettings.LOAD_DEFAULT
                                userAgentString = WebSettings.getDefaultUserAgent(webViewContext)
                            }
                            webChromeClient = WebChromeClient()
                            addJavascriptInterface(jsInterface, "Android")
                            isLoading = true
                            loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
                        }
                    },
                )
            }

            if (!tvWarningAccepted) {
                AlertDialog(
                    onDismissRequest = onNavigateBack,
                    title = { Text(stringResource(R.string.sign_in_on_tv)) },
                    text = { Text(stringResource(R.string.tv_sign_in_warning)) },
                    dismissButton = {
                        Row {
                            TextButton(
                                onClick = onNavigateToTokenLogin,
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
                            ) { Text(stringResource(R.string.token_login)) }
                            TextButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
                            ) { Text(stringResource(R.string.cancel)) }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                tvWarningAccepted = true
                            },
                            modifier =
                                Modifier.tvFocusHighlight(
                                    RoundedCornerShape(100.dp),
                                ),
                        ) { Text(stringResource(R.string.continue_action)) }
                    },
                )
            }

            if (tvWarningAccepted && isLoading) {
                ContainedLoadingIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            errorMessage?.let { error ->
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(
                        onClick = {
                            errorMessage = null
                            hasCompletedLogin = false
                            webViewRef?.reload()
                        },
                        modifier = Modifier.padding(top = 16.dp),
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }
    }

    BackHandler(enabled = webViewRef?.canGoBack() == true && errorMessage == null) {
        webViewRef?.goBack()
    }
}

class LoginJsInterface {
    var onVisitorDataReceived: ((String?) -> Unit)? = null
    var onDataSyncIdReceived: ((String?) -> Unit)? = null
    var onAuthUserReceived: ((String?) -> Unit)? = null

    @JavascriptInterface
    fun onRetrieveVisitorData(newVisitorData: String?) {
        onVisitorDataReceived?.invoke(newVisitorData)
    }

    @JavascriptInterface
    fun onRetrieveDataSyncId(newDataSyncId: String?) {
        onDataSyncIdReceived?.invoke(newDataSyncId)
    }

    @JavascriptInterface
    fun onRetrieveAuthUser(newAuthUser: String?) {
        onAuthUserReceived?.invoke(newAuthUser)
    }
}
