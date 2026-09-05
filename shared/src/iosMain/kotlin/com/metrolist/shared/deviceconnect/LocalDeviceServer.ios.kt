package com.metrolist.shared.deviceconnect

actual class LocalDeviceServer {
    actual fun start(
        port: Int,
        onChannel: suspend (DeviceChannel) -> Unit,
    ): Int = 0

    actual fun stop() {}
}
