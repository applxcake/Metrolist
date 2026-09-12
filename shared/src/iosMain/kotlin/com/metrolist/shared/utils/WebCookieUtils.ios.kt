package com.metrolist.shared.utils

import platform.Foundation.NSHTTPCookie
import platform.Foundation.NSHTTPCookieStorage
import platform.WebKit.WKWebsiteDataStore

actual fun clearWebCookies() {
    val cookieStorage = NSHTTPCookieStorage.sharedHTTPCookieStorage
    cookieStorage.cookies?.filterIsInstance<NSHTTPCookie>()?.forEach(cookieStorage::deleteCookie)
    WKWebsiteDataStore.defaultDataStore().httpCookieStore.apply {
        getAllCookies { cookies -> cookies.orEmpty().filterIsInstance<NSHTTPCookie>().forEach { deleteCookie(it, null) } }
    }
}
