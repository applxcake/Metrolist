package com.metrolist.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.awt.ComposeWindow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.beans.PropertyChangeListener
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.ClosedByInterruptException
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference

// Off-workspace buffer swaps can block the EDT and delay media commands on Hyprland (#345).
@Composable
internal fun ObserveHyprlandRenderVisibility(
    window: ComposeWindow,
    onVisibilityChanged: (Boolean) -> Unit,
) {
    val instance = System.getenv("HYPRLAND_INSTANCE_SIGNATURE")?.takeIf(String::isNotBlank) ?: return
    val runtime = System.getenv("XDG_RUNTIME_DIR")?.takeIf(String::isNotBlank) ?: return
    val scope = rememberCoroutineScope()
    DisposableEffect(window, instance, runtime, onVisibilityChanged) {
        val title = AtomicReference(window.title)
        val listener = PropertyChangeListener { title.set(window.title) }
        window.addPropertyChangeListener("title", listener)
        val socket = Path.of(runtime, "hypr", instance, ".socket.sock")
        val events = socket.resolveSibling(".socket2.sock")
        val pid = ProcessHandle.current().pid()
        val job =
            scope.launch(Dispatchers.IO) {
                suspend fun setVisible(visible: Boolean) {
                    withContext(Dispatchers.Main) {
                        onVisibilityChanged(visible)
                        // Skiko's Linux redrawer skips non-showing layers, preserving its normal vsync/frame limiter.
                        window.findSkiaLayer()?.let { layer ->
                            if (layer.isVisible != visible) {
                                layer.isVisible = visible
                                if (visible) layer.needRender()
                            }
                        }
                    }
                }
                var retryDelay = 250L
                while (isActive) {
                    try {
                        collectHyprlandVisibility(
                            events = hyprlandVisibilityEvents(events),
                            queryVisibility = {
                                retryDelay = 250L
                                runCatching {
                                    hyprlandWindowVisible(
                                        readHyprlandResponse(socket, "j/clients"),
                                        readHyprlandResponse(socket, "j/monitors"),
                                        pid,
                                        title.get(),
                                    )
                                }.getOrNull() ?: true
                            },
                            setVisible = ::setVisible,
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        setVisible(true)
                    }
                    delay(retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(8_000L)
                }
            }
        onDispose {
            job.cancel()
            window.removePropertyChangeListener("title", listener)
            window.findSkiaLayer()?.isVisible = true
        }
    }
}

internal suspend fun collectHyprlandVisibility(
    events: Flow<Unit>,
    queryVisibility: () -> Boolean,
    setVisible: suspend (Boolean) -> Unit,
) {
    events.collectLatest {
        if (queryVisibility()) {
            setVisible(true)
        } else {
            // Keep the last workspace visible through the compositor's transition animation.
            delay(1_000)
            setVisible(queryVisibility())
        }
    }
}

@OptIn(FlowPreview::class)
internal fun hyprlandVisibilityEvents(socket: Path) =
    channelFlow {
        try {
            runInterruptible(Dispatchers.IO) {
                SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
                    channel.connect(UnixDomainSocketAddress.of(socket))
                    // Subscribe before the initial snapshot so workspace changes cannot be missed.
                    trySend(Unit)
                    val reader = Channels.newInputStream(channel).bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: throw EOFException("Hyprland event socket closed")
                        if (hyprlandEventAffectsVisibility(line)) trySend(Unit)
                    }
                }
            }
        } catch (interrupted: ClosedByInterruptException) {
            ensureActive()
            throw interrupted
        }
    }.conflate().debounce(100)

internal fun hyprlandEventAffectsVisibility(line: String): Boolean =
    when (line.substringBefore(">>", "").removeSuffix("v2")) {
        "workspace", "focusedmon", "activespecial", "movewindow", "openwindow", "closewindow",
        "changefloatingmode", "pin", "fullscreen", "moveworkspace", "monitoradded", "monitorremoved",
        "createworkspace", "destroyworkspace", "renameworkspace", "activewindow", "windowtitle",
        "togglegroup", "moveintogroup", "moveoutofgroup", "configreloaded", "minimized",
        -> true

        else -> false
    }

// Unknown/ambiguous compositor state must never hide a potentially visible window.
internal fun hyprlandWindowVisible(
    clientsJson: String,
    monitorsJson: String,
    pid: Long,
    title: String,
): Boolean? {
    val clients = Json.parseToJsonElement(clientsJson) as? JsonArray ?: return null
    val monitors = Json.parseToJsonElement(monitorsJson) as? JsonArray ?: return null
    val client =
        clients.mapNotNull { it as? JsonObject }.singleOrNull {
            it["pid"]?.jsonPrimitive?.longOrNull == pid && it["title"]?.jsonPrimitive?.contentOrNull == title
        } ?: return null
    if (client["mapped"]?.jsonPrimitive?.booleanOrNull != true) return null
    if (client["hidden"]?.jsonPrimitive?.booleanOrNull == true) return false
    val pinned = client["pinned"]?.jsonPrimitive?.booleanOrNull ?: return null
    if (pinned) return true
    val workspace = (client["workspace"] as? JsonObject)?.get("id")?.jsonPrimitive?.intOrNull ?: return null
    if (monitors.isEmpty()) return null
    val visibleWorkspaces =
        monitors.flatMap { element ->
            val monitor = element as? JsonObject ?: return null
            listOf("activeWorkspace", "specialWorkspace").map { key ->
                (monitor[key] as? JsonObject)?.get("id")?.jsonPrimitive?.intOrNull ?: return null
            }
        }
    return workspace in visibleWorkspaces
}

internal fun readHyprlandResponse(
    socket: Path,
    request: String,
): String {
    SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
        channel.configureBlocking(false)
        Selector.open().use { selector ->
            channel.register(selector, SelectionKey.OP_CONNECT)
            val deadline = System.nanoTime() + 500_000_000L

            fun awaitReady(operation: Int) {
                val remainingMs = (deadline - System.nanoTime()) / 1_000_000L
                check(remainingMs > 0) { "Hyprland IPC timed out" }
                channel.keyFor(selector).interestOps(operation)
                selector.select(remainingMs.coerceAtLeast(1))
                selector.selectedKeys().clear()
            }
            if (!channel.connect(UnixDomainSocketAddress.of(socket))) {
                while (!channel.finishConnect()) awaitReady(SelectionKey.OP_CONNECT)
            }
            val input = ByteBuffer.wrap(request.toByteArray(Charsets.UTF_8))
            while (input.hasRemaining()) {
                if (channel.write(input) == 0) awaitReady(SelectionKey.OP_WRITE)
            }
            val output = ByteArrayOutputStream()
            val buffer = ByteBuffer.allocate(8192)
            while (true) {
                val count = channel.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    awaitReady(SelectionKey.OP_READ)
                } else {
                    check(output.size() + count <= 1024 * 1024) { "Hyprland IPC response too large" }
                    output.write(buffer.array(), 0, count)
                    buffer.clear()
                }
            }
            return output.toString(Charsets.UTF_8)
        }
    }
}
