package com.metrolist.shared.utils

import platform.Foundation.NSLocale
import platform.Foundation.NSURL
import platform.Foundation.currentLocale
import platform.UIKit.UIApplication

actual fun restartApp() {}

actual fun getUrlHost(url: String): String? =
    NSURL.URLWithString(url)?.host

actual fun getDeviceDisplayMaxVideoHeight(): Int = 1080

actual val isPullToRefreshSupported: Boolean = true

actual fun openUrl(url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(nsUrl)
}

actual fun getSystemLanguage(): String =
    NSLocale.currentLocale.languageCode.orEmpty()
