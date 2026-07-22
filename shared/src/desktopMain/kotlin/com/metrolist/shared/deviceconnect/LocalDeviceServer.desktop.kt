/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Desktop local server (stub — full implementation is Phase 3). Kept as a no-op so
 * the shared module compiles for the desktop target; returns 0 to avoid the
 * "failed to start" path in the manager.
 */

package com.metrolist.shared.deviceconnect

actual class LocalDeviceServer {
    @Suppress("SameReturnValue")
    actual fun start(
        port: Int,
        onChannel: suspend (DeviceChannel) -> Unit,
    ): Int = 0

    actual fun stop() {}
}
