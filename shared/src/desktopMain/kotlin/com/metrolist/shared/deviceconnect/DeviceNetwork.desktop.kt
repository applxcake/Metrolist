/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import java.net.Inet4Address
import java.net.NetworkInterface

actual fun getLocalIpV4Address(): String? =
    try {
        NetworkInterface
            .getNetworkInterfaces()
            ?.toList()
            ?.filter { !it.isLoopback && it.isUp && !it.isVirtual }
            ?.flatMap { it.inetAddresses.toList() }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull(::isDeviceConnectLanIpv4)
            ?.hostAddress
    } catch (_: Exception) {
        null
    }
