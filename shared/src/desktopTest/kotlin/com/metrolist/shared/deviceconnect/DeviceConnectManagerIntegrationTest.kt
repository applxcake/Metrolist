/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.russhwolf.settings.Settings as KmpSettings

class DeviceConnectManagerIntegrationTest {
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
            } finally {
                release(firstLeft, firstRight)
            }

            val restoredLeft = manager(leftSettings, { identity }, LEFT_INFO)
            val restoredRight = manager(rightSettings, { identity }, RIGHT_INFO)
            try {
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
    fun signedPairingRejectsDifferentAccountAndReconnectsAfterSwitchingBack() =
        runBlocking {
            val originalAccount = signedIdentity("original-account")
            val otherAccount = signedIdentity("other-account")
            var leftIdentity = originalAccount
            val rightIdentity = originalAccount
            val leftSettings = Settings(MapSettings())
            val rightSettings = Settings(MapSettings())
            val left = manager(leftSettings, { leftIdentity }, LEFT_INFO)
            val right = manager(rightSettings, { rightIdentity }, RIGHT_INFO)
            try {
                connect(left, right)
                val initiatorRequest = left.awaitPairingRequest(RIGHT_ID, requiresApproval = false)
                val receiverRequest = right.awaitPairingRequest(LEFT_ID, requiresApproval = true)
                assertTrue(initiatorRequest.sas.isEmpty())
                assertTrue(receiverRequest.sas.isEmpty())

                right.approvePairing(receiverRequest.requestId)
                left.awaitConnectedAndPaired(RIGHT_ID)
                right.awaitConnectedAndPaired(LEFT_ID)

                leftIdentity = otherAccount
                left.refreshPairingState()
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
                        secret = "credential-a",
                        fingerprint = "same-account",
                        anonymous = false,
                        resolved = true,
                    ) to
                        AccountIdentitySnapshot(
                            secret = "credential-b",
                            fingerprint = "same-account",
                            anonymous = false,
                            resolved = true,
                        ),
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
): DeviceConnectManager =
    DeviceConnectManager(
        settings = settings,
        identityProvider = identityProvider,
        localInfoProvider = { info },
    )

private suspend fun connect(
    left: DeviceConnectManager,
    right: DeviceConnectManager,
    link: MemoryLink = MemoryLink(),
): MemoryLink =
    link.also {
        left.attachChannelForTest(link.left, isIncoming = false, expectedPeerId = RIGHT_ID)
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
    withTimeout(TEST_TIMEOUT_MS) { state.first(predicate) }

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
    private val gateRightPairProof: Boolean = false,
    private val gateLeftPairApprovalAfterSend: Boolean = false,
) {
    private val leftInbox = Channel<String>(Channel.UNLIMITED)
    private val rightInbox = Channel<String>(Channel.UNLIMITED)
    private val closed = CompletableDeferred<Unit>()
    private val rightPairProofBlocked = CompletableDeferred<Unit>()
    private val rightPairProofRelease = CompletableDeferred<Unit>()
    private val leftPairApprovalBlocked = CompletableDeferred<Unit>()
    private val leftPairApprovalRelease = CompletableDeferred<Unit>()

    val left: DeviceChannel =
        Endpoint(
            leftInbox,
            rightInbox,
            "memory-right",
            gatePairProof = false,
            gatePairApprovalAfterSend = gateLeftPairApprovalAfterSend,
        )
    val right: DeviceChannel =
        Endpoint(
            rightInbox,
            leftInbox,
            "memory-left",
            gatePairProof = gateRightPairProof,
            gatePairApprovalAfterSend = false,
        )

    suspend fun awaitClosed() {
        withTimeout(TEST_TIMEOUT_MS) { closed.await() }
    }

    suspend fun awaitRightPairProofBlocked() {
        withTimeout(TEST_TIMEOUT_MS) { rightPairProofBlocked.await() }
    }

    fun releaseRightPairProof() {
        rightPairProofRelease.complete(Unit)
    }

    suspend fun awaitLeftPairApprovalBlocked() {
        withTimeout(TEST_TIMEOUT_MS) { leftPairApprovalBlocked.await() }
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
        private val inbox: Channel<String>,
        private val outbox: Channel<String>,
        override val remoteHost: String,
        private val gatePairProof: Boolean,
        private val gatePairApprovalAfterSend: Boolean,
    ) : DeviceChannel {
        override val incoming: Flow<String> = inbox.receiveAsFlow()

        override suspend fun send(text: String) {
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

    suspend fun nextOutgoing(): DcWire = withTimeout(TEST_TIMEOUT_MS) { DcJson.decodeFromString(outbox.receive()) }

    suspend fun inject(wire: DcWire) {
        inbox.send(DcJson.encodeToString(wire))
    }

    suspend fun awaitClosed() {
        withTimeout(TEST_TIMEOUT_MS) { closed.await() }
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

private const val LEFT_ID = "left-device"
private const val RIGHT_ID = "right-device"
private const val PAIR_STORE_KEY = "deviceConnectPairedDevices"
private const val TEST_TIMEOUT_MS = 5_000L
private val SAS_PATTERN = Regex("\\d{6}")
private val LEFT_INFO = DeviceInfoPayload(LEFT_ID, "Left", "Test")
private val RIGHT_INFO = DeviceInfoPayload(RIGHT_ID, "Right", "Test")
