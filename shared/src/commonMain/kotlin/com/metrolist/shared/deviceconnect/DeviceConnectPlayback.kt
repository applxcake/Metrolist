package com.metrolist.shared.deviceconnect

import com.metrolist.shared.listentogether.ListenTogetherConnectionState
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.serialization.Serializable

typealias DcRoomConnectionState = ListenTogetherConnectionState
typealias DcRoomRole = ListenTogetherRoomRole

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
    SET_AUDIO_OUTPUT,
    CREATE_ROOM,
    JOIN_ROOM,
    LEAVE_ROOM,
    SET_ROOM_SETTING,
}

@Serializable
enum class DcRoomSetting { AUTO_APPROVE_JOINS, AUTO_APPROVE_SUGGESTIONS, SYNC_HOST_VOLUME }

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
    val deviceId: String? = null,
    val roomCode: String? = null,
    val username: String? = null,
    val serverUrl: String? = null,
    val roomSetting: DcRoomSetting? = null,
)

@Serializable
data class DcScrobbleSession(
    val songId: String,
    val startedAtTimestamp: Long,
    val accumulatedPlayedMs: Long,
    val completed: Boolean,
    val pending: Boolean,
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
    val scrobbleSession: DcScrobbleSession? = null,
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
    val epoch: Long = 1L,
    val members: Set<String> = emptySet(),
    val audioOutputIds: Set<String> = emptySet(),
    val queueStateId: String = "",
    val roomResumeBundle: DcRoomResumeBundle? = null,
    val roomConnectionState: DcRoomConnectionState = DcRoomConnectionState.DISCONNECTED,
    val roomCode: String? = null,
    val roomSettings: DcRoomSettings = DcRoomSettings(),
)

@Serializable
data class DcRoomSettings(
    val autoApproveJoins: Boolean = false,
    val autoApproveSuggestions: Boolean = false,
    val syncHostVolume: Boolean = true,
)

@Serializable
data class DcRoomResumeBundle(
    val sessionToken: String,
    val roomCode: String,
    val username: String,
    val serverUrl: String,
    val sessionAgeMs: Long,
    val roleHint: DcRoomRole,
)

@Serializable
enum class DcSyncError {
    CONFLICT,
    SPLIT_CONFLICT,
    UNSHAREABLE_QUEUE,
    ROOM_ACTIVE,
    NOT_ALLOWED,
    FINAL_OUTPUT_REQUIRED,
    STALE_QUEUE,
    UNAVAILABLE,
    TOO_LARGE,
    INVALID_MESSAGE,
}

data class DcSyncState(
    val sessionId: String? = null,
    val coordinatorId: String? = null,
    val members: Set<String> = emptySet(),
    val audioOutputIds: Set<String> = emptySet(),
    val epoch: Long = 0L,
    val reconnectingMembers: Set<String> = emptySet(),
    val handoffPending: Boolean = false,
    val handoffFailed: Boolean = false,
    val playbackAvailable: Boolean = false,
    val roomRole: DcRoomRole = DcRoomRole.NONE,
    val roomConnectionState: DcRoomConnectionState = DcRoomConnectionState.DISCONNECTED,
    val roomCode: String? = null,
    val roomSettings: DcRoomSettings = DcRoomSettings(),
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

    /** Mutes only the renderer; the implementation must preserve logical playback and saved volume. */
    suspend fun setAudioOutputEnabled(enabled: Boolean)

    suspend fun extendQueue(shouldCommit: () -> Boolean): DcLocalPlaybackState? = null

    suspend fun acknowledge(snapshot: DcPlaybackSnapshot) = Unit

    /** Enables external reporting only for the elected device coordinator. */
    fun setExternalReportingEnabled(
        enabled: Boolean,
        session: DcScrobbleSession?,
    ) = Unit
}

/** One participant represents the entire device group in an external Listen Together room. */
interface DeviceConnectRoomBridge {
    val role: DcRoomRole
    val busy: Boolean
    val preferredSpeed: Float
    val connectionState: DcRoomConnectionState
    val roomCode: String? get() = exportResumeBundle()?.roomCode
    val settings: DcRoomSettings get() = DcRoomSettings()

    fun setParticipationAllowed(allowed: Boolean): Boolean

    fun createRoom(
        username: String,
        serverUrl: String,
    ): Boolean = false

    fun joinRoom(
        roomCode: String,
        username: String,
        serverUrl: String,
    ): Boolean = false

    suspend fun leaveRoom(): Boolean = false

    fun applySettings(settings: DcRoomSettings): Boolean = false

    fun suggest(song: SongItem)

    fun publishPlaybackChange(
        trackChanged: Boolean,
        seekPositionMs: Long?,
    )

    fun exportResumeBundle(): DcRoomResumeBundle? = null

    suspend fun detachForHandoff(): Boolean = false

    suspend fun resumeFromHandoff(bundle: DcRoomResumeBundle): Boolean = false
}

@Serializable
enum class DcSyncMessageType {
    HELLO,
    JOIN,
    INTRODUCE,
    MERGE,
    MERGE_READY,
    STATE,
    UPDATE,
    COMMAND,
    LEAVE,
    RESYNC,
    PING,
    PONG,
    ERROR,
    ENDED,
}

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
    val roomConnectionState: DcRoomConnectionState? = null,
    val roomCode: String? = null,
    val roomSettings: DcRoomSettings? = null,
    val error: DcSyncError? = null,
    val epoch: Long = 0L,
    val members: Set<String> = emptySet(),
    val audioOutputIds: Set<String> = emptySet(),
    val queueStateId: String = "",
    val lastSharedQueueStateId: String? = null,
    val candidate: DcLocalPlaybackState? = null,
    val candidatePlaying: Boolean = false,
    val candidateShareable: Boolean = true,
    val roomResumeBundle: DcRoomResumeBundle? = null,
    val mergeId: String? = null,
    val mergeEpoch: Long = 0L,
    val mergeMembers: Set<String> = emptySet(),
    val initiatorId: String? = null,
)
