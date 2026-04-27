package com.metrolist.desktop.ui.components

import com.multiplatform.webview.setting.WebSettings
import com.multiplatform.webview.web.NativeWebView
import com.multiplatform.webview.web.WebContent
import com.multiplatform.webview.web.WebViewFactoryParam
import dev.datlag.kcef.KCEFBrowser
import dev.datlag.kcef.KCEFResourceRequestHandler
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.handler.CefRequestHandler
import org.cef.handler.CefRequestHandlerAdapter
import org.cef.handler.CefResourceRequestHandler
import org.cef.misc.BoolRef
import org.cef.network.CefRequest

internal fun createModifiedRequestHandler(settings: WebSettings): CefRequestHandler {
    return object : CefRequestHandlerAdapter() {
        override fun getResourceRequestHandler(
            browser: CefBrowser?,
            frame: CefFrame?,
            request: CefRequest?,
            isNavigation: Boolean,
            isDownload: Boolean,
            requestInitiator: String?,
            disableDefaultHandling: BoolRef?,
        ): CefResourceRequestHandler {
            return object : KCEFResourceRequestHandler(
                getGlobalDefaultHandler(
                    browser,
                    frame,
                    request,
                    isNavigation,
                    isDownload,
                    requestInitiator,
                    disableDefaultHandling
                ),
            ) {
                override fun onBeforeResourceLoad(
                    browser: CefBrowser?,
                    frame: CefFrame?,
                    request: CefRequest?,
                ): Boolean {
                    if (request != null) {
                        settings.customUserAgentString?.let(request::setUserAgentString)
                    }
                    return super.onBeforeResourceLoad(browser, frame, request)
                }
            }
        }
    }
}

internal fun CefRequest.setUserAgentString(userAgent: String) {
    setHeaderByName("User-Agent", userAgent, true)
}

fun webViewFactory(param: WebViewFactoryParam): NativeWebView =
    when (val content = param.state.content) {
        is WebContent.Url ->
            param.client
                .also {
                    it.addRequestHandler(createModifiedRequestHandler(param.webSettings))
                }.createBrowser(
                    content.url,
                    param.rendering,
                    param.transparent,
                )

        is WebContent.Data ->
            param.client.createBrowser(
                KCEFBrowser.BLANK_URI,
                param.rendering,
                param.transparent,
            )

        is WebContent.File -> {
            param.client
                .also {
                    it.addRequestHandler(createModifiedRequestHandler(param.webSettings))
                }.createBrowser(
                    KCEFBrowser.BLANK_URI,
                    param.rendering,
                    param.transparent,
                )
        }

        else ->
            param.client
                .also {
                    it.addRequestHandler(createModifiedRequestHandler(param.webSettings))
                }.createBrowser(
                    KCEFBrowser.BLANK_URI,
                    param.rendering,
                    param.transparent,
                )
    }