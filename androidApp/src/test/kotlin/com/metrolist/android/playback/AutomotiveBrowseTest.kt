package com.metrolist.android.playback

import android.content.ContextWrapper
import android.content.res.Resources
import androidx.media3.common.MediaItem
import androidx.room.Room
import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongAlbumMap
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.AutomotivePinnedPlaylist
import com.metrolist.shared.settings.AutomotivePlaylistSource
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.setAutomotivePinnedPlaylists
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AutomotiveBrowseTest {
    private lateinit var database: MusicDatabase
    private lateinit var client: HttpClient
    private lateinit var repository: YouTubeRepository
    private lateinit var audio: File
    private val context by lazy {
        object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            @Suppress("DEPRECATION")
            private val labels =
                object : Resources(baseContext.assets, baseContext.resources.displayMetrics, baseContext.resources.configuration) {
                    override fun getString(id: Int): String = id.toString()
                }

            override fun getResources(): Resources = labels
        }
    }

    @Before
    fun setUp() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Settings.shared.hidePodcasts = false
            database = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java).build()
            client =
                HttpClient(MockEngine { respond(browseResponse, headers = headersOf(HttpHeaders.ContentType, "application/json")) }) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            repository = YouTubeRepository(InnerTube(client))
            val date = LocalDateTime(2026, 1, 1, 0, 0)
            val dao = database.dao()
            dao.insert(SongEntity("song", "Song", albumId = "album", inLibrary = date, liked = true, likedDate = date, isUploaded = true))
            dao.insert(SongEntity("episode", "Episode", isEpisode = true, inLibrary = date))
            dao.upsert(AlbumEntity("album", title = "Album", songCount = 1, duration = 100))
            dao.upsert(ArtistEntity("artist", "Artist"))
            dao.upsert(SongAlbumMap("song", "album", 0))
            dao.upsert(SongArtistMap("song", "artist", 0))
            dao.insert(Event(songId = "song", timestamp = date, playTime = 1000))
            dao.insert(PlaylistEntity("local", "main", isLocal = true))
            dao.insert(PlaylistSongMap(playlistId = "local", songId = "song"))
            dao.insert(PlaylistEntity("stored", "Remote", browseId = "VLPLremote", remoteSongCount = 1))
            Settings.shared.setAutomotivePinnedPlaylists(
                listOf(AutomotivePinnedPlaylist(AutomotivePlaylistSource.LOCAL, "stored", "Remote")),
            )
            audio = File.createTempFile("automotive", ".audio").apply { writeText("audio") }
            for (kind in listOf(KIND_CACHE, KIND_DOWNLOAD)) {
                dao.upsert(
                    CachedAudioEntity(
                        songId = kind,
                        title = kind,
                        artist = "Artist",
                        filePath = audio.path,
                        fileSize = audio.length(),
                        cachedAt = 0,
                        lastAccessedAt = 0,
                        cacheLocation = "INTERNAL",
                        kind = kind,
                    ),
                )
            }
        }

    @After
    fun tearDown() {
        database.close()
        client.close()
        audio.delete()
        Settings.replaceSharedForTest(null)
    }

    private fun library() = AutomotiveMediaLibrary(context, database, repository)

    @Test
    fun restoredCollectionsResolveBeforeTheirParentIsBrowsed() =
        runBlocking {
            for (id in listOf(
                AutomotiveMediaIds.localPlaylist("local"),
                AutomotiveMediaIds.youtubePlaylist("VLPLremote"),
                AutomotiveMediaIds.album("album"),
                AutomotiveMediaIds.artist("artist"),
                AutomotiveMediaIds.PINNED_PLAYLISTS,
            )) {
                val restored = library().item(id)
                assertNotNull(id, restored)
                assertEquals(id, restored!!.mediaId)
                assertEquals(id, true, restored.mediaMetadata.isBrowsable)
            }
        }

    @Test
    fun everyAdvertisedFolderReturnsChildrenWhenItsSourceHasData() =
        runBlocking {
            val library = library()
            for (folder in library.rootChildren(browsableOnly = true)) {
                val children = library.children(folder.mediaId, 0, Int.MAX_VALUE)
                assertFalse(folder.mediaId, children.isEmpty())
                for (child in children.filter { it.mediaMetadata.isBrowsable == true }) {
                    assertFalse(child.mediaId, library.children(child.mediaId, 0, Int.MAX_VALUE).isEmpty())
                }
            }
        }

    @Test
    fun savedRemotePinsAndOldLocalIdsFetchRemoteSongsWithoutRoomMembership() =
        runBlocking {
            assertTrue(
                database
                    .dao()
                    .playlistSongs("stored")
                    .first()
                    .isEmpty(),
            )
            val library = library()
            val pin = MediaItem.Builder().setMediaId(AutomotiveMediaIds.pinnedLocalPlaylist("stored")).build()
            assertEquals(listOf("remote-song"), library.resolvePinnedPlaylist(pin)!!.songs.map { it.id })
            assertEquals(
                listOf("remote-song"),
                library.children(AutomotiveMediaIds.localPlaylist("stored"), 0, 100).map { AutomotiveMediaIds.songId(it.mediaId) },
            )
            assertEquals(
                listOf("song"),
                library.children(AutomotiveMediaIds.localPlaylist("local"), 0, 100).map { AutomotiveMediaIds.songId(it.mediaId) },
            )
        }

    private val browseResponse =
        """
        {
          "contents":{"sectionListRenderer":{"contents":[
            {"musicShelfRenderer":{"title":{"runs":[{"text":"Tracks"}]},"contents":[
              {"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Remote song"}]}}}],"playlistItemData":{"videoId":"remote-song"}}},
              {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Remote"}]},"navigationEndpoint":{"browseEndpoint":{"browseId":"VLPLremote","browseEndpointContextSupportedConfigs":{"browseEndpointContextMusicConfig":{"pageType":"MUSIC_PAGE_TYPE_PLAYLIST"}}}}}}
            ]}}
          ]}}
        }
        """.trimIndent()
}
