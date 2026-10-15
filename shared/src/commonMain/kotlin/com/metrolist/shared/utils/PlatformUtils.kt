package com.metrolist.shared.utils

expect fun restartApp()

expect fun getUrlHost(url: String): String?

expect fun getDeviceDisplayMaxVideoHeight(): Int

expect val isPullToRefreshSupported: Boolean

expect val isDesktop: Boolean

expect fun openUrl(url: String)

/** Returns false if the platform cannot hand the URL to a browser. */
expect fun tryOpenUrl(url: String): Boolean

expect fun getSystemLanguage(): String

expect fun getAppArchitecture(): String
