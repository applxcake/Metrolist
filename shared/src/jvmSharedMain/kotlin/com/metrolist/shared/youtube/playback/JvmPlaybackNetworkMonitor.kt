package com.metrolist.shared.youtube.playback

import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.NetworkInterface
import java.security.MessageDigest
import kotlin.time.Duration.Companion.milliseconds

class JvmPlaybackNetworkMonitor(
    private val scope: CoroutineScope,
    private val pollIntervalMs: Long = 2_000L,
    private val snapshot: () -> PlaybackNetworkState = ::snapshotNetworkState,
    private val onNetworkChanged: () -> Unit = {},
) {
    private val playbackActive = MutableStateFlow(true)

    fun setPlaybackActive(active: Boolean) {
        playbackActive.value = active
    }

    private var job: Job? = null
    private var lastState: PlaybackNetworkState? = null

    fun start() {
        if (job?.isActive == true) return
        job =
            scope.launch(Dispatchers.IO) {
                var failureLogged = false
                playbackActive.collectLatest { active ->
                    while (isActive) {
                        val state =
                            try {
                                snapshot().also { failureLogged = false }
                            } catch (error: Exception) {
                                if (!failureLogged) Logger.w("PlaybackNetworkMonitor", "Network snapshot failed; retrying", error)
                                failureLogged = true
                                null
                            }
                        if (state != null) {
                            val changed = lastState?.let { it != state } == true
                            lastState = state
                            PlaybackNetworkStateStore.publish(state)
                            if (changed) onNetworkChanged()
                        }
                        delay((if (active) pollIntervalMs else 60_000L).milliseconds)
                    }
                }
            }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

private fun snapshotNetworkState(): PlaybackNetworkState {
    val interfaces =
        generateSequence(NetworkInterface.getNetworkInterfaces()?.takeIf { it.hasMoreElements() }) { enumeration ->
            enumeration.takeIf { it.hasMoreElements() }
        }.map { it.nextElement() }
            .filter { network -> runCatching { network.isUp && !network.isLoopback }.getOrDefault(false) }
            .sortedBy(NetworkInterface::getName)
            .toList()
    if (interfaces.isEmpty()) return PlaybackNetworkState(scope = "offline", connected = false)

    val fingerprint =
        buildString {
            interfaces.forEach { network ->
                append(network.name)
                append(':')
                network.inetAddresses
                    .toList()
                    .mapNotNull { it.hostAddress }
                    .sorted()
                    .forEach { address -> append(address).append(',') }
                append(';')
            }
            listOf("http", "https", "socks").forEach { scheme ->
                append(System.getProperty("$scheme.proxyHost").orEmpty())
                append(':')
                append(System.getProperty("$scheme.proxyPort").orEmpty())
                append(';')
            }
        }
    val digest =
        MessageDigest
            .getInstance("SHA-256")
            .digest(fingerprint.encodeToByteArray())
            .take(8)
            .joinToString("") { byte -> "%02x".format(byte) }
    return PlaybackNetworkState(scope = "network-$digest", connected = true)
}
