/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.utils

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private const val LOW_END_MEMORY_CLASS_MB = 192

fun isLowEndDevice(context: Context): Boolean {
    val activityManager =
        context.applicationContext
            .getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false

    return activityManager.isLowRamDevice || activityManager.memoryClass <= LOW_END_MEMORY_CLASS_MB
}

fun shouldReduceVisualEffects(context: Context): Boolean = isLowEndDevice(context)

@Composable
actual fun rememberReduceVisualEffects(): Boolean {
    val context = LocalContext.current
    return remember(context) { shouldReduceVisualEffects(context) }
}
