package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceConnectPlaybackCoordinatorTest {
    @Test
    fun cancelledSocketDoesNotKillProcessorAndLocalControlsReturnAfterCoordinatorLoss() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val room = PlaybackRoom(DcRoomRole.NONE)
                follower.core.bindRoom(room)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }
                val retainedQueue = follower.port.value.queue
                graph.autoConnect = false
                host.core.close()
                graph.hold = { packet ->
                    if (packet.from == follower.id && packet.message.type == DcSyncMessageType.COMMAND) {
                        graph.drop(host.id, follower.id, intentional = false)
                        throw CancellationException("remote socket closed")
                    }
                    false
                }
                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT)))
                eventually { !follower.core.isActive }
                assertFalse(follower.port.value.playing)
                assertTrue(follower.core.canControl)
                assertTrue(room.allowed)
                assertEquals(retainedQueue, follower.port.value.queue)
                assertFalse(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                follower.port.setPlaying(true)
                assertTrue(follower.port.value.playing)
                assertFalse(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                follower.port.setPlaying(false)
                graph.hold = null
                val newcomer = graph.node("c", playback(emptyList()))
                graph.link(follower.id, newcomer.id, initiator = follower.id)
                eventually { newcomer.core.isFollowing && newcomer.port.value.queue == retainedQueue }
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY))
                eventually { follower.port.value.playing && newcomer.port.value.playing }
            } finally {
                graph.close()
            }
        }

    @Test
    fun departureClearsMembershipEvenWhenPlayerCleanupThrows() =
        runBlocking {
            for (failPause in listOf(true, false)) {
                val graph = PlaybackGraph(this)
                try {
                    val host = graph.node("a", playback().copy(playing = true))
                    val follower = graph.node("b", playback(emptyList()))
                    val room = PlaybackRoom(DcRoomRole.NONE)
                    follower.core.bindRoom(room)
                    graph.link(host.id, follower.id, initiator = host.id)
                    eventually { follower.core.isFollowing && follower.port.value.playing }
                    val queue = follower.port.value.queue
                    if (failPause) {
                        follower.port.pauseFailure = IllegalStateException("player released")
                    } else {
                        follower.port.speedFailure = CancellationException("player operation cancelled")
                    }
                    graph.autoConnect = false
                    graph.drop(host.id, follower.id, intentional = false)
                    eventually { !follower.core.isActive }
                    assertTrue(follower.core.canControl)
                    assertTrue(room.allowed)
                    assertEquals(queue, follower.port.value.queue)
                    assertFalse(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                    follower.port.pauseFailure = null
                    follower.port.speedFailure = null
                    follower.core.reportError(DcSyncError.STALE_QUEUE)
                    eventually { follower.core.state.value.error == DcSyncError.STALE_QUEUE }
                } finally {
                    graph.close()
                }
            }
        }

    @Test
    fun followerReplacesOnlyCurrentOccurrenceAndKeepsMappedPositionPaused() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val duplicate = song("audio")
                val replacement = song("video").copy(duration = 240)
                val queue =
                    MusicQueueSnapshot(
                        listOf(duplicate, duplicate, duplicate),
                        listOf(duplicate, duplicate, duplicate),
                        currentIndex = 1,
                        isShuffled = true,
                        originalIndices = listOf(2, 0, 1),
                    )
                val initial =
                    playback().copy(
                        queue = queue,
                        title = "Album",
                        repeatMode = DcRepeatMode.ALL,
                        positionMs = 15_000L,
                        finite = false,
                    )
                val host = graph.node("a", initial)
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.queue == queue }
                settle()
                val before = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                val command =
                    DcPlaybackCommand(
                        DcPlaybackAction.REPLACE_CURRENT,
                        songs = listOf(replacement),
                        positionMs = 12_000L,
                        expectedTrackRevision = follower.core.trackRevision,
                    )
                assertTrue(follower.core.intercept(command, follower.core.queueRevision, follower.core.state.value.sessionId))
                eventually {
                    follower.port.value.queue.displayedItems
                        .getOrNull(1)
                        ?.id == "video"
                }
                settle()
                val expectedQueue =
                    queue.copy(
                        displayedItems = listOf(duplicate, replacement, duplicate),
                        originalItems = listOf(replacement, duplicate, duplicate),
                    )
                assertEquals(initial.copy(queue = expectedQueue, positionMs = 12_000L, durationMs = 240_000L), host.port.value)
                assertEquals(host.port.value, follower.port.value)
                val after = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                assertEquals(before.queueRevision + 1L, after.queueRevision)
                assertEquals(before.trackRevision + 1L, after.trackRevision)
                assertEquals(1, graph.packets.count { it.message.type == DcSyncMessageType.COMMAND })
                assertFalse(after.playback.ready)
                assertFalse(follower.port.value.playing)
            } finally {
                graph.close()
            }
        }

    @Test
    fun replacementRejectsStaleTrackQueueAndResolverSessionWithoutLocalFallback() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.queue == host.port.value.queue }
                settle()
                val originalSession = follower.core.state.value.sessionId!!
                val originalQueueRevision = follower.core.queueRevision!!
                val originalTrackRevision = follower.core.trackRevision!!
                val resolved =
                    DcPlaybackCommand(
                        DcPlaybackAction.REPLACE_CURRENT,
                        songs = listOf(song("video")),
                        positionMs = 4_000L,
                        expectedTrackRevision = originalTrackRevision,
                    )
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.SELECT, index = 0))
                eventually { follower.core.trackRevision == originalTrackRevision + 1L }
                assertEquals(originalQueueRevision, follower.core.queueRevision)
                settle()
                for ((command, queueRevision) in listOf(
                    resolved to originalQueueRevision,
                    resolved.copy(expectedTrackRevision = null) to originalQueueRevision,
                    resolved.copy(expectedTrackRevision = follower.core.trackRevision) to originalQueueRevision - 1L,
                )) {
                    val freshStates = graph.packets.count { it.message.type == DcSyncMessageType.STATE }
                    assertTrue(follower.core.intercept(command, queueRevision, originalSession))
                    eventually {
                        graph.packets.count { it.message.type == DcSyncMessageType.STATE } > freshStates &&
                            follower.core.state.value.error == DcSyncError.STALE_QUEUE
                    }
                    assertEquals(DcSyncError.STALE_QUEUE, follower.core.state.value.error)
                    assertEquals(
                        "one",
                        host.port.value.queue.displayedItems[0]
                            .id,
                    )
                }

                host.core.stop()
                eventually { !host.core.isActive && !follower.core.isActive }
                settle()
                val beforeStoppedResult = graph.packets.size
                assertTrue(follower.core.intercept(resolved, originalQueueRevision, originalSession))
                assertFalse(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                settle()
                assertEquals(beforeStoppedResult, graph.packets.size)
                graph.drop(host.id, follower.id, intentional = true)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually {
                    follower.core.isFollowing && follower.core.state.value.sessionId != originalSession &&
                        follower.core.trackRevision != null
                }
                settle()
                val before = follower.port.value
                val commands = graph.packets.count { it.message.type == DcSyncMessageType.COMMAND }
                assertTrue(follower.core.intercept(resolved, originalQueueRevision, originalSession))
                settle()
                assertEquals(commands, graph.packets.count { it.message.type == DcSyncMessageType.COMMAND })
                assertEquals(before, follower.port.value)
                assertEquals(
                    "one",
                    host.port.value.queue.displayedItems[0]
                        .id,
                )
            } finally {
                graph.close()
            }
        }

    @Test
    fun roomHostPublishesCounterpartReplacementOnceAndGuestRejectsIt() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                val room = PlaybackRoom(DcRoomRole.HOST)
                host.core.bindRoom(room)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.state.value.roomRole == DcRoomRole.HOST && follower.core.trackRevision != null }
                settle()
                val command =
                    DcPlaybackCommand(
                        DcPlaybackAction.REPLACE_CURRENT,
                        songs = listOf(song("video")),
                        positionMs = 4_000L,
                        expectedTrackRevision = follower.core.trackRevision,
                    )
                assertTrue(follower.core.intercept(command, follower.core.queueRevision, follower.core.state.value.sessionId))
                eventually {
                    follower.port.value.queue.displayedItems
                        .firstOrNull()
                        ?.id == "video" && room.published.size == 1
                }
                settle()
                assertEquals(listOf<Pair<Boolean, Long?>>(true to 4_000L), room.published)
                assertFalse(follower.port.value.playing)
                room.role = DcRoomRole.GUEST
                host.core.bindRoom(room)
                eventually { follower.core.state.value.roomRole == DcRoomRole.GUEST }
                settle()
                val before = host.port.value
                assertTrue(
                    follower.core.intercept(
                        command.copy(songs = listOf(song("audio")), expectedTrackRevision = follower.core.trackRevision),
                        follower.core.queueRevision,
                        follower.core.state.value.sessionId,
                    ),
                )
                eventually { follower.core.state.value.error == DcSyncError.NOT_ALLOWED }
                assertEquals(before, host.port.value)
                assertEquals(before, follower.port.value)
                assertEquals(1, room.published.size)
            } finally {
                graph.close()
            }
        }

    @Test
    fun leavingRoomRestoresPreferredSpeedAndKeepsItAcrossPlaybackTicks() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(playing = true, positionMs = 10_000L, speed = 1.5f))
                val follower = graph.node("b", playback(emptyList()))
                val room = PlaybackRoom(DcRoomRole.HOST, preferredSpeed = 1.5f)
                host.core.bindRoom(room)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.playing && follower.port.value.speed == 1f }
                assertEquals(1f, host.port.value.speed)

                graph.nowMs += 5_000L
                host.port.value = host.port.value.copy(positionMs = 15_000L)
                follower.port.value = follower.port.value.copy(positionMs = 15_000L)
                room.role = DcRoomRole.NONE
                host.core.bindRoom(room)
                eventually {
                    host.port.value.speed == 1.5f && follower.port.value.speed == 1.5f &&
                        follower.core.state.value.roomRole == DcRoomRole.NONE
                }
                val restored = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                assertEquals(15_000L, restored.playback.positionMs)
                assertEquals(graph.nowMs, restored.anchorTimeMs)

                graph.nowMs += 2_000L
                host.port.value = host.port.value.copy(positionMs = 18_000L)
                follower.port.value = follower.port.value.copy(positionMs = 18_000L)
                val updatesBefore = graph.packets.count { it.message.type == DcSyncMessageType.UPDATE }
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.UPDATE } > updatesBefore }
                settle()
                assertEquals(1.5f, host.port.value.speed)
                assertEquals(1.5f, follower.port.value.speed)
                assertEquals(18_000L, host.port.value.positionMs)
                assertEquals(18_000L, follower.port.value.positionMs)
            } finally {
                graph.close()
            }
        }

    @Test
    fun updateCarriesRepeatModeAndShortPlayingSeekIsAppliedExactly() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(playing = true, positionMs = 10_000L))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.playing && follower.core.isFollowing }
                settle()
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.REPEAT, repeatMode = DcRepeatMode.ALL))
                eventually { follower.port.value.repeatMode == DcRepeatMode.ALL }
                assertEquals(
                    DcRepeatMode.ALL,
                    graph.packets
                        .last { it.message.type == DcSyncMessageType.UPDATE }
                        .message.repeatMode,
                )

                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = 10_400L))
                eventually { follower.port.seeks.contains(10_400L) && host.port.seeks.contains(10_400L) }
                assertEquals(10_400L, follower.port.value.positionMs)
                assertTrue(follower.port.value.playing)
                assertTrue(
                    graph.packets
                        .last { it.message.type == DcSyncMessageType.UPDATE }
                        .message.seek,
                )
                assertEquals(DcRepeatMode.ALL, follower.port.value.repeatMode)
            } finally {
                graph.close()
            }
        }

    @Test
    fun oversizedInitialAndNativeSnapshotsNeverReplaceSharedState() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val initial = playback().copy(title = "Original queue")
                val oversizedTitle = "x".repeat(DEVICE_CONNECT_MAX_PLAYBACK_BYTES)
                val host = graph.node("a", initial.copy(title = oversizedTitle))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { host.core.state.value.error == DcSyncError.TOO_LARGE }
                assertFalse(host.core.isActive)
                assertFalse(follower.core.isActive)
                assertTrue(graph.packets.none { it.message.type == DcSyncMessageType.STATE })

                host.port.value = initial
                host.core.onConnectRequested(follower.id)
                eventually { follower.port.value == initial && follower.core.isFollowing }
                val queueRevision = host.core.queueRevision
                val statesBefore = graph.packets.count { it.message.type == DcSyncMessageType.STATE }
                host.port.value = initial.copy(title = oversizedTitle)
                host.core.localStateChanged()
                eventually { host.core.state.value.error == DcSyncError.TOO_LARGE && host.port.value == initial }
                assertEquals(initial, follower.port.value)
                assertEquals(queueRevision, host.core.queueRevision)
                assertEquals(statesBefore, graph.packets.count { it.message.type == DcSyncMessageType.STATE })

                host.core.intercept(
                    DcPlaybackCommand(
                        DcPlaybackAction.REPLACE_QUEUE,
                        songs = initial.queue.displayedItems,
                        index = 0,
                        title = oversizedTitle,
                    ),
                )
                settle()
                assertEquals(DcSyncError.TOO_LARGE, host.core.state.value.error)
                assertEquals(initial, host.port.value)
                assertEquals(initial, follower.port.value)
                assertEquals(queueRevision, host.core.queueRevision)
            } finally {
                graph.close()
            }
        }

    @Test
    fun multiRemoveAndRestorationAreAtomicAndPreserveCurrentTrackRevision() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val initial =
                    playback(
                        List(5) { song("song-$it") },
                    ).let { it.copy(queue = it.queue.copy(currentIndex = 2), positionMs = 12_000L) }
                val host = graph.node("a", initial)
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == initial.queue }
                val first = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                val statesBefore = graph.packets.count { it.message.type == DcSyncMessageType.STATE }
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.REMOVE, indices = setOf(0, 4)))
                eventually { follower.port.value.queue.displayedItems.size == 3 }
                val removed = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                assertEquals(initial.queue.displayedItems.subList(1, 4), follower.port.value.queue.displayedItems)
                assertEquals(1, follower.port.value.queue.currentIndex)
                assertEquals(first.queueRevision + 1L, removed.queueRevision)
                assertEquals(first.trackRevision, removed.trackRevision)
                assertEquals(statesBefore + 1, graph.packets.count { it.message.type == DcSyncMessageType.STATE })
                assertEquals(12_000L, follower.port.value.positionMs)

                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.RESTORE_QUEUE, queue = initial.queue))
                eventually { follower.port.value.queue == initial.queue }
                val restored = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                assertEquals(first.queueRevision + 2L, restored.queueRevision)
                assertEquals(first.trackRevision, restored.trackRevision)
                assertEquals(12_000L, follower.port.value.positionMs)
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.REMOVE, indices = setOf(0, 999)))
                eventually { follower.core.state.value.error == DcSyncError.INVALID_MESSAGE }
                assertEquals(initial.queue, host.port.value.queue)
                assertEquals(initial.queue, follower.port.value.queue)
            } finally {
                graph.close()
            }
        }

    @Test
    fun shuffleRoundTripKeepsSelectedDuplicateAndDoesNotRestartTrack() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val duplicate = song("duplicate")
                val initial =
                    playback(listOf(duplicate, song("middle"), duplicate, song("last"))).let {
                        it.copy(queue = it.queue.copy(currentIndex = 2), positionMs = 20_000L)
                    }
                val host = graph.node("a", initial)
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == initial.queue }
                val first = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SHUFFLE, enabled = true))
                eventually { follower.port.value.queue.isShuffled }
                val shuffled = follower.port.value.queue
                assertEquals(2, shuffled.originalIndices[shuffled.currentIndex])
                assertEquals(initial.queue.originalItems, shuffled.originalItems)
                assertEquals(
                    first.trackRevision,
                    graph
                        .latestSnapshot(host.id, follower.id)
                        .message.snapshot!!
                        .trackRevision,
                )
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SHUFFLE, enabled = false))
                eventually { follower.port.value.queue == initial.queue }
                assertEquals(
                    first.trackRevision,
                    graph
                        .latestSnapshot(host.id, follower.id)
                        .message.snapshot!!
                        .trackRevision,
                )
                assertEquals(20_000L, follower.port.value.positionMs)
                assertFalse(follower.port.value.playing)
            } finally {
                graph.close()
            }
        }

    @Test
    fun repeatRestartsSameOccurrenceAndDuplicateEndEventsAdvanceOnlyOnce() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val initial = playback().copy(playing = true, repeatMode = DcRepeatMode.ONE, positionMs = 300_000L)
                val host = graph.node("a", initial)
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.playing && follower.core.isFollowing }
                settle()
                val first = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                repeat(2) {
                    host.core.playbackEnded()
                    follower.core.playbackEnded()
                }
                eventually { follower.port.value.positionMs == 0L && host.port.value.positionMs == 0L }
                val restarted = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                assertEquals(0, restarted.playback.queue.currentIndex)
                assertEquals(first.trackRevision + 1L, restarted.trackRevision)
                assertEquals(first.queueRevision, restarted.queueRevision)
                assertTrue(follower.port.value.playing)

                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.REPEAT, repeatMode = DcRepeatMode.OFF))
                eventually { follower.port.value.repeatMode == DcRepeatMode.OFF }
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = 300_000L))
                eventually { follower.port.value.positionMs == 300_000L }
                settle()
                repeat(2) {
                    host.core.playbackEnded()
                    follower.core.playbackEnded()
                }
                eventually { follower.port.value.queue.currentIndex == 1 && host.port.value.queue.currentIndex == 1 }
                settle()
                val advanced = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                assertEquals(restarted.trackRevision + 1L, advanced.trackRevision)
                assertEquals(first.queueRevision, advanced.queueRevision)
                assertTrue(follower.port.committed.none { it.playback.queue.currentIndex == 2 })
            } finally {
                graph.close()
            }
        }

    @Test
    fun malformedCommandsAndStaleOrUnrelatedSessionMessagesCannotMutatePlayback() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.node("stranger", playback())
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.queue == host.port.value.queue }
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.ADD, songs = listOf(song("new"))))
                eventually { follower.port.value.queue.displayedItems.size == 4 }
                val current = graph.latestSnapshot(host.id, follower.id).message.snapshot!!
                val authoritative = follower.port.value
                val invalidCommands =
                    listOf(
                        DcPlaybackCommand(DcPlaybackAction.SELECT, index = Int.MAX_VALUE),
                        DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = -1L),
                        DcPlaybackCommand(DcPlaybackAction.SPEED, speed = Float.NaN),
                        DcPlaybackCommand(
                            DcPlaybackAction.RESTORE_QUEUE,
                            queue = current.playback.queue.copy(currentIndex = Int.MAX_VALUE),
                        ),
                    )
                invalidCommands.forEach { command ->
                    graph.deliver(
                        PlaybackPacket(
                            follower.id,
                            host.id,
                            DcSyncMessage(
                                DcSyncMessageType.COMMAND,
                                sessionId = current.sessionId,
                                queueRevision = current.queueRevision,
                                command = command,
                            ),
                        ),
                    )
                }
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } == invalidCommands.size }
                assertEquals(authoritative, host.port.value)
                assertEquals(authoritative, follower.port.value)
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        DcSyncMessage(
                            DcSyncMessageType.STATE,
                            snapshot = current.copy(revision = current.revision + 1L, playback = current.playback.copy(speed = Float.NaN)),
                        ),
                    ),
                )
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } == invalidCommands.size + 1 }

                val wrongPlayback = playback(listOf(song("wrong")))
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        DcSyncMessage(
                            DcSyncMessageType.STATE,
                            snapshot = current.copy(revision = current.revision + 1L, playback = wrongPlayback),
                        ),
                    ),
                )
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } == invalidCommands.size + 2 }
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        DcSyncMessage(
                            DcSyncMessageType.STATE,
                            snapshot = current.copy(revision = current.revision - 1L, playback = wrongPlayback),
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        DcSyncMessage(
                            DcSyncMessageType.UPDATE,
                            sessionId = current.sessionId,
                            revision = current.revision,
                            queueRevision = current.queueRevision,
                            trackRevision = current.trackRevision,
                            index = current.playback.queue.currentIndex,
                            positionMs = 25_000L,
                            durationMs = current.playback.durationMs,
                            speed = current.playback.speed,
                            timestampMs = current.anchorTimeMs - 1L,
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        DcSyncMessage(
                            DcSyncMessageType.STATE,
                            snapshot = current.copy(sessionId = "old-session", revision = current.revision + 1L, playback = wrongPlayback),
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        follower.id,
                        host.id,
                        DcSyncMessage(
                            DcSyncMessageType.COMMAND,
                            sessionId = "old-session",
                            queueRevision = current.queueRevision,
                            command = DcPlaybackCommand(DcPlaybackAction.CLEAR),
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        "stranger",
                        host.id,
                        DcSyncMessage(
                            DcSyncMessageType.COMMAND,
                            sessionId = current.sessionId,
                            queueRevision = current.queueRevision,
                            command = DcPlaybackCommand(DcPlaybackAction.CLEAR),
                        ),
                    ),
                )
                graph.deliver(PlaybackPacket(host.id, follower.id, DcSyncMessage(DcSyncMessageType.LEAVE, sessionId = "old-session")))
                graph.link(host.id, "stranger")
                settle()
                assertFalse(
                    graph.nodes
                        .getValue("stranger")
                        .core.isActive,
                )
                val hostError = host.core.state.value.error
                val followerError = follower.core.state.value.error
                graph.deliver(
                    PlaybackPacket(
                        "stranger",
                        host.id,
                        DcSyncMessage(
                            DcSyncMessageType.ERROR,
                            sessionId = current.sessionId,
                            error = DcSyncError.ROOM_ACTIVE,
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        DcSyncMessage(
                            DcSyncMessageType.ERROR,
                            sessionId = "old-session",
                            error = DcSyncError.UNAVAILABLE,
                        ),
                    ),
                )
                settle()
                assertEquals(authoritative, host.port.value)
                assertEquals(authoritative, follower.port.value)
                assertEquals(current.sessionId, follower.core.state.value.sessionId)
                assertEquals(hostError, host.core.state.value.error)
                assertEquals(followerError, follower.core.state.value.error)
            } finally {
                graph.close()
            }
        }

    @Test
    fun initiatorWinsAndSharesCompleteQueueIncludingIdenticalDuplicatesWithoutEchoes() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val duplicate = song("duplicate").copy(libraryAddToken = "private-add", libraryRemoveToken = "private-remove")
                val original = listOf(duplicate, song("middle"), duplicate)
                val initial =
                    playback(original).copy(
                        queue =
                            MusicQueueSnapshot(
                                listOf(duplicate, duplicate, original[1]),
                                original,
                                1,
                                isShuffled = true,
                                originalIndices = listOf(0, 2, 1),
                            ),
                        title = "Queue title",
                        repeatMode = DcRepeatMode.ONE,
                        positionMs = 4_321L,
                        speed = 1.75f,
                        finite = false,
                    )
                val host = graph.node("z-initiator", initial)
                val follower = graph.node("a-follower", playback(listOf(song("old"))))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value == initial.forWire() }
                assertEquals(host.id, host.core.state.value.coordinatorId)
                assertEquals(host.core.state.value.sessionId, follower.core.state.value.sessionId)
                assertEquals(setOf(host.id, follower.id), host.core.state.value.members)

                val initialApplications = follower.port.committed.size
                val initialStates = graph.packets.count { it.message.type == DcSyncMessageType.STATE }
                graph.deliver(graph.latestSnapshot(host.id, follower.id))
                host.core.localStateChanged()
                follower.core.localStateChanged(trackChanged = true)
                settle()
                assertEquals(initialApplications, follower.port.committed.size)
                assertEquals(initialStates, graph.packets.count { it.message.type == DcSyncMessageType.STATE })
                assertTrue(graph.packets.none { it.message.type == DcSyncMessageType.COMMAND })
            } finally {
                graph.close()
            }
        }

    @Test
    fun memberJoiningThroughFollowerConnectsToExistingCoordinator() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(listOf(song("b-local"))))
                val newcomer = graph.node("c", playback(listOf(song("c-local"))))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == host.port.value.queue && follower.core.isFollowing }
                val session = host.core.state.value.sessionId

                graph.link(newcomer.id, follower.id, initiator = newcomer.id)
                eventually { host.core.state.value.members == setOf("a", "b", "c") && newcomer.port.value.queue == host.port.value.queue }
                assertEquals(session, newcomer.core.state.value.sessionId)
                assertEquals(host.id, newcomer.core.state.value.coordinatorId)
                assertTrue(graph.isLinked(host.id, newcomer.id))
                assertTrue(graph.connectionAttempts.any { it == (newcomer.id to host.id) || it == (host.id to newcomer.id) })

                graph.drop(host.id, newcomer.id, intentional = true)
                eventually { host.core.state.value.members == setOf("a", "b") }
                assertEquals(session, follower.core.state.value.sessionId)
                assertTrue(follower.core.isFollowing)
            } finally {
                graph.close()
            }
        }

    @Test
    fun staleIndexEditIsRejectedAndFollowerReceivesCurrentQueue() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == host.port.value.queue && follower.core.isFollowing }
                graph.hold = { it.from == host.id && it.to == follower.id && it.message.type == DcSyncMessageType.STATE }
                assertTrue(host.core.intercept(DcPlaybackCommand(DcPlaybackAction.ADD, songs = listOf(song("new")))))
                eventually { host.port.value.queue.displayedItems.size == 4 && graph.held.isNotEmpty() }
                val authoritative = host.port.value.queue

                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.REMOVE, index = 1)))
                eventually { follower.core.state.value.error == DcSyncError.STALE_QUEUE }
                assertEquals(authoritative, host.port.value.queue)
                graph.flushHeld()
                eventually { follower.port.value.queue == authoritative }
            } finally {
                graph.close()
            }
        }

    @Test
    fun displayedQueueEditsStayStaleAfterReceivingAndApplyingANewerSnapshot() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.queue == host.port.value.queue }
                val displayed = follower.port.value.queue
                val previousRevision = follower.core.queueRevision
                val gate = follower.port.blockNextApply()
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.MOVE, index = 1, toIndex = 2))
                withTimeout(CORE_TEST_TIMEOUT_MS) { gate.started.await() }
                assertTrue(follower.core.queueRevision != previousRevision)
                val accepted = host.port.value.queue
                val commandCount = graph.packets.count { it.message.type == DcSyncMessageType.COMMAND }
                val edits =
                    listOf(
                        DcPlaybackCommand(DcPlaybackAction.SELECT, index = 1),
                        DcPlaybackCommand(DcPlaybackAction.REMOVE, index = 1),
                        DcPlaybackCommand(DcPlaybackAction.MOVE, index = 1, toIndex = 0),
                    )
                for (command in edits) follower.core.intercept(command, expectedQueue = displayed)
                eventually { follower.core.state.value.error == DcSyncError.STALE_QUEUE }
                settle()
                assertEquals(commandCount, graph.packets.count { it.message.type == DcSyncMessageType.COMMAND })
                assertEquals(accepted, host.port.value.queue)

                gate.release.complete(Unit)
                eventually { follower.port.value.queue == accepted }
                for (command in edits) follower.core.intercept(command, expectedQueue = displayed)
                settle()
                assertEquals(commandCount, graph.packets.count { it.message.type == DcSyncMessageType.COMMAND })
                assertEquals(accepted, host.port.value.queue)

                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SELECT, index = 1), expectedQueue = accepted)
                eventually { host.port.value.queue.currentIndex == 1 && follower.port.value.queue.currentIndex == 1 }
                assertEquals(
                    "three",
                    host.port.value.queue.displayedItems[1]
                        .id,
                )
            } finally {
                graph.close()
            }
        }

    @Test
    fun followerSeekWhilePausedAppliesOnceOnEveryPlayer() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(positionMs = 1_000L))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == host.port.value.queue && follower.core.isFollowing }
                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = 25_000L)))
                eventually { host.port.value.positionMs == 25_000L && follower.port.value.positionMs == 25_000L }
                settle()
                assertFalse(host.port.value.playing)
                assertFalse(follower.port.value.playing)
                assertEquals(1, graph.packets.count { it.message.type == DcSyncMessageType.COMMAND })
                assertEquals(1, host.port.committed.count { it.playback.positionMs == 25_000L })
                assertEquals(1, follower.port.committed.count { it.playback.positionMs == 25_000L })
            } finally {
                graph.close()
            }
        }

    @Test
    fun supersededTrackLoadCannotCommitAfterNewerTrack() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == host.port.value.queue && follower.core.isFollowing }
                val gate = follower.port.blockNextApply()
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                withTimeout(CORE_TEST_TIMEOUT_MS) { gate.started.await() }
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                eventually { follower.port.value.queue.currentIndex == 2 }
                gate.release.complete(Unit)
                eventually { follower.port.discardedLoads == 1 }
                assertEquals(2, follower.port.value.queue.currentIndex)
                assertTrue(follower.port.committed.none { it.playback.queue.currentIndex == 1 })
            } finally {
                graph.close()
            }
        }

    @Test
    fun bufferedFollowerCatchesUpWhenLoadingCompletes() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(playing = true, positionMs = 10_000L))
                val follower = graph.node("b", playback(emptyList()))
                val gate = follower.port.blockNextApply()
                graph.link(host.id, follower.id, initiator = host.id)
                withTimeout(CORE_TEST_TIMEOUT_MS) { gate.started.await() }
                eventually { graph.packets.any { it.message.type == DcSyncMessageType.PONG } }
                settle()
                graph.nowMs += 5_000L
                gate.release.complete(Unit)
                eventually { follower.port.value.positionMs == 15_000L && follower.port.value.playing }
                assertEquals(listOf(15_000L), follower.port.seeks)
                assertEquals(host.port.value.queue, follower.port.value.queue)
            } finally {
                graph.close()
            }
        }

    @Test
    fun coordinatorLossImmediatelyReleasesGuestRestrictionsAndLocalPlayback() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val hostRoom = PlaybackRoom(DcRoomRole.GUEST)
                val followerRoom = PlaybackRoom(DcRoomRole.NONE)
                host.core.bindRoom(hostRoom)
                follower.core.bindRoom(followerRoom)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }
                val session = follower.core.state.value.sessionId
                val queue = follower.port.value.queue
                assertFalse(follower.core.canControl)
                graph.drop(host.id, follower.id, intentional = false)
                eventually { !follower.core.isActive }
                assertFalse(follower.port.value.playing)
                assertTrue(follower.core.canControl)
                assertEquals(DcRoomRole.NONE, follower.core.state.value.roomRole)
                assertTrue(followerRoom.allowed)
                assertEquals(queue, follower.port.value.queue)
                assertEquals(100_000L, graph.nowMs)
                assertFalse(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                follower.port.setPlaying(true)
                assertFalse(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                follower.port.setPlaying(false)
                assertTrue(graph.connectionAttempts.isEmpty())

                graph.link(host.id, follower.id, initiator = follower.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }
                assertEquals(session, follower.core.state.value.sessionId)
                assertEquals(host.id, follower.core.state.value.coordinatorId)
                assertEquals(0, follower.port.value.queue.currentIndex)
                assertTrue(graph.packets.none { it.message.type == DcSyncMessageType.COMMAND })
            } finally {
                graph.close()
            }
        }

    @Test
    fun peerReturnAndDelayedLoadsCannotOverwriteLocalPlaybackWithoutExplicitConnect() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.playing && follower.core.isFollowing }
                val gate = follower.port.blockNextApply()
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                withTimeout(CORE_TEST_TIMEOUT_MS) { gate.started.await() }
                val stale = graph.latestSnapshot(host.id, follower.id)
                graph.autoConnect = false
                graph.drop(host.id, follower.id, intentional = false)
                eventually { !follower.core.isActive }
                assertFalse(follower.port.value.playing)
                val local = playback(listOf(song("local-choice"))).copy(playing = true)
                assertFalse(
                    follower.core.intercept(
                        DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = local.queue.displayedItems, index = 0),
                    ),
                )
                follower.port.value = local
                gate.release.complete(Unit)
                eventually { follower.port.discardedLoads > 0 }
                assertTrue(graph.connectionAttempts.isEmpty())
                graph.link(host.id, follower.id)
                graph.deliver(stale)
                settle()
                assertFalse(follower.core.isActive)
                assertEquals(local, follower.port.value)

                graph.link(host.id, follower.id, initiator = follower.id)
                eventually { follower.core.isFollowing && follower.port.value.queue == host.port.value.queue }
            } finally {
                graph.close()
            }
        }

    @Test
    fun roomHostPublishesFollowerControlsAndGuestAllowsOnlySuggestions() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback().copy(speed = 1.5f))
                val follower = graph.node("b", playback(emptyList()))
                val room = PlaybackRoom(DcRoomRole.HOST)
                val followerRoom = PlaybackRoom(DcRoomRole.NONE)
                host.core.bindRoom(room)
                follower.core.bindRoom(followerRoom)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.state.value.roomRole == DcRoomRole.HOST && follower.port.value.queue == host.port.value.queue }
                assertFalse(followerRoom.allowed)
                assertTrue(room.allowed)
                assertEquals(1f, follower.port.value.speed)
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = 8_000L))
                eventually { room.published.size == 1 && follower.port.value.positionMs == 8_000L }
                assertEquals(8_000L, room.published.single().second)

                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SPEED, speed = 2f))
                eventually { follower.core.state.value.error == DcSyncError.NOT_ALLOWED }
                assertEquals(1f, host.port.value.speed)
                room.role = DcRoomRole.GUEST
                host.core.bindRoom(room)
                eventually { follower.core.state.value.roomRole == DcRoomRole.GUEST }
                assertFalse(follower.core.canControl)
                assertFalse(host.core.canControl)
                val before = host.port.value
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = 2_000L))
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } >= 2 }
                assertEquals(before, host.port.value)
                follower.core.suggestTrack(song("suggested"))
                eventually { room.suggestions == listOf(song("suggested")) }
                assertEquals(1, room.published.size)

                room.role = DcRoomRole.HOST
                host.core.bindRoom(room)
                eventually { follower.core.state.value.roomRole == DcRoomRole.HOST }
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.CLEAR))
                eventually { follower.port.value.queue.displayedItems.size == 1 }
                assertTrue(validDcPlayback(follower.port.value))
                assertEquals(host.port.value.queue, follower.port.value.queue)
                assertFalse(follower.port.value.playing)

                graph.drop(host.id, follower.id, intentional = true)
                eventually { !follower.core.isActive }
                assertTrue(followerRoom.allowed)
            } finally {
                graph.close()
            }
        }

    @Test
    fun activeFollowerRoomRejectsGroupWithoutReplacingPlayback() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val followerInitial = playback(listOf(song("room-track"))).copy(playing = true)
                val follower = graph.node("b", followerInitial)
                val room = PlaybackRoom(DcRoomRole.GUEST)
                follower.core.bindRoom(room)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.state.value.error == DcSyncError.ROOM_ACTIVE }
                assertFalse(follower.core.isActive)
                assertEquals(followerInitial, follower.port.value)
                assertTrue(room.allowed)
                assertEquals(setOf(host.id), host.core.state.value.members)
            } finally {
                graph.close()
            }
        }

    @Test
    fun roomPermissionRefusalDoesNotLeaveStaleJoinIntent() =
        runBlocking {
            val graph = PlaybackGraph(this)
            try {
                val host = graph.node("a", playback())
                val refused = graph.node("b", playback(listOf(song("b-local"))))
                val newcomer = graph.node("c", playback(listOf(song("c-local"))))
                val room = PlaybackRoom(DcRoomRole.NONE).apply { refuseFollowing = true }
                refused.core.bindRoom(room)
                graph.link(host.id, refused.id, initiator = host.id)
                eventually { refused.core.state.value.error == DcSyncError.ROOM_ACTIVE }
                graph.drop(host.id, refused.id, intentional = true)
                room.refuseFollowing = false
                graph.link(refused.id, newcomer.id, initiator = refused.id)
                eventually {
                    newcomer.core.isFollowing && newcomer.core.state.value.coordinatorId == refused.id &&
                        newcomer.port.value.queue == refused.port.value.queue
                }
                assertEquals(refused.port.value.queue, newcomer.port.value.queue)
            } finally {
                graph.close()
            }
        }

    @Test
    fun failedOrCancelledIntroductionAllowsStartingAnUnrelatedGroup() =
        runBlocking {
            for (failure in listOf("failed", "cancelled", "introducer-disconnected")) {
                val graph = PlaybackGraph(this)
                try {
                    val host = graph.node("a", playback())
                    val follower = graph.node("b", playback(emptyList()))
                    val newcomer = graph.node("c", playback(listOf(song("local-choice"))))
                    val other = graph.node("d", playback(emptyList()))
                    graph.link(host.id, follower.id, initiator = host.id)
                    eventually { follower.core.isFollowing && follower.port.value.queue == host.port.value.queue }
                    graph.autoConnect = false
                    graph.link(newcomer.id, follower.id, initiator = newcomer.id)
                    eventually { (newcomer.id to host.id) in graph.connectionAttempts }
                    assertFalse(newcomer.core.isActive)

                    if (failure == "introducer-disconnected") {
                        graph.drop(newcomer.id, follower.id, intentional = true)
                    } else {
                        newcomer.core.onPeerDisconnected(host.id, intentional = failure == "cancelled")
                    }
                    graph.link(newcomer.id, other.id, initiator = newcomer.id)
                    eventually {
                        other.core.isFollowing && other.core.state.value.coordinatorId == newcomer.id &&
                            other.port.value.queue == newcomer.port.value.queue
                    }
                    assertEquals(
                        "local-choice",
                        other.port.value.queue.displayedItems
                            .single()
                            .id,
                    )
                    assertEquals(host.id, follower.core.state.value.coordinatorId)
                    assertEquals(setOf(host.id, follower.id), host.core.state.value.members)
                } finally {
                    graph.close()
                }
            }
        }
}

private class PlaybackGraph(
    private val scope: CoroutineScope,
) {
    val nodes = linkedMapOf<String, PlaybackNode>()
    val packets = mutableListOf<PlaybackPacket>()
    val held = mutableListOf<PlaybackPacket>()
    val connectionAttempts = mutableListOf<Pair<String, String>>()
    var hold: ((PlaybackPacket) -> Boolean)? = null
    var autoConnect = true
    var nowMs = 100_000L
    private val links = mutableSetOf<Set<String>>()

    fun node(
        id: String,
        initial: DcLocalPlaybackState,
    ): PlaybackNode {
        val port = TestPlaybackPort(initial)
        val core =
            DeviceConnectPlaybackCoordinator(
                parentScope = scope,
                localDeviceId = { id },
                send = { target, message ->
                    if (!isLinked(id, target)) {
                        false
                    } else {
                        val packet = PlaybackPacket(id, target, message)
                        packets += packet
                        if (hold?.invoke(packet) == true) held += packet else deliver(packet)
                        true
                    }
                },
                connect = { target ->
                    connectionAttempts += id to target
                    if (autoConnect) link(id, target)
                },
                monotonicClockMs = { nowMs },
            )
        return PlaybackNode(id, core, port).also {
            nodes[id] = it
            port.onApplied = { core.localStateChanged(trackChanged = it) }
            core.attach(port)
        }
    }

    fun isLinked(
        left: String,
        right: String,
    ): Boolean = setOf(left, right) in links

    fun link(
        left: String,
        right: String,
        initiator: String? = null,
    ) {
        if (initiator != null) nodes.getValue(initiator).core.onConnectRequested(if (initiator == left) right else left)
        if (!links.add(setOf(left, right))) return
        nodes.getValue(left).core.onPeerConnected(right)
        nodes.getValue(right).core.onPeerConnected(left)
    }

    fun drop(
        left: String,
        right: String,
        intentional: Boolean,
    ) {
        if (!links.remove(setOf(left, right))) return
        nodes.getValue(left).core.onPeerDisconnected(right, intentional)
        nodes.getValue(right).core.onPeerDisconnected(left, intentional)
    }

    fun deliver(packet: PlaybackPacket) {
        nodes.getValue(packet.to).core.onMessage(packet.from, packet.message)
    }

    fun flushHeld() {
        hold = null
        held.toList().also { held.clear() }.forEach(::deliver)
    }

    fun latestSnapshot(
        from: String,
        to: String,
    ): PlaybackPacket = packets.last { it.from == from && it.to == to && it.message.type == DcSyncMessageType.STATE }

    fun close() {
        nodes.values.forEach { it.core.close() }
        nodes.values.forEach { node -> node.port.gates.forEach { it.release.complete(Unit) } }
    }
}

private data class PlaybackNode(
    val id: String,
    val core: DeviceConnectPlaybackCoordinator,
    val port: TestPlaybackPort,
)

private data class PlaybackPacket(
    val from: String,
    val to: String,
    val message: DcSyncMessage,
)

private class TestPlaybackPort(
    var value: DcLocalPlaybackState,
) : DeviceConnectPlaybackPort {
    val committed = mutableListOf<DcPlaybackSnapshot>()
    val seeks = mutableListOf<Long>()
    val gates = mutableListOf<PlaybackLoadGate>()
    var onApplied: (Boolean) -> Unit = {}
    var discardedLoads = 0
    var pauseFailure: Exception? = null
    var speedFailure: Exception? = null
    private var pendingGate: PlaybackLoadGate? = null

    fun blockNextApply(): PlaybackLoadGate =
        PlaybackLoadGate().also {
            pendingGate = it
            gates += it
        }

    override suspend fun snapshot(): DcLocalPlaybackState = value

    override suspend fun apply(
        snapshot: DcPlaybackSnapshot,
        positionMs: Long,
        shouldCommit: () -> Boolean,
    ) {
        val gate = pendingGate.also { pendingGate = null }
        if (gate != null) {
            gate.started.complete(Unit)
            // A decoder may finish after cancellation; the commit guard must reject that result.
            withContext(NonCancellable) { gate.release.await() }
        }
        if (!shouldCommit()) {
            discardedLoads++
            return
        }
        val trackChanged =
            value.queue.currentIndex != snapshot.playback.queue.currentIndex ||
                value.queue.displayedItems
                    .getOrNull(value.queue.currentIndex)
                    ?.id !=
                snapshot.playback.queue.displayedItems
                    .getOrNull(snapshot.playback.queue.currentIndex)
                    ?.id
        value = snapshot.playback.copy(positionMs = positionMs, ready = true)
        committed += snapshot
        onApplied(trackChanged)
    }

    override suspend fun setPlaying(playing: Boolean) {
        if (!playing) pauseFailure?.let { throw it }
        value = value.copy(playing = playing)
    }

    override suspend fun seekTo(positionMs: Long) {
        seeks += positionMs
        value = value.copy(positionMs = positionMs)
    }

    override suspend fun setSpeed(speed: Float) {
        speedFailure?.let { throw it }
        value = value.copy(speed = speed)
    }
}

private class PlaybackLoadGate {
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
}

private class PlaybackRoom(
    override var role: DcRoomRole,
    override val preferredSpeed: Float = 1f,
) : DeviceConnectRoomBridge {
    override val busy: Boolean get() = role != DcRoomRole.NONE
    var allowed = true
    var refuseFollowing = false
    val suggestions = mutableListOf<SongItem>()
    val published = mutableListOf<Pair<Boolean, Long?>>()

    override fun setParticipationAllowed(allowed: Boolean): Boolean {
        if (!allowed && (busy || refuseFollowing)) return false
        this.allowed = allowed
        return true
    }

    override fun suggest(song: SongItem) {
        suggestions += song
    }

    override fun publishPlaybackChange(
        trackChanged: Boolean,
        seekPositionMs: Long?,
    ) {
        published += trackChanged to seekPositionMs
    }
}

private fun song(id: String): SongItem = SongItem(id, "Title $id", null, emptyList(), null, duration = 300)

private fun playback(items: List<SongItem> = listOf(song("one"), song("two"), song("three"))): DcLocalPlaybackState =
    DcLocalPlaybackState(
        queue = MusicQueueSnapshot(items, items, if (items.isEmpty()) -1 else 0, originalIndices = items.indices.toList()),
        durationMs = if (items.isEmpty()) 0L else 300_000L,
        ready = true,
    )

private suspend fun eventually(predicate: () -> Boolean) {
    withTimeout(CORE_TEST_TIMEOUT_MS) { while (!predicate()) delay(1L) }
}

private suspend fun settle() {
    repeat(12) { yield() }
}

private const val CORE_TEST_TIMEOUT_MS = 5_000L
