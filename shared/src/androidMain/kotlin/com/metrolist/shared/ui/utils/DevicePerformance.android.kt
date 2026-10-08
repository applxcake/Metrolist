/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.utils

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private const val LOW_END_TOTAL_MEMORY_BYTES = 4L * 1024 * 1024 * 1024

@Volatile
private var lowEndClassification: Boolean? = null

fun isLowEndDevice(context: Context): Boolean = false
    // lowEndClassification ?: synchronized(DeviceClassificationLock) {
    //     lowEndClassification ?: classifyDevice(context.applicationContext).also { lowEndClassification = it }
    // }

private object DeviceClassificationLock

private fun classifyDevice(context: Context): Boolean {
    val activityManager =
        context.applicationContext
            .getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false

    val memoryInfo = ActivityManager.MemoryInfo()
    activityManager.getMemoryInfo(memoryInfo)
    // The app heap limit can be 192 MB on both entry-level phones and flagships.
    return isLowEndHardware(activityManager.isLowRamDevice, memoryInfo.totalMem)
}

internal fun isLowEndHardware(
    isLowRamDevice: Boolean,
    totalMemoryBytes: Long,
): Boolean = isLowRamDevice || totalMemoryBytes in 1..LOW_END_TOTAL_MEMORY_BYTES

fun shouldReduceVisualEffects(context: Context): Boolean = isLowEndDevice(context)

@Composable
actual fun rememberReduceVisualEffects(): Boolean {
    val context = LocalContext.current
    return shouldReduceVisualEffects(context)
}
