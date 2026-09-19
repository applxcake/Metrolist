/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * LAN discovery via Android NsdManager. The local service advertises only its opaque
 * device id and coarse device type; friendly metadata is exchanged after pairing.
 */

package com.metrolist.shared.deviceconnect

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import java.net.Inet4Address
import java.util.UUID

actual class DeviceDiscoveryController actual constructor(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
) {
    private val ctx = context as Context
    private val nsd = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val localDeviceId = Settings_shared.deviceConnectDeviceId
    private val serviceInstanceId = UUID.randomUUID().toString().take(8)
    private val discoveryLock = Any()
    private val byName = mutableMapOf<String, DiscoveredDevice>()
    private val foundServiceNames = mutableSetOf<String>()

    // Discovery and service-info callbacks can use different executors.
    private val reportError = onError

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val serviceInfoCallbacks = mutableMapOf<String, Any>()
    private var discovering = false

    @RequiresApi(Build.VERSION_CODES.N)
    actual fun registerService(
        deviceId: String,
        port: Int,
        deviceType: DeviceConnectDeviceType,
    ) {
        val info =
            NsdServiceInfo().apply {
                serviceName = "metrolist-$deviceId-$serviceInstanceId"
                serviceType = DeviceConnectManager.SERVICE_TYPE
                setPort(port)
                deviceConnectDiscoveryTxtRecords(localDeviceId, deviceType).forEach(::setAttribute)
            }
        val listener =
            object : NsdManager.RegistrationListener {
                override fun onRegistrationFailed(
                    serviceInfo: NsdServiceInfo?,
                    errorCode: Int,
                ) {
                    reportError("mDNS register failed: ${nsdErrorName(errorCode)}", null)
                }

                override fun onUnregistrationFailed(
                    serviceInfo: NsdServiceInfo?,
                    errorCode: Int,
                ) {
                    reportError("mDNS unregister failed: ${nsdErrorName(errorCode)}", null)
                }

                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                    Logger.i(TAG, "mDNS service registered: ${serviceInfo.serviceName}")
                }

                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) {
                    Logger.i(TAG, "mDNS service unregistered.")
                }
            }
        registrationListener = listener
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
    }

    actual fun unregisterService() {
        registrationListener?.let { listener ->
            runCatching { nsd.unregisterService(listener) }
                .onFailure { reportError("mDNS unregister failed: ${it.message}", it) }
        }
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
                ) {
                    val callbacks =
                        synchronized(discoveryLock) {
                            if (discoveryListener !== this) return
                            discovering = false
                            discoveryListener = null
                            foundServiceNames.clear()
                            byName.clear()
                            serviceInfoCallbacks.values.toList().also { serviceInfoCallbacks.clear() }
                        }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        callbacks
                            .filterIsInstance<NsdManager.ServiceInfoCallback>()
                            .forEach(::unregisterServiceInfoCallbackInstance)
                    }
                    reportError("mDNS discovery start failed: ${nsdErrorName(errorCode)}", null)
                }

                override fun onStopDiscoveryFailed(
                    serviceType: String?,
                    errorCode: Int,
                ) {
                    reportError("mDNS discovery stop failed: ${nsdErrorName(errorCode)}", null)
                }

                override fun onDiscoveryStarted(serviceType: String?) {
                    Logger.d(TAG, "mDNS discovery started.")
                }

                override fun onDiscoveryStopped(serviceType: String?) {
                    Logger.d(TAG, "mDNS discovery stopped.")
                }

                override fun onServiceFound(service: NsdServiceInfo) {
                    val active =
                        synchronized(discoveryLock) {
                            if (!discovering) {
                                false
                            } else {
                                foundServiceNames += service.serviceName
                                true
                            }
                        }
                    if (!active) return
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        registerServiceInfoCallback(service, onFound, onLost)
                    } else {
                        resolveServiceLegacy(service, onFound)
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    val (device, callback) =
                        synchronized(discoveryLock) {
                            if (!discovering) return
                            foundServiceNames.remove(service.serviceName)
                            byName.remove(service.serviceName) to serviceInfoCallbacks.remove(service.serviceName)
                        }
                    device?.let(onLost)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        (callback as? NsdManager.ServiceInfoCallback)?.let(::unregisterServiceInfoCallbackInstance)
                    }
                }
            }
        synchronized(discoveryLock) {
            discovering = true
            discoveryListener = listener
            nsd.discoverServices(DeviceConnectManager.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveServiceLegacy(
        service: NsdServiceInfo,
        onFound: (DiscoveredDevice) -> Unit,
    ) {
        nsd.resolveService(
            service,
            object : NsdManager.ResolveListener {
                override fun onResolveFailed(
                    serviceInfo: NsdServiceInfo?,
                    errorCode: Int,
                ) {
                    reportError("mDNS resolve failed: ${nsdErrorName(errorCode)}", null)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    handleResolvedService(serviceInfo, onFound)
                }
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun registerServiceInfoCallback(
        service: NsdServiceInfo,
        onFound: (DiscoveredDevice) -> Unit,
        onLost: (DiscoveredDevice) -> Unit,
    ) {
        val serviceName = service.serviceName
        val callback =
            object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    val active =
                        synchronized(discoveryLock) {
                            serviceInfoCallbacks.remove(serviceName, this)
                            discovering
                        }
                    if (active) {
                        reportError("mDNS service info callback registration failed: ${nsdErrorName(errorCode)}", null)
                    }
                }

                override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                    handleResolvedService(serviceInfo, onFound, serviceName, this)
                }

                override fun onServiceLost() {
                    val device =
                        synchronized(discoveryLock) {
                            if (!discovering || serviceInfoCallbacks[serviceName] !== this) return
                            byName.remove(serviceName)
                        }
                    device?.let(onLost)
                }

                override fun onServiceInfoCallbackUnregistered() {
                    synchronized(discoveryLock) {
                        serviceInfoCallbacks.remove(serviceName, this)
                    }
                }
            }
        var failure: Throwable? = null
        synchronized(discoveryLock) {
            if (!discovering || serviceName !in foundServiceNames || serviceInfoCallbacks.containsKey(serviceName)) return
            serviceInfoCallbacks[serviceName] = callback
            failure =
                runCatching { nsd.registerServiceInfoCallback(service, ctx.mainExecutor, callback) }
                    .exceptionOrNull()
            if (failure != null) serviceInfoCallbacks.remove(serviceName, callback)
        }
        failure?.let { reportError("mDNS service info callback failed: ${it.message}", it) }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun unregisterServiceInfoCallbackInstance(callback: NsdManager.ServiceInfoCallback) {
        runCatching { nsd.unregisterServiceInfoCallback(callback) }
            .onFailure { reportError("mDNS service info callback unregister failed: ${it.message}", it) }
    }

    private fun handleResolvedService(
        service: NsdServiceInfo,
        onFound: (DiscoveredDevice) -> Unit,
        expectedServiceName: String = service.serviceName,
        expectedCallback: Any? = null,
    ) {
        val host = hostAddress(service) ?: return
        val deviceId = attr(service, DEVICE_CONNECT_DEVICE_ID_TXT_KEY)
        if (
            service.serviceName != expectedServiceName ||
            deviceId.isBlank() ||
            deviceId == localDeviceId ||
            service.port !in 1..65535
        ) {
            return
        }
        val deviceType = deviceConnectTypeFromTxtRecord { attr(service, it) }
        val device = DiscoveredDevice(service.serviceName, deviceId, "", host, service.port, deviceType)
        synchronized(discoveryLock) {
            if (
                !discovering ||
                expectedServiceName !in foundServiceNames ||
                (expectedCallback != null && serviceInfoCallbacks[expectedServiceName] !== expectedCallback)
            ) {
                return
            }
            byName[expectedServiceName] = device
            onFound(device)
        }
    }

    private fun hostAddress(service: NsdServiceInfo): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            selectDeviceConnectHost(
                service.hostAddresses
                    .filterIsInstance<Inet4Address>()
                    .mapNotNull { it.hostAddress },
            ) ?: selectDeviceConnectHost(service.hostAddresses.mapNotNull { it.hostAddress })
        } else {
            legacyHostAddress(service)
        }

    @Suppress("DEPRECATION")
    private fun legacyHostAddress(service: NsdServiceInfo): String? = service.host?.hostAddress

    private fun attr(
        service: NsdServiceInfo,
        key: String,
    ): String {
        val bytes = service.attributes[key] ?: return ""
        return bytes.toString(Charsets.UTF_8)
    }

    actual fun stopDiscovery() {
        val (listener, callbacks) =
            synchronized(discoveryLock) {
                discovering = false
                foundServiceNames.clear()
                byName.clear()
                val currentListener = discoveryListener
                discoveryListener = null
                currentListener to serviceInfoCallbacks.values.toList().also { serviceInfoCallbacks.clear() }
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            callbacks
                .filterIsInstance<NsdManager.ServiceInfoCallback>()
                .forEach(::unregisterServiceInfoCallbackInstance)
        }
        listener?.let {
            runCatching { nsd.stopServiceDiscovery(listener) }
                .onFailure { reportError("mDNS discovery stop failed: ${it.message}", it) }
        }
    }

    actual fun close() {
        unregisterService()
        stopDiscovery()
    }

    companion object {
        private const val TAG = "DeviceConnect"

        private fun nsdErrorName(errorCode: Int): String =
            when (errorCode) {
                NsdManager.FAILURE_INTERNAL_ERROR -> "INTERNAL_ERROR"
                NsdManager.FAILURE_ALREADY_ACTIVE -> "ALREADY_ACTIVE"
                NsdManager.FAILURE_MAX_LIMIT -> "MAX_LIMIT"
                NsdManager.FAILURE_OPERATION_NOT_RUNNING -> "OPERATION_NOT_RUNNING"
                NsdManager.FAILURE_BAD_PARAMETERS -> "BAD_PARAMETERS"
                else -> "UNKNOWN($errorCode)"
            }
    }
}

private val Settings_shared
    get() = Settings.shared
