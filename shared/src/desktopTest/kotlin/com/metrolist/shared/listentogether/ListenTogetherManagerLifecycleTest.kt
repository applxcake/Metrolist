package com.metrolist.shared.listentogether

import com.metrolist.listentogether.codec.MessageCodec
import com.metrolist.shared.listentogether.network.ErrorPayload
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.PlaybackActions
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.RoomCreatedPayload
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.ServerCapabilities
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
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
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
            assertTrue(manager.setPlaybackParticipationAllowed(false))
            manager.createRoom("listener")
            manager.joinRoom("ROOM123", "listener")
            manager.connect()
            assertFalse(manager.hasActiveOrPendingRoom)
            assertTrue(manager.connectionState.value == ListenTogetherConnectionState.DISCONNECTED)
            assertTrue(manager.setPlaybackParticipationAllowed(true))
            manager.createRoom("listener")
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
        assertTrue(client.coroutineContext[Job]?.isActive == true)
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
            val errorFrame = codec.encode(MessageTypes.ERROR, ErrorPayload("session_not_found", "Session not found or expired"))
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
                withTimeout(8_000L) { manager.isInRoom.first { it } }
                manager.publishHostPlaybackChange(trackChanged = true)
                withTimeout(5_000L) { actions.first { messages -> messages.any { it.action == PlaybackActions.PAUSE } } }

                playback.positionMs.value = 45_000L
                manager.publishHostPlaybackChange(trackChanged = false, seekPositionMs = 45_000L)
                withTimeout(5_000L) {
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
                withTimeout(5_000L) { actions.first { messages -> messages.count { it.action == PlaybackActions.PAUSE } == 2 } }
                manager.publishHostPlaybackChange(trackChanged = true)
                manager.publishHostPlaybackChange(trackChanged = false)
                delay(1_000L) // Include a normal 800ms host observer tick after both bridge notifications.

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

        override suspend fun replaceUpcomingQueueFromRemote(songs: List<SongItem>) = Unit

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
