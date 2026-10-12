package com.metrolist.shared.ui.playback

import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastProtocol
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.IndexedQueueItem
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.playback.isRecommendedQueueSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackControllerTest {
    private val song =
        SongItem(
            id = "song",
            title = "Song",
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )

    @Test
    fun positionTicksPreserveQueueEntriesAndExposeActualBuffering() =
        runTest {
            val controller = RecordingPlaybackController()
            controller.state.value = PlaybackUiState(currentSong = song, queue = listOf(song), currentQueueIndex = 0, durationMs = 10_000)
            val session = PlaybackControllerPlayerSession(controller, backgroundScope)
            runCurrent()
            val entries = session.queueState.value.entries
            controller.state.value = controller.state.value.copy(positionMs = 1_000, bufferedPositionMs = 8_000)
            runCurrent()
            assertSame(entries, session.queueState.value.entries)
            assertEquals(1_000L, session.currentPosition.value)
            assertEquals(8_000L, session.bufferedPosition.value)
            assertEquals(0.8f, session.bufferedProgress.value)
            val next = song.copy(id = "next")
            controller.state.value = controller.state.value.copy(queue = listOf(song, next))
            runCurrent()
            assertEquals(
                listOf(song, next),
                session.queueSongs(
                    session.queueState.value.entries
                        .map { it.key }
                        .toSet(),
                ),
            )
        }

    @Test
    fun controllerCarriesSharedPlaybackActions() {
        val controller = RecordingPlaybackController()
        val queue = listOf(song)

        controller.play(song, queue)
        controller.skipToNext()
        controller.skipToPrevious()
        controller.setPlaybackSpeed(1.5f)
        controller.setPlaybackPitch(0.75f)
        controller.startRadio(song)
        controller.playNext(queue)
        controller.addToQueue(queue)

        assertEquals(song, controller.playedSong)
        assertEquals(queue, controller.playedQueue)
        assertTrue(controller.skippedNext)
        assertTrue(controller.skippedPrevious)
        assertEquals(1.5f, controller.recordedPlaybackSpeed)
        assertEquals(0.75f, controller.recordedPlaybackPitch)
        assertEquals(song, controller.radioSong)
        assertEquals(queue, controller.nextSongs)
        assertEquals(queue, controller.queuedSongs)
    }

    @Test
    fun queuePlaylistSelectionKeepsOccurrencesInQueueOrderAndExcludesSuggestions() =
        runTest {
            val controller = RecordingPlaybackController()
            val next = song.copy(id = "next")
            controller.state.value =
                PlaybackUiState(
                    currentSong = next,
                    queue = listOf(song, next, song),
                    currentQueueIndex = 1,
                    suggestedTracks = listOf(song.copy(id = "suggested")),
                )
            val session = PlaybackControllerPlayerSession(controller, backgroundScope)
            runCurrent()
            val keys =
                session.queueState.value.entries
                    .filter { it.key >= 0 }
                    .map { it.key }
            assertEquals(listOf(song, next, song), session.queueSongs(keys.reversed().toSet()))
            assertEquals(listOf(song, song), session.queueSongs(setOf(keys.last(), keys.first())))
        }

    @Test
    fun playerSessionPreservesRecommendationsWithoutTreatingThemAsQueuedSongs() =
        runTest {
            val controller = RecordingPlaybackController()
            val next = song.copy(id = "next")
            val recommended = song.copy(id = "recommended")
            controller.state.value =
                PlaybackUiState(
                    currentSong = song,
                    queue = listOf(song, next),
                    currentQueueIndex = 0,
                    suggestedTracks = listOf(song, recommended, next, recommended),
                )
            val session = PlaybackControllerPlayerSession(controller, backgroundScope)
            runCurrent()
            val entries = session.queueState.value.entries
            val recommendationKey = entries.last().key
            assertEquals(listOf(song.id, next.id, recommended.id), entries.map { it.song.id })
            assertEquals(listOf(song, next), session.queueSongs.value)
            assertTrue(recommendationKey < 0)
            assertTrue(
                entries
                    .last()
                    .song.queueSourceTitle
                    .isRecommendedQueueSource(),
            )
            assertEquals(listOf(next, recommended), session.queueSongs(setOf(recommendationKey, 1L)))

            session.skipToQueueEntry(recommendationKey)
            assertEquals(recommended, controller.playedSuggestion)
            session.addQueueEntry(recommendationKey)
            assertEquals(listOf(recommended), controller.queuedSongs)
            session.playNextQueueEntry(recommendationKey)
            assertEquals(listOf(recommended), controller.nextSongs)
            assertNull(session.removeQueueEntry(recommendationKey))
            assertNull(controller.removedIndices)
            assertFalse(session.moveQueueEntry(recommendationKey, 1L))
            assertFalse(session.moveQueueEntry(0L, Long.MAX_VALUE))
            assertTrue(controller.moves.isEmpty())

            controller.state.value = controller.state.value.copy(suggestedTracks = listOf(next, recommended))
            runCurrent()
            assertEquals(
                recommendationKey,
                session.queueState.value.entries
                    .last()
                    .key,
            )
            controller.state.value = controller.state.value.copy(queue = listOf(song, next, recommended))
            runCurrent()
            assertTrue(
                session.queueState.value.entries
                    .all { it.key >= 0 },
            )
            assertNull(session.queueSong(recommendationKey))
            assertNull(session.queueSong(Long.MAX_VALUE))
            controller.playedSuggestion = null
            session.skipToQueueEntry(recommendationKey)
            assertNull(controller.playedSuggestion)
        }

    @Test
    fun playerSessionForwardsQueueEditsAndUndoUsingOnlyValidQueueIndices() =
        runTest {
            val controller = RecordingPlaybackController()
            val next = song.copy(id = "next")
            controller.state.value = PlaybackUiState(queue = listOf(song, next), currentQueueIndex = 0)
            val removed = listOf(IndexedQueueItem(1, next))
            val removal = QueueRemoval(removed, removed, 0, 0, false)
            controller.removal = removal
            val session = PlaybackControllerPlayerSession(controller, backgroundScope)
            runCurrent()

            assertFalse(session.moveQueueEntry(1L, 1L))
            assertTrue(session.moveQueueEntry(1L, 0L))
            assertEquals(listOf(1 to 0), controller.moves)
            assertEquals(removal, session.removeQueueEntries(setOf(-1L, 1L, Long.MAX_VALUE)))
            assertEquals(setOf(1), controller.removedIndices)
            assertEquals(listOf(removal), session.pendingQueueRemovals())
            session.restoreQueueItems(listOf(removal))
            assertEquals(listOf(removal), controller.restoredRemovals)
            assertTrue(session.pendingQueueRemovals().isEmpty())
        }

    @Test
    fun playerSessionKeepsOccurrenceKeysWithTheirSongsAcrossQueueChanges() =
        runTest {
            val controller = RecordingPlaybackController()
            val next = song.copy(id = "next")
            val added = song.copy(id = "added")
            controller.state.value = PlaybackUiState(queue = listOf(song, next, next), currentQueueIndex = 0)
            val session = PlaybackControllerPlayerSession(controller, backgroundScope)
            runCurrent()
            val originalKeys =
                session.queueState.value.entries
                    .map { it.key }
            assertEquals(3, originalKeys.toSet().size)
            controller.state.value = controller.state.value.copy(positionMs = 1_000L, currentQueueIndex = 1)
            runCurrent()
            assertEquals(
                originalKeys,
                session.queueState.value.entries
                    .map { it.key },
            )

            controller.state.value = controller.state.value.copy(queue = listOf(next, song, next, added))
            // Actions resolve keys against the latest queue even before the UI collector sees it.
            assertEquals(song, session.queueSong(originalKeys[0]))
            session.skipToQueueEntry(originalKeys[0])
            assertEquals(song, controller.playedSong)
            runCurrent()
            val newKeys =
                session.queueState.value.entries
                    .map { it.key }
            assertEquals(listOf(originalKeys[1], originalKeys[0], originalKeys[2]), newKeys.take(3))
            assertTrue(newKeys[3] !in originalKeys)
            assertTrue(session.moveQueueEntry(originalKeys[2], originalKeys[1]))
            assertEquals(listOf(2 to 0), controller.moves)

            controller.state.value = controller.state.value.copy(queue = listOf(next, added))
            assertNull(session.queueSong(originalKeys[0]))
            assertFalse(session.moveQueueEntry(originalKeys[0], originalKeys[1]))
        }

    @Test
    fun controllerCarriesVideoAndCastActions() {
        val controller = RecordingPlaybackController()
        val testDevice = CastDevice(id = "dev1", name = "Speaker", host = "192.168.1.5", port = 8008, protocol = CastProtocol.GOOGLE_CAST)

        controller.toggleVideoMode()
        controller.startCastDiscovery()
        controller.castTo(testDevice)
        controller.disconnectCast()
        controller.stopCastDiscovery()

        assertTrue(controller.toggledVideoMode)
        assertTrue(controller.startedCastDiscovery)
        assertEquals(testDevice, controller.targetCastDevice)
        assertTrue(controller.disconnectedCast)
        assertTrue(controller.stoppedCastDiscovery)
    }

    @Test
    fun skipCapabilitiesFollowQueueBoundsRepeatAndSuggestionPolicy() {
        val controller = RecordingPlaybackController()
        val queue = listOf(song, song.copy(id = "next"))
        val state = PlaybackUiState(currentSong = song, queue = queue, currentQueueIndex = 0)
        controller.state.value = state
        assertTrue(controller.canSkipNext)
        assertFalse(controller.canSkipPrevious)
        assertFalse(state.copy(positionMs = 3000L).canSkipPrevious)
        assertTrue(state.copy(positionMs = 3001L).canSkipPrevious)
        assertTrue(state.copy(currentQueueIndex = 1).canSkipPrevious)

        for (mode in RepeatMode.entries) {
            val tail = state.copy(queue = listOf(song), repeatMode = mode)
            controller.state.value = tail
            assertEquals(mode == RepeatMode.ALL, controller.canSkipNext)
            assertEquals(mode == RepeatMode.ALL, controller.canSkipPrevious)
            val suggested = tail.copy(suggestedTracks = listOf(queue.last()))
            assertTrue(suggested.canSkipNext())
            assertEquals(mode == RepeatMode.ALL, suggested.canSkipNext(allowSuggestions = false))
            for (index in listOf(-1, 1)) {
                val invalid = suggested.copy(currentQueueIndex = index)
                assertFalse(invalid.canSkipNext())
                assertFalse(invalid.canSkipPrevious)
            }
            assertFalse(tail.copy(queue = emptyList()).canSkipNext())
            assertFalse(tail.copy(queue = emptyList()).canSkipPrevious)
        }
    }

    @Test
    fun metadataDurationOverridesAnIncorrectNativeTimeline() {
        assertEquals(300_000L, preferredPlaybackDurationMs(metadataSeconds = 300L, nativeDurationMs = 600_000L))
        assertEquals(600_000L, preferredPlaybackDurationMs(metadataSeconds = null, nativeDurationMs = 600_000L))
    }

    @Test
    fun localPlayHistoryHonorsThresholdAndPause() {
        assertFalse(isQualifiedLocalPlay(playTimeMs = 29_999L, thresholdSeconds = 30f, historyPaused = false))
        assertTrue(isQualifiedLocalPlay(playTimeMs = 30_000L, thresholdSeconds = 30f, historyPaused = false))
        assertFalse(isQualifiedLocalPlay(playTimeMs = 60_000L, thresholdSeconds = 30f, historyPaused = true))
    }
}

private class RecordingPlaybackController : PlaybackController {
    override val state = MutableStateFlow(PlaybackUiState())
    var playedSong: SongItem? = null
    var playedQueue = emptyList<SongItem>()
    var skippedNext = false
    var skippedPrevious = false
    var recordedPlaybackSpeed = 1f
    var recordedPlaybackPitch = 1f
    var radioSong: SongItem? = null
    var nextSongs = emptyList<SongItem>()
    var queuedSongs = emptyList<SongItem>()
    var toggledVideoMode = false
    var startedCastDiscovery = false
    var stoppedCastDiscovery = false
    var targetCastDevice: CastDevice? = null
    var disconnectedCast = false
    var playedSuggestion: SongItem? = null
    var removedIndices: Set<Int>? = null
    var removal: QueueRemoval? = null
    var restoredRemovals = emptyList<QueueRemoval>()
    val moves = mutableListOf<Pair<Int, Int>>()

    override fun play(
        song: SongItem,
        queue: List<SongItem>,
        songsOnly: Boolean,
    ) {
        playedSong = song
        playedQueue = queue
    }

    override fun togglePlayPause() = Unit

    override fun seekTo(positionMs: Long) = Unit

    override fun skipToNext() {
        skippedNext = true
    }

    override fun skipToPrevious() {
        skippedPrevious = true
    }

    override fun setPlaybackSpeed(speed: Float) {
        recordedPlaybackSpeed = speed
    }

    override fun setPlaybackPitch(pitch: Float) {
        recordedPlaybackPitch = pitch
    }

    override fun startRadio(song: SongItem) {
        radioSong = song
    }

    override fun playNext(songs: List<SongItem>) {
        nextSongs = songs
    }

    override fun addToQueue(songs: List<SongItem>) {
        queuedSongs = songs
    }

    override fun playSuggestedTrack(song: SongItem) {
        playedSuggestion = song
    }

    override fun removeQueueItems(indices: Set<Int>): QueueRemoval? {
        removedIndices = indices
        return removal
    }

    override fun restoreQueueItems(removals: List<QueueRemoval>) {
        restoredRemovals = removals
    }

    override fun moveQueueItem(
        from: Int,
        to: Int,
    ) {
        moves += from to to
    }

    override fun toggleVideoMode() {
        toggledVideoMode = true
    }

    override fun startCastDiscovery() {
        startedCastDiscovery = true
    }

    override fun stopCastDiscovery() {
        stoppedCastDiscovery = true
    }

    override fun castTo(device: CastDevice) {
        targetCastDevice = device
    }

    override fun disconnectCast() {
        disconnectedCast = true
    }
}
