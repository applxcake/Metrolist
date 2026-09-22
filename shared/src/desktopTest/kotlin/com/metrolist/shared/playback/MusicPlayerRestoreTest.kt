package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class MusicPlayerRestoreTest {
    @Test
    fun bufferedPositionHandlesPlaybackPastReportedDuration() {
        assertEquals(1_000L, boundedBufferedPosition(positionMs = 1_001L, bufferedPositionMs = 800L, durationMs = 1_000L))
        assertEquals(700L, boundedBufferedPosition(positionMs = 500L, bufferedPositionMs = 700L, durationMs = 1_000L))
        assertEquals(0L, boundedBufferedPosition(positionMs = 500L, bufferedPositionMs = 700L, durationMs = 0L))
    }

    @Test
    fun failedPreparedPlaybackCanBeRetried() {
        assertFalse(shouldRetryPlayback(playbackReady = true, hasLoadFailure = false))
        assertTrue(shouldRetryPlayback(playbackReady = false, hasLoadFailure = false))
        assertTrue(shouldRetryPlayback(playbackReady = true, hasLoadFailure = true))
    }

    @Test
    fun pendingDevicePlaybackPreparesSilentlyAndRejectsStaleTransitions() =
        runBlocking {
            assumeAudioOutputAvailable()
            val file = Files.createTempFile("metrolist-device-playback", ".wav")
            val player = MusicPlayer()
            try {
                Files.write(file, silentWav())
                val song = SongItem("sync", "Sync", null, emptyList(), null)
                val oldTransition = player.beginPendingPlayback(song)
                val currentTransition = player.beginPendingPlayback(song)
                assertFalse(player.playPending(song, file.toString(), oldTransition, startPaused = true))
                assertTrue(player.playPending(song, file.toString(), currentTransition, startPaused = true))
                assertTrue(player.playbackReady)
                assertFalse(player.wantsPlayback)
                assertFalse(player.isPlaying.value)

                val nextTransition = player.beginPendingPlayback(song)
                assertFalse(
                    player.playPending(
                        song,
                        resource(song.id, file.toString()),
                        nextTransition,
                        startPaused = true,
                        shouldCommit = { false },
                    ),
                )
                assertFalse(player.wantsPlayback)
            } finally {
                player.release()
                Files.deleteIfExists(file)
            }
        }

    @Test
    fun cancelledPreparationRetainsTheSelectedSongAndAllowsRetry() {
        val file = Files.createTempFile("metrolist-cancelled-playback", ".wav")
        try {
            Files.write(file, silentWav())
            assumeAudioOutputAvailable()
            for (useResource in listOf(false, true)) {
                val player = MusicPlayer()
                try {
                    val song = SongItem("sync", "Sync", null, emptyList(), null)
                    player.setQueue(listOf(song), startIndex = 0, startPlaying = false)
                    val transition = player.beginPendingPlayback(song)
                    val shouldCommit = { !player.playbackReady }

                    val played =
                        if (useResource) {
                            player.playPending(song, resource(song.id, file.toString()), transition, true, shouldCommit)
                        } else {
                            player.playPending(song, file.toString(), transition, true, shouldCommit)
                        }

                    assertFalse(played)
                    assertSame(song, player.currentSong.value)
                    assertEquals(0L, player.currentPlaybackInstanceId)
                    assertNull(player.currentPlaybackResource.value)
                    assertNull(player.loadFailure.value)
                    assertFalse(player.playbackReady)
                    assertFalse(player.wantsPlayback)
                    assertTrue(player.retryPendingQueuePlayback())
                    val retry = player.beginPendingPlayback(song)
                    assertTrue(player.playPending(song, file.toString(), retry, startPaused = true))
                    assertTrue(player.playbackReady)
                } finally {
                    player.release()
                }
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun cancelledPreparationDoesNotClearANewerPlayback() {
        val file = Files.createTempFile("metrolist-replaced-playback", ".wav")
        try {
            Files.write(file, silentWav())
            assumeAudioOutputAvailable()
            for (useResource in listOf(false, true)) {
                val player = MusicPlayer()
                try {
                    val first = SongItem("first", "First", null, emptyList(), null)
                    val second = SongItem("second", "Second", null, emptyList(), null)
                    val replacementResource = resource(second.id, file.toString())
                    val transition = player.beginPendingPlayback(first)
                    var replacementInstance = 0L
                    val shouldCommit = {
                        if (!player.playbackReady) {
                            true
                        } else {
                            assertTrue(player.playPaused(second, replacementResource))
                            replacementInstance = player.currentPlaybackInstanceId
                            false
                        }
                    }

                    val played =
                        if (useResource) {
                            player.playPending(first, resource(first.id, file.toString()), transition, true, shouldCommit)
                        } else {
                            player.playPending(first, file.toString(), transition, true, shouldCommit)
                        }

                    assertFalse(played)
                    assertTrue(replacementInstance > 0L)
                    assertEquals(replacementInstance, player.currentPlaybackInstanceId)
                    assertSame(second, player.currentSong.value)
                    assertSame(replacementResource, player.currentPlaybackResource.value)
                    assertTrue(player.playbackReady)
                    assertFalse(player.wantsPlayback)
                    assertNull(player.loadFailure.value)
                } finally {
                    player.release()
                }
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun transitionGainDoesNotOverwriteTheRequestedVolume() =
        runBlocking {
            val player = MusicPlayer()
            try {
                player.setVolume(70)
                player.setTransitionVolume(0)

                assertEquals(0.7f, player.volume.value)
            } finally {
                player.release()
            }
        }

    @Test
    fun audioOutputGateDoesNotOverwriteTheRequestedVolume() {
        val player = MusicPlayer()
        try {
            player.setVolume(70)
            player.setAudioOutputEnabled(false)
            assertEquals(0.7f, player.volume.value)

            player.setVolume(45)
            assertEquals(0.45f, player.volume.value)

            player.setAudioOutputEnabled(true)
            assertEquals(0.45f, player.volume.value)
        } finally {
            player.release()
        }
    }

    @Test
    fun queueTransitionRequestsResolutionWithoutOpeningAnEmptySource() =
        runBlocking {
            val player = MusicPlayer()
            val songs =
                listOf(
                    SongItem("first", "First", null, emptyList(), null),
                    SongItem("second", "Second", null, emptyList(), null),
                )
            try {
                player.setQueue(songs, startIndex = 0, startPlaying = false)
                player.skipToQueueItem(1)

                assertEquals(QueuePlaybackRequest(1L, songs[1]), player.queuePlaybackRequests.first())
                assertEquals(0L, player.currentPlaybackInstanceId)
                assertSame(songs[1], player.currentSong.value)
                assertNull(player.currentPlaybackResource.value)
            } finally {
                player.release()
            }
        }

    @Test
    fun retryingPendingQueuePlaybackReplacesTheInFlightRequest() =
        runBlocking {
            val player = MusicPlayer()
            val song = SongItem("pending", "Pending", null, emptyList(), null)
            try {
                player.setQueue(listOf(song), startIndex = 0, startPlaying = true)

                assertTrue(player.retryPendingQueuePlayback())

                assertEquals(QueuePlaybackRequest(2L, song), player.queuePlaybackRequests.first())
                assertSame(song, player.currentSong.value)
                assertNull(player.currentPlaybackResource.value)
                assertEquals(0L, player.currentPlaybackInstanceId)
            } finally {
                player.release()
            }
        }

    @Test
    fun stalePreparedPlaybackIsNotCommitted() =
        runBlocking {
            val file = Files.createTempFile("metrolist-stale-playback", ".wav")
            val player = MusicPlayer()
            try {
                Files.write(file, silentWav())
                val song = SongItem("id", "Title", null, emptyList(), null)

                assertFalse(
                    player.prepareAndPlay(
                        song = song,
                        resource = resource(song.id, file.toString()),
                        shouldCommit = { false },
                    ),
                )
                assertNull(player.currentSong.value)
                assertNull(player.currentPlaybackResource.value)
            } finally {
                player.release()
                Files.deleteIfExists(file)
            }
        }

    @Test
    fun removingAnInFlightItemRequestsItsReplacement() =
        runBlocking {
            val player = MusicPlayer()
            val songs =
                listOf(
                    SongItem("first", "First", null, emptyList(), null),
                    SongItem("second", "Second", null, emptyList(), null),
                )
            try {
                player.setQueue(songs, startIndex = 0, startPlaying = true)

                player.removeQueueItem(0)

                assertEquals(QueuePlaybackRequest(2L, songs[1]), player.queuePlaybackRequests.first())
            } finally {
                player.release()
            }
        }

    @Test
    fun removingAnEarlierItemKeepsTheCurrentInFlightRequest() =
        runBlocking {
            val player = MusicPlayer()
            val songs =
                listOf(
                    SongItem("first", "First", null, emptyList(), null),
                    SongItem("second", "Second", null, emptyList(), null),
                )
            try {
                player.setQueue(songs, startIndex = 1, startPlaying = true)

                player.removeQueueItem(0)

                assertEquals(1L, player.latestQueuePlaybackRequestId)
                assertEquals(QueuePlaybackRequest(1L, songs[1]), player.queuePlaybackRequests.first())
            } finally {
                player.release()
            }
        }

    @Test
    fun removingAnEarlierItemDoesNotRestartActivePlayback() {
        val file = Files.createTempFile("metrolist-active-queue", ".wav")
        val player = MusicPlayer()
        val songs =
            listOf(
                SongItem("first", "First", null, emptyList(), null),
                SongItem("second", "Second", null, emptyList(), null),
            )
        try {
            Files.write(file, silentWav())
            assumeAudioOutputAvailable()
            player.setQueue(songs, startIndex = 1, startPlaying = true)
            val prepared = player.playPaused(songs[1], resource(songs[1].id, file.toString()))
            assertTrue(prepared, "playPaused failed: ${player.loadFailure.value?.category}")

            player.removeQueueItem(0)

            assertEquals(1L, player.latestQueuePlaybackRequestId)
            assertEquals(songs[1].id, player.currentSong.value?.id)
            assertEquals(0, player.currentMediaItemIndex.value)
        } finally {
            player.release()
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun pendingQueueSongDoesNotReceiveThePreviousPlayersDuration() =
        runBlocking {
            val file = Files.createTempFile("metrolist-pending-duration", ".wav")
            val player = MusicPlayer()
            val current = SongItem("current", "Current", null, emptyList(), null)
            val pending = SongItem("pending", "Pending", null, emptyList(), null)
            try {
                Files.write(file, silentWav())
                assumeAudioOutputAvailable()
                assertTrue(player.playPaused(current, resource(current.id, file.toString())))

                player.setQueue(listOf(pending), startIndex = 0, startPlaying = true)
                delay(150.milliseconds)

                assertSame(pending, player.songQueue.value.single())
                assertNull(
                    player.songQueue.value
                        .single()
                        .duration,
                )
            } finally {
                player.release()
                Files.deleteIfExists(file)
            }
        }

    @Test
    fun pendingPlaybackStopsTheOldPlayerAndPublishesTheSelectedSong() {
        val file = Files.createTempFile("metrolist-pending-playback", ".wav")
        val player = MusicPlayer()
        val current = SongItem("current", "Current", null, emptyList(), null)
        val pending = SongItem("pending", "Pending", null, emptyList(), null)
        try {
            Files.write(file, silentWav())
            assumeAudioOutputAvailable()
            assertTrue(player.playPaused(current, resource(current.id, file.toString())))

            player.beginPendingPlayback(pending)

            assertSame(pending, player.currentSong.value)
            assertNull(player.currentPlaybackResource.value)
            assertEquals(0L, player.currentPlaybackInstanceId)
            assertFalse(player.isPlaying.value)
        } finally {
            player.release()
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun stalePendingTransitionCannotReplaceNewSelection() {
        val player = MusicPlayer()
        val first = SongItem("first", "First", null, emptyList(), null)
        val second = SongItem("second", "Second", null, emptyList(), null)

        val staleTransitionId = player.beginPendingPlayback(first)
        player.beginPendingPlayback(second)

        assertFalse(player.playPending(first, "missing-file", staleTransitionId))
        assertSame(second, player.currentSong.value)
        assertEquals(0L, player.currentPlaybackInstanceId)
        player.release()
    }

    @Test
    fun failedPausedLoadRetainsCurrentSongForRetry() {
        val player = MusicPlayer()
        val song = SongItem("id", "Title", null, emptyList(), null)

        assertFalse(
            player.playPaused(
                song,
                PlaybackResource(
                    videoId = song.id,
                    url = "/path/that/does/not/exist.wav",
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null,
                ),
            ),
        )
        assertNotNull(player.currentSong.value)
        assertNotNull(player.loadFailure.value)

        player.release()
    }

    @Test
    fun failedRecoveryKeepsPreparedPlaybackResource() {
        val file = Files.createTempFile("metrolist-player-recovery", ".wav")
        val player = MusicPlayer()
        try {
            Files.write(file, silentWav())
            assumeAudioOutputAvailable()
            val song = SongItem("id", "Title", null, emptyList(), null)
            val original = resource(song.id, file.toString())

            val prepared = player.playPaused(song, original)
            assertTrue(prepared, "playPaused failed: ${player.loadFailure.value?.category}")
            assertFalse(player.playRecovered(song, resource(song.id, "/missing/recovery.wav"), 500, false))

            assertSame(original, player.currentPlaybackResource.value)
            assertSame(song, player.currentSong.value)
        } finally {
            player.release()
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun recoveryHandoffUsesTheLiveSourcePositionAndIntent() {
        val file = Files.createTempFile("metrolist-player-handoff", ".wav")
        val player = MusicPlayer()
        try {
            Files.write(file, silentWav())
            assumeAudioOutputAvailable()
            val song = SongItem("id", "Title", null, emptyList(), null)
            val resource = resource(song.id, file.toString())
            assertTrue(player.playPaused(song, resource))
            player.resume()
            assertTrue(player.wantsPlayback)
            var observedPosition = -1L

            assertTrue(
                player.playRecovered(
                    song = song,
                    resource = resource,
                    positionMs = 50L,
                    resumePlayback = true,
                    handoffPosition = { position ->
                        observedPosition = position
                        player.pause()
                        250L
                    },
                    recoveryPlaybackInstanceId = player.currentPlaybackInstanceId,
                ),
            )

            assertTrue(observedPosition >= 0L)
            assertEquals(250L, player.currentPosition.value)
            assertFalse(player.wantsPlayback)
        } finally {
            player.release()
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun seekingAndPausingKeepPreparedGaplessTrackReadyForPromotion() {
        val currentFile = Files.createTempFile("metrolist-player-gapless-current", ".wav")
        val nextFile = Files.createTempFile("metrolist-player-gapless-next", ".wav")
        val player = MusicPlayer()
        try {
            Files.write(currentFile, silentWav())
            Files.write(nextFile, silentWav())
            assumeAudioOutputAvailable()
            val current = SongItem("current", "Current", null, emptyList(), null)
            val next = SongItem("next", "Next", null, emptyList(), null)
            val currentResource = resource(current.id, currentFile.toString())
            val nextResource = resource(next.id, nextFile.toString())

            assertTrue(player.playPaused(current, currentResource))
            val token =
                assertNotNull(
                    player.prepareNextTrack(
                        resource = nextResource,
                        expectedCurrentPlaybackInstanceId = player.currentPlaybackInstanceId,
                        expectedCurrentVideoId = current.id,
                        startPaused = true,
                    ),
                )

            player.seekTo(500L)
            player.pause()

            assertTrue(player.swapToNext(token, nextResource))
            assertEquals(next.id, player.currentPlaybackResource.value?.videoId)
        } finally {
            player.release()
            Files.deleteIfExists(currentFile)
            Files.deleteIfExists(nextFile)
        }
    }

    private fun resource(
        videoId: String,
        url: String,
    ) = PlaybackResource(
        videoId = videoId,
        url = url,
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
    )

    private fun silentWav(): ByteArray {
        val sampleRate = 8_000
        val samples = 8_000
        val dataSize = samples * 2
        val bytes = ByteArray(44 + dataSize)

        fun putAscii(
            offset: Int,
            value: String,
        ) = value.toByteArray(Charsets.US_ASCII).copyInto(bytes, offset)

        fun putInt(
            offset: Int,
            value: Int,
        ) = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(value)

        fun putShort(
            offset: Int,
            value: Int,
        ) = ByteBuffer.wrap(bytes, offset, 2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort())

        putAscii(0, "RIFF")
        putInt(4, bytes.size - 8)
        putAscii(8, "WAVEfmt ")
        putInt(16, 16)
        putShort(20, 1)
        putShort(22, 1)
        putInt(24, sampleRate)
        putInt(28, sampleRate * 2)
        putShort(32, 2)
        putShort(34, 16)
        putAscii(36, "data")
        putInt(40, dataSize)
        return bytes
    }
}
