package com.metrolist.android.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.security.MessageDigest

/** Reports only whether the default network has validated internet access. */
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            connectivityManager.registerDefaultNetworkCallback(callback)
        } else {
            connectivityManager.registerNetworkCallback(
                NetworkRequest
                    .Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build(),
                callback,
            )
        }
    }

    fun stop() {
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
    }

    private fun publishCurrentNetwork() {
        val network = connectivityManager.activeNetwork
        val capabilities = network?.let(connectivityManager::getNetworkCapabilities)
        val connected = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val scope =
            if (network == null) {
                "offline"
            } else {
                val linkProperties = connectivityManager.getLinkProperties(network)
                val fingerprint =
                    buildString {
                        append(network.networkHandle)
                        append('|')
                        append(
                            capabilities,
                        )
                        append('|')
                        append(connectivityManager.isActiveNetworkMetered)
                        append('|')
                        append(linkProperties?.interfaceName)
                        append('|')
                        append(linkProperties?.dnsServers?.joinToString())
                        append('|')
                        append(linkProperties?.routes?.joinToString())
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
