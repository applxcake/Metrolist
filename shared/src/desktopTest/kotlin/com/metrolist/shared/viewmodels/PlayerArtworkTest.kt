package com.metrolist.shared.viewmodels

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.intercept.Interceptor
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.YouTubeCanvasMode
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackControllerPlayerSession
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerArtworkTest {
    @Test
    fun resolvingCounterpartKeepsArtworkOfThePlayingItemUntilPlaybackSwitches() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Settings.shared.enableAnimatedCovers = false
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val client = HttpClient(MockEngine { error("Unexpected network request") })
            val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE).build()
            val lookupStarted = CompletableDeferred<Unit>()
            val releaseLookup = CompletableDeferred<Unit>()
            val video =
                SongItem(
                    id = "video",
                    title = "Song",
                    thumbnail = "https://i.ytimg.com/vi/video/hqdefault.jpg",
                    artists = emptyList(),
                    album = AlbumTiny("video-album", "Video album"),
                    musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
                )
            val track =
                video.copy(
                    id = "track",
                    thumbnail = "https://lh3.googleusercontent.com/album=s544",
                    album = AlbumTiny("track-album", "Track album"),
                    musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
                )
            val resolver =
                MusicVideoResolver(
                    counterpartLookup = {
                        lookupStarted.complete(Unit)
                        releaseLookup.await()
                        MusicVideoCounterpart(video.id, track.id, track.musicVideoType, positionMap = null)
                    },
                    songLookup = { track },
                )
            try {
                val controller = TestController(video)
                val vm =
                    withContext(dispatcher) {
                        PlayerViewModel(
                            PlaybackControllerPlayerSession(controller, scope),
                            imageLoader,
                            PlatformContext.INSTANCE,
                            TestPlatform(),
                            LyricsRepository(TestLyricsFetcher, LyricsTranslationClient(client)),
                            AnimatedArtworkService(client),
                            resolver,
                            scope,
                        )
                    }
                withTimeout(5_000L) { lookupStarted.await() }
                assertEquals(
                    video.thumbnail,
                    vm.uiState.value.currentSong
                        ?.displayThumbnail,
                )
                releaseLookup.complete(Unit)
                val resolved = withTimeout(5_000L) { vm.uiState.first { it.counterpartTrackId == track.id } }
                assertEquals(video.id, resolved.currentSong?.id)
                assertEquals(video.thumbnail, resolved.currentSong?.displayThumbnail)
                assertEquals(track.album?.id, resolved.currentSong?.albumId)

                val unhydratedTrack = track.copy(thumbnail = null)
                controller.state.value = PlaybackUiState(currentSong = unhydratedTrack, queue = listOf(unhydratedTrack))
                val switched = withTimeout(5_000L) { vm.uiState.first { it.currentSong?.id == track.id } }
                assertNull(switched.currentSong?.displayThumbnail)

                controller.state.value = PlaybackUiState(currentSong = track, queue = listOf(track))
                val hydrated = withTimeout(5_000L) { vm.uiState.first { it.currentSong?.displayThumbnail == track.thumbnail } }
                assertEquals(track.id, hydrated.currentSong?.id)

                val editedTrack = track.copy(thumbnail = "https://lh3.googleusercontent.com/edited=s544")
                controller.state.value = PlaybackUiState(currentSong = editedTrack, queue = listOf(editedTrack))
                val edited = withTimeout(5_000L) { vm.uiState.first { it.currentSong?.displayThumbnail == editedTrack.thumbnail } }
                assertEquals(track.id, edited.currentSong?.id)
            } finally {
                scope.cancel()
                imageLoader.shutdown()
                client.close()
                dispatcher.close()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun mobileDataClearsCachedArtworkCancelsPreloadingAndResumesWhenAllowed(): Unit =
        runBlocking {
            val originalNetwork = PlaybackNetworkStateStore.current
            Settings.replaceSharedForTest(
                Settings(MapSettings()).apply {
                    enableAnimatedCovers = true
                    disableAnimatedArtworkOnMobileData = true
                },
            )
            PlaybackNetworkStateStore.publish(PlaybackNetworkState("mobile", isCellular = true))
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val client = HttpClient(MockEngine { error("Cached artwork must not require network requests") })
            val service = AnimatedArtworkService(client)
            val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE).build()
            val spotifyLookup = CompletableDeferred<Unit>()
            val spotifyLookupCancelled = CompletableDeferred<Unit>()
            val videoLookup = CompletableDeferred<Unit>()
            val videoLookupCancelled = CompletableDeferred<Unit>()
            val preloading = CompletableDeferred<Unit>()
            val preloadCancelled = CompletableDeferred<Unit>()
            val song = SongItem("song", "Song", null, listOf(ArtistTiny("artist", "Artist")), AlbumTiny("album", "Album"))
            val nextSong = song.copy(id = "next")
            val platform =
                object : TestPlatform() {
                    override val supportsCanvasPreloading = true

                    override suspend fun cachedAnimatedCover(
                        songId: String,
                        source: CanvasContentSource,
                        resolution: AnimatedCoverResolution,
                    ): String? =
                        if (songId == song.id && source == CanvasContentSource.SPOTIFY_CANVAS && !spotifyLookup.isCompleted) {
                            null
                        } else {
                            "file:///$songId-${source.name}.mp4"
                        }

                    override suspend fun spotifyCanvas(
                        title: String,
                        artist: String,
                        album: String?,
                        durationMs: Long?,
                        primaryArtist: String?,
                    ): String? {
                        spotifyLookup.complete(Unit)
                        try {
                            awaitCancellation()
                        } finally {
                            spotifyLookupCancelled.complete(Unit)
                        }
                    }

                    override suspend fun cachedMusicVideoCanvas(
                        songId: String,
                        mode: YouTubeCanvasMode,
                        quality: MusicVideoQuality,
                    ): PlayerViewModel.MusicVideoCanvas {
                        if (songId == song.id && !videoLookup.isCompleted) {
                            videoLookup.complete(Unit)
                            try {
                                awaitCancellation()
                            } finally {
                                videoLookupCancelled.complete(Unit)
                            }
                        }
                        return PlayerViewModel.MusicVideoCanvas(
                            PlaybackResource(
                                videoId = songId,
                                url = "file:///$songId-video.mp4",
                                headers = emptyMap(),
                                loudnessDb = null,
                                expiresAt = null,
                            ),
                            emptyList(),
                        )
                    }

                    override suspend fun preloadAnimatedCover(
                        songId: String,
                        source: CanvasContentSource,
                        url: String,
                    ): String {
                        preloading.complete(Unit)
                        try {
                            awaitCancellation()
                        } finally {
                            preloadCancelled.complete(Unit)
                        }
                    }
                }
            try {
                val controller = TestController(song)
                controller.state.value = PlaybackUiState(currentSong = song, queue = listOf(song, nextSong), currentQueueIndex = 0)
                val vm =
                    withContext(dispatcher) {
                        PlayerViewModel(
                            PlaybackControllerPlayerSession(controller, scope),
                            imageLoader,
                            PlatformContext.INSTANCE,
                            platform,
                            LyricsRepository(TestLyricsFetcher, LyricsTranslationClient(client)),
                            service,
                            MusicVideoResolver(),
                            scope,
                        ).also { it.setCanvasVisible(true) }
                    }
                val blocked = withTimeout(5_000L) { vm.uiState.first { it.currentSong?.id == song.id } }
                assertNull(blocked.currentSong?.spotifyAnimatedCoverUrl)
                assertNull(blocked.currentSong?.appleMusicAnimatedCoverUrl)
                assertNull(blocked.currentSong?.musicVideoCanvas)
                assertTrue(blocked.preloadedCanvases.isEmpty())

                PlaybackNetworkStateStore.publish(PlaybackNetworkState("wifi"))
                withTimeout(5_000L) {
                    spotifyLookup.await()
                    videoLookup.await()
                }
                PlaybackNetworkStateStore.publish(PlaybackNetworkState("mobile", isCellular = true))
                withTimeout(5_000L) {
                    spotifyLookupCancelled.await()
                    videoLookupCancelled.await()
                    vm.uiState.first { it.currentSong?.pendingCanvasSources?.isEmpty() == true }
                }
                PlaybackNetworkStateStore.publish(PlaybackNetworkState("wifi"))
                withTimeout(5_000L) {
                    vm.uiState.first {
                        it.currentSong?.spotifyAnimatedCoverUrl != null && it.currentSong.appleMusicAnimatedCoverUrl != null &&
                            it.currentSong.musicVideoCanvas != null
                    }
                    preloading.await()
                }
                PlaybackNetworkStateStore.publish(PlaybackNetworkState("mobile", isCellular = true))
                val stopped =
                    withTimeout(5_000L) {
                        preloadCancelled.await()
                        vm.uiState.first {
                            it.currentSong?.spotifyAnimatedCoverUrl == null && it.currentSong?.appleMusicAnimatedCoverUrl == null &&
                                it.currentSong?.musicVideoCanvas == null && it.preloadedCanvases.isEmpty() && it.nextCanvasSongId == null
                        }
                    }
                assertTrue(stopped.currentSong != null)
                assertTrue(Settings.shared.enableAnimatedCovers)

                withContext(dispatcher) {
                    Settings.shared.disableAnimatedArtworkOnMobileData = false
                    Snapshot.sendApplyNotifications()
                }
                withTimeout(5_000L) {
                    vm.uiState.first {
                        it.currentSong?.spotifyAnimatedCoverUrl != null && it.currentSong.appleMusicAnimatedCoverUrl != null &&
                            it.currentSong.musicVideoCanvas != null
                    }
                }
            } finally {
                scope.cancel()
                service.dispose()
                imageLoader.shutdown()
                client.close()
                dispatcher.close()
                PlaybackNetworkStateStore.publish(originalNetwork)
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun hiddenArtworkCancelsPalettesAndPrefetchAndResumesOnlyTheCurrentQueue(): Unit =
        runBlocking {
            Settings.replaceSharedForTest(
                Settings(MapSettings()).apply {
                    enableAnimatedCovers = false
                    playerBackgroundStyle = PlayerBackgroundStyle.GRADIENT
                },
            )
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val client = HttpClient(MockEngine { error("Unexpected network request") })
            val service = AnimatedArtworkService(client)
            val visible = MutableStateFlow(false)
            val colorsRequested = Channel<String>(Channel.UNLIMITED)
            val thumbnailsRequested = Channel<String>(Channel.UNLIMITED)
            val thumbnailsCancelled = Channel<String>(Channel.UNLIMITED)
            val colorsCancelled = CompletableDeferred<Unit>()
            val imageLoader =
                ImageLoader
                    .Builder(PlatformContext.INSTANCE)
                    .components {
                        add(
                            Interceptor { chain ->
                                val url = chain.request.data.toString()
                                thumbnailsRequested.send(url)
                                try {
                                    awaitCancellation()
                                } finally {
                                    thumbnailsCancelled.trySend(url)
                                }
                            },
                        )
                    }.build()
            val songs =
                (0..8).map { index ->
                    SongItem(
                        id = "song-$index",
                        title = "Song $index",
                        thumbnail = "https://i.ytimg.com/vi/song-$index/hqdefault.jpg",
                        artists = emptyList(),
                        album = AlbumTiny("album", "Album"),
                        musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
                    )
                }
            val platform =
                object : TestPlatform() {
                    override val artworkVisible = visible

                    override suspend fun extractArtworkColors(
                        songId: String,
                        thumbnailUrl: String,
                    ): PlayerArtworkColors {
                        colorsRequested.send(thumbnailUrl)
                        if (songId == songs[1].id) {
                            try {
                                awaitCancellation()
                            } finally {
                                colorsCancelled.complete(Unit)
                            }
                        }
                        return PlayerArtworkColors(Color.Blue, listOf(Color.Blue, Color.Black))
                    }
                }
            try {
                withTimeout(10_000) {
                    val controller = TestController(songs[0])
                    controller.state.value = PlaybackUiState(currentSong = songs[0], queue = songs, currentQueueIndex = 0)
                    val vm =
                        withContext(dispatcher) {
                            PlayerViewModel(
                                PlaybackControllerPlayerSession(controller, scope),
                                imageLoader,
                                PlatformContext.INSTANCE,
                                platform,
                                LyricsRepository(TestLyricsFetcher, LyricsTranslationClient(client)),
                                service,
                                MusicVideoResolver(),
                                scope,
                            )
                        }
                    vm.uiState.first { it.currentSong?.id == songs[0].id }
                    controller.state.value = PlaybackUiState(currentSong = songs[1], queue = songs, currentQueueIndex = 1)
                    vm.uiState.first { it.currentSong?.id == songs[1].id && it.currentQueueIndex == 1 }
                    assertTrue(colorsRequested.tryReceive().isFailure)
                    assertTrue(thumbnailsRequested.tryReceive().isFailure)

                    visible.value = true
                    assertEquals(songs[1].thumbnail, colorsRequested.receive())
                    val firstPrefetch = List(5) { thumbnailsRequested.receive() }.toSet()
                    assertEquals(songs.subList(2, 7).map { it.thumbnail }.toSet(), firstPrefetch)
                    visible.value = false
                    colorsCancelled.await()
                    assertEquals(firstPrefetch, List(5) { thumbnailsCancelled.receive() }.toSet())

                    controller.state.value = PlaybackUiState(currentSong = songs[2], queue = songs, currentQueueIndex = 2)
                    vm.uiState.first { it.currentSong?.id == songs[2].id }
                    val edited = songs[3].copy(thumbnail = "https://i.ytimg.com/vi/edited/hqdefault.jpg")
                    controller.state.value = PlaybackUiState(currentSong = edited, queue = songs, currentQueueIndex = 3)
                    vm.uiState.first { it.currentSong?.thumbnail == edited.thumbnail && it.currentQueueIndex == 3 }
                    assertTrue(colorsRequested.tryReceive().isFailure)
                    assertTrue(thumbnailsRequested.tryReceive().isFailure)

                    visible.value = true
                    assertEquals(edited.thumbnail, colorsRequested.receive())
                    assertEquals(songs.subList(4, 9).map { it.thumbnail }.toSet(), List(5) { thumbnailsRequested.receive() }.toSet())
                    vm.uiState.first { it.dominantColor == Color.Blue }
                    assertTrue(colorsRequested.tryReceive().isFailure)
                }
            } finally {
                scope.cancel()
                service.dispose()
                imageLoader.shutdown()
                client.close()
                dispatcher.close()
                Settings.replaceSharedForTest(null)
            }
        }

    private class TestController(
        song: SongItem,
    ) : PlaybackController {
        override val state = MutableStateFlow(PlaybackUiState(currentSong = song, queue = listOf(song)))

        override fun play(
            song: SongItem,
            queue: List<SongItem>,
            songsOnly: Boolean,
        ) = Unit

        override fun togglePlayPause() = Unit

        override fun seekTo(positionMs: Long) = Unit

        override fun skipToNext() = Unit

        override fun skipToPrevious() = Unit

        override fun setPlaybackSpeed(speed: Float) = Unit

        override fun startRadio(song: SongItem) = Unit

        override fun playNext(songs: List<SongItem>) = Unit

        override fun addToQueue(songs: List<SongItem>) = Unit
    }

    private open class TestPlatform : PlayerPlatformServices {
        override suspend fun extractArtworkColors(
            songId: String,
            thumbnailUrl: String,
        ): PlayerArtworkColors? = null

        override fun shareText(text: String) = Unit

        override suspend fun spotifyCanvas(
            title: String,
            artist: String,
            album: String?,
            durationMs: Long?,
            primaryArtist: String?,
        ): String? = null

        override fun musicVideoCanvasHints(song: SongItem): ContentHints = ContentHints()
    }

    private object TestLyricsFetcher : LyricsFetcher {
        override suspend fun getLyrics(
            title: String,
            artist: String,
            duration: Long?,
            album: String?,
            videoId: String?,
            provider: LyricsProvider,
            isVideoContext: Boolean,
        ): LyricsWithProvider = error("Unexpected lyrics request")
    }
}
