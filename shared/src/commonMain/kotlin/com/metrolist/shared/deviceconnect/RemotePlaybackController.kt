/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Bridge between DeviceConnect and the actual media player. In Phase 1 the
 * platform actuals are no-ops (logging only); Phase 2 wires these to the player.
 */

package com.metrolist.shared.deviceconnect

expect class RemotePlaybackController() {
    /** Apply a remote playback command received from another device. */
    fun onCommand(command: CommandPayload)

    /** Another device requested to become the active playback device. */
    fun onTransferRequest(fromDeviceId: String)

    /** Snapshot of the current local playback state (for transfer). */
    fun getCurrentState(): StateSyncPayload?
}
