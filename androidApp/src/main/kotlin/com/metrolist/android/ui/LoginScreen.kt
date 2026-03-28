package com.metrolist.android.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.android.constants.AccountChannelHandleKey
import com.metrolist.android.constants.AccountEmailKey
import com.metrolist.android.constants.AccountNameKey
import com.metrolist.android.constants.DataSyncIdKey
import com.metrolist.android.constants.InnerTubeCookieKey
import com.metrolist.android.constants.VisitorDataKey
import com.metrolist.music.utils.rememberPreference
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var visitorData by rememberPreference(VisitorDataKey, "")
    var dataSyncId by rememberPreference(DataSyncIdKey, "")
    var innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    var accountName by rememberPreference(AccountNameKey, "")
    var accountEmail by rememberPreference(AccountEmailKey, "")
    var accountChannelHandle by rememberPreference(AccountChannelHandleKey, "")
    var hasCompletedLogin by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }

    var webView: WebView? = null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign in to YouTube Music") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { webViewContext ->
                    WebView(webViewContext).apply {
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String?) {
                                isLoading = false
                                loadUrl("javascript:Android.onRetrieveVisitorData(window.yt.config_.VISITOR_DATA)")
                                loadUrl("javascript:Android.onRetrieveDataSyncId(window.yt.config_.DATASYNC_ID)")

                                if (url?.startsWith("https://music.youtube.com") == true && !hasCompletedLogin) {
                                    innerTubeCookie = CookieManager.getInstance().getCookie(url)
                                    hasCompletedLogin = true

                                    coroutineScope.launch {
                                        // Small delay to ensure preferences are saved
                                        delay(500)

                                        // Initialize YouTube repository with new authentication data
                                        val repository = GlobalYouTubeRepository.instance
                                        val innerTube = GlobalInnerTube.instance
                                        repository.setCookie(innerTubeCookie)
                                        innerTube.dataSyncId = dataSyncId
                                        innerTube.visitorData = visitorData

                                        repository.getAccountInfo()?.let { info ->
                                            accountName = info.name
                                            accountEmail = info.email ?: ""
                                            accountChannelHandle = info.channelHandle ?: ""

                                            // Clean up WebView
                                            webView?.apply {
                                                stopLoading()
                                                clearHistory()
                                                clearCache(true)
                                                clearFormData()
                                            }

                                            // Restart app to apply login state throughout
                                            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                            intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                            context.startActivity(intent)
                                            Runtime.getRuntime().exit(0)
                                        } ?: run {
                                            hasCompletedLogin = false // Allow retry
                                        }
                                    }
                                }
                            }
                        }
                        settings.apply {
                            javaScriptEnabled = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onRetrieveVisitorData(newVisitorData: String?) {
                                if (newVisitorData != null) {
                                    visitorData = newVisitorData
                                }
                            }
                            @JavascriptInterface
                            fun onRetrieveDataSyncId(newDataSyncId: String?) {
                                if (newDataSyncId != null) {
                                    dataSyncId = newDataSyncId.substringBefore("||")
                                }
                            }
                        }, "Android")
                        webView = this
                        isLoading = true
                        loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
                    }
                }
            )

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }
}
