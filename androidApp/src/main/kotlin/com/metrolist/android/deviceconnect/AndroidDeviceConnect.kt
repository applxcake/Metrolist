/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.deviceconnect

import com.metrolist.shared.deviceconnect.DeviceConnectManager

/** Single shared DeviceConnect manager instance for the Android app. */
object AndroidDeviceConnect {
    val manager = DeviceConnectManager()
}
