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
            // Skip virtual/private/tunnel interfaces (VPNs, cellular tethering, adb) so we
            // don't advertise an address peers can't actually reach.
            ?.filter { !it.isLoopback && it.isUp && !it.name.startsWith("tun") && !it.name.startsWith("ppp") && !it.name.startsWith("vpn") }
            ?.flatMap { it.inetAddresses.toList() }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull(::isDeviceConnectLanIpv4)
            ?.hostAddress
    } catch (_: Exception) {
        null
    }
