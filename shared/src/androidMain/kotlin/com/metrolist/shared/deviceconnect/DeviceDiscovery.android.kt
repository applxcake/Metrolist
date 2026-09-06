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
import android.os.Build
import androidx.annotation.RequiresApi
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap

actual class DeviceDiscoveryController actual constructor(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
) {
    private val ctx = context as Context
    private val nsd = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val localDeviceId = Settings_shared.deviceConnectDeviceId
    private val byName = mutableMapOf<String, DiscoveredDevice>()

    // NsdManager callbacks arrive on the main thread; the manager's log is thread-safe.
    private val reportError = onError

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val serviceInfoCallbacks = ConcurrentHashMap<String, Any>()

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
                setAttribute("deviceName", Settings_shared.deviceConnectDeviceName.ifBlank(::getDeviceModelString))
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
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        registerServiceInfoCallback(service, onFound, onLost)
                    } else {
                        resolveServiceLegacy(service, onFound)
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        unregisterServiceInfoCallback(service.serviceName)
                    }
                    byName.remove(service.serviceName)?.let(onLost)
                }
            }
        discoveryListener = listener
        nsd.discoverServices(DeviceConnectManager.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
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
                    reportError("mDNS service info callback registration failed: ${nsdErrorName(errorCode)}", null)
                    serviceInfoCallbacks.remove(serviceName, this)
                }

                override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                    handleResolvedService(serviceInfo, onFound)
                }

                override fun onServiceLost() {
                    byName.remove(serviceName)?.let(onLost)
                    unregisterServiceInfoCallback(serviceName)
                }

                override fun onServiceInfoCallbackUnregistered() {
                    serviceInfoCallbacks.remove(serviceName, this)
                }
            }
        if (serviceInfoCallbacks.putIfAbsent(serviceName, callback) != null) return
        runCatching { nsd.registerServiceInfoCallback(service, ctx.mainExecutor, callback) }
            .onFailure {
                serviceInfoCallbacks.remove(serviceName, callback)
                reportError("mDNS service info callback failed: ${it.message}", it)
            }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun unregisterServiceInfoCallback(serviceName: String) {
        val callback = serviceInfoCallbacks.remove(serviceName) as? NsdManager.ServiceInfoCallback ?: return
        runCatching { nsd.unregisterServiceInfoCallback(callback) }
            .onFailure { reportError("mDNS service info callback unregister failed: ${it.message}", it) }
    }

    private fun handleResolvedService(
        service: NsdServiceInfo,
        onFound: (DiscoveredDevice) -> Unit,
    ) {
        val host = hostAddress(service) ?: return
        val deviceId = attr(service, "deviceId")
        val deviceName = attr(service, "deviceName")
        if (deviceId.isBlank() || deviceId == localDeviceId || service.port !in 1..65535) return
        val device = DiscoveredDevice(service.serviceName, deviceId, deviceName, host, service.port)
        byName[service.serviceName] = device
        onFound(device)
    }

    private fun hostAddress(service: NsdServiceInfo): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            service.hostAddresses.firstOrNull { it is Inet4Address }?.hostAddress
                ?: service.hostAddresses.firstOrNull()?.hostAddress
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            serviceInfoCallbacks.keys.toList().forEach(::unregisterServiceInfoCallback)
        }
        discoveryListener?.let { listener ->
            runCatching { nsd.stopServiceDiscovery(listener) }
                .onFailure { reportError("mDNS discovery stop failed: ${it.message}", it) }
        }
        discoveryListener = null
        byName.clear()
    }

    actual fun close() {
        unregisterService()
        stopDiscovery()
    }

    companion object {
        private const val TAG = "DeviceConnect"

        // NsdManager failure codes (FAILURE_ALREADY_REGISTERED/INTERNAL_ERROR/MAX_LIMIT);
        // one of them is @hide in the SDK, so match the stable values directly.
        private fun nsdErrorName(errorCode: Int): String =
            when (errorCode) {
                0 -> "ALREADY_REGISTERED"
                1 -> "INTERNAL_ERROR"
                2 -> "MAX_LIMIT"
                else -> "UNKNOWN($errorCode)"
            }
    }
}

private val Settings_shared
    get() = Settings.shared
