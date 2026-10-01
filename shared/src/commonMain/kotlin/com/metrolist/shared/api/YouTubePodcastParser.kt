package com.metrolist.shared.api

import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.browseId
import com.metrolist.shared.api.YouTubeResponseParser.pageTitle
import com.metrolist.shared.api.YouTubeResponseParser.parseBrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.runText
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object YouTubePodcastParser {
    suspend fun loadContinuations(
        initial: PodcastPage,
        savedEpisodes: List<EpisodeItem>,
        load: suspend (String) -> BrowseResponse,
    ): PodcastPage {
        val savedById = savedEpisodes.associateBy { it.id }
        val author = initial.podcast.author?.let { ArtistTiny(initial.podcast.channelId, it, initial.podcast.thumbnail) }
        val seen = mutableSetOf<String>()
        var page = initial
        while (true) {
            val token = page.continuation?.takeIf(seen::add) ?: break
            // A failed later page keeps the episodes already loaded instead of failing the whole podcast.
            val parsed =
                try {
                    parseBrowseResponse(load(token))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    break
                }
            val episodes =
                parsed.sections.values
                    .flatten()
                    .mapNotNull { item ->
                        when (item) {
                            is EpisodeItem -> item.copy(author = item.author ?: author, podcastId = page.podcast.id)
                            is SongItem -> item.toEpisodeItem(author = author, podcastId = page.podcast.id)
                            else -> null
                        }
                    }.map { episode ->
                        savedById[episode.id]?.let { episode.copy(saved = true, playlistSetVideoId = it.playlistSetVideoId) }
                            ?: episode
                    }
            val allEpisodes = (page.episodes + episodes).distinctBy { it.id }
            page =
                page.copy(
                    podcast = page.podcast.copy(episodeCount = allEpisodes.size.toString()),
                    episodes = allEpisodes,
                    continuation = parsed.continuation?.takeUnless { it in seen },
                )
        }
        return page
    }

    fun parsePodcast(
        response: BrowseResponse,
        podcastId: String,
        savedEpisodes: List<EpisodeItem>,
    ): PodcastPage {
        val parsed = parseBrowseResponse(response)
        val header = response.header
        val responsiveHeader =
            response.contents
                ?.twoColumnBrowseResultsRenderer
                ?.get("tabs")
                ?.jsonArray
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("tabRenderer")
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("sectionListRenderer")
                ?.jsonObject
                ?.get("contents")
                ?.jsonArray
                ?.firstNotNullOfOrNull { section ->
                    section.jsonObject["musicResponsiveHeaderRenderer"]?.jsonObject
                }
        val headerCandidates =
            listOfNotNull(
                responsiveHeader,
                header?.musicResponsiveHeaderRenderer,
                header?.musicDetailHeaderRenderer,
                header?.musicVisualHeaderRenderer,
                header?.musicImmersiveHeaderRenderer,
                header?.musicHeaderRenderer,
            )
        val headerObj = headerCandidates.firstOrNull()

        val title =
            headerObj?.get("title")?.jsonObject.runText()
                ?: response.pageTitle()
                ?: parsed.sections.values
                    .flatten()
                    .filterIsInstance<PodcastItem>()
                    .firstOrNull()
                    ?.title
                ?: "Podcast"
        val thumbnail =
            headerCandidates
                .firstNotNullOfOrNull { candidate ->
                    listOf("thumbnail", "straplineThumbnail").firstNotNullOfOrNull { field ->
                        candidate[field]
                            ?.jsonObject
                            ?.let { thumb ->
                                thumb["musicThumbnailRenderer"]?.jsonObject
                                    ?: thumb["croppedSquareThumbnailRenderer"]?.jsonObject
                            }?.get("thumbnail")
                            ?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    }
                }?.replace(Regex("=w\\d+-h\\d+.*$"), "=w1000-h1000")
        val authorRun =
            headerCandidates.firstNotNullOfOrNull { candidate ->
                candidate["straplineTextOne"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
            }
        val podcastAuthor =
            authorRun
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?.let { name ->
                    ArtistTiny(
                        authorRun["navigationEndpoint"]?.jsonObject.browseId(),
                        name,
                        thumbnail = thumbnail,
                    )
                }
        val author = podcastAuthor?.name
        val description =
            headerObj?.get("description")?.jsonObject.runText()
                ?: headerObj
                    ?.get("description")
                    ?.jsonObject
                    ?.get("musicDescriptionShelfRenderer")
                    ?.jsonObject
                    ?.get("description")
                    ?.jsonObject
                    .runText()
        val saved =
            headerObj
                ?.get("buttons")
                ?.jsonArray
                ?.firstNotNullOfOrNull { button ->
                    button.jsonObject["toggleButtonRenderer"]
                        ?.jsonObject
                        ?.get("isToggled")
                        ?.jsonPrimitive
                        ?.booleanOrNull
                }
                ?: (
                    headerObj
                        ?.get("menu")
                        ?.jsonObject
                        ?.get("menuRenderer")
                        ?.jsonObject
                        ?.toString()
                        ?.contains("MUSIC_LIBRARY_STATUS_IN_LIBRARY") == true
                )

        val savedEpisodesById = savedEpisodes.associateBy { it.id }
        val episodes =
            parsed.sections.values
                .flatten()
                .mapNotNull { item ->
                    when (item) {
                        is EpisodeItem -> item.copy(author = item.author ?: podcastAuthor, podcastId = podcastId)
                        is SongItem -> item.toEpisodeItem(author = podcastAuthor, podcastId = podcastId)
                        else -> null
                    }
                }.distinctBy { it.id }
                .map { episode ->
                    savedEpisodesById[episode.id]?.let { savedEpisode ->
                        episode.copy(saved = true, playlistSetVideoId = savedEpisode.playlistSetVideoId)
                    } ?: episode
                }

        return PodcastPage(
            podcast =
                PodcastItem(
                    podcastId,
                    title,
                    thumbnail,
                    author = author,
                    channelId = podcastAuthor?.id?.takeIf { it.startsWith("UC") },
                    episodeCount = episodes.size.takeIf { it > 0 }?.toString(),
                ),
            episodes = episodes,
            description = description,
            saved = saved,
            continuation = parsed.continuation,
        )
    }
}

internal fun SongItem.toEpisodeItem(
    author: ArtistTiny? = null,
    podcastId: String? = null,
): EpisodeItem =
    EpisodeItem(
        id = id,
        title = title,
        thumbnail = thumbnail,
        author = artists.firstOrNull() ?: author,
        duration = duration,
        podcastId = podcastId,
        playlistSetVideoId = playlistSetVideoId,
    )
