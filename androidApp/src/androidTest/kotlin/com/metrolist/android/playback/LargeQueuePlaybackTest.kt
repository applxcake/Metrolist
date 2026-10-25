package com.metrolist.android.playback

import android.util.Base64
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.PlaybackFailureCategory
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds

class LargeQueuePlaybackTest {
    @Test
    fun androidPlayerKeepsLargeQueueItemsPendingUntilResolved() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val songs = List(3_710, ::song)
        var player: ExoPlaybackPlayer? = null

        try {
            instrumentation.runOnMainSync {
                val created = ExoPlaybackPlayer(instrumentation.targetContext)
                player = created
                created.setQueue(songs, startIndex = 0, startPlaying = false)
                created.skipToQueueItem(1)
            }

            val activePlayer = requireNotNull(player)
            assertEquals(3_710, activePlayer.songQueue.value.size)
            assertEquals(1, activePlayer.currentMediaItemIndex.value)
            assertEquals(songs[1], activePlayer.currentSong.value)
            assertNull(activePlayer.currentPlaybackResource.value)
        } finally {
            player?.let { instrumentation.runOnMainSync(it::release) }
        }
    }

    @Test
    fun androidPlayerPreparesLocalAudio() =
        runBlocking {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val audioFile = context.cacheDir.resolve("android-player-test.wav")
            audioFile.writeBytes(silentWav())
            val song = song(0)
            var player: ExoPlaybackPlayer? = null

            try {
                val prepared =
                    withContext(Dispatchers.Main) {
                        ExoPlaybackPlayer(context).also { player = it }.prepareAndPlay(
                            song = song,
                            resource = PlaybackResource(song.id, audioFile.toURI().toString(), emptyMap(), null, null),
                            resumePlayback = false,
                        )
                    }

                assertTrue(prepared)
                val activePlayer = requireNotNull(player)
                assertEquals(song, activePlayer.currentSong.value)
                assertEquals(song.id, activePlayer.currentPlaybackResource.value?.videoId)

                val failure = async(start = CoroutineStart.UNDISPATCHED) { activePlayer.streamFailure.first() }
                withContext(Dispatchers.Default) { activePlayer.invalidateActiveStreamForNetworkChange() }
                assertEquals(PlaybackFailureCategory.NETWORK, withTimeout(5_000L.milliseconds) { failure.await() }.failure.category)
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun failedPreloadReportsOnceWithoutStoppingForegroundPlayback() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("preload-failure-primary.wav")
            audioFile.writeBytes(silentWav(durationSeconds = 30))
            val player = withContext(Dispatchers.Main) { ExoPlaybackPlayer(context) }
            val failures = mutableListOf<Throwable>()
            try {
                withContext(Dispatchers.Main) {
                    assertTrue(
                        player.prepareAndPlay(
                            song(0),
                            PlaybackResource(song(0).id, audioFile.toURI().toString(), emptyMap(), null, null),
                        ),
                    )
                    val instance = player.currentPlaybackInstanceId
                    val missing = context.cacheDir.resolve("missing-preload-${System.nanoTime()}.wav")
                    val resource = PlaybackResource(song(1).id, missing.toURI().toString(), emptyMap(), null, null)
                    assertNull(
                        withTimeout(5_000L.milliseconds) {
                            player.prepareNextTrack(resource, startPaused = true, onFailure = { failures += it })
                        },
                    )
                    delay(1_000L.milliseconds)
                    assertEquals(1, failures.size)
                    assertEquals(instance, player.currentPlaybackInstanceId)
                    assertTrue(player.isPlaying.value)
                    assertNull(player.loadError.value)
                }
            } finally {
                withContext(Dispatchers.Main) { player.release() }
                audioFile.delete()
            }
        }

    @Test
    fun preloadRetriesTransientErrorsButReleasesTerminalErrorsAfterPreparation() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val wav = silentWav(durationSeconds = 30)
            val primary = context.cacheDir.resolve("preload-retry-primary.wav")
            primary.writeBytes(wav)
            try {
                for (failAfterPreparation in listOf(false, true)) {
                    val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
                    val attempts = AtomicInteger()
                    val releaseResponse = CountDownLatch(1)
                    val serving =
                        thread(isDaemon = true) {
                            try {
                                while (!server.isClosed) {
                                    server.accept().use { socket ->
                                        socket.soTimeout = 5_000
                                        val reader = socket.getInputStream().bufferedReader()
                                        while (!reader.readLine().isNullOrEmpty()) Unit
                                        val attempt = attempts.incrementAndGet()
                                        val output = socket.getOutputStream()
                                        if ((attempt == 1) == failAfterPreparation) {
                                            output.write(
                                                "HTTP/1.1 200 OK\r\nContent-Type: audio/wav\r\nContent-Length: ${wav.size}\r\nConnection: close\r\n\r\n"
                                                    .toByteArray(),
                                            )
                                            output.write(wav, 0, if (failAfterPreparation) 65_536 else wav.size)
                                            output.flush()
                                            if (failAfterPreparation) releaseResponse.await(15L, TimeUnit.SECONDS)
                                        } else {
                                            output.write(
                                                "HTTP/1.1 503 Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(),
                                            )
                                        }
                                    }
                                }
                            } catch (_: IOException) {
                                // Closing the player/server ends the test's loopback connection.
                            }
                        }
                    val failures = mutableListOf<Throwable>()
                    val player = withContext(Dispatchers.Main) { ExoPlaybackPlayer(context) }
                    try {
                        withContext(Dispatchers.Main) {
                            assertTrue(
                                player.prepareAndPlay(
                                    song(0),
                                    PlaybackResource(song(0).id, primary.toURI().toString(), emptyMap(), null, null),
                                ),
                            )
                            val instance = player.currentPlaybackInstanceId
                            val resource =
                                PlaybackResource(
                                    song(1).id,
                                    "http://127.0.0.1:${server.localPort}/audio.wav",
                                    emptyMap(),
                                    null,
                                    null,
                                    mimeType = "audio/wav",
                                )
                            val token =
                                requireNotNull(
                                    player.prepareNextTrack(resource, startPaused = true, onFailure = { failures += it }),
                                )
                            assertTrue(failures.isEmpty())
                            releaseResponse.countDown()
                            if (failAfterPreparation) {
                                withTimeout(10_000L.milliseconds) {
                                    while (failures.isEmpty()) delay(25L.milliseconds)
                                }
                                assertEquals(1, failures.size)
                                assertFalse(player.isPreloadedPlaybackActive(token))
                                val stoppedAt = attempts.get()
                                delay(1_000L.milliseconds)
                                assertEquals(stoppedAt, attempts.get())
                                assertTrue(attempts.get() <= 5)
                            } else {
                                assertEquals(2, attempts.get())
                                assertTrue(player.isPreloadedPlaybackActive(token))
                            }
                            assertEquals(instance, player.currentPlaybackInstanceId)
                            assertTrue(player.isPlaying.value)
                        }
                    } finally {
                        releaseResponse.countDown()
                        withContext(Dispatchers.Main) { player.release() }
                        server.close()
                        serving.join(1_000L)
                    }
                }
            } finally {
                primary.delete()
            }
        }

    @Test
    fun realtimePositionDoesNotStallBetweenLyricsSamples() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("android-player-position.wav")
            audioFile.writeBytes(silentWav(durationSeconds = 30))
            val song = song(0)
            var player: ExoPlaybackPlayer? = null

            try {
                withContext(Dispatchers.Main) {
                    val active = ExoPlaybackPlayer(context).also { player = it }
                    assertTrue(
                        active.prepareAndPlay(
                            song,
                            PlaybackResource(song.id, audioFile.toURI().toString(), emptyMap(), null, null),
                        ),
                    )
                    withTimeout(5_000L.milliseconds) {
                        while (!active.isPlaying.value || active.getRealtimePositionMs() < 500L) {
                            delay(25L.milliseconds)
                        }
                    }

                    var previousPosition = active.getRealtimePositionMs()
                    var advancingSamples = 0
                    var largestPublishedPositionLagMs = 0L
                    repeat(40) {
                        delay(25L.milliseconds)
                        val position = active.getRealtimePositionMs()
                        if (position > previousPosition) advancingSamples++
                        largestPublishedPositionLagMs = maxOf(largestPublishedPositionLagMs, position - active.currentPosition.value)
                        previousPosition = position
                    }
                    // Dynamic scheduling leaves most reads stale despite audio continuing to play.
                    assertTrue("Only $advancingSamples of 40 position samples advanced", advancingSamples >= 30)
                    assertTrue(
                        "Published lyrics position lagged the player by ${largestPublishedPositionLagMs}ms",
                        largestPublishedPositionLagMs < 50L,
                    )
                }
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun pausedPreloadKeepsLatestSpeedAndPromotesWithoutResuming() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("android-player-preload.wav")
            audioFile.writeBytes(silentWav(durationSeconds = 30))
            val songs = List(2, ::song)
            val resource = PlaybackResource(songs[0].id, audioFile.toURI().toString(), emptyMap(), null, null)
            val nextResource = resource.copy(videoId = songs[1].id)
            var player: ExoPlaybackPlayer? = null
            try {
                withContext(Dispatchers.Main) {
                    val active = ExoPlaybackPlayer(context).also { player = it }
                    active.setQueue(songs, startPlaying = false)
                    assertTrue(active.prepareAndPlay(songs[0], resource, resumePlayback = false))
                    val preparation =
                        async(start = CoroutineStart.UNDISPATCHED) {
                            active.prepareNextTrack(nextResource, startPaused = true)
                        }
                    active.setPlaybackSpeed(1.25f)
                    val token = requireNotNull(withTimeout(10_000L.milliseconds) { preparation.await() })
                    val candidate = activeMedia3Player(active, "nextPlayer")
                    assertEquals(1.25f, candidate.playbackParameters.speed, 0f)

                    active.pause()
                    assertTrue(active.isPreloadedPlaybackActive(token))
                    active.setPlaybackSpeed(1.5f)
                    assertEquals(1.5f, candidate.playbackParameters.speed, 0f)
                    assertTrue(active.startNextPlayback())
                    assertFalse(candidate.playWhenReady)

                    assertTrue(active.swapToPreloadedQueueNext(token, nextResource))
                    assertEquals(songs[1], active.currentSong.value)
                    assertEquals(1.5f, activeMedia3Player(active).playbackParameters.speed, 0f)
                    assertFalse(active.wantsPlayback)
                }
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun activePreloadedPlaybackPausesAndResumesWithThePrimary() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("android-player-crossfade-pause.wav")
            audioFile.writeBytes(silentWav(durationSeconds = 30))
            val songs = List(2, ::song)
            val resource = PlaybackResource(songs[0].id, audioFile.toURI().toString(), emptyMap(), null, null)
            val nextResource = resource.copy(videoId = songs[1].id)
            var player: ExoPlaybackPlayer? = null
            try {
                withContext(Dispatchers.Main) {
                    val active = ExoPlaybackPlayer(context).also { player = it }
                    active.setQueue(songs, startPlaying = true)
                    assertTrue(active.prepareAndPlay(songs[0], resource))
                    requireNotNull(active.prepareNextTrack(nextResource, startPaused = true))
                    assertTrue(active.startNextPlayback())
                    val primary = activeMedia3Player(active)
                    val candidate = activeMedia3Player(active, "nextPlayer")
                    assertTrue(primary.playWhenReady)
                    assertTrue(candidate.playWhenReady)

                    active.pause()
                    assertFalse(primary.playWhenReady)
                    assertFalse(candidate.playWhenReady)

                    active.resume()
                    assertTrue(primary.playWhenReady)
                    assertTrue(candidate.playWhenReady)
                }
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun preloadSurvivesChangesThatKeepTheSameNextTrack() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("android-player-queue-preload.wav")
            audioFile.writeBytes(silentWav(durationSeconds = 30))
            val songs = List(3, ::song)
            val resource = PlaybackResource(songs[0].id, audioFile.toURI().toString(), emptyMap(), null, null)
            val nextResource = resource.copy(videoId = songs[1].id)
            var player: ExoPlaybackPlayer? = null
            try {
                withContext(Dispatchers.Main) {
                    val active = ExoPlaybackPlayer(context).also { player = it }
                    active.setQueue(songs, startPlaying = false)
                    assertTrue(active.prepareAndPlay(songs[0], resource, resumePlayback = false))
                    val token =
                        requireNotNull(
                            withTimeout(10_000L.milliseconds) { active.prepareNextTrack(nextResource, startPaused = true) },
                        )

                    active.updateQueueItems(mapOf(1 to songs[1].copy(title = "Updated")))
                    active.addToQueue(song(3))
                    active.seekTo(1_000L)
                    assertTrue(active.isPreloadedPlaybackActive(token))

                    active.moveQueueItem(1, 2)
                    assertFalse(active.isPreloadedPlaybackActive(token))
                }
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun warmedVideoReplacementRendersBeforeHandoffAndKeepsItsTrackSelected() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val firstAudioFile = context.cacheDir.resolve("android-player-first.wav")
            val replacementAudioFile = context.cacheDir.resolve("android-player-replacement.wav")
            val videoFile = context.cacheDir.resolve("android-player-video.mp4")
            val song = song(0)
            var player: ExoPlaybackPlayer? = null
            firstAudioFile.writeBytes(silentWav(durationSeconds = 8))
            replacementAudioFile.writeBytes(silentWav(durationSeconds = 8))
            videoFile.writeBytes(Base64.decode(TEST_VIDEO_BASE64, Base64.DEFAULT))
            val audioResource =
                PlaybackResource(
                    videoId = song.id,
                    url = firstAudioFile.toURI().toString(),
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null,
                    mimeType = "audio/wav",
                    requireBoundedRange = false,
                )
            val videoResource =
                audioResource.copy(
                    url = replacementAudioFile.toURI().toString(),
                    videoUrl = videoFile.toURI().toString(),
                    videoWidth = 160,
                    videoHeight = 90,
                    videoMimeType = "video/mp4",
                    videoCodecs = "avc1.42c01e",
                )

            try {
                withContext(Dispatchers.Main) {
                    player = ExoPlaybackPlayer(context)
                    assertTrue(player.prepareAndPlay(song, audioResource, resumePlayback = true))
                }
                val activePlayer = requireNotNull(player)
                withTimeout(5_000L.milliseconds) { activePlayer.isPlaying.first { it } }
                delay(1_250L.milliseconds)
                val previousInstance = activePlayer.currentPlaybackInstanceId
                val startPosition = withContext(Dispatchers.Main) { activePlayer.getRealtimePositionMs() }

                assertTrue(
                    withContext(Dispatchers.Main) {
                        activePlayer.prepareAndPlay(
                            song = song,
                            resource = videoResource,
                            positionMs = 0L,
                            resumePlayback = true,
                            positionMsProvider = activePlayer::getRealtimePositionMs,
                        )
                    },
                )

                withContext(Dispatchers.Main) {
                    val media3Player = activeMedia3Player(activePlayer)
                    assertTrue(media3Player.playWhenReady)
                    assertTrue(media3Player.isPlaying)
                    assertFalse(media3Player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO))
                    assertTrue(activePlayer.currentPlaybackInstanceId > previousInstance)
                    assertEquals(videoResource, activePlayer.currentPlaybackResource.value)
                    assertTrue(media3Player.currentPosition >= startPosition - 250L)

                    activePlayer.pause()
                }
                withTimeout(5_000L.milliseconds) { activePlayer.isPlaying.first { !it } }

                assertTrue(
                    withContext(Dispatchers.Main) {
                        activePlayer.prepareAndPlay(
                            song = song,
                            resource = audioResource,
                            positionMs = activePlayer.getRealtimePositionMs(),
                            resumePlayback = true,
                        )
                    },
                )
                withContext(Dispatchers.Main) {
                    assertFalse(activePlayer.wantsPlayback)
                    assertFalse(activeMedia3Player(activePlayer).isPlaying)
                }
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                firstAudioFile.delete()
                replacementAudioFile.delete()
                videoFile.delete()
            }
        }

    @Test
    fun progressiveAudioStopsReadingNearThePlaybackBufferLimit() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audio = silentWav(durationSeconds = 120)
            withContext(Dispatchers.Main) {
                val player = ExoPlayer.Builder(context).setLoadControl(createPlaybackLoadControl()).build()
                try {
                    player.setMediaSource(
                        buildStreamingMediaSource(
                            DataSource.Factory { ByteArrayDataSource(audio) },
                            "https://media.example.test/videoplayback",
                            "audio/wav",
                        ),
                    )
                    player.prepare()
                    withTimeout(5_000L.milliseconds) {
                        while (player.playbackState != Player.STATE_READY || player.isLoading ||
                            player.bufferedPosition < 20_000L
                        ) {
                            delay(10L.milliseconds)
                        }
                    }
                    assertTrue("Loader exceeded the time budget: ${player.bufferedPosition}", player.bufferedPosition in 20_000L..30_000L)
                } finally {
                    player.release()
                }
            }
        }

    @Test
    fun audioOutputGateMutesRendererWithoutChangingPlaybackIntentOrUserVolume() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("android-audio-output-gate.wav")
            val song = song(0)
            val rendererVolumes = mutableListOf<Float>()
            val listener =
                object : Player.Listener {
                    override fun onVolumeChanged(volume: Float) {
                        rendererVolumes += volume
                    }
                }
            var player: ExoPlaybackPlayer? = null
            audioFile.writeBytes(silentWav())

            try {
                val prepared =
                    withContext(Dispatchers.Main) {
                        ExoPlaybackPlayer(context)
                            .also {
                                player = it
                                it.addPlayerListener(listener)
                            }.prepareAndPlay(
                                song = song,
                                resource =
                                    PlaybackResource(
                                        song.id,
                                        audioFile.toURI().toString(),
                                        emptyMap(),
                                        null,
                                        null,
                                    ),
                                resumePlayback = true,
                            )
                    }
                assertTrue(prepared)

                withContext(Dispatchers.Main) {
                    val activePlayer = requireNotNull(player)
                    activePlayer.setVolume(0.355f)
                    assertEquals(0.355f, rendererVolumes.last(), 0f)

                    activePlayer.setAudioOutputEnabled(false)
                    assertTrue(activePlayer.wantsPlayback)
                    assertEquals(0.355f, activePlayer.volume.value, 0f)
                    assertEquals(0f, rendererVolumes.last(), 0f)

                    activePlayer.setVolume(0.725f)
                    assertTrue(activePlayer.wantsPlayback)
                    assertEquals(0.725f, activePlayer.volume.value, 0f)
                    assertEquals(0f, rendererVolumes.last(), 0f)

                    activePlayer.setAudioOutputEnabled(true)
                    assertTrue(activePlayer.wantsPlayback)
                    assertEquals(0.725f, activePlayer.volume.value, 0f)
                    assertEquals(0.725f, rendererVolumes.last(), 0f)
                }
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun playbackBenchmarkUsesMedia3() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("media3-benchmark-test.wav")
            val httpClient = HttpClient()
            val player = ExoPlaybackBenchmarkPlayer(context)
            audioFile.writeBytes(silentWav())

            try {
                assertTrue(
                    player.prepare(
                        resource = PlaybackResource("benchmark", audioFile.toURI().toString(), emptyMap(), null, null),
                        httpClient = httpClient,
                        onResponseStatus = {},
                    ),
                )
                assertTrue(player.duration() > 0L)
            } finally {
                player.close()
                httpClient.close()
                audioFile.delete()
            }
        }

    @Test
    fun media3ShufflePropertyControlsThePlaybackQueue() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var player: ExoPlaybackPlayer? = null
        var adapter: MediaSessionPlayer? = null

        try {
            instrumentation.runOnMainSync {
                val createdPlayer = ExoPlaybackPlayer(instrumentation.targetContext)
                val createdAdapter = MediaSessionPlayer(createdPlayer, MutableStateFlow(Player.REPEAT_MODE_OFF))
                player = createdPlayer
                adapter = createdAdapter
                createdPlayer.setQueue(List(10, ::song), startIndex = 0, startPlaying = false)

                createdAdapter.shuffleModeEnabled = true
                assertTrue(createdAdapter.shuffleModeEnabled)
                assertTrue(createdPlayer.isShuffleEnabled)

                createdAdapter.shuffleModeEnabled = false
                assertFalse(createdAdapter.shuffleModeEnabled)
                assertFalse(createdPlayer.isShuffleEnabled)
            }
        } finally {
            adapter?.let { instrumentation.runOnMainSync(it::release) }
                ?: player?.let { instrumentation.runOnMainSync(it::release) }
        }
    }

    private fun song(index: Int) =
        SongItem(
            id = "queue-$index",
            title = "Queue $index",
            thumbnail = null,
            artists = listOf(ArtistTiny(id = null, name = "Artist")),
            album = null,
        )

    private fun activeMedia3Player(
        player: ExoPlaybackPlayer,
        field: String = "exo",
    ): ExoPlayer =
        ExoPlaybackPlayer::class.java
            .getDeclaredField(field)
            .apply { isAccessible = true }
            .get(player) as ExoPlayer

    private fun silentWav(durationSeconds: Int = 1): ByteArray {
        val sampleRate = 8_000
        val pcm = ByteArray(sampleRate * 2 * durationSeconds)
        return ByteBuffer
            .allocate(44 + pcm.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply {
                put("RIFF".toByteArray())
                putInt(36 + pcm.size)
                put("WAVEfmt ".toByteArray())
                putInt(16)
                putShort(1)
                putShort(1)
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2)
                putShort(16)
                put("data".toByteArray())
                putInt(pcm.size)
                put(pcm)
            }.array()
    }
}

private const val TEST_VIDEO_BASE64 =
    """
    AAAAIGZ0eXBpc29tAAACAGlzb21pc28yYXZjMW1wNDEAAARmbW9vdgAAAGxtdmhkAAAAAAAAAAAAAAAAAAAD6AAAH0AAAQAAAQAAAAAAAAAAAAAAAAEAAAAA
    AAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAgAAA5F0cmFrAAAAXHRraGQAAAADAAAAAAAAAAAAAAAB
    AAAAAAAAH0AAAAAAAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAABAAAAAAAAAAAAAAAAAABAAAAAAKAAAABaAAAAAAAkZWR0cwAAABxlbHN0AAAAAAAA
    AAEAAB9AAAAAAAABAAAAAAMJbWRpYQAAACBtZGhkAAAAAAAAAAAAAAAAAAAoAAABQABVxAAAAAAALWhkbHIAAAAAAAAAAHZpZGUAAAAAAAAAAAAAAABWaWRl
    b0hhbmRsZXIAAAACtG1pbmYAAAAUdm1oZAAAAAEAAAAAAAAAAAAAACRkaW5mAAAAHGRyZWYAAAAAAAAAAQAAAAx1cmwgAAAAAQAAAnRzdGJsAAAAvHN0c2QA
    AAAAAAAAAQAAAKxhdmMxAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAKAAWgBIAAAASAAAAAAAAAABFExhdmM2My4xLjEwMSBsaWJ4MjY0AAAAAAAAAAAAAAAA
    GP//AAAAMmF2Y0MBQsAe/+EAGWdCwB6mEQo35MBEAAADAAQAAAMAUDxYuEYBAAZoyEIPEyAAAAAQcGFzcAAAAAEAAAABAAAAFGJ0cnQAAAAAAAAGawAAAAAA
    AAAYc3R0cwAAAAAAAAABAAAAUAAABAAAAAAUc3RzcwAAAAAAAAABAAAAAQAAABxzdHNjAAAAAAAAAAEAAAABAAAAUAAAAAEAAAFUc3RzegAAAAAAAAAAAAAA
    UAAAArcAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwA
    AAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAA
    DAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwA
    AAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAADAAAAAwAAAAMAAAAFHN0Y28AAAAAAAAAAQAABJYAAABhdWR0YQAAAFltZXRhAAAA
    AAAAACFoZGxyAAAAAAAAAABtZGlyYXBwbAAAAAAAAAAAAAAAACxpbHN0AAAAJKl0b28AAAAcZGF0YQAAAAEAAAAATGF2ZjYzLjEuMTAxAAAACGZyZWUAAAZz
    bWRhdAAAAnUGBf//cdxF6b3m2Ui3lizYINkj7u94MjY0IC0gY29yZSAxNjUgcjMyMjIgYjM1NjA1YSAtIEguMjY0L01QRUctNCBBVkMgY29kZWMgLSBDb3B5
    bGVmdCAyMDAzLTIwMjUgLSBodHRwOi8vd3d3LnZpZGVvbGFuLm9yZy94MjY0Lmh0bWwgLSBvcHRpb25zOiBjYWJhYz0wIHJlZj0xNiBkZWJsb2NrPTE6LTM6
    LTMgYW5hbHlzZT0weDE6MHgxMzEgbWU9dW1oIHN1Ym1lPTEwIHBzeT0xIHBzeV9yZD0yLjAwOjAuNzAgbWl4ZWRfcmVmPTEgbWVfcmFuZ2U9MjQgY2hyb21h
    X21lPTEgdHJlbGxpcz0yIDh4OGRjdD0wIGNxbT0wIGRlYWR6b25lPTIxLDExIGZhc3RfcHNraXA9MSBjaHJvbWFfcXBfb2Zmc2V0PS00IHRocmVhZHM9MyBs
    b29rYWhlYWRfdGhyZWFkcz0xIHNsaWNlZF90aHJlYWRzPTAgbnI9MCBkZWNpbWF0ZT0xIGludGVybGFjZWQ9MCBibHVyYXlfY29tcGF0PTAgY29uc3RyYWlu
    ZWRfaW50cmE9MCBiZnJhbWVzPTAgd2VpZ2h0cD0wIGtleWludD0yNTAga2V5aW50X21pbj0xMCBzY2VuZWN1dD00MCBpbnRyYV9yZWZyZXNoPTAgcmNfbG9v
    a2FoZWFkPTYwIHJjPWNyZiBtYnRyZWU9MSBjcmY9MjMuMCBxY29tcD0wLjYwIHFwbWluPTAgcXBtYXg9NjkgcXBzdGVwPTQgaXBfcmF0aW89MS40MCBhcT0x
    OjEuMjAAgAAAADpliIICWc5MUAAcUZOTk5OTk5OTk666666666666666666666666666666666666666666666666668AAAACEGaHASznB7AAAAACEGaKgEs
    5wewAAAACEGaOwEs5wewAAAACEGaSQBLOcHsAAAACEGaWUBLOcHsAAAACEGaaYBLOcHsAAAACEGaecBLOcHsAAAACEGaiIASznB7AAAACEGamJASznB7AAAA
    CEGaqKASznB7AAAACEGauLASznB7AAAACEGayMASznB7AAAACEGa2NASznB7AAAACEGa6OASznB7AAAACEGa+PASznB7AAAACEGbAAlnOD2AAAAACEGbEAln
    OD2AAAAACEGbIAlnOD2AAAAACEGbMAlnOD2AAAAACEGbQAlnOD2AAAAACEGbUAlnOD2AAAAACEGbYAlnOD2AAAAACEGbcAlnOD2AAAAACEGbgAlnOD2AAAAA
    CEGbkAlnOD2AAAAACEGboAlnOD2AAAAACEGbsAlnOD2AAAAACEGbwAlnOD2AAAAACEGb0AlnOD2AAAAACEGb4AlnOD2AAAAACEGb8AlnOD2AAAAACEGaAAln
    OD2AAAAACEGaEAlnOD2AAAAACEGaIAlnOD2AAAAACEGaMAlnOD2AAAAACEGaQAlnOD2AAAAACEGaUAlnOD2AAAAACEGaYAlnOD2AAAAACEGacAlnOD2AAAAA
    CEGagAlnOD2AAAAACEGakAlnOD2AAAAACEGaoAlnOD2AAAAACEGasAlnOD2AAAAACEGawAlnOD2AAAAACEGa0AlnOD2AAAAACEGa4AlnOD2AAAAACEGa8Aln
    OD2AAAAACEGbAAlnOD2AAAAACEGbEAlnOD2AAAAACEGbIAlnOD2AAAAACEGbMAlnOD2AAAAACEGbQAlnOD2AAAAACEGbUAlnOD2AAAAACEGbYAlnOD2AAAAA
    CEGbcAlnOD2AAAAACEGbgAlnOD2AAAAACEGbkAlnOD2AAAAACEGboAlnOD2AAAAACEGbsAlnOD2AAAAACEGbwAlnOD2AAAAACEGb0AlnOD2AAAAACEGb4Aln
    OD2AAAAACEGb8AlnOD2AAAAACEGaAAlnOD2AAAAACEGaEAlnOD2AAAAACEGaIAlnOD2AAAAACEGaMAlnOD2AAAAACEGaQAlnOD2AAAAACEGaUAlnOD2AAAAA
    CEGaYAlnOD2AAAAACEGacAlnOD2AAAAACEGagAlnOD2AAAAACEGakAlnOD2AAAAACEGaoAlnOD2AAAAACEGasAlnOD2AAAAACEGawAlnOD2AAAAACEGa0Aln
    OD2AAAAACEGa4AjnOD2AAAAACEGa8AhnOD2A
    """
