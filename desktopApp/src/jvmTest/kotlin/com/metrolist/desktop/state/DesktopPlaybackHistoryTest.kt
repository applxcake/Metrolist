package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.DesktopPlaybackHistory
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopPlaybackHistoryTest {
    private val song = SongItem(id = "played", title = "Played", artists = emptyList(), thumbnail = null, album = null)

    @Test
    fun accumulatedPlaybackExcludesPausesAndHonorsReportingGate() =
        runBlocking {
            var now = 1_000L
            val recorded = mutableListOf<Pair<SongItem, Long>>()
            val history = DesktopPlaybackHistory({ now }, { song, playedMs -> recorded += song to playedMs })
            history.reset(song.id, song)
            history.onPlayingChanged(true)
            now += 2_000
            history.onPlayingChanged(false)
            now += 20_000
            history.onPlayingChanged(true)
            now += 3_000
            assertEquals(5_000L, history.elapsedMs())
            history.recordPreviousSong(song, history.elapsedMs()!!, true, 6_000L, false)
            history.recordPreviousSong(song, history.elapsedMs()!!, false, 4_000L, false)
            history.recordPreviousSong(song, history.elapsedMs()!!, true, 4_000L, true)
            assertEquals(emptyList(), recorded)
            history.recordPreviousSong(song, history.elapsedMs()!!, true, 4_000L, false)
            assertEquals(listOf(song to 5_000L), recorded)
            history.reset(null, null)
            assertNull(history.elapsedMs())
        }
}
