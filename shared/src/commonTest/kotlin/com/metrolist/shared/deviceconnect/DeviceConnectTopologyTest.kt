package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceConnectTopologyTest {
    @Test
    fun controllersSharePlaybackThroughTheirPairedTarget() =
        runTest {
            val devices = devices()
            val a = devices.getValue("a")
            val b = devices.getValue("b")
            val c = devices.getValue("c")
            try {
                a.remote.discoverPlayback()
                c.remote.discoverPlayback()
                runCurrent()

                assertEquals(setOf("a", "c"), b.remote.state.value.controllerIds)
                assertTrue(a.remote.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                runCurrent()

                devices.values.forEach { device ->
                    assertEquals("b", device.remote.state.value.targetId)
                    assertFalse(device.port.state.playing)
                }
            } finally {
                devices.values.forEach { it.remote.close() }
            }
        }

    @Test
    fun repeatedControllerSkipsKeepPlaybackOnTheAudibleTarget() =
        runTest {
            val devices = devices()
            val controller = devices.getValue("a")
            val target = devices.getValue("b")
            val song =
                target.port.state.queue.displayedItems
                    .single()
            val songs = listOf(song, song.copy(id = "second"), song.copy(id = "third"))
            target.port.state = target.port.state.copy(queue = MusicQueueSnapshot(songs, songs, 0))
            try {
                controller.remote.discoverPlayback()
                runCurrent()
                val session = target.remote.state.value.sessionId
                for (index in 1..songs.lastIndex) {
                    assertTrue(controller.remote.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT)))
                    runCurrent()

                    assertEquals(index, target.port.state.queue.currentIndex)
                    assertEquals(index, controller.port.state.queue.currentIndex)
                    assertTrue(target.port.state.playing)
                    assertTrue(target.port.audioOutputEnabled)
                    assertFalse(controller.port.audioOutputEnabled)
                    assertEquals(session, target.remote.state.value.sessionId)
                    assertEquals("b", controller.remote.state.value.targetId)
                    assertEquals(index, target.port.mediaLoads)
                    assertEquals(0, controller.port.mediaLoads)
                    assertEquals(null, target.remote.state.value.error)
                    assertEquals(null, controller.remote.state.value.error)
                }
            } finally {
                devices.values.forEach { it.remote.close() }
            }
        }

    @Test
    fun transferToExistingControllerReleasesOtherControllersAndCompletesHandoff() =
        runTest {
            val devices = devices()
            val a = devices.getValue("a")
            val b = devices.getValue("b")
            val c = devices.getValue("c")
            try {
                a.remote.discoverPlayback()
                c.remote.discoverPlayback()
                runCurrent()
                assertEquals(setOf("a", "c"), b.remote.state.value.controllerIds)

                b.remote.transferTo("c")
                runCurrent()

                assertFalse(a.remote.isActive)
                assertFalse(a.port.state.playing)
                assertEquals("c", b.remote.state.value.targetId)
                assertEquals(setOf("b"), c.remote.state.value.controllerIds)
                assertEquals(c.remote.state.value.sessionId, b.remote.state.value.sessionId)
                assertTrue(c.port.state.playing)
                advanceTimeBy(10_001L)
                runCurrent()
                assertEquals(null, b.remote.state.value.error)
                assertTrue(b.remote.isFollowing)

                assertTrue(b.remote.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                runCurrent()
                assertFalse(c.port.state.playing)
                assertFalse(b.port.state.playing)
            } finally {
                devices.values.forEach { it.remote.close() }
            }
        }

    private fun TestScope.devices(): Map<String, TestDevice> {
        val devices = mutableMapOf<String, TestDevice>()
        val links = mapOf("a" to setOf("b"), "b" to setOf("a", "c"), "c" to setOf("b"))
        links.forEach { (id, peers) ->
            val port = PlaybackPort(if (id == "b") playingState() else DcLocalPlaybackState())
            val remote =
                DeviceConnectRemote(this, { id }, { peer, message ->
                    if (peer in peers) {
                        devices.getValue(peer).remote.onMessage(id, message)
                        true
                    } else {
                        false
                    }
                }, monotonicClockMs = { testScheduler.currentTime + 1L })
            devices[id] = TestDevice(remote, port)
            remote.attach(port)
            peers.forEach { remote.onPeerConnected(it, supportsPlaybackClock = true) }
        }
        return devices
    }

    private fun playingState(): DcLocalPlaybackState {
        val song = SongItem("song", "Song", null, emptyList(), null, duration = 300)
        val songs = listOf(song)
        return DcLocalPlaybackState(
            queue = MusicQueueSnapshot(songs, songs, 0, originalIndices = listOf(0)),
            playing = true,
            ready = true,
            durationMs = 300_000L,
        )
    }

    private class TestDevice(
        val remote: DeviceConnectRemote,
        val port: PlaybackPort,
    )

    private class PlaybackPort(
        var state: DcLocalPlaybackState,
    ) : DeviceConnectPlaybackPort {
        private var controlling = false
        var audioOutputEnabled = true
            private set
        var mediaLoads = 0
            private set

        override suspend fun snapshot(): DcLocalPlaybackState = state

        override suspend fun apply(
            snapshot: DcPlaybackSnapshot,
            positionMs: Long,
            shouldCommit: () -> Boolean,
        ) {
            if (shouldCommit()) {
                mediaLoads++
                state = snapshot.playback.copy(positionMs = positionMs, ready = true)
            }
        }

        override suspend fun setControllerPlayback(playback: DcLocalPlaybackState?) {
            if (playback != null || controlling) state = playback ?: state.copy(playing = false)
            controlling = playback != null
        }

        override suspend fun setPlaying(playing: Boolean) {
            state = state.copy(playing = playing)
        }

        override suspend fun seekTo(positionMs: Long) {
            state = state.copy(positionMs = positionMs)
        }

        override suspend fun setSpeed(speed: Float) {
            state = state.copy(speed = speed)
        }

        override suspend fun setAudioOutputEnabled(enabled: Boolean) {
            audioOutputEnabled = enabled
        }
    }
}
