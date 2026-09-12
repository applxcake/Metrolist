package com.metrolist.shared.ui.playback

import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastProtocol
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun controllerCarriesSharedPlaybackActions() {
        val controller = RecordingPlaybackController()
        val queue = listOf(song)

        controller.play(song, queue)
        controller.skipToNext()
        controller.skipToPrevious()
        controller.setPlaybackSpeed(1.5f)
        controller.startRadio(song)
        controller.playNext(queue)
        controller.addToQueue(queue)

        assertEquals(song, controller.playedSong)
        assertEquals(queue, controller.playedQueue)
        assertTrue(controller.skippedNext)
        assertTrue(controller.skippedPrevious)
        assertEquals(1.5f, controller.recordedPlaybackSpeed)
        assertEquals(song, controller.radioSong)
        assertEquals(queue, controller.nextSongs)
        assertEquals(queue, controller.queuedSongs)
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
    fun uiStateDefaultsAreSafeWithoutAPlayer() {
        val state = PlaybackUiState()

        assertNull(state.currentSong)
        assertFalse(state.isPlaying)
        assertEquals(0L, state.positionMs)
        assertEquals(0L, state.durationMs)
        assertTrue(state.queue.isEmpty())
        assertEquals(-1, state.currentQueueIndex)
        assertFalse(state.isShuffled)
        assertEquals(RepeatMode.OFF, state.repeatMode)
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertNull(state.queueTitle)
        assertTrue(state.queueChips.isEmpty())
        assertFalse(state.isQueueLoading)
        assertTrue(state.suggestedTracks.isEmpty())
        assertFalse(state.isVideoModeActive)
        assertFalse(state.isVideoAvailable)
        assertFalse(state.isVideoResolving)
        assertFalse(state.castState.isConnected)
        assertTrue(state.castDevices.isEmpty())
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
    fun seekTargetHoldsUntilPlayerPositionCatchesUp() {
        assertFalse(playbackPositionReachedSeekTarget(positionMs = 45_000L, targetMs = 120_000L))
        assertTrue(playbackPositionReachedSeekTarget(positionMs = 119_500L, targetMs = 120_000L))
        assertTrue(playbackPositionReachedSeekTarget(positionMs = 45_000L, targetMs = null))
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
    var radioSong: SongItem? = null
    var nextSongs = emptyList<SongItem>()
    var queuedSongs = emptyList<SongItem>()
    var toggledVideoMode = false
    var startedCastDiscovery = false
    var stoppedCastDiscovery = false
    var targetCastDevice: CastDevice? = null
    var disconnectedCast = false

    override fun play(
        song: SongItem,
        queue: List<SongItem>,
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

    override fun startRadio(song: SongItem) {
        radioSong = song
    }

    override fun playNext(songs: List<SongItem>) {
        nextSongs = songs
    }

    override fun addToQueue(songs: List<SongItem>) {
        queuedSongs = songs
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
