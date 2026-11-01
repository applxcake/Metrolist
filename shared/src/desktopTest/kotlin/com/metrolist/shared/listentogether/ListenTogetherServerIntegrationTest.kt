package com.metrolist.shared.listentogether

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.HttpRequestPipeline
import io.ktor.http.URLProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs against a separately built metroserver, without YouTube, audio hardware or production rooms. */
class ListenTogetherServerIntegrationTest {
    @Test
    fun roomControlsAndPlaybackReachBothClients() =
        withRoom { host, guest ->
            host.playback.playing.value = true
            host.manager.publishHostPlaybackChange(trackChanged = false)
            await("guest plays") {
                guest.playback.playing.value && guest.manager.roomState.value
                    ?.isPlaying == true
            }

            host.playback.positionMs.value = 70_000L
            host.manager.sendSeek(70_000L)
            await("playing seek reaches the guest") { guest.playback.positionMs.value in 70_000L..75_000L }
            assertTrue(guest.playback.playing.value)

            host.playback.playing.value = false
            host.manager.publishHostPlaybackChange(trackChanged = false)
            await("guest pauses") {
                !guest.playback.playing.value && guest.manager.roomState.value
                    ?.isPlaying == false
            }

            host.playback.positionMs.value = 42_000L
            host.manager.sendSeek(42_000L)
            await("paused seek reaches playback and room state") {
                guest.playback.positionMs.value == 42_000L && guest.manager.roomState.value
                    ?.position == 42_000L
            }

            host.playback.load(listOf(song("second"), song("third")))
            host.manager.publishHostPlaybackChange(trackChanged = true)
            await("track and queue change") {
                guest.playback.currentSong.value
                    ?.id == "second" &&
                    guest.playback.queue.value
                        .map { it.id } == listOf("second", "third") &&
                    guest.manager.roomState.value
                        ?.currentTrack
                        ?.id == "second" &&
                    guest.manager.roomState.value
                        ?.queue
                        ?.map { it.id } == listOf("third")
            }

            guest.manager.suggestTrack(song("suggested"))
            await("suggestion is visible to both room controls") {
                host.manager.pendingSuggestions.value.size == 1 && guest.manager.submittedSuggestions.value.size == 1
            }
            host.manager.approveSuggestion(
                host.manager.pendingSuggestions.value
                    .single()
                    .id,
            )
            await("approval updates both queues and clears controls") {
                host.manager.pendingSuggestions.value
                    .isEmpty() &&
                    guest.manager.submittedSuggestions.value
                        .isEmpty() &&
                    host.playback.queue.value
                        .map { it.id } == listOf("second", "suggested", "third") &&
                    guest.playback.queue.value
                        .map { it.id } == listOf("second", "suggested", "third")
            }

            guest.manager.leaveRoomAndWait()
            assertLeft(guest)
            await("host removes the departing participant") {
                host.manager.roomState.value
                    ?.users
                    ?.size == 1
            }
            host.manager.leaveRoomAndWait()
            assertLeft(host)
        }

    @Test
    fun guestAndHostRecoverAfterNetworkLoss() =
        withRoom { host, guest ->
            val roomCode =
                host.manager.roomState.value!!
                    .roomCode
            val guestId = guest.manager.userId.value
            val hostId = host.manager.userId.value

            guest.network.disconnect()
            await("guest reconnecting and shown offline to host") {
                guest.manager.connectionState.value == ListenTogetherConnectionState.RECONNECTING &&
                    !guest.manager.roomAuthenticated.value &&
                    host.manager.roomState.value
                        ?.users
                        ?.any { it.userId == guestId && !it.isConnected } == true
            }
            assertTrue(guest.manager.isInRoom.value)
            assertTrue(guest.manager.isGuestPlaybackLocked)
            assertEquals(
                roomCode,
                guest.manager.roomState.value
                    ?.roomCode,
            )
            host.playback.load(listOf(song("offline-change"), song("next")))
            host.playback.positionMs.value = 24_000L
            host.manager.publishHostPlaybackChange(trackChanged = true)
            await("host publishes the offline change") {
                host.manager.roomState.value
                    ?.currentTrack
                    ?.id == "offline-change"
            }

            guest.network.restore()
            await("guest rejoins the same room and catches up") {
                guest.manager.roomAuthenticated.value && guest.manager.userId.value == guestId &&
                    guest.playback.currentSong.value
                        ?.id == "offline-change" &&
                    guest.playback.positionMs.value == 24_000L &&
                    guest.playback.queue.value
                        .map { it.id } == listOf("offline-change", "next") &&
                    host.manager.roomState.value
                        ?.users
                        ?.all { it.isConnected } == true
            }
            assertEquals(
                roomCode,
                guest.manager.roomState.value
                    ?.roomCode,
            )
            assertEquals(ListenTogetherRoomRole.GUEST, guest.manager.role.value)
            assertFalse(guest.manager.joinRequestPending.value)
            val loadsBeforeHostReconnect = guest.playback.loads.value

            host.network.disconnect()
            await("host reconnecting and shown offline to guest") {
                host.manager.connectionState.value == ListenTogetherConnectionState.RECONNECTING &&
                    !host.manager.roomAuthenticated.value &&
                    guest.manager.roomState.value
                        ?.users
                        ?.any { it.userId == hostId && !it.isConnected } == true
            }
            host.playback.positionMs.value = 55_000L
            host.network.restore()
            await("host resumes publication without reloading the guest track") {
                host.manager.roomAuthenticated.value && guest.playback.positionMs.value == 55_000L &&
                    guest.manager.roomState.value
                        ?.users
                        ?.all { it.isConnected } == true
            }
            assertEquals(hostId, host.manager.userId.value)
            assertEquals(ListenTogetherRoomRole.HOST, host.manager.role.value)
            assertEquals(
                roomCode,
                host.manager.roomState.value
                    ?.roomCode,
            )
            assertEquals(loadsBeforeHostReconnect, guest.playback.loads.value)
            assertTrue(
                host.manager.pendingJoinRequests.value
                    .isEmpty(),
            )

            host.playback.playing.value = true
            host.manager.publishHostPlaybackChange(trackChanged = false)
            await("playback still synchronizes after both reconnects") { guest.playback.playing.value }
        }

    @Test
    fun retryControlRestoresRoomAfterReconnectAttemptsAreExhausted() =
        withRoom { host, guest ->
            val guestId = guest.manager.userId.value
            host.playback.playing.value = true
            host.manager.publishHostPlaybackChange(trackChanged = false)
            await("guest plays before network loss") { guest.playback.playing.value }
            guest.network.disconnect()
            host.playback.playing.value = false
            host.manager.publishHostPlaybackChange(trackChanged = false)
            await("retry control becomes available") { guest.manager.connectionState.value == ListenTogetherConnectionState.ERROR }
            assertTrue(guest.manager.isInRoom.value)
            assertTrue(guest.manager.isGuestPlaybackLocked)
            assertFalse(guest.manager.roomAuthenticated.value)

            guest.network.restore()
            guest.manager.retryConnection()
            await("retry authenticates the saved session") {
                guest.manager.roomAuthenticated.value && !guest.playback.playing.value &&
                    host.manager.roomState.value
                        ?.users
                        ?.all { it.isConnected } == true
            }
            assertEquals(guestId, guest.manager.userId.value)
            assertEquals(ListenTogetherConnectionState.CONNECTED, guest.manager.connectionState.value)
            guest.manager.leaveRoomAndWait()
            assertLeft(guest)
        }

    private fun withRoom(test: suspend (Client, Client) -> Unit) =
        runBlocking {
            val binary = System.getenv("METROLIST_TEST_METROSERVER_BINARY")
            assumeTrue("Set METROLIST_TEST_METROSERVER_BINARY to a built metroserver executable", !binary.isNullOrBlank())
            require(File(binary!!).canExecute()) { "Metroserver executable is not runnable: $binary" }
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val directory = Files.createTempDirectory("listen-together-server-").toFile()
            val port = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
            val log = File(directory, "server.log")
            var process: Process? = null
            try {
                process =
                    ProcessBuilder(File(binary).absolutePath)
                        .directory(directory)
                        .redirectErrorStream(true)
                        .redirectOutput(log)
                        .apply {
                            environment()["PORT"] = port.toString()
                            environment()["DATABASE_FILE"] = File(directory, "rooms.db").absolutePath
                            environment().remove("UA_POLICY_FILE")
                            environment().remove("UA_ADMIN_TOKEN")
                        }.start()
                await("metroserver starts") {
                    check(process.isAlive) { log.readText() }
                    runCatching { Socket("127.0.0.1", port).use { } }.isSuccess
                }
                Client(port).use { host ->
                    Client(port).use { guest ->
                        host.manager.setAutoApproveJoinRequests(false)
                        host.manager.setAutoApproveSongSuggestions(false)
                        host.playback.load(listOf(song("first"), song("second")))
                        assertTrue(host.manager.createRoom("Host"))
                        await("room creation") { host.manager.isInRoom.value && host.manager.roomAuthenticated.value }
                        assertEquals(ListenTogetherRoomRole.HOST, host.manager.role.value)
                        val roomCode = assertNotNull(host.manager.roomState.value).roomCode
                        assertEquals(8, roomCode.length)
                        assertTrue(guest.manager.joinRoom(roomCode, "Guest"))
                        await("join approval controls") {
                            guest.manager.joinRequestSubmitted.value && host.manager.pendingJoinRequests.value.size == 1
                        }
                        assertTrue(guest.manager.joinRequestPending.value)
                        assertFalse(guest.manager.isInRoom.value)
                        val request =
                            host.manager.pendingJoinRequests.value
                                .single()
                        assertEquals("Guest", request.username)
                        host.manager.approveJoin(request.userId)
                        await("both clients enter the room with its track") {
                            guest.manager.roomAuthenticated.value && guest.manager.isInRoom.value &&
                                host.manager.pendingJoinRequests.value
                                    .isEmpty() &&
                                host.manager.roomState.value
                                    ?.users
                                    ?.size == 2 &&
                                guest.manager.roomState.value
                                    ?.users
                                    ?.size == 2 &&
                                guest.playback.currentSong.value
                                    ?.id == "first"
                        }
                        assertEquals(ListenTogetherRoomRole.GUEST, guest.manager.role.value)
                        assertEquals(
                            roomCode,
                            guest.manager.roomState.value
                                ?.roomCode,
                        )
                        assertEquals(
                            host.manager.userId.value,
                            guest.manager.roomState.value
                                ?.hostId,
                        )
                        assertFalse(guest.manager.joinRequestPending.value)
                        assertFalse(guest.manager.joinRequestSubmitted.value)
                        test(host, guest)
                    }
                }
            } catch (failure: Throwable) {
                throw AssertionError("Local metroserver log:\n${log.takeIf { it.exists() }?.readText()}", failure)
            } finally {
                process?.destroy()
                if (process?.waitFor(5, TimeUnit.SECONDS) == false) {
                    process.destroyForcibly().waitFor(5, TimeUnit.SECONDS)
                }
                directory.deleteRecursively()
                Settings.replaceSharedForTest(null)
            }
        }

    private suspend fun await(
        description: String,
        condition: () -> Boolean,
    ) {
        try {
            withTimeout(15_000L) { while (!condition()) delay(10L) }
        } catch (failure: Exception) {
            throw AssertionError("Timed out waiting for $description", failure)
        }
    }

    private fun assertLeft(client: Client) {
        assertFalse(client.manager.isInRoom.value)
        assertFalse(client.manager.roomAuthenticated.value)
        assertFalse(client.manager.isGuestPlaybackLocked)
        assertNull(client.manager.roomState.value)
        assertEquals(ListenTogetherRoomRole.NONE, client.manager.role.value)
        assertEquals(ListenTogetherConnectionState.DISCONNECTED, client.manager.connectionState.value)
    }

    private class Client(
        serverPort: Int,
    ) : AutoCloseable {
        val network = NetworkLink(serverPort)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val httpClient =
            HttpClient(CIO) { install(WebSockets) }.also { client ->
                // Cleartext is confined to this injected loopback client, as in the lifecycle tests.
                client.requestPipeline.intercept(HttpRequestPipeline.Before) {
                    check(context.url.host == "127.0.0.1" && context.url.port == network.port)
                    context.url.protocol = URLProtocol.WS
                }
            }
        val playback = FakePlayback()
        val manager =
            ListenTogetherManager(
                callerScope = scope,
                httpClient = httpClient,
                playback = playback,
                resolver = ListenTogetherTrackResolver { it.toSongItem() },
                monotonicClockMs = { System.nanoTime() / 1_000_000L },
                wallClockMs = System::currentTimeMillis,
                timestampFormatter = Long::toString,
                sessionPersistenceEnabled = false,
                reconnectDelayMillis = { 500L },
            ).apply { setServerUrl("wss://127.0.0.1:${network.port}/ws") }

        override fun close() {
            manager.close()
            httpClient.close()
            scope.cancel()
            network.close()
        }
    }

    /** Cuts real TCP connections and refuses new ones until the test restores the link. */
    private class NetworkLink(
        private val serverPort: Int,
    ) : AutoCloseable {
        private val listener = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        private val workers = Executors.newCachedThreadPool()
        private val sockets = mutableSetOf<Socket>()
        private var online = true
        val port: Int = listener.localPort

        init {
            workers.submit {
                while (!listener.isClosed) {
                    val downstream = runCatching { listener.accept() }.getOrNull() ?: break
                    synchronized(sockets) {
                        if (!online) {
                            downstream.close()
                        } else {
                            val upstream = Socket("127.0.0.1", serverPort)
                            sockets += downstream
                            sockets += upstream
                            forward(downstream, upstream)
                            forward(upstream, downstream)
                        }
                    }
                }
            }
        }

        private fun forward(
            source: Socket,
            destination: Socket,
        ) {
            workers.submit {
                try {
                    source.getInputStream().copyTo(destination.getOutputStream())
                } catch (_: IOException) {
                    // Closing either side models a lost network connection.
                } finally {
                    source.close()
                    destination.close()
                    synchronized(sockets) {
                        sockets -= source
                        sockets -= destination
                    }
                }
            }
        }

        fun disconnect() =
            synchronized(sockets) {
                online = false
                sockets.toList().forEach { it.close() }
            }

        fun restore() = synchronized(sockets) { online = true }

        override fun close() {
            listener.close()
            disconnect()
            workers.shutdownNow()
            check(workers.awaitTermination(5, TimeUnit.SECONDS)) { "Network link workers did not stop" }
        }
    }

    private class FakePlayback : ListenTogetherPlayback {
        override val connected = MutableStateFlow(true)
        override val currentSong = MutableStateFlow<SongItem?>(null)
        override val playing = MutableStateFlow(false)
        override val positionMs = MutableStateFlow(0L)
        override val durationMs = MutableStateFlow(180_000L)
        override val volume = MutableStateFlow(1f)
        override val queue = MutableStateFlow<List<SongItem>>(emptyList())
        override val readiness = MutableStateFlow(PlaybackReadiness.READY)
        val loads = MutableStateFlow(0)

        fun load(
            songs: List<SongItem>,
            index: Int = 0,
        ) {
            queue.value = songs
            currentSong.value = songs.getOrNull(index)
            positionMs.value = 0L
            loads.value++
        }

        override fun currentQueueTitle(): String? = null

        override fun currentQueueIndex(): Int = queue.value.indexOf(currentSong.value)

        override fun playbackSpeed() = 1f

        override suspend fun playQueueFromRemote(
            songs: List<SongItem>,
            startIndex: Int,
            title: String?,
        ) = load(songs, startIndex)

        override fun setQueueTitleFromRemote(title: String?) = Unit

        override suspend fun replaceUpcomingQueueFromRemote(songs: List<SongItem>) {
            queue.value = queue.value.take(currentQueueIndex() + 1) + songs
        }

        override suspend fun addToQueueFromRemote(song: SongItem) {
            queue.value += song
        }

        override suspend fun skipToNextFromRemote() = load(queue.value, currentQueueIndex() + 1)

        override suspend fun skipToPreviousFromRemote() = load(queue.value, currentQueueIndex() - 1)

        override suspend fun setPlayingFromRemote(playing: Boolean) {
            this.playing.value = playing
        }

        override suspend fun seekToFromRemote(positionMs: Long) {
            this.positionMs.value = positionMs
        }

        override suspend fun setPlaybackSpeedFromRemote(speed: Float) = Unit

        override suspend fun setVolumeFromRemote(volume: Float) {
            this.volume.value = volume
        }
    }

    private fun song(id: String) = SongItem(id = id, title = id, artists = emptyList(), album = null, thumbnail = null)
}
