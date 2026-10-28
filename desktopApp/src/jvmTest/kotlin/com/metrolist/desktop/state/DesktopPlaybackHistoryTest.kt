package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.DesktopPlaybackHistory
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopPlaybackHistoryTest {
    @Test
    fun metadataUpdatesPreserveListeningAndRepeatCreatesSeparateCompletedSessions() =
        runBlocking {
            var now = 1_000L
            val recorded = mutableListOf<Pair<SongItem, Long>>()
            val history = DesktopPlaybackHistory({ now }, { song, time -> recorded += song to time })
            history.restart(song, true)
            now += 20_000L
            val enriched = song.copy(duration = 120L)
            history.updateMetadata(enriched)
            history.onPlayingChanged(true)
            now += 20_000L
            val first = history.restart(enriched, true)!!
            history.recordPreviousSong(first.first, first.second, true, 30_000L, false)
            now += 40_000L
            val second = history.restart(enriched, true)!!
            history.recordPreviousSong(second.first, second.second, true, 30_000L, false)
            assertEquals(listOf(enriched to 40_000L, enriched to 40_000L), recorded)
            assertEquals(0L, history.elapsedMs())
        }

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
