package com.metrolist.shared.youtube.playback

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class AndroidTokenProvider(
    private val context: Context,
) : TokenProvider {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val tokenCache = mutableMapOf<String, Pair<String, Long>>()

    override suspend fun getPoToken(
        identifier: String,
        cookie: String?,
    ): String? {
        val startTime = android.os.SystemClock.elapsedRealtime()
        tokenCache[identifier]?.let { (token, ts) ->
            if (System.currentTimeMillis() - ts < TOKEN_CACHE_TTL_MS) {
                YtLogger.d(TAG, "getPoToken cache hit target=${identifier.poTokenTargetLabel()}")
                return token
            }
        }

        YtLogger.d(TAG, "getPoToken cache miss target=${identifier.poTokenTargetLabel()}")
        val token = extractViaHiddenWebView(identifier, cookie)
        if (token != null) {
            tokenCache[identifier] = token to System.currentTimeMillis()
            YtLogger.d(
                TAG,
                "getPoToken success target=${identifier.poTokenTargetLabel()} elapsed=${android.os.SystemClock.elapsedRealtime() - startTime}ms",
            )
        } else {
            YtLogger.w(
                TAG,
                "getPoToken returned null target=${identifier.poTokenTargetLabel()} elapsed=${android.os.SystemClock.elapsedRealtime() - startTime}ms",
            )
        }
        return token
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applyYoutubeCookieHeader(cookieHeader: String?) {
        if (cookieHeader.isNullOrBlank()) return
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cookieHeader.split(";").forEach { part ->
            val piece = part.trim()
            if (piece.isNotEmpty() && piece.contains("=")) {
                cm.setCookie("https://www.youtube.com", piece)
            }
        }
        cm.flush()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun extractViaHiddenWebView(
        identifier: String,
        cookieHeader: String?,
    ): String? =
        withContext(Dispatchers.Main) {
            val startTime = android.os.SystemClock.elapsedRealtime()
            val targetLabel = identifier.poTokenTargetLabel()
            val pageUrl =
                if (targetLabel == "video") {
                    "https://www.youtube.com/watch?v=$identifier"
                } else {
                    "https://www.youtube.com/watch?v=$SESSION_TOKEN_VIDEO_ID"
                }
            val deferred = CompletableDeferred<String?>()
            var webView: WebView? = null

            val bridge =
                object {
                    @JavascriptInterface
                    fun onPoToken(token: String) {
                        if (deferred.isActive) {
                            deferred.complete(token)
                        }
                    }
                }

            try {
                webView =
                    WebView(context.applicationContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.userAgentString = YouTubeClient.USER_AGENT_WEB
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        applyYoutubeCookieHeader(cookieHeader)
                        addJavascriptInterface(bridge, "AndroidBridge")
                        webViewClient =
                            object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    super.onPageStarted(view, url, favicon)
                                    view?.evaluateJavascript(MONKEY_PATCH_JS, null)
                                }

                                override fun onPageFinished(
                                    view: WebView?,
                                    url: String?,
                                ) {
                                    super.onPageFinished(view, url)
                                    view?.evaluateJavascript(EXTRACT_YTCFG_TOKEN_JS) { result ->
                                        val cleaned = result?.trim('"')?.takeIf { it.isNotBlank() && it != "null" }
                                        if (cleaned != null && deferred.isActive) {
                                            YtLogger.d(TAG, "extractViaHiddenWebView token extracted from ytcfg target=$targetLabel")
                                            deferred.complete(cleaned)
                                        }
                                    }
                                }
                            }
                        loadUrl(pageUrl)
                    }

                withTimeout(WEBVIEW_TIMEOUT_MS) {
                    deferred.await()
                }
            } catch (_: TimeoutCancellationException) {
                YtLogger.w(TAG, "extractViaHiddenWebView timeout target=$targetLabel")
                null
            } catch (e: Exception) {
                YtLogger.e(TAG, "extractViaHiddenWebView failed target=$targetLabel", e)
                null
            } finally {
                YtLogger.d(
                    TAG,
                    "extractViaHiddenWebView cleanup target=$targetLabel elapsed=${android.os.SystemClock.elapsedRealtime() - startTime}ms",
                )
                mainHandler.post {
                    try {
                        webView?.stopLoading()
                        webView?.loadUrl("about:blank")
                        webView?.clearHistory()
                        webView?.removeAllViews()
                        webView?.destroy()
                    } catch (_: Exception) {
                        // ignore cleanup errors
                    }
                }
            }
        }

    private fun String.poTokenTargetLabel(): String =
        if (matches(Regex("^[A-Za-z0-9_-]{11}$"))) "video" else "visitorData"

    companion object {
        private const val TAG = "AndroidTokenProvider"
        private const val TOKEN_CACHE_TTL_MS = 10L * 60 * 1000 // 10 minutes
        private const val WEBVIEW_TIMEOUT_MS = 15_000L
        private const val SESSION_TOKEN_VIDEO_ID = "dQw4w9WgXcQ"

        private const val MONKEY_PATCH_JS = """
            (function(){
                if(window.__metrolist_patch__) return;
                window.__metrolist_patch__ = true;
                const origFetch = window.fetch;
                window.fetch = async function(url, opts){
                    if(typeof url === 'string' && url.includes('/youtubei/v1/player')){
                        try {
                            const body = (opts && opts.body) ? opts.body : '';
                            const json = JSON.parse(body);
                            const token = json.serviceIntegrityDimensions && json.serviceIntegrityDimensions.poToken;
                            if(token) AndroidBridge.onPoToken(token);
                        } catch(e) {}
                    }
                    return origFetch.apply(this, arguments);
                };
                const origOpen = XMLHttpRequest.prototype.open;
                const origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.open = function(method, url){
                    this._url = url;
                    return origOpen.apply(this, arguments);
                };
                XMLHttpRequest.prototype.send = function(body){
                    if(typeof this._url === 'string' && this._url.includes('/youtubei/v1/player')){
                        try {
                            const json = JSON.parse(body);
                            const token = json.serviceIntegrityDimensions && json.serviceIntegrityDimensions.poToken;
                            if(token) AndroidBridge.onPoToken(token);
                        } catch(e) {}
                    }
                    return origSend.apply(this, arguments);
                };
            })();
        """

        private const val EXTRACT_YTCFG_TOKEN_JS = """
            (function(){
                try {
                    var cfg = window.ytcfg && window.ytcfg.data_;
                    if(cfg && cfg.WEB_PLAYER_CONTEXT_CONFIGS){
                        for(var k in cfg.WEB_PLAYER_CONTEXT_CONFIGS){
                            var token = cfg.WEB_PLAYER_CONTEXT_CONFIGS[k].poToken;
                            if(token) return token;
                        }
                    }
                    return null;
                } catch(e){ return null; }
            })();
        """
    }
}
