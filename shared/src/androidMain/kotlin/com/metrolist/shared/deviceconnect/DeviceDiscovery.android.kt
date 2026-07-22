/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * LAN discovery via Android NsdManager. The local service advertises the device id
 * and name in TXT records so peers can match without exchanging secrets.
 */

package com.metrolist.shared.deviceconnect

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log

actual class DeviceDiscoveryController actual constructor(
    context: Any,
) {
    private val ctx = context as Context
    private val nsd = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val localDeviceId = Settings_shared.deviceConnectDeviceId
    private val byName = mutableMapOf<String, DiscoveredDevice>()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    actual fun registerService(
        instanceName: String,
        port: Int,
    ) {
        val info =
            NsdServiceInfo().apply {
                serviceName = "metrolist-$instanceName"
                serviceType = DeviceConnectManager.SERVICE_TYPE
                setPort(port)
                setAttribute("deviceId", localDeviceId)
                setAttribute("deviceName", Settings_shared.deviceConnectDeviceName.ifBlank { "My Device" })
            }
        val listener =
            object : NsdManager.RegistrationListener {
                override fun onRegistrationFailed(
                    serviceInfo: NsdServiceInfo?,
                    errorCode: Int,
                ) {
                    Log.w(TAG, "register failed: $errorCode")
                }

                override fun onUnregistrationFailed(
                    serviceInfo: NsdServiceInfo?,
                    errorCode: Int,
                ) {}

                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}

                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) {}
            }
        registrationListener = listener
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    actual fun unregisterService() {
        registrationListener?.let { nsd.unregisterService(it) }
        registrationListener = null
    }

    actual fun startDiscovery(
        onFound: (DiscoveredDevice) -> Unit,
        onLost: (DiscoveredDevice) -> Unit,
    ) {
        val listener =
            object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(
                    serviceType: String?,
                    errorCode: Int,
                ) {}

                override fun onStopDiscoveryFailed(
                    serviceType: String?,
                    errorCode: Int,
                ) {}

                override fun onDiscoveryStarted(serviceType: String?) {}

                override fun onDiscoveryStopped(serviceType: String?) {}

                override fun onServiceFound(service: NsdServiceInfo) {
                    nsd.resolveService(service, makeResolveListener(onFound))
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    val lost = byName.remove(service.serviceName)
                    onLost(lost ?: DiscoveredDevice(service.serviceName, service.serviceName, "", "", 0))
                }
            }
        discoveryListener = listener
        nsd.discoverServices(DeviceConnectManager.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    private fun makeResolveListener(onFound: (DiscoveredDevice) -> Unit): NsdManager.ResolveListener =
        object : NsdManager.ResolveListener {
            override fun onResolveFailed(
                serviceInfo: NsdServiceInfo?,
                errorCode: Int,
            ) {}

            override fun onServiceResolved(service: NsdServiceInfo) {
                val host = service.host?.hostAddress ?: return
                val deviceId = attr(service, "deviceId")
                val deviceName = attr(service, "deviceName")
                if (deviceId.isBlank() || deviceId == localDeviceId) return
                val device = DiscoveredDevice(service.serviceName, deviceId, deviceName, host, service.port)
                byName[service.serviceName] = device
                onFound(device)
            }
        }

    private fun attr(
        service: NsdServiceInfo,
        key: String,
    ): String {
        val bytes = service.attributes[key] ?: return ""
        return (bytes as? ByteArray)?.toString(Charsets.UTF_8) ?: bytes.contentToString()
    }

    actual fun stopDiscovery() {
        discoveryListener?.let { nsd.stopServiceDiscovery(it) }
        discoveryListener = null
    }

    companion object {
        private const val TAG = "DeviceConnect"
    }
}

private val Settings_shared
    get() = com.metrolist.shared.settings.Settings.shared
