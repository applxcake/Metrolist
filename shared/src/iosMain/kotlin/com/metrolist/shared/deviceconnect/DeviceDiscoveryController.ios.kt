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

    actual fun close() {}
}
