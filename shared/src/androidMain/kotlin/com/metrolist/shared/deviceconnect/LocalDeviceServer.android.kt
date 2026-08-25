/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Local DeviceConnect WebSocket server (Android). Hosts a Ktor CIO server on the
 * LAN. Bind is to all interfaces; the device's LAN address is advertised via mDNS
 * (see DeviceNetwork / DeviceDiscovery).
 */

package com.metrolist.shared.deviceconnect

import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.flow
import java.net.ServerSocket

actual class LocalDeviceServer {
    private var engine: EmbeddedServer<*, *>? = null

    actual fun start(
        port: Int,
        onChannel: suspend (DeviceChannel) -> Unit,
    ): Int {
        // Ktor does not expose the bound port through a public API on Android, so we
        // reserve a free port via a probe socket and let Ktor bind it. A freshly closed
        // listening socket has no TIME_WAIT, so the rebind is reliable. Retry with a new
        // port if the bind is ever refused.
        var lastError: Throwable? = null
        repeat(20) {
            val probe = ServerSocket(0)
            val candidate = probe.localPort
            probe.close()
            try {
                val server =
                    embeddedServer(CIO, port = candidate) {
                        install(WebSockets) {
                            maxFrameSize = DEVICE_CONNECT_MAX_FRAME_BYTES
                        }
                        routing {
                            webSocket("/connect") {
                                onChannel(ServerDeviceChannel(this))
                            }
                        }
                    }
                server.start(wait = false)
                engine = server
                return candidate
            } catch (e: Throwable) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Unable to start DeviceConnect server")
    }

    actual fun stop() {
        engine?.stop(1000, 2000)
        engine = null
    }

    private class ServerDeviceChannel(
        private val session: DefaultWebSocketServerSession,
    ) : DeviceChannel {
        override val remoteHost: String? =
            runCatching { session.call.request.local.remoteHost }.getOrNull()

        override val incoming =
            flow {
                session.incoming.consumeEach { frame ->
                    if (frame is Frame.Text) emit(frame.readText())
                }
            }

        override suspend fun send(text: String) {
            session.send(Frame.Text(text))
        }

        override suspend fun close() {
            try {
                session.close()
            } catch (_: Exception) {
            }
        }
    }
}
