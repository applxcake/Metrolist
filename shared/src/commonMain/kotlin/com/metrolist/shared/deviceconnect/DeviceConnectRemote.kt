package com.metrolist.shared.deviceconnect

import com.metrolist.shared.playback.MusicQueueSnapshot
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
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Remote control between two devices. The device that plays audio is the *target* and owns the
 * canonical playback state; every other linked device is a *controller*. A controller keeps a muted
 * mirror of the target in its own player, so the regular player UI shows what the target is playing,
 * and routes its commands to the target instead of executing them locally.
 */
class DeviceConnectRemote(
    parentScope: CoroutineScope,
    private val localDeviceId: () -> String,
    private val send: suspend (String, DcSyncMessage) -> Boolean,
    private val transferTimeoutMs: Long = DEVICE_CONNECT_TRANSFER_TIMEOUT_MS,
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

    /** True when another device plays audio and this one only controls it. */
    val isFollowing: Boolean get() = isActive && state.value.targetId != localDeviceId()
    val queueRevision: Long? get() = canonical?.queueRevision
    val trackRevision: Long? get() = canonical?.trackRevision

    /** Set by the platform; true while local playback is owned by a Listen Together room and cannot be handed over. */
    @Volatile var transferBlocked: () -> Boolean = { false }

    private val peers = mutableSetOf<String>()
    private val controllers = mutableSetOf<String>()

    @Volatile private var port: DeviceConnectPlaybackPort? = null

    @Volatile private var canonical: DcPlaybackSnapshot? = null
    private var controllerAnchorMs = 0L
    private var awaitingTarget: String? = null
    private var pendingJob: Job? = null
    private var applyJob: Job? = null
    private var tickJob: Job? = null
    private var extendJob: Job? = null
    private var lastEndedTrack = -1L

    @Volatile private var applyGeneration = 0L

    @Volatile private var applying = false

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
            playback.setExternalReportingEnabled(enabled = !isFollowing, session = canonical?.playback?.scrobbleSession)
            _state.value = _state.value.copy(playbackAvailable = true)
            canonical?.let { applyCanonical(it) }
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
                    if (isFollowing) state.value.targetId?.let { requestState(it) }
                    return@enqueue
                }
            }
            if (isFollowing) {
                val target = state.value.targetId ?: return@enqueue
                sendChecked(
                    target,
                    DcSyncMessage(DcSyncMessageType.COMMAND, sessionId = expectedSession, command = command, queueRevision = revision),
                )
            } else {
                handleCommand(localDeviceId(), command, revision)
            }
        }
        return true
    }

    /** Moves playback to [deviceId]; the local device is the target of a pull. */
    fun transferTo(deviceId: String) {
        enqueue {
            if (deviceId == localDeviceId()) pullBack() else startTransfer(deviceId)
        }
    }

    /**
     * An idle device asks every peer what it is playing, so it shows the same song and queue without a manual pick.
     * Peers with nothing playing stay silent; the first reply wins.
     */
    fun discoverPlayback() {
        enqueue {
            if (isActive || peers.isEmpty() || transferBlocked()) return@enqueue
            if (port?.snapshot()?.playing != false) return@enqueue
            peers.toList().forEach { send(it, DcSyncMessage(DcSyncMessageType.ATTACH, auto = true)) }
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
        if (isFollowing || applyJob?.isActive == true) return
        enqueue {
            val current = canonical ?: return@enqueue
            if (current.trackRevision != ended.trackRevision || current.sessionId != ended.sessionId ||
                lastEndedTrack == ended.trackRevision
            ) {
                return@enqueue
            }
            lastEndedTrack = ended.trackRevision
            if (!isFollowing) advanceNaturally()
        }
    }

    fun onPeerConnected(peerId: String) {
        enqueue { peers += peerId }
    }

    fun onPeerDisconnected(
        peerId: String,
        intentional: Boolean,
    ) {
        enqueue {
            peers -= peerId
            if (isFollowing && peerId == state.value.targetId) {
                endSession(pause = true, error = DcSyncError.UNAVAILABLE.takeUnless { intentional })
            } else if (controllers.remove(peerId)) {
                if (controllers.isEmpty()) endSession(pause = false) else publishState()
            }
        }
    }

    suspend fun stopAndAwait(pause: Boolean = true) {
        val stopped = CompletableDeferred<Unit>()
        events.send {
            try {
                notifyPeersOfStop()
                endSession(pause)
                peers.clear()
            } finally {
                stopped.complete(Unit)
            }
        }
        stopped.await()
    }

    fun close() {
        applyGeneration++
        scope.cancel()
        events.close()
    }

    fun onMessage(
        peerId: String,
        message: DcSyncMessage,
    ) {
        enqueue {
            if (peerId !in peers) return@enqueue
            when (message.type) {
                DcSyncMessageType.ATTACH -> {
                    handleAttach(peerId, message.auto)
                }

                DcSyncMessageType.TRANSFER -> {
                    handleTransfer(peerId, message)
                }

                DcSyncMessageType.PULL -> {
                    handlePull(peerId, message)
                }

                DcSyncMessageType.STATE -> {
                    receiveState(peerId, message)
                }

                DcSyncMessageType.UPDATE -> {
                    receiveUpdate(peerId, message)
                }

                DcSyncMessageType.COMMAND -> {
                    if (!isFollowing && peerId in controllers && message.sessionId == state.value.sessionId) {
                        message.command?.let { handleCommand(peerId, it, message.queueRevision) }
                    }
                }

                DcSyncMessageType.RELEASE -> {
                    handleRelease(peerId, message)
                }

                DcSyncMessageType.ERROR -> {
                    handleError(peerId, message)
                }
            }
        }
    }

    // ---- Controller side ----

    private suspend fun startTransfer(deviceId: String) {
        val playback = port ?: return fail(DcSyncError.UNAVAILABLE)
        if (deviceId !in peers) return fail(DcSyncError.UNAVAILABLE)
        if (transferBlocked()) return fail(DcSyncError.NOT_ALLOWED)
        val previousTarget = state.value.targetId?.takeIf { isFollowing && it != deviceId }
        val local = playback.snapshot().forWire()
        val session = newId()
        if (local.queue.displayedItems.isEmpty()) {
            // Nothing to hand over: just follow whatever the target is playing.
            previousTarget?.let { send(it, DcSyncMessage(DcSyncMessageType.RELEASE, sessionId = state.value.sessionId, pause = true)) }
            beginControlling(deviceId, session, null)
            if (!send(deviceId, DcSyncMessage(DcSyncMessageType.ATTACH))) abortControlling(DcSyncError.UNAVAILABLE)
            return
        }
        if (!validDcPlayback(local)) return fail(DcSyncError.INVALID_MESSAGE)
        if (!local.isShareableDeviceConnectState()) return fail(DcSyncError.UNSHAREABLE_QUEUE)
        val snapshot =
            DcPlaybackSnapshot(
                sessionId = session,
                revision = 1L,
                queueRevision = 1L,
                trackRevision = 1L,
                playback = local,
                anchorTimeMs = monotonicClockMs(),
                queueStateId = newId(),
            )
        if (!fitsTransport(DcSyncMessageType.TRANSFER, snapshot)) return fail(DcSyncError.TOO_LARGE)
        previousTarget?.let { send(it, DcSyncMessage(DcSyncMessageType.RELEASE, sessionId = state.value.sessionId, pause = true)) }
        beginControlling(deviceId, session, snapshot)
        if (!send(deviceId, DcSyncMessage(DcSyncMessageType.TRANSFER, sessionId = session, snapshot = snapshot))) {
            abortControlling(DcSyncError.UNAVAILABLE)
        }
    }

    private suspend fun pullBack() {
        if (!isFollowing) return
        val target = state.value.targetId ?: return
        if (transferBlocked()) return fail(DcSyncError.NOT_ALLOWED)
        if (!send(target, DcSyncMessage(DcSyncMessageType.PULL, sessionId = state.value.sessionId))) {
            fail(DcSyncError.UNAVAILABLE)
            return
        }
        startPendingTimeout(target)
    }

    private suspend fun beginControlling(
        deviceId: String,
        sessionId: String,
        snapshot: DcPlaybackSnapshot?,
    ) {
        cancelApply()
        tickJob?.cancel()
        tickJob = null
        controllers.clear()
        canonical = snapshot
        controllerAnchorMs = monotonicClockMs()
        _state.value =
            DcSyncState(sessionId = sessionId, targetId = deviceId, playbackAvailable = port != null)
        port?.setExternalReportingEnabled(enabled = false, session = null)
        port?.setAudioOutputEnabled(false)
        startPendingTimeout(deviceId)
    }

    private fun startPendingTimeout(deviceId: String) {
        awaitingTarget = deviceId
        pendingJob?.cancel()
        pendingJob =
            scope.launch {
                delay(transferTimeoutMs.milliseconds)
                enqueue {
                    if (awaitingTarget == deviceId) abortControlling(DcSyncError.UNAVAILABLE)
                }
            }
    }

    private fun clearPending() {
        awaitingTarget = null
        pendingJob?.cancel()
        pendingJob = null
    }

    /** The target never answered; resume playing locally. */
    private suspend fun abortControlling(error: DcSyncError) {
        endSession(pause = false, error = error)
    }

    private suspend fun receiveState(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val snapshot = message.snapshot ?: return
        if (!isFollowing) {
            // A reply to a probe from a playing peer: start mirroring it, unless this device is playing itself.
            if (isActive || transferBlocked() || port?.snapshot()?.playing != false) return
            if (snapshot.sessionId.isBlank()) return
            beginControlling(peerId, snapshot.sessionId, null)
        }
        if (peerId != state.value.targetId) return
        if (snapshot.sessionId.isBlank() || !validDcPlayback(snapshot.playback) || !snapshot.playback.isShareableDeviceConnectState()) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val current = canonical
        if (current != null && current.sessionId == snapshot.sessionId) {
            // Re-applying the same revision would restart a track load that is still in flight.
            if (snapshot.revision < current.revision || (snapshot.revision == current.revision && applyJob?.isActive == true)) return
        }
        clearPending()
        canonical = snapshot
        controllerAnchorMs = monotonicClockMs()
        _state.value = _state.value.copy(sessionId = snapshot.sessionId, playbackAvailable = port != null, error = null)
        applyCanonical(snapshot)
    }

    private suspend fun receiveUpdate(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (!isFollowing || peerId != state.value.targetId || message.sessionId != state.value.sessionId) return
        val current =
            canonical ?: run {
                requestState(peerId)
                return
            }
        if (message.revision < current.revision) return
        if (message.queueRevision != current.queueRevision || message.trackRevision != current.trackRevision ||
            message.index != current.playback.queue.currentIndex
        ) {
            requestState(peerId)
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
        if (!validDcPlayback(playback)) {
            sendError(peerId, DcSyncError.INVALID_MESSAGE)
            return
        }
        val updated = current.copy(revision = message.revision, playback = playback)
        val changed =
            message.seek || current.playback.playing != playback.playing || current.playback.speed != playback.speed ||
                current.playback.repeatMode != playback.repeatMode || current.revision != message.revision
        canonical = updated
        controllerAnchorMs = monotonicClockMs()
        if (changed) {
            applyCanonical(updated, seek = message.seek)
        } else if (applyJob?.isActive != true) {
            correctPosition(updated)
        }
    }

    /** Asks the target for a fresh [DcSyncMessageType.STATE]. */
    private suspend fun requestState(peerId: String) = sendChecked(peerId, DcSyncMessage(DcSyncMessageType.ATTACH))

    // ---- Target side ----

    private suspend fun handleAttach(
        peerId: String,
        auto: Boolean,
    ) {
        // A probe is answered only by a device that is actually playing; everyone else stays quiet.
        if (isFollowing) return if (auto) Unit else sendError(peerId, DcSyncError.NOT_ALLOWED)
        if (transferBlocked()) return if (auto) Unit else sendError(peerId, DcSyncError.NOT_ALLOWED)
        if (canonical == null) {
            if (auto && port?.snapshot()?.let { it.playing && it.queue.displayedItems.isNotEmpty() } != true) return
            if (!startTargetSessionFromLocal(peerId)) return
        }
        controllers += peerId
        publishState()
        sendSnapshot(peerId)
        startTicker()
    }

    /** Creates the canonical state from what the local player is doing right now. */
    private suspend fun startTargetSessionFromLocal(requester: String): Boolean {
        val local = port?.snapshot()?.forWire()
        if (local == null || !validDcPlayback(local)) {
            sendError(requester, DcSyncError.UNAVAILABLE)
            return false
        }
        if (!local.isShareableDeviceConnectState()) {
            sendError(requester, DcSyncError.UNSHAREABLE_QUEUE)
            return false
        }
        canonical =
            DcPlaybackSnapshot(
                sessionId = newId(),
                revision = 1L,
                queueRevision = 1L,
                trackRevision = 1L,
                playback = local,
                anchorTimeMs = monotonicClockMs(),
                queueStateId = newId(),
            )
        return true
    }

    private suspend fun handleTransfer(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val snapshot = message.snapshot ?: return
        if (isFollowing && peerId == state.value.targetId) {
            receiveTransferBack(snapshot)
            return
        }
        if (transferBlocked()) return sendError(peerId, DcSyncError.NOT_ALLOWED)
        if (snapshot.sessionId.isBlank() || !validDcPlayback(snapshot.playback) || !snapshot.playback.isShareableDeviceConnectState()) {
            return sendError(peerId, DcSyncError.INVALID_MESSAGE)
        }
        if (isFollowing) {
            state.value.targetId?.let {
                send(
                    it,
                    DcSyncMessage(DcSyncMessageType.RELEASE, sessionId = state.value.sessionId, pause = true),
                )
            }
            endSession(pause = false)
        }
        val previous = canonical
        val adopted =
            snapshot.copy(
                sessionId = previous?.sessionId ?: snapshot.sessionId,
                revision = (previous?.revision ?: 0L) + 1L,
                queueRevision = (previous?.queueRevision ?: 0L) + 1L,
                trackRevision = (previous?.trackRevision ?: 0L) + 1L,
                anchorTimeMs = monotonicClockMs(),
                queueStateId = newId(),
            )
        if (!fitsTransport(DcSyncMessageType.STATE, adopted)) return sendError(peerId, DcSyncError.TOO_LARGE)
        canonical = adopted
        controllers += peerId
        publishState()
        applyCanonical(adopted, seek = true)
        broadcastSnapshot()
        startTicker()
    }

    /** The old target gave playback back; adopt it as a normal local player. */
    private suspend fun receiveTransferBack(snapshot: DcPlaybackSnapshot) {
        if (!validDcPlayback(snapshot.playback) || !snapshot.playback.isShareableDeviceConnectState()) return
        clearPending()
        cancelApplyAndWait()
        val playback = port
        _state.value = DcSyncState(playbackAvailable = playback != null)
        canonical = null
        playback?.setExternalReportingEnabled(enabled = true, session = snapshot.playback.scrobbleSession)
        playback?.setAudioOutputEnabled(true)
        if (playback != null) playback.apply(snapshot, snapshot.playback.positionMs) { port === playback && !isActive }
    }

    private suspend fun handlePull(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (isFollowing || peerId !in controllers || message.sessionId != state.value.sessionId) return
        val current = canonical ?: return
        val handoff = current.copy(playback = current.playback.copy(positionMs = targetPosition(current)))
        sendChecked(peerId, DcSyncMessage(DcSyncMessageType.TRANSFER, sessionId = current.sessionId, snapshot = handoff))
        controllers -= peerId
        controllers.toList().forEach { send(it, DcSyncMessage(DcSyncMessageType.RELEASE, sessionId = current.sessionId)) }
        endSession(pause = true)
    }

    private suspend fun handleRelease(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (isFollowing) {
            if (peerId == state.value.targetId) endSession(pause = true)
            return
        }
        if (peerId !in controllers) return
        controllers -= peerId
        if (message.pause) port?.setPlaying(false)
        if (controllers.isEmpty()) endSession(pause = false) else publishState()
    }

    private suspend fun handleError(
        peerId: String,
        message: DcSyncMessage,
    ) {
        val error = message.error ?: DcSyncError.UNAVAILABLE
        when {
            isFollowing && peerId == state.value.targetId && awaitingTarget == peerId -> abortControlling(error)
            peerId == state.value.targetId || peerId in controllers -> _state.value = _state.value.copy(error = error)
        }
    }

    private suspend fun handleCommand(
        sender: String,
        command: DcPlaybackCommand,
        expectedQueue: Long,
    ) {
        val current = canonical ?: return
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
        val playback = change.playback.forWire()
        if (!validDcPlayback(playback)) {
            commandError(sender, DcSyncError.INVALID_MESSAGE)
            return
        }
        if (!playback.isShareableDeviceConnectState()) {
            commandError(sender, DcSyncError.UNSHAREABLE_QUEUE)
            return
        }
        val queueChanged = !sameDcQueue(current.playback.queue, playback.queue)
        val updated =
            current.copy(
                revision = current.revision + 1,
                queueRevision = current.queueRevision + if (queueChanged) 1 else 0,
                trackRevision = current.trackRevision + if (change.trackChanged) 1 else 0,
                playback = playback,
                anchorTimeMs = monotonicClockMs(),
                queueStateId = if (queueChanged) newId() else current.queueStateId,
            )
        if (!fitsTransport(DcSyncMessageType.STATE, updated)) {
            commandError(sender, DcSyncError.TOO_LARGE)
            return
        }
        val seek = change.trackChanged || command.action in setOf(DcPlaybackAction.SEEK, DcPlaybackAction.PREVIOUS)
        canonical = updated
        publishState()
        applyCanonical(updated, seek = seek)
        if (queueChanged || change.trackChanged) broadcastSnapshot() else broadcastUpdate(seek)
    }

    private suspend fun commandError(
        sender: String,
        error: DcSyncError,
    ) {
        if (sender == localDeviceId()) _state.value = _state.value.copy(error = error) else sendError(sender, error)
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
        val reportingChanged = local.scrobbleSession != current.playback.scrobbleSession
        val changed =
            queueChanged || trackChanged || reportingChanged || local.repeatMode != current.playback.repeatMode ||
                local.title != current.playback.title
        if (!changed) {
            if (local.durationMs > 0 && local.durationMs != current.playback.durationMs) {
                canonical = current.copy(playback = current.playback.copy(durationMs = local.durationMs))
            }
            // The canonical clock starts at the commanded position, but the real player needs time to load or seek;
            // follow it once ready so controllers don't run ahead of the audible audio.
            val latest = canonical ?: return
            if (applyJob?.isActive != true && local.ready && local.playing && latest.playback.playing &&
                abs(local.positionMs - targetPosition(latest)) > TARGET_REANCHOR_TOLERANCE_MS
            ) {
                canonical =
                    latest.copy(
                        revision = latest.revision + 1,
                        anchorTimeMs = monotonicClockMs(),
                        playback = latest.playback.copy(positionMs = local.positionMs),
                    )
                broadcastUpdate()
            }
            return
        }
        val playback =
            if (trackChanged) {
                local
            } else {
                local.copy(positionMs = targetPosition(current), playing = current.playback.playing, speed = current.playback.speed)
            }
        val updated =
            current.copy(
                playback = playback,
                anchorTimeMs = monotonicClockMs(),
                revision = current.revision + 1,
                queueRevision = current.queueRevision + if (queueChanged) 1 else 0,
                trackRevision = current.trackRevision + if (trackChanged) 1 else 0,
                queueStateId = if (queueChanged) newId() else current.queueStateId,
            )
        if (!fitsTransport(DcSyncMessageType.STATE, updated)) {
            _state.value = _state.value.copy(error = DcSyncError.TOO_LARGE)
            applyCanonical(current)
            return
        }
        canonical = updated
        publishState()
        port?.acknowledge(updated)
        if (queueChanged || trackChanged || reportingChanged) broadcastSnapshot() else broadcastUpdate()
    }

    private suspend fun advanceNaturally(allowExtend: Boolean = true) {
        val current = canonical ?: return
        if (allowExtend && !current.playback.finite && current.playback.repeatMode == DcRepeatMode.OFF &&
            current.playback.queue.currentIndex == current.playback.queue.displayedItems.lastIndex
        ) {
            if (extendJob?.isActive == true) return
            val playback = port ?: return
            extendJob =
                scope.launch {
                    val extended =
                        playback.extendQueue {
                            canonical?.sessionId == current.sessionId && canonical?.revision == current.revision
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
            if (current.playback.repeatMode == DcRepeatMode.ONE) {
                DcPlaybackCommand(DcPlaybackAction.SELECT, index = current.playback.queue.currentIndex)
            } else {
                DcPlaybackCommand(DcPlaybackAction.NEXT)
            }
        handleCommand(localDeviceId(), command, current.queueRevision)
    }

    private fun startTicker() {
        if (tickJob?.isActive == true) return
        tickJob =
            scope.launch {
                while (true) {
                    delay(1_000L.milliseconds)
                    enqueue {
                        if (!isActive || isFollowing) return@enqueue
                        if (applyJob?.isActive != true) observeLocal(false)
                        val current = canonical
                        if (current != null && current.playback.playing && current.playback.durationMs > 0 &&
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

    // ---- Shared ----

    private fun applyCanonical(
        snapshot: DcPlaybackSnapshot,
        seek: Boolean = false,
    ) {
        val playback = port ?: return
        cancelApply()
        val generation = applyGeneration
        applying = true
        applyJob =
            scope.launch {
                try {
                    playback.setAudioOutputEnabled(!isFollowing)
                    val requestedPosition = targetPosition(snapshot)
                    playback.apply(snapshot, requestedPosition) { generation == applyGeneration && port === playback }
                    if (generation != applyGeneration) return@launch
                    // Loading time advances a controller's mirror clock, but is not played audio on the target.
                    if (seek) playback.seekTo(if (isFollowing) targetPosition(canonical ?: snapshot) else requestedPosition)
                    correctPosition(canonical ?: snapshot)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    reportError(DcSyncError.UNAVAILABLE)
                    // Updates only correct position, so a mirror whose track load failed would stay on the old
                    // song; ask the target for its state again to retry the load.
                    val target = state.value.targetId
                    if (isFollowing && target != null) {
                        delay(APPLY_RETRY_DELAY_MS.milliseconds)
                        if (generation == applyGeneration) enqueue { requestState(target) }
                    }
                } finally {
                    if (generation == applyGeneration) applying = false
                }
            }
    }

    private fun cancelApply() {
        applyGeneration++
        applying = false
        applyJob?.cancel()
        applyJob = null
    }

    /** Teardown must not race a late mirror apply that would undo its pause or unmute. */
    private suspend fun cancelApplyAndWait() {
        val job = applyJob
        cancelApply()
        job?.join()
    }

    private fun targetPosition(snapshot: DcPlaybackSnapshot): Long {
        val playback = snapshot.playback
        val anchor =
            if (isFollowing) {
                controllerAnchorMs
            } else {
                snapshot.anchorTimeMs
            }
        val elapsed =
            if (playback.playing) {
                (monotonicClockMs() - anchor).coerceAtLeast(0L)
            } else {
                0L
            }
        return (playback.positionMs + (elapsed * playback.speed).toLong()).coerceIn(
            0L,
            playback.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE,
        )
    }

    /** The controller mirror is muted, so only large drift needs correcting. */
    private suspend fun correctPosition(snapshot: DcPlaybackSnapshot) {
        val playback = port ?: return
        if (!isFollowing) return
        // A recreated or swapped player starts unmuted; two audible devices is the worst failure here.
        playback.setAudioOutputEnabled(false)
        val local = playback.snapshot()
        if (!local.ready) return
        if (abs(local.positionMs - targetPosition(snapshot)) > MIRROR_DRIFT_TOLERANCE_MS) {
            playback.seekTo(targetPosition(snapshot))
        }
        if (local.playing != snapshot.playback.playing) playback.setPlaying(snapshot.playback.playing)
    }

    private fun publishState() {
        val snapshot = canonical ?: return
        val following = isFollowing
        port?.setExternalReportingEnabled(enabled = !following, session = snapshot.playback.scrobbleSession)
        val previous = _state.value
        _state.value =
            previous.copy(
                sessionId = snapshot.sessionId,
                targetId = if (following) previous.targetId else localDeviceId(),
                controllerIds = if (following) emptySet() else controllers.toSet(),
                playbackAvailable = port != null,
            )
    }

    private suspend fun sendSnapshot(peerId: String) {
        val current = canonical ?: return
        sendChecked(
            peerId,
            DcSyncMessage(
                type = DcSyncMessageType.STATE,
                sessionId = current.sessionId,
                snapshot =
                    current.copy(
                        playback = current.playback.copy(positionMs = targetPosition(current)),
                        anchorTimeMs = monotonicClockMs(),
                    ),
                queueStateId = current.queueStateId,
            ),
        )
    }

    private suspend fun broadcastSnapshot() {
        controllers.toList().forEach { if (it in peers) sendSnapshot(it) }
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
                positionMs = targetPosition(current),
                durationMs = current.playback.durationMs,
                playing = current.playback.playing,
                speed = current.playback.speed,
                repeatMode = current.playback.repeatMode,
                seek = seek,
                queueStateId = current.queueStateId,
            )
        controllers.toList().forEach { if (it in peers) sendChecked(it, message) }
    }

    private fun fitsTransport(
        type: DcSyncMessageType,
        snapshot: DcPlaybackSnapshot,
    ): Boolean =
        DcJson
            .encodeToString(DcSyncMessage(type, sessionId = snapshot.sessionId, snapshot = snapshot, queueStateId = snapshot.queueStateId))
            .encodeToByteArray()
            .size <= DEVICE_CONNECT_MAX_PLAYBACK_BYTES

    private suspend fun sendChecked(
        peerId: String,
        message: DcSyncMessage,
    ) {
        if (!send(peerId, message)) _state.value = _state.value.copy(error = DcSyncError.UNAVAILABLE)
    }

    private suspend fun sendError(
        peerId: String,
        error: DcSyncError,
    ) {
        send(peerId, DcSyncMessage(DcSyncMessageType.ERROR, sessionId = state.value.sessionId, error = error))
    }

    private fun fail(error: DcSyncError) {
        _state.value = _state.value.copy(error = error)
    }

    private suspend fun notifyPeersOfStop() {
        if (isFollowing) {
            state.value.targetId?.let { send(it, DcSyncMessage(DcSyncMessageType.RELEASE, sessionId = state.value.sessionId)) }
        } else {
            controllers.toList().forEach { send(it, DcSyncMessage(DcSyncMessageType.RELEASE, sessionId = state.value.sessionId)) }
        }
    }

    /** Leaves the session; the local player goes back to being an ordinary, audible player. */
    private suspend fun endSession(
        pause: Boolean,
        error: DcSyncError? = null,
    ) {
        cancelApplyAndWait()
        clearPending()
        tickJob?.cancel()
        tickJob = null
        extendJob?.cancel()
        extendJob = null
        try {
            if (pause) port?.setPlaying(false)
            port?.setExternalReportingEnabled(enabled = true, session = null)
            port?.setAudioOutputEnabled(true)
        } finally {
            canonical = null
            controllers.clear()
            lastEndedTrack = -1L
            _state.value = DcSyncState(playbackAvailable = port != null, error = error)
        }
    }

    private fun newId(): String = "${monotonicClockMs()}:${Random.nextLong().toString(16)}"
}

private const val DEVICE_CONNECT_TRANSFER_TIMEOUT_MS = 10_000L
private const val MIRROR_DRIFT_TOLERANCE_MS = 1_500L
private const val APPLY_RETRY_DELAY_MS = 3_000L
private const val TARGET_REANCHOR_TOLERANCE_MS = 300L
