package com.metrolist.android.playback

import androidx.media3.common.C
import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.models.playbackPersistenceJson
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackProgressPolicyTest {
    @Test
    fun pausedRestoreKeepsSeekProgressUntilPlaybackIsPrepared() {
        val saved =
            PersistPlayerState(
                playWhenReady = false,
                repeatMode = 0,
                shuffleModeEnabled = false,
                volume = 1f,
                currentPosition = 13_471L,
                currentMediaItemIndex = 0,
                playbackState = 1,
                queueSongs = listOf(song(268L)),
            )
        val restored =
            playbackPersistenceJson.decodeFromString(
                PersistPlayerState.serializer(),
                playbackPersistenceJson.encodeToString(PersistPlayerState.serializer(), saved),
            )
        val duration = playbackDurationMs(C.TIME_UNSET, restored.queueSongs.single(), playbackPrepared = false)

        assertEquals(268_000L, duration)
        assertEquals(13_471L, restored.currentPosition)
        assertEquals(0.05026, restored.currentPosition.toDouble() / duration, 0.00001)
    }

    @Test
    fun pendingQueueSelectionDoesNotInheritPreviousStreamsDuration() {
        assertEquals(268_000L, playbackDurationMs(60_000L, song(268L), playbackPrepared = false))
        assertEquals(0L, playbackDurationMs(60_000L, null, playbackPrepared = false))
    }

    @Test
    fun preparedStreamPublishesMeasuredDurationWhileLoadingRetainsMetadata() {
        assertEquals(270_123L, playbackDurationMs(270_123L, song(268L), playbackPrepared = true))
        assertEquals(268_000L, playbackDurationMs(C.TIME_UNSET, song(268L), playbackPrepared = true))
        assertEquals(0L, playbackDurationMs(C.TIME_UNSET, song(null), playbackPrepared = false))
    }

    private fun song(duration: Long?) =
        SongItem(id = "song", title = "Song", thumbnail = null, artists = emptyList(), album = null, duration = duration)
}
