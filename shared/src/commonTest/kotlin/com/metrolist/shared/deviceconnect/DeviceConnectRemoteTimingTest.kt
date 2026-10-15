package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceConnectRemoteTimingTest {
    @Test
    fun pausedTargetOnlyUpdatesWhenObservedStateChanges() =
        runTest {
            val sent = mutableListOf<DcSyncMessage>()
            val port = DelayedPlaybackPort {}
            val remote =
                DeviceConnectRemote(this, { "target" }, { _, message ->
                    sent += message
                    true
                })
            try {
                remote.attach(port)
                remote.onPeerConnected("controller")
                val initial = snapshot()
                remote.onMessage(
                    "controller",
                    DcSyncMessage(DcSyncMessageType.TRANSFER, snapshot = initial.copy(playback = initial.playback.copy(playing = false))),
                )
                runCurrent()
                sent.clear()
                advanceTimeBy(5_001L)
                runCurrent()
                assertTrue(sent.none { it.type == DcSyncMessageType.UPDATE })
                port.state = port.state.copy(durationMs = 400_000L)
                advanceTimeBy(1_000L)
                runCurrent()
                assertEquals(400_000L, sent.last { it.type == DcSyncMessageType.UPDATE }.durationMs)
                sent.clear()
                assertTrue(remote.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                runCurrent()
                sent.clear()
                advanceTimeBy(2_000L)
                runCurrent()
                assertTrue(sent.any { it.type == DcSyncMessageType.UPDATE && it.playing == true })
            } finally {
                remote.close()
            }
        }

    @Test
    fun targetDoesNotSeekPastTheIntroAfterSlowTransferOrNextTrackPreparation() =
        runBlocking {
            var now = 1_000L
            val port = DelayedPlaybackPort { now += 3_000L }
            val remote = DeviceConnectRemote(this, { "target" }, { _, _ -> true }, monotonicClockMs = { now })
            try {
                remote.attach(port)
                remote.onPeerConnected("controller")
                remote.onMessage("controller", DcSyncMessage(DcSyncMessageType.TRANSFER, snapshot = snapshot()))
                assertEquals(1_000L, withTimeout(5_000) { port.seeks.receive() })
                assertTrue(remote.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT)))
                assertEquals(0L, withTimeout(5_000) { port.seeks.receive() })
                assertEquals(1, port.state.queue.currentIndex)
            } finally {
                remote.close()
            }
        }

    @Test
    fun controllerStillCatchesUpWithAudibleTargetAfterSlowMirrorPreparation() =
        runBlocking {
            var now = 1_000L
            val port = DelayedPlaybackPort { now += 8_000L }
            val remote = DeviceConnectRemote(this, { "controller" }, { _, _ -> true }, monotonicClockMs = { now })
            try {
                remote.attach(port)
                remote.onPeerConnected("target")
                remote.onMessage("target", DcSyncMessage(DcSyncMessageType.STATE, snapshot = snapshot()))
                assertEquals(9_000L, withTimeout(5_000) { port.seeks.receive() })
                assertTrue(remote.isFollowing)
            } finally {
                remote.close()
            }
        }

    private fun snapshot(): DcPlaybackSnapshot {
        val songs = listOf("first", "second").map { SongItem(it, it, null, emptyList(), null, duration = 300) }
        return DcPlaybackSnapshot(
            sessionId = "session",
            revision = 1,
            queueRevision = 1,
            trackRevision = 1,
            playback =
                DcLocalPlaybackState(
                    queue = MusicQueueSnapshot(songs, songs, 0, originalIndices = listOf(0, 1)),
                    positionMs = 1_000L,
                    durationMs = 300_000L,
                    playing = true,
                    ready = true,
                ),
        )
    }

    private class DelayedPlaybackPort(
        private val load: () -> Unit,
    ) : DeviceConnectPlaybackPort {
        var state = DcLocalPlaybackState()
        val seeks = Channel<Long>(Channel.UNLIMITED)

        override suspend fun snapshot(): DcLocalPlaybackState = state

        override suspend fun apply(
            snapshot: DcPlaybackSnapshot,
            positionMs: Long,
            shouldCommit: () -> Boolean,
        ) {
            load()
            if (shouldCommit()) state = snapshot.playback.copy(positionMs = positionMs)
        }

        override suspend fun seekTo(positionMs: Long) {
            state = state.copy(positionMs = positionMs)
            seeks.send(positionMs)
        }

        override suspend fun setPlaying(playing: Boolean) {
            state = state.copy(playing = playing)
        }

        override suspend fun setSpeed(speed: Float) {
            state = state.copy(speed = speed)
        }

        override suspend fun setAudioOutputEnabled(enabled: Boolean) = Unit
    }
}
