/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Desktop discovery (stub — full implementation is Phase 3, using JmDNS).
 */

package com.metrolist.shared.deviceconnect

actual class DeviceDiscoveryController actual constructor(
    context: Any,
    onError: (message: String, throwable: Throwable?) -> Unit,
) {
    actual fun registerService(
        instanceName: String,
        port: Int,
    ) {}

    actual fun unregisterService() {}

    actual fun startDiscovery(
        onFound: (DiscoveredDevice) -> Unit,
        onLost: (DiscoveredDevice) -> Unit,
    ) {}

    actual fun stopDiscovery() {}
}
