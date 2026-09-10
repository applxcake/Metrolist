package com.metrolist.shared.listentogether

import com.metrolist.listentogether.codec.MessageCodec
import com.metrolist.shared.listentogether.network.ErrorPayload
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListenTogetherManagerLifecycleTest {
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

        override fun currentQueueIndex(): Int? = null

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
