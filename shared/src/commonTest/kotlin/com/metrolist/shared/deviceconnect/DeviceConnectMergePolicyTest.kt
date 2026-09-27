package com.metrolist.shared.deviceconnect

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceConnectMergePolicyTest {
    @Test
    fun automaticMergeRequiresOneUnchangedSideWhenQueuesDiverge() {
        val local = snapshot("local", "base", "first")
        val remote = snapshot("remote", "remote-revision", "second")

        assertEquals(false, selectLocalMergePlayback(local, remote, false, "base", "local", null))
        assertEquals(
            true,
            selectLocalMergePlayback(
                local.copy(queueStateId = "local-revision"),
                remote.copy(queueStateId = "base"),
                false,
                "base",
                "local",
                null,
            ),
        )
        assertNull(selectLocalMergePlayback(local.copy(queueStateId = "local-revision"), remote, false, "base", "local", null))
        assertNull(selectLocalMergePlayback(local, remote, false, null, "local", null))
        assertEquals(false, selectLocalMergePlayback(local, remote, true, null, "remote", "remote"))
        assertEquals(
            true,
            selectLocalMergePlayback(local.copy(playback = local.playback.copy(playing = true)), remote, true, null, "remote", "remote"),
        )
    }

    private fun snapshot(
        member: String,
        queueStateId: String,
        songId: String,
    ) = DcPlaybackSnapshot(
        sessionId = member,
        revision = 1,
        queueRevision = 1,
        trackRevision = 1,
        playback =
            DcLocalPlaybackState(
                queue = MusicQueueSnapshot(displayedItems = listOf(SongItem(songId, songId, null, emptyList(), null))),
            ),
        members = setOf(member),
        queueStateId = queueStateId,
    )
}
