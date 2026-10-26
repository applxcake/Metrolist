package com.metrolist.shared.state

import com.metrolist.shared.api.SongVote
import com.metrolist.shared.api.reconcileSongVotes
import com.metrolist.shared.constants.LikedSongsCustomOrdersJsonKey
import com.metrolist.shared.constants.LikedSongsOrderAccountKey
import com.metrolist.shared.constants.LikedSongsOrderCustomizedKey
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.sortedForLikedPlaylist
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.russhwolf.settings.Settings as KmpSettings

class SongLikeStateTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun overlappingRefreshesShareOneRequestAndKeepRemoteOrder() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val response = CompletableDeferred<List<SongItem>>()
            var duplicateCalls = 0
            val first =
                async {
                    SongLikeState.refreshLikesFromRemote {
                        started.complete(Unit)
                        response.await()
                    }
                }
            started.await()
            assertTrue(SongLikeState.isRefreshing)
            val second =
                async {
                    SongLikeState.refreshLikesFromRemote {
                        duplicateCalls++
                        emptyList()
                    }
                }
            runCurrent()
            val remote = (1..1500).map { testSong.copy(id = "song-$it") }
            response.complete(remote)
            assertTrue(first.await())
            assertTrue(second.await())
            assertEquals(0, duplicateCalls)
            assertEquals(remote, SongLikeState.likedSongs)
            assertFalse(SongLikeState.isRefreshing)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun cancellingRefreshClearsLoadingAndReleasesJoinedCallers() =
        runTest {
            val started = CompletableDeferred<Unit>()
            val response = CompletableDeferred<List<SongItem>>()
            val first =
                async {
                    SongLikeState.refreshLikesFromRemote {
                        started.complete(Unit)
                        response.await()
                    }
                }
            started.await()
            val second = async { SongLikeState.refreshLikesFromRemote { error("Duplicate request") } }
            runCurrent()
            first.cancelAndJoin()
            assertFalse(second.await())
            assertFalse(SongLikeState.isRefreshing)
            assertTrue(SongLikeState.refreshLikesFromRemote { listOf(testSong) })
        }

    @Test
    fun failedRefreshClearsLoadingAndPreservesSnapshot() =
        runTest {
            SongLikeState.replaceLikesLocally(listOf(testSong))
            assertFalse(SongLikeState.refreshLikesFromRemote { error("Offline") })
            assertFalse(SongLikeState.isRefreshing)
            assertEquals(listOf(testSong), SongLikeState.likedSongs)
        }

    private lateinit var backing: MapSettings
    private val testSong =
        SongItem(
            id = "test_song_123",
            title = "Test Song",
            thumbnail = null,
            artists = listOf(ArtistTiny(id = null, name = "Test Artist")),
            album = null,
        )

    @BeforeTest
    fun setUp() {
        backing = MapSettings()
        Settings.replaceSharedForTest(Settings(backing))
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(emptyList())
    }

    @AfterTest
    fun tearDown() {
        Settings.shared.pendingSongVotesJson = "{}"
        Settings.shared.dislikedSongIds = ""
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(emptyList())
        Settings.replaceSharedForTest(null)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun refreshFromSettingsReplacesSnapshotsAndInvalidatesPendingRefresh() {
        val previous = testSong.copy(id = "previous-account-song")
        SongLikeState.replaceLikesLocally(listOf(previous))
        val (pendingGeneration, pendingSnapshot) = SongLikeState.beginRemoteRefresh()
        val restored = testSong.copy(id = "restored-account-song")
        Settings.shared.likedSongsJson = Json.encodeToString(listOf(restored))
        Settings.shared.dislikedSongIds = "restored-disliked-song"

        SongLikeState.refreshFromSettings()

        assertEquals(listOf(restored), SongLikeState.likedSongsFlow.value)
        assertEquals(setOf(restored.id), SongLikeState.likedSongIds)
        assertTrue(SongLikeState.isLiked(restored.id))
        assertFalse(SongLikeState.isLiked(previous.id))
        assertEquals(setOf("restored-disliked-song"), SongLikeState.dislikedSongIds)
        assertFalse(SongLikeState.applyRemoteRefresh(pendingGeneration, listOf(previous), pendingSnapshot))
        assertEquals(listOf(restored), SongLikeState.likedSongsFlow.value)

        Settings.shared.dislikedSongIds = ""
        SongLikeState.refreshFromSettings()
    }

    @Test
    fun cachedLikeIdsFollowReplacementRemovalAndEmptySnapshots() {
        val second = testSong.copy(id = "second")
        SongLikeState.replaceLikesLocally(listOf(testSong, second))
        assertEquals(setOf(testSong.id, second.id), SongLikeState.likedSongIds)
        SongLikeState.replaceLikesFromRemote(listOf(second))
        assertFalse(SongLikeState.isLiked(testSong.id))
        assertTrue(SongLikeState.isLiked(second.id))
        SongLikeState.replaceLikesFromRemote(emptyList())
        assertEquals(emptySet(), SongLikeState.likedSongIds)
    }

    @Test
    fun dateSortPreservesRemoteRecencyAfterRestartAndNewLocalLike() {
        val newestRemote = testSong.copy(id = "newest-remote")
        val oldestRemote = testSong.copy(id = "oldest-remote")
        SongLikeState.replaceLikesFromRemote(listOf(newestRemote, oldestRemote))
        SongLikeState.refreshFromSettings()
        val localLike = testSong.copy(id = "new-local-like")
        SongLikeState.addLike(localLike)
        SongLikeState.refreshFromSettings()

        assertEquals(
            listOf(localLike, newestRemote, oldestRemote),
            SongLikeState.likedSongsFlow.value.sortedForLikedPlaylist(PlaylistSongSort.DATE_ADDED, SortDirection.DESCENDING),
        )
        assertEquals(
            listOf(oldestRemote, newestRemote, localLike),
            SongLikeState.likedSongsFlow.value.sortedForLikedPlaylist(PlaylistSongSort.DATE_ADDED, SortDirection.ASCENDING),
        )
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun testIsLikedTogglesCorrectly() =
        runTest {
            val changes = mutableListOf<List<String>>()
            backgroundScope.launch {
                SongLikeState.likedSongsFlow.collect { songs -> changes.add(songs.map { it.id }) }
            }
            runCurrent()
            assertFalse(SongLikeState.isLiked(testSong.id))

            val liked = SongLikeState.toggleLike(testSong)
            runCurrent()
            assertTrue(liked)
            assertTrue(SongLikeState.isLiked(testSong.id))

            val unliked = SongLikeState.toggleLike(testSong)
            runCurrent()
            assertFalse(unliked)
            assertFalse(SongLikeState.isLiked(testSong.id))
            assertEquals(listOf(emptyList(), listOf(testSong.id), emptyList()), changes)
        }

    @Test
    fun backgroundUpdatesSurviveForLaterReadersAndPersistence() =
        runTest {
            SongLikeState.initialize()
            withContext(Dispatchers.Default) {
                SongLikeState.replaceLikesFromRemote(listOf(testSong))
            }

            assertEquals(listOf(testSong), SongLikeState.likedSongs)
            assertEquals(listOf(testSong), SongLikeState.likedSongsFlow.value)
            assertTrue(Settings.shared.likedSongsJson.contains(testSong.id))
        }

    @Test
    fun addingMixedSelectionsKeepsExistingLikesAndIgnoresDuplicates() {
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        val added = testSong.copy(id = "new-song")
        val selected = listOf(testSong, added, added)
        assertEquals(1, SongLikeState.addLikes(selected))
        assertEquals(listOf(added, testSong), SongLikeState.likedSongsFlow.value)
        assertEquals(0, SongLikeState.addLikes(selected))
        assertEquals(listOf(added, testSong), SongLikeState.likedSongsFlow.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun bulkLikesPublishAndPersistOnceAndDeliverEveryNewLike() =
        runTest {
            val existing = testSong.copy(id = "existing")
            SongLikeState.replaceLikesLocally(listOf(existing), orderCustomized = true)
            val added = (1..100).map { testSong.copy(id = "added-$it") }
            Settings.shared.dislikedSongIds = added.first().id
            SongLikeState.refreshFromSettings()
            val writes = mutableMapOf<String, Int>()
            Settings.replaceSharedForTest(
                Settings(
                    object : KmpSettings by backing {
                        override fun putString(
                            key: String,
                            value: String,
                        ) {
                            writes[key] = (writes[key] ?: 0) + 1
                            backing.putString(key, value)
                        }
                    },
                ),
            )
            val snapshots = mutableListOf<List<SongItem>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                SongLikeState.likedSongsFlow.collect { snapshots.add(it) }
            }
            val events = async(UnconfinedTestDispatcher(testScheduler)) { SongLikeState.newLikes.take(added.size).toList() }

            assertEquals(100, SongLikeState.addLikes(listOf(existing) + added + added))
            assertEquals(added, events.await())
            assertEquals(listOf(listOf(existing), added.asReversed() + existing), snapshots)
            assertEquals(1, writes["likedSongsJson"])
            assertEquals(1, writes["pendingSongVotesJson"])
            assertEquals(1, writes[LikedSongsCustomOrdersJsonKey])
            assertFalse(SongLikeState.isDisliked(added.first().id))
            assertEquals(added.associate { it.id to SongVote.LIKE }, pendingVotes())
            SongLikeState.refreshFromSettings()
            assertEquals(added.asReversed() + existing, SongLikeState.likedSongs)
        }

    @Test
    fun bulkUnlikePersistsOnceAndKeepsOtherPendingVotes() {
        val songs = (1..100).map { testSong.copy(id = "liked-$it") }
        SongLikeState.replaceLikesLocally(songs, orderCustomized = true)
        Settings.shared.pendingSongVotesJson = Json.encodeToString(mapOf("other" to SongVote.DISLIKE))
        val writes = mutableMapOf<String, Int>()
        Settings.replaceSharedForTest(
            Settings(
                object : KmpSettings by backing {
                    override fun putString(
                        key: String,
                        value: String,
                    ) {
                        writes[key] = (writes[key] ?: 0) + 1
                        backing.putString(key, value)
                    }
                },
            ),
        )
        val removed = songs.dropLast(1)
        assertEquals(removed.size, SongLikeState.removeLikes(removed.map { it.id } + removed.first().id + "missing"))
        assertEquals(listOf(songs.last()), SongLikeState.likedSongs)
        assertEquals(1, writes["likedSongsJson"])
        assertEquals(1, writes["pendingSongVotesJson"])
        assertEquals(1, writes[LikedSongsCustomOrdersJsonKey])
        assertEquals(removed.associate { it.id to SongVote.INDIFFERENT } + ("other" to SongVote.DISLIKE), pendingVotes())
        writes.clear()
        assertEquals(0, SongLikeState.removeLikes(removed.map { it.id }))
        assertTrue(writes.isEmpty())
    }

    @Test
    fun bulkMutationsPreserveRefreshAndAccountGuards() {
        val original = testSong.copy(id = "original")
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.replaceLikesFromRemote(listOf(original))
        val (generation, snapshot) = SongLikeState.beginRemoteRefresh()
        SongLikeState.addLikes(listOf(testSong))
        SongLikeState.removeLikes(listOf(original.id))
        assertTrue(SongLikeState.applyRemoteRefresh(generation, listOf(original), snapshot))
        assertEquals(listOf(testSong), SongLikeState.likedSongs)
        Settings.shared.dataSyncId = "account-b"
        SongLikeState.addLikes(listOf(original))
        assertEquals(listOf(original), SongLikeState.likedSongs)
        assertEquals(mapOf(original.id to SongVote.LIKE), pendingVotes())
    }

    private fun pendingVotes(): Map<String, SongVote> = Json.decodeFromString(Settings.shared.pendingSongVotesJson)

    @Test
    fun importedLikesAppendWithoutReorderingExistingLikes() {
        val existing = testSong.copy(id = "existing")
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        SongLikeState.replaceLikesFromRemote(listOf(existing))

        SongLikeState.appendLikes(listOf(first, second, first))

        assertEquals(listOf(existing, first, second), SongLikeState.likedSongsFlow.value)
    }

    @Test
    fun testIsLikedWithBlankOrNull() {
        assertFalse(SongLikeState.isLiked(""))
        assertFalse(SongLikeState.isLiked("   "))
    }

    @Test
    fun draggingAcrossMultiplePositionsPersistsTheFinalLikedOrder() {
        val songs = (0..7).map { testSong.copy(id = "song-$it") }
        SongLikeState.replaceLikesFromRemote(songs)
        val moving = songs[1]

        for (target in songs.drop(2)) {
            SongLikeState.moveLike(moving.id, target.id)
            assertEquals(moving, SongLikeState.likedSongs[SongLikeState.likedSongs.indexOf(target) + 1])
        }
        assertEquals(songs.filterNot { it == moving } + moving, SongLikeState.likedSongs)

        SongLikeState.moveLike(moving.id, songs.first().id)
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(songs)

        assertEquals(listOf(moving) + songs.filterNot { it == moving }, SongLikeState.likedSongs)
    }

    @Test
    fun consecutiveDragMovesPersistAndSurviveRemoteRefresh() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        val third = testSong.copy(id = "third")
        val original = listOf(first, second, third)
        SongLikeState.replaceLikesFromRemote(original)

        SongLikeState.moveLike(first.id, second.id)
        assertEquals(listOf(second, first, third), SongLikeState.likedSongsFlow.value)
        SongLikeState.moveLike(first.id, third.id)
        assertEquals(listOf(second, third, first), SongLikeState.likedSongsFlow.value)

        Settings.replaceSharedForTest(Settings(backing))
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(original)

        assertEquals(listOf(second, third, first), SongLikeState.likedSongsFlow.value)
        assertTrue(Settings.shared.likedSongsOrderCustomized)
    }

    @Test
    fun remoteRefreshPreservesPersistedManualOrder() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        val added = testSong.copy(id = "added")
        SongLikeState.replaceLikesLocally(listOf(second, first), orderCustomized = true)

        SongLikeState.replaceLikesFromRemote(listOf(added, first, second))

        assertEquals(listOf("added", "second", "first"), SongLikeState.likedSongs.map(SongItem::id))
        assertTrue(Settings.shared.likedSongsOrderCustomized)
    }

    @Test
    fun firstRefreshUsesServerOrderForLegacySnapshots() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        val added = testSong.copy(id = "added")
        SongLikeState.replaceLikesLocally(listOf(second, first), orderCustomized = false)
        listOf(
            LikedSongsOrderCustomizedKey,
            LikedSongsOrderAccountKey,
            LikedSongsCustomOrdersJsonKey,
        ).forEach(backing::remove)
        Settings.replaceSharedForTest(Settings(backing))

        SongLikeState.replaceLikesFromRemote(listOf(added, first, second))

        assertEquals(listOf("added", "first", "second"), SongLikeState.likedSongs.map(SongItem::id))
        assertFalse(Settings.shared.likedSongsOrderCustomized)
    }

    @Test
    fun firstRefreshOnANewInstallUsesServerOrder() {
        backing = MapSettings()
        Settings.replaceSharedForTest(Settings(backing))
        val second = testSong.copy(id = "second")
        val first = testSong.copy(id = "first")

        SongLikeState.replaceLikesFromRemote(listOf(second, first))

        assertEquals(listOf("second", "first"), SongLikeState.likedSongs.map(SongItem::id))
        assertFalse(Settings.shared.likedSongsOrderCustomized)
    }

    @Test
    fun manualOrderIsScopedAndRestoredAcrossAccountSwitches() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        val added = testSong.copy(id = "added")
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.replaceLikesFromRemote(listOf(first, second))
        SongLikeState.replaceLikesLocally(listOf(second, first), orderCustomized = true)

        Settings.shared.dataSyncId = "account-b"
        SongLikeState.replaceLikesFromRemote(listOf(first, second))
        assertEquals(listOf("first", "second"), SongLikeState.likedSongs.map(SongItem::id))
        assertFalse(Settings.shared.likedSongsOrderCustomized)

        Settings.shared.dataSyncId = "account-a"
        SongLikeState.replaceLikesFromRemote(listOf(added, first, second))
        assertEquals(listOf("added", "second", "first"), SongLikeState.likedSongs.map(SongItem::id))
        assertTrue(Settings.shared.likedSongsOrderCustomized)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun overlappingCallsKeepOnlyTheLatestGenerationCurrent() =
        runTest {
            val gate = LatestCallGate()
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val firstResult = CompletableDeferred<Boolean>()
            backgroundScope.launch {
                val generation = gate.begin()
                firstStarted.complete(Unit)
                releaseFirst.await()
                firstResult.complete(gate.isCurrent(generation))
            }
            runCurrent()
            firstStarted.await()

            val latest = gate.begin()
            releaseFirst.complete(Unit)
            runCurrent()

            assertFalse(firstResult.await())
            assertTrue(gate.isCurrent(latest))
        }

    @Test
    fun asyncAccountMetadataDoesNotChangeTheOrderAccount() {
        Settings.shared.innerTubeCookie = "SAPISID=stable-account"
        val liked = testSong.copy(id = "liked")
        SongLikeState.replaceLikesFromRemote(listOf(liked))
        val stableAccount = Settings.shared.likedSongsOrderAccount

        Settings.shared.accountEmail = "updated@example.test"
        Settings.shared.accountChannelHandle = "@updated"
        SongLikeState.activateCurrentAccount()

        assertEquals(stableAccount, Settings.shared.likedSongsOrderAccount)
        assertEquals(listOf(liked), SongLikeState.likedSongs)
    }

    @Test
    fun savedOrderSurvivesActivationBeforeRemoteRefresh() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        val added = testSong.copy(id = "added")
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.replaceLikesFromRemote(listOf(first, second))
        SongLikeState.replaceLikesLocally(listOf(second, first), orderCustomized = true)

        Settings.shared.dataSyncId = "account-b"
        SongLikeState.activateCurrentAccount()
        SongLikeState.replaceLikesFromRemote(listOf(first, second))
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.activateCurrentAccount()
        assertTrue(SongLikeState.likedSongs.isEmpty())

        SongLikeState.replaceLikesFromRemote(listOf(added, first, second))

        assertEquals(listOf("added", "second", "first"), SongLikeState.likedSongsFlow.value.map(SongItem::id))
    }

    @Test
    fun switchingAgainBeforeRefreshPreservesPendingCustomOrder() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.replaceLikesLocally(listOf(second, first), orderCustomized = true)
        Settings.shared.dataSyncId = "account-b"
        SongLikeState.activateCurrentAccount()
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.activateCurrentAccount()
        Settings.shared.dataSyncId = "account-b"
        SongLikeState.activateCurrentAccount()
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.activateCurrentAccount()

        SongLikeState.replaceLikesFromRemote(listOf(first, second))

        assertEquals(listOf(second, first), SongLikeState.likedSongs)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun screenRefreshCannotPersistThePreviousAccountsRemoteOnlyRows() =
        runTest {
            Settings.shared.dataSyncId = "account-a"
            SongLikeState.replaceLikesLocally(listOf(testSong.copy(id = "cached-account-a")))
            val snapshots = mutableListOf<List<String>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                SongLikeState.likedSongsFlow.collect { snapshots += it.map(SongItem::id) }
            }
            val loading = CompletableDeferred<Unit>()
            val response = CompletableDeferred<List<SongItem>>()
            val refresh =
                async {
                    SongLikeState.refreshLikesFromRemote {
                        loading.complete(Unit)
                        response.await()
                    }
                }
            loading.await()
            Settings.shared.dataSyncId = "account-b"
            SongLikeState.activateCurrentAccount()
            assertEquals(listOf(listOf("cached-account-a"), emptyList()), snapshots)
            response.complete(listOf(testSong.copy(id = "remote-only-account-a")))

            assertFalse(refresh.await())
            assertTrue(SongLikeState.likedSongs.isEmpty())
            assertEquals("[]", Settings.shared.likedSongsJson)
            assertTrue(SongLikeState.refreshLikesFromRemote { listOf(testSong) })
            assertEquals(listOf(testSong), SongLikeState.likedSongs)
            assertEquals(listOf(listOf("cached-account-a"), emptyList(), listOf(testSong.id)), snapshots)
        }

    @Test
    fun accountTransitionRejectsResponseAfterItsSessionWasChecked() {
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.activateCurrentAccount()
        val (generation, snapshot) = SongLikeState.beginRemoteRefresh()
        // A response has arrived and passed its session check, but has not committed yet.
        Settings.shared.dataSyncId = "account-b"
        SongLikeState.activateCurrentAccount()
        assertFalse(SongLikeState.applyRemoteRefresh(generation, listOf(testSong), snapshot))
        assertTrue(SongLikeState.likedSongs.isEmpty())
        assertEquals("[]", Settings.shared.likedSongsJson)

        val (currentGeneration, currentSnapshot) = SongLikeState.beginRemoteRefresh()
        assertTrue(SongLikeState.applyRemoteRefresh(currentGeneration, listOf(testSong), currentSnapshot))
        assertEquals(listOf(testSong), SongLikeState.likedSongs)
    }

    @Test
    fun activatingChangedAccountClearsPreviousLikesBeforeMutation() {
        val previous = testSong.copy(id = "previous")
        val current = testSong.copy(id = "current")
        Settings.shared.dataSyncId = "account-a"
        SongLikeState.replaceLikesFromRemote(listOf(previous))

        Settings.shared.dataSyncId = "account-b"
        SongLikeState.activateCurrentAccount()
        assertTrue(SongLikeState.likedSongsFlow.value.isEmpty())
        assertEquals("[]", Settings.shared.likedSongsJson)
        assertEquals("", Settings.shared.likedSongIds)

        SongLikeState.toggleLike(current)
        assertEquals(listOf(current), SongLikeState.likedSongsFlow.value)
        val blocked = testSong.copy(id = "blocked")
        SongLikeState.replaceLikesLocally(listOf(blocked, current))
        Settings.shared.blockedSongIds = blocked.id
        assertEquals(listOf(current), BlockedContent.filterSongs(SongLikeState.likedSongsFlow.value))
    }

    @Test
    fun emptyRemoteResetClearsTheAccountsManualOrder() {
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        SongLikeState.replaceLikesLocally(listOf(second, first), orderCustomized = true)

        SongLikeState.replaceLikesFromRemote(emptyList())
        SongLikeState.replaceLikesFromRemote(listOf(first, second))

        assertEquals(listOf("first", "second"), SongLikeState.likedSongs.map(SongItem::id))
        assertFalse(Settings.shared.likedSongsOrderCustomized)
    }

    @Test
    fun queueDislikeTogglePersistsMetadataAndFiltersEveryOccurrence() {
        val other = testSong.copy(id = "other")
        val queue = listOf(testSong, other, testSong)
        SongLikeState.replaceLikesLocally(listOf(testSong))
        val previousVersion = BlockedContent.version.value

        assertTrue(SongLikeState.toggleDislike(testSong))
        assertFalse(SongLikeState.isLiked(testSong.id))
        assertEquals(listOf(other), BlockedContent.filterSongs(queue))
        assertTrue(BlockedContent.version.value > previousVersion)
        assertEquals(testSong.title, BlockedContent.songs().single { it.id == testSong.id }.title)

        SongLikeState.refreshFromSettings()
        assertTrue(SongLikeState.isDisliked(testSong.id))
        assertFalse(SongLikeState.toggleDislike(testSong))
        assertEquals(queue, BlockedContent.filterSongs(queue))
        assertFalse(SongLikeState.isLiked(testSong.id))
    }

    @Test
    fun remoteLikeClearsAnOldDislikeButPreservesAnUnsentLocalDislike() {
        Settings.shared.dislikedSongIds = testSong.id
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        assertFalse(SongLikeState.isDisliked(testSong.id))
        SongLikeState.dislike(testSong)
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        assertTrue(SongLikeState.isDisliked(testSong.id))
        assertFalse(SongLikeState.isLiked(testSong.id))
    }

    @Test
    fun pendingLikeSurvivesRestartAndEmptyRefreshUntilRemoteAcknowledgesIt() {
        SongLikeState.addLike(testSong)
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(emptyList())
        assertEquals(listOf(testSong), SongLikeState.likedSongs)
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        SongLikeState.replaceLikesFromRemote(emptyList())
        assertTrue(SongLikeState.likedSongs.isEmpty())
    }

    @Test
    fun emptyRefreshPreservesLikeAddedDuringRequest() {
        val (generation, snapshot) = SongLikeState.beginRemoteRefresh()
        SongLikeState.addLike(testSong)
        assertTrue(SongLikeState.applyRemoteRefresh(generation, emptyList(), snapshot))
        assertEquals(listOf(testSong), SongLikeState.likedSongs)
    }

    @Test
    fun unchangedRemoteVotesDoNotNotifyContentFilters() {
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        val version = BlockedContent.version.value
        val votes = mapOf(testSong.id to SongVote.LIKE, "neutral-song" to SongVote.INDIFFERENT)

        repeat(3) {
            SongLikeState.reconcileRemoteVotes(votes, SongLikeState.voteObservationRevision())
        }

        assertEquals(version, BlockedContent.version.value)
        assertTrue(SongLikeState.isLiked(testSong.id))
    }

    @Test
    fun repeatedRemoteDislikeDoesNotNotifyContentFiltersAgain() {
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        val version = BlockedContent.version.value
        val votes = mapOf(testSong.id to SongVote.DISLIKE)
        SongLikeState.reconcileRemoteVotes(votes, SongLikeState.voteObservationRevision())
        assertTrue(BlockedContent.version.value > version)
        val dislikedVersion = BlockedContent.version.value

        repeat(3) {
            SongLikeState.reconcileRemoteVotes(votes, SongLikeState.voteObservationRevision())
        }

        assertEquals(dislikedVersion, BlockedContent.version.value)
        assertTrue(BlockedContent.isSongBlocked(testSong.id))
        SongLikeState.reconcileRemoteVotes(mapOf(testSong.id to SongVote.LIKE), SongLikeState.voteObservationRevision())
        assertTrue(BlockedContent.version.value > dislikedVersion)
        assertFalse(BlockedContent.isSongBlocked(testSong.id))
    }

    @Test
    fun observedRemoteDislikeStoresRowMetadataForSettingsAndFiltering() {
        val response =
            Json
                .parseToJsonElement(
                    """{"contents":[{"musicResponsiveListItemRenderer":{
                    "playlistItemData":{"videoId":"remote-disliked"},
                    "flexColumns":[
                        {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Remote Song"}]}}},
                        {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Remote Artist"}]}}}
                    ],
                    "menu":{"likeButtonRenderer":{"likeStatus":"DISLIKE"}}
                }}]}""",
                ).jsonObject

        reconcileSongVotes(response, SongLikeState.voteObservationRevision())

        assertTrue(SongLikeState.isDisliked("remote-disliked"))
        assertEquals("remote-disliked", Settings.shared.dislikedSongIds)
        assertEquals("Remote Song", BlockedContent.songs().single().title)
        assertEquals(listOf("Remote Artist"), BlockedContent.songs().single().artistNames)
        assertTrue(BlockedContent.isSongBlocked("remote-disliked"))
        val version = BlockedContent.version.value
        reconcileSongVotes(response, SongLikeState.voteObservationRevision())
        assertEquals(version, BlockedContent.version.value)
    }

    @Test
    fun explicitRemoteVotesReconcileDislikesAndIgnoreMissingOrStaleState() {
        Settings.shared.dislikedSongIds = ""
        SongLikeState.refreshFromSettings()
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        SongLikeState.reconcileRemoteVotes(mapOf(testSong.id to SongVote.DISLIKE), SongLikeState.voteObservationRevision())
        assertTrue(SongLikeState.isDisliked(testSong.id))
        assertFalse(SongLikeState.isLiked(testSong.id))
        SongLikeState.reconcileRemoteVotes(emptyMap(), SongLikeState.voteObservationRevision())
        assertTrue(SongLikeState.isDisliked(testSong.id))
        SongLikeState.reconcileRemoteVotes(mapOf(testSong.id to SongVote.INDIFFERENT), SongLikeState.voteObservationRevision())
        assertFalse(SongLikeState.isDisliked(testSong.id))
        val revision = SongLikeState.voteObservationRevision()
        SongLikeState.addLike(testSong)
        SongLikeState.reconcileRemoteVotes(mapOf(testSong.id to SongVote.DISLIKE), revision)
        assertTrue(SongLikeState.isLiked(testSong.id))
        SongLikeState.reconcileRemoteVotes(mapOf(testSong.id to SongVote.INDIFFERENT), SongLikeState.voteObservationRevision())
        assertTrue(SongLikeState.isLiked(testSong.id))
    }

    @Test
    fun testReplaceLikesFromRemote() {
        assertFalse(SongLikeState.isLiked(testSong.id))
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        assertTrue(SongLikeState.isLiked(testSong.id))
    }
}
