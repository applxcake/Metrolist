package com.metrolist.shared.utils

import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.deviceconnect.DcScrobbleSession
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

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
    fun reportingHandoffPreservesScrobbleIdentityAndProgress() {
        var now = 1_000L
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val owner = ScrobbleManager(scope, { now }, startRetryLoop = false)
        val song = song()
        owner.onSongStart(song)
        now += 10_000L
        owner.onSongPause()
        val session = requireNotNull(owner.session())
        owner.setReportingEnabled(false, song, playing = false)

        val successor = ScrobbleManager(scope, { now }, startRetryLoop = false)
        successor.setReportingEnabled(false, song, playing = false, session = session)
        successor.setReportingEnabled(true, song, playing = true, session = session)

        assertEquals(session.startedAtTimestamp, successor.session()?.startedAtTimestamp)
        assertEquals(session.accumulatedPlayedMs, successor.session()?.accumulatedPlayedMs)
        scope.cancel()
    }

    @Test
    fun promotionImportsFinalCompletedSnapshotWithoutResending() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            val sends = mutableListOf<String>()
            val track = song()
            val manager = testManager(account, sends)
            val incomplete = DcScrobbleSession(track.id, 1L, 1_000L, completed = false, pending = false)

            manager.setReportingEnabled(false, track, playing = false, session = incomplete)
            manager.setReportingEnabled(true, track, playing = true, session = incomplete.copy(completed = true))
            delay(20.milliseconds)

            assertTrue(requireNotNull(manager.session()).completed)
            assertEquals(emptyList(), sends)
        }

    @Test
    fun returningStandaloneWaitsForInFlightSubmissionInsteadOfResending() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            val sends = mutableListOf<String>()
            val submissionGate = CompletableDeferred<Unit>()
            val owner = testManager(account, sends, submissionGate)
            val track = song()

            owner.onSongStart(track)
            withTimeout(2_000.milliseconds) { while (sends.size != 1) delay(1.milliseconds) }
            owner.setReportingEnabled(false, track, playing = false)
            owner.setReportingEnabled(true, track, playing = true, session = null)
            submissionGate.complete(Unit)
            withTimeout(2_000.milliseconds) { while (owner.session()?.pending == true) delay(1.milliseconds) }
            owner.onPlayerStateChanged(isPlaying = true, song = track)
            delay(20.milliseconds)

            assertTrue(requireNotNull(owner.session()).completed)
            assertEquals(listOf(track.title), sends)
        }

    @Test
    fun failedSubmissionIsPersistedAfterDemotion() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            ScrobbleSessions.connectLastFm(account.account, account.credential)
            val sends = mutableListOf<String>()
            val submissionGate = CompletableDeferred<Unit>()
            val manager =
                testManager(
                    account,
                    sends,
                    submissionGate,
                    Result.failure(IllegalStateException("network failure")),
                )
            val track = song()

            manager.onSongStart(track)
            withTimeout(2_000.milliseconds) { while (sends.size != 1) delay(1.milliseconds) }
            manager.setReportingEnabled(false, track, playing = false)
            submissionGate.complete(Unit)
            withTimeout(2_000.milliseconds) { while (PendingScrobbleStore.all().isEmpty()) delay(1.milliseconds) }

            assertEquals(track.title, PendingScrobbleStore.all().single().track)
        }

    @Test
    fun retrySkipsMismatchedAccountAndContinuesOtherEntries() =
        runTest {
            val lastFm = ScrobbleAccount(ScrobbleProvider.LAST_FM, "current", "credential")
            val listenBrainz = ScrobbleAccount(ScrobbleProvider.LISTEN_BRAINZ, "valid", "token")
            ScrobbleSessions.connectLastFm(lastFm.account, lastFm.credential)
            ScrobbleSessions.connectListenBrainz(listenBrainz.account, listenBrainz.credential)
            val mismatched = pending("stale", lastFm.provider, "former")
            val valid = pending("valid", listenBrainz.provider, listenBrainz.account)
            PendingScrobbleStore.upsert(mismatched)
            PendingScrobbleStore.upsert(valid)
            val sends = mutableListOf<String>()

            testManager(lastFm, sends).retryPendingScrobblesForTest()

            assertEquals(listOf(valid.track), sends)
            assertEquals(listOf(mismatched), PendingScrobbleStore.all())
        }

    @Test
    fun importingNewPlaybackClearsOldInFlightState() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            val sends = mutableListOf<String>()
            val submissionGate = CompletableDeferred<Unit>()
            val manager = testManager(account, sends, submissionGate)
            val first = song()
            val replacement = song(id = "replacement")

            manager.onSongStart(first)
            withTimeout(2_000.milliseconds) { while (sends.size != 1) delay(1.milliseconds) }
            manager.setReportingEnabled(
                false,
                replacement,
                playing = false,
                session = DcScrobbleSession(replacement.id, 2L, 0L, false, false),
            )

            assertFalse(requireNotNull(manager.session()).pending)
            submissionGate.complete(Unit)
        }

    @Test
    fun followerDoesNotRetryPersistedScrobblesButStandaloneDoes() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            ScrobbleSessions.connectLastFm(account.account, account.credential)
            val pending =
                PendingScrobble(
                    id = "pending",
                    provider = account.provider,
                    account = account.account,
                    track = "Song",
                    artist = "Artist",
                    album = null,
                    albumArtist = null,
                    duration = 300,
                    timestamp = 1L,
                    attemptCount = 1,
                    nextAttemptAtMs = 0L,
                )
            PendingScrobbleStore.upsert(pending)
            val sends = mutableListOf<String>()
            val follower = testManager(account, sends)
            follower.setReportingEnabled(false, song(), playing = false)

            follower.retryPendingScrobblesForTest()
            assertEquals(emptyList(), sends)
            assertEquals(listOf(pending), PendingScrobbleStore.all())

            val standalone = testManager(account, sends)
            standalone.retryPendingScrobblesForTest()

            assertEquals(listOf(pending.track), sends)
            assertEquals(emptyList(), PendingScrobbleStore.all())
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

    private fun TestScope.testManager(
        account: ScrobbleAccount,
        sends: MutableList<String>,
        submissionGate: CompletableDeferred<Unit>? = null,
        submissionResult: Result<Unit> = Result.success(Unit),
    ) = ScrobbleManager(
        scope = this,
        clock = { 1_000L },
        startRetryLoop = false,
        accountsOverride = { nowPlaying -> if (nowPlaying) emptyList() else listOf(account) },
        submitOverride = { _, _, track, _, _, _, _ ->
            sends += track
            submissionGate?.await()
            submissionResult
        },
    ).apply {
        minSongDuration = 0
        scrobbleDelayPercent = 0f
        scrobbleDelaySeconds = 0
    }

    private fun pending(
        id: String,
        provider: ScrobbleProvider,
        account: String,
    ) = PendingScrobble(
        id = id,
        provider = provider,
        account = account,
        track = id,
        artist = "Artist",
        duration = 300,
        timestamp = 1L,
    )

    private fun song(id: String = "song") =
        SongItem(
            id = id,
            title = "Song",
            thumbnail = null,
            artists = listOf(ArtistTiny(null, "Artist")),
            album = null,
            duration = 300,
        )
}
