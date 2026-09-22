/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Local WebSocket server that accepts incoming DeviceConnect links from peers on
 * the LAN. The platform actual hosts it (Ktor CIO on Android).
 */

package com.metrolist.shared.deviceconnect

expect class LocalDeviceServer() {
    /**
     * Start listening. [port] of 0 picks a random free port. Returns the actual port.
     * [onChannel] is invoked for every incoming peer connection.
     */
    fun start(
        port: Int,
        onFailure: (Throwable) -> Unit,
        onChannel: suspend (DeviceChannel) -> Unit,
    ): Int

    fun stop()
}
