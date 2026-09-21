/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Desktop LAN discovery via JmDNS.
 */

package com.metrolist.shared.deviceconnect

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener
import kotlin.concurrent.thread

actual class DeviceDiscoveryController actual constructor(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
    onClosed: () -> Unit,
) {
    private val reportError = onError
    private val reportClosed = onClosed
    private val serviceInstanceId = UUID.randomUUID().toString().take(8)
    private var localDeviceId = ""
    private val instances = CopyOnWriteArrayList<JmDNS>()

    @Volatile
    private var closeFailure: Throwable? = null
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
        deviceName: String,
        port: Int,
        deviceType: DeviceConnectDeviceType,
    ) {
        localDeviceId = deviceId
        val properties = deviceConnectDiscoveryTxtRecords(deviceId, deviceName, deviceType)
        instances.forEach { jmDns ->
            runCatching {
                jmDns.registerService(
                    ServiceInfo.create(serviceType(), "metrolist-$deviceId-$serviceInstanceId", port, 0, 0, properties),
                )
            }.onFailure { reportError("mDNS register failed: ${it.message}", it) }
        }
    }

    actual suspend fun unregisterService() {
        try {
            runDesktopDiscoveryWorkers(instances.map { jmDns -> { jmDns.unregisterAllServices() } })
        } catch (error: Throwable) {
            reportError("mDNS unregister failed: ${error.message}", error)
            error.suppressed.forEach { reportError("mDNS unregister failed: ${it.message}", it) }
            throw error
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
                            deviceId == localDeviceId ||
                            info.port !in 1..65535
                        ) {
                            return
                        }
                        val device =
                            DiscoveredDevice(
                                serviceName = event.name,
                                deviceId = deviceId,
                                deviceName = deviceConnectNameFromTxtRecord(info::getPropertyString),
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

    actual suspend fun stopDiscovery() {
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

    actual suspend fun close() {
        closeFailure?.let { throw it }
        stopDiscovery()
        val unregisterFailure = runCatching { unregisterService() }.exceptionOrNull()
        closeFailure = unregisterFailure
        val closingInstances = instances.toList()
        instances.clear()
        // Native close can still confirm withdrawal after unregisterAllServices fails.
        thread(name = "DeviceConnect-mDNS-close", isDaemon = true) {
            runCatching {
                runDesktopDiscoveryWorkers(closingInstances.map { jmDns -> { jmDns.close() } })
            }.onSuccess {
                closeFailure = null
                if (unregisterFailure != null) reportClosed()
            }.onFailure { reportError("mDNS close failed: ${it.message}", it) }
        }
        unregisterFailure?.let { throw it }
        reportClosed()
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

internal fun runDesktopDiscoveryWorkers(actions: Collection<() -> Unit>) {
    val failures = ConcurrentLinkedQueue<Throwable>()
    actions
        .map { action ->
            thread(name = "DeviceConnect-mDNS-unregister", isDaemon = true) {
                runCatching(action).exceptionOrNull()?.let(failures::add)
            }
        }.forEach { it.joinUninterruptibly() }
    val first = failures.poll() ?: return
    failures.forEach(first::addSuppressed)
    throw first
}

private fun Thread.joinUninterruptibly() {
    var interrupted = false
    while (isAlive) {
        try {
            join()
        } catch (_: InterruptedException) {
            interrupted = true
        }
    }
    if (interrupted) Thread.currentThread().interrupt()
}
