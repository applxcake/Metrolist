/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import java.net.NetworkInterface

actual fun getLocalIpV4Address(): String? =
    try {
        NetworkInterface
            .getNetworkInterfaces()
            ?.toList()
            ?.flatMap { it.inetAddresses.toList() }
            ?.filterIsInstance<java.net.Inet4Address>()
            ?.filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            ?.firstOrNull { (it.address[0].toInt() and 0xff).let { first -> first == 10 || first == 172 || first == 192 } }
            ?.hostAddress
    } catch (_: Exception) {
        null
    }
