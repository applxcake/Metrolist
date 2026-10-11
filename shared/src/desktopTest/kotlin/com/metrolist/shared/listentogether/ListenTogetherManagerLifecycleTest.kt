package com.metrolist.shared.listentogether

import com.metrolist.listentogether.codec.MessageCodec
import com.metrolist.shared.listentogether.network.ErrorPayload
import com.metrolist.shared.listentogether.network.JoinRejectedPayload
import com.metrolist.shared.listentogether.network.JoinRoomPayload
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.PlaybackActions
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.RoomCreatedPayload
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.ServerCapabilities
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.mobile.MobileDeepLink
import com.metrolist.shared.ui.mobile.MobileRoute
import com.metrolist.shared.ui.mobile.resolveMobileDeepLink
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.HttpRequestPipeline
import io.ktor.http.URLProtocol
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import io.ktor.server.cio.CIO as ServerCIO
import io.ktor.server.websocket.WebSockets as ServerWebSockets

class ListenTogetherManagerLifecycleTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun `handoff rejects a server URL outside the shared policy`() =
        runBlocking {
            val callerScope = CoroutineScope(Job() + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("An invalid handoff must not connect") })
            val manager = handoffManager(callerScope, client, sessionPersistenceEnabled = false)
            val originalUrl = manager.serverUrl.value
            try {
                assertFalse(
                    manager.resumeFromHandoff(
                        ListenTogetherResumeBundle(
                            sessionToken = "session",
                            roomCode = "ROOM1234",
                            username = "Listener",
                            serverUrl = "ws://127.0.0.1/ws",
                            sessionAgeMs = 0L,
                            roleHint = ListenTogetherRoomRole.HOST,
                        ),
                    ),
                )
                assertEquals(originalUrl, manager.serverUrl.value)
                assertFalse(manager.hasActiveOrPendingRoom)
            } finally {
                manager.close()
                client.close()
                callerScope.cancel()
            }
        }

    @Test
    fun `device follower cannot create join or restore an independent room`() {
        val callerScope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val client = HttpClient(MockEngine { error("A follower must not connect independently") })
        val manager =
            ListenTogetherManager(
                callerScope = callerScope,
                httpClient = client,
                playback = FakePlayback(),
                resolver = ListenTogetherTrackResolver { null },
                monotonicClockMs = { 1L },
                wallClockMs = { 1L },
                timestampFormatter = { "time" },
                sessionPersistenceEnabled = false,
            )
        try {
            manager.setUsername("kept")
            assertTrue(manager.setPlaybackParticipationAllowed(false))
            assertFalse(manager.createRoom("ignored-create"))
            assertFalse(manager.joinRoom("ROOM123", "ignored-join"))
            assertEquals("kept", manager.username.value)
            manager.connect()
            assertFalse(manager.hasActiveOrPendingRoom)
            assertEquals(manager.connectionState.value, ListenTogetherConnectionState.DISCONNECTED)
            assertTrue(manager.setPlaybackParticipationAllowed(true))
            assertTrue(manager.createRoom("listener"))
            assertEquals("listener", manager.username.value)
            assertTrue(manager.hasActiveOrPendingRoom)
            assertFalse(manager.setPlaybackParticipationAllowed(false))
        } finally {
            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `close leaves caller scope and injected client alive`() {
        Settings.shared.listenTogetherDesktopSession = ""
        val callerJob = Job()
        val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
        val client = HttpClient(MockEngine { error("No request expected") })
        val manager =
            ListenTogetherManager(
                callerScope = callerScope,
                httpClient = client,
                playback = FakePlayback(),
                resolver = ListenTogetherTrackResolver { null },
                monotonicClockMs = { 0L },
                wallClockMs = { 0L },
                timestampFormatter = { "time" },
            )

        manager.close()

        assertTrue(callerJob.isActive)
        assertEquals(client.coroutineContext[Job]?.isActive, true)
        client.close()
        callerScope.cancel()
    }

    @Test
    fun `applyHostVolume does not unmute guest when muted`() {
        runBlocking {
            Settings.shared.listenTogetherSyncHostVolume = true
            val callerJob = Job()
            val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("No request expected") })
            val playback = FakePlayback()
            playback.volume.value = 0f
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = playback,
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { 0L },
                    wallClockMs = { 0L },
                    timestampFormatter = { "time" },
                )
            manager.setGuestRoomStateForTesting(inRoom = true)

            manager.applyHostVolume(0.8f)

            assertEquals(null, playback.lastRemoteVolume)

            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `applyHostVolume updates volume when guest is unmuted`() {
        runBlocking {
            Settings.shared.listenTogetherSyncHostVolume = true
            val callerJob = Job()
            val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("No request expected") })
            val playback = FakePlayback()
            playback.volume.value = 0.5f
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = playback,
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { 0L },
                    wallClockMs = { 0L },
                    timestampFormatter = { "time" },
                )
            manager.setGuestRoomStateForTesting(inRoom = true)

            manager.applyHostVolume(0.8f)

            assertEquals(0.8f, playback.lastRemoteVolume)

            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `terminal error cleans up room state and clears persisted session`() {
        runBlocking {
            Settings.shared.listenTogetherDesktopSession =
                "token\n---\nROOM\n---\nuser\n---\ntrue\n---\n123\n---\nwss://metroserverx.meowery.eu/ws"
            val callerJob = Job()
            val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("No request expected") })
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = FakePlayback(),
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { 0L },
                    wallClockMs = { 0L },
                    timestampFormatter = { "time" },
                )
            manager.setGuestRoomStateForTesting(inRoom = true)

            val codec = MessageCodec()
            val errorFrame = codec.encode(MessageTypes.ERROR, ErrorPayload("session_expired", "Session expired"))
            manager.handleBinary(errorFrame)

            assertFalse(manager.isInRoom.value)
            assertEquals(ListenTogetherRoomRole.NONE, manager.role.value)
            assertNull(manager.roomState.value)
            assertEquals("", Settings.shared.listenTogetherDesktopSession)

            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `queue actions after terminal cleanup do not change local queue`() {
        runBlocking {
            val callerJob = Job()
            val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("No request expected") })
            val playback = FakePlayback()
            val localSong =
                SongItem(
                    id = "local-song",
                    title = "Local Song",
                    thumbnail = null,
                    artists = emptyList(),
                    album = null,
                )
            playback.queue.value = listOf(localSong)
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = playback,
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { 0L },
                    wallClockMs = { 0L },
                    timestampFormatter = { "time" },
                )
            manager.handleReconnected(
                ReconnectedPayload(
                    roomCode = "TEST1234",
                    userId = "guest",
                    state =
                        RoomState(
                            roomCode = "TEST1234",
                            hostId = "host",
                            users = emptyList(),
                            currentTrack = null,
                            isPlaying = false,
                            position = 0L,
                            lastUpdate = 0L,
                        ),
                    isHost = false,
                ),
            )
            val codec = MessageCodec()
            manager.handleBinary(codec.encode(MessageTypes.ERROR, ErrorPayload("session_not_found", "Session expired")))
            manager.handleBinary(
                codec.encode(
                    MessageTypes.SYNC_PLAYBACK,
                    PlaybackActionPayload(action = PlaybackActions.QUEUE_CLEAR, revision = 1L),
                ),
            )

            assertEquals(listOf(localSong), playback.queue.value)

            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `not_in_room error cleans up room state`() {
        runBlocking {
            val callerJob = Job()
            val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("No request expected") })
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = FakePlayback(),
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { 0L },
                    wallClockMs = { 0L },
                    timestampFormatter = { "time" },
                )
            manager.setGuestRoomStateForTesting(inRoom = true)

            val codec = MessageCodec()
            val errorFrame = codec.encode(MessageTypes.ERROR, ErrorPayload("not_in_room", "You are not in a room"))
            manager.handleBinary(errorFrame)

            assertFalse(manager.isInRoom.value)
            assertEquals(ListenTogetherRoomRole.NONE, manager.role.value)

            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `reconnecting as host with matching track sets host role and active room`() {
        runBlocking {
            val callerJob = Job()
            val callerScope = CoroutineScope(callerJob + Dispatchers.Unconfined)
            val client = HttpClient(MockEngine { error("No request expected") })
            val playback = FakePlayback()
            val song =
                SongItem(
                    id = "song-123",
                    title = "Test Song",
                    thumbnail = null,
                    artists = emptyList(),
                    album = null,
                )
            playback.currentSong.value = song
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = playback,
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { 0L },
                    wallClockMs = { 0L },
                    timestampFormatter = { "time" },
                )

            val trackInfo =
                TrackInfo(
                    id = "song-123",
                    title = "Test Song",
                    artist = "",
                    album = null,
                    duration = 180_000L,
                    thumbnail = null,
                )
            val state =
                RoomState(
                    roomCode = "TEST1234",
                    hostId = "host-1",
                    users = emptyList(),
                    currentTrack = trackInfo,
                    isPlaying = true,
                    position = 50_000L,
                    lastUpdate = 1000L,
                    volume = 1f,
                )
            manager.handleReconnected(
                ReconnectedPayload(
                    roomCode = "TEST1234",
                    userId = "host-1",
                    state = state,
                    isHost = true,
                ),
            )

            assertTrue(manager.isInRoom.value)
            assertEquals(ListenTogetherRoomRole.HOST, manager.role.value)
            assertEquals("TEST1234", manager.roomState.value?.roomCode)
            assertEquals(
                "song-123",
                manager.roomState.value
                    ?.currentTrack
                    ?.id,
            )

            manager.close()
            client.close()
            callerScope.cancel()
        }
    }

    @Test
    fun `host publishes paused seek and same ID occurrence once through negotiated websocket`() =
        runBlocking {
            val codec = MessageCodec()
            val actions = MutableStateFlow<List<PlaybackActionPayload>>(emptyList())
            val server =
                embeddedServer(ServerCIO, host = "127.0.0.1", port = 0, watchPaths = emptyList()) {
                    install(ServerWebSockets)
                    routing {
                        webSocket("/ws") {
                            for (frame in incoming) {
                                if (frame !is Frame.Binary) continue
                                val (type, bytes) = codec.decode(frame.data)
                                when (type) {
                                    MessageTypes.CLIENT_CAPABILITIES -> {
                                        send(
                                            Frame.Binary(
                                                true,
                                                codec.encode(
                                                    MessageTypes.SERVER_CAPABILITIES,
                                                    ServerCapabilities(
                                                        supportsProtobuf = true,
                                                        supportsCompression = false,
                                                        serverVersion = "test",
                                                    ),
                                                ),
                                            ),
                                        )
                                    }

                                    MessageTypes.CREATE_ROOM -> {
                                        send(
                                            Frame.Binary(
                                                true,
                                                codec.encode(
                                                    MessageTypes.ROOM_CREATED,
                                                    RoomCreatedPayload("ROOM123", "host", "test-session"),
                                                ),
                                            ),
                                        )
                                    }

                                    MessageTypes.PLAYBACK_ACTION -> {
                                        actions.value += codec.decodePayload(type, bytes) as PlaybackActionPayload
                                    }
                                }
                            }
                        }
                    }
                }.start(wait = false)
            val port =
                server.engine
                    .resolvedConnectors()
                    .single()
                    .port
            val client = HttpClient(CIO) { install(WebSockets) }
            // Only the injected test client uses cleartext loopback; production URL policy stays intact.
            client.requestPipeline.intercept(HttpRequestPipeline.Before) {
                check(context.url.host == "127.0.0.1" && context.url.port == port)
                context.url.protocol = URLProtocol.WS
            }
            val song = SongItem("same", "Track", null, emptyList(), null)
            val playback =
                FakePlayback().apply {
                    connected.value = true
                    currentSong.value = song
                    queue.value = listOf(song, song)
                    readiness.value = PlaybackReadiness.READY
                    durationMs.value = 180_000L
                }
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val previousServerUrl = Settings.shared.listenTogetherServerUrl
            val previousUsername = Settings.shared.listenTogetherUsername
            val manager =
                ListenTogetherManager(
                    callerScope = callerScope,
                    httpClient = client,
                    playback = playback,
                    resolver = ListenTogetherTrackResolver { null },
                    monotonicClockMs = { System.nanoTime() / 1_000_000L },
                    wallClockMs = System::currentTimeMillis,
                    timestampFormatter = { it.toString() },
                    sessionPersistenceEnabled = false,
                )
            try {
                manager.setServerUrl("wss://127.0.0.1:$port/ws")
                manager.createRoom("listener")
                withTimeout(8_000L.milliseconds) { manager.isInRoom.first { it } }
                manager.publishHostPlaybackChange(trackChanged = true)
                withTimeout(5_000L.milliseconds) { actions.first { messages -> messages.any { it.action == PlaybackActions.PAUSE } } }

                playback.positionMs.value = 45_000L
                manager.publishHostPlaybackChange(trackChanged = false, seekPositionMs = 45_000L)
                withTimeout(5_000L.milliseconds) {
                    actions.first { messages ->
                        messages.any { it.action == PlaybackActions.SEEK && it.position == 45_000L }
                    }
                }
                assertFalse(playback.playing.value)
                assertTrue(actions.value.none { it.action == PlaybackActions.PLAY })

                // The song StateFlow remains equal; only the actual playback occurrence changes.
                playback.queueIndex = 1
                playback.instanceId = 2L
                playback.positionMs.value = 0L
                manager.publishHostPlaybackChange(trackChanged = true)
                withTimeout(5_000L.milliseconds) {
                    actions.first { messages ->
                        messages.count { it.action == PlaybackActions.PAUSE } == 2
                    }
                }
                manager.publishHostPlaybackChange(trackChanged = true)
                manager.publishHostPlaybackChange(trackChanged = false)
                delay(1_000L.milliseconds) // Include a normal 800ms host observer tick after both bridge notifications.

                val changes = actions.value.filter { it.action == PlaybackActions.CHANGE_TRACK }
                assertEquals(listOf("same", "same"), changes.map { it.trackId })
                assertEquals(listOf(1, 0), changes.map { it.queue.orEmpty().size })
                assertEquals(1, actions.value.count { it.action == PlaybackActions.SEEK })
                assertEquals(2, actions.value.count { it.action == PlaybackActions.PAUSE })
                assertTrue(actions.value.none { it.action == PlaybackActions.PLAY })
            } finally {
                manager.close()
                client.close()
                callerScope.cancel()
                server.stop(0L, 1_000L)
                Settings.shared.listenTogetherServerUrl = previousServerUrl
                Settings.shared.listenTogetherUsername = previousUsername
            }
        }

    @Test
    fun `room handoff waits for old socket and trusts the server guest role`() =
        runBlocking {
            val server = HandoffTestServer(reconnectAsHost = false)
            val client = loopbackClient(server.port())
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val oldManager = handoffManager(callerScope, client, sessionPersistenceEnabled = true)
            val successor = handoffManager(callerScope, client, sessionPersistenceEnabled = false)
            try {
                oldManager.setServerUrl("wss://127.0.0.1:${server.port()}/ws")
                oldManager.createRoom("Listener")
                withTimeout(8_000L.milliseconds) { oldManager.isInRoom.first { it } }

                val bundle = requireNotNull(oldManager.exportResumeBundle())
                assertEquals("handoff-session", bundle.sessionToken)
                assertEquals("ROOM123", bundle.roomCode)
                assertEquals("Listener", bundle.username)
                assertEquals(ListenTogetherRoomRole.HOST, bundle.roleHint)
                assertTrue(bundle.sessionAgeMs >= 0L)

                val resumed = async { successor.resumeFromHandoff(bundle) }
                withTimeout(5_000L.milliseconds) { server.reconnectRequests.first { it == 1 } }
                withTimeout(5_000L.milliseconds) {
                    successor.connectionState.first { it == ListenTogetherConnectionState.RECONNECTING }
                }
                assertFalse(resumed.isCompleted)
                assertFalse(successor.isInRoom.value)

                assertTrue(withTimeout(5_000L.milliseconds) { oldManager.detachForHandoff() })
                assertFalse(oldManager.hasActiveOrPendingRoom)
                assertEquals(null, oldManager.exportResumeBundle())
                assertEquals(ListenTogetherConnectionState.DISCONNECTED, oldManager.connectionState.value)
                assertEquals("", Settings.shared.listenTogetherDesktopSession)

                assertTrue(withTimeout(8_000L.milliseconds) { resumed.await() })
                assertTrue(successor.isInRoom.value)
                assertEquals(ListenTogetherRoomRole.GUEST, successor.role.value)
                assertTrue(successor.resumeFromHandoff(bundle))
                assertEquals(2, server.reconnectRequests.value)
                assertEquals(0, server.leaveRequests.get())
            } finally {
                oldManager.close()
                successor.close()
                client.close()
                callerScope.cancel()
                server.stop()
            }
        }

    @Test
    fun `unexpected handoff imports the bundle and trusts the server host role`() =
        runBlocking {
            val reconnectGate = CompletableDeferred<Unit>()
            val server = HandoffTestServer(reconnectAsHost = true, reconnectGate = reconnectGate)
            val client = loopbackClient(server.port())
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val oldManager = handoffManager(callerScope, client, sessionPersistenceEnabled = false)
            val successor = handoffManager(callerScope, client, sessionPersistenceEnabled = true)
            try {
                oldManager.setServerUrl("wss://127.0.0.1:${server.port()}/ws")
                oldManager.createRoom("Listener")
                withTimeout(8_000L.milliseconds) { oldManager.isInRoom.first { it } }
                val bundle = requireNotNull(oldManager.exportResumeBundle()).copy(roleHint = ListenTogetherRoomRole.GUEST)

                oldManager.close()
                withTimeout(5_000L.milliseconds) { server.sessionDisconnects.first { it >= 1 } }
                val resumed = async { successor.resumeFromHandoff(bundle) }
                withTimeout(5_000L.milliseconds) { server.reconnectRequests.first { it == 1 } }
                val duplicateResume = async { successor.resumeFromHandoff(bundle) }

                assertFalse(resumed.isCompleted)
                assertFalse(duplicateResume.isCompleted)
                assertEquals(1, server.reconnectRequests.value)
                assertEquals("", Settings.shared.listenTogetherDesktopSession)
                reconnectGate.complete(Unit)

                assertTrue(withTimeout(5_000L.milliseconds) { resumed.await() })
                assertTrue(withTimeout(5_000L.milliseconds) { duplicateResume.await() })
                assertEquals(ListenTogetherRoomRole.HOST, successor.role.value)
                assertTrue(Settings.shared.listenTogetherDesktopSession.isNotBlank())
                assertEquals(0, server.leaveRequests.get())
            } finally {
                reconnectGate.complete(Unit)
                oldManager.close()
                successor.close()
                client.close()
                callerScope.cancel()
                server.stop()
            }
        }

    @Test
    fun `restored disconnected session reconnects before handoff succeeds`() =
        runBlocking {
            val reconnectGate = CompletableDeferred<Unit>()
            val server = HandoffTestServer(reconnectAsHost = true, reconnectGate = reconnectGate)
            val client = loopbackClient(server.port())
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val oldManager = handoffManager(callerScope, client, sessionPersistenceEnabled = true)
            var successor: ListenTogetherManager? = null
            try {
                oldManager.setServerUrl("wss://127.0.0.1:${server.port()}/ws")
                oldManager.createRoom("Listener")
                withTimeout(8_000L.milliseconds) { oldManager.isInRoom.first { it } }
                val bundle = requireNotNull(oldManager.exportResumeBundle())

                oldManager.close()
                withTimeout(5_000L.milliseconds) { server.sessionDisconnects.first { it >= 1 } }
                val restoredManager = handoffManager(callerScope, client, sessionPersistenceEnabled = true)
                successor = restoredManager

                val resumed = async { restoredManager.resumeFromHandoff(bundle) }
                withTimeout(5_000L.milliseconds) { server.reconnectRequests.first { it == 1 } }
                assertFalse(resumed.isCompleted)
                assertFalse(restoredManager.isInRoom.value)

                reconnectGate.complete(Unit)
                assertTrue(withTimeout(5_000L.milliseconds) { resumed.await() })
                assertTrue(restoredManager.isInRoom.value)
                assertEquals(ListenTogetherRoomRole.HOST, restoredManager.role.value)
            } finally {
                reconnectGate.complete(Unit)
                oldManager.close()
                successor?.close()
                client.close()
                callerScope.cancel()
                server.stop()
            }
        }

    @Test
    fun `room handoff returns false after fifteen reconnect retries`() =
        runBlocking {
            val server = HandoffTestServer(alwaysPending = true)
            val port = server.port()
            val client = loopbackClient(port)
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val manager =
                handoffManager(
                    callerScope,
                    client,
                    sessionPersistenceEnabled = true,
                    reconnectDelayMillis = 10L,
                    handoffResponseTimeoutMs = 250L,
                )
            val bundle =
                ListenTogetherResumeBundle(
                    sessionToken = "handoff-session",
                    roomCode = "ROOM123",
                    username = "Listener",
                    serverUrl = "wss://127.0.0.1:$port/ws",
                    sessionAgeMs = 1L,
                    roleHint = ListenTogetherRoomRole.HOST,
                )
            try {
                val finalRetry =
                    async {
                        manager.events.first { it is ListenTogetherEvent.Reconnecting && it.attempt == 15 }
                    }
                assertFalse(withTimeout(10_000L.milliseconds) { manager.resumeFromHandoff(bundle) })
                withTimeout(1_000L.milliseconds) { finalRetry.await() }
                assertTrue(server.reconnectRequests.value in 1..16)
                assertFalse(manager.hasActiveOrPendingRoom)
                assertFalse(manager.isInRoom.value)
                assertEquals("", Settings.shared.listenTogetherDesktopSession)
            } finally {
                manager.close()
                client.close()
                callerScope.cancel()
                server.stop()
            }
        }

    @Test
    fun `restored session clears persisted state after fifteen server rejections`() =
        runBlocking {
            val server = HandoffTestServer()
            val client = loopbackClient(server.port())
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val oldManager = handoffManager(callerScope, client, sessionPersistenceEnabled = true)
            var restoredManager: ListenTogetherManager? = null
            try {
                oldManager.setServerUrl("wss://127.0.0.1:${server.port()}/ws")
                oldManager.createRoom("Listener")
                withTimeout(8_000L.milliseconds) { oldManager.isInRoom.first { it } }
                withTimeout(1_000L.milliseconds) {
                    while (Settings.shared.listenTogetherDesktopSession.isBlank()) delay(10L.milliseconds)
                }

                val restored =
                    handoffManager(
                        callerScope,
                        client,
                        sessionPersistenceEnabled = true,
                        reconnectDelayMillis = 10L,
                    )
                restoredManager = restored
                withTimeout(10_000L.milliseconds) { server.reconnectRequests.first { it >= 15 } }
                withTimeout(5_000L.milliseconds) {
                    while (restored.hasActiveOrPendingRoom) delay(10L.milliseconds)
                }

                assertTrue(oldManager.isInRoom.value)
                assertFalse(restored.isInRoom.value)
                assertEquals(ListenTogetherConnectionState.ERROR, restored.connectionState.value)
                assertEquals("", Settings.shared.listenTogetherDesktopSession)
            } finally {
                oldManager.close()
                restoredManager?.close()
                client.close()
                callerScope.cancel()
                server.stop()
            }
        }

    @Test
    fun `restored session keeps persisted state after transport retry exhaustion`() =
        runBlocking {
            val server = HandoffTestServer()
            val client = loopbackClient(server.port())
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val oldManager = handoffManager(callerScope, client, sessionPersistenceEnabled = true)
            var restoredManager: ListenTogetherManager? = null
            try {
                oldManager.setServerUrl("wss://127.0.0.1:${server.port()}/ws")
                oldManager.createRoom("Listener")
                withTimeout(8_000L.milliseconds) { oldManager.isInRoom.first { it } }
                val persistedSession = Settings.shared.listenTogetherDesktopSession
                assertTrue(persistedSession.isNotBlank())
                oldManager.close()
                server.stop()

                val restored =
                    handoffManager(
                        callerScope,
                        client,
                        sessionPersistenceEnabled = true,
                        reconnectDelayMillis = 10L,
                    )
                restoredManager = restored
                val finalRetry =
                    async(start = CoroutineStart.UNDISPATCHED) {
                        restored.events.first {
                            it is ListenTogetherEvent.Reconnecting && it.attempt == 15
                        }
                    }
                withTimeout(10_000L.milliseconds) { finalRetry.await() }
                withTimeout(5_000L.milliseconds) {
                    while (restored.connectionState.value != ListenTogetherConnectionState.ERROR) {
                        delay(
                            10L.milliseconds,
                        )
                    }
                }

                assertTrue(restored.hasPersistedSession)
                assertEquals(persistedSession, Settings.shared.listenTogetherDesktopSession)
            } finally {
                oldManager.close()
                restoredManager?.close()
                client.close()
                callerScope.cancel()
                runCatching { server.stop() }
            }
        }

    @Test
    fun `leaving resets reconnect attempts before creating another room`() =
        runBlocking {
            val client = HttpClient(MockEngine { error("Offline") })
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val manager =
                handoffManager(
                    callerScope,
                    client,
                    sessionPersistenceEnabled = false,
                    reconnectDelayMillis = 60_000L,
                )
            try {
                val firstRetry =
                    async(start = CoroutineStart.UNDISPATCHED) {
                        manager.events.first { it is ListenTogetherEvent.Reconnecting }
                            as ListenTogetherEvent.Reconnecting
                    }
                manager.createRoom("Listener")
                assertEquals(1, withTimeout(5_000L.milliseconds) { firstRetry.await() }.attempt)

                manager.leaveRoomAndWait()

                val newRoomRetry =
                    async(start = CoroutineStart.UNDISPATCHED) {
                        manager.events.first { it is ListenTogetherEvent.Reconnecting }
                            as ListenTogetherEvent.Reconnecting
                    }
                manager.createRoom("Listener")
                assertEquals(1, withTimeout(5_000L.milliseconds) { newRoomRetry.await() }.attempt)
            } finally {
                manager.close()
                client.close()
                callerScope.cancel()
            }
        }

    @Test
    fun `invitation joins after username setup and stays busy until the server responds`() =
        runBlocking {
            val codec = MessageCodec()
            val requests = AtomicInteger(0)
            val firstRequest = CompletableDeferred<JoinRoomPayload>()
            val rejectRequest = CompletableDeferred<Unit>()
            val server =
                embeddedServer(ServerCIO, host = "127.0.0.1", port = 0, watchPaths = emptyList()) {
                    install(ServerWebSockets)
                    routing {
                        webSocket("/ws") {
                            for (frame in incoming) {
                                if (frame !is Frame.Binary) continue
                                val (type, payload) = codec.decode(frame.data)
                                when (type) {
                                    MessageTypes.CLIENT_CAPABILITIES -> {
                                        send(
                                            Frame.Binary(
                                                true,
                                                codec.encode(
                                                    MessageTypes.SERVER_CAPABILITIES,
                                                    ServerCapabilities(true, false, "test"),
                                                ),
                                            ),
                                        )
                                    }

                                    MessageTypes.JOIN_ROOM -> {
                                        if (requests.incrementAndGet() == 1) {
                                            firstRequest.complete(codec.decodePayload(type, payload) as JoinRoomPayload)
                                            rejectRequest.await()
                                            send(
                                                Frame.Binary(
                                                    true,
                                                    codec.encode(MessageTypes.JOIN_REJECTED, JoinRejectedPayload("rejected")),
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }.start(wait = false)
            val port =
                server.engine
                    .resolvedConnectors()
                    .single()
                    .port
            val client = loopbackClient(port)
            val callerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val manager =
                handoffManager(
                    callerScope,
                    client,
                    sessionPersistenceEnabled = false,
                    roomRequestTimeoutMs = 1_000L,
                )
            try {
                manager.setServerUrl("wss://127.0.0.1:$port/ws")
                val invitation = resolveMobileDeepLink("https://metrolist.cc/listen?code=room1234") as MobileDeepLink.Destination
                val route = invitation.route as MobileRoute.ListenTogether
                val invitedCode = requireNotNull(route.initialRoomCode)
                assertFalse(manager.joinRoom(invitedCode))
                assertFalse(manager.hasActiveOrPendingRoom)
                assertEquals(0, requests.get())
                manager.setUsername("Listener")
                assertTrue(manager.joinRoom(requireNotNull(route.initialRoomCode)))
                assertEquals(JoinRoomPayload("ROOM1234", "Listener"), withTimeout(5_000L.milliseconds) { firstRequest.await() })
                assertTrue(manager.hasPendingRoomRequest)
                assertTrue(manager.joinRequestPending.value)
                assertEquals("ROOM1234", manager.pendingRoomCode)

                manager.joinRoom("OTHER567", "Other")
                delay(250L.milliseconds)
                assertEquals(1, requests.get())
                assertEquals("ROOM1234", manager.pendingRoomCode)

                rejectRequest.complete(Unit)
                withTimeout(5_000L.milliseconds) {
                    while (manager.hasPendingRoomRequest) delay(10L.milliseconds)
                }
                assertFalse(manager.hasActiveOrPendingRoom)
                assertFalse(manager.joinRequestPending.value)

                manager.joinRoom("OTHER567", "Other")
                withTimeout(5_000L.milliseconds) {
                    while (requests.get() != 2) delay(10L.milliseconds)
                }
                withTimeout(5_000L.milliseconds) {
                    while (manager.hasPendingRoomRequest) delay(10L.milliseconds)
                }
                assertEquals(ListenTogetherConnectionState.ERROR, manager.connectionState.value)
                assertFalse(manager.joinRequestPending.value)

                manager.leaveRoomAndWait()
                assertFalse(manager.hasActiveOrPendingRoom)
            } finally {
                manager.close()
                client.close()
                callerScope.cancel()
                server.stop(0L, 1_000L)
            }
        }

    private fun loopbackClient(port: Int): HttpClient =
        HttpClient(CIO) { install(WebSockets) }.also { client ->
            // Only the injected test client uses cleartext loopback; production URL policy stays intact.
            client.requestPipeline.intercept(HttpRequestPipeline.Before) {
                check(context.url.host == "127.0.0.1" && context.url.port == port)
                context.url.protocol = URLProtocol.WS
            }
        }

    private fun handoffManager(
        callerScope: CoroutineScope,
        client: HttpClient,
        sessionPersistenceEnabled: Boolean,
        reconnectDelayMillis: Long = 1_000L,
        roomRequestTimeoutMs: Long = 5 * 60_000L,
        handoffResponseTimeoutMs: Long = 15_000L,
    ) = ListenTogetherManager(
        callerScope = callerScope,
        httpClient = client,
        playback = FakePlayback(),
        resolver = ListenTogetherTrackResolver { null },
        monotonicClockMs = { System.nanoTime() / 1_000_000L },
        wallClockMs = System::currentTimeMillis,
        timestampFormatter = { it.toString() },
        sessionPersistenceEnabled = sessionPersistenceEnabled,
        reconnectDelayMillis = { reconnectDelayMillis },
        roomRequestTimeoutMs = roomRequestTimeoutMs,
        handoffResponseTimeoutMs = handoffResponseTimeoutMs,
    )

    private class HandoffTestServer(
        private val reconnectAsHost: Boolean = false,
        private val reconnectGate: CompletableDeferred<Unit>? = null,
        private val alwaysPending: Boolean = false,
    ) {
        private val activeSession = AtomicBoolean(false)
        private val resumableSession = AtomicBoolean(false)
        val reconnectRequests = MutableStateFlow(0)
        val sessionDisconnects = MutableStateFlow(0)
        val leaveRequests = AtomicInteger(0)
        private val server =
            embeddedServer(ServerCIO, host = "127.0.0.1", port = 0, watchPaths = emptyList()) {
                install(ServerWebSockets)
                routing {
                    webSocket("/ws") {
                        handleSession(this)
                    }
                }
            }.start(wait = false)

        suspend fun port(): Int =
            server.engine
                .resolvedConnectors()
                .single()
                .port

        fun stop() {
            server.stop(0L, 1_000L)
        }

        private suspend fun handleSession(session: DefaultWebSocketServerSession) {
            val codec = MessageCodec()
            var ownsSession = false
            try {
                for (frame in session.incoming) {
                    if (frame !is Frame.Binary) continue
                    val type = codec.decode(frame.data).first
                    when (type) {
                        MessageTypes.CLIENT_CAPABILITIES -> {
                            session.sendProtocol(
                                codec,
                                MessageTypes.SERVER_CAPABILITIES,
                                ServerCapabilities(
                                    supportsProtobuf = true,
                                    supportsCompression = false,
                                    serverVersion = "test",
                                ),
                            )
                        }

                        MessageTypes.CREATE_ROOM -> {
                            check(activeSession.compareAndSet(false, true))
                            resumableSession.set(false)
                            ownsSession = true
                            session.sendProtocol(
                                codec,
                                MessageTypes.ROOM_CREATED,
                                RoomCreatedPayload("ROOM123", "room-user", "handoff-session"),
                            )
                        }

                        MessageTypes.RECONNECT -> {
                            reconnectRequests.value += 1
                            if (alwaysPending) continue
                            val accepted =
                                resumableSession.compareAndSet(true, false) &&
                                    activeSession.compareAndSet(false, true)
                            if (!accepted) {
                                session.sendProtocol(
                                    codec,
                                    MessageTypes.ERROR,
                                    ErrorPayload("session_not_found", "Session is still active"),
                                )
                            } else {
                                ownsSession = true
                                reconnectGate?.await()
                                session.sendProtocol(
                                    codec,
                                    MessageTypes.RECONNECTED,
                                    ReconnectedPayload("ROOM123", "room-user", roomState(), reconnectAsHost),
                                )
                            }
                        }

                        MessageTypes.LEAVE_ROOM -> {
                            leaveRequests.incrementAndGet()
                        }
                    }
                }
            } finally {
                if (ownsSession) {
                    activeSession.set(false)
                    resumableSession.set(true)
                    sessionDisconnects.value += 1
                }
            }
        }

        private fun roomState(): RoomState {
            val hostId = if (reconnectAsHost) "room-user" else "server-host"
            val users =
                if (reconnectAsHost) {
                    listOf(UserInfo("room-user", "Listener", true))
                } else {
                    listOf(
                        UserInfo("server-host", "Server host", true),
                        UserInfo("room-user", "Listener", false),
                    )
                }
            return RoomState(
                roomCode = "ROOM123",
                hostId = hostId,
                users = users,
                isPlaying = false,
                position = 0L,
                lastUpdate = 1L,
            )
        }

        private suspend fun DefaultWebSocketServerSession.sendProtocol(
            codec: MessageCodec,
            type: String,
            payload: Any,
        ) {
            send(Frame.Binary(true, codec.encode(type, payload)))
        }
    }

    private class FakePlayback : ListenTogetherPlayback {
        override val connected = MutableStateFlow(false)
        override val currentSong = MutableStateFlow<SongItem?>(null)
        override val playing = MutableStateFlow(false)
        override val positionMs = MutableStateFlow(0L)
        override val durationMs = MutableStateFlow(0L)
        override val volume = MutableStateFlow(1f)
        override val queue = MutableStateFlow<List<SongItem>>(emptyList())
        override val readiness = MutableStateFlow(PlaybackReadiness.IDLE)
        var lastRemoteVolume: Float? = null

        override fun playbackSpeed() = 1f

        @Volatile var queueIndex = 0

        @Volatile var instanceId = 1L

        override fun currentQueueIndex(): Int? = queueIndex.takeIf { it in queue.value.indices }

        override fun playbackInstanceId(): Long = instanceId

        override suspend fun playQueueFromRemote(
            songs: List<SongItem>,
            startIndex: Int,
            title: String?,
        ) = Unit

        override suspend fun replaceUpcomingQueueFromRemote(songs: List<SongItem>) {
            queue.value = songs
        }

        override suspend fun addToQueueFromRemote(song: SongItem) = Unit

        override suspend fun skipToNextFromRemote() = Unit

        override suspend fun skipToPreviousFromRemote() = Unit

        override suspend fun setPlayingFromRemote(playing: Boolean) = Unit

        override suspend fun seekToFromRemote(positionMs: Long) = Unit

        override suspend fun setPlaybackSpeedFromRemote(speed: Float) = Unit

        override suspend fun setVolumeFromRemote(volume: Float) {
            lastRemoteVolume = volume
        }
    }
}
