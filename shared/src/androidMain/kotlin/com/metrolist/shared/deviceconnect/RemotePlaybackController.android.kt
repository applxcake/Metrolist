/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Android playback bridge (no-op in Phase 1; wired in Phase 2).
 */

package com.metrolist.shared.deviceconnect

actual class RemotePlaybackController actual constructor() {
    actual fun onCommand(command: CommandPayload) {
        // Phase 2: drive PlayerConnection.
    }

    actual fun onTransferRequest(fromDeviceId: String) {
        // Phase 2: prompt to become the active device.
    }

    @Suppress("SameReturnValue")
    actual fun getCurrentState(): StateSyncPayload? = null
}
