package com.metrolist.shared.deviceconnect

/** Null means an automatic split cannot be reconciled without discarding both divergent queues. */
internal fun selectLocalMergePlayback(
    local: DcPlaybackSnapshot,
    remote: DcPlaybackSnapshot,
    explicit: Boolean,
    commonQueueStateId: String?,
    elected: String,
    initiatorId: String?,
): Boolean? {
    val sameQueue = sameDcQueue(local.playback.queue, remote.playback.queue)
    val localChanged = commonQueueStateId != null && local.queueStateId != commonQueueStateId
    val remoteChanged = commonQueueStateId != null && remote.queueStateId != commonQueueStateId
    if (!explicit && !sameQueue && (commonQueueStateId == null || (localChanged && remoteChanged))) return null
    return if (explicit) {
        if (local.playback.playing != remote.playback.playing) local.playback.playing else initiatorId in local.members
    } else {
        when {
            sameQueue -> elected in local.members
            localChanged -> true
            remoteChanged -> false
            else -> elected in local.members
        }
    }
}
