package com.metrolist.shared.ui.player

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.viewmodels.PlayerViewModel.SongUiModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerTrackPresentationTest {
    private fun song(
        id: String,
        thumbnail: String? = id,
    ) = SongUiModel(id, "Title $id", listOf(ArtistTiny(id, "Artist $id")), thumbnail, 1000L)

    @Test
    fun publishesTitleArtistAndArtworkTogetherAfterDecode() =
        runTest {
            val songs = MutableStateFlow<SongUiModel?>(song("first"))
            val seen = mutableListOf<PlayerTrackPresentation>()
            songs
                .withPlayerTrackArtwork { url ->
                    delay(100)
                    PlayerTrackArtwork(url)
                }.onEach(seen::add)
                .launchIn(backgroundScope)
            runCurrent()
            advanceTimeBy(100)
            runCurrent()
            val first = seen.single()
            songs.value = song("second")
            runCurrent()
            advanceTimeBy(99)
            assertSame(first, seen.last())
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf("first", "second"), seen.map { it.song?.id })
            assertEquals("Title second", seen.last().song?.title)
            assertEquals(
                "Artist second",
                seen
                    .last()
                    .song
                    ?.artists
                    ?.single()
                    ?.name,
            )
            assertEquals("second", seen.last().artwork.url)
        }

    @Test
    fun rapidSkipsCancelPendingArtworkAndClearingCancelsTheLastRequest() =
        runTest {
            val songs = MutableStateFlow<SongUiModel?>(song("first"))
            val seen = mutableListOf<PlayerTrackPresentation>()
            val cancelled = mutableListOf<String>()
            songs
                .withPlayerTrackArtwork { url ->
                    try {
                        delay(100)
                        PlayerTrackArtwork(url)
                    } catch (error: CancellationException) {
                        cancelled += url
                        throw error
                    }
                }.onEach(seen::add)
                .launchIn(backgroundScope)
            runCurrent()
            songs.value = song("second")
            runCurrent()
            songs.value = song("third")
            runCurrent()
            advanceTimeBy(100)
            runCurrent()
            assertEquals(listOf("third"), seen.map { it.song?.id })
            songs.value = song("fourth")
            runCurrent()
            songs.value = null
            runCurrent()
            advanceTimeBy(100)
            runCurrent()
            assertEquals(listOf("third", null), seen.map { it.song?.id })
            assertNull(seen.last().artwork.url)
            assertEquals(listOf("first", "second", "fourth"), cancelled)
        }

    @Test
    fun metadataUpdatesAndDuplicateCoversReuseThePreparedArtwork() =
        runTest {
            val songs = MutableStateFlow<SongUiModel?>(song("first"))
            val seen = mutableListOf<PlayerTrackPresentation>()
            var requests = 0
            songs
                .withPlayerTrackArtwork { url ->
                    requests++
                    PlayerTrackArtwork(url)
                }.onEach(seen::add)
                .launchIn(backgroundScope)
            runCurrent()
            songs.value = songs.value?.copy(title = "Edited title", isLiked = true)
            runCurrent()
            assertEquals("Edited title", seen.last().song?.title)
            songs.value = song("second", "first")
            runCurrent()
            assertEquals("second", seen.last().song?.id)
            assertSame(seen.first().artwork, seen.last().artwork)
            assertEquals(1, requests)
        }

    @Test
    fun metadataChangesDuringDecodeDoNotRestartItOrPublishStaleMetadata() =
        runTest {
            val songs = MutableStateFlow<SongUiModel?>(song("first"))
            val seen = mutableListOf<PlayerTrackPresentation>()
            var requests = 0
            songs
                .withPlayerTrackArtwork { url ->
                    requests++
                    delay(100)
                    PlayerTrackArtwork(url)
                }.onEach(seen::add)
                .launchIn(backgroundScope)
            runCurrent()
            advanceTimeBy(50)
            songs.value = songs.value?.copy(title = "Updated title")
            runCurrent()
            advanceTimeBy(50)
            runCurrent()
            assertEquals("Updated title", seen.single().song?.title)
            assertEquals(1, requests)
        }

    @Test
    fun failedOrMissingArtworkDoesNotKeepThePreviousTrack() =
        runTest {
            val songs = MutableStateFlow<SongUiModel?>(song("first"))
            val seen = mutableListOf<PlayerTrackPresentation>()
            songs
                .withPlayerTrackArtwork { url ->
                    if (url == "failed") error("decode failed")
                    PlayerTrackArtwork(url)
                }.onEach(seen::add)
                .launchIn(backgroundScope)
            runCurrent()
            songs.value = song("failed")
            runCurrent()
            assertEquals("failed", seen.last().song?.id)
            assertEquals("failed", seen.last().artwork.url)
            assertNull(seen.last().artwork.bitmap)
            songs.value = song("missing", null)
            runCurrent()
            assertEquals("missing", seen.last().song?.id)
            assertNull(seen.last().artwork.url)
        }
}
