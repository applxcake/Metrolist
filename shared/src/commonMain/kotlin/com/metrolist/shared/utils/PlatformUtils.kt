package com.metrolist.shared.utils

expect fun restartApp()

expect fun getUrlHost(url: String): String?

expect fun getDeviceDisplayMaxVideoHeight(): Int

expect val isPullToRefreshSupported: Boolean

expect fun openUrl(url: String)

expect fun getSystemLanguage(): String
