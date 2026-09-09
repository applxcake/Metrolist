package com.metrolist.shared.listentogether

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
