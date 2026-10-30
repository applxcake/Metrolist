package com.metrolist.shared.ui.mobile

import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.discord.DiscordAuthResult
import com.metrolist.shared.discord.DiscordAuthSession
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MobileWorkflowsTest {
    @Test
    fun largeBatchRetainsProgressThroughFailureAndDuplicateApproval() =
        runTest {
            val playlist = PlaylistEntity(id = "large", name = "Large")
            val songs = List(10_000) { SongItem("song$it", "Song $it", null, emptyList(), null) }
            val saved = mutableListOf<SongItem>()
            var fail = true
            val workflow =
                MobilePlaylistWorkflow(backgroundScope, { _, _ -> Result.success(playlist) }) { _, song, allowDuplicate ->
                    when {
                        song == songs[5000] && fail -> {
                            Result.failure(IllegalStateException())
                        }

                        song == songs[7500] && !allowDuplicate -> {
                            Result.failure(PlaylistSongAlreadyPresentException())
                        }

                        else -> {
                            saved += song
                            Result.success(Unit)
                        }
                    }
                }
            workflow.select(songs)
            workflow.addTo(playlist)
            runCurrent()
            assertEquals(songs.take(5000), saved)
            assertEquals(songs[5000], workflow.song)
            assertEquals(5000, workflow.songs.size)
            fail = false
            workflow.addTo(playlist)
            runCurrent()
            assertEquals(playlist, workflow.duplicate)
            assertEquals(songs[7500], workflow.song)
            workflow.addTo(playlist, allowDuplicate = true)
            runCurrent()
            assertEquals(songs, saved)
            assertEquals(PlaylistAddCompletion("Large", 10_000), workflow.completion)
            assertTrue(workflow.songs.isEmpty())
            assertNull(workflow.song)
        }

    @Test
    fun failedBrowserLaunchClearsOnlyTheSessionThatAttemptedIt() {
        val errors = mutableListOf<String>()
        val workflow = MobileAccountWorkflow(error = { errors += it })
        val first = DiscordAuthSession("https://discord.com/oauth2/authorize", "metrolist-auth://discord/callback", "verifier", "first")
        val second = first.copy(state = "second")
        workflow.startDiscordLogin(first)
        workflow.startDiscordLogin(second)
        workflow.failDiscordLogin(first)
        assertEquals(second, workflow.pendingSession)
        assertTrue(workflow.loginInProgress)
        assertTrue(errors.isEmpty())
        workflow.failDiscordLogin(second)
        assertNull(workflow.pendingSession)
        assertFalse(workflow.loginInProgress)
        assertEquals(listOf("discord_error_no_browser"), errors)
    }

    @Test
    fun discordRejectsWrongStateAndStaleExchange() =
        runTest {
            val pending = CompletableDeferred<DiscordAuthResult>()
            val connected = mutableListOf<String>()
            val errors = mutableListOf<String>()
            val login =
                MobileAccountWorkflow(
                    exchange = { _, _ -> pending.await() },
                    connect = { connected += it.accessToken },
                    error = { errors += it },
                )
            val first = DiscordAuthSession("", "metrolist://discord", "verifier", "first")
            val second = first.copy(state = "second")
            login.startDiscordLogin(first)
            assertTrue(login.handleDiscordCallback("metrolist://discord?code=secret&state=wrong"))
            assertEquals(listOf("discord_error_token_exchange_failed"), errors)
            assertEquals(first, login.pendingSession)
            login.startDiscordLogin(first)
            val callback = backgroundScope.launch { login.handleDiscordCallback("metrolist://discord?code=secret&state=first") }
            runCurrent()
            login.startDiscordLogin(second)
            assertTrue(login.handleDiscordCallback("metrolist://discord?code=old&state=first"))
            assertEquals(second, login.pendingSession)
            pending.complete(DiscordAuthResult("token", "refresh", 1L, ""))
            callback.join()
            assertTrue(connected.isEmpty())
            assertTrue(login.loginInProgress)
            login.expire(first)
            assertTrue(login.loginInProgress)
            login.expire(second)
            assertFalse(login.loginInProgress)
            assertEquals("discord_error_timeout", errors.last())
        }

    @Test
    fun discordOAuthCallbackExchangesOnceAndRejectsForeignRedirects() =
        runTest {
            val session =
                DiscordAuthSession("https://discord.com/oauth2/authorize", "metrolist-auth://discord/callback", "verifier", "state")
            val exchanged = mutableListOf<Pair<String, DiscordAuthSession>>()
            val connected = mutableListOf<String>()
            val errors = mutableListOf<String>()
            val login =
                MobileAccountWorkflow(
                    exchange = { code, pending ->
                        exchanged += code to pending
                        DiscordAuthResult("access", "refresh", 3600, "")
                    },
                    connect = { connected += it.accessToken },
                    error = { errors += it },
                )
            login.startDiscordLogin(session)
            assertFalse(login.handleDiscordCallback("metrolist-auth://discord/callback/other?code=wrong&state=state"))
            assertTrue(login.loginInProgress)
            val callback = "metrolist-auth://discord/callback?code=authorization%20code&state=state"
            assertTrue(login.handleDiscordCallback(callback))
            assertEquals(listOf("authorization code" to session), exchanged)
            assertEquals(listOf("access"), connected)
            assertFalse(login.handleDiscordCallback(callback))
            assertNull(login.pendingSession)
            assertFalse(login.loginInProgress)
            assertTrue(errors.isEmpty())

            login.startDiscordLogin(session)
            assertTrue(login.handleDiscordCallback("metrolist-auth://discord/callback?error=access_denied&state=state"))
            assertEquals(listOf("discord_error_denied"), errors)
            assertFalse(login.loginInProgress)
            assertEquals(1, exchanged.size)
        }

    @Test
    fun cancelledVideoLookupCannotOpenPlayerOrShowFailure() =
        runTest {
            val result = CompletableDeferred<Boolean>()
            var opened = false
            val lookup = MobileVideoLookup(backgroundScope, { withContext(NonCancellable) { result.await() } }, { opened = true })
            lookup.play("video")
            runCurrent()
            lookup.cancel()
            result.complete(true)
            runCurrent()
            assertFalse(opened)
            assertNull(lookup.failedVideoId)
        }

    @Test
    fun playlistCreationUsesSelectedDestinationAndRetainsFailureForRetry() =
        runTest {
            val playlist = PlaylistEntity(id = "stored", name = "Mine", browseId = "PLremote")
            val destinations = mutableListOf<Pair<String, Boolean>>()
            var fail = true
            val workflow =
                MobilePlaylistWorkflow(
                    scope = backgroundScope,
                    canCreateRemote = { true },
                    create = { name, local ->
                        destinations += name to local
                        if (fail) Result.failure(IllegalStateException()) else Result.success(playlist)
                    },
                    add = { _, _, _ -> Result.success(Unit) },
                )
            workflow.showCreate()
            assertFalse(workflow.createLocally)
            workflow.name = " Mine "
            workflow.createPlaylist()
            runCurrent()
            assertTrue(workflow.failed)
            assertTrue(workflow.creating)
            assertEquals(" Mine ", workflow.name)
            workflow.createLocally = true
            fail = false
            workflow.createPlaylist()
            runCurrent()
            assertEquals(listOf("Mine" to false, "Mine" to true), destinations)
            assertFalse(workflow.creating)
            assertFalse(workflow.busy)
        }

    @Test
    fun playlistDuplicateFailureAndRetryStayWithSelectedSong() =
        runTest {
            val playlist = PlaylistEntity(id = "LPtest", name = "Mine")
            val song = SongItem("song", "Song", null, emptyList(), null)
            val attempts = mutableListOf<Boolean>()
            val workflow =
                MobilePlaylistWorkflow(
                    backgroundScope,
                    create = { _, _ -> Result.success(playlist) },
                    add = { _, _, allowDuplicate ->
                        attempts += allowDuplicate
                        if (!allowDuplicate) {
                            Result.failure(
                                PlaylistSongAlreadyPresentException(),
                            )
                        } else {
                            Result.failure(IllegalStateException())
                        }
                    },
                )
            workflow.select(song)
            workflow.addTo(playlist)
            assertTrue(workflow.busy)
            workflow.dismissSong()
            assertEquals(song, workflow.song)
            runCurrent()
            assertEquals(playlist, workflow.duplicate)
            workflow.addTo(playlist, allowDuplicate = true)
            runCurrent()
            assertNull(workflow.duplicate)
            assertTrue(workflow.failed)
            assertEquals(song, workflow.song)
            assertEquals(listOf(false, true), attempts)
        }

    @Test
    fun batchSaveRetainsQueueOrderAndDuplicateOccurrences() =
        runTest {
            val playlist = PlaylistEntity(id = "LPqueue", name = "Queue")
            val first = SongItem("first", "First", null, emptyList(), null)
            val second = first.copy(id = "second")
            val saved = mutableListOf<SongItem>()
            val workflow =
                MobilePlaylistWorkflow(backgroundScope, { _, _ -> Result.success(playlist) }) { _, song, _ ->
                    saved += song
                    Result.success(Unit)
                }
            workflow.select(listOf(first, second, first))
            workflow.name = "Queue"
            workflow.createPlaylist()
            runCurrent()
            assertEquals(listOf(first, second, first), saved)
            assertTrue(workflow.songs.isEmpty())
            assertFalse(workflow.busy)
        }

    @Test
    fun batchRetryDoesNotRepeatAlreadySavedPrefix() =
        runTest {
            val playlist = PlaylistEntity(id = "LPqueue", name = "Queue")
            val first = SongItem("first", "First", null, emptyList(), null)
            val second = first.copy(id = "second")
            val saved = mutableListOf<String>()
            var fail = true
            val workflow =
                MobilePlaylistWorkflow(backgroundScope, { _, _ -> Result.success(playlist) }) { _, song, _ ->
                    if (song.id == "second" && fail) {
                        Result.failure(IllegalStateException())
                    } else {
                        saved += song.id
                        Result.success(Unit)
                    }
                }
            workflow.select(listOf(first, second, first))
            workflow.addTo(playlist)
            runCurrent()
            assertEquals(listOf(second, first), workflow.songs)
            assertEquals(listOf("first"), saved)
            assertTrue(workflow.failed)
            fail = false
            workflow.addTo(playlist)
            runCurrent()
            assertEquals(listOf("first", "second", "first"), saved)
            assertEquals(PlaylistAddCompletion("Queue", 3), workflow.completion)
            assertNull(workflow.song)
            assertFalse(workflow.failed)
        }

    @Test
    fun batchDuplicateConfirmationResumesAtBlockedOccurrence() =
        runTest {
            val playlist = PlaylistEntity(id = "LPqueue", name = "Queue")
            val song = SongItem("song", "Song", null, emptyList(), null)
            val saved = mutableListOf<SongItem>()
            val workflow =
                MobilePlaylistWorkflow(backgroundScope, { _, _ -> Result.success(playlist) }) { _, target, allowDuplicate ->
                    if (target in saved && !allowDuplicate) {
                        Result.failure(PlaylistSongAlreadyPresentException())
                    } else {
                        saved += target
                        Result.success(Unit)
                    }
                }
            workflow.select(listOf(song, song, song))
            workflow.addTo(playlist)
            runCurrent()
            assertEquals(listOf(song), saved)
            assertEquals(playlist, workflow.duplicate)
            workflow.addTo(playlist, allowDuplicate = true)
            runCurrent()
            assertEquals(listOf(song, song), saved)
            assertEquals(playlist, workflow.duplicate)
            assertEquals(listOf(song), workflow.songs)
            assertNull(workflow.completion)
            workflow.addTo(playlist, allowDuplicate = true)
            runCurrent()
            assertEquals(listOf(song, song, song), saved)
            assertEquals(PlaylistAddCompletion("Queue", 3), workflow.completion)
            assertTrue(workflow.songs.isEmpty())
        }
}
