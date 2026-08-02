package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MusicPlayerRestoreTest {
    @Test
    fun failedPausedLoadDoesNotPublishADeadCurrentSong() {
        val player = MusicPlayer()
        val song = SongItem("id", "Title", null, emptyList(), null)

        assertFalse(
            player.playPaused(
                song,
                PlaybackResource(
                    videoId = song.id,
                    url = "/path/that/does/not/exist.wav",
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null,
                ),
            ),
        )
        assertNull(player.currentSong.value)
        assertNotNull(player.loadFailure.value)

        player.release()
    }
}
