package com.metrolist.shared.viewmodels

import coil3.ImageLoader
import coil3.PlatformContext
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackControllerPlayerSession
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerLyricsRetryTest {
    @Test
    fun failedRequestCanRetryAndSuccessfulRequestStaysDeduplicated() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Settings.shared.enableAnimatedCovers = false
            Settings.shared.lyricsRomanizationEnabled = false
            Settings.shared.lyricsAiTranslationEnabled = false
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val client = HttpClient(MockEngine { error("Unexpected network request") })
            val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE).build()
            val calls = AtomicInteger()
            val available = AtomicBoolean(false)
            val fetched = CompletableDeferred<Unit>()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider {
                        calls.incrementAndGet()
                        fetched.complete(Unit)
                        check(available.get()) { "Offline" }
                        return LyricsWithProvider("[00:01.00]Recovered lyrics", provider.name)
                    }
                }
            try {
                val song = SongItem("song", "Song", null, emptyList(), AlbumTiny("album", "Album"), customTitle = "Edited song")
                val controller = TestController(song)
                val vm =
                    withContext(dispatcher) {
                        PlayerViewModel(
                            PlaybackControllerPlayerSession(controller, scope),
                            imageLoader,
                            PlatformContext.INSTANCE,
                            TestPlatform,
                            LyricsRepository(fetcher, LyricsTranslationClient(client)),
                            AnimatedArtworkService(client),
                            MusicVideoResolver(),
                            scope,
                        )
                    }
                withTimeout(5_000L) { vm.uiState.first { it.currentSong?.id == song.id && it.queueItems.isNotEmpty() } }
                assertEquals(
                    "Edited song",
                    vm.uiState.value.queueItems
                        .single()
                        .title,
                )
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                fetched.await()
                withTimeout(5_000L) { vm.uiState.first { !it.isLyricsLoading } }
                available.set(true)
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                withTimeout(5_000L) { vm.uiState.first { !it.isLyricsLoading && it.lyrics.isNotEmpty() } }
                val successfulCalls = calls.get()
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                assertEquals(successfulCalls, calls.get())
                assertEquals(
                    "Recovered lyrics",
                    vm.uiState.value.lyrics
                        .single()
                        .text,
                )
            } finally {
                scope.cancel()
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

    private object TestPlatform : PlayerPlatformServices {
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
}
