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
import kotlin.time.Duration.Companion.milliseconds

class DeviceConnectPlaybackCoordinatorTest {
    @Test
    fun followerStartupDoesNotSeekAgainAfterApplyingAlignedTrack() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true, positionMs = 10_000L))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)

                eventually { follower.core.isFollowing && follower.port.value.ready && follower.port.value.playing }

                assertEquals(1, follower.port.committed.size)
                assertTrue(follower.port.seeks.isEmpty())
            }
        }

    @Test
    fun followerDoesNotResetBaseSpeedOnAlignedPeriodicUpdates() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }

                follower.port.speeds.clear()
                delay(1_100L.milliseconds)

                assertTrue(follower.port.speeds.isEmpty())
            }
        }

    @Test
    fun coordinatorDoesNotSeekItsOwnFrozenPlaybackClock() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true, positionMs = 0L))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }

                // A buffering host's decoder position is frozen while its desired state remains playing.
                graph.nowMs += 10_000L
                delay(1_100L.milliseconds)
                assertTrue(host.port.seeks.isEmpty())
            }
        }

    @Test
    fun cancelledSocketDoesNotKillProcessorAndLocalControlsReturnAfterCoordinatorLoss() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
                eventually {
                    follower.core.isActive && follower.core.state.value.coordinatorId == follower.id &&
                        follower.core.state.value.members == setOf(follower.id)
                }
                assertTrue(follower.port.value.playing)
                assertTrue(follower.core.canControl)
                assertTrue(room.allowed)
                assertEquals(retainedQueue, follower.port.value.queue)
                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                eventually { !follower.port.value.playing }
                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                eventually { follower.port.value.playing }
                graph.hold = null
                val newcomer = graph.node("c", playback(emptyList()))
                graph.link(follower.id, newcomer.id, initiator = follower.id)
                eventually { newcomer.core.isFollowing && newcomer.port.value.queue == retainedQueue }
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY))
                eventually { follower.port.value.playing && newcomer.port.value.playing }
            }
        }

    @Test
    fun onlyCoordinatorOwnsExternalReportingAndSuccessorRestoresIt() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.reportingEnabledCalls.lastOrNull() == false }

                graph.autoConnect = false
                graph.drop(host.id, follower.id, intentional = false)
                eventually {
                    follower.core.state.value.coordinatorId == follower.id &&
                        follower.port.reportingEnabledCalls.lastOrNull() == true
                }
                assertEquals(true, host.port.reportingEnabledCalls.lastOrNull())
            }
        }

    @Test
    fun departingCoordinatorDemotesReportingBeforePausing() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing }

                assertTrue(host.core.removeMember(host.id))
                eventually { host.port.events.contains("reporting:false") && host.port.events.contains("playing:false") }
                assertTrue(
                    host.port.events.indexOfLast { it == "reporting:false" } < host.port.events.indexOfLast { it == "playing:false" },
                )
            }
        }

    @Test
    fun stoppingAnActiveGroupCanPreserveLocalPlayback() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }

                host.core.stopAndAwait(pause = false)

                assertFalse(host.core.isActive)
                assertTrue(host.port.value.playing)
            }
        }

    @Test
    fun coordinatorLossKeepsTheSurvivorPlayingAndControllable() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val survivor = graph.node("b", playback(emptyList()))
                val room = PlaybackRoom(DcRoomRole.NONE)
                survivor.core.bindRoom(room)
                graph.link(first.id, survivor.id, initiator = first.id)
                eventually { survivor.core.isFollowing && survivor.port.value.playing }
                val queue = survivor.port.value.queue
                graph.autoConnect = false
                graph.drop(first.id, survivor.id, intentional = false)
                eventually {
                    survivor.core.isActive && survivor.core.state.value.coordinatorId == survivor.id &&
                        survivor.core.state.value.members == setOf(survivor.id)
                }
                assertTrue(survivor.core.canControl)
                assertTrue(room.allowed)
                assertTrue(survivor.port.value.playing)
                assertEquals(queue, survivor.port.value.queue)
                survivor.core.reportError(DcSyncError.STALE_QUEUE)
                eventually { survivor.core.state.value.error == DcSyncError.STALE_QUEUE }
            }
        }

    @Test
    fun followerReplacesOnlyCurrentOccurrenceAndKeepsMappedPositionPaused() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun replacementRejectsStaleTrackQueueAndResolverSessionWithoutLocalFallback() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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

                assertTrue(host.core.removeMember(follower.id))
                eventually { !follower.core.isActive && host.core.state.value.members == setOf(host.id) }
                host.core.stopAndAwait()
                eventually { !host.core.isActive }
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
            }
        }

    @Test
    fun roomLifecycleAndCodeAreCanonicalForEveryMember() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                val room =
                    PlaybackRoom(DcRoomRole.NONE).apply {
                        connectionState = DcRoomConnectionState.CONNECTING
                    }
                coordinator.core.bindRoom(room)
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually {
                    follower.core.state.value.roomConnectionState == DcRoomConnectionState.CONNECTING
                }
                assertEquals(null, follower.core.state.value.roomCode)

                room.role = DcRoomRole.HOST
                room.connectionState = DcRoomConnectionState.CONNECTED
                room.resumeBundle = roomBundle(sessionAgeMs = 1_000L, roleHint = DcRoomRole.HOST)
                coordinator.core.bindRoom(room)
                eventually {
                    follower.core.state.value.roomRole == DcRoomRole.HOST &&
                        follower.core.state.value.roomConnectionState == DcRoomConnectionState.CONNECTED &&
                        follower.core.state.value.roomCode == "room"
                }

                room.connectionState = DcRoomConnectionState.RECONNECTING
                coordinator.core.bindRoom(room)
                eventually {
                    follower.core.state.value.roomConnectionState == DcRoomConnectionState.RECONNECTING &&
                        follower.core.state.value.roomCode == "room"
                }

                room.role = DcRoomRole.NONE
                room.connectionState = DcRoomConnectionState.DISCONNECTED
                room.resumeBundle = null
                coordinator.core.bindRoom(room)
                eventually {
                    follower.core.state.value.roomRole == DcRoomRole.NONE &&
                        follower.core.state.value.roomConnectionState == DcRoomConnectionState.DISCONNECTED &&
                        follower.core.state.value.roomCode == null
                }
            }
        }

    @Test
    fun periodicUpdateRepairsAMissedRecreatedRoomSnapshot() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                val followerRoom = PlaybackRoom(DcRoomRole.NONE)
                val room =
                    PlaybackRoom(DcRoomRole.HOST).apply {
                        connectionState = DcRoomConnectionState.RECONNECTING
                        resumeBundle = roomBundle(sessionAgeMs = 1_000L, roleHint = DcRoomRole.HOST)
                    }
                coordinator.core.bindRoom(room)
                follower.core.bindRoom(followerRoom)
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually {
                    follower.core.state.value.roomConnectionState == DcRoomConnectionState.RECONNECTING &&
                        follower.core.state.value.roomCode == "room"
                }

                graph.hold = { packet ->
                    packet.from == coordinator.id && packet.to == follower.id && packet.message.type == DcSyncMessageType.STATE
                }
                room.connectionState = DcRoomConnectionState.CONNECTED
                room.resumeBundle =
                    roomBundle(sessionAgeMs = 0L, roleHint = DcRoomRole.HOST).copy(
                        sessionToken = "new-token",
                        roomCode = "NEWROOM1",
                    )
                val recreatedSettings =
                    DcRoomSettings(
                        autoApproveJoins = true,
                        autoApproveSuggestions = true,
                        syncHostVolume = false,
                    )
                room.settings = recreatedSettings

                eventually {
                    graph.held.any {
                        it.message.snapshot?.let { snapshot ->
                            snapshot.roomCode == "NEWROOM1" && snapshot.roomSettings == recreatedSettings
                        } == true
                    }
                }
                eventually {
                    follower.core.state.value.roomConnectionState == DcRoomConnectionState.CONNECTED &&
                        follower.core.state.value.roomCode == "NEWROOM1" &&
                        follower.core.state.value.roomSettings == recreatedSettings &&
                        followerRoom.settings == recreatedSettings
                }
            }
        }

    @Test
    fun followerRoomActionsUseOnlyTheCoordinatorConnection() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                val coordinatorRoom = PlaybackRoom(DcRoomRole.NONE)
                val followerRoom = PlaybackRoom(DcRoomRole.NONE)
                coordinator.core.bindRoom(coordinatorRoom)
                follower.core.bindRoom(followerRoom)
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing && !followerRoom.allowed }

                assertFalse(follower.core.createRoom("bad\nname", "wss://example.test"))
                assertFalse(follower.core.joinRoom("ROOM１２３４", "Group guest", "wss://example.test"))
                assertTrue(follower.core.createRoom("Group name", "wss://example.test"))
                eventually {
                    coordinatorRoom.createdRooms == listOf("Group name" to "wss://example.test") &&
                        follower.core.state.value.roomConnectionState == DcRoomConnectionState.CONNECTING
                }
                assertTrue(followerRoom.createdRooms.isEmpty())
                assertTrue(follower.core.createRoom("Duplicate", "wss://example.test"))
                eventually { follower.core.state.value.error == DcSyncError.ROOM_ACTIVE }
                assertEquals(1, coordinatorRoom.createdRooms.size)

                coordinatorRoom.role = DcRoomRole.HOST
                coordinatorRoom.connectionState = DcRoomConnectionState.CONNECTED
                coordinatorRoom.resumeBundle = roomBundle(sessionAgeMs = 0L, roleHint = DcRoomRole.HOST)
                coordinator.core.bindRoom(coordinatorRoom)
                eventually { follower.core.state.value.roomCode == "room" }

                assertTrue(follower.core.leaveRoom())
                eventually {
                    coordinatorRoom.leaveCount == 1 &&
                        follower.core.state.value.roomConnectionState == DcRoomConnectionState.DISCONNECTED
                }
                assertEquals(0, followerRoom.leaveCount)

                assertTrue(follower.core.joinRoom("ABCD1234", "Group guest", "wss://example.test"))
                eventually {
                    coordinatorRoom.joinedRooms ==
                        listOf(Triple("ABCD1234", "Group guest", "wss://example.test")) &&
                        follower.core.state.value.roomCode == "ABCD1234"
                }
                assertTrue(followerRoom.joinedRooms.isEmpty())
            }
        }

    @Test
    fun followerRoomSettingsConvergeAndSurviveCoordinatorElection() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val survivor = graph.node("c", playback(emptyList()))
                val coordinatorRoom = PlaybackRoom(DcRoomRole.NONE)
                val followerRoom = PlaybackRoom(DcRoomRole.NONE)
                val survivorRoom = PlaybackRoom(DcRoomRole.NONE)
                coordinator.core.bindRoom(coordinatorRoom)
                follower.core.bindRoom(followerRoom)
                survivor.core.bindRoom(survivorRoom)
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                graph.link(survivor.id, follower.id, initiator = survivor.id)
                eventually { graph.nodes.values.all { it.core.state.value.members == setOf("a", "b", "c") } }

                assertTrue(follower.core.setRoomSetting(DcRoomSetting.AUTO_APPROVE_JOINS, true))
                assertTrue(follower.core.setRoomSetting(DcRoomSetting.AUTO_APPROVE_SUGGESTIONS, true))
                assertTrue(follower.core.setRoomSetting(DcRoomSetting.SYNC_HOST_VOLUME, false))
                val expected =
                    DcRoomSettings(
                        autoApproveJoins = true,
                        autoApproveSuggestions = true,
                        syncHostVolume = false,
                    )
                eventually {
                    graph.nodes.values.all { it.core.state.value.roomSettings == expected } &&
                        listOf(coordinatorRoom, followerRoom, survivorRoom).all { it.settings == expected }
                }

                graph.autoConnect = false
                graph.drop(coordinator.id, follower.id, intentional = false)
                graph.drop(coordinator.id, survivor.id, intentional = false)
                eventually {
                    follower.core.state.value.coordinatorId == follower.id &&
                        follower.core.state.value.members == setOf(follower.id, survivor.id) &&
                        survivor.core.state.value.coordinatorId == follower.id
                }
                assertEquals(expected, follower.core.state.value.roomSettings)
                assertEquals(expected, survivor.core.state.value.roomSettings)
                assertEquals(expected, followerRoom.settings)
                assertEquals(expected, survivorRoom.settings)
            }
        }

    @Test
    fun roomHostPublishesCounterpartReplacementOnceAndGuestRejectsIt() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun leavingRoomRestoresPreferredSpeedAndKeepsItAcrossPlaybackTicks() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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

                fun pongCount() =
                    graph.packets.count {
                        it.from == host.id && it.to == follower.id && it.message.type == DcSyncMessageType.PONG
                    }
                val pongsBefore = pongCount()
                eventually { pongCount() > pongsBefore }
                settle()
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
            }
        }

    @Test
    fun updateCarriesRepeatModeAndShortPlayingSeekIsAppliedExactly() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun oversizedInitialAndNativeSnapshotsNeverReplaceSharedState() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun multiRemoveAndRestorationAreAtomicAndPreserveCurrentTrackRevision() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun shuffleRoundTripKeepsSelectedDuplicateAndDoesNotRestartTrack() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun repeatRestartsSameOccurrenceAndDuplicateEndEventsAdvanceOnlyOnce() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun malformedCommandsAndStaleOrUnrelatedSessionMessagesCannotMutatePlayback() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
                                epoch = current.epoch,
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
                        stateMessage(
                            current.copy(revision = current.revision + 1L, playback = current.playback.copy(speed = Float.NaN)),
                            host.id,
                        ),
                    ),
                )
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } == invalidCommands.size + 1 }

                val wrongPlayback = playback(listOf(song("wrong")))
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        stateMessage(current.copy(revision = current.revision + 1L, playback = wrongPlayback), host.id),
                    ),
                )
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } == invalidCommands.size + 2 }
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        stateMessage(current.copy(revision = current.revision - 1L, playback = wrongPlayback), host.id),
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
                            epoch = current.epoch,
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        host.id,
                        follower.id,
                        stateMessage(
                            current.copy(sessionId = "old-session", revision = current.revision + 1L, playback = wrongPlayback),
                            host.id,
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
            }
        }

    @Test
    fun initiatorWinsAndSharesCompleteQueueIncludingIdenticalDuplicatesWithoutEchoes() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun memberJoiningThroughFollowerConnectsToExistingCoordinator() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(listOf(song("b-local"))))
                val newcomer = graph.node("c", playback(listOf(song("c-local"))))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == host.port.value.queue && follower.core.isFollowing }
                val session = host.core.state.value.sessionId

                graph.link(newcomer.id, follower.id, initiator = newcomer.id)
                eventually {
                    host.core.state.value.members == setOf("a", "b", "c") &&
                        newcomer.core.state.value.sessionId == session && newcomer.port.value.queue == host.port.value.queue
                }
                assertEquals(session, newcomer.core.state.value.sessionId)
                assertEquals(host.id, newcomer.core.state.value.coordinatorId)
                assertTrue(graph.isLinked(host.id, newcomer.id))
                assertTrue(graph.connectionAttempts.any { it == (newcomer.id to host.id) || it == (host.id to newcomer.id) })

                graph.drop(host.id, newcomer.id, intentional = true)
                eventually { host.core.state.value.members == setOf("a", "b") }
                assertEquals(session, follower.core.state.value.sessionId)
                assertTrue(follower.core.isFollowing)
            }
        }

    @Test
    fun playingNewcomerKeepsAdvancingWhileFullMeshAdmissionFinishes() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback(listOf(song("group"))))
                val follower = graph.node("b", playback(emptyList()))
                val newcomer =
                    graph.node(
                        "c",
                        playback(listOf(song("newcomer"))).copy(playing = true, positionMs = 1_000L),
                    )
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                graph.hold = {
                    it.from == newcomer.id && it.to == coordinator.id && it.message.type == DcSyncMessageType.JOIN
                }

                graph.link(newcomer.id, follower.id, initiator = newcomer.id)
                eventually { graph.held.any { it.message.type == DcSyncMessageType.JOIN } }
                graph.nowMs += 5_000L
                graph.flushHeld()

                eventually {
                    coordinator.core.state.value.members == setOf("a", "b", "c") &&
                        coordinator.port.value.queue.displayedItems
                            .singleOrNull()
                            ?.id == "newcomer" &&
                        coordinator.port.value.positionMs == 6_000L
                }
                assertEquals(
                    "newcomer",
                    coordinator.port.value.queue.displayedItems
                        .single()
                        .id,
                )
                assertEquals(6_000L, coordinator.port.value.positionMs)
            }
        }

    @Test
    fun staleIndexEditIsRejectedAndFollowerReceivesCurrentQueue() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun displayedQueueEditsStayStaleAfterReceivingAndApplyingANewerSnapshot() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.core.isFollowing && follower.port.value.queue == host.port.value.queue }
                val displayed = follower.port.value.queue
                val previousRevision = follower.core.queueRevision
                val gate = follower.port.blockNextApply()
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.MOVE, index = 1, toIndex = 2))
                withTimeout(CORE_TEST_TIMEOUT_MS.milliseconds) { gate.started.await() }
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
            }
        }

    @Test
    fun followerSeekWhilePausedAppliesOnceOnEveryPlayer() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun supersededTrackLoadCannotCommitAfterNewerTrack() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.queue == host.port.value.queue && follower.core.isFollowing }
                val gate = follower.port.blockNextApply()
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                withTimeout(CORE_TEST_TIMEOUT_MS.milliseconds) { gate.started.await() }
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                eventually { follower.port.value.queue.currentIndex == 2 }
                gate.release.complete(Unit)
                eventually { follower.port.discardedLoads == 1 }
                assertEquals(2, follower.port.value.queue.currentIndex)
                assertTrue(follower.port.committed.none { it.playback.queue.currentIndex == 1 })
            }
        }

    @Test
    fun bufferedFollowerCatchesUpWhenLoadingCompletes() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true, positionMs = 10_000L))
                val follower = graph.node("b", playback(emptyList()))
                val gate = follower.port.blockNextApply()
                graph.link(host.id, follower.id, initiator = host.id)
                withTimeout(CORE_TEST_TIMEOUT_MS.milliseconds) { gate.started.await() }
                eventually { graph.packets.any { it.message.type == DcSyncMessageType.PONG } }
                settle()
                graph.nowMs += 5_000L
                gate.release.complete(Unit)
                eventually { follower.port.value.positionMs == 15_000L && follower.port.value.playing }
                assertEquals(listOf(15_000L), follower.port.seeks)
                assertEquals(host.port.value.queue, follower.port.value.queue)
            }
        }

    @Test
    fun coordinatorLossImmediatelyReleasesGuestRestrictionsAndLocalPlayback() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
                graph.autoConnect = false
                graph.drop(host.id, follower.id, intentional = false)
                eventually {
                    follower.core.isActive && follower.core.state.value.coordinatorId == follower.id &&
                        follower.core.state.value.members == setOf(follower.id)
                }
                assertTrue(follower.port.value.playing)
                assertTrue(follower.core.canControl)
                assertEquals(DcRoomRole.NONE, follower.core.state.value.roomRole)
                assertTrue(followerRoom.allowed)
                assertEquals(queue, follower.port.value.queue)
                assertEquals(100_000L, graph.nowMs)
                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                eventually { !follower.port.value.playing }
                assertTrue(follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                eventually { follower.port.value.playing }
                assertTrue(graph.connectionAttempts.isNotEmpty())

                graph.link(host.id, follower.id, initiator = follower.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }
                assertEquals(session, follower.core.state.value.sessionId)
                assertEquals(host.id, follower.core.state.value.coordinatorId)
                assertEquals(0, follower.port.value.queue.currentIndex)
            }
        }

    @Test
    fun delayedLoadsCannotOverwritePlaybackAndOneSidedQueueChangesAutoRejoin() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(host.id, follower.id, initiator = host.id)
                eventually { follower.port.value.playing && follower.core.isFollowing }
                val gate = follower.port.blockNextApply()
                host.core.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))
                withTimeout(CORE_TEST_TIMEOUT_MS.milliseconds) { gate.started.await() }
                val stale = graph.latestSnapshot(host.id, follower.id)
                graph.autoConnect = false
                graph.drop(host.id, follower.id, intentional = false)
                eventually { follower.core.isActive && follower.core.state.value.coordinatorId == follower.id }
                assertTrue(follower.port.value.playing)
                val local = playback(listOf(song("local-choice"))).copy(playing = true)
                assertTrue(
                    follower.core.intercept(
                        DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = local.queue.displayedItems, index = 0),
                    ),
                )
                eventually { follower.port.value.queue == local.queue }
                gate.release.complete(Unit)
                eventually { follower.port.discardedLoads > 0 }
                graph.link(host.id, follower.id)
                graph.deliver(stale)
                eventually {
                    host.core.state.value.members == setOf(host.id, follower.id) &&
                        host.port.value.queue == local.queue && follower.port.value.queue == local.queue
                }
            }
        }

    @Test
    fun roomHostPublishesFollowerControlsAndGuestAllowsOnlySuggestions() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
                val errorsBeforeInvalidSuggestion = graph.packets.count { it.message.type == DcSyncMessageType.ERROR }
                follower.core.intercept(
                    DcPlaybackCommand(DcPlaybackAction.SUGGEST, songs = listOf(song("invalid").copy(duration = Long.MAX_VALUE))),
                )
                eventually { graph.packets.count { it.message.type == DcSyncMessageType.ERROR } > errorsBeforeInvalidSuggestion }
                assertEquals(listOf(song("suggested")), room.suggestions)
                assertEquals(1, room.published.size)

                room.role = DcRoomRole.HOST
                host.core.bindRoom(room)
                eventually { follower.core.state.value.roomRole == DcRoomRole.HOST }
                follower.core.intercept(DcPlaybackCommand(DcPlaybackAction.CLEAR))
                eventually { follower.port.value.queue.displayedItems.size == 1 }
                assertTrue(validDcPlayback(follower.port.value))
                assertEquals(host.port.value.queue, follower.port.value.queue)
                assertFalse(follower.port.value.playing)

                assertTrue(host.core.removeMember(follower.id))
                eventually { !follower.core.isActive }
                assertTrue(followerRoom.allowed)
            }
        }

    @Test
    fun activeRoomPlaybackWinsTheGroupAndKeepsItsExternalRole() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val host = graph.node("a", playback())
                val followerInitial = playback(listOf(song("room-track"))).copy(playing = true)
                val follower = graph.node("b", followerInitial)
                val room = PlaybackRoom(DcRoomRole.GUEST)
                follower.core.bindRoom(room)
                graph.link(host.id, follower.id, initiator = host.id)
                eventually {
                    follower.core.isActive && follower.core.state.value.coordinatorId == follower.id &&
                        host.core.isFollowing && host.port.value.queue == followerInitial.queue
                }
                assertEquals(followerInitial, follower.port.value)
                assertTrue(room.allowed)
                assertFalse(follower.core.canControl)
                assertEquals(DcRoomRole.GUEST, host.core.state.value.roomRole)
                assertEquals(setOf(host.id, follower.id), host.core.state.value.members)
            }
        }

    @Test
    fun matchingStandbyRoomDoesNotBlockGroupAdmission() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val sharedBundle = roomBundle(sessionAgeMs = 1_000L, roleHint = DcRoomRole.HOST)
                val coordinatorRoom =
                    PlaybackRoom(DcRoomRole.HOST).apply {
                        connectionState = DcRoomConnectionState.CONNECTED
                        resumeBundle = sharedBundle
                    }
                val followerRoom =
                    PlaybackRoom(DcRoomRole.NONE).apply {
                        connectionState = DcRoomConnectionState.RECONNECTING
                        resumeBundle = sharedBundle.copy(sessionAgeMs = 2_000L, roleHint = DcRoomRole.NONE)
                    }
                coordinator.core.bindRoom(coordinatorRoom)
                follower.core.bindRoom(followerRoom)

                graph.link(coordinator.id, follower.id, initiator = coordinator.id)

                eventually { follower.core.isFollowing }
                assertEquals(setOf(coordinator.id, follower.id), follower.core.state.value.members)
                assertEquals(1, followerRoom.detachCount)
                assertFalse(followerRoom.allowed)
            }
        }

    @Test
    fun failedAdmissionKeepsMatchingStandbyRoom() =
        runBlocking {
            PlaybackGraph(this, pairingTimeoutMs = 25L).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val sharedBundle = roomBundle(sessionAgeMs = 1_000L, roleHint = DcRoomRole.HOST)
                coordinator.core.bindRoom(
                    PlaybackRoom(DcRoomRole.HOST).apply {
                        connectionState = DcRoomConnectionState.CONNECTED
                        resumeBundle = sharedBundle
                    },
                )
                val followerRoom =
                    PlaybackRoom(DcRoomRole.NONE).apply {
                        connectionState = DcRoomConnectionState.RECONNECTING
                        resumeBundle = sharedBundle.copy(sessionAgeMs = 2_000L, roleHint = DcRoomRole.NONE)
                    }
                follower.core.bindRoom(followerRoom)
                graph.hold = { it.from == follower.id && it.message.type == DcSyncMessageType.JOIN }

                graph.link(coordinator.id, follower.id, initiator = coordinator.id)

                eventually { follower.core.state.value.error == DcSyncError.UNAVAILABLE }
                assertEquals(0, followerRoom.detachCount)
                assertEquals(sharedBundle.sessionToken, followerRoom.resumeBundle?.sessionToken)
                assertTrue(followerRoom.allowed)
            }
        }

    @Test
    fun roomPermissionRefusalDoesNotLeaveStaleJoinIntent() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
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
            }
        }

    @Test
    fun failedOrCancelledIntroductionAllowsStartingAnUnrelatedGroup() =
        runBlocking {
            for (failure in listOf("failed", "cancelled", "introducer-disconnected")) {
                PlaybackGraph(this).use { graph ->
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
                }
            }
        }

    @Test
    fun playingPeerWinsItsQueueAndStartsAsTheOnlyAudioOutput() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val initiator = graph.node("a", playback(listOf(song("paused"))))
                val active = graph.node("b", playback(listOf(song("playing"))).copy(playing = true))

                graph.link(initiator.id, active.id, initiator = initiator.id)

                eventually {
                    initiator.port.value.queue.displayedItems
                        .single()
                        .id == "playing" &&
                        initiator.core.state.value.audioOutputIds == setOf(active.id)
                }
                assertEquals(active.id, initiator.core.state.value.coordinatorId)
                assertFalse(initiator.port.audioOutputEnabled)
                assertTrue(active.port.audioOutputEnabled)
            }
        }

    @Test
    fun localFileWinningQueueRejectsConnectionAtomically() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val local = song("local-track").copy(isLocal = true)
                val active = playback(listOf(local)).copy(playing = true)
                val initiator = graph.node("a", active)
                val peerInitial = playback(listOf(song("peer")))
                val peer = graph.node("b", peerInitial)

                graph.link(initiator.id, peer.id, initiator = initiator.id)

                eventually {
                    initiator.core.state.value.error == DcSyncError.UNSHAREABLE_QUEUE ||
                        peer.core.state.value.error == DcSyncError.UNSHAREABLE_QUEUE
                }
                assertFalse(initiator.core.isActive)
                assertFalse(peer.core.isActive)
                assertEquals(active, initiator.port.value)
                assertEquals(peerInitial, peer.port.value)
            }
        }

    @Test
    fun audioOutputSelectionIsSharedAndTheFinalOutputIsProtected() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                eventually { second.core.isFollowing && !second.port.audioOutputEnabled }

                assertTrue(second.core.setAudioOutput(second.id, true))
                eventually {
                    first.core.state.value.audioOutputIds == setOf(first.id, second.id) && second.port.audioOutputEnabled
                }
                assertTrue(first.core.setAudioOutput(first.id, false))
                eventually {
                    first.core.state.value.audioOutputIds == setOf(second.id) && !first.port.audioOutputEnabled
                }
                assertTrue(second.core.setAudioOutput(second.id, false))
                eventually { second.core.state.value.error == DcSyncError.FINAL_OUTPUT_REQUIRED }
                assertEquals(setOf(second.id), first.core.state.value.audioOutputIds)
                assertTrue(second.port.audioOutputEnabled)
            }
        }

    @Test
    fun threeDeviceMeshElectsLowestReachableSurvivorAndRejectsTheOldEpoch() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                val third = graph.node("c", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                eventually { second.core.isFollowing }
                graph.link(third.id, second.id, initiator = third.id)
                eventually {
                    first.core.state.value.members == setOf("a", "b", "c") && second.port.value.playing && third.port.value.playing
                }
                assertTrue(graph.isLinked("a", "b"))
                assertTrue(graph.isLinked("a", "c"))
                assertTrue(graph.isLinked("b", "c"))
                val oldEpoch = first.core.state.value.epoch

                graph.autoConnect = false
                graph.drop("a", "b", intentional = false)
                graph.drop("a", "c", intentional = false)
                eventually {
                    second.core.state.value.coordinatorId == "b" &&
                        second.core.state.value.members == setOf("b", "c") &&
                        third.core.state.value.coordinatorId == "b"
                }
                assertTrue(second.port.value.playing)
                assertTrue(third.port.value.playing)
                assertTrue(second.core.state.value.epoch > oldEpoch)
                val before = second.port.value
                graph.deliver(
                    PlaybackPacket(
                        third.id,
                        second.id,
                        DcSyncMessage(
                            type = DcSyncMessageType.UPDATE,
                            sessionId = second.core.state.value.sessionId,
                            coordinatorId = third.id,
                            revision = Long.MAX_VALUE,
                            queueRevision = second.core.queueRevision ?: 0L,
                            trackRevision = second.core.trackRevision ?: 0L,
                            index = before.queue.currentIndex,
                            positionMs = 0L,
                            durationMs = before.durationMs,
                            playing = false,
                            speed = before.speed,
                            timestampMs = graph.nowMs,
                            epoch = oldEpoch,
                        ),
                    ),
                )
                settle()
                assertEquals(before, second.port.value)
            }
        }

    @Test
    fun intentionalRemovalPausesOnlyTheRemovedDeviceAndKeepsSurvivorsPlaying() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val removed = graph.node("b", playback(emptyList()))
                val survivor = graph.node("c", playback(emptyList()))
                graph.link(first.id, removed.id, initiator = first.id)
                eventually { removed.core.isFollowing }
                graph.link(survivor.id, removed.id, initiator = survivor.id)
                eventually {
                    first.core.state.value.members == setOf("a", "b", "c") &&
                        removed.port.value.queue == first.port.value.queue && survivor.port.value.queue == first.port.value.queue
                }
                val retained = removed.port.value.queue

                assertTrue(first.core.removeMember(removed.id))

                eventually {
                    !removed.core.isActive && !removed.port.value.playing &&
                        first.core.state.value.members == setOf("a", "c") && survivor.port.value.playing
                }
                assertEquals(retained, removed.port.value.queue)
                assertTrue(removed.port.audioOutputEnabled)
                assertTrue(first.port.value.playing)
            }
        }

    @Test
    fun selfDisconnectPausesDepartingDeviceAndRestoresSurvivorAudio() =
        runBlocking {
            for (leavingId in listOf("a", "b")) {
                PlaybackGraph(this).use { graph ->
                    val coordinator = graph.node("a", playback().copy(playing = true))
                    val follower = graph.node("b", playback(emptyList()))
                    graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                    eventually { follower.core.isFollowing && follower.port.value.queue == coordinator.port.value.queue }
                    val leaving = graph.nodes.getValue(leavingId)
                    val survivor = if (leaving == coordinator) follower else coordinator
                    val retained = leaving.port.value.queue

                    assertTrue(leaving.core.setAudioOutput(leaving.id, true))
                    assertTrue(leaving.core.setAudioOutput(survivor.id, false))
                    eventually {
                        leaving.core.state.value.audioOutputIds == setOf(leaving.id) &&
                            survivor.core.state.value.audioOutputIds == setOf(leaving.id) && !survivor.port.audioOutputEnabled
                    }

                    assertTrue(leaving.core.removeMember(leaving.id))

                    eventually {
                        !leaving.core.isActive && !leaving.port.value.playing &&
                            survivor.core.state.value.members == setOf(survivor.id) &&
                            survivor.core.state.value.audioOutputIds == setOf(survivor.id) &&
                            survivor.port.audioOutputEnabled && survivor.port.value.playing
                    }
                    assertEquals(retained, leaving.port.value.queue)
                    assertTrue(leaving.port.audioOutputEnabled)
                    assertEquals(survivor.id, survivor.core.state.value.coordinatorId)
                }
            }
        }

    @Test
    fun manualRemovalWaitsForLeaveReceiptBeforeClosingAndNeitherPeerReconnects() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing && follower.port.value.playing }
                graph.autoConnect = false
                graph.hold = {
                    it.from == coordinator.id && it.to == follower.id && it.message.type == DcSyncMessageType.LEAVE &&
                        it.message.peerId == follower.id && it.message.snapshot != null
                }

                assertTrue(coordinator.core.removeMember(follower.id))
                eventually { graph.held.any { it.message.type == DcSyncMessageType.LEAVE } }
                assertEquals(setOf(coordinator.id), coordinator.core.state.value.members)
                assertTrue(graph.disconnectAttempts.isEmpty())

                graph.flushHeld()
                eventually {
                    !follower.core.isActive && !follower.port.value.playing &&
                        graph.disconnectAttempts.contains(follower.id to coordinator.id)
                }
                graph.drop(coordinator.id, follower.id, intentional = false)

                eventually {
                    coordinator.core.state.value.reconnectingMembers
                        .isEmpty() &&
                        follower.core.state.value.reconnectingMembers
                            .isEmpty()
                }
                assertTrue(graph.connectionAttempts.isEmpty())
            }
        }

    @Test
    fun selfRemovalStillWaitsForCoordinatorWhenAnotherMemberDisconnects() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val other = graph.node("c", playback(emptyList()))
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                graph.link(other.id, follower.id, initiator = other.id)
                eventually { follower.core.state.value.members == setOf(coordinator.id, follower.id, other.id) }
                graph.autoConnect = false
                graph.hold = {
                    it.from == coordinator.id && it.to == follower.id && it.message.type == DcSyncMessageType.LEAVE &&
                        it.message.peerId == follower.id && it.message.snapshot != null
                }

                assertTrue(follower.core.removeMember(follower.id))
                eventually { graph.held.any { it.to == follower.id && it.message.type == DcSyncMessageType.LEAVE } }
                graph.drop(follower.id, other.id, intentional = false)

                eventually {
                    follower.core.isActive && follower.core.state.value.coordinatorId == coordinator.id
                }

                graph.flushHeld()
                eventually { !follower.core.isActive }
            }
        }

    @Test
    fun rejoinAdoptsOneSidedQueueChangeAndReportsDivergentQueuesUntilExplicitConnect() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                eventually { second.core.isFollowing }
                graph.autoConnect = false
                graph.drop(first.id, second.id, intentional = false)
                eventually { first.core.isActive && second.core.isActive && second.core.state.value.coordinatorId == second.id }

                val changed = song("changed-on-b")
                second.core.intercept(DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(changed), index = 0))
                eventually {
                    second.port.value.queue.displayedItems
                        .singleOrNull()
                        ?.id == changed.id
                }
                graph.link(first.id, second.id)
                eventually {
                    first.core.state.value.members == setOf(first.id, second.id) &&
                        first.port.value.queue.displayedItems
                            .singleOrNull()
                            ?.id == changed.id &&
                        second.port.value.queue == first.port.value.queue
                }

                graph.drop(first.id, second.id, intentional = false)
                eventually { first.core.state.value.members == setOf(first.id) && second.core.state.value.members == setOf(second.id) }
                first.core.intercept(
                    DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(song("first-change")), index = 0),
                )
                second.core.intercept(
                    DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(song("second-change")), index = 0),
                )
                eventually {
                    first.port.value.queue.displayedItems
                        .singleOrNull()
                        ?.id == "first-change" &&
                        second.port.value.queue.displayedItems
                            .singleOrNull()
                            ?.id == "second-change"
                }
                graph.link(first.id, second.id)
                eventually {
                    first.core.state.value.error == DcSyncError.SPLIT_CONFLICT &&
                        second.core.state.value.error == DcSyncError.SPLIT_CONFLICT
                }
                assertTrue(first.port.value.playing)
                assertTrue(second.port.value.playing)

                graph.link(first.id, second.id, initiator = first.id)
                eventually {
                    first.port.value.queue == second.port.value.queue &&
                        first.port.value.queue.displayedItems
                            .singleOrNull()
                            ?.id == "first-change"
                }
            }
        }

    @Test
    fun remoteQueueWinnerKeepsAdvancingWhileMergeFinishes() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                eventually { second.core.isFollowing }
                graph.autoConnect = false
                graph.drop(first.id, second.id, intentional = false)
                eventually { first.core.state.value.members == setOf("a") && second.core.state.value.members == setOf("b") }
                first.core.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE))
                second.core.intercept(
                    DcPlaybackCommand(
                        DcPlaybackAction.REPLACE_QUEUE,
                        songs = listOf(song("remote")),
                        index = 0,
                        positionMs = 2_000L,
                    ),
                )
                eventually {
                    !first.port.value.playing && second.port.value.queue.displayedItems
                        .singleOrNull()
                        ?.id == "remote"
                }
                graph.hold = {
                    it.from == second.id && it.to == first.id && it.message.type == DcSyncMessageType.MERGE_READY
                }

                graph.link(first.id, second.id)
                eventually { graph.held.any { it.message.type == DcSyncMessageType.MERGE_READY } }
                graph.nowMs += 4_000L
                graph.flushHeld()

                eventually {
                    first.core.state.value.members == setOf("a", "b") &&
                        first.port.value.queue.displayedItems
                            .singleOrNull()
                            ?.id == "remote" &&
                        first.port.value.positionMs == 6_000L
                }
                assertEquals(
                    "remote",
                    first.port.value.queue.displayedItems
                        .single()
                        .id,
                )
                assertEquals(6_000L, first.port.value.positionMs)
            }
        }

    @Test
    fun forgedStateFromReachableMemberCannotReplaceTheCoordinatorSnapshot() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val forger = graph.node("c", playback(emptyList()))
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                graph.link(forger.id, follower.id, initiator = forger.id)
                eventually { coordinator.core.state.value.members == setOf("a", "b", "c") }
                val current = graph.latestSnapshot(coordinator.id, follower.id).message.snapshot!!
                val original = follower.port.value
                val forgedPlayback = playback(listOf(song("forged"))).copy(playing = true)
                val forged =
                    current.copy(
                        revision = current.revision + 1L,
                        queueRevision = current.queueRevision + 1L,
                        trackRevision = current.trackRevision + 1L,
                        playback = forgedPlayback,
                        anchorTimeMs = current.anchorTimeMs + 1L,
                        epoch = current.epoch + 1L,
                        audioOutputIds = setOf(forger.id),
                        queueStateId = "forged-state",
                    )

                graph.deliver(PlaybackPacket(forger.id, follower.id, stateMessage(forged, forger.id)))
                settle()

                assertEquals(coordinator.id, follower.core.state.value.coordinatorId)
                assertEquals(current.epoch, follower.core.state.value.epoch)
                assertEquals(current.audioOutputIds, follower.core.state.value.audioOutputIds)
                assertEquals(original, follower.port.value)
            }
        }

    @Test
    fun forgedAndStaleLeaveMessagesCannotRemoveMembersOrCloseLinks() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val target = graph.node("b", playback(emptyList()))
                val forger = graph.node("c", playback(emptyList()))
                graph.link(coordinator.id, target.id, initiator = coordinator.id)
                eventually { target.core.isFollowing }
                graph.link(forger.id, target.id, initiator = forger.id)
                eventually { coordinator.core.state.value.members == setOf("a", "b", "c") }
                val current = graph.latestSnapshot(coordinator.id, target.id).message.snapshot!!
                val withoutTarget =
                    current.copy(
                        revision = current.revision + 1L,
                        anchorTimeMs = current.anchorTimeMs + 1L,
                        members = current.members - target.id,
                        audioOutputIds = current.audioOutputIds - target.id,
                    )
                graph.deliver(
                    PlaybackPacket(
                        forger.id,
                        coordinator.id,
                        stateMessage(withoutTarget, coordinator.id, DcSyncMessageType.LEAVE, target.id),
                    ),
                )
                val stale =
                    current.copy(
                        revision = current.revision + 1L,
                        anchorTimeMs = current.anchorTimeMs + 1L,
                        epoch = current.epoch - 1L,
                        members = current.members - forger.id,
                        audioOutputIds = current.audioOutputIds - forger.id,
                    )
                graph.deliver(
                    PlaybackPacket(
                        coordinator.id,
                        target.id,
                        stateMessage(stale, coordinator.id, DcSyncMessageType.LEAVE, forger.id),
                    ),
                )
                settle()

                assertEquals(setOf("a", "b", "c"), coordinator.core.state.value.members)
                assertEquals(setOf("a", "b", "c"), target.core.state.value.members)
                assertTrue(graph.isLinked(coordinator.id, target.id))
                assertTrue(graph.isLinked(coordinator.id, forger.id))
                assertTrue(graph.isLinked(target.id, forger.id))
                assertTrue(graph.disconnectAttempts.isEmpty())
            }
        }

    @Test
    fun unsolicitedAndStaleJoinMessagesCannotChangeMembership() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val follower = graph.node("b", playback(emptyList()))
                val outsider = graph.node("c", playback(emptyList()))
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                graph.link(coordinator.id, outsider.id)
                settle()
                val current = graph.latestSnapshot(coordinator.id, follower.id).message.snapshot!!

                graph.deliver(
                    PlaybackPacket(
                        outsider.id,
                        coordinator.id,
                        DcSyncMessage(
                            type = DcSyncMessageType.JOIN,
                            sessionId = current.sessionId,
                            coordinatorId = coordinator.id,
                            peerId = outsider.id,
                            epoch = current.epoch,
                            members = current.members + outsider.id,
                            queueStateId = current.queueStateId,
                        ),
                    ),
                )
                graph.deliver(
                    PlaybackPacket(
                        follower.id,
                        coordinator.id,
                        DcSyncMessage(
                            type = DcSyncMessageType.JOIN,
                            sessionId = current.sessionId,
                            coordinatorId = coordinator.id,
                            peerId = outsider.id,
                            epoch = current.epoch - 1L,
                            members = current.members,
                            queueStateId = current.queueStateId,
                        ),
                    ),
                )
                settle()

                assertEquals(setOf(coordinator.id, follower.id), coordinator.core.state.value.members)
                assertFalse(outsider.core.isActive)
            }
        }

    @Test
    fun twoByTwoGroupMergeWaitsForEveryCrossComponentLink() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback(listOf(song("left"))).copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                val third = graph.node("c", playback(listOf(song("right"))).copy(playing = true))
                val fourth = graph.node("d", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                graph.link(third.id, fourth.id, initiator = third.id)
                eventually {
                    second.core.isFollowing && fourth.core.isFollowing &&
                        first.core.state.value.members == setOf("a", "b") && third.core.state.value.members == setOf("c", "d")
                }
                graph.autoConnect = false
                graph.link(first.id, third.id, initiator = first.id)
                eventually { graph.connectionAttempts.any { setOf(it.first, it.second) == setOf("b", "d") } }
                graph.link(first.id, fourth.id)
                graph.link(second.id, third.id)
                settle()

                assertFalse(graph.isLinked(second.id, fourth.id))
                assertEquals(setOf("a", "b"), first.core.state.value.members)
                assertEquals(setOf("c", "d"), third.core.state.value.members)

                graph.link(second.id, fourth.id)
                eventually {
                    graph.nodes.values.all {
                        it.core.state.value.members == setOf("a", "b", "c", "d") &&
                            it.port.value.queue.displayedItems
                                .singleOrNull()
                                ?.id == "left"
                    }
                }
            }
        }

    @Test
    fun mergeTimeoutKeepsBothComponentsUnchangedAndAllowsAFreshExplicitRetry() =
        runBlocking {
            PlaybackGraph(this, pairingTimeoutMs = 250L).use { graph ->
                val first = graph.node("a", playback(listOf(song("left"))))
                val second = graph.node("b", playback(emptyList()))
                val third = graph.node("c", playback(listOf(song("right"))))
                val fourth = graph.node("d", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                graph.link(third.id, fourth.id, initiator = third.id)
                eventually { second.core.isFollowing && fourth.core.isFollowing }
                val leftSession = first.core.state.value.sessionId
                val rightSession = third.core.state.value.sessionId
                val leftPlayback = first.port.value
                val rightPlayback = third.port.value
                graph.autoConnect = false

                graph.link(first.id, third.id, initiator = first.id)
                eventually {
                    first.core.state.value.reconnectingMembers
                        .isNotEmpty() ||
                        third.core.state.value.reconnectingMembers
                            .isNotEmpty()
                }
                eventually {
                    first.core.state.value.error == DcSyncError.UNAVAILABLE &&
                        third.core.state.value.error == DcSyncError.UNAVAILABLE
                }

                assertEquals(leftSession, first.core.state.value.sessionId)
                assertEquals(rightSession, third.core.state.value.sessionId)
                assertEquals(setOf("a", "b"), first.core.state.value.members)
                assertEquals(setOf("c", "d"), third.core.state.value.members)
                assertEquals(leftPlayback, first.port.value)
                assertEquals(rightPlayback, third.port.value)
                assertTrue(
                    first.core.state.value.reconnectingMembers
                        .isEmpty(),
                )
                assertTrue(
                    third.core.state.value.reconnectingMembers
                        .isEmpty(),
                )

                graph.autoConnect = true
                graph.link(first.id, third.id, initiator = first.id)
                eventually {
                    graph.nodes.values.all {
                        it.core.state.value.members == setOf("a", "b", "c", "d") &&
                            it.port.value.queue.displayedItems
                                .singleOrNull()
                                ?.id == "left"
                    }
                }
            }
        }

    @Test
    fun splitConflictSurvivesPlaybackAndOutputChanges() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                val third = graph.node("c", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                eventually { second.core.isFollowing }
                graph.link(third.id, second.id, initiator = third.id)
                eventually { first.core.state.value.members == setOf("a", "b", "c") }
                graph.autoConnect = false
                graph.hold = { it.from == first.id && it.to == third.id && it.message.type == DcSyncMessageType.STATE }
                graph.drop(first.id, second.id, intentional = false)
                graph.drop(first.id, third.id, intentional = false)
                eventually {
                    first.core.state.value.members == setOf(first.id) &&
                        second.core.state.value.members == setOf(second.id, third.id)
                }
                first.core.intercept(
                    DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(song("left-change")), index = 0),
                )
                second.core.intercept(
                    DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(song("right-change")), index = 0),
                )
                eventually {
                    first.port.value.queue.displayedItems
                        .singleOrNull()
                        ?.id == "left-change" &&
                        second.port.value.queue.displayedItems
                            .singleOrNull()
                            ?.id == "right-change"
                }
                graph.hold = null
                graph.link(first.id, second.id)
                graph.link(first.id, third.id)
                eventually { graph.nodes.values.all { it.core.state.value.error == DcSyncError.SPLIT_CONFLICT } }

                first.core.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE))
                assertTrue(second.core.setAudioOutput(third.id, true))
                eventually { !first.port.value.playing && third.id in second.core.state.value.audioOutputIds }

                assertTrue(graph.nodes.values.all { it.core.state.value.error == DcSyncError.SPLIT_CONFLICT })
            }
        }

    @Test
    fun coordinatorChangeDropsThePreviousClockMappingBeforeApplyingItsAnchor() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val first = graph.node("a", playback().copy(playing = true, positionMs = 10_000L), clockOffsetMs = 900_000L)
                val successor = graph.node("b", playback(emptyList()))
                val follower = graph.node("c", playback(emptyList()), clockOffsetMs = 500_000L)
                graph.link(first.id, successor.id, initiator = first.id)
                eventually { successor.core.isFollowing }
                graph.link(follower.id, successor.id, initiator = follower.id)
                eventually {
                    follower.core.isFollowing && follower.core.state.value.coordinatorId == first.id &&
                        graph.packets.any {
                            it.from == first.id && it.to == follower.id && it.message.type == DcSyncMessageType.PONG
                        }
                }
                settle()
                graph.autoConnect = false
                graph.hold = {
                    (it.from == first.id && it.to == follower.id && it.message.type == DcSyncMessageType.STATE) ||
                        (it.from == successor.id && it.to == follower.id && it.message.type == DcSyncMessageType.PONG)
                }

                graph.drop(first.id, successor.id, intentional = false)
                graph.drop(first.id, follower.id, intentional = false)
                eventually {
                    follower.core.state.value.coordinatorId == successor.id &&
                        follower.core.state.value.members == setOf(successor.id, follower.id) &&
                        follower.port.committed
                            .lastOrNull()
                            ?.epoch == follower.core.state.value.epoch
                }
                eventually {
                    val epoch = successor.core.state.value.epoch
                    follower.port.committed
                        .lastOrNull { it.epoch == epoch }
                        ?.anchorTimeMs ==
                        successor.port.committed
                            .lastOrNull { it.epoch == epoch }
                            ?.anchorTimeMs
                }

                assertEquals(10_000L, follower.port.value.positionMs)
                assertTrue(follower.port.value.playing)
            }
        }

    @Test
    fun automaticReconnectAttemptsStopAtTheConfiguredDeadline() =
        runBlocking {
            PlaybackGraph(this, reconnectWindowMs = 25L, reconnectIntervalMs = 5L).use { graph ->
                val first = graph.node("a", playback().copy(playing = true))
                val second = graph.node("b", playback(emptyList()))
                graph.link(first.id, second.id, initiator = first.id)
                eventually { second.core.isFollowing }
                graph.autoConnect = false
                graph.drop(first.id, second.id, intentional = false)
                eventually {
                    second.id in first.core.state.value.reconnectingMembers &&
                        first.id in second.core.state.value.reconnectingMembers
                }
                graph.nowMs += 30L
                eventually {
                    first.core.state.value.reconnectingMembers
                        .isEmpty() &&
                        second.core.state.value.reconnectingMembers
                            .isEmpty()
                }
                val attempts = graph.connectionAttempts.size
                delay(20L.milliseconds)
                assertEquals(attempts, graph.connectionAttempts.size)
            }
        }

    @Test
    fun repeatedFailedMeshReconnectDoesNotExtendTheConfiguredDeadline() =
        runBlocking {
            PlaybackGraph(this, reconnectWindowMs = 25L, reconnectIntervalMs = 5L).use { graph ->
                val coordinator = graph.node("a", playback().copy(playing = true))
                val firstFollower = graph.node("b", playback(emptyList()))
                val secondFollower = graph.node("c", playback(emptyList()))
                graph.link(coordinator.id, firstFollower.id, initiator = coordinator.id)
                eventually { firstFollower.core.isFollowing }
                graph.link(secondFollower.id, firstFollower.id, initiator = secondFollower.id)
                eventually { coordinator.core.state.value.members == setOf("a", "b", "c") }
                graph.autoConnect = false
                graph.drop(firstFollower.id, secondFollower.id, intentional = false)
                eventually {
                    secondFollower.id in firstFollower.core.state.value.reconnectingMembers &&
                        firstFollower.id in secondFollower.core.state.value.reconnectingMembers
                }

                graph.nowMs += 20L
                firstFollower.core.onPeerDisconnected(secondFollower.id, intentional = false)
                secondFollower.core.onPeerDisconnected(firstFollower.id, intentional = false)
                graph.nowMs += 10L

                eventually {
                    secondFollower.id !in firstFollower.core.state.value.reconnectingMembers &&
                        firstFollower.id !in secondFollower.core.state.value.reconnectingMembers
                }
            }
        }

    @Test
    fun handoffSnapshotRejectsServerUrlOutsideSharedPolicy() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                val packet = graph.latestSnapshot(coordinator.id, follower.id)
                val current = packet.message.snapshot!!
                val bundle = roomBundle(sessionAgeMs = 0L, roleHint = DcRoomRole.HOST).copy(serverUrl = "ws://127.0.0.1/ws")
                val invalid =
                    current.copy(
                        revision = current.revision + 1L,
                        anchorTimeMs = current.anchorTimeMs + 1L,
                        roomCode = bundle.roomCode,
                        roomResumeBundle = bundle,
                        roomConnectionState = DcRoomConnectionState.RECONNECTING,
                    )

                graph.deliver(packet.copy(message = stateMessage(invalid, coordinator.id)))

                eventually { follower.core.state.value.error == DcSyncError.INVALID_MESSAGE }
                assertEquals(null, follower.core.state.value.roomCode)
            }
        }

    @Test
    fun handoffBundleAgeDoesNotChurnSnapshotsAndNoneRoleHintIsAccepted() =
        runBlocking {
            PlaybackGraph(this).use { graph ->
                val coordinator = graph.node("a", playback())
                val follower = graph.node("b", playback(emptyList()))
                val room = PlaybackRoom(DcRoomRole.NONE)
                room.resumeBundle = roomBundle(sessionAgeMs = 1_000L, roleHint = DcRoomRole.NONE)
                coordinator.core.bindRoom(room)
                graph.link(coordinator.id, follower.id, initiator = coordinator.id)
                eventually { follower.core.isFollowing }
                val snapshots = graph.packets.count { it.from == coordinator.id && it.message.type == DcSyncMessageType.STATE }

                room.resumeBundle = room.resumeBundle?.copy(sessionAgeMs = 2_000L)
                coordinator.core.bindRoom(room)
                settle()

                assertEquals(snapshots, graph.packets.count { it.from == coordinator.id && it.message.type == DcSyncMessageType.STATE })
            }
        }
}

private class PlaybackGraph(
    private val scope: CoroutineScope,
    private val reconnectWindowMs: Long = 60_000L,
    private val reconnectIntervalMs: Long = 5_000L,
    private val pairingTimeoutMs: Long = DEVICE_CONNECT_PAIRING_TIMEOUT_MILLIS,
) : AutoCloseable {
    val nodes = linkedMapOf<String, PlaybackNode>()
    val packets = mutableListOf<PlaybackPacket>()
    val held = mutableListOf<PlaybackPacket>()
    val connectionAttempts = mutableListOf<Pair<String, String>>()
    val disconnectAttempts = mutableListOf<Pair<String, String>>()
    var hold: ((PlaybackPacket) -> Boolean)? = null
    var autoConnect = true
    var nowMs = 100_000L
    private val links = mutableSetOf<Set<String>>()

    fun node(
        id: String,
        initial: DcLocalPlaybackState,
        clockOffsetMs: Long = 0L,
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
                disconnect = { target -> disconnectAttempts += id to target },
                reconnectWindowMs = reconnectWindowMs,
                reconnectIntervalMs = reconnectIntervalMs,
                pairingTimeoutMs = pairingTimeoutMs,
                monotonicClockMs = { nowMs + clockOffsetMs },
            )
        return PlaybackNode(id, core, port).also {
            nodes[id] = it
            port.onApplied = { it -> core.localStateChanged(trackChanged = it) }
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

    override fun close() {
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

private fun stateMessage(
    snapshot: DcPlaybackSnapshot,
    coordinatorId: String,
    type: DcSyncMessageType = DcSyncMessageType.STATE,
    peerId: String? = null,
): DcSyncMessage =
    DcSyncMessage(
        type = type,
        sessionId = snapshot.sessionId,
        coordinatorId = coordinatorId,
        peerId = peerId,
        snapshot = snapshot,
        epoch = snapshot.epoch,
        members = snapshot.members,
        audioOutputIds = snapshot.audioOutputIds,
        queueStateId = snapshot.queueStateId,
    )

private class TestPlaybackPort(
    var value: DcLocalPlaybackState,
) : DeviceConnectPlaybackPort {
    val committed = mutableListOf<DcPlaybackSnapshot>()
    val seeks = mutableListOf<Long>()
    val speeds = mutableListOf<Float>()
    val gates = mutableListOf<PlaybackLoadGate>()
    var onApplied: (Boolean) -> Unit = {}
    var discardedLoads = 0
    var audioOutputEnabled = true
    val reportingEnabledCalls = mutableListOf<Boolean>()
    val events = mutableListOf<String>()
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
        events += "playing:$playing"
        value = value.copy(playing = playing)
    }

    override suspend fun seekTo(positionMs: Long) {
        seeks += positionMs
        value = value.copy(positionMs = positionMs)
    }

    override suspend fun setSpeed(speed: Float) {
        speeds += speed
        value = value.copy(speed = speed)
    }

    override suspend fun setAudioOutputEnabled(enabled: Boolean) {
        audioOutputEnabled = enabled
    }

    override fun setExternalReportingEnabled(
        enabled: Boolean,
        session: DcScrobbleSession?,
    ) {
        events += "reporting:$enabled"
        reportingEnabledCalls += enabled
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
    override val busy: Boolean
        get() = role != DcRoomRole.NONE || connectionState in setOf(DcRoomConnectionState.CONNECTING, DcRoomConnectionState.RECONNECTING)
    override var connectionState = DcRoomConnectionState.DISCONNECTED
    override val roomCode: String? get() = pendingRoomCode ?: resumeBundle?.roomCode
    override var settings = DcRoomSettings()
    var allowed = true
    var refuseFollowing = false
    var resumeBundle: DcRoomResumeBundle? = null
    var pendingRoomCode: String? = null
    val suggestions = mutableListOf<SongItem>()
    val published = mutableListOf<Pair<Boolean, Long?>>()
    val createdRooms = mutableListOf<Pair<String, String>>()
    val joinedRooms = mutableListOf<Triple<String, String, String>>()
    var leaveCount = 0
    var detachCount = 0

    override fun setParticipationAllowed(allowed: Boolean): Boolean {
        if (!allowed && (busy || refuseFollowing)) return false
        this.allowed = allowed
        return true
    }

    override fun createRoom(
        username: String,
        serverUrl: String,
    ): Boolean {
        createdRooms += username to serverUrl
        connectionState = DcRoomConnectionState.CONNECTING
        return true
    }

    override fun joinRoom(
        roomCode: String,
        username: String,
        serverUrl: String,
    ): Boolean {
        joinedRooms += Triple(roomCode, username, serverUrl)
        pendingRoomCode = roomCode
        connectionState = DcRoomConnectionState.CONNECTING
        return true
    }

    override suspend fun leaveRoom(): Boolean {
        leaveCount++
        role = DcRoomRole.NONE
        connectionState = DcRoomConnectionState.DISCONNECTED
        resumeBundle = null
        pendingRoomCode = null
        return true
    }

    override suspend fun detachForHandoff(): Boolean {
        if (resumeBundle == null) return false
        detachCount++
        role = DcRoomRole.NONE
        connectionState = DcRoomConnectionState.DISCONNECTED
        resumeBundle = null
        pendingRoomCode = null
        return true
    }

    override fun applySettings(settings: DcRoomSettings): Boolean {
        this.settings = settings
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

    override fun exportResumeBundle(): DcRoomResumeBundle? = resumeBundle
}

private fun roomBundle(
    sessionAgeMs: Long,
    roleHint: DcRoomRole,
): DcRoomResumeBundle =
    DcRoomResumeBundle(
        sessionToken = "token",
        roomCode = "room",
        username = "name",
        serverUrl = "wss://example.test",
        sessionAgeMs = sessionAgeMs,
        roleHint = roleHint,
    )

private fun song(id: String): SongItem = SongItem(id, "Title $id", null, emptyList(), null, duration = 300)

private fun playback(items: List<SongItem> = listOf(song("one"), song("two"), song("three"))): DcLocalPlaybackState =
    DcLocalPlaybackState(
        queue = MusicQueueSnapshot(items, items, if (items.isEmpty()) -1 else 0, originalIndices = items.indices.toList()),
        durationMs = if (items.isEmpty()) 0L else 300_000L,
        ready = true,
    )

private suspend fun eventually(predicate: () -> Boolean) {
    withTimeout(CORE_TEST_TIMEOUT_MS.milliseconds) { while (!predicate()) delay(1L.milliseconds) }
}

private suspend fun settle() {
    repeat(12) { yield() }
}

private const val CORE_TEST_TIMEOUT_MS = 10_000L
