package com.metrolist.shared.deviceconnect

import java.net.Inet4Address

internal fun isDeviceConnectLanIpv4(address: Inet4Address): Boolean =
    !address.isLoopbackAddress && !address.isLinkLocalAddress && address.isSiteLocalAddress
