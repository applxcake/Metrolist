package com.metrolist.shared.youtube.playback

import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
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
    private val foregroundActive = MutableStateFlow(false)

    fun setForegroundActive(active: Boolean) {
        foregroundActive.value = active
    }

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
                combine(
                    playbackActive,
                    foregroundActive,
                ) { playing, foreground -> playing || foreground }.distinctUntilChanged().collectLatest { active ->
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

    val routeHosts =
        listOf("https", "http", "socks")
            .mapNotNull { System.getProperty("$it.proxyHost")?.takeIf(String::isNotBlank) }
            .distinct()
            .ifEmpty { listOf("music.youtube.com") }
    val activeAddresses = interfaces.flatMap { it.inetAddresses.toList() }.toSet()
    if (!hasPlaybackRoute(routeHosts, activeAddresses)) return PlaybackNetworkState(scope = "offline", connected = false)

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

/** UDP connect asks the OS to select a route without sending a packet. */
internal fun hasPlaybackRoute(
    hosts: List<String>,
    activeAddresses: Set<InetAddress>,
    resolve: (String) -> List<InetAddress> = { InetAddress.getAllByName(it).toList() },
    routeAddress: (InetAddress) -> InetAddress = { destination ->
        DatagramSocket().use { socket ->
            socket.connect(InetSocketAddress(destination, 443))
            socket.localAddress
        }
    },
): Boolean =
    hosts.any { host ->
        runCatching { resolve(host) }.getOrDefault(emptyList()).any { destination ->
            runCatching {
                val local = routeAddress(destination)
                !local.isAnyLocalAddress && (local in activeAddresses || (destination.isLoopbackAddress && local.isLoopbackAddress))
            }.getOrDefault(false)
        }
    }
