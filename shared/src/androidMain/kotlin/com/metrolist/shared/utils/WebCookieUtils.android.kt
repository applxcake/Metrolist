package com.metrolist.shared.utils

import android.webkit.CookieManager
import android.webkit.WebStorage

actual fun clearWebCookies() {
    CookieManager.getInstance().removeAllCookies(null)
    CookieManager.getInstance().flush()
    try {
        WebStorage.getInstance().deleteAllData()
    } catch (_: Exception) {
    }
}
