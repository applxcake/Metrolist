package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceConnectClockCompatibilityTest {
    @Test
    fun targetSendsTrackUpdatesOnlyToCapablePeers() =
        runTest {
            val sent = mutableListOf<Pair<String, DcSyncMessage>>()
            val port = ClockPort(playback())
            val remote =
                DeviceConnectRemote(this, { "target" }, { peer, message ->
                    sent += peer to message
                    true
                })
            try {
                remote.attach(port)
                remote.onPeerConnected("legacy")
                remote.onPeerConnected("modern", supportsPlaybackClock = true)
                remote.onMessage("legacy", DcSyncMessage(DcSyncMessageType.ATTACH))
                remote.onMessage("modern", DcSyncMessage(DcSyncMessageType.ATTACH))
                runCurrent()
                val queueId =
                    sent
                        .last()
                        .second.snapshot!!
                        .queueStateId
                sent.clear()
                remote.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                runCurrent()
                assertEquals(DcSyncMessageType.STATE, sent.single { it.first == "legacy" }.second.type)
                val update = sent.single { it.first == "modern" }.second
                assertEquals(DcSyncMessageType.UPDATE, update.type)
                assertEquals(1, update.index)
                assertEquals(queueId, update.queueStateId)
                assertEquals(null, update.snapshot)
            } finally {
                remote.close()
            }
        }

    @Test
    fun uninterruptedPlaybackUsesTenSecondCorrectionsOnlyForCapablePeers() =
        runTest {
            val sent = mutableListOf<Pair<String, DcSyncMessage>>()
            val port = ClockPort(playback()).apply { position = { testScheduler.currentTime } }
            val remote =
                DeviceConnectRemote(this, { "target" }, { peer, message ->
                    sent += peer to message
                    true
                }, monotonicClockMs = {
                    testScheduler.currentTime +
                        1
                })
            try {
                remote.attach(port)
                remote.onPeerConnected("legacy")
                remote.onPeerConnected("modern", supportsPlaybackClock = true)
                remote.onMessage("legacy", DcSyncMessage(DcSyncMessageType.ATTACH))
                remote.onMessage("modern", DcSyncMessage(DcSyncMessageType.ATTACH))
                runCurrent()
                sent.clear()
                advanceTimeBy(10_001)
                runCurrent()
                assertEquals(10, sent.count { it.first == "legacy" && it.second.type == DcSyncMessageType.UPDATE })
                assertEquals(1, sent.count { it.first == "modern" && it.second.type == DcSyncMessageType.UPDATE })
                assertTrue(sent.none { it.second.type == DcSyncMessageType.STATE })
            } finally {
                remote.close()
            }
        }

    @Test
    fun controllerAcceptsLegacySnapshotsAndUpdatesWithoutMediaLoads() =
        runTest {
            val port = ClockPort()
            val remote = DeviceConnectRemote(this, { "controller" }, { _, _ -> true }, monotonicClockMs = { testScheduler.currentTime + 1 })
            try {
                remote.attach(port)
                remote.onPeerConnected("target")
                // Legacy targets may leave ready=false in STATE after a track change; their UPDATE has no ready field.
                val snapshot = snapshot().copy(playback = playback().copy(ready = false))
                remote.onMessage("target", DcSyncMessage(DcSyncMessageType.STATE, snapshot = snapshot))
                runCurrent()
                advanceTimeBy(2_001)
                runCurrent()
                assertEquals(2_000L, port.state.positionMs)
                remote.onMessage("target", update().copy(positionMs = 15_000, speed = 1.5f))
                runCurrent()
                advanceTimeBy(1_000)
                runCurrent()
                assertTrue(port.state.positionMs in 16_000..16_500)
                assertEquals(0, port.loads)
                remote.onPeerDisconnected("target", intentional = true)
                runCurrent()
                assertFalse(port.state.playing)
                assertFalse(remote.isActive)
            } finally {
                remote.close()
            }
        }

    @Test
    fun modernTrackUpdatesUseAcceptedQueueAndFreezeWhenBuffering() =
        runTest {
            val port = ClockPort()
            val sent = mutableListOf<DcSyncMessage>()
            val remote =
                DeviceConnectRemote(this, { "controller" }, { _, message ->
                    sent += message
                    true
                }, monotonicClockMs = {
                    testScheduler.currentTime +
                        1
                })
            try {
                remote.attach(port)
                remote.onPeerConnected("target", supportsPlaybackClock = true)
                remote.onMessage("target", DcSyncMessage(DcSyncMessageType.STATE, snapshot = snapshot()))
                runCurrent()
                val songs = port.state.queue.displayedItems
                val session = DcScrobbleSession("second", 123, 42_000, completed = false, pending = false)
                remote.onMessage(
                    "target",
                    update().copy(
                        revision = 2,
                        trackRevision = 2,
                        index = 1,
                        positionMs = 42_000,
                        ready = false,
                        scrobbleSession = session,
                    ),
                )
                runCurrent()
                advanceTimeBy(3_001)
                runCurrent()
                assertSame(songs, port.state.queue.displayedItems)
                assertEquals(session, port.state.scrobbleSession)
                assertEquals(1, port.state.queue.currentIndex)
                assertEquals(42_000L, port.state.positionMs)
                assertEquals(0, port.loads)
                assertTrue(sent.none { it.type == DcSyncMessageType.ATTACH })
                remote.onMessage("target", update().copy(revision = 3, trackRevision = 2, index = 1, queueStateId = "missing"))
                runCurrent()
                assertEquals(DcSyncMessageType.ATTACH, sent.last().type)
                assertEquals(42_000L, port.state.positionMs)
                remote.onMessage("target", update().copy(revision = 3, trackRevision = 2, index = 99))
                runCurrent()
                assertEquals(DcSyncError.INVALID_MESSAGE, sent.last().error)
            } finally {
                remote.close()
            }
        }

    @Test
    fun transferBackLoadsMediaOnlyAfterLeavingControllerMode() =
        runTest {
            val port = ClockPort()
            val remote = DeviceConnectRemote(this, { "controller" }, { _, _ -> true })
            try {
                remote.attach(port)
                remote.onPeerConnected("target", supportsPlaybackClock = true)
                remote.onMessage("target", DcSyncMessage(DcSyncMessageType.STATE, snapshot = snapshot()))
                runCurrent()
                assertEquals(0, port.loads)
                val handoff = snapshot().copy(playback = playback().copy(positionMs = 12_000))
                remote.onMessage("target", DcSyncMessage(DcSyncMessageType.TRANSFER, snapshot = handoff))
                runCurrent()
                assertFalse(remote.isActive)
                assertEquals(1, port.loads)
                assertEquals(12_000L, port.state.positionMs)
                assertTrue(port.state.playing)
            } finally {
                remote.close()
            }
        }

    @Test
    fun queueSanitizationReusesUnchangedListsButValidatesNewQueues() {
        val cache = DcWireQueueCache()
        val state = playback()
        val initial = cache.sanitize(state)
        val next = cache.sanitize(state.copy(queue = state.queue.copy(currentIndex = 1), positionMs = 8_000))
        assertSame(initial.queue.displayedItems, next.queue.displayedItems)
        assertSame(initial.queue.originalItems, next.queue.originalItems)
        assertEquals(1, next.queue.currentIndex)
        assertTrue(validDcPlayback(next))
        cache.clear()
        assertTrue(initial.queue.displayedItems !== cache.sanitize(state).queue.displayedItems)
        val invalid = cache.sanitize(state.copy(queue = state.queue.copy(originalIndices = listOf(0, 0))))
        assertFalse(validDcPlayback(invalid))
    }

    private fun playback(): DcLocalPlaybackState {
        val songs = listOf("first", "second").map { SongItem(it, it, null, emptyList(), null, duration = 300) }
        return DcLocalPlaybackState(
            queue = MusicQueueSnapshot(songs, songs, 0, originalIndices = listOf(0, 1)),
            playing = true,
            ready = true,
            durationMs = 300_000,
        )
    }

    private fun snapshot(): DcPlaybackSnapshot = DcPlaybackSnapshot("session", 1, 1, 1, playback(), queueStateId = "queue")

    private fun update(): DcSyncMessage =
        DcSyncMessage(
            DcSyncMessageType.UPDATE,
            sessionId = "session",
            revision = 1,
            queueRevision = 1,
            trackRevision = 1,
            index = 0,
            durationMs = 300_000,
            playing = true,
            queueStateId = "queue",
        )

    private class ClockPort(
        var state: DcLocalPlaybackState = DcLocalPlaybackState(),
    ) : DeviceConnectPlaybackPort {
        var loads = 0

        var position: (() -> Long)? = null

        override suspend fun snapshot(): DcLocalPlaybackState = position?.let { state.copy(positionMs = it()) } ?: state

        override suspend fun apply(
            snapshot: DcPlaybackSnapshot,
            positionMs: Long,
            shouldCommit: () -> Boolean,
        ) {
            loads++
            if (shouldCommit()) state = snapshot.playback.copy(positionMs = positionMs)
        }

        private var controlling = false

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

        override suspend fun setAudioOutputEnabled(enabled: Boolean) = Unit
    }
}
