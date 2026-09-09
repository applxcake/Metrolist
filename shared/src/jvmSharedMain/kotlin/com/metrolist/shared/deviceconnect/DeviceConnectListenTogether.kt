package com.metrolist.shared.deviceconnect

import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings

fun DeviceConnectPlaybackCoordinator.bindListenTogether(manager: ListenTogetherManager) {
    bindRoom(
        object : DeviceConnectRoomBridge {
            override val role: DcRoomRole
                get() =
                    if (!manager.isInRoom.value) {
                        DcRoomRole.NONE
                    } else {
                        when (manager.role.value) {
                            ListenTogetherRoomRole.HOST -> DcRoomRole.HOST
                            ListenTogetherRoomRole.GUEST -> DcRoomRole.GUEST
                            ListenTogetherRoomRole.NONE -> DcRoomRole.NONE
                        }
                    }

            override val busy: Boolean get() = manager.hasActiveOrPendingRoom
            override val preferredSpeed: Float get() = Settings.shared.playbackSpeed.coerceIn(0.5f, 2f)

            override fun setParticipationAllowed(allowed: Boolean): Boolean = manager.setPlaybackParticipationAllowed(allowed)

            override fun suggest(song: SongItem) = manager.suggestTrack(song)

            override fun publishPlaybackChange(
                trackChanged: Boolean,
                seekPositionMs: Long?,
            ) = manager.publishHostPlaybackChange(trackChanged, seekPositionMs)
        },
    )
}
