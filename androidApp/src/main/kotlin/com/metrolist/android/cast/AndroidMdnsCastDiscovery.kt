package com.metrolist.android.cast

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastError
import com.metrolist.shared.cast.CastProtocol
import com.metrolist.shared.cast.MdnsCastDiscovery
import java.util.ArrayDeque

class AndroidMdnsCastDiscovery(
    context: Context,
) : MdnsCastDiscovery {
    private val nsdManager = context.getSystemService(NsdManager::class.java)
    private val multicastLock =
        context
            .getSystemService(WifiManager::class.java)
            .createMulticastLock("metrolist-cast-discovery")
            .apply { setReferenceCounted(false) }
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val pendingResolutions = ArrayDeque<Pair<NsdServiceInfo, CastProtocol>>()
    private var onDeviceFound: ((CastDevice) -> Unit)? = null
    private var onDeviceLost: ((String) -> Unit)? = null
    private var onError: ((CastError) -> Unit)? = null
    private var resolving = false
    private var running = false
    private var generation = 0L

    override fun start(
        onDeviceFound: (CastDevice) -> Unit,
        onDeviceLost: (String) -> Unit,
        onError: (CastError) -> Unit,
    ) {
        handler.post {
            if (running) return@post
            running = true
            generation++
            this.onError = onError
            this.onDeviceFound = onDeviceFound
            this.onDeviceLost = onDeviceLost
            runCatching { multicastLock.acquire() }
            discover(FCAST_TYPE, CastProtocol.FCAST)
            discover(GOOGLE_CAST_TYPE, CastProtocol.GOOGLE_CAST)
        }
    }

    private fun discover(
        serviceType: String,
        protocol: CastProtocol,
        attempt: Int = 0,
    ) {
        val discoveryGeneration = generation
        val listener =
            object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit

                override fun onServiceFound(service: NsdServiceInfo) {
                    handler.post {
                        if (!running || generation != discoveryGeneration) return@post
                        pendingResolutions += service to protocol
                        resolveNext()
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    handler.post {
                        if (!running || generation != discoveryGeneration) return@post
                        onDeviceLost?.invoke(deviceId(protocol, service.serviceName))
                    }
                }

                override fun onDiscoveryStopped(serviceType: String) = Unit

                override fun onStartDiscoveryFailed(
                    serviceType: String,
                    errorCode: Int,
                ) {
                    handler.post {
                        if (!running || generation != discoveryGeneration || !listeners.remove(this)) return@post
                        runCatching { nsdManager.stopServiceDiscovery(this) }
                        if (attempt < 2) {
                            handler.postDelayed({
                                if (running && generation == discoveryGeneration) discover(serviceType, protocol, attempt + 1)
                            }, 1_000L)
                        } else {
                            onError?.invoke(CastError.DISCOVERY_FAILED)
                        }
                    }
                }

                override fun onStopDiscoveryFailed(
                    serviceType: String,
                    errorCode: Int,
                ) = Unit
            }
        listeners += listener
        try {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: RuntimeException) {
            listener.onStartDiscoveryFailed(serviceType, NsdManager.FAILURE_INTERNAL_ERROR)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (!running || resolving) return
        if (pendingResolutions.isEmpty()) return
        val (service, protocol) = pendingResolutions.removeFirst()
        resolving = true
        val resolutionGeneration = generation
        nsdManager.resolveService(
            service,
            object : NsdManager.ResolveListener {
                override fun onResolveFailed(
                    serviceInfo: NsdServiceInfo,
                    errorCode: Int,
                ) {
                    handler.post {
                        if (running && generation == resolutionGeneration) finishResolution()
                    }
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    handler.post {
                        if (!running || generation != resolutionGeneration) return@post
                        val friendlyName =
                            serviceInfo.attributes["fn"]
                                ?.toString(Charsets.UTF_8)
                                ?.takeIf(String::isNotBlank)
                                ?: serviceInfo.serviceName
                        onDeviceFound?.invoke(
                            CastDevice(
                                id = deviceId(protocol, serviceInfo.serviceName),
                                name = friendlyName,
                                protocol = protocol,
                                host = requireNotNull(serviceInfo.host.hostAddress),
                                port = serviceInfo.port,
                            ),
                        )
                        finishResolution()
                    }
                }
            },
        )
    }

    private fun finishResolution() {
        resolving = false
        resolveNext()
    }

    override fun stop() {
        handler.post {
            if (!running) return@post
            running = false
            generation++
            listeners.forEach { listener -> runCatching { nsdManager.stopServiceDiscovery(listener) } }
            listeners.clear()
            pendingResolutions.clear()
            resolving = false
            onError = null
            onDeviceFound = null
            onDeviceLost = null
            if (multicastLock.isHeld) multicastLock.release()
        }
    }

    private fun deviceId(
        protocol: CastProtocol,
        serviceName: String,
    ): String = "${protocol.name.lowercase()}:$serviceName"

    private companion object {
        const val FCAST_TYPE = "_fcast._tcp."
        const val GOOGLE_CAST_TYPE = "_googlecast._tcp."
    }
}
