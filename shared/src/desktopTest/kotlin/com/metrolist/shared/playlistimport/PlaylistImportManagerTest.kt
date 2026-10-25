package com.metrolist.shared.playlistimport

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files
import com.russhwolf.settings.Settings as KmpSettings

class PlaylistImportManagerTest {
    @Test
    fun youtubeImportKeepsPlaylistEpisodesAndExcludesSuggestions() =
        runBlocking {
            val path = Files.createTempFile("metrolist-playlist-import", ".db")
            Files.deleteIfExists(path)
            val database = getDatabaseBuilder(path.toFile()).build()
            val body =
                """
                {"header":{"musicDetailHeaderRenderer":{"title":{"simpleText":"Source playlist"}}},
                "contents":{"sectionListRenderer":{"contents":[
                  {"musicPlaylistShelfRenderer":{"title":{"simpleText":"Tracks"},"contents":[
                    {"musicResponsiveListItemRenderer":{
                      "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}}],
                      "playlistItemData":{"videoId":"song"}
                    }},
                    {"musicMultiRowListItemRenderer":{
                      "onTap":{"watchEndpoint":{"videoId":"episode","watchEndpointMusicSupportedConfigs":{
                        "watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}
                      }}},
                      "title":{"runs":[{"text":"Episode"}]}
                    }}
                  ]}},
                  {"musicShelfRenderer":{"title":{"simpleText":"Suggestions"},"contents":[
                    {"musicResponsiveListItemRenderer":{
                      "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Suggestion"}]}}}],
                      "playlistItemData":{"videoId":"suggestion"}
                    }}
                  ]}}
                ]}}}
                """.trimIndent()
            val client =
                HttpClient(MockEngine { respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json")) }) {
                    install(ContentNegotiation) { json() }
                }
            Settings.replaceSharedForTest(Settings(MapSettings()))
            try {
                val manager = PlaylistImportManager(database, YouTubeRepository(InnerTube(client)))
                val (title, songs) = manager.loadYouTubePlaylist("PL1234567890").getOrThrow()

                assertEquals("Source playlist", title)
                assertEquals(listOf("song", "episode"), songs.map(SongItem::id))
                assertEquals("MUSIC_VIDEO_TYPE_PODCAST_EPISODE", songs.last().musicVideoType)
            } finally {
                Settings.replaceSharedForTest(null)
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun parsesQuotedCsvAndYouTubeLinks() {
        val tracks =
            PlaylistImportManager.parseCsv(
                """
                Track name,Artist name,URL
"Song, One",Artist,https://music.youtube.com/watch?v=abcdefghijk
Song Two,"Artist Two",
                """.trimIndent(),
            )

        assertEquals("Song, One", tracks[0].title)
        assertEquals("abcdefghijk", tracks[0].videoId)
        assertEquals("Artist Two", tracks[1].artist)
    }

    @Test
    fun providerReferencesWithMetadataRetainSearchFallback() {
        val spotify = PlaylistImportManager.CsvTrack("Song one", "Artist one", null, "spotify:track:abc")
        val apple =
            PlaylistImportManager.CsvTrack(
                "Song two",
                "Artist two",
                null,
                "https://music.apple.com/us/song/example/123",
            )
        val local = PlaylistImportManager.CsvTrack("Song three", "Artist three", null, "file:///music/song.mp3")
        val referenceOnly = PlaylistImportManager.CsvTrack("", "", null, "https://www.deezer.com/track/123")

        assertEquals("Song one Artist one", PlaylistImportManager.resolutionSearchQuery(spotify))
        assertEquals("Song two Artist two", PlaylistImportManager.resolutionSearchQuery(apple))
        assertEquals(null, PlaylistImportManager.resolutionSearchQuery(local))
        assertEquals(null, PlaylistImportManager.resolutionSearchQuery(referenceOnly))
    }

    @Test
    fun cancelledFavoritesImportPublishesCommittedLikesInOneSettingsBatch() =
        runBlocking {
            val path = Files.createTempFile("metrolist-favorites-cancel", ".db")
            Files.deleteIfExists(path)
            val database = getDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Signed-out favorites must not use the network") })
            val backing = CountingSettings()
            Settings.replaceSharedForTest(Settings(backing))
            SongLikeState.replaceLikesFromRemote(emptyList())
            backing.stringWrites = 0
            val songs =
                (1..3).map { index ->
                    SongItem("song-$index", "Song $index", null, listOf(ArtistTiny(null, "Artist")), null)
                }
            try {
                val manager = PlaylistImportManager(database, YouTubeRepository(InnerTube(client)))
                try {
                    manager.importVerbose("Favorites", songs, PlaylistImportManager.Destination.Favorites) { imported, _, _ ->
                        if (imported == 2) throw CancellationException()
                    }
                    throw AssertionError("Import should have been cancelled")
                } catch (_: CancellationException) {
                }

                assertEquals(listOf("song-1", "song-2"), SongLikeState.likedSongsFlow.value.map(SongItem::id))
                assertEquals(2, backing.stringWrites)
                assertEquals(
                    true,
                    database
                        .dao()
                        .getSongById("song-1")
                        ?.song
                        ?.liked,
                )
                assertEquals(
                    true,
                    database
                        .dao()
                        .getSongById("song-2")
                        ?.song
                        ?.liked,
                )
                assertEquals(null, database.dao().getSongById("song-3"))
            } finally {
                SongLikeState.replaceLikesFromRemote(emptyList())
                Settings.replaceSharedForTest(null)
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun signedOutFavoritesImportPersistsLocallyWithoutNetworkRequests() =
        runBlocking {
            val path = Files.createTempFile("metrolist-favorites-import", ".db")
            Files.deleteIfExists(path)
            val database = getDatabaseBuilder(path.toFile()).build()
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        error("Signed-out favorites must not use the network")
                    },
                )
            Settings.replaceSharedForTest(Settings(MapSettings()))
            try {
                val manager = PlaylistImportManager(database, YouTubeRepository(InnerTube(client)))
                val song = SongItem("abcdefghijk", "Song", null, listOf(ArtistTiny(null, "Artist")), null)

                val result = manager.import("Favorites", listOf(song), PlaylistImportManager.Destination.Favorites).getOrThrow()

                assertEquals(1, result.importedSongCount)
                assertEquals(
                    true,
                    database
                        .dao()
                        .getSongById(song.id)
                        ?.song
                        ?.liked,
                )
                assertEquals(0, requests)
            } finally {
                Settings.replaceSharedForTest(null)
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun skipsRemoteMembershipScanForNewPlaylist() {
        assertEquals(false, PlaylistImportManager.shouldLoadRemotePlaylistSongs("new-id", "new-id"))
        assertEquals(true, PlaylistImportManager.shouldLoadRemotePlaylistSongs("existing-id", null))
        assertEquals(false, PlaylistImportManager.shouldLoadRemotePlaylistSongs(null, null))
    }

    @Test
    fun retriesTrackResolutionTwice() {
        assertEquals(true, PlaylistImportManager.shouldRetryTrackResolution(0))
        assertEquals(true, PlaylistImportManager.shouldRetryTrackResolution(1))
        assertEquals(false, PlaylistImportManager.shouldRetryTrackResolution(2))
    }

    @Test
    fun retriesRemoteMutationOnlyAfterAConclusiveMembershipCheck() {
        assertEquals(true, PlaylistImportManager.shouldRetryRemoteAdd(0, verificationSucceeded = true))
        assertEquals(true, PlaylistImportManager.shouldRetryRemoteAdd(1, verificationSucceeded = true))
        assertEquals(false, PlaylistImportManager.shouldRetryRemoteAdd(2, verificationSucceeded = true))
        assertEquals(false, PlaylistImportManager.shouldRetryRemoteAdd(0, verificationSucceeded = false))
    }

    @Test
    fun parsesPlaylistUrlAndBrowseId() {
        assertEquals("PL1234567890", PlaylistImportManager.parsePlaylistId("https://youtube.com/playlist?list=PL1234567890"))
        assertEquals("PL1234567890", PlaylistImportManager.parsePlaylistId("VLPL1234567890"))
    }
}

private class CountingSettings(
    private val delegate: KmpSettings = MapSettings(),
) : KmpSettings by delegate {
    var stringWrites = 0

    override fun putString(
        key: String,
        value: String,
    ) {
        stringWrites++
        delegate.putString(key, value)
    }
}
