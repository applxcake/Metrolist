package com.metrolist.shared.utils

import platform.Foundation.NSHTTPCookie
import platform.Foundation.NSHTTPCookieStorage

actual fun clearWebCookies() {
    val cookieStorage = NSHTTPCookieStorage.sharedHTTPCookieStorage
    cookieStorage.cookies?.filterIsInstance<NSHTTPCookie>()?.forEach {
        cookieStorage.deleteCookie(it)
    }
}
