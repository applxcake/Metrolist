/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Desktop playback bridge (stub — Phase 3).
 */

package com.metrolist.shared.deviceconnect

actual class RemotePlaybackController actual constructor() {
    actual fun onCommand(command: CommandPayload) {}

    actual fun onTransferRequest(fromDeviceId: String) {}

    @Suppress("SameReturnValue")
    actual fun getCurrentState(): StateSyncPayload? = null
}
