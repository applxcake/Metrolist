/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.deviceconnect

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.metrolist.shared.deviceconnect.DeviceConnectManager

/** Single shared DeviceConnect manager instance for the Android app. */
object AndroidDeviceConnect {
    val manager = DeviceConnectManager()

    internal fun requiredLocalNetworkPermission(): String? = deviceConnectLocalNetworkPermission(Build.VERSION.SDK_INT)

    internal fun canUseLocalNetwork(context: Context): Boolean =
        requiredLocalNetworkPermission()?.let { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        } ?: true
}

internal fun deviceConnectLocalNetworkPermission(sdkInt: Int): String? = Manifest.permission.ACCESS_LOCAL_NETWORK.takeIf { sdkInt >= 37 }
