/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.extensions

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.runBlocking

private fun parseCookieString(cookie: String): Map<String, String> =
    cookie
        .split("; ")
        .mapNotNull {
            val parts = it.split("=", limit = 2)
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()

fun Context.isSyncEnabled(): Boolean = isUserLoggedIn()

fun Context.isUserLoggedIn(): Boolean =
    runBlocking {
        val cookie = Settings.shared.innerTubeCookie
        "SAPISID" in parseCookieString(cookie) && isInternetConnected()
    }

fun Context.isInternetConnected(): Boolean {
    val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
    return networkCapabilities?.let {
        it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } ?: false
}
