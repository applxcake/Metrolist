/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings

expect fun getDeviceModelString(): String

const val DEFAULT_DEVICE_NAME = "My Device"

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
