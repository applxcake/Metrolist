/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings

/** Platform device model string (manufacturer + model on Android, "Desktop" on JVM). */
expect fun getDeviceModelString(): String

/** Device name shown to peers until the user picks their own. */
const val DEFAULT_DEVICE_NAME = "My Device"

/**
 * Build the local device's [DeviceInfoPayload], generating + persisting a stable
 * per-install device id if needed.
 */
fun buildLocalDeviceInfo(isActive: Boolean): DeviceInfoPayload {
    val id =
        Settings.shared.deviceConnectDeviceId.ifBlank {
            val generated =
                DeviceCrypto
                    .secureRandomBytes(9)
                    .toBase64()
                    .replace("/", "-")
                    .replace("+", "_")
            Settings.shared.deviceConnectDeviceId = generated
            generated
        }
    val name = Settings.shared.deviceConnectDeviceName.ifBlank { DEFAULT_DEVICE_NAME }
    return DeviceInfoPayload(
        deviceId = id,
        deviceName = name,
        model = getDeviceModelString(),
        isActive = isActive,
    )
}
