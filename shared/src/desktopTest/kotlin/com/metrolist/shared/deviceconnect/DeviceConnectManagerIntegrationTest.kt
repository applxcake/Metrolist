/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import com.russhwolf.settings.Settings as KmpSettings

class DeviceConnectManagerIntegrationTest {
    @Test
    fun failedIntroductionAuthorizationAllowsAnotherPlaybackGroup() =
        runBlocking {
            for (failure in listOf("rejected", "cancelled", "closed")) {
                val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
                val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
                val otherInfo = DeviceInfoPayload("other-device", "Other", "Test")
                val other = manager(Settings(MapSettings()), ::anonymousIdentity, otherInfo)
                val song = SongItem("local-choice", "Local choice", null, emptyList(), null, duration = 300)
                val initial = DcLocalPlaybackState(queue = MusicQueueSnapshot(listOf(song), listOf(song), 0), ready = true)
                val otherPort = MemoryPlaybackPort(DcLocalPlaybackState())
                try {
                    left.playbackSync.attach(MemoryPlaybackPort(initial))
                    other.playbackSync.attach(otherPort)
                    val link = connect(left, right)
                    left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                    val request = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                    val advertisedSnapshot =
                        DcPlaybackSnapshot(
                            sessionId = "existing-group",
                            revision = 1L,
                            queueRevision = 1L,
                            trackRevision = 1L,
                            playback = initial,
                            anchorTimeMs = 1L,
                            epoch = 1L,
                            members = setOf(RIGHT_ID),
                            audioOutputIds = setOf(RIGHT_ID),
                            queueStateId = "existing-queue",
                        )
                    // The direct coordinator socket is still awaiting normal authorization.
                    left.playbackSync.onPeerConnected("introducer")
                    left.playbackSync.onConnectRequested("introducer")
                    left.playbackSync.onMessage(
                        "introducer",
                        DcSyncMessage(
                            DcSyncMessageType.HELLO,
                            sessionId = "existing-group",
                            coordinatorId = RIGHT_ID,
                            snapshot = advertisedSnapshot,
                            candidate = initial,
                            candidatePlaying = initial.playing,
                            members = setOf(RIGHT_ID),
                            audioOutputIds = setOf(RIGHT_ID),
                            queueStateId = "existing-queue",
                            epoch = 1L,
                        ),
                    )
                    left.playbackSync.reportError(DcSyncError.STALE_QUEUE)
                    withTimeout(TEST_TIMEOUT_MS.milliseconds) { left.playbackSync.state.first { it.error == DcSyncError.STALE_QUEUE } }

                    when (failure) {
                        "rejected" -> right.rejectPairing(request.requestId)
                        "cancelled" -> left.disconnect(RIGHT_ID)
                        else -> link.right.close()
                    }
                    link.awaitClosed()
                    left.awaitState { it.pairingRequests.isEmpty() }
                    withTimeout(TEST_TIMEOUT_MS.milliseconds) { left.playbackSync.state.first { it.error == null } }
                    assertFalse(left.playbackSync.isActive)
                    assertTrue(
                        left.state.value.pairedDevices
                            .isEmpty(),
                    )

                    val nextLink = MemoryLink()
                    left.attachChannelForTest(nextLink.left, isIncoming = false, expectedPeerId = otherInfo.deviceId)
                    other.attachChannelForTest(nextLink.right, isIncoming = true)
                    left.approvePairing(left.awaitPairingRequest(otherInfo.deviceId, requiresApproval = true).requestId)
                    other.approvePairing(other.awaitPairingRequest(LEFT_ID, requiresApproval = true).requestId)
                    left.awaitConnectedAndPaired(otherInfo.deviceId)
                    other.awaitConnectedAndPaired(LEFT_ID)
                    left.connectToDiscovered(otherInfo.deviceId)
                    withTimeout(TEST_TIMEOUT_MS.milliseconds) { otherPort.state.first { it.queue == initial.queue } }
                    assertEquals(LEFT_ID, other.playbackSync.state.value.coordinatorId)
                    assertEquals(left.playbackSync.state.value.sessionId, other.playbackSync.state.value.sessionId)
                } finally {
                    release(left, right, other)
                }
            }
        }

    @Test
    fun pairedManagersSynchronizeLargeQueueAndRouteFollowerCommands() =
        runBlocking {
            val songs =
                List(
                    180,
                ) { index -> SongItem("song-$index", "Song $index ${"title".repeat(100)}", null, emptyList(), null, duration = 300) }
            val initial =
                DcLocalPlaybackState(
                    queue =
                        MusicQueueSnapshot(
                            songs.reversed(),
                            songs,
                            12,
                            isShuffled = true,
                            originalIndices = songs.indices.reversed().toList(),
                        ),
                    title = "Shared queue",
                    repeatMode = DcRepeatMode.ALL,
                    positionMs = 1_234,
                    durationMs = 300_000,
                    speed = 1.25f,
                    ready = true,
                )
            val leftPort = MemoryPlaybackPort(initial)
            val rightPort = MemoryPlaybackPort(DcLocalPlaybackState())
            val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            try {
                left.playbackSync.attach(leftPort)
                right.playbackSync.attach(rightPort)
                val link = connect(left, right)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)

                // A click on an already paired socket still starts the requested playback group.
                left.connectToDiscovered(RIGHT_ID)
                val received = withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.queue == initial.queue } }
                assertEquals(initial, received)
                assertEquals(LEFT_ID, left.playbackSync.state.value.coordinatorId)
                assertEquals(left.playbackSync.state.value.sessionId, right.playbackSync.state.value.sessionId)
                assertTrue(link.sentFrames.count { it.type == DcMessageTypes.PLAYBACK } > 4)

                assertTrue(right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = 9_876)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    leftPort.state.first { it.positionMs == 9_876L }
                    rightPort.state.first { it.positionMs == 9_876L }
                }
                assertEquals(initial.queue, rightPort.state.value.queue)

                left.disconnect(RIGHT_ID)
                link.awaitClosed()
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    left.playbackSync.state.first { it.reconnectingMembers.isEmpty() }
                    right.playbackSync.state.first { it.sessionId == null && it.reconnectingMembers.isEmpty() }
                }
                val rediscoveredPeer =
                    left
                        .awaitState { state ->
                            state.peers.any {
                                it.id == RIGHT_ID &&
                                    it.state == DeviceConnectManager.PeerState.DISCOVERED &&
                                    hasAvailableDeviceConnectEndpoint(it)
                            }
                        }.peers
                        .single { it.id == RIGHT_ID }
                assertTrue(right.playbackSync.canControl)
                assertFalse(rightPort.state.value.playing)
                assertTrue(
                    left.playbackSync.state.value.reconnectingMembers
                        .isEmpty(),
                )
                assertTrue(
                    right.playbackSync.state.value.reconnectingMembers
                        .isEmpty(),
                )
                assertEquals(DeviceConnectManager.PeerState.DISCOVERED, rediscoveredPeer.state)
                assertTrue(
                    left.state.value.pairedDevices
                        .any { it.deviceId == RIGHT_ID },
                )
                assertTrue(
                    right.state.value.pairedDevices
                        .any { it.deviceId == LEFT_ID },
                )
            } finally {
                release(left, right)
            }
        }

    @Test
    fun cancelledSocketSendKeepsPlaybackAndSavedPairAutomaticallyRejoins() =
        runBlocking<Unit> {
            val song = SongItem("song", "Song", null, emptyList(), null, duration = 300)
            val initial =
                DcLocalPlaybackState(
                    queue = MusicQueueSnapshot(listOf(song), listOf(song), 0),
                    playing = true,
                    durationMs = 300_000L,
                    ready = true,
                )
            val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            val leftPort = MemoryPlaybackPort(initial)
            val rightPort = MemoryPlaybackPort(DcLocalPlaybackState())
            val link = MemoryLink()
            val rightChannel = PlaybackSendChannel(link.right)
            try {
                left.playbackSync.attach(leftPort)
                right.playbackSync.attach(rightPort)
                left.attachChannelForTest(link.left, isIncoming = false, expectedPeerId = RIGHT_ID)
                right.attachChannelForTest(rightChannel, isIncoming = true)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                left.connectToDiscovered(RIGHT_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.playing } }

                val cancelledOutput = Channel<String>(Channel.RENDEZVOUS)
                cancelledOutput.cancel(CancellationException("remote socket closed"))
                rightChannel.beforePlaybackSend = {
                    if (currentCoroutineContext()[CoroutineName]?.name == "cancelled-socket-send") cancelledOutput.send("frame")
                }
                assertFalse(
                    withContext(CoroutineName("cancelled-socket-send")) {
                        right.sendPlayback(LEFT_ID, DcSyncMessage(DcSyncMessageType.ERROR, error = DcSyncError.UNAVAILABLE))
                    },
                )
                assertTrue(currentCoroutineContext().isActive)
                link.awaitClosed()
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    right.playbackSync.state.first {
                        it.sessionId != null && it.coordinatorId == RIGHT_ID && it.members == setOf(RIGHT_ID)
                    }
                }
                left.awaitState { !it.isConnectedTo(RIGHT_ID) }
                assertTrue(rightPort.state.value.playing)
                assertTrue(right.playbackSync.canControl)
                assertTrue(
                    right.state.value.pairedDevices
                        .any { it.deviceId == LEFT_ID },
                )
                assertTrue(right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { !it.playing } }
                assertTrue(right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.playing } }

                // Reuse both manager instances and their saved grant after the failed socket.
                connect(left, right)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                assertTrue(
                    right.state.value.pairingRequests
                        .isEmpty(),
                )
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    right.playbackSync.state.first { it.members == setOf(LEFT_ID, RIGHT_ID) }
                }
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.queue == initial.queue } }
                assertTrue(right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    leftPort.state.first { !it.playing }
                    rightPort.state.first { !it.playing }
                }
            } finally {
                release(left, right)
            }
        }

    @Test
    fun playbackSendStillPropagatesCancellationOfItsOwnCaller() =
        runBlocking {
            val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            val link = MemoryLink()
            val rightChannel = PlaybackSendChannel(link.right)
            val started = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            val returned = CompletableDeferred<Boolean>()
            try {
                left.attachChannelForTest(link.left, isIncoming = false, expectedPeerId = RIGHT_ID)
                right.attachChannelForTest(rightChannel, isIncoming = true)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                val message = DcSyncMessage(DcSyncMessageType.ERROR, error = DcSyncError.UNAVAILABLE)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    while (!right.sendPlayback(LEFT_ID, message)) {
                        delay(
                            1L.milliseconds,
                        )
                    }
                }
                rightChannel.beforePlaybackSend = {
                    if (currentCoroutineContext()[CoroutineName]?.name == "cancelled-playback-caller") {
                        started.complete(Unit)
                        gate.await()
                    }
                }
                val sending =
                    launch(CoroutineName("cancelled-playback-caller")) {
                        returned.complete(right.sendPlayback(LEFT_ID, message))
                    }
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { started.await() }
                sending.cancelAndJoin()
                assertTrue(sending.isCancelled)
                assertFalse(returned.isCompleted)
                assertTrue(currentCoroutineContext().isActive)
                link.awaitClosed()
            } finally {
                gate.complete(Unit)
                release(left, right)
            }
        }

    @Test
    fun coordinatorSocketLossKeepsPlaybackAndOneSidedQueueChangeWinsAutomaticRejoin() =
        runBlocking {
            val song = SongItem("song", "Song", null, emptyList(), null, duration = 300)
            val initial =
                DcLocalPlaybackState(
                    queue = MusicQueueSnapshot(listOf(song), listOf(song), 0),
                    playing = true,
                    durationMs = 300_000,
                    ready = true,
                )
            val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            val leftPort = MemoryPlaybackPort(initial)
            val rightPort = MemoryPlaybackPort(DcLocalPlaybackState())
            try {
                left.playbackSync.attach(leftPort)
                right.playbackSync.attach(rightPort)
                val link = connect(left, right)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                left.connectToDiscovered(RIGHT_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.playing } }

                link.left.close()
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    right.playbackSync.state.first {
                        it.sessionId != null && it.coordinatorId == RIGHT_ID && it.members == setOf(RIGHT_ID)
                    }
                }
                left.awaitState { !it.isConnectedTo(RIGHT_ID) }
                assertTrue(rightPort.state.value.playing)
                assertTrue(right.playbackSync.canControl)
                assertTrue(
                    right.state.value.pairedDevices
                        .any { it.deviceId == LEFT_ID },
                )
                val localSong = song.copy(id = "local-choice")
                val localQueue = MusicQueueSnapshot(listOf(localSong), listOf(localSong), 0, originalIndices = listOf(0))
                assertTrue(
                    right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(localSong), index = 0)),
                )
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.queue == localQueue } }
                assertTrue(right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { !it.playing } }
                assertTrue(right.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPort.state.first { it.playing } }

                // The paired transport automatically reconciles from the recorded common queue state.
                connect(left, right)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    right.playbackSync.state.first { it.members == setOf(LEFT_ID, RIGHT_ID) }
                    leftPort.state.first { it.queue == localQueue }
                }
                assertTrue(right.playbackSync.isActive)
                assertTrue(right.playbackSync.canControl)
                assertEquals(localQueue, rightPort.state.value.queue)
                assertEquals(localQueue, leftPort.state.value.queue)
                assertTrue(rightPort.state.value.playing)
            } finally {
                release(left, right)
            }
        }

    @Test
    fun playbackIsGatedUntilPairingAndUsesBoundedEncryptedBatchesWithoutFrameLogs() =
        runBlocking {
            var leftInfo = LEFT_INFO
            val left =
                DeviceConnectManager(
                    settings = Settings(MapSettings()),
                    identityProvider = ::anonymousIdentity,
                    localInfoProvider = { leftInfo },
                )
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            val link = MemoryLink()
            try {
                connect(left, right, link)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                val message = DcSyncMessage(DcSyncMessageType.ERROR, error = DcSyncError.INVALID_MESSAGE)
                assertFalse(left.sendPlayback(RIGHT_ID, message))
                assertFalse(right.sendPlayback(LEFT_ID, message))
                assertTrue(link.sentFrames.none { it.type == DcMessageTypes.PLAYBACK })

                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    while (!left.sendPlayback(RIGHT_ID, message)) delay(10.milliseconds)
                }
                val largeMessage = message.copy(peerId = "x".repeat(100_000))
                val firstSend = async { left.sendPlayback(RIGHT_ID, largeMessage) }
                val secondSend = async { left.sendPlayback(RIGHT_ID, largeMessage) }
                assertTrue(firstSend.await())
                assertTrue(secondSend.await())
                // Device info follows the batches on the same ordered transport.
                leftInfo = LEFT_INFO.copy(deviceName = "After playback batches")
                left.updateDeviceName(leftInfo.deviceName)
                right.awaitState { state ->
                    state.peers.any { it.id == LEFT_ID && it.name == leftInfo.deviceName }
                }
                assertTrue(link.sentFrames.count { it.type == DcMessageTypes.PLAYBACK } >= 11)
                for (manager in listOf(left, right)) {
                    assertFalse(
                        manager.state.value.log
                            .any { it.message.contains("playback (enc") },
                    )
                }
                assertTrue(right.isConnectedTo(LEFT_ID))
                assertTrue(link.sentFrames.filter { it.type == DcMessageTypes.PLAYBACK }.all { it.encrypted && it.seq > 0L })
                assertTrue(link.sentFrameSizes.all { it <= DEVICE_CONNECT_MAX_FRAME_BYTES })
                assertFalse(
                    right.state.value.log
                        .any { it.message.contains("invalid playback assembly") },
                )

                left.disconnect(RIGHT_ID)
                link.awaitClosed()
                assertFalse(left.sendPlayback(RIGHT_ID, message))
            } finally {
                release(left, right)
            }
        }

    @Test
    fun versionOnePeerStaysPairedButNeverReceivesVersionTwoPlaybackFrames() =
        runBlocking {
            val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
            val right =
                DeviceConnectManager(
                    settings = Settings(MapSettings()),
                    identityProvider = ::anonymousIdentity,
                    localInfoProvider = { RIGHT_INFO },
                    advertisedPlaybackVersion = 1,
                )
            try {
                val link = connect(left, right)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                left.awaitState { it.log.any { entry -> entry.message.contains("← device_info") } }
                right.awaitState { it.log.any { entry -> entry.message.contains("← device_info") } }
                assertFalse(left.sendPlayback(RIGHT_ID, DcSyncMessage(DcSyncMessageType.HELLO)))
                assertFalse(right.sendPlayback(LEFT_ID, DcSyncMessage(DcSyncMessageType.HELLO)))
                assertTrue(link.sentFrames.none { it.type == DcMessageTypes.PLAYBACK })
                assertTrue(left.isConnectedTo(RIGHT_ID))
                assertTrue(right.isConnectedTo(LEFT_ID))
            } finally {
                release(left, right)
            }
        }

    @Test
    fun playbackSendRechecksCurrentAccountIdentity() =
        runBlocking {
            var leftIdentity = anonymousIdentity()
            val left = manager(Settings(MapSettings()), { leftIdentity }, LEFT_INFO)
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            try {
                val link = connect(left, right)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                left.approvePairing(leftRequest.requestId)
                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                val message = DcSyncMessage(DcSyncMessageType.ERROR, error = DcSyncError.INVALID_MESSAGE)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    while (!left.sendPlayback(RIGHT_ID, message)) delay(10.milliseconds)
                }
                leftIdentity = signedIdentity("changed-account")
                assertFalse(left.sendPlayback(RIGHT_ID, message))
                link.awaitClosed()
            } finally {
                release(left, right)
            }
        }

    @Test
    fun helloBeforeCommitmentIsRejected() =
        runBlocking {
            val settings = Settings(MapSettings())
            val manager = manager(settings, ::anonymousIdentity, RIGHT_INFO)
            val channel = ProbeChannel()
            try {
                manager.attachChannelForTest(channel, isIncoming = true)
                assertEquals(DcMessageTypes.HELLO_COMMIT, channel.nextOutgoing().type)

                val key = DeviceCrypto.generateEcKeyPair()
                channel.inject(
                    DcWire(
                        type = DcMessageTypes.HELLO,
                        payload =
                            DcJson.encodeToString(
                                HelloPayload(
                                    version = DEVICE_CONNECT_PROTOCOL_VERSION,
                                    role = DeviceConnectRole.INITIATOR.wireName,
                                    deviceId = LEFT_ID,
                                    nonce = ByteArray(DEVICE_CONNECT_HELLO_NONCE_BYTES).toBase64(),
                                    publicKey = key.publicKeyUncompressed.toBase64(),
                                ),
                            ),
                        version = DEVICE_CONNECT_PROTOCOL_VERSION,
                    ),
                )

                channel.awaitClosed()
                assertTrue(
                    manager.state.value.pairingRequests
                        .isEmpty(),
                )
                assertTrue(DevicePairStore(settings).pairsFor(anonymousIdentity()).isEmpty())
            } finally {
                release(manager)
            }
        }

    @Test
    fun tamperedHelloRevealIsRejected() =
        runBlocking {
            val settings = Settings(MapSettings())
            val manager = manager(settings, ::anonymousIdentity, RIGHT_INFO)
            val channel = ProbeChannel()
            try {
                manager.attachChannelForTest(channel, isIncoming = true)
                assertEquals(DcMessageTypes.HELLO_COMMIT, channel.nextOutgoing().type)

                val key = DeviceCrypto.generateEcKeyPair()
                val material =
                    DeviceConnectHelloMaterial(
                        role = DeviceConnectRole.INITIATOR,
                        deviceId = LEFT_ID,
                        nonce = ByteArray(DEVICE_CONNECT_HELLO_NONCE_BYTES) { 1 },
                        publicKey = key.publicKeyUncompressed,
                    )
                channel.inject(
                    DcWire(
                        type = DcMessageTypes.HELLO_COMMIT,
                        payload =
                            DcJson.encodeToString(
                                HelloCommitPayload(
                                    version = DEVICE_CONNECT_PROTOCOL_VERSION,
                                    role = material.role.wireName,
                                    deviceId = material.deviceId,
                                    commitment = deviceConnectHelloCommitment(material).toBase64(),
                                ),
                            ),
                        version = DEVICE_CONNECT_PROTOCOL_VERSION,
                    ),
                )
                assertEquals(DcMessageTypes.HELLO, channel.nextOutgoing().type)

                channel.inject(
                    DcWire(
                        type = DcMessageTypes.HELLO,
                        payload =
                            DcJson.encodeToString(
                                HelloPayload(
                                    version = DEVICE_CONNECT_PROTOCOL_VERSION,
                                    role = material.role.wireName,
                                    deviceId = material.deviceId,
                                    nonce = ByteArray(DEVICE_CONNECT_HELLO_NONCE_BYTES) { 2 }.toBase64(),
                                    publicKey = material.publicKey.toBase64(),
                                ),
                            ),
                        version = DEVICE_CONNECT_PROTOCOL_VERSION,
                    ),
                )

                channel.awaitClosed()
                assertTrue(
                    manager.state.value.pairingRequests
                        .isEmpty(),
                )
                assertTrue(DevicePairStore(settings).pairsFor(anonymousIdentity()).isEmpty())
            } finally {
                release(manager)
            }
        }

    @Test
    fun reflectedHelloCommitmentIsRejected() =
        runBlocking {
            val manager = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            val channel = ProbeChannel()
            try {
                manager.attachChannelForTest(channel, isIncoming = true)
                val localCommit = channel.nextOutgoing()
                assertEquals(DcMessageTypes.HELLO_COMMIT, localCommit.type)

                channel.inject(localCommit)

                channel.awaitClosed()
                assertTrue(
                    manager.state.value.pairingRequests
                        .isEmpty(),
                )
            } finally {
                release(manager)
            }
        }

    @Test
    fun failedConnectionDropsOnlyTheAttemptedEndpoint() {
        val attempted =
            DeviceConnectManager.PeerDevice(
                id = RIGHT_ID,
                name = "Right",
                host = "192.0.2.1",
                port = 40_000,
                state = DeviceConnectManager.PeerState.CONNECTING,
                serviceName = "old-service",
            )
        assertEquals(
            null,
            peerAfterFailedDeviceConnectAttempt(
                attempted,
                attempted.host,
                attempted.port,
                attempted.serviceName,
            ),
        )

        val rediscovered = attempted.copy(serviceName = "new-service")
        assertEquals(
            rediscovered.copy(state = DeviceConnectManager.PeerState.DISCOVERED),
            peerAfterFailedDeviceConnectAttempt(
                rediscovered,
                attempted.host,
                attempted.port,
                attempted.serviceName,
            ),
        )

        val connected = attempted.copy(state = DeviceConnectManager.PeerState.CONNECTED)
        assertEquals(
            connected,
            peerAfterFailedDeviceConnectAttempt(
                connected,
                attempted.host,
                attempted.port,
                attempted.serviceName,
            ),
        )

        assertEquals(
            attempted.copy(state = DeviceConnectManager.PeerState.ERROR),
            peerAfterFailedDeviceConnectAttempt(
                attempted,
                attempted.host,
                attempted.port,
                attempted.serviceName,
                DeviceConnectManager.PeerState.ERROR,
            ),
        )
    }

    @Test
    fun delayedLossDoesNotRemoveARediscoveredOrConnectedEndpoint() {
        val old = DiscoveredDevice("old", RIGHT_ID, "", "192.0.2.1", 40_000)
        val discovered =
            DeviceConnectManager.PeerDevice(
                id = RIGHT_ID,
                name = "Right",
                host = old.host,
                port = old.port,
                state = DeviceConnectManager.PeerState.DISCOVERED,
                serviceName = old.serviceName,
            )

        assertEquals(null, peerAfterLostDeviceConnectEndpoint(discovered, old))
        assertEquals(
            discovered.copy(serviceName = "new"),
            peerAfterLostDeviceConnectEndpoint(discovered.copy(serviceName = "new"), old),
        )
        assertEquals(
            discovered.copy(port = 40_001),
            peerAfterLostDeviceConnectEndpoint(discovered.copy(port = 40_001), old),
        )
        val lostWhileConnected =
            peerAfterLostDeviceConnectEndpoint(
                discovered.copy(state = DeviceConnectManager.PeerState.CONNECTED),
                old,
            )
        assertEquals(
            discovered.copy(state = DeviceConnectManager.PeerState.CONNECTED, serviceName = ""),
            lostWhileConnected,
        )
        assertFalse(hasAvailableDeviceConnectEndpoint(requireNotNull(lostWhileConnected)))
        assertTrue(hasAvailableDeviceConnectEndpoint(discovered.copy(serviceName = "new")))

        assertEquals(
            null,
            peerAfterFailedDeviceConnectAttempt(
                discovered.copy(state = DeviceConnectManager.PeerState.CONNECTING, serviceName = ""),
                old.host,
                old.port,
                old.serviceName,
            ),
        )
    }

    @Test
    fun discoveryRestartDropsMissingPeerWithoutDisconnectingLivePeer() =
        runBlocking {
            val settings = Settings(MapSettings())
            val left =
                DeviceConnectManager(
                    settings = settings,
                    identityProvider = ::anonymousIdentity,
                    localInfoProvider = {
                        LEFT_INFO.copy(
                            deviceName = settings.deviceConnectDeviceName.ifBlank { LEFT_INFO.deviceName },
                        )
                    },
                )
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            val link = MemoryLink()
            try {
                left.enable(Unit)
                connect(left, right, link)
                left.approvePairing(left.awaitPairingRequest(RIGHT_ID, requiresApproval = true).requestId)
                right.approvePairing(right.awaitPairingRequest(LEFT_ID, requiresApproval = true).requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)

                val missing =
                    DiscoveredDevice(
                        serviceName = "missing-service",
                        deviceId = "missing-device",
                        deviceName = "Missing",
                        host = "192.168.2.1",
                        port = 40_000,
                    )
                left.reportDiscoveredDeviceForTest(missing)
                left.awaitState { state -> state.peers.any { it.id == missing.deviceId } }

                left.updateDeviceName("Renamed")

                val state =
                    left.awaitState { state ->
                        state.localDeviceName == "Renamed" &&
                            state.peers.none { it.id == missing.deviceId } &&
                            state.isConnectedTo(RIGHT_ID)
                    }
                val connected = state.peers.single { it.id == RIGHT_ID }
                assertEquals(DeviceConnectManager.PeerState.CONNECTED, connected.state)
                assertTrue(connected.serviceName.isBlank())
                assertTrue(right.isConnectedTo(LEFT_ID))
                assertFalse(link.isClosed)
            } finally {
                release(left, right)
            }
        }

    @Test
    fun discoveredLastUsedPairedDeviceAutoConnectsOncePerRuntime() =
        runBlocking {
            val settings = Settings(MapSettings())
            val identity = anonymousIdentity()
            val firstLeft = manager(settings, { identity }, LEFT_INFO)
            val firstRight = manager(Settings(MapSettings()), { identity }, RIGHT_INFO)
            try {
                connect(firstLeft, firstRight)
                firstLeft.approvePairing(firstLeft.awaitPairingRequest(RIGHT_ID, requiresApproval = true).requestId)
                firstRight.approvePairing(firstRight.awaitPairingRequest(LEFT_ID, requiresApproval = true).requestId)
                firstLeft.awaitConnectedAndPaired(RIGHT_ID)
                firstRight.awaitConnectedAndPaired(LEFT_ID)
            } finally {
                release(firstLeft, firstRight)
            }

            settings.deviceConnectLastUsedDeviceId = RIGHT_ID
            val restored = manager(settings, { identity }, LEFT_INFO)
            try {
                restored.enable(Unit)
                restored.awaitState { state -> state.pairedDevices.any { it.deviceId == RIGHT_ID } }

                val paired = DiscoveredDevice("right-service", RIGHT_ID, "Right", "192.168.1.10", 40_000)
                assertTrue(restored.reportDiscoveredDeviceForTest(paired))
                assertFalse(restored.reportDiscoveredDeviceForTest(paired))

                val unpaired = DiscoveredDevice("other-service", "other-device", "Other", "192.168.1.11", 40_001)
                assertFalse(restored.reportDiscoveredDeviceForTest(unpaired))
            } finally {
                release(restored)
            }
        }

    @Test
    fun simultaneousDuplicateConnectionsKeepOneLiveLink() {
        runBlocking {
            val left = manager(Settings(MapSettings()), ::anonymousIdentity, LEFT_INFO)
            val right = manager(Settings(MapSettings()), ::anonymousIdentity, RIGHT_INFO)
            try {
                val original = connect(left, right)
                left.approvePairing(left.awaitPairingRequest(RIGHT_ID, requiresApproval = true).requestId)
                right.approvePairing(right.awaitPairingRequest(LEFT_ID, requiresApproval = true).requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                val links =
                    listOf(
                        original,
                        connect(right, left, expectedPeerId = LEFT_ID),
                        connect(left, right),
                        connect(right, left, expectedPeerId = LEFT_ID),
                    )
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    while (links.count { !it.isClosed } != 1) delay(10.milliseconds)
                }
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                left.forget(RIGHT_ID)
                links.forEach { it.awaitClosed() }
                right.awaitState { !it.isConnectedTo(LEFT_ID) }
            } finally {
                release(left, right)
            }
        }
    }

    @Test
    fun anonymousPairingRequiresBothApprovalsReconnectsAndForgetRequiresPairingAgain() =
        runBlocking {
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(MapSettings())
            val identity = anonymousIdentity()

            val firstLeft = manager(leftSettings, { identity }, LEFT_INFO)
            val firstRight = manager(rightSettings, { identity }, RIGHT_INFO)
            try {
                connect(firstLeft, firstRight)
                val leftRequest = firstLeft.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = firstRight.awaitPairingRequest(LEFT_ID, requiresApproval = true)

                assertTrue(leftRequest.sas.matches(SAS_PATTERN))
                assertEquals(leftRequest.sas, rightRequest.sas)

                firstLeft.approvePairing(leftRequest.requestId)
                firstLeft.awaitPairingRequest(RIGHT_ID, requiresApproval = false)
                assertFalse(firstLeft.isConnectedTo(RIGHT_ID))
                assertFalse(firstRight.isConnectedTo(LEFT_ID))

                firstRight.approvePairing(rightRequest.requestId)
                firstLeft.awaitConnectedAndPaired(RIGHT_ID)
                firstRight.awaitConnectedAndPaired(LEFT_ID)
                firstLeft.awaitState { state ->
                    state.localDeviceType == DeviceConnectDeviceType.DESKTOP &&
                        state.peers.any {
                            it.id == RIGHT_ID && it.deviceType == DeviceConnectDeviceType.ANDROID_PHONE
                        } &&
                        state.pairedDevices.any {
                            it.deviceId == RIGHT_ID && it.deviceType == DeviceConnectDeviceType.ANDROID_PHONE
                        }
                }
                firstRight.awaitState { state ->
                    state.peers.any {
                        it.id == LEFT_ID && it.deviceType == DeviceConnectDeviceType.DESKTOP
                    }
                }
            } finally {
                release(firstLeft, firstRight)
            }

            val restoredLeft = manager(leftSettings, { identity }, LEFT_INFO)
            val restoredRight = manager(rightSettings, { identity }, RIGHT_INFO)
            try {
                assertEquals(
                    DeviceConnectDeviceType.ANDROID_PHONE,
                    restoredLeft.state.value.pairedDevices
                        .single { it.deviceId == RIGHT_ID }
                        .deviceType,
                )
                assertEquals(
                    DeviceConnectDeviceType.DESKTOP,
                    restoredRight.state.value.pairedDevices
                        .single { it.deviceId == LEFT_ID }
                        .deviceType,
                )
                val reconnect = connect(restoredLeft, restoredRight)
                restoredLeft.awaitConnectedAndPaired(RIGHT_ID)
                restoredRight.awaitConnectedAndPaired(LEFT_ID)
                assertTrue(
                    restoredLeft.state.value.pairingRequests
                        .isEmpty(),
                )
                assertTrue(
                    restoredRight.state.value.pairingRequests
                        .isEmpty(),
                )

                restoredLeft.forget(RIGHT_ID)
                reconnect.awaitClosed()
                restoredLeft.awaitState { state ->
                    state.pairedDevices.none { it.deviceId == RIGHT_ID } && !state.isConnectedTo(RIGHT_ID)
                }
                restoredRight.awaitState { state -> !state.isConnectedTo(LEFT_ID) }

                connect(restoredLeft, restoredRight)
                val leftRequest = restoredLeft.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = restoredRight.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                assertEquals(leftRequest.sas, rightRequest.sas)
            } finally {
                release(restoredLeft, restoredRight)
            }
        }

    @Test
    fun forgettingCoordinatorRemovesItFromWholeGroupBeforeRevokingGrant() =
        runBlocking {
            val identity = anonymousIdentity()
            val rightBacking = ObservingPairSettings()
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(rightBacking)
            val thirdSettings = Settings(MapSettings())

            fun savePair(
                settings: Settings,
                peer: DeviceInfoPayload,
                marker: Int,
            ) {
                DevicePairStore(settings).save(
                    peer.deviceId,
                    peer.deviceName,
                    peer.model,
                    identity,
                    ByteArray(DEVICE_CONNECT_PAIR_SECRET_BYTES) { marker.toByte() },
                )
            }

            savePair(leftSettings, RIGHT_INFO, 1)
            savePair(rightSettings, LEFT_INFO, 1)
            savePair(leftSettings, THIRD_INFO, 2)
            savePair(thirdSettings, LEFT_INFO, 2)
            savePair(rightSettings, THIRD_INFO, 3)
            savePair(thirdSettings, RIGHT_INFO, 3)

            val song = SongItem("song", "Song", null, emptyList(), null, duration = 300)
            val initial =
                DcLocalPlaybackState(
                    queue = MusicQueueSnapshot(listOf(song), listOf(song), 0, originalIndices = listOf(0)),
                    playing = true,
                    durationMs = 300_000L,
                    ready = true,
                )
            val left = manager(leftSettings, { identity }, LEFT_INFO)
            val right = manager(rightSettings, { identity }, RIGHT_INFO)
            val third = manager(thirdSettings, { identity }, THIRD_INFO)
            val leftPort = MemoryPlaybackPort(initial)
            val rightPort = MemoryPlaybackPort(DcLocalPlaybackState())
            val thirdPort = MemoryPlaybackPort(DcLocalPlaybackState())
            try {
                left.playbackSync.attach(leftPort)
                right.playbackSync.attach(rightPort)
                third.playbackSync.attach(thirdPort)
                val leftRight = connect(left, right)
                val leftThird =
                    connect(
                        left,
                        third,
                        link = MemoryLink(leftRemoteHost = "memory-third", rightRemoteHost = "memory-left"),
                        expectedPeerId = THIRD_ID,
                    )
                val rightThird =
                    connect(
                        right,
                        third,
                        link = MemoryLink(leftRemoteHost = "memory-third", rightRemoteHost = "memory-right"),
                        expectedPeerId = THIRD_ID,
                    )
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                left.awaitConnectedAndPaired(THIRD_ID)
                third.awaitConnectedAndPaired(LEFT_ID)
                right.awaitConnectedAndPaired(THIRD_ID)
                third.awaitConnectedAndPaired(RIGHT_ID)

                left.connectToDiscovered(RIGHT_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    right.playbackSync.state.first { it.members == setOf(LEFT_ID, RIGHT_ID) }
                }
                left.connectToDiscovered(THIRD_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    left.playbackSync.state.first { it.members == setOf(LEFT_ID, RIGHT_ID, THIRD_ID) }
                    right.playbackSync.state.first { it.members == setOf(LEFT_ID, RIGHT_ID, THIRD_ID) }
                    third.playbackSync.state.first { it.members == setOf(LEFT_ID, RIGHT_ID, THIRD_ID) }
                }

                val survivorFramesBeforeForget = leftThird.sentFrames.count { it.type == DcMessageTypes.PLAYBACK }
                val pairWrites = ConcurrentLinkedQueue<Pair<String, Boolean>>()
                rightBacking.onPairWrite = { storedPairs ->
                    pairWrites +=
                        storedPairs to
                        (
                            LEFT_ID !in right.playbackSync.state.value.members &&
                                leftThird.sentFrames.count { it.type == DcMessageTypes.PLAYBACK } > survivorFramesBeforeForget
                        )
                }

                right.forget(LEFT_ID)

                leftRight.awaitClosed()
                leftThird.awaitClosed()
                withTimeout(TEST_TIMEOUT_MS.milliseconds) {
                    right.playbackSync.state.first {
                        it.members == setOf(RIGHT_ID, THIRD_ID) && it.coordinatorId == RIGHT_ID
                    }
                    third.playbackSync.state.first {
                        it.members == setOf(RIGHT_ID, THIRD_ID) && it.sessionId == right.playbackSync.state.value.sessionId
                    }
                    left.playbackSync.state.first { it.sessionId == null }
                }
                left.awaitState { !it.isConnectedTo(RIGHT_ID) && !it.isConnectedTo(THIRD_ID) }
                right.awaitState { !it.isConnectedTo(LEFT_ID) && it.isConnectedTo(THIRD_ID) }
                third.awaitState { !it.isConnectedTo(LEFT_ID) && it.isConnectedTo(RIGHT_ID) }
                assertTrue(pairWrites.any { it.second })
                assertFalse(rightThird.isClosed)
                assertTrue(rightPort.state.value.playing)
                assertTrue(thirdPort.state.value.playing)
                assertFalse(leftPort.state.value.playing)
                assertTrue(
                    right.state.value.pairedDevices
                        .none { it.deviceId == LEFT_ID },
                )
                assertTrue(
                    right.state.value.pairedDevices
                        .any { it.deviceId == THIRD_ID },
                )
            } finally {
                release(left, right, third)
            }
        }

    @Test
    fun forgetWinsAgainstAnInFlightPairingApproval() =
        runBlocking {
            val identity = anonymousIdentity()
            val leftSettings = Settings(MapSettings())
            val left = manager(leftSettings, { identity }, LEFT_INFO)
            val right = manager(Settings(MapSettings()), { identity }, RIGHT_INFO)
            val link = MemoryLink(gateLeftPairApprovalAfterSend = true)
            try {
                connect(left, right, link)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)

                right.approvePairing(rightRequest.requestId)
                left.awaitState { state ->
                    state.log.any { it.message.contains("peer pairing approval verified") }
                }
                left.approvePairing(leftRequest.requestId)
                link.awaitLeftPairApprovalBlocked()

                val forgetJob = async { left.forget(RIGHT_ID) }
                link.awaitClosed()
                link.releaseLeftPairApproval()
                left.awaitState { state ->
                    state.log.any { it.message.contains("pairing commit skipped because the session is closing") }
                }
                forgetJob.await()

                assertTrue(DevicePairStore(leftSettings).pairsFor(identity).isEmpty())
                assertTrue(
                    left.state.value.pairedDevices
                        .none { it.deviceId == RIGHT_ID },
                )
            } finally {
                link.releaseLeftPairApproval()
                release(left, right)
            }
        }

    @Test
    fun approvalTargetsOnlyTheCurrentPendingConnection() =
        runBlocking {
            val left = manager(Settings(MapSettings()), { anonymousIdentity() }, LEFT_INFO)
            val right = manager(Settings(MapSettings()), { anonymousIdentity() }, RIGHT_INFO)
            try {
                val firstLink = connect(left, right)
                val staleRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                firstLink.left.close()
                firstLink.awaitClosed()
                left.awaitState { it.pairingRequests.isEmpty() }
                right.awaitState { it.pairingRequests.isEmpty() }

                connect(left, right)
                val currentRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val peerRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                assertNotEquals(staleRequest.requestId, currentRequest.requestId)
                left.approvePairing(staleRequest.requestId)
                right.approvePairing(peerRequest.requestId)
                right.awaitPairingRequest(LEFT_ID, requiresApproval = false)
                delay(100.milliseconds)
                assertTrue(
                    left.state.value.pairingRequests
                        .single()
                        .requiresApproval,
                )
                assertFalse(left.isConnectedTo(RIGHT_ID))
                left.approvePairing(currentRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
            } finally {
                release(left, right)
            }
        }

    @Test
    fun anonymousRejectionStoresNoGrant() =
        runBlocking {
            val identity = anonymousIdentity()
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(MapSettings())
            val left = manager(leftSettings, { identity }, LEFT_INFO)
            val right = manager(rightSettings, { identity }, RIGHT_INFO)
            try {
                val link = connect(left, right)
                left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val request = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)

                right.rejectPairing(request.requestId)
                link.awaitClosed()
                left.awaitState { it.pairingRequests.isEmpty() }
                right.awaitState { it.pairingRequests.isEmpty() }

                assertTrue(DevicePairStore(leftSettings).pairsFor(identity).isEmpty())
                assertTrue(DevicePairStore(rightSettings).pairsFor(identity).isEmpty())
                assertFalse(left.isConnectedTo(RIGHT_ID))
                assertFalse(right.isConnectedTo(LEFT_ID))
            } finally {
                release(left, right)
            }
        }

    @Test
    fun reconnectRechecksGrantAfterIdentity() =
        runBlocking {
            val identity = anonymousIdentity()
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(MapSettings())
            val firstLeft = manager(leftSettings, { identity }, LEFT_INFO)
            val firstRight = manager(rightSettings, { identity }, RIGHT_INFO)
            try {
                connect(firstLeft, firstRight)
                val leftRequest = firstLeft.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = firstRight.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                firstLeft.approvePairing(leftRequest.requestId)
                firstRight.approvePairing(rightRequest.requestId)
                firstLeft.awaitConnectedAndPaired(RIGHT_ID)
                firstRight.awaitConnectedAndPaired(LEFT_ID)
            } finally {
                release(firstLeft, firstRight)
            }

            val restoredLeft = manager(leftSettings, { identity }, LEFT_INFO)
            val restoredRight = manager(rightSettings, { identity }, RIGHT_INFO)
            val gatedLink = MemoryLink(gateRightPairProof = true)
            try {
                connect(restoredLeft, restoredRight, gatedLink)
                gatedLink.awaitRightPairProofBlocked()

                DevicePairStore(leftSettings).forget(RIGHT_ID, identity)
                gatedLink.releaseRightPairProof()

                gatedLink.awaitClosed()
                restoredLeft.awaitState { !it.isConnectedTo(RIGHT_ID) }
                assertTrue(DevicePairStore(leftSettings).pairsFor(identity).none { it.peerDeviceId == RIGHT_ID })
            } finally {
                gatedLink.releaseRightPairProof()
                release(restoredLeft, restoredRight)
            }
        }

    @Test
    fun independentSameAccountLoginsRequireBothCodesThenReconnectWithPairSecrets() =
        runBlocking {
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(MapSettings())
            val leftIdentity = AccountIdentitySnapshot("login-a", "same-account", anonymous = false, resolved = true)
            val rightIdentity = leftIdentity.copy(secret = "login-b")
            val left = manager(leftSettings, { leftIdentity }, LEFT_INFO)
            val right = manager(rightSettings, { rightIdentity }, RIGHT_INFO)
            try {
                val link = connect(left, right)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                assertTrue(leftRequest.sas.matches(SAS_PATTERN))
                assertEquals(leftRequest.sas, rightRequest.sas)
                assertFalse(left.isConnectedTo(RIGHT_ID))
                assertFalse(right.isConnectedTo(LEFT_ID))
                assertTrue(link.sentFrames.none { it.type == DcMessageTypes.DEVICE_INFO || it.type == DcMessageTypes.PLAYBACK })

                left.approvePairing(leftRequest.requestId)
                left.awaitPairingRequest(RIGHT_ID, requiresApproval = false)
                assertFalse(left.isConnectedTo(RIGHT_ID))
                assertFalse(right.isConnectedTo(LEFT_ID))
                assertTrue(DevicePairStore(leftSettings).pairsFor(leftIdentity).isEmpty())
                assertTrue(DevicePairStore(rightSettings).pairsFor(rightIdentity).isEmpty())

                right.approvePairing(rightRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
            } finally {
                release(left, right)
            }

            // Independent cookie renewal does not invalidate the persisted account-scoped grant.
            val restoredLeft = manager(leftSettings, { leftIdentity.copy(secret = "renewed-a") }, LEFT_INFO)
            val restoredRight = manager(rightSettings, { rightIdentity.copy(secret = "renewed-b") }, RIGHT_INFO)
            try {
                val link = connect(restoredLeft, restoredRight)
                restoredLeft.awaitConnectedAndPaired(RIGHT_ID)
                restoredRight.awaitConnectedAndPaired(LEFT_ID)
                assertTrue(
                    restoredLeft.state.value.pairingRequests
                        .isEmpty(),
                )
                assertTrue(
                    restoredRight.state.value.pairingRequests
                        .isEmpty(),
                )
                assertEquals(2, link.sentFrames.count { it.type == DcMessageTypes.PAIR_PROOF })
                assertTrue(link.sentFrames.none { it.type == DcMessageTypes.PAIR_REQUEST })
            } finally {
                release(restoredLeft, restoredRight)
            }
        }

    @Test
    fun legacyCapabilityCannotReplaceCredentialProofWithPublicScope() =
        runBlocking {
            for (legacyInitiator in listOf(false, true)) {
                val leftIdentity = AccountIdentitySnapshot("login-a", "same-account", anonymous = false, resolved = true)
                val rightIdentity = leftIdentity.copy(secret = "login-b")
                val leftSettings = Settings(MapSettings())
                val rightSettings = Settings(MapSettings())
                val left = manager(leftSettings, { leftIdentity }, LEFT_INFO, supportsCodePairing = !legacyInitiator)
                val right = manager(rightSettings, { rightIdentity }, RIGHT_INFO, supportsCodePairing = legacyInitiator)
                try {
                    val link = connect(left, right)
                    link.awaitClosed()
                    assertFalse(left.isConnectedTo(RIGHT_ID))
                    assertFalse(right.isConnectedTo(LEFT_ID))
                    assertTrue(
                        left.state.value.pairingRequests
                            .isEmpty(),
                    )
                    assertTrue(
                        right.state.value.pairingRequests
                            .isEmpty(),
                    )
                    assertTrue(DevicePairStore(leftSettings).pairsFor(leftIdentity).isEmpty())
                    assertTrue(DevicePairStore(rightSettings).pairsFor(rightIdentity).isEmpty())
                    assertTrue(link.sentFrames.none { it.type == DcMessageTypes.PAIR_APPROVE })
                } finally {
                    release(left, right)
                }
            }
        }

    @Test
    fun savedLegacyPairReconnectsWithModernIndependentLoginsButWrongPairSecretFails() =
        runBlocking {
            val leftIdentity = AccountIdentitySnapshot("login-a", "same-account", anonymous = false, resolved = true)
            val rightIdentity = leftIdentity.copy(secret = "login-b")
            for (matchingGrant in listOf(true, false)) {
                val leftSettings = Settings(MapSettings())
                val rightSettings = Settings(MapSettings())
                val secret = ByteArray(DEVICE_CONNECT_PAIR_SECRET_BYTES) { 7 }
                DevicePairStore(leftSettings).save(RIGHT_ID, RIGHT_INFO.deviceName, RIGHT_INFO.model, leftIdentity, secret)
                DevicePairStore(rightSettings).save(
                    LEFT_ID,
                    LEFT_INFO.deviceName,
                    LEFT_INFO.model,
                    rightIdentity,
                    if (matchingGrant) secret else ByteArray(DEVICE_CONNECT_PAIR_SECRET_BYTES) { 8 },
                )
                val left = manager(leftSettings, { leftIdentity }, LEFT_INFO)
                val right = manager(rightSettings, { rightIdentity }, RIGHT_INFO)
                try {
                    val link = connect(left, right)
                    if (matchingGrant) {
                        left.awaitConnectedAndPaired(RIGHT_ID)
                        right.awaitConnectedAndPaired(LEFT_ID)
                    } else {
                        link.awaitClosed()
                        assertFalse(left.isConnectedTo(RIGHT_ID))
                        assertFalse(right.isConnectedTo(LEFT_ID))
                    }
                    assertTrue(
                        left.state.value.pairingRequests
                            .isEmpty(),
                    )
                    assertTrue(
                        right.state.value.pairingRequests
                            .isEmpty(),
                    )
                    assertTrue(link.sentFrames.none { it.type == DcMessageTypes.PAIR_REQUEST })
                } finally {
                    release(left, right)
                }
            }
        }

    @Test
    fun legacySignedPairingRejectsDifferentAccountAndReconnectsAfterSwitchingBack() =
        runBlocking {
            val originalAccount = signedIdentity("original-account")
            val otherAccount = signedIdentity("other-account")
            var leftIdentity = originalAccount
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(MapSettings())
            val left = manager(leftSettings, { leftIdentity }, LEFT_INFO)
            val right = manager(rightSettings, { originalAccount }, RIGHT_INFO, supportsCodePairing = false)
            val song = SongItem("song", "Song", null, emptyList(), null)
            left.playbackSync.attach(
                MemoryPlaybackPort(DcLocalPlaybackState(queue = MusicQueueSnapshot(listOf(song), listOf(song), 0))),
            )
            right.playbackSync.attach(MemoryPlaybackPort(DcLocalPlaybackState()))
            try {
                connect(left, right)
                val initiatorRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = false)
                val receiverRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                assertTrue(initiatorRequest.sas.isEmpty())
                assertTrue(receiverRequest.sas.isEmpty())

                right.approvePairing(receiverRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                left.connectToDiscovered(RIGHT_ID)
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { right.playbackSync.state.first { it.sessionId != null } }

                leftIdentity = otherAccount
                assertTrue(left.playbackSync.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE)))
                withTimeout(TEST_TIMEOUT_MS.milliseconds) { left.playbackSync.state.first { it.sessionId == null } }
                left.awaitState { state ->
                    state.pairedDevices.none { it.deviceId == RIGHT_ID } && !state.isConnectedTo(RIGHT_ID)
                }
                right.awaitState { state -> !state.isConnectedTo(LEFT_ID) }

                val mismatch = connect(left, right)
                mismatch.awaitClosed()
                left.awaitState { state ->
                    state.peers.any { it.id == RIGHT_ID && it.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH }
                }
                assertTrue(
                    left.state.value.pairingRequests
                        .isEmpty(),
                )
                assertTrue(
                    right.state.value.pairingRequests
                        .isEmpty(),
                )

                leftIdentity = originalAccount
                left.refreshPairingState()
                left.awaitState { state -> state.pairedDevices.any { it.deviceId == RIGHT_ID } }

                connect(left, right)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)
                assertTrue(
                    left.state.value.pairingRequests
                        .isEmpty(),
                )
                assertTrue(
                    right.state.value.pairingRequests
                        .isEmpty(),
                )
            } finally {
                release(left, right)
            }
        }

    @Test
    fun newPairingRejectsDifferentAndMixedAccountStates() =
        runBlocking {
            val cases =
                listOf(
                    signedIdentity("left-account") to signedIdentity("right-account"),
                    AccountIdentitySnapshot(
                        secret = "same-credential",
                        fingerprint = "account-a",
                        anonymous = false,
                        resolved = true,
                    ) to
                        AccountIdentitySnapshot(
                            secret = "same-credential",
                            fingerprint = "account-b",
                            anonymous = false,
                            resolved = true,
                        ),
                    signedIdentity("left-account") to anonymousIdentity(),
                    AccountIdentitySnapshot("unresolved", "", anonymous = false, resolved = false) to
                        signedIdentity("right-account"),
                    AccountIdentitySnapshot("unresolved-a", "", anonymous = false, resolved = false) to
                        AccountIdentitySnapshot("unresolved-b", "", anonymous = false, resolved = false),
                )
            for ((leftIdentity, rightIdentity) in cases) {
                val leftSettings = Settings(MapSettings())
                val rightSettings = Settings(MapSettings())
                val left = manager(leftSettings, { leftIdentity }, LEFT_INFO)
                val right = manager(rightSettings, { rightIdentity }, RIGHT_INFO)
                try {
                    connect(left, right).awaitClosed()
                    assertTrue(DevicePairStore(leftSettings).pairsFor(leftIdentity).isEmpty())
                    assertTrue(DevicePairStore(rightSettings).pairsFor(rightIdentity).isEmpty())
                    assertTrue(
                        left.state.value.pairingRequests
                            .isEmpty(),
                    )
                    assertTrue(
                        right.state.value.pairingRequests
                            .isEmpty(),
                    )
                } finally {
                    release(left, right)
                }
            }
        }

    @Test
    fun oneSidedStorageFailureRollsBackTheOtherGrant() =
        runBlocking {
            val identity = anonymousIdentity()
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(FailingPairSettings())
            val left = manager(leftSettings, { identity }, LEFT_INFO)
            val right = manager(rightSettings, { identity }, RIGHT_INFO)
            try {
                val link = connect(left, right)
                val leftRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = true)
                val rightRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)

                left.approvePairing(leftRequest.requestId)
                left.awaitPairingRequest(RIGHT_ID, requiresApproval = false)
                right.approvePairing(rightRequest.requestId)

                link.awaitClosed()
                left.awaitState { state ->
                    state.log.any { it.message.contains("unconfirmed local pairing grant was rolled back") }
                }

                assertTrue(DevicePairStore(leftSettings).pairsFor(identity).isEmpty())
                assertTrue(DevicePairStore(rightSettings).pairsFor(identity).isEmpty())
                assertFalse(left.isConnectedTo(RIGHT_ID))
                assertFalse(right.isConnectedTo(LEFT_ID))
            } finally {
                release(left, right)
            }
        }
}

private fun manager(
    settings: Settings,
    identityProvider: () -> AccountIdentitySnapshot,
    info: DeviceInfoPayload,
    supportsCodePairing: Boolean = true,
): DeviceConnectManager =
    DeviceConnectManager(
        settings = settings,
        identityProvider = identityProvider,
        localInfoProvider = { info },
        supportsCodePairing = supportsCodePairing,
    )

private suspend fun connect(
    left: DeviceConnectManager,
    right: DeviceConnectManager,
    link: MemoryLink = MemoryLink(),
    expectedPeerId: String = RIGHT_ID,
): MemoryLink =
    link.also {
        left.attachChannelForTest(link.left, isIncoming = false, expectedPeerId = expectedPeerId)
        right.attachChannelForTest(link.right, isIncoming = true)
    }

private suspend fun DeviceConnectManager.awaitPairingRequest(
    peerId: String,
    requiresApproval: Boolean,
): DeviceConnectManager.PairingRequest =
    awaitState { state ->
        state.pairingRequests.any { it.deviceId == peerId && it.requiresApproval == requiresApproval }
    }.pairingRequests.single { it.deviceId == peerId }

private suspend fun DeviceConnectManager.awaitConnectedAndPaired(peerId: String) {
    awaitState { state ->
        state.isConnectedTo(peerId) &&
            state.pairedDevices.any { it.deviceId == peerId } &&
            state.pairingRequests.none { it.deviceId == peerId }
    }
}

private suspend fun DeviceConnectManager.awaitState(predicate: (DeviceConnectManager.State) -> Boolean): DeviceConnectManager.State =
    withTimeout(TEST_TIMEOUT_MS.milliseconds) { state.first(predicate) }

private fun DeviceConnectManager.isConnectedTo(peerId: String): Boolean = state.value.isConnectedTo(peerId)

private fun DeviceConnectManager.State.isConnectedTo(peerId: String): Boolean =
    peers.any { it.id == peerId && it.state == DeviceConnectManager.PeerState.CONNECTED }

private suspend fun release(vararg managers: DeviceConnectManager) {
    managers.forEach { manager -> runCatching { manager.release() } }
}

private fun anonymousIdentity() =
    AccountIdentitySnapshot(
        secret = "",
        fingerprint = "",
        anonymous = true,
        resolved = true,
    )

private fun signedIdentity(secret: String) =
    AccountIdentitySnapshot(
        secret = secret,
        fingerprint = AccountIdentity.accountFingerprint(secret),
        anonymous = false,
        resolved = true,
    )

private class MemoryLink(
    gateRightPairProof: Boolean = false,
    gateLeftPairApprovalAfterSend: Boolean = false,
    leftRemoteHost: String = "memory-right",
    rightRemoteHost: String = "memory-left",
) {
    val sentFrames = ConcurrentLinkedQueue<DcWire>()
    val sentFrameSizes = ConcurrentLinkedQueue<Int>()
    private val leftInbox = Channel<String>(Channel.UNLIMITED)
    private val rightInbox = Channel<String>(Channel.UNLIMITED)
    private val closed = CompletableDeferred<Unit>()
    private val rightPairProofBlocked = CompletableDeferred<Unit>()
    private val rightPairProofRelease = CompletableDeferred<Unit>()
    private val leftPairApprovalBlocked = CompletableDeferred<Unit>()
    private val leftPairApprovalRelease = CompletableDeferred<Unit>()
    val isClosed: Boolean get() = closed.isCompleted

    val left: DeviceChannel =
        Endpoint(
            leftInbox,
            rightInbox,
            leftRemoteHost,
            gatePairProof = false,
            gatePairApprovalAfterSend = gateLeftPairApprovalAfterSend,
        )
    val right: DeviceChannel =
        Endpoint(
            rightInbox,
            leftInbox,
            rightRemoteHost,
            gatePairProof = gateRightPairProof,
            gatePairApprovalAfterSend = false,
        )

    suspend fun awaitClosed() {
        withTimeout(TEST_TIMEOUT_MS.milliseconds) { closed.await() }
    }

    suspend fun awaitRightPairProofBlocked() {
        withTimeout(TEST_TIMEOUT_MS.milliseconds) { rightPairProofBlocked.await() }
    }

    fun releaseRightPairProof() {
        rightPairProofRelease.complete(Unit)
    }

    suspend fun awaitLeftPairApprovalBlocked() {
        withTimeout(TEST_TIMEOUT_MS.milliseconds) { leftPairApprovalBlocked.await() }
    }

    fun releaseLeftPairApproval() {
        leftPairApprovalRelease.complete(Unit)
    }

    private fun closeLink() {
        if (!closed.complete(Unit)) return
        leftInbox.close()
        rightInbox.close()
    }

    private inner class Endpoint(
        inbox: Channel<String>,
        private val outbox: Channel<String>,
        override val remoteHost: String,
        private val gatePairProof: Boolean,
        private val gatePairApprovalAfterSend: Boolean,
    ) : DeviceChannel {
        override val incoming: Flow<String> = inbox.receiveAsFlow()

        override suspend fun send(text: String) {
            sentFrames.add(DcJson.decodeFromString<DcWire>(text))
            sentFrameSizes.add(text.encodeToByteArray().size)
            if (gatePairProof && DcJson.decodeFromString<DcWire>(text).type == DcMessageTypes.PAIR_PROOF) {
                rightPairProofBlocked.complete(Unit)
                rightPairProofRelease.await()
            }
            if (
                gatePairApprovalAfterSend &&
                DcJson.decodeFromString<DcWire>(text).type == DcMessageTypes.PAIR_APPROVE
            ) {
                outbox.send(text)
                leftPairApprovalBlocked.complete(Unit)
                leftPairApprovalRelease.await()
                return
            }
            outbox.send(text)
        }

        override suspend fun close() = closeLink()
    }
}

private class PlaybackSendChannel(
    private val delegate: DeviceChannel,
) : DeviceChannel by delegate {
    @Volatile var beforePlaybackSend: suspend () -> Unit = {}

    override suspend fun send(text: String) {
        if (DcJson.decodeFromString<DcWire>(text).type == DcMessageTypes.PLAYBACK) beforePlaybackSend()
        delegate.send(text)
    }
}

private class MemoryPlaybackPort(
    initial: DcLocalPlaybackState,
) : DeviceConnectPlaybackPort {
    val state = MutableStateFlow(initial)

    override suspend fun snapshot(): DcLocalPlaybackState = state.value

    override suspend fun apply(
        snapshot: DcPlaybackSnapshot,
        positionMs: Long,
        shouldCommit: () -> Boolean,
    ) {
        if (shouldCommit()) state.value = snapshot.playback.copy(positionMs = positionMs)
    }

    override suspend fun setPlaying(playing: Boolean) {
        state.value = state.value.copy(playing = playing)
    }

    override suspend fun seekTo(positionMs: Long) {
        state.value = state.value.copy(positionMs = positionMs)
    }

    override suspend fun setSpeed(speed: Float) {
        state.value = state.value.copy(speed = speed)
    }

    override suspend fun setAudioOutputEnabled(enabled: Boolean) = Unit
}

private class ProbeChannel : DeviceChannel {
    private val inbox = Channel<String>(Channel.UNLIMITED)
    private val outbox = Channel<String>(Channel.UNLIMITED)
    private val closed = CompletableDeferred<Unit>()

    override val remoteHost: String = "probe"
    override val incoming: Flow<String> = inbox.receiveAsFlow()

    override suspend fun send(text: String) {
        outbox.send(text)
    }

    override suspend fun close() {
        if (!closed.complete(Unit)) return
        inbox.close()
        outbox.close()
    }

    suspend fun nextOutgoing(): DcWire = withTimeout(TEST_TIMEOUT_MS.milliseconds) { DcJson.decodeFromString(outbox.receive()) }

    suspend fun inject(wire: DcWire) {
        inbox.send(DcJson.encodeToString(wire))
    }

    suspend fun awaitClosed() {
        withTimeout(TEST_TIMEOUT_MS.milliseconds) { closed.await() }
    }
}

private class FailingPairSettings(
    private val delegate: KmpSettings = MapSettings(),
) : KmpSettings by delegate {
    override fun putString(
        key: String,
        value: String,
    ) {
        check(key != PAIR_STORE_KEY) { "pair write failed" }
        delegate.putString(key, value)
    }
}

private class ObservingPairSettings(
    private val delegate: KmpSettings = MapSettings(),
) : KmpSettings by delegate {
    @Volatile var onPairWrite: ((String) -> Unit)? = null

    override fun putString(
        key: String,
        value: String,
    ) {
        if (key == PAIR_STORE_KEY) onPairWrite?.invoke(value)
        delegate.putString(key, value)
    }
}

private const val LEFT_ID = "left-device"
private const val RIGHT_ID = "right-device"
private const val THIRD_ID = "third-device"
private const val PAIR_STORE_KEY = "deviceConnectPairedDevices"
private const val TEST_TIMEOUT_MS = 5_000L
private val SAS_PATTERN = Regex("\\d{6}")
private val LEFT_INFO =
    DeviceInfoPayload(LEFT_ID, "Left", "Test", deviceType = DeviceConnectDeviceType.DESKTOP.wireName)
private val RIGHT_INFO =
    DeviceInfoPayload(RIGHT_ID, "Right", "Test", deviceType = DeviceConnectDeviceType.ANDROID_PHONE.wireName)
private val THIRD_INFO = DeviceInfoPayload(THIRD_ID, "Third", "Test")
