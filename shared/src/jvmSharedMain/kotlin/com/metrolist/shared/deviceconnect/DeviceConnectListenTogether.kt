package com.metrolist.shared.deviceconnect

import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings

fun DeviceConnectPlaybackCoordinator.bindListenTogether(manager: ListenTogetherManager) {
    bindRoom(
        object : DeviceConnectRoomBridge {
            override val role: DcRoomRole
                get() = manager.role.value.takeIf { manager.isInRoom.value } ?: DcRoomRole.NONE

            override val busy: Boolean get() = manager.hasActiveOrPendingRoom
            override val preferredSpeed: Float get() = Settings.shared.playbackSpeed.coerceIn(0.5f, 2f)
            override val connectionState: DcRoomConnectionState
                get() =
                    when {
                        manager.connectionState.value == DcRoomConnectionState.ERROR -> {
                            DcRoomConnectionState.ERROR
                        }

                        manager.isInRoom.value -> {
                            manager.connectionState.value
                        }

                        manager.hasPendingRoomRequest &&
                            manager.connectionState.value == DcRoomConnectionState.RECONNECTING -> {
                            DcRoomConnectionState.RECONNECTING
                        }

                        manager.hasPendingRoomRequest -> {
                            DcRoomConnectionState.CONNECTING
                        }

                        manager.hasPersistedSession -> {
                            DcRoomConnectionState.RECONNECTING
                        }

                        else -> {
                            DcRoomConnectionState.DISCONNECTED
                        }
                    }
            override val roomCode: String?
                get() = manager.pendingRoomCode ?: manager.roomState.value?.roomCode ?: manager.getPersistedRoomCode()
            override val settings: DcRoomSettings
                get() =
                    DcRoomSettings(
                        autoApproveJoins = manager.autoApproveJoinRequests.value,
                        autoApproveSuggestions = manager.autoApproveSongSuggestions.value,
                        syncHostVolume = manager.syncHostVolume.value,
                    )

            override fun applySettings(settings: DcRoomSettings): Boolean {
                manager.setAutoApproveJoinRequests(settings.autoApproveJoins)
                manager.setAutoApproveSongSuggestions(settings.autoApproveSuggestions)
                manager.setSyncHostVolume(settings.syncHostVolume)
                return this.settings == settings
            }

            override fun exportResumeBundle(): DcRoomResumeBundle? = manager.exportResumeBundle()

            override suspend fun detachForHandoff(): Boolean = manager.detachForHandoff()

            override suspend fun resumeFromHandoff(bundle: DcRoomResumeBundle): Boolean = manager.resumeFromHandoff(bundle)

            override fun setParticipationAllowed(allowed: Boolean): Boolean = manager.setPlaybackParticipationAllowed(allowed)

            override fun createRoom(
                username: String,
                serverUrl: String,
            ): Boolean {
                manager.setServerUrl(serverUrl)
                return manager.createRoom(username)
            }

            override fun joinRoom(
                roomCode: String,
                username: String,
                serverUrl: String,
            ): Boolean {
                manager.setServerUrl(serverUrl)
                return manager.joinRoom(roomCode, username)
            }

            override suspend fun leaveRoom(): Boolean {
                if (!manager.hasActiveOrPendingRoom) return false
                manager.leaveRoomAndWait()
                return !manager.hasActiveOrPendingRoom
            }

            override fun suggest(song: SongItem) = manager.suggestTrack(song)

            override fun publishPlaybackChange(
                trackChanged: Boolean,
                seekPositionMs: Long?,
            ) = manager.publishHostPlaybackChange(trackChanged, seekPositionMs)
        },
    )
}
