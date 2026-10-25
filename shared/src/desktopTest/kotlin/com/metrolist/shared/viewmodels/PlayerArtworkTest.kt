package com.metrolist.shared.viewmodels

import coil3.ImageLoader
import coil3.PlatformContext
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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
                            TestPlatform,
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
