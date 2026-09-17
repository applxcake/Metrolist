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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener
import kotlin.concurrent.thread

actual class DeviceDiscoveryController actual constructor(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
) {
    private val reportError = onError
    private val serviceInstanceId = UUID.randomUUID().toString().take(8)
    private val instances = CopyOnWriteArrayList<JmDNS>()
    private val listeners = ConcurrentHashMap<JmDNS, ServiceListener>()
    private val activeServiceKeys = mutableSetOf<String>()
    private val devicesByService = ConcurrentHashMap<String, DiscoveredDevice>()
    private val devicesById = ConcurrentHashMap<String, DiscoveredDevice>()
    private val discoveryLock = Any()
    private var discovering = false

    init {
        localAddresses().forEach { address ->
            runCatching { JmDNS.create(address, "Metrolist") }
                .onSuccess { instances += it }
                .onFailure { reportError("mDNS unavailable on ${address.hostAddress}: ${it.message}", it) }
        }
        if (instances.isEmpty()) reportError("mDNS unavailable: no active LAN interface.", null)
    }

    actual fun registerService(
        deviceId: String,
        port: Int,
        deviceType: DeviceConnectDeviceType,
    ) {
        val properties = deviceConnectDiscoveryTxtRecords(Settings.shared.deviceConnectDeviceId, deviceType)
        instances.forEach { jmDns ->
            runCatching {
                jmDns.registerService(
                    ServiceInfo.create(serviceType(), "metrolist-$deviceId-$serviceInstanceId", port, 0, 0, properties),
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
        synchronized(discoveryLock) { discovering = true }
        instances.forEach { jmDns ->
            val listener =
                object : ServiceListener {
                    override fun serviceAdded(event: ServiceEvent) {
                        synchronized(discoveryLock) {
                            if (!discovering || listeners[jmDns] !== this) return
                            activeServiceKeys += serviceKey(jmDns, event.name)
                        }
                        event.dns.requestServiceInfo(event.type, event.name)
                    }

                    override fun serviceRemoved(event: ServiceEvent) {
                        val (replacement, lost) =
                            synchronized(discoveryLock) {
                                if (!discovering || listeners[jmDns] !== this) return
                                val key = serviceKey(jmDns, event.name)
                                activeServiceKeys.remove(key)
                                val device = devicesByService.remove(key) ?: return
                                if (!devicesById.remove(device.deviceId, device)) return
                                val replacement = desktopDiscoveryReplacement(device, devicesByService.values)
                                if (replacement == null) {
                                    null to device
                                } else {
                                    devicesById[device.deviceId] = replacement
                                    replacement to null
                                }
                            }
                        replacement?.let(onFound)
                        lost?.let(onLost)
                    }

                    override fun serviceResolved(event: ServiceEvent) {
                        val info = event.info
                        val host =
                            selectDeviceConnectHost(
                                info.inet4Addresses.map { it.hostAddress },
                                jmDns.inetAddress.hostAddress,
                            ) ?: selectDeviceConnectHost(info.inetAddresses.mapNotNull { it.hostAddress })
                                ?: return
                        val deviceId = info.getPropertyString(DEVICE_CONNECT_DEVICE_ID_TXT_KEY).orEmpty()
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
                                deviceName = "",
                                host = host,
                                port = info.port,
                                deviceType = deviceConnectTypeFromTxtRecord(info::getPropertyString),
                            )
                        val changed =
                            synchronized(discoveryLock) {
                                if (!discovering || listeners[jmDns] !== this) return
                                val key = serviceKey(jmDns, event.name)
                                if (key !in activeServiceKeys) return
                                devicesByService[key] = device
                                devicesById.put(deviceId, device) != device
                            }
                        if (changed) onFound(device)
                    }
                }
            synchronized(discoveryLock) {
                if (!discovering) return@forEach
                listeners[jmDns] = listener
            }
            runCatching { jmDns.addServiceListener(serviceType(), listener) }
                .onFailure {
                    synchronized(discoveryLock) { listeners.remove(jmDns, listener) }
                    reportError("mDNS discovery failed: ${it.message}", it)
                }
        }
    }

    actual fun stopDiscovery() {
        val activeListeners =
            synchronized(discoveryLock) {
                discovering = false
                listeners.entries.toList().also {
                    listeners.clear()
                    activeServiceKeys.clear()
                    devicesByService.clear()
                    devicesById.clear()
                }
            }
        activeListeners.forEach { (jmDns, listener) ->
            runCatching { jmDns.removeServiceListener(serviceType(), listener) }
                .onFailure { reportError("mDNS listener removal failed: ${it.message}", it) }
        }
    }

    actual fun close() {
        stopDiscovery()
        instances.forEach { jmDns ->
            // JmDNS waits several seconds per interface while sending goodbye packets.
            thread(name = "DeviceConnect-mDNS-close", isDaemon = true) {
                runCatching { jmDns.close() }
                    .onFailure { reportError("mDNS close failed: ${it.message}", it) }
            }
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

internal fun desktopDiscoveryReplacement(
    removed: DiscoveredDevice,
    remaining: Collection<DiscoveredDevice>,
): DiscoveredDevice? = remaining.firstOrNull { it.deviceId == removed.deviceId }
