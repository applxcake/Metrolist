package com.metrolist.shared.utils

import android.content.Intent
import com.metrolist.shared.youtube.playback.AndroidContextProvider

actual fun restartApp() {
    val context = AndroidContextProvider.applicationContext
    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(launchIntent)
}

actual fun getUrlHost(url: String): String? =
    android.net.Uri
        .parse(url)
        .host
