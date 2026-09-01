package com.metrolist.shared.utils

import android.content.Intent
import android.os.PowerManager
import androidx.core.content.getSystemService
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

actual fun getDeviceDisplayMaxVideoHeight(): Int {
    val context = runCatching { AndroidContextProvider.applicationContext }.getOrNull() ?: return DEFAULT_MAX_VIDEO_HEIGHT

    val isPowerSave =
        runCatching {
            context.getSystemService<PowerManager>()?.isPowerSaveMode == true
        }.getOrDefault(false)
    if (isPowerSave) return POWER_SAVE_MAX_VIDEO_HEIGHT

    val displayMetrics = context.resources.displayMetrics
    val maxDim = maxOf(displayMetrics.widthPixels, displayMetrics.heightPixels)
    val minDim = minOf(displayMetrics.widthPixels, displayMetrics.heightPixels)

    return when {
        maxDim >= 3840 || minDim >= 2160 -> 2160
        maxDim >= 2560 || minDim >= 1440 -> 1440
        maxDim >= 1920 || minDim >= 1080 -> 1080
        maxDim >= 1280 || minDim >= 720 -> 720
        else -> 480
    }
}

private const val DEFAULT_MAX_VIDEO_HEIGHT = 1080
private const val POWER_SAVE_MAX_VIDEO_HEIGHT = 720

actual val isPullToRefreshSupported: Boolean = true
