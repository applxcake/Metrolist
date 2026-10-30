package com.metrolist.android.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.PlaybackRecoveryAction
import com.metrolist.shared.playback.PlaybackRecoveryBudget
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolver
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class AndroidPlaybackResourceRecoveryTest {
    private val now = Instant.fromEpochSeconds(1_000)
    private val current = PlaybackResource("song", "https://example.com/audio", emptyMap(), null, now + 6.hours)
    private val budget = PlaybackRecoveryBudget.starting(0).consumeAttempt()
    private val song = SongItem("song", "Song", null, emptyList(), null)

    @Before
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @After
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun streamRefreshPreservesSelectedAudioQuality() =
        runBlocking {
            for (quality in AudioQuality.entries) {
                Settings.shared.audioQuality = quality.name
                val resolver = RecordingResolver()
                recover(resolver, action = PlaybackRecoveryAction.REFRESH_URL)
                assertEquals(listOf(quality), resolver.qualities)
            }
        }

    @Test
    fun networkRecoveryRetriesValidStreamBeforeExtractionWithoutSpendingRequestBudget() =
        runBlocking {
            val resolver = RecordingResolver()
            val result = recover(resolver)
            assertSame(current, result.resource)
            assertEquals(budget, result.budget)
            assertEquals(listOf("invalidate"), resolver.calls)
        }

    @Test
    fun unsuccessfulNetworkRetryRefreshesStreamAndConsumesRequestBudget() =
        runBlocking {
            val resolver = RecordingResolver()
            val result = recover(resolver, retryNetworkResource = false)
            assertSame(resolver.fresh, result.resource)
            assertEquals(budget.consumeRequest(), result.budget)
            assertEquals(listOf("invalidate", "refresh"), resolver.calls)
        }

    @Test
    fun expiredUnknownAndMissingResourcesRequireExtraction() =
        runBlocking {
            for (resource in listOf(null, current.copy(expiresAt = null), current.copy(expiresAt = now))) {
                val resolver = RecordingResolver()
                val result = recover(resolver, resource = resource)
                assertSame(resolver.fresh, result.resource)
                assertEquals(budget.consumeRequest(), result.budget)
                assertEquals(listOf("invalidate", "refresh"), resolver.calls)
            }
        }

    @Test
    fun forbiddenStreamRefreshesEvenWhenItsExpiryIsInTheFuture() =
        runBlocking {
            val resolver = RecordingResolver()
            val result = recover(resolver, action = PlaybackRecoveryAction.REFRESH_URL)
            assertSame(resolver.fresh, result.resource)
            assertEquals(listOf("refresh"), resolver.calls)
        }

    @Test
    fun failedNetworkRefreshKeepsResourceAndRecordsSpentRequestAndFailure() =
        runBlocking {
            val failure = IOException("network unavailable")
            val resolver = RecordingResolver(failure)
            val result = recover(resolver, retryNetworkResource = false)
            assertSame(current, result.resource)
            assertEquals(failure::class, result.failure!!::class)
            assertEquals(failure.message, result.failure.message)
            assertEquals(budget.consumeRequest(), result.budget)
        }

    @Test
    fun failedLocalFileIsReplacedByRemoteStreamEvenForSameUrlRetry() =
        runBlocking {
            val resolver = RecordingResolver()
            val result =
                recover(resolver, resource = current.copy(url = "content://downloads/song"), action = PlaybackRecoveryAction.RETRY_SAME_URL)
            assertSame(resolver.fresh, result.resource)
            assertEquals(budget.consumeRequest(), result.budget)
            assertEquals(listOf("refresh"), resolver.calls)
        }

    @Test
    fun genuineLocalSongKeepsItsResourceForRendererRetry() =
        runBlocking {
            val resolver = RecordingResolver()
            val localResource = current.copy(url = "content://media/audio/song")
            val result =
                recover(
                    resolver,
                    resource = localResource,
                    action = PlaybackRecoveryAction.REBUILD_RENDERER,
                    sourceSong = song.copy(isLocal = true),
                )
            assertSame(localResource, result.resource)
            assertEquals(budget, result.budget)
            assertEquals(emptyList<String>(), resolver.calls)
        }

    @Test
    fun unsuccessfulRemoteRecoveryDoesNotRetainTheFailedDownload() =
        runBlocking {
            val failure = IOException("network unavailable")
            val result =
                recover(
                    RecordingResolver(failure),
                    resource = current.copy(url = "file:/downloads/song"),
                )
            assertNull(result.resource)
            assertEquals(failure.message, result.failure?.message)
            assertEquals(budget.consumeRequest(), result.budget)
        }

    @Test
    fun cancellationPropagatesWithoutReturningARecoveryResource() {
        val failure = CancellationException("network changed")
        val thrown =
            assertThrows(CancellationException::class.java) {
                runBlocking { recover(RecordingResolver(failure), retryNetworkResource = false) }
            }
        assertEquals(failure.message, thrown.message)
    }

    private suspend fun recover(
        resolver: StreamResolver,
        resource: PlaybackResource? = current,
        retryNetworkResource: Boolean = true,
        action: PlaybackRecoveryAction = PlaybackRecoveryAction.INVALIDATE_NETWORK,
        sourceSong: SongItem = song,
    ): RecoveryResourceResult =
        recoverPlaybackResource(resolver, retryNetworkResource, now, action, resource, sourceSong.id, ContentHints(), sourceSong, budget)

    private inner class RecordingResolver(
        private val failure: Exception? = null,
    ) : StreamResolver {
        val calls = mutableListOf<String>()
        val qualities = mutableListOf<AudioQuality>()
        val fresh = current.copy(url = "https://example.com/refreshed")

        override suspend fun resolve(
            videoId: String,
            hints: ContentHints,
            audioQuality: AudioQuality,
            sourceSong: SongItem?,
        ): PlaybackResource = error("Unexpected resolve")

        override suspend fun invalidateNetworkScope(state: PlaybackNetworkState) {
            calls += "invalidate"
        }

        override suspend fun resolveRemote(
            videoId: String,
            hints: ContentHints,
            audioQuality: AudioQuality,
            sourceSong: SongItem?,
            refresh: Boolean,
        ): PlaybackResource {
            assertEquals(true, refresh)
            return refresh(videoId, hints, audioQuality, sourceSong)
        }

        override suspend fun refresh(
            videoId: String,
            hints: ContentHints,
            audioQuality: AudioQuality,
            sourceSong: SongItem?,
        ): PlaybackResource {
            calls += "refresh"
            qualities += audioQuality
            assertEquals(song.id, videoId)
            assertSame(song, sourceSong)
            failure?.let { throw it }
            return fresh
        }
    }
}
