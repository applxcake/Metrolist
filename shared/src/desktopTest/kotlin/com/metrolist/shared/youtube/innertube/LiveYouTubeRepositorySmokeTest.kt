package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

class LiveYouTubeRepositorySmokeTest {
    @Test
    fun signedInReadOnlyRepositoryEndpointsParseResponses() =
        kotlinx.coroutines.runBlocking {
            if (!LiveInnerTubeSuite.liveClientTestsEnabled()) return@runBlocking

            withLiveInnerTubeClient { _, innerTube ->
                val repository = YouTubeRepository(innerTube)
                val failures = mutableListOf<String>()
                val timings = mutableListOf<String>()
                var song: SongItem? = null
                var artist: ArtistItem? = null
                var album: AlbumItem? = null
                var userPlaylistId: String? = null
                var userPlaylistSongId: String? = null

                suspend fun check(
                    name: String,
                    block: suspend () -> Boolean,
                ) {
                    LiveInnerTubeSuite.log("REPOSITORY START $name")
                    val start = Clock.System.now().toEpochMilliseconds()
                    val result = runCatching { withTimeout(45_000L.milliseconds) { block() } }
                    val elapsed = Clock.System.now().toEpochMilliseconds() - start
                    timings += "$name=${elapsed}ms"
                    when {
                        result.isFailure -> {
                            failures +=
                                "$name: ${result.exceptionOrNull()?.message ?: result.exceptionOrNull()?.let { it::class.simpleName }}"
                        }

                        !result.getOrDefault(false) -> {
                            failures += "$name: returned no parseable data"
                        }
                    }
                    LiveInnerTubeSuite.log(
                        "REPOSITORY DONE $name elapsed=${elapsed}ms result=${if (result.isSuccess &&
                            result.getOrDefault(
                                false,
                            )
                        ) {
                            "usable"
                        } else {
                            "failed"
                        }}",
                    )
                }

                check("accountInfo") { !repository.getAccountInfo()?.name.isNullOrBlank() }
                check("homePage") { repository.getHomePageData().sections.any { it.items.isNotEmpty() } }
                check("browseMoodsAndGenres") { repository.getBrowsePageData("FEmusic_moods_and_genres").sections.isNotEmpty() }
                check("browseMoodMix") {
                    val moods = repository.getBrowsePageData("FEmusic_moods_and_genres")
                    val mix =
                        moods.sections
                            .flatMap { it.items }
                            .filterIsInstance<BrowseItem>()
                            .firstOrNull()
                            ?: return@check false
                    repository.getBrowsePageData(mix.id, mix.params).sections.any { it.items.isNotEmpty() }
                }
                check("searchSummary") { repository.getSearchSummary(LiveInnerTubeSuite.SEARCH_QUERY).summaries.isNotEmpty() }
                check("searchSuggestions") { repository.getSearchSuggestions("never gonna")?.queries?.isNotEmpty() == true }
                check("filteredSongSearch") {
                    song =
                        repository
                            .searchFiltered(LiveInnerTubeSuite.SEARCH_QUERY, SearchFilter.SONG)
                            .items
                            .filterIsInstance<SongItem>()
                            .firstOrNull()
                    song != null
                }
                check("filteredArtistSearch") {
                    artist =
                        repository
                            .searchFiltered("Rick Astley", SearchFilter.ARTIST)
                            .items
                            .filterIsInstance<ArtistItem>()
                            .firstOrNull()
                    artist != null
                }
                check("filteredAlbumSearch") {
                    album =
                        repository
                            .searchFiltered("Whenever You Need Somebody", SearchFilter.ALBUM)
                            .items
                            .filterIsInstance<AlbumItem>()
                            .firstOrNull()
                    album != null
                }
                check("artistPage") { artist?.id?.let { repository.getArtist(it).sections.isNotEmpty() } == true }
                check("userPlaylists") {
                    for (playlist in repository.getUserPlaylists()) {
                        val firstSongId =
                            repository
                                .getPlaylist(playlist.id)
                                .values
                                .flatten()
                                .filterIsInstance<SongItem>()
                                .firstOrNull()
                                ?.id
                                ?: continue
                        userPlaylistId = playlist.id
                        userPlaylistSongId = firstSongId
                        break
                    }
                    true
                }
                val playlistId = userPlaylistId
                val playlistSongId = userPlaylistSongId
                if (playlistId != null && playlistSongId != null) {
                    check("playlistMembership") {
                        repository.playlistContainsSong(
                            playlistId = playlistId,
                            videoId = playlistSongId,
                        )
                    }
                }
                check("albumPage") { album?.id?.let { repository.getAlbum(it)?.songs?.isNotEmpty() } == true }
                check(
                    "songPlayerInfo",
                ) { !repository.getSongPlayerInformation(song?.id ?: LiveInnerTubeSuite.NORMAL_VIDEO_ID)?.title.isNullOrBlank() }
                check(
                    "songWatchInfo",
                ) { !repository.getSongWatchInformation(song?.id ?: LiveInnerTubeSuite.NORMAL_VIDEO_ID)?.artist.isNullOrBlank() }
                check(
                    "playbackTrackingUrl",
                ) { !repository.getPlaybackTrackingUrl(song?.id ?: LiveInnerTubeSuite.NORMAL_VIDEO_ID).isNullOrBlank() }
                check("startRadio") { repository.startRadio(song?.id ?: LiveInnerTubeSuite.NORMAL_VIDEO_ID).isNotEmpty() }

                println("Live YouTubeRepository timings: ${timings.joinToString(", ")}")
                assertTrue(
                    failures.isEmpty(),
                    "Signed-in read-only YouTubeRepository smoke checks failed.\n${failures.joinToString("\n")}",
                )
            }
        }
}
