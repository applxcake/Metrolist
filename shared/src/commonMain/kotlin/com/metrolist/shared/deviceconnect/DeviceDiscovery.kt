/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * LAN service discovery (mDNS/NSD). The platform actual uses Android NsdManager /
 * desktop JmDNS. The [context] is the platform application context (Android: Context).
 * [onError] is invoked for asynchronous registration/discovery failures so the caller
 * (the manager) can surface them in the in-app debug log.
 */

package com.metrolist.shared.deviceconnect

internal const val DEVICE_CONNECT_DEVICE_ID_TXT_KEY = "deviceId"
internal const val DEVICE_CONNECT_DEVICE_TYPE_TXT_KEY = "deviceType"

internal fun deviceConnectDiscoveryTxtRecords(
    deviceId: String,
    deviceType: DeviceConnectDeviceType,
): Map<String, String> =
    mapOf(
        DEVICE_CONNECT_DEVICE_ID_TXT_KEY to deviceId,
        DEVICE_CONNECT_DEVICE_TYPE_TXT_KEY to deviceType.wireName,
    )

internal fun deviceConnectTypeFromTxtRecord(valueFor: (String) -> String?): DeviceConnectDeviceType =
    DeviceConnectDeviceType.fromWireName(valueFor(DEVICE_CONNECT_DEVICE_TYPE_TXT_KEY))

expect class DeviceDiscoveryController(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
) {
    /** Advertise this device's local server on the LAN. */
    fun registerService(
        deviceId: String,
        port: Int,
        deviceType: DeviceConnectDeviceType = DeviceConnectDeviceType.UNKNOWN,
    )

    fun unregisterService()

    fun startDiscovery(
        onFound: (DiscoveredDevice) -> Unit,
        onLost: (DiscoveredDevice) -> Unit,
    )

    fun stopDiscovery()

    /** Release platform discovery resources after discovery has stopped. */
    fun close()
}

/**
 * A device discovered on the LAN.
 *
 * @param serviceName the mDNS service instance name (unique per device).
 * @param deviceId stable per-install device id (from TXT record).
 * @param deviceName human-readable name when already authorized locally; new peers leave it blank.
 * @param host resolved IPv4 address.
 * @param port resolved port.
 * @param deviceType untrusted device-type hint from the TXT record.
 */
data class DiscoveredDevice(
    val serviceName: String,
    val deviceId: String,
    val deviceName: String,
    val host: String,
    val port: Int,
    val deviceType: DeviceConnectDeviceType = DeviceConnectDeviceType.UNKNOWN,
)
