package com.metrolist.shared.ui.mobile

import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import com.metrolist.shared.db.historyChanges
import com.metrolist.shared.db.recordHistoryPlay
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant

class MobileStatisticsTest {
    @Test
    fun historyChangeIncludesPlaysAfterTheInitialQuery() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val path = Files.createTempFile("mobile-statistics", ".db")
            Files.delete(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            var now = Instant.parse("2026-10-30T12:00:00Z")
            val clock =
                object : Clock {
                    override fun now(): Instant = now
                }
            val snapshots = Channel<HistoryStatisticsSnapshot>(Channel.CONFLATED)
            try {
                val song = SongItem("song", "Song", null, emptyList(), null)
                database.recordHistoryPlay(song, now.toEpochMilliseconds() - 1000)
                val observer =
                    launch {
                        database.historyChanges().collectLatest {
                            snapshots.send(database.loadMobileStatistics(StatisticsPeriod.WEEK, clock))
                        }
                    }
                try {
                    withTimeout(10_000) {
                        assertEquals(1, snapshots.receive().totals.playCount)
                        now = Instant.parse("2026-10-30T12:05:00Z")
                        database.recordHistoryPlay(song, now.toEpochMilliseconds() - 1000)
                        var snapshot = snapshots.receive()
                        while (snapshot.totals.playCount != 2) snapshot = snapshots.receive()
                        assertEquals(2, snapshot.songs.single().playCount)
                    }
                } finally {
                    observer.cancel()
                    observer.join()
                }
            } finally {
                database.close()
                Files.deleteIfExists(path)
                Settings.replaceSharedForTest(null)
            }
        }
}
