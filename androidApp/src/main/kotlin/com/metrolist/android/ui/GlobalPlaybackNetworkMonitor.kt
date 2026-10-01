package com.metrolist.android.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.DeadSystemException
import android.os.Handler
import android.os.Looper
import timber.log.Timber
import java.security.MessageDigest

/** Reports whether the default network is able to carry internet traffic. */
class GlobalPlaybackNetworkMonitor(
    context: Context,
    private val onNetworkChanged: () -> Unit = {},
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val callback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = publishCurrentNetwork()

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) = publishCurrentNetwork()

            override fun onLinkPropertiesChanged(
                network: Network,
                linkProperties: LinkProperties,
            ) = publishCurrentNetwork()

            override fun onLost(network: Network) {
                // The default-network callback can fire before activeNetwork is cleared.
                mainHandler.postDelayed(::publishCurrentNetwork, NETWORK_SETTLE_DELAY_MS)
            }
        }
    private var lastState: Pair<String, Boolean>? = null

    fun start() {
        publishCurrentNetwork()
        withLiveSystem { connectivityManager.registerDefaultNetworkCallback(callback) }
    }

    fun stop() {
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
    }

    private fun publishCurrentNetwork() =
        withLiveSystem {
            val network = connectivityManager.activeNetwork
            val capabilities = network?.let(connectivityManager::getNetworkCapabilities)
            val connected = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val scope =
                if (network == null) {
                    "offline"
                } else {
                    val linkProperties = connectivityManager.getLinkProperties(network)
                    // Capabilities and routes contain volatile estimates; hashing them causes false network changes.
                    val fingerprint =
                        buildString {
                            append(network.networkHandle)
                            append('|')
                            append(connectivityManager.isActiveNetworkMetered)
                            append('|')
                            append(linkProperties?.httpProxy)
                        }
                    val digest =
                        MessageDigest
                            .getInstance("SHA-256")
                            .digest(fingerprint.encodeToByteArray())
                            .take(8)
                            .joinToString("") { byte -> "%02x".format(byte) }
                    "network-$digest"
                }
            publish(scope, connected)
        }

    private fun publish(
        scope: String,
        connected: Boolean,
    ) {
        val state = scope to connected
        val changed = lastState?.let { it != state } == true
        lastState = state
        PlaybackNetworkStateAdapter.publish(scope, connected)
        if (changed) onNetworkChanged()
    }

    private companion object {
        const val NETWORK_SETTLE_DELAY_MS = 250L
    }
}

internal inline fun withLiveSystem(action: () -> Unit) {
    try {
        action()
    } catch (error: Exception) {
        if (!generateSequence<Throwable>(error) { it.cause }.any { it is DeadSystemException }) throw error
        Timber.w(error, "Network monitor unavailable after system server death")
    }
}
