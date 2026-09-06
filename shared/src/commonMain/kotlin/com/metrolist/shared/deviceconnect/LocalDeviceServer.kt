/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Local WebSocket server that accepts incoming DeviceConnect links from peers on
 * the LAN. The platform actual hosts it (Ktor CIO on Android).
 */

package com.metrolist.shared.deviceconnect

expect class LocalDeviceServer() {
    fun start(
        port: Int,
        onChannel: suspend (DeviceChannel) -> Unit,
    ): Int

    fun stop()
}
