package com.metrolist.shared.utils

import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

class ScrobbleManagerTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        ScrobbleSessions.restorePersistedAccounts()
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun pausedTimeIsNotCountedWhenSongStops() {
        var now = 1_000L
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val manager = ScrobbleManager(scope, { now }, startRetryLoop = false)
        manager.onSongStart(song())
        now += 10_000L
        manager.onSongPause()
        now += 120_000L
        manager.onSongStop()

        assertEquals(10_000L, manager.playedMsForTest)
        scope.cancel()
    }

    @Test
    fun playbackWithoutScrobbleAccountStartsNoTicker() {
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val manager = ScrobbleManager(scope, { 1_000L }, startRetryLoop = false)

        manager.onSongStart(song())

        assertFalse(manager.hasActiveTickerForTest)
        scope.cancel()
    }

    @Test
    fun persistedLastFmSessionIsRestoredAfterProcessRestart() {
        Settings.shared.lastFmUsername = "user"
        Settings.shared.lastFmSession = "session"
        LastFM.sessionKey = null

        ScrobbleSessions.restorePersistedAccounts()

        assertEquals("session", LastFM.sessionKey)
        assertEquals("user", ScrobbleSessions.current(ScrobbleProvider.LAST_FM)?.account)
    }

    @Test
    fun repeatedPlaybackCreatesFreshInstance() {
        var now = 1_000L
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val manager = ScrobbleManager(scope, { now }, startRetryLoop = false)
        val song = song()
        manager.onSongStart(song)
        val firstStart = manager.startedAtForTest
        now += 60_000L
        manager.onPlaybackInstanceStart(song)

        assertNotEquals(firstStart, manager.startedAtForTest)
        assertEquals(0L, manager.playedMsForTest)
        scope.cancel()
    }

    private fun song() =
        SongItem(
            id = "song",
            title = "Song",
            thumbnail = null,
            artists = listOf(ArtistTiny(null, "Artist")),
            album = null,
            duration = 300,
        )
}
