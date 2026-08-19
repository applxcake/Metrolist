package com.metrolist.android.ui

import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore

/**
 * Single compile-time seam for the optional shared PlaybackNetworkState API.
 *
 * Expected shared calls when that API is available:
 * `PlaybackNetworkState.setValidated(true)` for VALIDATED and
 * `PlaybackNetworkState.setValidated(false)` for OFFLINE/UNVALIDATED. Keep
 * this adapter limited to that capability bit; never forward SSID, BSSID,
 * transport names, or network identifiers.
 */
object PlaybackNetworkStateAdapter {
    @Volatile
    var latest: PlaybackNetworkState = PlaybackNetworkState(scope = "", connected = true)
        private set

    fun publish(
        scope: String,
        connected: Boolean,
    ) {
        latest = PlaybackNetworkState(scope = scope, connected = connected)
        PlaybackNetworkStateStore.publish(latest)
        if (connected) GlobalPlaybackStatusCoordinator.online() else GlobalPlaybackStatusCoordinator.offline()
    }
}
