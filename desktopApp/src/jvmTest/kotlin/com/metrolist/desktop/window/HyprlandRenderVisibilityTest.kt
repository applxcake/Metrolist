package com.metrolist.desktop.window

import com.sun.jna.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assume.assumeTrue
import java.io.EOFException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.ServerSocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HyprlandRenderVisibilityTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun hidingWaitsForTheAnimationAndRechecksTheCompositor() =
        runTest {
            val events = MutableSharedFlow<Unit>()
            var visible = false
            var queries = 0
            val applied = mutableListOf<Boolean>()
            backgroundScope.launch {
                collectHyprlandVisibility(events, {
                    queries++
                    visible
                }, { applied.add(it) })
            }
            runCurrent()
            events.emit(Unit)
            runCurrent()
            advanceTimeBy(999)
            assertTrue(applied.isEmpty())
            visible = true // Recheck even when a return-to-workspace event was missed.
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(true), applied)
            assertEquals(2, queries)

            visible = false
            events.emit(Unit)
            runCurrent()
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(listOf(true, false), applied)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun returningToTheWorkspaceCancelsPendingHidingAndRestoresImmediately() =
        runTest {
            val events = MutableSharedFlow<Unit>()
            var visible = false
            val applied = mutableListOf<Boolean>()
            backgroundScope.launch {
                collectHyprlandVisibility(events, { visible }, { applied.add(it) })
            }
            runCurrent()
            events.emit(Unit)
            runCurrent()
            advanceTimeBy(500)
            visible = true
            events.emit(Unit)
            runCurrent()
            assertEquals(listOf(true), applied)
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(listOf(true), applied)

            visible = false
            events.emit(Unit)
            runCurrent()
            advanceTimeBy(1_000)
            runCurrent()
            visible = true
            events.emit(Unit)
            runCurrent()
            assertEquals(listOf(true, false, true), applied)
        }

    private val monitors =
        """[
        {"activeWorkspace":{"id":1},"specialWorkspace":{"id":0}},
        {"activeWorkspace":{"id":3},"specialWorkspace":{"id":-99}}
        ]"""

    @Test
    fun pausesOffWorkspaceWithoutUsingKeyboardFocus() {
        assertTrue(visible(workspace = 1)!!)
        assertTrue(visible(workspace = 3)!!)
        assertFalse(visible(workspace = 2)!!)
        assertTrue(visible(workspace = -99)!!)
        assertFalse(visible(workspace = -98)!!)
        assertTrue(visible(workspace = 2, pinned = true)!!)
        assertFalse(visible(workspace = 1, hidden = true)!!)
    }

    @Test
    fun unknownAndAmbiguousWindowsAreNeverClassifiedAsHidden() {
        val client = client(2)
        assertNull(hyprlandWindowVisible("[]", monitors, 42, "Metrolist"))
        assertNull(hyprlandWindowVisible("[$client,$client]", monitors, 42, "Metrolist"))
        assertNull(hyprlandWindowVisible("[$client]", monitors, 43, "Metrolist"))
        assertNull(hyprlandWindowVisible("[$client]", monitors, 42, "Other window"))
        assertNull(hyprlandWindowVisible("[$client]", "[]", 42, "Metrolist"))
        assertNull(hyprlandWindowVisible("[$client]", "[{}]", 42, "Metrolist"))
    }

    @Test
    fun onlyVisibilityEventsTriggerQueries() {
        for (event in listOf(
            "workspace",
            "workspacev2",
            "focusedmon",
            "focusedmonv2",
            "activespecial",
            "activespecialv2",
            "movewindow",
            "movewindowv2",
            "openwindow",
            "closewindow",
            "changefloatingmode",
            "pin",
            "fullscreen",
            "moveworkspace",
            "moveworkspacev2",
            "monitoradded",
            "monitoraddedv2",
            "monitorremoved",
            "monitorremovedv2",
            "createworkspace",
            "destroyworkspace",
            "renameworkspace",
            "activewindow",
            "windowtitlev2",
            "togglegroup",
            "moveintogroup",
            "moveoutofgroup",
            "configreloaded",
            "minimized",
        )) {
            assertTrue(hyprlandEventAffectsVisibility("$event>>payload,with>>delimiters"), event)
        }
        assertTrue(hyprlandEventAffectsVisibility("activespecial>>,DP-1"))
        assertTrue(hyprlandEventAffectsVisibility("configreloaded>>"))
        for (line in listOf("", "workspace", "workspace>2", ">>workspace", "workspacev3>>2", "submap>>workspace", "bell>>")) {
            assertFalse(hyprlandEventAffectsVisibility(line), line)
        }
    }

    @Test
    fun eventSocketCoalescesSplitLinesAndReportsDisconnects() {
        withServer { server, path ->
            runBlocking {
                withTimeout(5_000) {
                    val updates = Channel<Unit>(Channel.UNLIMITED)
                    val observer = async { runCatching { hyprlandVisibilityEvents(path).collect { updates.send(it) } } }
                    runInterruptible(Dispatchers.IO) { server.accept() }.use { client ->
                        updates.receive() // Initial snapshot without an event.
                        client.write(ByteBuffer.wrap("workspace".toByteArray()))
                        client.write(ByteBuffer.wrap(">>2\nworkspacev2>>2,2\nfocusedmon>>DP-1,2\n".toByteArray()))
                        updates.receive()
                        client.write(ByteBuffer.wrap("submap>>resize\nbell>>\n".toByteArray()))
                        assertNull(withTimeoutOrNull(250) { updates.receive() })
                    }
                    assertIs<EOFException>(observer.await().exceptionOrNull())
                }
            }
        }
    }

    @Test
    fun cancellingEventCollectionClosesTheIdleSocket() {
        withServer { server, path ->
            runBlocking {
                withTimeout(5_000) {
                    val observer = async { hyprlandVisibilityEvents(path).first() }
                    runInterruptible(Dispatchers.IO) { server.accept() }.use { client ->
                        observer.await()
                        assertEquals(-1, runInterruptible(Dispatchers.IO) { client.read(ByteBuffer.allocate(1)) })
                    }
                }
            }
        }
    }

    @Test
    fun ipcReadsSplitResponsesAndClosesItsSocket() {
        withServer { server, path ->
            val executor = Executors.newSingleThreadExecutor()
            try {
                val request =
                    executor.submit<String> {
                        server.accept().use { client ->
                            val buffer = ByteBuffer.allocate(64)
                            val count = client.read(buffer)
                            client.write(ByteBuffer.wrap("[".toByteArray()))
                            client.write(ByteBuffer.wrap("{}]".toByteArray()))
                            String(buffer.array(), 0, count)
                        }
                    }
                assertEquals("[{}]", readHyprlandResponse(path, "j/monitors"))
                assertEquals("j/monitors", request.get(2, TimeUnit.SECONDS))
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test
    fun stalledCompositorCannotBlockTheObserverIndefinitely() {
        withServer { _, path ->
            assertFailsWith<IllegalStateException> { readHyprlandResponse(path, "j/clients") }
        }
    }

    private fun visible(
        workspace: Int,
        pinned: Boolean = false,
        hidden: Boolean = false,
    ) = hyprlandWindowVisible("[${client(workspace, pinned, hidden)}]", monitors, 42, "Metrolist")

    private fun client(
        workspace: Int,
        pinned: Boolean = false,
        hidden: Boolean = false,
    ) = """{"pid":42,"title":"Metrolist","mapped":true,"hidden":$hidden,"pinned":$pinned,"workspace":{"id":$workspace}}"""

    private fun withServer(block: (ServerSocketChannel, Path) -> Unit) {
        assumeTrue(Platform.isLinux())
        val directory = Files.createTempDirectory("hypr-test")
        val path = directory.resolve("ipc.sock")
        try {
            ServerSocketChannel.open(StandardProtocolFamily.UNIX).use { server ->
                server.bind(UnixDomainSocketAddress.of(path))
                block(server, path)
            }
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(directory)
        }
    }
}
