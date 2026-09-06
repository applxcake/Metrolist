/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Desktop LAN discovery via JmDNS.
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

actual class DeviceDiscoveryController actual constructor(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
) {
    private val reportError = onError
    private val instances = CopyOnWriteArrayList<JmDNS>()
    private val listeners = ConcurrentHashMap<JmDNS, ServiceListener>()
    private val devicesByService = ConcurrentHashMap<String, DiscoveredDevice>()
    private val devicesById = ConcurrentHashMap<String, DiscoveredDevice>()

    init {
        localAddresses().forEach { address ->
            runCatching { JmDNS.create(address, "Metrolist") }
                .onSuccess { instances += it }
                .onFailure { reportError("mDNS unavailable on ${address.hostAddress}: ${it.message}", it) }
        }
        if (instances.isEmpty()) reportError("mDNS unavailable: no active LAN interface.", null)
    }

    actual fun registerService(
        instanceName: String,
        port: Int,
    ) {
        val properties =
            mapOf(
                "deviceId" to Settings.shared.deviceConnectDeviceId,
                "deviceName" to Settings.shared.deviceConnectDeviceName.ifBlank(::getDeviceModelString),
            )
        instances.forEach { jmDns ->
            runCatching {
                jmDns.registerService(
                    ServiceInfo.create(serviceType(), "metrolist-$instanceName", port, 0, 0, properties),
                )
            }.onFailure { reportError("mDNS register failed: ${it.message}", it) }
        }
    }

    actual fun unregisterService() {
        instances.forEach { jmDns ->
            runCatching { jmDns.unregisterAllServices() }
                .onFailure { reportError("mDNS unregister failed: ${it.message}", it) }
        }
    }

    actual fun startDiscovery(
        onFound: (DiscoveredDevice) -> Unit,
        onLost: (DiscoveredDevice) -> Unit,
    ) {
        instances.forEach { jmDns ->
            val listener =
                object : ServiceListener {
                    override fun serviceAdded(event: ServiceEvent) {
                        event.dns.requestServiceInfo(event.type, event.name)
                    }

                    override fun serviceRemoved(event: ServiceEvent) {
                        val device = devicesByService.remove(serviceKey(jmDns, event.name)) ?: return
                        val replacement = devicesByService.values.firstOrNull { it.deviceId == device.deviceId }
                        if (replacement != null) {
                            devicesById[device.deviceId] = replacement
                        } else if (devicesById.remove(device.deviceId, device)) {
                            onLost(device)
                        }
                    }

                    override fun serviceResolved(event: ServiceEvent) {
                        val info = event.info
                        val host =
                            info.inet4Addresses.firstOrNull()
                                ?: info.inetAddresses.firstOrNull { it is Inet4Address }
                                ?: return
                        val deviceId = info.getPropertyString("deviceId").orEmpty()
                        if (
                            deviceId.isBlank() ||
                            deviceId == Settings.shared.deviceConnectDeviceId ||
                            info.port !in 1..65535
                        ) {
                            return
                        }
                        val device =
                            DiscoveredDevice(
                                serviceName = event.name,
                                deviceId = deviceId,
                                deviceName = info.getPropertyString("deviceName").orEmpty(),
                                host = host.hostAddress,
                                port = info.port,
                            )
                        devicesByService[serviceKey(jmDns, event.name)] = device
                        val previous = devicesById.put(deviceId, device)
                        if (previous != device) onFound(device)
                    }
                }
            listeners[jmDns] = listener
            runCatching { jmDns.addServiceListener(serviceType(), listener) }
                .onFailure { reportError("mDNS discovery failed: ${it.message}", it) }
        }
    }

    actual fun stopDiscovery() {
        listeners.entries.forEach { (jmDns, listener) ->
            runCatching { jmDns.removeServiceListener(serviceType(), listener) }
                .onFailure { reportError("mDNS listener removal failed: ${it.message}", it) }
        }
        listeners.clear()
        devicesByService.clear()
        devicesById.clear()
    }

    actual fun close() {
        stopDiscovery()
        instances.forEach { jmDns ->
            // JmDNS.close() unregisters every service itself. Calling
            // unregisterAllServices() first doubles its graceful-close delay.
            runCatching { jmDns.close() }
                .onFailure { reportError("mDNS close failed: ${it.message}", it) }
        }
        instances.clear()
    }

    private fun localAddresses(): List<Inet4Address> =
        runCatching {
            NetworkInterface
                .getNetworkInterfaces()
                .toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                .distinct()
        }.getOrDefault(emptyList())

    private fun serviceType() = "${DeviceConnectManager.SERVICE_TYPE}local."

    private fun serviceKey(
        jmDns: JmDNS,
        serviceName: String,
    ) = "${System.identityHashCode(jmDns)}:$serviceName"
}
