package com.metrolist.shared.utils

actual fun clearWebCookies() {
    // Desktop WebView (io.github.kdroidfilter.webview) uses in-memory cookies;
    // no persistent system cookie store to clear.
}
