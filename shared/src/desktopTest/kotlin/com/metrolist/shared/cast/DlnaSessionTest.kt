package com.metrolist.shared.cast

import androidx.compose.runtime.snapshots.Snapshot
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DlnaSessionTest {
    @Test
    fun loadingPreservesDlnaReceiverVolumeUntilExplicitAdjustment() = verifyReceiverVolume(CastProtocol.DLNA)

    @Test
    fun loadingPreservesSonosReceiverVolumeUntilExplicitAdjustment() = verifyReceiverVolume(CastProtocol.SONOS)

    private fun verifyReceiverVolume(protocol: CastProtocol) =
        runBlocking {
            Receiver(protocol).use { receiver ->
                receiver.volume = 20
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                val manager = manager(scope, Settings(MapSettings()))
                try {
                    assertTrue(manager.cast(receiver.device, media, 0L, true, 1f))
                    assertEquals(20, receiver.volume)
                    assertEquals(0.2f, manager.state.value.volume)
                    assertTrue(manager.replaceMedia(media, 0L, true, 0.8f))
                    assertEquals(20, receiver.volume)
                    assertEquals(0.2f, manager.state.value.volume)
                    assertFalse("SetVolume" in receiver.actions)
                    manager.setVolume(0.5f)
                    assertEquals(50, receiver.volume)
                    assertEquals(1, receiver.actions.count { it == "SetVolume" })
                } finally {
                    manager.release()
                    scope.cancel()
                }
            }
        }

    @Test
    fun loadPreservesVolumeAndOptionalVolumeFailuresDoNotEndPlayback() =
        runBlocking {
            Receiver().use { receiver ->
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                val manager = manager(scope, Settings(MapSettings()))
                try {
                    assertTrue(manager.cast(receiver.device, media, 42_000L, true, 0.376f))
                    assertEquals(80, receiver.volume)
                    assertFalse("SetVolume" in receiver.actions)
                    assertEquals(0.8f, manager.state.value.volume)
                    manager.setVolume(0.376f)
                    assertEquals(37, receiver.volume)
                    withTimeout(3_000L) { manager.state.first { it.volume == 0.37f } }
                    receiver.failVolume = true
                    manager.setVolume(0.9f)
                    assertTrue(manager.state.value.isConnected)
                    withTimeout(12_000L) {
                        while (receiver.failedVolumePolls.get() < 6) delay(50L)
                    }
                    assertTrue(manager.state.value.isConnected)
                    assertTrue(manager.state.value.isPlaying)
                    assertEquals(0.37f, manager.state.value.volume)
                    manager.showError(CastError.UNSUPPORTED_STREAM)
                    val polls = receiver.failedVolumePolls.get()
                    withTimeout(3_000L) {
                        while (receiver.failedVolumePolls.get() == polls) delay(50L)
                    }
                    assertEquals(CastError.UNSUPPORTED_STREAM, manager.state.value.error)
                    manager.disconnect()
                    assertEquals(CastError.UNSUPPORTED_STREAM, manager.state.value.error)
                } finally {
                    manager.release()
                    scope.cancel()
                }
            }
        }

    @Test
    fun disablingCastKeepsTheLastReceiverStateForLocalHandoff() =
        runBlocking {
            Receiver().use { receiver ->
                val settings = Settings(MapSettings())
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
                val manager = manager(scope, settings)
                try {
                    assertTrue(manager.cast(receiver.device, media, 42_000L, true, 0.4f))
                    val generation = manager.state.value.mediaGeneration
                    settings.castEnabled = false
                    Snapshot.sendApplyNotifications()
                    val disconnected = withTimeout(5_000L) { manager.state.first { !it.isConnected } }
                    assertEquals(42_000L, disconnected.positionMs)
                    assertTrue(disconnected.isPlaying)
                    assertEquals(generation, disconnected.mediaGeneration)
                    assertFalse(receiver.playing)
                    assertEquals(CastConnectionStatus.DISCONNECTED, disconnected.status)
                } finally {
                    manager.release()
                    scope.cancel()
                }
            }
        }

    @Test
    fun supersededHandoffStopsTheReceiverWithoutPublishingAConnection() =
        runBlocking {
            Receiver().use { receiver ->
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                val manager = manager(scope, Settings(MapSettings()))
                val current = AtomicBoolean(true)
                receiver.onPlay = { current.set(false) }
                try {
                    assertFalse(manager.cast(receiver.device, media, 42_000L, true, 0.4f, current::get))
                    assertFalse(manager.state.value.isConnected)
                    assertFalse(receiver.playing)
                    assertEquals(listOf("Play", "Stop"), receiver.actions.filter { it == "Play" || it == "Stop" })
                } finally {
                    manager.release()
                    scope.cancel()
                }
            }
        }

    @Test
    fun cancelledReplacementClosesItsProxyAndAllowsAnotherReplacement() =
        runBlocking {
            Receiver().use { receiver ->
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                val manager = manager(scope, Settings(MapSettings()))
                try {
                    assertTrue(manager.cast(receiver.device, media, 0L, true, 1f))
                    val replacing = CompletableDeferred<Unit>()
                    val replacement =
                        launch {
                            replacing.await()
                            manager.replaceMedia(media, 0L, true, 1f)
                        }
                    receiver.onPlay = { replacement.cancel() }
                    replacing.complete(Unit)
                    replacement.join()
                    assertTrue(replacement.isCancelled)
                    val url = URI(receiver.mediaUrl)
                    assertFails { Socket(url.host, url.port).use { } }
                    receiver.onPlay = {}
                    assertTrue(manager.replaceMedia(media, 0L, true, 1f))
                    val nextUrl = URI(receiver.mediaUrl)
                    Socket(nextUrl.host, nextUrl.port).use { }
                } finally {
                    manager.release()
                    scope.cancel()
                }
            }
        }

    private fun manager(
        scope: CoroutineScope,
        settings: Settings,
    ) = JvmCastManager(
        scope,
        { error("Discovery is not needed for a known receiver") },
        { listOf(InetAddress.getLoopbackAddress()) },
        "test",
        settings,
    )

    private class Receiver(
        protocol: CastProtocol = CastProtocol.DLNA,
    ) : AutoCloseable {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val actions = CopyOnWriteArrayList<String>()
        val failedVolumePolls = AtomicInteger()

        @Volatile var onPlay: () -> Unit = {}

        @Volatile var mediaUrl = ""

        @Volatile var failVolume = false

        @Volatile var volume = 80

        @Volatile var playing = false
        val device =
            CastDevice(
                "dlna:test",
                "Receiver",
                protocol,
                "127.0.0.1",
                server.address.port,
                "http://127.0.0.1:${server.address.port}/descriptor",
            )

        init {
            server.createContext("/") { exchange ->
                val action =
                    exchange.requestHeaders
                        .getFirst("SOAPACTION")
                        ?.substringAfter('#')
                        ?.trim('"')
                val request = exchange.requestBody.use { it.readBytes().toString(Charsets.UTF_8) }
                if (action != null) actions += action
                val failed = failVolume && action in listOf("SetVolume", "GetVolume")
                val response =
                    if (action == null) {
                        """<root><device><friendlyName>Receiver</friendlyName><UDN>test</UDN><manufacturer>${if (protocol == CastProtocol.SONOS) "Sonos" else "DLNA"}</manufacturer><serviceList>
                    <service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                    <controlURL>/transport</controlURL></service>
                    <service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                    <controlURL>/volume</controlURL></service>
                    </serviceList></device></root>"""
                    } else {
                        when (action) {
                            "SetAVTransportURI" -> {
                                mediaUrl = Regex("<CurrentURI>(.*?)</CurrentURI>").find(request)!!.groupValues[1]
                            }

                            "SetVolume" -> {
                                if (!failed) {
                                    volume =
                                        Regex("<DesiredVolume>([0-9]+)</DesiredVolume>").find(request)!!.groupValues[1].toInt()
                                }
                            }

                            "Play" -> {
                                playing = true
                                onPlay()
                            }

                            "Stop", "Pause" -> {
                                playing = false
                            }

                            "GetVolume" -> {
                                if (failed) failedVolumePolls.incrementAndGet()
                            }
                        }
                        when (action) {
                            "GetPositionInfo" -> {
                                "<response><RelTime>00:00:42</RelTime><TrackDuration>00:03:00</TrackDuration></response>"
                            }

                            "GetTransportInfo" -> {
                                "<response><CurrentTransportState>${if (playing) "PLAYING" else "STOPPED"}" +
                                    "</CurrentTransportState></response>"
                            }

                            "GetVolume" -> {
                                "<response><CurrentVolume>$volume</CurrentVolume></response>"
                            }

                            else -> {
                                "<response/>"
                            }
                        }
                    }.toByteArray()
                exchange.sendResponseHeaders(if (failed) 500 else 200, response.size.toLong())
                exchange.responseBody.use { it.write(response) }
                exchange.close()
            }
            server.start()
        }

        override fun close() = server.stop(0)
    }

    private val media =
        CastMedia(
            "Song",
            null,
            PlaybackResource(
                "song",
                "https://r1.googlevideo.com/videoplayback",
                emptyMap(),
                null,
                null,
                contentLengthBytes = 1024L,
                mimeType = "audio/mp4",
            ),
            180_000L,
        )
}
