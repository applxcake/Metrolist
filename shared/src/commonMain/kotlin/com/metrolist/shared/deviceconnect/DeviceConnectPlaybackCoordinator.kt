package com.metrolist.shared.deviceconnect

import com.metrolist.shared.listentogether.DriftCorrection
import com.metrolist.shared.listentogether.driftCorrection
import com.metrolist.shared.listentogether.network.ServerClock
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.CancellationException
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
import kotlin.random.Random
import kotlin.time.TimeSource

/** A session has one writer. Player loading runs outside its ordered command loop. */
class DeviceConnectPlaybackCoordinator(
    parentScope: CoroutineScope,
    private val localDeviceId: () -> String,
    private val send: suspend (String, DcSyncMessage) -> Boolean,
    private val connect: (String) -> Unit,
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
    private val followers = mutableSetOf<String>()

    @Volatile private var port: DeviceConnectPlaybackPort? = null
    private var room: DeviceConnectRoomBridge? = null

    @Volatile private var canonical: DcPlaybackSnapshot? = null
    private var desiredCoordinator: String? = null
    private var desiredSession: String? = null
    private var introductionPeer: String? = null
    private var applyJob: Job? = null
    private var driftJob: Job? = null
    private var tickJob: Job? = null
    private var extendJob: Job? = null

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

    private fun enqueue(event: suspend () -> Unit) {
        if (!events.trySend(event).isSuccess) _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
    }

    fun reportError(error: DcSyncError) = enqueue { _state.value = _state.value.copy(error = error) }

    fun attach(playback: DeviceConnectPlaybackPort) =
        enqueue {
            if (port === playback) return@enqueue
            cancelApply()
            port = playback
            _state.value = _state.value.copy(playbackAvailable = true)
            canonical?.let { applyCanonical(it) }
            if (!isActive) peers.forEach { sendHello(it) }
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

    fun bindRoom(bridge: DeviceConnectRoomBridge) =
        enqueue {
            room = bridge
            bridge.setParticipationAllowed(!isFollowing)
            updateRoomRole()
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
                    DcSyncMessage(DcSyncMessageType.COMMAND, sessionId = expectedSession, command = command, queueRevision = revision),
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
                    DcSyncMessage(DcSyncMessageType.ENDED, sessionId = current.sessionId, trackRevision = current.trackRevision),
                )
            } else if (!isFollowing) {
                advanceNaturally()
            }
        }
    }

    fun onConnectRequested(peerId: String) =
        enqueue {
            requested += peerId
            if (peerId in peers) sendHello(peerId)
        }

    fun onPeerConnected(peerId: String) =
        enqueue {
            peers += peerId
            sendHello(peerId)
        }

    fun onPeerDisconnected(
        peerId: String,
        intentional: Boolean,
    ) = enqueue {
        peers -= peerId
        if (intentional) requested -= peerId
        if ((isFollowing && state.value.coordinatorId == peerId) ||
            (!isActive && desiredCoordinator != null && (peerId == desiredCoordinator || peerId == introductionPeer))
        ) {
            endSession()
        } else if (!isFollowing && followers.remove(peerId)) {
            updateMembers()
        }
    }

    fun stop() =
        enqueue {
            if (isActive) {
                if (isFollowing) {
                    state.value.coordinatorId
                        ?.takeIf {
                            it in peers
                        }?.let { send(it, DcSyncMessage(DcSyncMessageType.LEAVE, sessionId = state.value.sessionId)) }
                } else {
                    followers.toList().forEach { send(it, DcSyncMessage(DcSyncMessageType.LEAVE, sessionId = state.value.sessionId)) }
                }
            }
            endSession()
            peers.clear()
        }

    fun close() {
        applyGeneration++
        room?.setParticipationAllowed(true)
        scope.cancel()
        events.close()
    }

    fun onMessage(
        peerId: String,
        message: DcSyncMessage,
    ) = enqueue {
        if (peerId !in peers) return@enqueue
        when (message.type) {
            DcSyncMessageType.HELLO -> {
                handleHello(peerId, message)
            }

            DcSyncMessageType.JOIN -> {
                if (!isFollowing && isActive && message.sessionId == state.value.sessionId) {
                    addFollower(peerId)
                } else {
                    sendError(peerId, DcSyncError.CONFLICT)
                }
            }

            DcSyncMessageType.INTRODUCE -> {
                handleIntroduction(peerId, message)
            }

            DcSyncMessageType.STATE -> {
                receiveSnapshot(peerId, message.snapshot ?: return@enqueue)
            }

            DcSyncMessageType.UPDATE -> {
                receiveUpdate(peerId, message)
            }

            DcSyncMessageType.COMMAND -> {
                if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId) {
                    message.command?.let { handleCommand(peerId, it, message.queueRevision) }
                }
            }

            DcSyncMessageType.RESYNC -> {
                if (!isFollowing && peerId in followers &&
                    message.sessionId == state.value.sessionId
                ) {
                    sendSnapshot(peerId)
                }
            }

            DcSyncMessageType.PING -> {
                if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId) {
                    val received = monotonicClockMs()
                    send(
                        peerId,
                        DcSyncMessage(
                            DcSyncMessageType.PONG,
                            sessionId = message.sessionId,
                            timestampMs = message.timestampMs,
                            receiveTimeMs = received,
                            sendTimeMs = monotonicClockMs(),
                        ),
                    )
                }
            }

            DcSyncMessageType.PONG -> {
                if (isFollowing && peerId == state.value.coordinatorId && message.sessionId == state.value.sessionId &&
                    message.timestampMs == lastPingAt
                ) {
                    clock.recordSample(message.timestampMs, message.receiveTimeMs, message.sendTimeMs)
                }
            }

            DcSyncMessageType.LEAVE -> {
                if (message.sessionId == state.value.sessionId) {
                    if (isFollowing && peerId == state.value.coordinatorId) {
                        endSession()
                    } else if (followers.remove(peerId)) {
                        updateMembers()
                    }
                }
            }

            DcSyncMessageType.ERROR -> {
                if (!isActive && peerId == desiredCoordinator && (message.sessionId == null || message.sessionId == desiredSession)) {
                    endSession()
                    _state.value = _state.value.copy(error = message.error ?: DcSyncError.UNAVAILABLE)
                    return@enqueue
                }
                if (
                    (
                        message.sessionId == state.value.sessionId &&
                            (!isActive || peerId == state.value.coordinatorId || peerId in followers || peerId in requested)
                    ) ||
                    (message.sessionId == null && peerId in requested)
                ) {
                    _state.value = _state.value.copy(error = message.error ?: DcSyncError.UNAVAILABLE)
                }
            }

            DcSyncMessageType.ENDED -> {
                if (!isFollowing && peerId in followers && message.sessionId == state.value.sessionId) {
                    val current = canonical ?: return@enqueue
                    if (message.trackRevision == current.trackRevision && current.playback.playing && current.roomRole != DcRoomRole.GUEST &&
                        (current.playback.durationMs <= 0 || targetPosition(current) >= current.playback.durationMs - 750L)
                    ) {
                        advanceNaturally()
                    }
                }
            }
        }
    }

    private suspend fun sendHello(peerId: String) {
        sendChecked(
            peerId,
            DcSyncMessage(
                DcSyncMessageType.HELLO,
                sessionId = state.value.sessionId ?: desiredSession,
                coordinatorId = state.value.coordinatorId ?: desiredCoordinator,
                initiates = peerId in requested,
            ),
        )
    }

    private suspend fun handleHello(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val remoteHost = message.coordinatorId
        val remoteSession = message.sessionId
        if (remoteHost != null && remoteSession != null) {
            if (isActive && state.value.sessionId != remoteSession) {
                sendError(peerId, DcSyncError.CONFLICT)
                return
            }
            if (remoteHost == localDeviceId()) {
                if (state.value.sessionId == remoteSession) addFollower(peerId)
                return
            }
            if (remoteHost == peerId) {
                if (isActive || message.initiates || peerId in requested ||
                    (desiredCoordinator == peerId && desiredSession == remoteSession)
                ) {
                    joinCoordinator(peerId, remoteSession)
                }
            } else if (!isActive && (message.initiates || peerId in requested)) {
                if (room?.busy == true) {
                    sendError(peerId, DcSyncError.ROOM_ACTIVE)
                    return
                }
                desiredCoordinator = remoteHost
                desiredSession = remoteSession
                introductionPeer = peerId
                if (remoteHost in peers) sendHello(remoteHost) else connect(remoteHost)
            }
            return
        }
        if (isActive) {
            if (!message.initiates && peerId !in requested) return
            if (!isFollowing) {
                sendHello(peerId)
            } else {
                val host = state.value.coordinatorId ?: return
                sendChecked(host, DcSyncMessage(DcSyncMessageType.INTRODUCE, sessionId = state.value.sessionId, peerId = peerId))
                sendHello(peerId)
            }
            return
        }
        if (desiredCoordinator != null) return
        val initiated = peerId in requested
        if (!initiated && !message.initiates) return
        val localWins = if (initiated && message.initiates) localDeviceId() < peerId else initiated
        if (localWins) {
            if (port == null) {
                sendError(peerId, DcSyncError.UNAVAILABLE)
                return
            }
            startCoordinator()
            if (isActive) sendHello(peerId) else sendError(peerId, state.value.error ?: DcSyncError.UNAVAILABLE)
        } else if (message.initiates) {
            sendHello(peerId)
        }
    }

    private suspend fun startCoordinator() {
        if (isActive) return
        lastEndedTrack = -1L
        val playback = port?.snapshot()?.forWire() ?: return
        if (!validDcPlayback(playback)) {
            _state.value = _state.value.copy(error = DcSyncError.INVALID_MESSAGE)
            return
        }
        val id = "${localDeviceId()}:${monotonicClockMs()}:${Random.nextLong().toString(16)}"
        val role = room?.role ?: DcRoomRole.NONE
        val initial =
            DcPlaybackSnapshot(
                id,
                1L,
                1L,
                1L,
                if (role == DcRoomRole.NONE) playback else playback.copy(speed = 1f),
                monotonicClockMs(),
                role,
            )
        if (!snapshotFitsTransport(initial)) {
            _state.value = _state.value.copy(error = DcSyncError.TOO_LARGE)
            return
        }
        _state.value = DcSyncState(sessionId = id, coordinatorId = localDeviceId(), playbackAvailable = true, roomRole = role)
        canonical = initial
        updateMembers()
        applyCanonical(canonical ?: return)
        startTicker()
    }

    private suspend fun joinCoordinator(
        peerId: String,
        sessionId: String,
    ) {
        if (isActive &&
            (state.value.coordinatorId != peerId || state.value.sessionId != sessionId)
        ) {
            sendError(peerId, DcSyncError.CONFLICT)
            return
        }
        if (!isFollowing && room?.busy == true) {
            sendError(peerId, DcSyncError.ROOM_ACTIVE)
            return
        }
        if (isFollowing && canonical != null) return
        if (state.value.sessionId != sessionId) lastEndedTrack = -1L
        if (room?.setParticipationAllowed(false) == false) {
            sendError(peerId, DcSyncError.ROOM_ACTIVE)
            return
        }
        desiredCoordinator = peerId
        desiredSession = sessionId
        introductionPeer = null
        _state.value =
            _state.value.copy(sessionId = sessionId, coordinatorId = peerId, members = setOf(localDeviceId(), peerId), error = null)
        sendChecked(peerId, DcSyncMessage(DcSyncMessageType.JOIN, sessionId = sessionId))
        startTicker()
    }

    private suspend fun addFollower(peerId: String) {
        if (isFollowing || canonical == null) return
        followers += peerId
        requested -= peerId
        updateMembers()
        sendSnapshot(peerId)
    }

    private suspend fun handleIntroduction(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (isFollowing || peerId !in followers || message.sessionId != state.value.sessionId) return
        val newcomer = message.peerId?.takeIf { it.isNotBlank() && it != localDeviceId() && it != peerId } ?: return
        requested += newcomer
        if (newcomer in peers) sendHello(newcomer) else connect(newcomer)
    }

    private fun updateMembers() {
        _state.value = _state.value.copy(members = followers + localDeviceId())
    }

    private suspend fun receiveSnapshot(
        peerId: String,
        snapshot: DcPlaybackSnapshot,
    ) {
        if (!isFollowing || peerId != state.value.coordinatorId || snapshot.sessionId != state.value.sessionId) return
        val current = canonical
        if (snapshot.revision <= 0 || snapshot.queueRevision <= 0 || snapshot.trackRevision <= 0 || snapshot.anchorTimeMs <= 0 ||
            !validDcPlayback(snapshot.playback)
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (current != null &&
            (
                snapshot.revision < current.revision || snapshot.queueRevision < current.queueRevision ||
                    snapshot.trackRevision < current.trackRevision
            )
        ) {
            return
        }
        if (current != null && snapshot.queueRevision == current.queueRevision &&
            (
                !sameDcQueue(snapshot.playback.queue, current.playback.queue) ||
                    (
                        snapshot.trackRevision == current.trackRevision &&
                            snapshot.playback.queue.currentIndex != current.playback.queue.currentIndex
                    )
            )
        ) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (current != null && snapshot.revision == current.revision && snapshot.anchorTimeMs < current.anchorTimeMs) return
        if (current == snapshot) return
        canonical = snapshot
        _state.value = _state.value.copy(roomRole = snapshot.roomRole, error = null)
        applyCanonical(snapshot)
        pingCoordinator()
    }

    private suspend fun receiveUpdate(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (!isFollowing || peerId != state.value.coordinatorId ||
            message.sessionId != state.value.sessionId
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
            )
        canonical = updated
        _state.value = _state.value.copy(roomRole = updated.roomRole)
        if (message.seek || current.playback.playing != playback.playing || current.playback.speed != playback.speed ||
            current.playback.repeatMode != playback.repeatMode || current.revision != message.revision
        ) {
            applyCanonical(updated, seek = message.seek)
        } else if (applyJob?.isActive != true) {
            correctPosition(updated)
        }
    }

    private suspend fun requestSnapshot(peerId: String) =
        sendChecked(peerId, DcSyncMessage(DcSyncMessageType.RESYNC, sessionId = state.value.sessionId))

    private suspend fun handleCommand(
        sender: String,
        command: DcPlaybackCommand,
        expectedQueue: Long,
    ) {
        updateRoomRole()
        val current = canonical ?: return
        if (command.action == DcPlaybackAction.SUGGEST) {
            if (current.roomRole == DcRoomRole.GUEST && command.songs.size == 1) {
                room?.suggest(command.songs.single())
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
            )
        if (!snapshotFitsTransport(updated)) {
            commandError(sender, DcSyncError.TOO_LARGE)
            return
        }
        canonical = updated
        _state.value = _state.value.copy(error = null)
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

    private suspend fun commandError(
        sender: String,
        error: DcSyncError,
    ) {
        if (sender == localDeviceId()) _state.value = _state.value.copy(error = error) else sendError(sender, error)
    }

    private suspend fun sendError(
        peerId: String,
        error: DcSyncError,
    ) {
        _state.value = _state.value.copy(error = error)
        send(peerId, DcSyncMessage(DcSyncMessageType.ERROR, sessionId = state.value.sessionId, error = error))
    }

    private fun applyCanonical(
        snapshot: DcPlaybackSnapshot,
        publishToRoom: Boolean = false,
        seek: Boolean = false,
    ) {
        val playback = port ?: return
        cancelApply()
        val generation = applyGeneration
        applying = true
        applyJob =
            scope.launch {
                try {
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
        if (!isFollowing && snapshot.roomRole != DcRoomRole.NONE) return
        val local = playback.snapshot()
        if (!local.ready || (snapshot.playback.playing && !local.playing)) return
        val target = targetPosition(snapshot)
        val baseSpeed = snapshot.playback.speed
        val correction = driftCorrection(local.positionMs, target, snapshot.playback.playing, !isFollowing || clock.serverTimeNow() != null)
        when (correction) {
            DriftCorrection.None -> {
                driftJob?.cancel()
                driftJob = null
                playback.setSpeed(baseSpeed)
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
                            delay(correction.durationMs)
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
                    delay(1_000L)
                    enqueue {
                        if (!isActive) return@enqueue
                        if (isFollowing) {
                            pingCoordinator()
                            if (applyJob?.isActive != true) canonical?.let { correctPosition(it) }
                        } else {
                            updateRoomRole()
                            if (applyJob?.isActive != true) observeLocal(false)
                            val current = canonical
                            if (current != null && !applying) correctPosition(current)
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
        sendChecked(host, DcSyncMessage(DcSyncMessageType.PING, sessionId = state.value.sessionId, timestampMs = lastPingAt))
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
        val role = room?.role ?: DcRoomRole.NONE
        // The room supplies its own timing; standalone buffering must not reset the group timeline.
        val externalRoom = role != DcRoomRole.NONE
        val changed =
            queueChanged || trackChanged || local.repeatMode != current.playback.repeatMode || local.title != current.playback.title ||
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
            )
        if (!snapshotFitsTransport(updated)) {
            _state.value = _state.value.copy(error = DcSyncError.TOO_LARGE)
            applyCanonical(current)
            return
        }
        canonical = updated
        port?.acknowledge(updated)
        if (queueChanged || trackChanged) {
            broadcastSnapshot()
        } else if (changed) {
            broadcastUpdate()
        }
    }

    private suspend fun updateRoomRole() {
        if (isFollowing) return
        val role = room?.role ?: DcRoomRole.NONE
        if (role == state.value.roomRole) return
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
                )
            canonical = updated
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
        sendChecked(peerId, DcSyncMessage(DcSyncMessageType.STATE, sessionId = current.sessionId, snapshot = current))
    }

    private fun snapshotFitsTransport(snapshot: DcPlaybackSnapshot): Boolean =
        DcJson
            .encodeToString(DcSyncMessage(DcSyncMessageType.STATE, sessionId = snapshot.sessionId, snapshot = snapshot))
            .encodeToByteArray()
            .size <= DEVICE_CONNECT_MAX_PLAYBACK_BYTES

    private suspend fun broadcastSnapshot() {
        followers.toList().forEach { if (it in peers) sendSnapshot(it) }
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
            )
        followers.toList().forEach { if (it in peers) sendChecked(it, message) }
    }

    private suspend fun sendChecked(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (!send(peerId, message)) _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
    }

    private suspend fun endSession() {
        val wasFollowing = isFollowing
        cancelApply()
        tickJob?.cancel()
        tickJob = null
        extendJob?.cancel()
        extendJob = null
        try {
            if (wasFollowing) port?.setPlaying(false)
            canonical?.let { port?.setSpeed(it.playback.speed) }
        } finally {
            canonical = null
            lastEndedTrack = -1L
            desiredCoordinator = null
            desiredSession = null
            introductionPeer = null
            followers.clear()
            requested.clear()
            clock.reset()
            _state.value = DcSyncState(playbackAvailable = port != null)
            room?.setParticipationAllowed(true)
        }
    }
}
