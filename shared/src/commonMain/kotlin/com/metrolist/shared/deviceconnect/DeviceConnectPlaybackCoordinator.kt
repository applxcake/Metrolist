package com.metrolist.shared.deviceconnect

import com.metrolist.shared.listentogether.DriftCorrection
import com.metrolist.shared.listentogether.driftCorrection
import com.metrolist.shared.listentogether.network.ServerClock
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

private data class PendingAdmission(
    val newcomerId: String,
    val requiredMembers: Set<String>,
    val candidate: DcLocalPlaybackState,
    val candidateReceivedAtMs: Long,
    val newcomerWins: Boolean,
    val readyMembers: MutableSet<String>,
    val epoch: Long,
)

private data class PendingMerge(
    val originId: String,
    val remote: DcPlaybackSnapshot,
    val remoteReceivedAtMs: Long,
    val remoteCoordinator: String,
    val localMembers: Set<String>,
    val union: Set<String>,
    val elected: String,
    val id: String,
    val epoch: Long,
    val commonQueueStateId: String?,
    var explicit: Boolean,
    var initiatorId: String?,
    val readyMembers: MutableSet<String> = mutableSetOf(),
)

/** A session has one writer. Player loading runs outside its ordered command loop. */
class DeviceConnectPlaybackCoordinator(
    parentScope: CoroutineScope,
    private val localDeviceId: () -> String,
    private val send: suspend (String, DcSyncMessage) -> Boolean,
    private val connect: (String) -> Unit,
    private val disconnect: (String) -> Unit = {},
    private val reconnectWindowMs: Long = DEVICE_CONNECT_RECONNECT_WINDOW_MS,
    private val reconnectIntervalMs: Long = DEVICE_CONNECT_RECONNECT_INTERVAL_MS,
    private val pairingTimeoutMs: Long = DEVICE_CONNECT_PAIRING_TIMEOUT_MILLIS,
    private val monotonicClockMs: () -> Long =
        run {
            val origin = TimeSource.Monotonic.markNow()
            val readClock: () -> Long = { origin.elapsedNow().inWholeMilliseconds + 1L }
            readClock
        },
) {
    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
    private val events = Channel<suspend () -> Unit>(128)
    private val _state = MutableStateFlow(DcSyncState())
    val state: StateFlow<DcSyncState> = _state.asStateFlow()
    val isActive: Boolean get() = state.value.sessionId != null
    val isFollowing: Boolean get() = isActive && state.value.coordinatorId != localDeviceId()
    val canControl: Boolean get() = state.value.roomRole != DcRoomRole.GUEST
    val queueRevision: Long? get() = canonical?.queueRevision
    val trackRevision: Long? get() = canonical?.trackRevision

    private val peers = mutableSetOf<String>()
    private val requested = mutableSetOf<String>()
    private val pendingRemovals = mutableSetOf<String>()
    private val followers = mutableSetOf<String>()
    private val expectedNewcomers = mutableSetOf<String>()
    private val lastSharedQueueStateIds = mutableMapOf<String, String>()
    private val abortedMergeIds = mutableSetOf<String>()
    private val explicitMergeIds = mutableMapOf<String, String>()
    private val reconnectDeadlines = mutableMapOf<String, Long>()
    private val reconnectJobs = mutableMapOf<String, Job>()

    @Volatile private var port: DeviceConnectPlaybackPort? = null
    private var room: DeviceConnectRoomBridge? = null

    @Volatile private var canonical: DcPlaybackSnapshot? = null
    private var desiredCoordinator: String? = null
    private var desiredSession: String? = null
    private var desiredEpoch: Long? = null
    private var introductionPeer: String? = null
    private var pendingJoinMembers: Set<String> = emptySet()
    private var pendingJoinSent = false
    private var pendingJoinAuthorized = false
    private var awaitingCoordinatorSnapshotFrom: String? = null
    private var applyJob: Job? = null
    private var driftJob: Job? = null
    private var tickJob: Job? = null
    private var extendJob: Job? = null
    private var admissionJob: Job? = null
    private var mergeJob: Job? = null
    private var handoffJob: Job? = null
    private var pendingAdmission: PendingAdmission? = null
    private var pendingMerge: PendingMerge? = null
    private var queueStateCounter = 0L
    private var reportingSessionGeneration = 0L
    private var loggedReportingSessionId: String? = null
    private var loggedReportingEnabled: Boolean? = null
    private var loggedReportingEpoch = -1L

    @Volatile private var applyGeneration = 0L

    @Volatile private var applying = false
    private var lastEndedTrack = -1L
    private var lastPingAt = 0L
    private val clock = ServerClock(monotonicClockMs)

    init {
        scope.launch {
            for (event in events) {
                try {
                    event()
                } catch (_: Exception) {
                    // A closed transport may throw cancellation without cancelling this processor.
                    currentCoroutineContext().ensureActive()
                    _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
                }
            }
        }
    }

    private fun enqueue(event: suspend () -> Unit): Boolean =
        events.trySend(event).isSuccess.also { accepted ->
            if (!accepted) _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
        }

    fun reportError(error: DcSyncError) {
        enqueue { _state.value = _state.value.copy(error = error) }
    }

    fun attach(playback: DeviceConnectPlaybackPort) {
        enqueue {
            if (port === playback) return@enqueue
            cancelApply()
            port = playback
            playback.setExternalReportingEnabled(
                enabled = !isActive || state.value.coordinatorId == localDeviceId(),
                session = canonical?.playback?.scrobbleSession,
            )
            _state.value = _state.value.copy(playbackAvailable = true)
            canonical?.let { applyCanonical(it) }
            if (!isActive) peers.forEach { sendHello(it) }
        }
    }

    fun detach(playback: DeviceConnectPlaybackPort) {
        if (port !== playback) return
        applyGeneration++
        port = null
        enqueue {
            if (port != null) return@enqueue
            cancelApply()
            _state.value = _state.value.copy(playbackAvailable = false)
        }
    }

    fun bindRoom(bridge: DeviceConnectRoomBridge) {
        enqueue {
            room = bridge
            bridge.setParticipationAllowed(!isFollowing)
            canonical?.let { bridge.applySettings(it.roomSettings) }
            updateRoomRole()
        }
    }

    /** True means the normal player entrypoint must not execute this command locally. */
    fun intercept(
        command: DcPlaybackCommand,
        expectedQueueRevision: Long? = null,
        expectedSessionId: String? = null,
        expectedQueue: MusicQueueSnapshot? = null,
    ): Boolean {
        val expectedSession = state.value.sessionId
        if (expectedSessionId != null && expectedSessionId != expectedSession) return true
        if (expectedSession == null) return false
        val revision = expectedQueueRevision ?: canonical?.queueRevision ?: 0L
        enqueue {
            if (expectedSession != state.value.sessionId) return@enqueue
            if (command.isQueueIndexed()) {
                val displayed = (expectedQueue ?: port?.snapshot()?.queue)?.forDeviceConnect()
                val current = canonical?.playback?.queue
                if (displayed == null || current == null || !sameDcQueue(displayed, current)) {
                    _state.value = _state.value.copy(error = DcSyncError.STALE_QUEUE)
                    if (isFollowing) state.value.coordinatorId?.let { requestSnapshot(it) }
                    return@enqueue
                }
            }
            if (isFollowing) {
                val host = state.value.coordinatorId ?: return@enqueue
                sendChecked(
                    host,
                    activeMessage(DcSyncMessageType.COMMAND, command = command, queueRevision = revision),
                )
            } else {
                handleCommand(localDeviceId(), command, revision)
            }
        }
        return true
    }

    fun suggestTrack(song: SongItem) {
        intercept(DcPlaybackCommand(DcPlaybackAction.SUGGEST, songs = listOf(song)))
    }

    fun setAudioOutput(
        deviceId: String,
        enabled: Boolean,
    ): Boolean = intercept(DcPlaybackCommand(DcPlaybackAction.SET_AUDIO_OUTPUT, enabled = enabled, deviceId = deviceId))

    fun createRoom(
        username: String,
        serverUrl: String,
    ): Boolean {
        val normalizedUsername = username.trim()
        val normalizedServerUrl = serverUrl.trim()
        if (!validRoomUsername(normalizedUsername) || !validRoomServerUrl(normalizedServerUrl)) return false
        return intercept(
            DcPlaybackCommand(
                action = DcPlaybackAction.CREATE_ROOM,
                username = normalizedUsername,
                serverUrl = normalizedServerUrl,
            ),
        )
    }

    fun joinRoom(
        roomCode: String,
        username: String,
        serverUrl: String,
    ): Boolean {
        val normalizedCode = roomCode.trim().uppercase()
        val normalizedUsername = username.trim()
        val normalizedServerUrl = serverUrl.trim()
        if (!validRoomCode(normalizedCode) || !validRoomUsername(normalizedUsername) ||
            !validRoomServerUrl(normalizedServerUrl)
        ) {
            return false
        }
        return intercept(
            DcPlaybackCommand(
                action = DcPlaybackAction.JOIN_ROOM,
                roomCode = normalizedCode,
                username = normalizedUsername,
                serverUrl = normalizedServerUrl,
            ),
        )
    }

    fun leaveRoom(): Boolean = intercept(DcPlaybackCommand(DcPlaybackAction.LEAVE_ROOM))

    fun setRoomSetting(
        setting: DcRoomSetting,
        enabled: Boolean,
    ): Boolean =
        intercept(
            DcPlaybackCommand(
                action = DcPlaybackAction.SET_ROOM_SETTING,
                enabled = enabled,
                roomSetting = setting,
            ),
        )

    /** Removes one participant from the whole group, rather than tearing down one mesh edge. */
    fun removeMember(deviceId: String): Boolean {
        val current = state.value
        if (current.sessionId == null || deviceId !in current.members) return false
        return enqueue remove@{
            if (deviceId !in state.value.members) return@remove
            pendingRemovals += deviceId
            requested -= deviceId
            explicitMergeIds -= deviceId
            if (deviceId == localDeviceId()) reconnectDeadlines.keys.toList().forEach(::cancelReconnect) else cancelReconnect(deviceId)
            if (isFollowing) {
                sendChecked(
                    state.value.coordinatorId ?: return@remove,
                    activeMessage(DcSyncMessageType.LEAVE, peerId = deviceId),
                )
            } else {
                removeCommittedMember(deviceId)
            }
        }
    }

    fun onPeerDiscovered(peerId: String) {
        enqueue {
            val deadline = reconnectDeadlines[peerId] ?: return@enqueue
            if (monotonicClockMs() < deadline && peerId !in peers) connect(peerId)
        }
    }

    fun localStateChanged(trackChanged: Boolean = false) {
        if (applying) return
        val generation = applyGeneration
        enqueue {
            if (generation == applyGeneration && isActive && !isFollowing && !applying) observeLocal(trackChanged)
        }
    }

    fun playbackEnded() {
        val ended = canonical ?: return
        if (applyJob?.isActive == true) return
        enqueue {
            val current = canonical ?: return@enqueue
            if (current.trackRevision != ended.trackRevision || current.sessionId != ended.sessionId ||
                lastEndedTrack == ended.trackRevision
            ) {
                return@enqueue
            }
            lastEndedTrack = ended.trackRevision
            if (isFollowing) {
                sendChecked(
                    state.value.coordinatorId ?: return@enqueue,
                    activeMessage(DcSyncMessageType.ENDED, trackRevision = current.trackRevision),
                )
            } else if (!isFollowing) {
                advanceNaturally()
            }
        }
    }

    fun onConnectRequested(peerId: String) {
        enqueue {
            requested += peerId
            if (isActive) explicitMergeIds[peerId] = newMergeAttemptId()
            if (peerId in peers) sendHello(peerId)
        }
    }

    fun onPeerConnected(peerId: String) {
        enqueue {
            peers += peerId
            noteAdmissionLink(peerId)
            sendHello(peerId)
        }
    }

    fun onPeerDisconnected(
        peerId: String,
        intentional: Boolean,
    ) {
        enqueue {
            peers -= peerId
            if (localDeviceId() in pendingRemovals && peerId == state.value.coordinatorId) {
                leaveAsRemoved()
                return@enqueue
            }
            val requestedRemoval = peerId in pendingRemovals
            val intentionalRemoval = intentional || requestedRemoval
            if (intentionalRemoval) {
                requested -= peerId
                explicitMergeIds -= peerId
                cancelReconnect(peerId)
                if (_state.value.error == DcSyncError.SPLIT_CONFLICT) _state.value = _state.value.copy(error = null)
            }
            pendingMerge?.takeIf { peerId in it.union }?.let { merge ->
                merge.readyMembers -= peerId
                if (intentionalRemoval) clearPendingMerge(abort = true) else updatePendingMergeStatus()
            }
            if (!isActive && desiredCoordinator != null &&
                (peerId == desiredCoordinator || peerId == introductionPeer || peerId in pendingJoinMembers)
            ) {
                desiredCoordinator?.takeIf { it in peers && it != peerId }?.let {
                    send(
                        it,
                        DcSyncMessage(
                            type = DcSyncMessageType.ERROR,
                            sessionId = desiredSession,
                            coordinatorId = desiredCoordinator,
                            peerId = localDeviceId(),
                            error = DcSyncError.UNAVAILABLE,
                        ),
                    )
                }
                abandonPendingJoin()
                return@enqueue
            }
            if (peerId in expectedNewcomers) {
                expectedNewcomers -= peerId
                if (isFollowing) {
                    send(
                        state.value.coordinatorId ?: return@enqueue,
                        activeMessage(DcSyncMessageType.ERROR, peerId = peerId),
                    )
                }
            }
            if (pendingAdmission?.let { peerId == it.newcomerId || peerId in it.requiredMembers } == true) {
                rejectAdmission(DcSyncError.UNAVAILABLE)
            }
            if (peerId in state.value.members) {
                if (intentionalRemoval) {
                    removeMemberAfterLinkClosed(peerId)
                } else {
                    handleUnexpectedMemberLoss(peerId)
                }
            }
            if (requestedRemoval) pendingRemovals -= peerId
        }
    }

    suspend fun stopAndAwait(pause: Boolean = true) {
        val stopped = CompletableDeferred<Unit>()
        events.send {
            try {
                stopNow(pause)
            } finally {
                stopped.complete(Unit)
            }
        }
        stopped.await()
    }

    private suspend fun stopNow(pause: Boolean = true) {
        if (isActive) departLocalMember()
        endSession(pause)
        peers.clear()
    }

    fun close() {
        applyGeneration++
        room?.setParticipationAllowed(true)
        reconnectJobs.values.forEach(Job::cancel)
        scope.cancel()
        events.close()
    }

    fun onMessage(
        peerId: String,
        message: DcSyncMessage,
    ) {
        enqueue {
            if (peerId !in peers) return@enqueue
            if (isActive &&
                message.type !in
                setOf(
                    DcSyncMessageType.HELLO,
                    DcSyncMessageType.JOIN,
                    DcSyncMessageType.INTRODUCE,
                    DcSyncMessageType.MERGE,
                    DcSyncMessageType.MERGE_READY,
                    DcSyncMessageType.ERROR,
                ) &&
                message.epoch < state.value.epoch
            ) {
                return@enqueue
            }
            when (message.type) {
                DcSyncMessageType.HELLO -> {
                    handleHello(peerId, message)
                }

                DcSyncMessageType.JOIN -> {
                    handleJoin(peerId, message)
                }

                DcSyncMessageType.INTRODUCE -> {
                    handleIntroduction(peerId, message)
                }

                DcSyncMessageType.MERGE -> {
                    handleMergeProposal(peerId, message)
                }

                DcSyncMessageType.MERGE_READY -> {
                    handleMergeReady(peerId, message)
                }

                DcSyncMessageType.STATE -> {
                    receiveSnapshot(peerId, message, message.snapshot ?: return@enqueue)
                }

                DcSyncMessageType.UPDATE -> {
                    receiveUpdate(peerId, message)
                }

                DcSyncMessageType.COMMAND -> {
                    if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId &&
                        message.epoch == state.value.epoch
                    ) {
                        message.command?.let { handleCommand(peerId, it, message.queueRevision) }
                    }
                }

                DcSyncMessageType.RESYNC -> {
                    if (!isFollowing && peerId in followers &&
                        message.sessionId == state.value.sessionId && message.epoch == state.value.epoch
                    ) {
                        sendSnapshot(peerId)
                    }
                }

                DcSyncMessageType.PING -> {
                    if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId &&
                        message.epoch == state.value.epoch
                    ) {
                        val received = monotonicClockMs()
                        send(
                            peerId,
                            DcSyncMessage(
                                DcSyncMessageType.PONG,
                                sessionId = message.sessionId,
                                timestampMs = message.timestampMs,
                                receiveTimeMs = received,
                                sendTimeMs = monotonicClockMs(),
                                epoch = state.value.epoch,
                            ),
                        )
                    }
                }

                DcSyncMessageType.PONG -> {
                    if (isFollowing && peerId == state.value.coordinatorId && message.sessionId == state.value.sessionId &&
                        message.timestampMs == lastPingAt && message.epoch == state.value.epoch
                    ) {
                        clock.recordSample(message.timestampMs, message.receiveTimeMs, message.sendTimeMs)
                    }
                }

                DcSyncMessageType.LEAVE -> {
                    handleLeave(peerId, message)
                }

                DcSyncMessageType.ERROR -> {
                    if (pendingMerge?.let { message.mergeId == it.id } == true) {
                        clearPendingMerge(abort = true)
                        _state.value = _state.value.copy(error = message.error ?: DcSyncError.UNAVAILABLE)
                        return@enqueue
                    }
                    if (peerId == state.value.coordinatorId && message.sessionId == state.value.sessionId &&
                        message.peerId?.let(expectedNewcomers::remove) == true
                    ) {
                        return@enqueue
                    }
                    if (!isFollowing && pendingAdmission?.newcomerId == (message.peerId ?: peerId)) {
                        rejectAdmission(message.error ?: DcSyncError.UNAVAILABLE)
                        return@enqueue
                    }
                    if (!isActive && peerId == desiredCoordinator && (message.sessionId == null || message.sessionId == desiredSession)) {
                        endSession(pause = false)
                        _state.value = _state.value.copy(error = message.error ?: DcSyncError.UNAVAILABLE)
                        return@enqueue
                    }
                    if (
                        (
                            message.sessionId == state.value.sessionId &&
                                (!isActive || peerId == state.value.coordinatorId || peerId in followers || peerId in requested)
                        ) ||
                        (message.sessionId == null && peerId in requested) ||
                        (
                            message.sessionId == state.value.sessionId && peerId in peers &&
                                message.error in setOf(DcSyncError.SPLIT_CONFLICT, DcSyncError.UNSHAREABLE_QUEUE)
                        )
                    ) {
                        _state.value = _state.value.copy(error = message.error ?: DcSyncError.UNAVAILABLE)
                    }
                }

                DcSyncMessageType.ENDED -> {
                    if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId &&
                        message.epoch == state.value.epoch
                    ) {
                        val current = canonical ?: return@enqueue
                        if (message.trackRevision == current.trackRevision &&
                            current.playback.playing &&
                            current.roomRole != DcRoomRole.GUEST &&
                            (current.playback.durationMs <= 0 || targetPosition(current) >= current.playback.durationMs - 750L)
                        ) {
                            advanceNaturally()
                        }
                    }
                }
            }
        }
    }

    private suspend fun sendHello(
        peerId: String,
        mergeId: String? = explicitMergeIds[peerId].takeIf { peerId in requested },
    ) {
        val current = canonical
        val advertised =
            current?.copy(
                playback = current.playback.copy(positionMs = targetPosition(current)),
                anchorTimeMs = monotonicClockMs(),
            )
        val candidate = (advertised?.playback ?: port?.snapshot()?.forWire()) ?: return
        val shareable = candidate.isShareableDeviceConnectState()
        sendChecked(
            peerId,
            DcSyncMessage(
                DcSyncMessageType.HELLO,
                sessionId = advertised?.sessionId,
                coordinatorId = state.value.coordinatorId.takeIf { advertised != null },
                initiates = peerId in requested,
                snapshot = advertised,
                epoch = advertised?.epoch ?: 0L,
                members = advertised?.members.orEmpty(),
                audioOutputIds = advertised?.audioOutputIds.orEmpty(),
                queueStateId = advertised?.queueStateId.orEmpty(),
                lastSharedQueueStateId = lastSharedQueueStateIds[peerId],
                candidate = candidate.takeIf { shareable },
                candidatePlaying = candidate.playing,
                candidateShareable = shareable,
                roomRole = current?.roomRole ?: room?.role ?: DcRoomRole.NONE,
                mergeId = mergeId,
            ),
        )
    }

    private suspend fun handleHello(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val remoteCandidate = message.candidate?.forWire()
        if (message.candidateShareable &&
            (
                remoteCandidate == null || !validDcPlayback(remoteCandidate) ||
                    message.candidatePlaying != remoteCandidate.playing || !remoteCandidate.isShareableDeviceConnectState()
            )
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val advertisedSnapshot = message.snapshot
        if (advertisedSnapshot != null && !validSnapshotEnvelope(message, advertisedSnapshot, requireLocalMember = false)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val remoteCoordinator = message.coordinatorId
        val remoteSession = message.sessionId
        if ((remoteCoordinator == null) != (remoteSession == null) || (remoteSession != null && advertisedSnapshot == null)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (isActive) {
            if (remoteCoordinator != null && remoteSession != null) {
                val explicit = message.initiates || peerId in requested
                val mergeMessage =
                    if (explicit) {
                        val localAttempt = explicitMergeIds[peerId]
                        when {
                            localAttempt == null -> {
                                message
                            }

                            message.initiates && localDeviceId() < peerId -> {
                                message.copy(mergeId = localAttempt)
                            }

                            message.initiates -> {
                                val remoteAttempt = message.mergeId?.takeIf(::validMergeAttemptId) ?: return
                                explicitMergeIds[peerId] = remoteAttempt
                                message
                            }

                            message.mergeId == localAttempt -> {
                                message
                            }

                            else -> {
                                return
                            }
                        }
                    } else {
                        message
                    }
                if (remoteSession == state.value.sessionId) {
                    handleRejoinHello(peerId, mergeMessage)
                } else if (explicit) {
                    beginMerge(peerId, mergeMessage, explicit = true)
                }
                return
            }
            if (!message.initiates && peerId !in requested && peerId !in expectedNewcomers) return
            if (!isFollowing) {
                beginAdmission(peerId, message)
            } else {
                val coordinator = state.value.coordinatorId ?: return
                sendChecked(
                    coordinator,
                    message.copy(
                        type = DcSyncMessageType.INTRODUCE,
                        sessionId = state.value.sessionId,
                        coordinatorId = coordinator,
                        peerId = peerId,
                        epoch = state.value.epoch,
                        members = state.value.members,
                    ),
                )
                sendHello(peerId)
            }
            return
        }
        if (remoteCoordinator != null && remoteSession != null) {
            if (message.initiates || peerId in requested ||
                (desiredCoordinator == remoteCoordinator && desiredSession == remoteSession) ||
                reconnectDeadlines[peerId]?.let { monotonicClockMs() < it } == true
            ) {
                preparePendingJoin(peerId, message)
            }
            return
        }
        if (desiredCoordinator != null) return
        val localInitiated = peerId in requested
        if (!localInitiated && !message.initiates) return
        val localCandidate = port?.snapshot()?.forWire()
        if (localCandidate == null || !validDcPlayback(localCandidate)) {
            sendError(peerId, DcSyncError.UNAVAILABLE)
            return
        }
        val initiatorId =
            when {
                localInitiated && message.initiates -> minOf(localDeviceId(), peerId)
                localInitiated -> localDeviceId()
                else -> peerId
            }
        val localWins =
            when {
                localCandidate.playing != message.candidatePlaying -> localCandidate.playing
                else -> initiatorId == localDeviceId()
            }
        val winnerIsShareable = if (localWins) localCandidate.isShareableDeviceConnectState() else message.candidateShareable
        if (!winnerIsShareable) {
            requested -= peerId
            sendError(peerId, DcSyncError.UNSHAREABLE_QUEUE)
            return
        }
        if (localWins) {
            startCoordinator(localCandidate)
            if (isActive) {
                sendHello(peerId)
                beginAdmission(peerId, message.copy(initiates = false))
            } else {
                sendError(peerId, state.value.error ?: DcSyncError.UNAVAILABLE)
            }
        } else {
            if (remoteCandidate == null) {
                sendError(peerId, DcSyncError.INVALID_MESSAGE)
                return
            }
            sendHello(peerId)
        }
    }

    private fun startCoordinator(playback: DcLocalPlaybackState) {
        if (isActive) return
        lastEndedTrack = -1L
        if (!validDcPlayback(playback) || !playback.isShareableDeviceConnectState()) {
            _state.value = _state.value.copy(error = DcSyncError.INVALID_MESSAGE)
            return
        }
        val id = "${localDeviceId()}:${monotonicClockMs()}:${Random.nextLong().toString(16)}"
        val role = room?.role ?: DcRoomRole.NONE
        val roomBundle = room?.exportResumeBundle()
        val initial =
            DcPlaybackSnapshot(
                sessionId = id,
                revision = 1L,
                queueRevision = 1L,
                trackRevision = 1L,
                playback = if (role == DcRoomRole.NONE) playback else playback.copy(speed = 1f),
                anchorTimeMs = monotonicClockMs(),
                roomRole = role,
                epoch = 1L,
                members = setOf(localDeviceId()),
                audioOutputIds = setOf(localDeviceId()),
                queueStateId = newQueueStateId(),
                roomResumeBundle = roomBundle,
                roomConnectionState = room?.connectionState ?: DcRoomConnectionState.DISCONNECTED,
                roomCode = room?.roomCode ?: roomBundle?.roomCode,
                roomSettings = room?.settings ?: DcRoomSettings(),
            )
        if (!snapshotFitsTransport(initial)) {
            _state.value = _state.value.copy(error = DcSyncError.TOO_LARGE)
            return
        }
        canonical = initial
        followers.clear()
        publishCanonicalState(initial, localDeviceId())
        applyCanonical(canonical ?: return)
        startTicker()
    }

    private suspend fun preparePendingJoin(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val coordinator = message.coordinatorId ?: return
        val session = message.sessionId ?: return
        val snapshot = message.snapshot ?: return
        if (!validSnapshotEnvelope(message, snapshot, requireLocalMember = false) || localDeviceId() in snapshot.members) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val roomBridge = room
        val sameStandbySession =
            if (roomBridge?.busy == true) {
                val localBundle = roomBridge.exportResumeBundle()
                val sharedBundle = snapshot.roomResumeBundle
                roomBridge.role == DcRoomRole.NONE &&
                    roomBridge.connectionState in
                    setOf(DcRoomConnectionState.RECONNECTING, DcRoomConnectionState.ERROR) &&
                    localBundle != null && sharedBundle != null &&
                    localBundle.sessionToken == sharedBundle.sessionToken &&
                    localBundle.roomCode == sharedBundle.roomCode &&
                    localBundle.serverUrl == sharedBundle.serverUrl
            } else {
                false
            }
        if (roomBridge?.busy == true && !sameStandbySession) {
            sendError(peerId, DcSyncError.ROOM_ACTIVE)
            return
        }
        if (!sameStandbySession && roomBridge?.setParticipationAllowed(false) == false) {
            sendError(peerId, DcSyncError.ROOM_ACTIVE)
            return
        }
        val changed = desiredCoordinator != coordinator || desiredSession != session || desiredEpoch != snapshot.epoch
        desiredCoordinator = coordinator
        desiredSession = session
        desiredEpoch = snapshot.epoch
        introductionPeer = peerId
        pendingJoinMembers = (snapshot.members + coordinator).filterTo(mutableSetOf()) { it != localDeviceId() }
        if (changed) {
            pendingJoinSent = false
            pendingJoinAuthorized = false
            admissionJob?.cancel()
            admissionJob =
                scope.launch {
                    delay(pairingTimeoutMs.milliseconds)
                    enqueue {
                        if (!isActive && desiredSession == session && desiredCoordinator == coordinator) {
                            abandonPendingJoin()
                            _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
                        }
                    }
                }
        }
        if (changed && message.type == DcSyncMessageType.HELLO && message.initiates) sendHello(peerId)
        if (message.type == DcSyncMessageType.INTRODUCE && peerId == coordinator) pendingJoinAuthorized = true
        pendingJoinMembers.forEach { member -> if (member !in peers) connect(member) }
        tryReadyPendingJoin()
    }

    private suspend fun tryReadyPendingJoin() {
        val coordinator = desiredCoordinator ?: return
        val session = desiredSession ?: return
        val epoch = desiredEpoch ?: return
        if (!pendingJoinAuthorized || pendingJoinSent || !pendingJoinMembers.all { it in peers }) return
        val joined =
            send(
                coordinator,
                DcSyncMessage(
                    type = DcSyncMessageType.JOIN,
                    sessionId = session,
                    coordinatorId = coordinator,
                    peerId = localDeviceId(),
                    epoch = epoch,
                    members = pendingJoinMembers + localDeviceId(),
                ),
            )
        if (joined) pendingJoinSent = true else _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
    }

    private suspend fun handleJoin(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (isFollowing || !isActive || message.sessionId != state.value.sessionId || message.epoch != state.value.epoch) {
            sendError(peerId, DcSyncError.CONFLICT)
            return
        }
        val admission = pendingAdmission
        if (admission != null && message.epoch == admission.epoch && message.peerId == admission.newcomerId) {
            val validReady =
                if (peerId == admission.newcomerId) {
                    message.members == admission.requiredMembers + admission.newcomerId
                } else {
                    peerId in admission.requiredMembers && message.members == admission.requiredMembers
                }
            if (!validReady) return
            admission.readyMembers += peerId
            commitAdmissionIfReady()
            return
        }
        val current = canonical ?: return
        if (peerId in followers && message.peerId == peerId && message.members == current.members &&
            message.queueStateId == current.queueStateId
        ) {
            lastSharedQueueStateIds[peerId] = current.queueStateId
            return
        }
        sendError(peerId, DcSyncError.CONFLICT)
    }

    private suspend fun beginAdmission(
        newcomerId: String,
        message: DcSyncMessage,
    ) {
        val current = canonical ?: return
        if (isFollowing || newcomerId in current.members) {
            sendHello(newcomerId)
            return
        }
        val candidate = message.candidate?.forWire()
        val newcomerWins =
            when {
                current.playback.playing != message.candidatePlaying -> message.candidatePlaying
                else -> message.initiates
            }
        if ((newcomerWins && !message.candidateShareable) || (!newcomerWins && !current.playback.isShareableDeviceConnectState())) {
            sendError(newcomerId, DcSyncError.UNSHAREABLE_QUEUE)
            requested -= newcomerId
            return
        }
        val existing = pendingAdmission
        if (existing != null && existing.newcomerId != newcomerId) {
            sendError(newcomerId, DcSyncError.CONFLICT)
            return
        }
        if (existing == null) {
            val required = current.members
            pendingAdmission =
                PendingAdmission(
                    newcomerId = newcomerId,
                    requiredMembers = required,
                    candidate = candidate ?: current.playback,
                    candidateReceivedAtMs = monotonicClockMs(),
                    newcomerWins = newcomerWins,
                    readyMembers = mutableSetOf<String>().apply { if (newcomerId in peers) add(localDeviceId()) },
                    epoch = current.epoch,
                )
            expectedNewcomers += newcomerId
            admissionJob?.cancel()
            admissionJob =
                scope.launch {
                    delay(pairingTimeoutMs.milliseconds)
                    enqueue {
                        if (pendingAdmission?.newcomerId == newcomerId) rejectAdmission(DcSyncError.UNAVAILABLE)
                    }
                }
            (required - localDeviceId()).forEach { sendAdmissionIntroduction(it, newcomerId, current) }
            if (newcomerId in peers) sendAdmissionIntroduction(newcomerId, newcomerId, current) else connect(newcomerId)
        }
        commitAdmissionIfReady()
    }

    private suspend fun sendAdmissionIntroduction(
        targetId: String,
        newcomerId: String,
        snapshot: DcPlaybackSnapshot,
    ) = sendChecked(
        targetId,
        DcSyncMessage(
            type = DcSyncMessageType.INTRODUCE,
            sessionId = snapshot.sessionId,
            coordinatorId = localDeviceId(),
            peerId = newcomerId,
            snapshot = snapshot,
            epoch = snapshot.epoch,
            members = snapshot.members,
            audioOutputIds = snapshot.audioOutputIds,
            queueStateId = snapshot.queueStateId,
        ),
    )

    private suspend fun handleIntroduction(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val newcomer = message.peerId?.takeIf(String::isNotBlank) ?: return
        if (!isActive && newcomer == localDeviceId()) {
            if (peerId == desiredCoordinator && message.coordinatorId == desiredCoordinator &&
                message.sessionId == desiredSession && message.epoch == desiredEpoch
            ) {
                preparePendingJoin(peerId, message)
            }
            return
        }
        if (newcomer == localDeviceId()) return
        if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId && message.epoch == state.value.epoch) {
            beginAdmission(newcomer, message)
            return
        }
        if (peerId != state.value.coordinatorId && peerId != desiredCoordinator) return
        if ((isActive && message.epoch != state.value.epoch) || (!isActive && message.epoch != desiredEpoch)) return
        message.snapshot?.let { snapshot ->
            if (!validSnapshotEnvelope(message, snapshot, requireLocalMember = isActive)) {
                sendError(peerId, DcSyncError.INVALID_MESSAGE)
                return
            }
        }
        expectedNewcomers += newcomer
        if (!isActive && message.sessionId != null && message.coordinatorId != null) preparePendingJoin(peerId, message)
        if (newcomer !in peers && newcomer != localDeviceId()) connect(newcomer)
        noteAdmissionLink(newcomer)
    }

    private suspend fun noteAdmissionLink(peerId: String) {
        val admission = pendingAdmission
        if (admission != null && peerId == admission.newcomerId) {
            admission.readyMembers += localDeviceId()
            sendAdmissionIntroduction(peerId, peerId, canonical ?: return)
            commitAdmissionIfReady()
        }
        if (peerId in expectedNewcomers && isFollowing) {
            sendChecked(
                state.value.coordinatorId ?: return,
                activeMessage(DcSyncMessageType.JOIN, peerId = peerId),
            )
        }
        tryReadyPendingJoin()
        sendPendingMergeProposal(peerId)
        tryReadyPendingMerge()
    }

    private suspend fun commitAdmissionIfReady() {
        val admission = pendingAdmission ?: return
        val all = admission.requiredMembers + admission.newcomerId
        if (!admission.readyMembers.containsAll(all)) return
        val current = canonical ?: return
        val playback =
            if (admission.newcomerWins) {
                admission.candidate.copy(positionMs = positionAfterReceipt(admission.candidate, admission.candidateReceivedAtMs))
            } else {
                current.playback.copy(positionMs = targetPosition(current))
            }
        val queueChanged = !sameDcQueue(current.playback.queue, playback.queue)
        val roomBundle = room?.exportResumeBundle() ?: current.roomResumeBundle
        val updated =
            current.copy(
                revision = current.revision + 1L,
                queueRevision = current.queueRevision + if (queueChanged) 1L else 0L,
                trackRevision = current.trackRevision + if (queueChanged) 1L else 0L,
                playback = playback,
                anchorTimeMs = monotonicClockMs(),
                members = all,
                audioOutputIds = if (admission.newcomerWins) setOf(admission.newcomerId) else current.audioOutputIds,
                queueStateId = if (queueChanged) newQueueStateId() else current.queueStateId,
                roomResumeBundle = roomBundle,
                roomConnectionState = room?.connectionState ?: current.roomConnectionState,
                roomCode = room?.roomCode ?: roomBundle?.roomCode,
            )
        if (!snapshotFitsTransport(updated)) {
            rejectAdmission(DcSyncError.TOO_LARGE)
            return
        }
        canonical = updated
        followers.clear()
        followers += all - localDeviceId()
        requested -= admission.newcomerId
        expectedNewcomers -= admission.newcomerId
        admissionJob?.cancel()
        admissionJob = null
        pendingAdmission = null
        publishCanonicalState(updated, localDeviceId())
        applyCanonical(updated)
        broadcastSnapshot()
    }

    private suspend fun rejectAdmission(error: DcSyncError) {
        val admission = pendingAdmission ?: return
        val newcomer = admission.newcomerId
        pendingAdmission = null
        admissionJob?.cancel()
        admissionJob = null
        expectedNewcomers -= newcomer
        requested -= newcomer
        val cancellation = activeMessage(DcSyncMessageType.ERROR, peerId = newcomer).copy(error = error)
        (admission.requiredMembers - localDeviceId()).forEach { if (it in peers) sendChecked(it, cancellation) }
        sendError(newcomer, error)
    }

    private fun clearPendingAdmission() {
        admissionJob?.cancel()
        admissionJob = null
        pendingAdmission = null
        expectedNewcomers.clear()
    }

    private suspend fun receiveSnapshot(
        peerId: String,
        message: DcSyncMessage,
        snapshot: DcPlaybackSnapshot,
        coordinatorTransition: Boolean = false,
    ): Boolean {
        val announcedCoordinator = message.coordinatorId ?: return false
        val current = canonical
        val reachable = current?.members.orEmpty().filterTo(mutableSetOf()) { it == localDeviceId() || it in peers }
        val expectedCurrentCoordinator =
            isActive && peerId == state.value.coordinatorId && announcedCoordinator == state.value.coordinatorId
        val expectedElection =
            isActive && current != null && state.value.coordinatorId !in peers && peerId == announcedCoordinator &&
                peerId == reachable.minOrNull() && snapshot.epoch > current.epoch
        val expectedTransition = coordinatorTransition && isActive && peerId == state.value.coordinatorId
        val expectedJoin =
            !isActive && snapshot.sessionId == desiredSession && announcedCoordinator == desiredCoordinator && peerId == desiredCoordinator
        val merge = pendingMerge
        val expectedMerge =
            merge != null && peerId == merge.elected && announcedCoordinator == merge.elected &&
                snapshot.members == merge.union && snapshot.epoch == merge.epoch
        if (!expectedCurrentCoordinator && !expectedElection && !expectedTransition && !expectedJoin && !expectedMerge) return false
        if (!validSnapshotEnvelope(message, snapshot, requireLocalMember = true)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return false
        }
        if (current != null && snapshot.epoch < current.epoch) return false
        if (current != null &&
            snapshot.epoch == current.epoch &&
            (
                snapshot.revision < current.revision || snapshot.queueRevision < current.queueRevision ||
                    snapshot.trackRevision < current.trackRevision
            )
        ) {
            return false
        }
        if (current != null && snapshot.epoch == current.epoch && snapshot.queueRevision == current.queueRevision &&
            (
                !sameDcQueue(snapshot.playback.queue, current.playback.queue) ||
                    (
                        snapshot.trackRevision == current.trackRevision &&
                            snapshot.playback.queue.currentIndex != current.playback.queue.currentIndex
                    )
            )
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return false
        }
        val awaitedCoordinatorSnapshot = awaitingCoordinatorSnapshotFrom == peerId && announcedCoordinator == peerId
        if (!awaitedCoordinatorSnapshot && current != null && snapshot.epoch == current.epoch && snapshot.revision == current.revision &&
            snapshot.anchorTimeMs < current.anchorTimeMs
        ) {
            return false
        }
        if (awaitedCoordinatorSnapshot) awaitingCoordinatorSnapshotFrom = null
        if (current != snapshot) {
            canonical = snapshot
            followers.clear()
            if (announcedCoordinator == localDeviceId()) followers += snapshot.members - localDeviceId()
            clearPendingAdmission()
            desiredCoordinator = null
            desiredSession = null
            desiredEpoch = null
            introductionPeer = null
            pendingJoinMembers = emptySet()
            pendingJoinSent = false
            pendingJoinAuthorized = false
            expectedNewcomers.clear()
            snapshot.members.filter { it != localDeviceId() }.forEach { lastSharedQueueStateIds[it] = snapshot.queueStateId }
            clearPendingMerge(keepConflict = !expectedMerge)
            publishCanonicalState(snapshot, announcedCoordinator, clearConflict = expectedMerge)
            if (announcedCoordinator == localDeviceId()) {
                room?.setParticipationAllowed(true)
            } else if (room?.setParticipationAllowed(false) == false) {
                room?.detachForHandoff()
                room?.setParticipationAllowed(false)
            }
            snapshot.members.forEach(::cancelReconnect)
            applyCanonical(snapshot)
            startTicker()
        }
        if (announcedCoordinator != localDeviceId()) {
            if (announcedCoordinator in peers) {
                sendChecked(
                    announcedCoordinator,
                    activeMessage(DcSyncMessageType.JOIN, peerId = localDeviceId()).copy(
                        members = snapshot.members,
                        queueStateId = snapshot.queueStateId,
                    ),
                )
                pingCoordinator()
            }
        } else {
            startRoomHandoff(snapshot.roomResumeBundle)
        }
        return true
    }

    private suspend fun receiveUpdate(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (!isFollowing || peerId != state.value.coordinatorId ||
            message.sessionId != state.value.sessionId ||
            message.epoch != state.value.epoch
        ) {
            return
        }
        val current =
            canonical ?: run {
                requestSnapshot(peerId)
                return
            }
        if (message.revision < current.revision) return
        if (message.revision == current.revision && message.timestampMs < current.anchorTimeMs) return
        if (message.queueRevision != current.queueRevision || message.trackRevision != current.trackRevision ||
            message.index != current.playback.queue.currentIndex
        ) {
            requestSnapshot(peerId)
            return
        }
        val playback =
            current.playback.copy(
                positionMs = message.positionMs,
                durationMs = message.durationMs,
                playing = message.playing,
                speed = message.speed,
                repeatMode = message.repeatMode,
            )
        val hasRoomState = message.roomConnectionState != null
        if (hasRoomState && !validRoomState(message.roomCode, message.roomResumeBundle)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (message.timestampMs <= 0 || !validDcPlayback(playback)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val updated =
            current.copy(
                revision = message.revision,
                playback = playback,
                anchorTimeMs = message.timestampMs,
                roomRole = message.roomRole,
                roomConnectionState = message.roomConnectionState ?: current.roomConnectionState,
                roomCode = if (hasRoomState) message.roomCode else current.roomCode,
                roomResumeBundle = if (hasRoomState) message.roomResumeBundle else current.roomResumeBundle,
                roomSettings = message.roomSettings ?: current.roomSettings,
            )
        canonical = updated
        _state.value =
            _state.value.copy(
                roomRole = updated.roomRole,
                roomConnectionState = updated.roomConnectionState,
                roomCode = updated.roomCode,
                roomSettings = updated.roomSettings,
            )
        if (message.seek || current.playback.playing != playback.playing || current.playback.speed != playback.speed ||
            current.playback.repeatMode != playback.repeatMode || current.revision != message.revision ||
            room?.settings != updated.roomSettings
        ) {
            applyCanonical(updated, seek = message.seek)
        } else if (applyJob?.isActive != true) {
            correctPosition(updated)
        }
    }

    private suspend fun requestSnapshot(peerId: String) = sendChecked(peerId, activeMessage(DcSyncMessageType.RESYNC))

    private suspend fun handleCommand(
        sender: String,
        command: DcPlaybackCommand,
        expectedQueue: Long,
    ) {
        updateRoomRole()
        val current = canonical ?: return
        if (command.action == DcPlaybackAction.SET_AUDIO_OUTPUT) {
            updateAudioOutput(sender, command)
            return
        }
        if (command.action == DcPlaybackAction.SET_ROOM_SETTING) {
            updateRoomSetting(sender, command, current)
            return
        }
        if (command.action in ROOM_ACTIONS) {
            handleRoomCommand(sender, command, current)
            return
        }
        if (command.action == DcPlaybackAction.SUGGEST) {
            val suggestion = command.songs.singleOrNull()
            if (current.roomRole == DcRoomRole.GUEST && suggestion != null && validDcSong(suggestion)) {
                room?.suggest(suggestion)
            } else {
                commandError(sender, DcSyncError.NOT_ALLOWED)
            }
            return
        }
        if (!canControl || (current.roomRole != DcRoomRole.NONE && command.action == DcPlaybackAction.SPEED && command.speed != 1f)) {
            commandError(sender, DcSyncError.NOT_ALLOWED)
            return
        }
        if ((command.isQueueIndexed() && expectedQueue != current.queueRevision) ||
            (command.action == DcPlaybackAction.REPLACE_CURRENT && command.expectedTrackRevision != current.trackRevision)
        ) {
            commandError(sender, DcSyncError.STALE_QUEUE)
            if (sender != localDeviceId()) sendSnapshot(sender)
            return
        }
        val base = current.playback.copy(positionMs = targetPosition(current))
        val change =
            reduceDcPlayback(base, command) ?: run {
                commandError(sender, DcSyncError.INVALID_MESSAGE)
                return
            }
        var playback = change.playback.forWire()
        if (!validDcPlayback(playback)) {
            commandError(sender, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (!playback.isShareableDeviceConnectState()) {
            commandError(sender, DcSyncError.UNSHAREABLE_QUEUE)
            return
        }
        // Listen Together has pause and upcoming-queue messages, but no empty-current-track command.
        if (current.roomRole == DcRoomRole.HOST && command.action == DcPlaybackAction.CLEAR) {
            val song = base.queue.displayedItems.getOrNull(base.queue.currentIndex)
            if (song != null) {
                playback =
                    base.copy(
                        queue =
                            base.queue.copy(
                                displayedItems = listOf(song),
                                originalItems = listOf(song),
                                currentIndex = 0,
                                isShuffled = false,
                                originalIndices = listOf(0),
                            ),
                        playing = false,
                    )
            }
        }
        val queueChanged = !sameDcQueue(current.playback.queue, playback.queue)
        val updated =
            current.copy(
                revision = current.revision + 1,
                queueRevision = current.queueRevision + if (queueChanged) 1 else 0,
                trackRevision = current.trackRevision + if (change.trackChanged) 1 else 0,
                playback = playback,
                anchorTimeMs = monotonicClockMs(),
                queueStateId = if (queueChanged) newQueueStateId() else current.queueStateId,
            )
        if (!snapshotFitsTransport(updated)) {
            commandError(sender, DcSyncError.TOO_LARGE)
            return
        }
        canonical = updated
        publishCanonicalState(updated, localDeviceId())
        applyCanonical(
            updated,
            publishToRoom = true,
            seek =
                change.trackChanged || command.action in setOf(DcPlaybackAction.SEEK, DcPlaybackAction.PREVIOUS),
        )
        if (queueChanged || change.trackChanged) {
            broadcastSnapshot()
        } else {
            broadcastUpdate(seek = command.action in setOf(DcPlaybackAction.SEEK, DcPlaybackAction.PREVIOUS))
        }
    }

    private suspend fun handleRoomCommand(
        sender: String,
        command: DcPlaybackCommand,
        current: DcPlaybackSnapshot,
    ) {
        val bridge = room
        val accepted =
            when (command.action) {
                DcPlaybackAction.CREATE_ROOM -> {
                    val username = command.username?.trim().orEmpty()
                    val serverUrl = command.serverUrl?.trim().orEmpty()
                    current.roomRole == DcRoomRole.NONE && bridge?.busy != true && validRoomUsername(username) &&
                        validRoomServerUrl(serverUrl) && bridge?.createRoom(username, serverUrl) == true
                }

                DcPlaybackAction.JOIN_ROOM -> {
                    val code =
                        command.roomCode
                            ?.trim()
                            ?.uppercase()
                            .orEmpty()
                    val username = command.username?.trim().orEmpty()
                    val serverUrl = command.serverUrl?.trim().orEmpty()
                    current.roomRole == DcRoomRole.NONE && bridge?.busy != true && validRoomCode(code) &&
                        validRoomUsername(username) && validRoomServerUrl(serverUrl) &&
                        bridge?.joinRoom(code, username, serverUrl) == true
                }

                DcPlaybackAction.LEAVE_ROOM -> {
                    bridge?.busy == true && bridge.leaveRoom()
                }

                else -> {
                    false
                }
            }
        if (!accepted) {
            commandError(
                sender,
                if (command.action != DcPlaybackAction.LEAVE_ROOM && (current.roomRole != DcRoomRole.NONE || bridge?.busy == true)) {
                    DcSyncError.ROOM_ACTIVE
                } else {
                    DcSyncError.NOT_ALLOWED
                },
            )
            return
        }
        updateRoomRole()
    }

    private suspend fun updateRoomSetting(
        sender: String,
        command: DcPlaybackCommand,
        current: DcPlaybackSnapshot,
    ) {
        val setting = command.roomSetting
        val enabled = command.enabled
        if (setting == null || enabled == null) {
            commandError(sender, DcSyncError.INVALID_MESSAGE)
            return
        }
        val updated =
            when (setting) {
                DcRoomSetting.AUTO_APPROVE_JOINS -> current.roomSettings.copy(autoApproveJoins = enabled)
                DcRoomSetting.AUTO_APPROVE_SUGGESTIONS -> current.roomSettings.copy(autoApproveSuggestions = enabled)
                DcRoomSetting.SYNC_HOST_VOLUME -> current.roomSettings.copy(syncHostVolume = enabled)
            }
        if (updated == current.roomSettings) return
        if (room?.applySettings(updated) != true) {
            commandError(sender, DcSyncError.NOT_ALLOWED)
            return
        }
        updateRoomRole()
    }

    private suspend fun commandError(
        sender: String,
        error: DcSyncError,
    ) {
        if (sender == localDeviceId()) _state.value = _state.value.copy(error = error) else sendError(sender, error)
    }

    private suspend fun updateAudioOutput(
        sender: String,
        command: DcPlaybackCommand,
    ) {
        val current = canonical ?: return
        val target = command.deviceId
        val enabled = command.enabled
        if (target == null || enabled == null || target !in current.members) {
            commandError(sender, DcSyncError.INVALID_MESSAGE)
            return
        }
        val outputs = if (enabled) current.audioOutputIds + target else current.audioOutputIds - target
        if (outputs.isEmpty()) {
            commandError(sender, DcSyncError.FINAL_OUTPUT_REQUIRED)
            return
        }
        if (outputs == current.audioOutputIds) return
        val updated =
            current.copy(
                revision = current.revision + 1L,
                audioOutputIds = outputs,
                anchorTimeMs = monotonicClockMs(),
                playback = current.playback.copy(positionMs = targetPosition(current)),
            )
        canonical = updated
        publishCanonicalState(updated, localDeviceId())
        port?.setAudioOutputEnabled(localDeviceId() in outputs)
        broadcastSnapshot()
    }

    private suspend fun sendError(
        peerId: String,
        error: DcSyncError,
    ) {
        _state.value = _state.value.copy(error = error)
        send(
            peerId,
            DcSyncMessage(
                DcSyncMessageType.ERROR,
                sessionId = state.value.sessionId,
                coordinatorId = state.value.coordinatorId,
                epoch = state.value.epoch,
                error = error,
            ),
        )
    }

    private fun applyCanonical(
        snapshot: DcPlaybackSnapshot,
        publishToRoom: Boolean = false,
        seek: Boolean = false,
    ) {
        if (room?.settings != snapshot.roomSettings) room?.applySettings(snapshot.roomSettings)
        val playback = port ?: return
        cancelApply()
        val generation = applyGeneration
        applying = true
        applyJob =
            scope.launch {
                try {
                    playback.setAudioOutputEnabled(localDeviceId() in snapshot.audioOutputIds)
                    playback.apply(snapshot, targetPosition(snapshot)) { generation == applyGeneration && port === playback }
                    if (generation != applyGeneration) return@launch
                    if (seek) playback.seekTo(targetPosition(canonical ?: snapshot))
                    correctPosition(canonical ?: snapshot)
                    if (publishToRoom &&
                        !isFollowing
                    ) {
                        room?.publishPlaybackChange(
                            snapshot.trackRevision != lastRoomTrackRevision,
                            if (seek) {
                                targetPosition(canonical ?: snapshot)
                            } else {
                                null
                            },
                        )
                    }
                    lastRoomTrackRevision = snapshot.trackRevision
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    reportError(DcSyncError.UNAVAILABLE)
                } finally {
                    if (generation == applyGeneration) applying = false
                }
            }
    }

    private var lastRoomTrackRevision = -1L

    private fun cancelApply() {
        applyGeneration++
        applying = false
        applyJob?.cancel()
        applyJob = null
        driftJob?.cancel()
        driftJob = null
    }

    private fun targetPosition(snapshot: DcPlaybackSnapshot): Long {
        val playback = snapshot.playback
        val now = if (isFollowing) clock.serverTimeNow() else monotonicClockMs()
        val elapsed = if (playback.playing && now != null) (now - snapshot.anchorTimeMs).coerceAtLeast(0) else 0L
        return (playback.positionMs + (elapsed * playback.speed).toLong()).coerceIn(
            0L,
            playback.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE,
        )
    }

    private suspend fun correctPosition(snapshot: DcPlaybackSnapshot) {
        val playback = port ?: return
        if (!isFollowing) return
        val local = playback.snapshot()
        if (!local.ready || (snapshot.playback.playing && !local.playing)) return
        val target = targetPosition(snapshot)
        val baseSpeed = snapshot.playback.speed
        val correction = driftCorrection(local.positionMs, target, snapshot.playback.playing, !isFollowing || clock.serverTimeNow() != null)
        when (correction) {
            DriftCorrection.None -> {
                if (driftJob?.isActive == true) {
                    driftJob?.cancel()
                    driftJob = null
                    playback.setSpeed(baseSpeed)
                }
            }

            is DriftCorrection.Seek -> {
                driftJob?.cancel()
                driftJob = null
                playback.setSpeed(baseSpeed)
                playback.seekTo(correction.positionMs)
            }

            is DriftCorrection.Soft -> {
                if (driftJob?.isActive != true) {
                    val generation = applyGeneration
                    driftJob =
                        scope.launch {
                            playback.setSpeed((baseSpeed + correction.speed - 1f).coerceIn(0.5f, 2f))
                            delay(correction.durationMs.milliseconds)
                            if (generation == applyGeneration) playback.setSpeed(canonical?.playback?.speed ?: baseSpeed)
                        }
                }
            }
        }
        if (local.playing != snapshot.playback.playing) playback.setPlaying(snapshot.playback.playing)
    }

    private fun startTicker() {
        if (tickJob?.isActive == true) return
        tickJob =
            scope.launch {
                while (true) {
                    delay(1_000L.milliseconds)
                    enqueue {
                        if (!isActive) return@enqueue
                        if (isFollowing) {
                            pingCoordinator()
                            if (applyJob?.isActive != true) canonical?.let { correctPosition(it) }
                        } else {
                            updateRoomRole()
                            if (applyJob?.isActive != true) observeLocal(false)
                            val current = canonical
                            if (current != null && current.roomRole == DcRoomRole.NONE && current.playback.playing &&
                                current.playback.durationMs > 0 &&
                                targetPosition(current) >= current.playback.durationMs &&
                                port?.snapshot()?.ready == false
                            ) {
                                advanceNaturally()
                            }
                            broadcastUpdate()
                        }
                    }
                }
            }
    }

    private suspend fun pingCoordinator() {
        val host = state.value.coordinatorId ?: return
        lastPingAt = monotonicClockMs()
        sendChecked(host, activeMessage(DcSyncMessageType.PING, timestampMs = lastPingAt))
    }

    private suspend fun observeLocal(forceTrackChanged: Boolean) {
        val current = canonical ?: return
        val local = port?.snapshot()?.forWire() ?: return
        if (!validDcPlayback(local)) return
        val queueChanged = !sameDcQueue(current.playback.queue, local.queue)
        val trackChanged =
            forceTrackChanged || current.playback.queue.currentIndex != local.queue.currentIndex ||
                current.playback.queue.displayedItems
                    .getOrNull(current.playback.queue.currentIndex)
                    ?.id !=
                local.queue.displayedItems
                    .getOrNull(local.queue.currentIndex)
                    ?.id
        if ((queueChanged || trackChanged) && !local.isShareableDeviceConnectState()) {
            _state.value = _state.value.copy(error = DcSyncError.UNSHAREABLE_QUEUE)
            applyCanonical(current)
            return
        }
        val role = room?.role ?: DcRoomRole.NONE
        // The room supplies its own timing; standalone buffering must not reset the group timeline.
        val externalRoom = role != DcRoomRole.NONE
        val reportingChanged = local.scrobbleSession != current.playback.scrobbleSession
        val changed =
            queueChanged || trackChanged || reportingChanged || local.repeatMode != current.playback.repeatMode ||
                local.title != current.playback.title ||
                (externalRoom && local.playing != current.playback.playing)
        if (!changed && !externalRoom) {
            if (local.durationMs > 0 &&
                local.durationMs != current.playback.durationMs
            ) {
                canonical =
                    current.copy(playback = current.playback.copy(durationMs = local.durationMs))
            }
            return
        }
        val playback =
            if (externalRoom || trackChanged) {
                local.copy(speed = if (externalRoom) 1f else local.speed)
            } else {
                local.copy(positionMs = targetPosition(current), playing = current.playback.playing, speed = current.playback.speed)
            }
        val roomBundle = room?.exportResumeBundle()
        val updated =
            current.copy(
                playback = playback,
                anchorTimeMs = monotonicClockMs(),
                revision =
                    current.revision + if (changed) 1 else 0,
                queueRevision = current.queueRevision + if (queueChanged) 1 else 0,
                trackRevision =
                    current.trackRevision + if (trackChanged) 1 else 0,
                roomRole = role,
                queueStateId = if (queueChanged) newQueueStateId() else current.queueStateId,
                roomResumeBundle = roomBundle,
                roomConnectionState = room?.connectionState ?: DcRoomConnectionState.DISCONNECTED,
                roomCode = room?.roomCode ?: roomBundle?.roomCode,
            )
        if (!snapshotFitsTransport(updated)) {
            _state.value = _state.value.copy(error = DcSyncError.TOO_LARGE)
            applyCanonical(current)
            return
        }
        canonical = updated
        publishCanonicalState(updated, localDeviceId())
        port?.acknowledge(updated)
        if (queueChanged || trackChanged || reportingChanged) {
            broadcastSnapshot()
        } else if (changed) {
            broadcastUpdate()
        }
    }

    private suspend fun updateRoomRole() {
        if (isFollowing) {
            canonical?.let { if (room?.settings != it.roomSettings) room?.applySettings(it.roomSettings) }
            return
        }
        val role = room?.role ?: DcRoomRole.NONE
        val bundle = room?.exportResumeBundle()
        val connectionState = room?.connectionState ?: DcRoomConnectionState.DISCONNECTED
        val roomCode = room?.roomCode ?: bundle?.roomCode
        val roomSettings = room?.settings ?: DcRoomSettings()
        if (role == state.value.roomRole &&
            connectionState == state.value.roomConnectionState && roomCode == state.value.roomCode &&
            roomSettings == canonical?.roomSettings &&
            bundle?.copy(sessionAgeMs = 0L) == canonical?.roomResumeBundle?.copy(sessionAgeMs = 0L)
        ) {
            return
        }
        _state.value = _state.value.copy(roomRole = role)
        canonical?.let { current ->
            val speed = if (role == DcRoomRole.NONE) room?.preferredSpeed ?: current.playback.speed else 1f
            val position = targetPosition(current)
            val updated =
                current.copy(
                    roomRole = role,
                    revision = current.revision + 1,
                    anchorTimeMs = monotonicClockMs(),
                    playback = current.playback.copy(positionMs = position, speed = speed),
                    roomResumeBundle = bundle,
                    roomConnectionState = connectionState,
                    roomCode = roomCode,
                    roomSettings = roomSettings,
                )
            canonical = updated
            publishCanonicalState(updated, localDeviceId())
            port?.acknowledge(updated)
            port?.setSpeed(speed)
        }
        if (role == DcRoomRole.GUEST) cancelApply()
        broadcastSnapshot()
    }

    private suspend fun advanceNaturally(allowExtend: Boolean = true) {
        val current = canonical ?: return
        if (current.roomRole == DcRoomRole.GUEST) return
        if (allowExtend && !current.playback.finite && current.playback.repeatMode == DcRepeatMode.OFF &&
            current.playback.queue.currentIndex == current.playback.queue.displayedItems.lastIndex
        ) {
            if (extendJob?.isActive == true) return
            val playback = port ?: return
            extendJob =
                scope.launch {
                    val extended =
                        playback.extendQueue {
                            canonical?.sessionId == current.sessionId &&
                                canonical?.revision == current.revision
                        }
                    enqueue {
                        val latest = canonical ?: return@enqueue
                        if (latest.sessionId != current.sessionId || latest.trackRevision != current.trackRevision ||
                            !latest.playback.playing ||
                            (latest.playback.durationMs > 0 && targetPosition(latest) < latest.playback.durationMs - 750L)
                        ) {
                            return@enqueue
                        }
                        if (extended != null) observeLocal(false)
                        advanceNaturally(allowExtend = false)
                    }
                }
            return
        }
        val command =
            if (current.playback.repeatMode ==
                DcRepeatMode.ONE
            ) {
                DcPlaybackCommand(DcPlaybackAction.SELECT, index = current.playback.queue.currentIndex)
            } else {
                DcPlaybackCommand(DcPlaybackAction.NEXT)
            }
        handleCommand(localDeviceId(), command, current.queueRevision)
    }

    private suspend fun sendSnapshot(peerId: String) {
        val current = canonical ?: return
        sendChecked(
            peerId,
            DcSyncMessage(
                type = DcSyncMessageType.STATE,
                sessionId = current.sessionId,
                coordinatorId = state.value.coordinatorId,
                snapshot = current,
                epoch = current.epoch,
                members = current.members,
                audioOutputIds = current.audioOutputIds,
                queueStateId = current.queueStateId,
            ),
        )
    }

    private fun snapshotFitsTransport(snapshot: DcPlaybackSnapshot): Boolean {
        val coordinator =
            state.value.coordinatorId?.takeIf { it in snapshot.members } ?: localDeviceId().takeIf { it in snapshot.members }
                ?: snapshot.members.minOrNull()
        return DcJson
            .encodeToString(
                DcSyncMessage(
                    DcSyncMessageType.STATE,
                    sessionId = snapshot.sessionId,
                    coordinatorId = coordinator,
                    snapshot = snapshot,
                    epoch = snapshot.epoch,
                    members = snapshot.members,
                    audioOutputIds = snapshot.audioOutputIds,
                    queueStateId = snapshot.queueStateId,
                ),
            ).encodeToByteArray()
            .size <= DEVICE_CONNECT_MAX_PLAYBACK_BYTES
    }

    private fun validSnapshotEnvelope(
        message: DcSyncMessage,
        snapshot: DcPlaybackSnapshot,
        requireLocalMember: Boolean,
    ): Boolean {
        val coordinator = message.coordinatorId ?: return false
        val bundle = snapshot.roomResumeBundle
        return message.sessionId == snapshot.sessionId && message.epoch == snapshot.epoch &&
            message.members == snapshot.members && message.audioOutputIds == snapshot.audioOutputIds &&
            message.queueStateId == snapshot.queueStateId && snapshot.sessionId.isNotBlank() &&
            snapshot.revision > 0 && snapshot.queueRevision > 0 && snapshot.trackRevision > 0 && snapshot.anchorTimeMs > 0 &&
            snapshot.epoch > 0 && snapshot.queueStateId.isNotBlank() && snapshot.members.isNotEmpty() &&
            snapshot.members.all(String::isNotBlank) && (!requireLocalMember || localDeviceId() in snapshot.members) &&
            coordinator in snapshot.members && snapshot.audioOutputIds.isNotEmpty() &&
            snapshot.members.containsAll(snapshot.audioOutputIds) && validDcPlayback(snapshot.playback) &&
            snapshot.playback.isShareableDeviceConnectState() &&
            validRoomState(snapshot.roomCode, bundle)
    }

    private fun validRoomState(
        roomCode: String?,
        bundle: DcRoomResumeBundle?,
    ): Boolean =
        roomCode?.isNotBlank() != false &&
            (
                bundle == null || (
                    roomCode == bundle.roomCode && bundle.sessionToken.isNotBlank() && bundle.roomCode.isNotBlank() &&
                        bundle.username.isNotBlank() && validRoomServerUrl(bundle.serverUrl.trim()) &&
                        bundle.sessionAgeMs >= 0L
                )
            )

    private suspend fun broadcastSnapshot() {
        followers.toList().forEach {
            if (it in peers) {
                sendSnapshot(it)
            }
        }
    }

    private suspend fun broadcastUpdate(seek: Boolean = false) {
        val current = canonical ?: return
        val message =
            DcSyncMessage(
                DcSyncMessageType.UPDATE,
                sessionId = current.sessionId,
                revision = current.revision,
                queueRevision = current.queueRevision,
                trackRevision = current.trackRevision,
                index = current.playback.queue.currentIndex,
                positionMs = current.playback.positionMs,
                durationMs = current.playback.durationMs,
                playing = current.playback.playing,
                speed = current.playback.speed,
                repeatMode = current.playback.repeatMode,
                seek = seek,
                timestampMs = current.anchorTimeMs,
                roomRole = current.roomRole,
                roomConnectionState = current.roomConnectionState,
                roomCode = current.roomCode,
                roomResumeBundle = current.roomResumeBundle,
                roomSettings = current.roomSettings,
                epoch = current.epoch,
                members = current.members,
                audioOutputIds = current.audioOutputIds,
                queueStateId = current.queueStateId,
            )
        followers.toList().forEach { if (it in peers) sendChecked(it, message) }
    }

    private fun activeMessage(
        type: DcSyncMessageType,
        peerId: String? = null,
        command: DcPlaybackCommand? = null,
        queueRevision: Long = canonical?.queueRevision ?: 0L,
        trackRevision: Long = 0L,
        timestampMs: Long = 0L,
    ): DcSyncMessage =
        DcSyncMessage(
            type = type,
            sessionId = state.value.sessionId,
            coordinatorId = state.value.coordinatorId,
            peerId = peerId,
            command = command,
            revision = canonical?.revision ?: 0L,
            queueRevision = queueRevision,
            trackRevision = trackRevision,
            epoch = state.value.epoch,
            members = state.value.members,
            audioOutputIds = state.value.audioOutputIds,
            queueStateId = canonical?.queueStateId.orEmpty(),
            timestampMs = timestampMs,
        )

    private fun publishCanonicalState(
        snapshot: DcPlaybackSnapshot,
        coordinatorId: String,
        clearConflict: Boolean = false,
    ) {
        val reportingEnabled = coordinatorId == localDeviceId()
        logReportingOwnership(snapshot, reportingEnabled)
        port?.setExternalReportingEnabled(
            enabled = reportingEnabled,
            session = snapshot.playback.scrobbleSession,
        )
        val previous = _state.value
        if (previous.coordinatorId != coordinatorId || previous.epoch != snapshot.epoch) clock.reset()
        _state.value =
            previous.copy(
                sessionId = snapshot.sessionId,
                coordinatorId = coordinatorId,
                members = snapshot.members,
                audioOutputIds = snapshot.audioOutputIds,
                epoch = snapshot.epoch,
                reconnectingMembers = reconnectDeadlines.keys.toSet(),
                playbackAvailable = port != null,
                roomRole = snapshot.roomRole,
                roomConnectionState = snapshot.roomConnectionState,
                roomCode = snapshot.roomCode,
                roomSettings = snapshot.roomSettings,
                error = previous.error.takeIf { !clearConflict && it == DcSyncError.SPLIT_CONFLICT },
            )
    }

    private fun logReportingOwnership(
        snapshot: DcPlaybackSnapshot,
        reportingEnabled: Boolean,
    ) {
        if (loggedReportingSessionId != snapshot.sessionId) {
            reportingSessionGeneration++
            loggedReportingSessionId = snapshot.sessionId
        }
        if (loggedReportingEnabled == reportingEnabled && loggedReportingEpoch == snapshot.epoch) return
        loggedReportingEnabled = reportingEnabled
        loggedReportingEpoch = snapshot.epoch
        Logger.i(
            REPORTING_TAG,
            "ownership session=$reportingSessionGeneration epoch=${snapshot.epoch} role=${if (reportingEnabled) "coordinator" else "follower"} members=${snapshot.members.size}",
        )
    }

    private fun newQueueStateId(): String =
        "${localDeviceId()}:${monotonicClockMs()}:${++queueStateCounter}:${Random.nextLong().toString(16)}"

    private fun cancelReconnect(peerId: String) {
        reconnectDeadlines.remove(peerId)
        reconnectJobs.remove(peerId)?.cancel()
        _state.value = _state.value.copy(reconnectingMembers = reconnectDeadlines.keys.toSet())
    }

    private fun startReconnect(peerId: String) {
        if (reconnectWindowMs <= 0L || peerId in reconnectDeadlines) return
        val deadline = monotonicClockMs() + reconnectWindowMs
        reconnectDeadlines[peerId] = deadline
        _state.value = _state.value.copy(reconnectingMembers = state.value.reconnectingMembers + peerId)
        reconnectJobs.remove(peerId)?.cancel()
        connect(peerId)
        reconnectJobs[peerId] =
            scope.launch {
                while (true) {
                    delay(reconnectIntervalMs.coerceAtLeast(1L).milliseconds)
                    enqueue {
                        if (reconnectDeadlines[peerId] != deadline) return@enqueue
                        if (monotonicClockMs() >= deadline) {
                            cancelReconnect(peerId)
                        } else if (peerId !in peers) {
                            connect(peerId)
                        }
                    }
                }
            }
    }

    private suspend fun handleUnexpectedMemberLoss(peerId: String) {
        val current = canonical ?: return
        startReconnect(peerId)
        val reachable =
            (current.members - peerId)
                .filterTo(mutableSetOf()) { it == localDeviceId() || it in peers }
                .ifEmpty { mutableSetOf(localDeviceId()) }
        if (peerId == state.value.coordinatorId) {
            transitionAfterCoordinatorLoss(current, reachable)
        } else if (!isFollowing) {
            val outputs = current.audioOutputIds.intersect(reachable).ifEmpty { setOf(reachable.minOrNull() ?: localDeviceId()) }
            val roomBundle = room?.exportResumeBundle() ?: current.roomResumeBundle
            val updated =
                current.copy(
                    revision = current.revision + 1L,
                    playback = current.playback.copy(positionMs = targetPosition(current)),
                    anchorTimeMs = monotonicClockMs(),
                    members = reachable,
                    audioOutputIds = outputs,
                    roomResumeBundle = roomBundle,
                    roomConnectionState = room?.connectionState ?: current.roomConnectionState,
                    roomCode = room?.roomCode ?: roomBundle?.roomCode,
                )
            canonical = updated
            followers.clear()
            followers += reachable - localDeviceId()
            publishCanonicalState(updated, localDeviceId())
            applyCanonical(updated)
            broadcastSnapshot()
        }
    }

    private suspend fun transitionAfterCoordinatorLoss(
        current: DcPlaybackSnapshot,
        reachable: Set<String>,
    ) {
        clearPendingAdmission()
        clearPendingMerge(abort = true)
        val nextCoordinator = reachable.minOrNull() ?: localDeviceId()
        val outputs = current.audioOutputIds.intersect(reachable).ifEmpty { setOf(nextCoordinator) }
        val roomHandoffPending = nextCoordinator == localDeviceId() && current.roomResumeBundle != null
        val roomHandoffUnavailable =
            nextCoordinator == localDeviceId() && current.roomRole != DcRoomRole.NONE && current.roomResumeBundle == null
        val updated =
            current.copy(
                revision = current.revision + 1L,
                playback =
                    current.playback.copy(
                        positionMs = targetPosition(current),
                        speed = if (roomHandoffUnavailable) room?.preferredSpeed ?: current.playback.speed else current.playback.speed,
                    ),
                anchorTimeMs = monotonicClockMs(),
                epoch = current.epoch + 1L,
                members = reachable,
                audioOutputIds = outputs,
                roomRole = if (roomHandoffPending || roomHandoffUnavailable) DcRoomRole.NONE else current.roomRole,
                roomResumeBundle = current.roomResumeBundle.takeUnless { roomHandoffUnavailable },
                roomConnectionState =
                    when {
                        roomHandoffPending -> DcRoomConnectionState.RECONNECTING
                        roomHandoffUnavailable -> DcRoomConnectionState.ERROR
                        else -> current.roomConnectionState
                    },
                roomCode = current.roomCode.takeUnless { roomHandoffUnavailable },
            )
        canonical = updated
        followers.clear()
        if (nextCoordinator == localDeviceId()) followers += reachable - localDeviceId()
        awaitingCoordinatorSnapshotFrom = nextCoordinator.takeIf { it != localDeviceId() }
        publishCanonicalState(updated, nextCoordinator)
        room?.setParticipationAllowed(nextCoordinator == localDeviceId())
        applyCanonical(updated)
        if (nextCoordinator == localDeviceId()) {
            broadcastSnapshot()
            startRoomHandoff(updated.roomResumeBundle)
        } else if (nextCoordinator in peers) {
            sendHello(nextCoordinator)
        }
    }

    private fun startRoomHandoff(bundle: DcRoomResumeBundle?) {
        if (bundle == null || state.value.coordinatorId != localDeviceId()) return
        handoffJob?.cancel()
        val pendingApply = applyJob
        val sessionId = state.value.sessionId
        val epoch = state.value.epoch
        _state.value = _state.value.copy(handoffPending = true, handoffFailed = false)
        handoffJob =
            scope.launch {
                pendingApply?.join()
                if (state.value.sessionId != sessionId || state.value.epoch != epoch ||
                    state.value.coordinatorId != localDeviceId()
                ) {
                    return@launch
                }
                val resumed = room?.resumeFromHandoff(bundle) == true
                enqueue {
                    if (state.value.sessionId != sessionId || state.value.epoch != epoch || state.value.coordinatorId != localDeviceId()) {
                        return@enqueue
                    }
                    if (resumed) {
                        _state.value = _state.value.copy(handoffPending = false, handoffFailed = false, error = null)
                        updateRoomRole()
                    } else {
                        val current = canonical
                        if (current != null && state.value.coordinatorId == localDeviceId()) {
                            val speed = room?.preferredSpeed ?: current.playback.speed
                            val localOnly =
                                current.copy(
                                    revision = current.revision + 1L,
                                    roomRole = DcRoomRole.NONE,
                                    roomResumeBundle = null,
                                    roomConnectionState = room?.connectionState ?: DcRoomConnectionState.ERROR,
                                    roomCode = null,
                                    playback = current.playback.copy(speed = speed),
                                    anchorTimeMs = monotonicClockMs(),
                                )
                            canonical = localOnly
                            publishCanonicalState(localOnly, localDeviceId())
                            _state.value =
                                _state.value.copy(
                                    handoffPending = false,
                                    handoffFailed = true,
                                    error = DcSyncError.UNAVAILABLE,
                                )
                            port?.setSpeed(speed)
                            broadcastSnapshot()
                        }
                    }
                }
            }
    }

    private suspend fun handleRejoinHello(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val current = canonical ?: return
        val remote = message.snapshot
        if (peerId in current.members && message.members == current.members) {
            cancelReconnect(peerId)
            if (message.epoch > current.epoch && remote != null && message.coordinatorId == peerId) {
                receiveSnapshot(peerId, message.copy(type = DcSyncMessageType.STATE), remote)
            } else if (!isFollowing) {
                followers += peerId
                sendSnapshot(peerId)
            } else if (message.coordinatorId != null && message.coordinatorId != state.value.coordinatorId) {
                message.coordinatorId.takeIf { it !in peers }?.let(connect)
            }
            return
        }
        val automatic =
            reconnectDeadlines[peerId]?.let { monotonicClockMs() < it } == true ||
                message.lastSharedQueueStateId?.let { it == lastSharedQueueStateIds[peerId] } == true
        val explicitlyRequested = message.initiates || peerId in requested
        if (automatic || explicitlyRequested) beginMerge(peerId, message, explicit = explicitlyRequested)
    }

    private suspend fun beginMerge(
        peerId: String,
        message: DcSyncMessage,
        explicit: Boolean,
    ) {
        val local = canonical ?: return
        val remote = message.snapshot ?: return
        val remoteCoordinator = message.coordinatorId ?: return
        if (!validSnapshotEnvelope(message, remote, requireLocalMember = false) || localDeviceId() in remote.members ||
            local.members.intersect(remote.members).isNotEmpty()
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val union = local.members + remote.members
        val elected = union.minOrNull() ?: return
        val automaticId = mergeId(local, remote)
        if (message.mergeId != null && !validMergeAttemptId(message.mergeId)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val id = message.mergeId.takeIf { explicit } ?: automaticId
        if (id in abortedMergeIds) return
        val epoch = maxOf(local.epoch, remote.epoch) + 1L
        val localInitiated = peerId in requested
        val initiator =
            message.initiatorId ?: if (explicit) {
                when {
                    localInitiated && message.initiates -> minOf(localDeviceId(), peerId)
                    localInitiated -> localDeviceId()
                    message.initiates -> peerId
                    else -> null
                }
            } else {
                null
            }
        val origin = message.peerId?.takeIf { it in union } ?: peerId
        val common =
            message.lastSharedQueueStateId?.takeIf { shared ->
                shared == lastSharedQueueStateIds[origin] ||
                    shared == local.queueStateId ||
                    shared == remote.queueStateId
            }
        if (explicit && message.initiates && !localInitiated) sendHello(peerId, id)
        installPendingMerge(
            PendingMerge(
                originId = origin,
                remote = remote,
                remoteReceivedAtMs = monotonicClockMs(),
                remoteCoordinator = remoteCoordinator,
                localMembers = local.members,
                union = union,
                elected = elected,
                id = id,
                epoch = epoch,
                commonQueueStateId = common,
                explicit = explicit,
                initiatorId = initiator,
            ),
        )
    }

    private suspend fun handleMergeProposal(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val local = canonical ?: return
        val remote = message.snapshot ?: return
        val remoteCoordinator = message.coordinatorId ?: return
        val origin = message.peerId ?: return
        if (peerId !in local.members || !validSnapshotEnvelope(message, remote, requireLocalMember = false) ||
            localDeviceId() in remote.members || local.members.intersect(remote.members).isNotEmpty()
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val union = local.members + remote.members
        val elected = union.minOrNull() ?: return
        val automaticId = mergeId(local, remote)
        val id = message.mergeId?.takeIf(::validMergeAttemptId) ?: return
        val epoch = maxOf(local.epoch, remote.epoch) + 1L
        if ((!message.initiates && id != automaticId) || message.mergeEpoch != epoch || message.mergeMembers != union || origin !in union ||
            message.initiatorId?.let { it !in union } == true
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (id in abortedMergeIds) return
        installPendingMerge(
            PendingMerge(
                originId = origin,
                remote = remote,
                remoteReceivedAtMs = monotonicClockMs(),
                remoteCoordinator = remoteCoordinator,
                localMembers = local.members,
                union = union,
                elected = elected,
                id = id,
                epoch = epoch,
                commonQueueStateId = message.lastSharedQueueStateId,
                explicit = message.initiates,
                initiatorId = message.initiatorId,
            ),
        )
    }

    private suspend fun installPendingMerge(proposed: PendingMerge) {
        val existing = pendingMerge
        if (existing != null) {
            if (existing.id != proposed.id) {
                sendMergeError(proposed, DcSyncError.CONFLICT)
                return
            }
            existing.explicit = existing.explicit || proposed.explicit
            existing.initiatorId = existing.initiatorId ?: proposed.initiatorId
        } else {
            pendingMerge = proposed
            mergeJob?.cancel()
            mergeJob =
                scope.launch {
                    delay(pairingTimeoutMs.milliseconds)
                    enqueue {
                        val pending = pendingMerge
                        if (pending?.id == proposed.id) {
                            sendMergeError(pending, DcSyncError.UNAVAILABLE)
                            clearPendingMerge(abort = true)
                            _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
                        }
                    }
                }
        }
        val pending = pendingMerge ?: return
        pending.localMembers.filter { it != localDeviceId() && it in peers }.forEach { sendPendingMergeProposal(it) }
        pending.union.filter { it != localDeviceId() && it !in peers }.forEach(connect)
        updatePendingMergeStatus()
        tryReadyPendingMerge()
    }

    private suspend fun sendPendingMergeProposal(target: String) {
        val pending = pendingMerge ?: return
        if (target !in pending.localMembers || target !in peers) return
        val remote = pending.remote
        sendChecked(
            target,
            DcSyncMessage(
                type = DcSyncMessageType.MERGE,
                sessionId = remote.sessionId,
                coordinatorId = pending.remoteCoordinator,
                initiates = pending.explicit,
                peerId = pending.originId,
                snapshot = remote,
                epoch = remote.epoch,
                members = remote.members,
                audioOutputIds = remote.audioOutputIds,
                queueStateId = remote.queueStateId,
                lastSharedQueueStateId = pending.commonQueueStateId,
                mergeId = pending.id,
                mergeEpoch = pending.epoch,
                mergeMembers = pending.union,
                initiatorId = pending.initiatorId,
            ),
        )
    }

    private suspend fun tryReadyPendingMerge() {
        val pending = pendingMerge ?: return
        if (!pending.union.all { it == localDeviceId() || it in peers }) {
            updatePendingMergeStatus()
            return
        }
        if (localDeviceId() == pending.elected) {
            pending.readyMembers += localDeviceId()
            commitMergeIfReady()
        } else {
            sendChecked(
                pending.elected,
                DcSyncMessage(
                    type = DcSyncMessageType.MERGE_READY,
                    sessionId = state.value.sessionId,
                    coordinatorId = pending.elected,
                    peerId = localDeviceId(),
                    epoch = state.value.epoch,
                    members = state.value.members,
                    audioOutputIds = state.value.audioOutputIds,
                    queueStateId = canonical?.queueStateId.orEmpty(),
                    mergeId = pending.id,
                    mergeEpoch = pending.epoch,
                    mergeMembers = pending.union,
                    initiatorId = pending.initiatorId,
                ),
            )
        }
        updatePendingMergeStatus()
    }

    private suspend fun handleMergeReady(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val pending = pendingMerge ?: return
        if (localDeviceId() != pending.elected || peerId !in pending.union || message.peerId != peerId ||
            message.mergeId != pending.id || message.mergeEpoch != pending.epoch || message.mergeMembers != pending.union
        ) {
            return
        }
        pending.readyMembers += peerId
        commitMergeIfReady()
    }

    private suspend fun commitMergeIfReady() {
        val pending = pendingMerge ?: return
        if (localDeviceId() != pending.elected || !pending.readyMembers.containsAll(pending.union)) return
        val local = canonical ?: return
        val remote = pending.remote
        val sameQueue = sameDcQueue(local.playback.queue, remote.playback.queue)
        val common = pending.commonQueueStateId
        val localChanged = common != null && local.queueStateId != common
        val remoteChanged = common != null && remote.queueStateId != common
        if (!pending.explicit && !sameQueue && (common == null || (localChanged && remoteChanged))) {
            _state.value = _state.value.copy(error = DcSyncError.SPLIT_CONFLICT)
            sendMergeError(pending, DcSyncError.SPLIT_CONFLICT)
            clearPendingMerge(keepConflict = true, abort = true)
            return
        }
        val chooseLocal =
            if (pending.explicit) {
                when {
                    local.playback.playing != remote.playback.playing -> local.playback.playing
                    else -> pending.initiatorId in local.members
                }
            } else {
                when {
                    sameQueue -> pending.elected in local.members
                    localChanged -> true
                    remoteChanged -> false
                    else -> pending.elected in local.members
                }
            }
        val selected = if (chooseLocal) local else remote
        if (!selected.playback.isShareableDeviceConnectState()) {
            sendMergeError(pending, DcSyncError.UNSHAREABLE_QUEUE)
            clearPendingMerge(abort = true)
            _state.value = _state.value.copy(error = DcSyncError.UNSHAREABLE_QUEUE)
            return
        }
        val selectedPosition =
            if (chooseLocal) targetPosition(local) else positionAfterReceipt(remote.playback, pending.remoteReceivedAtMs)
        val outputs = selected.audioOutputIds.intersect(pending.union).ifEmpty { setOf(pending.elected) }
        val localRoomRole = room?.role?.takeIf { it != DcRoomRole.NONE }
        val localRoomBundle = room?.exportResumeBundle()
        val roomBundle = localRoomBundle ?: selected.roomResumeBundle
        val useLocalRoom = localRoomRole != null || localRoomBundle != null || room?.busy == true
        val updated =
            selected.copy(
                sessionId = if (pending.explicit) selected.sessionId else local.sessionId,
                revision = maxOf(local.revision, remote.revision) + 1L,
                queueRevision = maxOf(local.queueRevision, remote.queueRevision) + if (sameQueue) 0L else 1L,
                trackRevision = maxOf(local.trackRevision, remote.trackRevision) + if (sameQueue) 0L else 1L,
                playback = selected.playback.copy(positionMs = selectedPosition),
                anchorTimeMs = monotonicClockMs(),
                epoch = pending.epoch,
                members = pending.union,
                audioOutputIds = outputs,
                roomRole = localRoomRole ?: selected.roomRole,
                roomResumeBundle = roomBundle,
                roomConnectionState =
                    if (useLocalRoom) {
                        room?.connectionState ?: selected.roomConnectionState
                    } else {
                        selected.roomConnectionState
                    },
                roomCode = room?.roomCode ?: roomBundle?.roomCode,
                roomSettings = if (useLocalRoom) room?.settings ?: selected.roomSettings else selected.roomSettings,
            )
        if (!snapshotFitsTransport(updated)) {
            sendMergeError(pending, DcSyncError.TOO_LARGE)
            clearPendingMerge(abort = true)
            _state.value = _state.value.copy(error = DcSyncError.TOO_LARGE)
            return
        }
        canonical = updated
        followers.clear()
        followers += pending.union - localDeviceId()
        pending.union.forEach(::cancelReconnect)
        requested.clear()
        clearPendingMerge()
        publishCanonicalState(updated, pending.elected, clearConflict = true)
        room?.setParticipationAllowed(true)
        applyCanonical(updated)
        broadcastSnapshot()
        startRoomHandoff(updated.roomResumeBundle)
    }

    private suspend fun sendMergeError(
        pending: PendingMerge,
        error: DcSyncError,
    ) {
        _state.value = _state.value.copy(error = error)
        pending.union.filter { it != localDeviceId() && it in peers }.forEach { target ->
            send(
                target,
                DcSyncMessage(
                    type = DcSyncMessageType.ERROR,
                    sessionId = state.value.sessionId,
                    coordinatorId = state.value.coordinatorId,
                    epoch = state.value.epoch,
                    error = error,
                    mergeId = pending.id,
                    mergeEpoch = pending.epoch,
                    mergeMembers = pending.union,
                ),
            )
        }
    }

    private fun updatePendingMergeStatus() {
        val missing = pendingMerge?.union.orEmpty().filterTo(mutableSetOf()) { it != localDeviceId() && it !in peers }
        _state.value = _state.value.copy(reconnectingMembers = reconnectDeadlines.keys + missing)
    }

    private fun clearPendingMerge(
        keepConflict: Boolean = false,
        abort: Boolean = false,
    ) {
        val pending = pendingMerge
        mergeJob?.cancel()
        mergeJob = null
        pendingMerge = null
        if (pending != null) {
            requested.removeAll(pending.union)
            pending.union.forEach(explicitMergeIds::remove)
            if (abort) abortedMergeIds += pending.id
        }
        _state.value =
            _state.value.copy(
                reconnectingMembers = reconnectDeadlines.keys.toSet(),
                error = _state.value.error.takeIf { keepConflict && it == DcSyncError.SPLIT_CONFLICT },
            )
    }

    private fun mergeId(
        left: DcPlaybackSnapshot,
        right: DcPlaybackSnapshot,
    ): String = listOf(componentId(left), componentId(right)).sorted().joinToString("|")

    private fun componentId(snapshot: DcPlaybackSnapshot): String =
        "${snapshot.sessionId.length}:${snapshot.sessionId}:${snapshot.epoch}:" +
            snapshot.members.sorted().joinToString(",") { "${it.length}:$it" }

    private fun newMergeAttemptId(): String = "${monotonicClockMs()}:${Random.nextLong().toString(16)}"

    private fun validMergeAttemptId(id: String): Boolean = id.isNotBlank() && id.length <= 256

    private suspend fun handleLeave(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (message.sessionId != state.value.sessionId ||
            (message.epoch != state.value.epoch && message.snapshot == null)
        ) {
            return
        }
        val removed = message.peerId ?: peerId
        val current = canonical ?: return
        if (removed !in current.members) return
        val transition = message.snapshot
        if (transition == null) {
            if (!isFollowing && peerId in followers && message.epoch == current.epoch) {
                removeCommittedMember(removed, requesterId = peerId)
            }
            return
        }
        if (peerId != state.value.coordinatorId || !validLeaveTransition(message, transition, removed)) {
            if (peerId == state.value.coordinatorId) sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        cancelReconnect(removed)
        if (removed == localDeviceId()) {
            leaveAsRemoved()
        } else if (receiveSnapshot(peerId, message.copy(type = DcSyncMessageType.STATE), transition, coordinatorTransition = true)) {
            disconnect(removed)
        }
    }

    private fun validLeaveTransition(
        message: DcSyncMessage,
        snapshot: DcPlaybackSnapshot,
        removed: String,
    ): Boolean {
        val current = canonical ?: return false
        val survivors = current.members - removed
        if (survivors.isEmpty() || !validSnapshotEnvelope(message, snapshot, requireLocalMember = false)) return false
        val expectedCoordinator =
            if (removed == state.value.coordinatorId) survivors.minOrNull() ?: return false else state.value.coordinatorId
        val expectedEpoch = current.epoch + if (removed == state.value.coordinatorId) 1L else 0L
        return snapshot.sessionId == current.sessionId && snapshot.members == survivors && message.coordinatorId == expectedCoordinator &&
            snapshot.epoch == expectedEpoch && snapshot.revision > current.revision &&
            snapshot.queueRevision == current.queueRevision && snapshot.trackRevision == current.trackRevision &&
            snapshot.queueStateId == current.queueStateId && sameDcQueue(snapshot.playback.queue, current.playback.queue)
    }

    private suspend fun removeCommittedMember(
        deviceId: String,
        requesterId: String? = null,
    ) {
        val current = canonical ?: return
        if (deviceId !in current.members) return
        if (deviceId == localDeviceId()) {
            leaveAsRemoved(closeLinks = false)
            return
        }
        val survivors = current.members - deviceId
        if (survivors.isEmpty()) return
        val coordinator =
            if (deviceId ==
                state.value.coordinatorId
            ) {
                survivors.minOrNull() ?: localDeviceId()
            } else {
                state.value.coordinatorId ?: localDeviceId()
            }
        val outputs = current.audioOutputIds.intersect(survivors).ifEmpty { setOf(coordinator) }
        val updated =
            current.copy(
                revision = current.revision + 1L,
                playback = current.playback.copy(positionMs = targetPosition(current)),
                anchorTimeMs = monotonicClockMs(),
                epoch = current.epoch + if (deviceId == state.value.coordinatorId) 1L else 0L,
                members = survivors,
                audioOutputIds = outputs,
            )
        val notice =
            DcSyncMessage(
                type = DcSyncMessageType.LEAVE,
                sessionId = current.sessionId,
                coordinatorId = coordinator,
                peerId = deviceId,
                snapshot = updated,
                epoch = updated.epoch,
                members = updated.members,
                audioOutputIds = updated.audioOutputIds,
                queueStateId = updated.queueStateId,
            )
        val recipients = survivors.filter { it != localDeviceId() && it in peers }
        recipients.filterNot { it == requesterId }.forEach { sendChecked(it, notice) }
        requesterId?.takeIf { it in recipients }?.let { sendChecked(it, notice) }
        if (deviceId in peers) sendChecked(deviceId, notice)
        canonical = updated
        followers.clear()
        if (coordinator == localDeviceId()) followers += survivors - localDeviceId()
        publishCanonicalState(updated, coordinator)
        applyCanonical(updated)
    }

    private suspend fun removeMemberAfterLinkClosed(peerId: String) {
        if (peerId !in state.value.members) return
        if (peerId == state.value.coordinatorId) {
            val current = canonical ?: return
            transitionAfterCoordinatorLoss(current, current.members - peerId)
        } else if (!isFollowing) {
            removeCommittedMember(peerId)
        }
    }

    private suspend fun departLocalMember() {
        val current = canonical ?: return
        val survivors = current.members - localDeviceId()
        if (survivors.isEmpty()) return
        if (isFollowing) {
            state.value.coordinatorId?.takeIf { it in peers }?.let {
                sendChecked(it, activeMessage(DcSyncMessageType.LEAVE, peerId = localDeviceId()))
            }
            return
        }
        val successor = survivors.minOrNull() ?: return
        port?.setExternalReportingEnabled(enabled = false, session = current.playback.scrobbleSession)
        val handoffScrobbleSession = port?.snapshot()?.scrobbleSession ?: current.playback.scrobbleSession
        val localBundle = room?.exportResumeBundle()
        val bundle = localBundle ?: current.roomResumeBundle
        if (bundle != null) room?.detachForHandoff()
        val outputs = current.audioOutputIds.intersect(survivors).ifEmpty { setOf(successor) }
        val updated =
            current.copy(
                revision = current.revision + 1L,
                playback =
                    current.playback.copy(
                        positionMs = targetPosition(current),
                        scrobbleSession = handoffScrobbleSession,
                    ),
                anchorTimeMs = monotonicClockMs(),
                epoch = current.epoch + 1L,
                members = survivors,
                audioOutputIds = outputs,
                roomResumeBundle = bundle,
                roomConnectionState =
                    if (bundle != null) DcRoomConnectionState.RECONNECTING else DcRoomConnectionState.DISCONNECTED,
                roomCode = bundle?.roomCode,
            )
        val notice =
            DcSyncMessage(
                type = DcSyncMessageType.LEAVE,
                sessionId = current.sessionId,
                coordinatorId = successor,
                peerId = localDeviceId(),
                snapshot = updated,
                epoch = updated.epoch,
                members = survivors,
                audioOutputIds = outputs,
                queueStateId = updated.queueStateId,
            )
        survivors.filter { it in peers }.forEach { sendChecked(it, notice) }
    }

    private suspend fun leaveAsRemoved(closeLinks: Boolean = true) {
        if (!isFollowing) departLocalMember()
        val linkedMembers = state.value.members - localDeviceId()
        if (closeLinks) linkedMembers.forEach(disconnect)
        endSession(pause = true)
    }

    private fun abandonPendingJoin() {
        introductionPeer?.let(requested::remove)
        desiredCoordinator = null
        desiredSession = null
        desiredEpoch = null
        introductionPeer = null
        pendingJoinMembers = emptySet()
        pendingJoinSent = false
        pendingJoinAuthorized = false
        expectedNewcomers.clear()
        admissionJob?.cancel()
        admissionJob = null
        room?.setParticipationAllowed(true)
        _state.value = _state.value.copy(error = null)
    }

    private suspend fun sendChecked(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (!send(peerId, message)) _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
    }

    private suspend fun endSession(pause: Boolean) {
        canonical?.let { snapshot ->
            Logger.i(REPORTING_TAG, "session-ended session=$reportingSessionGeneration epoch=${snapshot.epoch}")
        }
        loggedReportingSessionId = null
        loggedReportingEnabled = null
        loggedReportingEpoch = -1L
        cancelApply()
        tickJob?.cancel()
        tickJob = null
        extendJob?.cancel()
        extendJob = null
        admissionJob?.cancel()
        admissionJob = null
        mergeJob?.cancel()
        mergeJob = null
        handoffJob?.cancel()
        handoffJob = null
        reconnectJobs.values.forEach(Job::cancel)
        reconnectJobs.clear()
        reconnectDeadlines.clear()
        try {
            if (pause) port?.setPlaying(false)
            port?.setExternalReportingEnabled(enabled = true, session = null)
            port?.setAudioOutputEnabled(true)
            canonical?.let { port?.setSpeed(it.playback.speed) }
        } finally {
            canonical = null
            lastEndedTrack = -1L
            desiredCoordinator = null
            desiredSession = null
            desiredEpoch = null
            introductionPeer = null
            pendingJoinMembers = emptySet()
            pendingJoinSent = false
            pendingJoinAuthorized = false
            awaitingCoordinatorSnapshotFrom = null
            pendingAdmission = null
            pendingMerge = null
            abortedMergeIds.clear()
            expectedNewcomers.clear()
            followers.clear()
            requested.clear()
            pendingRemovals.clear()
            explicitMergeIds.clear()
            clock.reset()
            _state.value = DcSyncState(playbackAvailable = port != null)
            room?.setParticipationAllowed(true)
        }
    }

    private fun positionAfterReceipt(
        playback: DcLocalPlaybackState,
        receivedAtMs: Long,
    ): Long {
        val elapsed = if (playback.playing) (monotonicClockMs() - receivedAtMs).coerceAtLeast(0L) else 0L
        return (playback.positionMs + (elapsed * playback.speed).toLong()).coerceIn(
            0L,
            playback.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE,
        )
    }
}

private const val REPORTING_TAG = "DeviceConnectReporting"
private const val DEVICE_CONNECT_RECONNECT_WINDOW_MS = 60_000L
private const val DEVICE_CONNECT_RECONNECT_INTERVAL_MS = 5_000L
private const val DEVICE_CONNECT_MAX_ROOM_USERNAME_LENGTH = 256
private const val DEVICE_CONNECT_MAX_ROOM_SERVER_URL_LENGTH = 2_048
private val ROOM_ACTIONS =
    setOf(
        DcPlaybackAction.CREATE_ROOM,
        DcPlaybackAction.JOIN_ROOM,
        DcPlaybackAction.LEAVE_ROOM,
    )

private fun validRoomCode(value: String): Boolean = value.length == 8 && value.all { it in 'A'..'Z' || it in '0'..'9' }

private fun validRoomUsername(value: String): Boolean =
    value.length in 1..DEVICE_CONNECT_MAX_ROOM_USERNAME_LENGTH && value.none { it.code < 0x20 || it.code == 0x7f }

private fun validRoomServerUrl(value: String): Boolean =
    value.length <= DEVICE_CONNECT_MAX_ROOM_SERVER_URL_LENGTH && value.none { it.code < 0x20 || it.code == 0x7f } &&
        isAllowedListenTogetherServerUrl(value)
