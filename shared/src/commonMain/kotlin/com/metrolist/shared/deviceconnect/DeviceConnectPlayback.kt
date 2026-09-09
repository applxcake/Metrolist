package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.serialization.Serializable

@Serializable
enum class DcRepeatMode { OFF, ALL, ONE }

@Serializable
enum class DcPlaybackAction {
    PLAY,
    PAUSE,
    SEEK,
    NEXT,
    PREVIOUS,
    SELECT,
    REPLACE_QUEUE,
    ADD,
    PLAY_NEXT,
    REMOVE,
    MOVE,
    CLEAR,
    SHUFFLE,
    REPEAT,
    SPEED,
    SUGGEST,
    RESTORE_QUEUE,
    REPLACE_CURRENT,
}

@Serializable
data class DcPlaybackCommand(
    val action: DcPlaybackAction,
    val songs: List<SongItem> = emptyList(),
    val index: Int = -1,
    val toIndex: Int = -1,
    val positionMs: Long = 0L,
    val enabled: Boolean? = null,
    val repeatMode: DcRepeatMode? = null,
    val speed: Float = 1f,
    val title: String? = null,
    val finite: Boolean = true,
    val indices: Set<Int> = emptySet(),
    val queue: MusicQueueSnapshot? = null,
    val expectedTrackRevision: Long? = null,
)

@Serializable
data class DcLocalPlaybackState(
    val queue: MusicQueueSnapshot = MusicQueueSnapshot(),
    val title: String? = null,
    val repeatMode: DcRepeatMode = DcRepeatMode.OFF,
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val ready: Boolean = false,
    val finite: Boolean = true,
)

@Serializable
data class DcPlaybackSnapshot(
    val sessionId: String,
    val revision: Long,
    val queueRevision: Long,
    val trackRevision: Long,
    val playback: DcLocalPlaybackState,
    val anchorTimeMs: Long = 0L,
    val roomRole: DcRoomRole = DcRoomRole.NONE,
)

@Serializable
enum class DcRoomRole { NONE, HOST, GUEST }

@Serializable
enum class DcSyncError { CONFLICT, ROOM_ACTIVE, NOT_ALLOWED, STALE_QUEUE, UNAVAILABLE, TOO_LARGE, INVALID_MESSAGE }

data class DcSyncState(
    val sessionId: String? = null,
    val coordinatorId: String? = null,
    val members: Set<String> = emptySet(),
    val playbackAvailable: Boolean = false,
    val roomRole: DcRoomRole = DcRoomRole.NONE,
    val error: DcSyncError? = null,
)

/** Mutations apply on the platform's player dispatcher, bypassing local command routing. */
interface DeviceConnectPlaybackPort {
    suspend fun snapshot(): DcLocalPlaybackState

    suspend fun apply(
        snapshot: DcPlaybackSnapshot,
        positionMs: Long,
        shouldCommit: () -> Boolean,
    )

    suspend fun setPlaying(playing: Boolean)

    suspend fun seekTo(positionMs: Long)

    suspend fun setSpeed(speed: Float)

    suspend fun extendQueue(shouldCommit: () -> Boolean): DcLocalPlaybackState? = null

    suspend fun acknowledge(snapshot: DcPlaybackSnapshot) = Unit
}

/** One participant represents the entire device group in an external Listen Together room. */
interface DeviceConnectRoomBridge {
    val role: DcRoomRole
    val busy: Boolean
    val preferredSpeed: Float

    fun setParticipationAllowed(allowed: Boolean): Boolean

    fun suggest(song: SongItem)

    fun publishPlaybackChange(
        trackChanged: Boolean,
        seekPositionMs: Long?,
    )
}

@Serializable
enum class DcSyncMessageType { HELLO, JOIN, INTRODUCE, STATE, UPDATE, COMMAND, LEAVE, RESYNC, PING, PONG, ERROR, ENDED }

@Serializable
data class DcSyncMessage(
    val type: DcSyncMessageType,
    val sessionId: String? = null,
    val coordinatorId: String? = null,
    val initiates: Boolean = false,
    val peerId: String? = null,
    val snapshot: DcPlaybackSnapshot? = null,
    val command: DcPlaybackCommand? = null,
    val revision: Long = 0L,
    val queueRevision: Long = 0L,
    val trackRevision: Long = 0L,
    val index: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playing: Boolean = false,
    val speed: Float = 1f,
    val repeatMode: DcRepeatMode = DcRepeatMode.OFF,
    val seek: Boolean = false,
    val timestampMs: Long = 0L,
    val receiveTimeMs: Long = 0L,
    val sendTimeMs: Long = 0L,
    val roomRole: DcRoomRole = DcRoomRole.NONE,
    val error: DcSyncError? = null,
)
