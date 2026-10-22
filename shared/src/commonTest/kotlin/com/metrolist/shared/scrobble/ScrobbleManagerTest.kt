package com.metrolist.shared.scrobble

import com.metrolist.shared.api.ScrobbleApiException
import com.metrolist.shared.api.ScrobbleFailureDisposition
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.deviceconnect.DcScrobbleSession
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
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
        try {
            // Clear cached test accounts without opening the real platform settings.
            Settings.replaceSharedForTest(Settings(MapSettings()))
            ScrobbleSessions.restorePersistedAccounts()
        } finally {
            Settings.replaceSharedForTest(null)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun emptyRetryQueueParksAndNewWorkUsesItsDeadline() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "account", "token")
            ScrobbleSessions.connectLastFm(account.account, account.credential)
            var clockReads = 0
            var sends = 0
            ScrobbleManager(
                backgroundScope,
                {
                    clockReads++
                    testScheduler.currentTime
                },
                startRetryLoop = true,
                accountsOverride = { listOf(account) },
                submitOverride = { _, _, _, _, _, _, _ ->
                    sends++
                    Result.success(Unit)
                },
            )
            advanceTimeBy(5_001)
            runCurrent()
            val reads = clockReads
            advanceTimeBy(3_600_000)
            runCurrent()
            assertEquals(reads, clockReads)
            PendingScrobbleStore.enqueue(
                PendingScrobble(
                    "pending",
                    account.provider,
                    account.account,
                    "Track",
                    "Artist",
                    timestamp = 1,
                    nextAttemptAtMs = testScheduler.currentTime + 5_000,
                ),
            )
            runCurrent()
            advanceTimeBy(4_999)
            runCurrent()
            assertEquals(0, sends)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, sends)
            assertTrue(PendingScrobbleStore.all().isEmpty())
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
    fun cancelledOverlapRestoresOutgoingScrobbleProgress() {
        var now = 1_000L
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val manager = ScrobbleManager(scope, { now }, startRetryLoop = false)
        val outgoing = song("outgoing")
        manager.onSongStart(outgoing)
        now += 10_000L
        val snapshot = requireNotNull(manager.pauseAndGetSession())
        manager.onPlaybackInstanceStart(song("incoming"))
        now += 5_000L

        manager.resumePlaybackSession(
            outgoing,
            snapshot.copy(accumulatedPlayedMs = snapshot.accumulatedPlayedMs + 5_000L),
        )

        assertEquals(outgoing.id, manager.session()?.songId)
        assertEquals(snapshot.startedAtTimestamp, manager.session()?.startedAtTimestamp)
        assertEquals(15_000L, manager.playedMsForTest)
        now += 10_000L
        manager.onSongPause()
        assertEquals(25_000L, manager.playedMsForTest)
        scope.cancel()
    }

    @Test
    fun overlapFinalizesOutgoingThresholdWithoutReplacingIncomingSession() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            val sends = mutableListOf<String>()
            var now = 1_000L
            val manager =
                ScrobbleManager(
                    scope = this,
                    clock = { now },
                    startRetryLoop = false,
                    accountsOverride = { nowPlaying -> if (nowPlaying) emptyList() else listOf(account) },
                    submitOverride = { _, _, track, _, _, _, _ ->
                        sends += track
                        Result.success(Unit)
                    },
                ).apply {
                    minSongDuration = 0
                    scrobbleDelayPercent = 1f
                    scrobbleDelaySeconds = 600
                }
            val outgoing = song("outgoing")
            val incoming = song("incoming")

            manager.onSongStart(outgoing)
            now += 299_000L
            val outgoingSession = requireNotNull(manager.pauseAndGetSession())
            manager.onPlaybackInstanceStart(incoming)
            assertEquals(emptyList(), sends)
            now += 1_000L
            manager.scrobbleSessionIfThresholdReached(
                outgoing,
                outgoingSession.copy(accumulatedPlayedMs = outgoingSession.accumulatedPlayedMs + 1_000L),
            )
            withTimeout(2_000.milliseconds) { while (sends.isEmpty()) delay(1.milliseconds) }
            manager.onSongPause()

            assertEquals(listOf(outgoing.title), sends)
            assertEquals(incoming.id, manager.session()?.songId)
            assertEquals(1_000L, manager.playedMsForTest)
        }

    @Test
    fun repeatedPlayingStateDoesNotDropElapsedScrobbleTime() {
        var now = 1_000L
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val manager = ScrobbleManager(scope, { now }, startRetryLoop = false)
        val song = song()
        manager.onSongStart(song)
        now += 5_000L
        manager.onPlayerStateChanged(isPlaying = true, song = song)
        now += 7_000L
        manager.onSongPause()

        assertEquals(12_000L, manager.playedMsForTest)
        scope.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun changingSongWhilePlayingStartsNextScrobbleWithoutCountingPausedTime() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            val sends = mutableListOf<String>()
            var now = 1_000L
            val manager =
                ScrobbleManager(
                    scope = this,
                    clock = { now },
                    startRetryLoop = false,
                    accountsOverride = { nowPlaying -> if (nowPlaying) emptyList() else listOf(account) },
                    submitOverride = { _, _, track, _, _, _, _ ->
                        sends += track
                        Result.success(Unit)
                    },
                ).apply {
                    minSongDuration = 0
                    scrobbleDelayPercent = 1f
                    scrobbleDelaySeconds = 10
                }
            val first = song("first")
            val second = song("second").copy(title = "Next track")

            manager.onPlayerStateChanged(true, first)
            now += 11_000L
            manager.onPlayerStateChanged(true, second)
            runCurrent()
            now += 11_000L
            manager.onPlayerStateChanged(false, second)
            runCurrent()
            now += 120_000L
            manager.onPlayerStateChanged(false, second)
            runCurrent()

            assertEquals(listOf(first.title, second.title), sends)
            assertEquals(11_000L, manager.playedMsForTest)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun scrobblesCreditOnlyThePrimaryArtist() =
        runTest {
            val account = ScrobbleAccount(ScrobbleProvider.LAST_FM, "fake", "credential")
            val artists = mutableListOf<String>()
            var now = 1_000L
            val manager =
                ScrobbleManager(
                    scope = this,
                    clock = { now },
                    startRetryLoop = false,
                    accountsOverride = { nowPlaying -> if (nowPlaying) emptyList() else listOf(account) },
                    submitOverride = { _, artist, _, _, _, _, _ ->
                        artists += artist
                        Result.success(Unit)
                    },
                ).apply {
                    minSongDuration = 0
                    scrobbleDelayPercent = 1f
                    scrobbleDelaySeconds = 10
                }
            val credited =
                song().copy(
                    artists = listOf(ArtistTiny("a", "OMGkawaiiAngel"), ArtistTiny("b", "NEEDY GIRL OVERDOSE")),
                )

            manager.onPlayerStateChanged(true, credited)
            now += 11_000L
            manager.onPlayerStateChanged(false, credited)
            runCurrent()

            assertEquals(listOf("OMGkawaiiAngel"), artists)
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
    fun lastFmAuthenticationFailureLeavesAllAccountsIntact() =
        runTest {
            val lastFm = ScrobbleAccount(ScrobbleProvider.LAST_FM, "lastfm-user", "expired-session")
            val listenBrainz = ScrobbleAccount(ScrobbleProvider.LISTEN_BRAINZ, "listenbrainz-user", "valid-token")
            val submissions = mutableListOf<String>()
            Settings.shared.innerTubeCookie = "SAPISID=youtube-session"
            Settings.shared.discordAccessToken = "discord-access"
            Settings.shared.discordRefreshToken = "discord-refresh"
            ScrobbleSessions.connectLastFm(lastFm.account, lastFm.credential)
            ScrobbleSessions.connectListenBrainz(listenBrainz.account, listenBrainz.credential)
            val manager =
                testManager(
                    lastFm,
                    submissions,
                    submissionResult =
                        Result.failure(
                            ScrobbleApiException(
                                "expired",
                                ScrobbleFailureDisposition.AUTHENTICATION,
                            ),
                        ),
                )

            manager.onSongStart(song())
            withTimeout(2_000.milliseconds) {
                while (manager.session()?.completed != true) delay(1.milliseconds)
            }

            assertEquals(lastFm, ScrobbleSessions.current(ScrobbleProvider.LAST_FM))
            assertEquals(listenBrainz, ScrobbleSessions.current(ScrobbleProvider.LISTEN_BRAINZ))
            assertEquals("SAPISID=youtube-session", Settings.shared.innerTubeCookie)
            assertEquals("discord-access", Settings.shared.discordAccessToken)
            assertEquals("discord-refresh", Settings.shared.discordRefreshToken)
        }

    @Test
    fun nowPlayingAuthenticationFailureKeepsTheAccount() =
        runTest {
            val lastFm = ScrobbleAccount(ScrobbleProvider.LAST_FM, "lastfm-user", "expired-session")
            ScrobbleSessions.connectLastFm(lastFm.account, lastFm.credential)
            val attempted = CompletableDeferred<Unit>()
            val manager =
                ScrobbleManager(
                    scope = this,
                    clock = { 1_000L },
                    startRetryLoop = false,
                    accountsOverride = { nowPlaying -> if (nowPlaying) listOf(lastFm) else emptyList() },
                    nowPlayingOverride = { _, _ ->
                        attempted.complete(Unit)
                        Result.failure(
                            ScrobbleApiException(
                                "expired",
                                ScrobbleFailureDisposition.AUTHENTICATION,
                            ),
                        )
                    },
                )

            manager.onSongStart(song())
            attempted.await()

            assertEquals(lastFm, ScrobbleSessions.current(ScrobbleProvider.LAST_FM))
        }

    @Test
    fun retryAuthenticationFailureDropsOnlyTheFailedSubmission() =
        runTest {
            val lastFm = ScrobbleAccount(ScrobbleProvider.LAST_FM, "lastfm-user", "expired-session")
            ScrobbleSessions.connectLastFm(lastFm.account, lastFm.credential)
            val pending = pending("expired", lastFm.provider, lastFm.account)
            PendingScrobbleStore.upsert(pending)
            val submissions = mutableListOf<String>()

            testManager(
                lastFm,
                submissions,
                submissionResult =
                    Result.failure(
                        ScrobbleApiException(
                            "expired",
                            ScrobbleFailureDisposition.AUTHENTICATION,
                        ),
                    ),
            ).retryPendingScrobblesForTest()

            assertEquals(listOf(pending.track), submissions)
            assertEquals(lastFm, ScrobbleSessions.current(ScrobbleProvider.LAST_FM))
            assertEquals(emptyList(), PendingScrobbleStore.all())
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
