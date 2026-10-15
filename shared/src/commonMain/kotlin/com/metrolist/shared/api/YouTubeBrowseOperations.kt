package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.browseId
import com.metrolist.shared.api.YouTubeResponseParser.browseParams
import com.metrolist.shared.api.YouTubeResponseParser.continuationToken
import com.metrolist.shared.api.YouTubeResponseParser.pageTitle
import com.metrolist.shared.api.YouTubeResponseParser.parseItem
import com.metrolist.shared.api.YouTubeResponseParser.processShelfToSections
import com.metrolist.shared.api.YouTubeResponseParser.runText
import com.metrolist.shared.api.YouTubeResponseParser.sectionListRenderer
import com.metrolist.shared.api.YouTubeResponseParser.shelfNavigationEndpoint
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal class YouTubeBrowseOperations(
    private val innerTube: InnerTube,
) {
    private companion object {
        const val TAG = "YouTubeRepository"
    }

    suspend fun getHomePageData(
        params: String? = null,
        browseId: String = "FEmusic_home",
        setLogin: Boolean = innerTube.useLoginForBrowse,
    ): HomePageData {
        val session = innerTube.sessionSnapshot()
        val revision = SongLikeState.voteObservationRevision()
        val httpResponse =
            innerTube.browse(
                YouTubeClient.WEB_REMIX,
                browseId = browseId,
                params = params,
                setLogin = setLogin,
            )
        check(httpResponse.status.isSuccess()) { "Home browse failed with HTTP ${httpResponse.status.value}" }
        val response = httpResponse.browseResponseWithVotes(innerTube, session, revision, setLogin || session.useLoginForBrowse)
        val sectionList = response.sectionListRenderer()

        val chips = mutableListOf<Chip>()
        sectionList
            ?.get("header")
            ?.jsonObject
            ?.get("chipCloudRenderer")
            ?.jsonObject
            ?.get("chips")
            ?.jsonArray
            ?.forEach { chipElement ->
                val chipRenderer = chipElement.jsonObject["chipCloudChipRenderer"]?.jsonObject
                val text =
                    chipRenderer
                        ?.get(
                            "text",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                val endpoint =
                    chipRenderer
                        ?.get("navigationEndpoint")
                        ?.jsonObject
                        ?.get("browseEndpoint")
                        ?.jsonObject
                val p =
                    endpoint
                        ?.get("params")
                        ?.jsonPrimitive
                        ?.contentOrNull
                val chipBrowseId = endpoint?.get("browseId")?.jsonPrimitive?.contentOrNull
                if (text != null) {
                    chips.add(Chip(text, p, chipBrowseId))
                }
            }

        val sections = mutableListOf<HomeSection>()
        sectionList?.get("contents")?.jsonArray?.forEach { sectionElement ->
            val shelfObj = sectionElement.jsonObject
            processShelfToSections(shelfObj, sections, isPersonal = browseId == "FEmusic_home")
        }

        val continuationToken = sectionList?.continuationToken()

        val categoryChips =
            sections
                .filter { it.isCategoryComponent }
                .flatMap { it.items }
                .filterIsInstance<BrowseItem>()
                .mapNotNull { item ->
                    if (item.params == null && item.id.isBlank()) null else Chip(item.title, item.params, item.id)
                }
        return HomePageData(
            chips = (chips + categoryChips).distinctBy { it.title to it.params },
            sections = BlockedContent.filterSections(sections.filterNot { it.isCategoryComponent }),
            continuation = continuationToken,
        )
    }

    suspend fun getBrowsePageData(
        browseId: String,
        params: String? = null,
        title: String? = null,
    ): BrowsePageData =
        try {
            val session = innerTube.sessionSnapshot()
            val revision = SongLikeState.voteObservationRevision()
            val setLogin =
                browseId.startsWith("FEmusic_library") || browseId.startsWith("FEmusic_moods_and_genres") || browseId == "VLSE" ||
                    browseId == "VLRDPN"
            val httpResponse =
                innerTube.browse(
                    YouTubeClient.WEB_REMIX,
                    browseId = browseId,
                    params = params,
                    setLogin = setLogin,
                )
            check(httpResponse.status.isSuccess()) { "Browse failed with HTTP ${httpResponse.status.value}" }
            val response = httpResponse.browseResponseWithVotes(innerTube, session, revision, setLogin || session.useLoginForBrowse)

            val sections = mutableListOf<HomeSection>()
            val contents = response.contents
            val primarySectionList =
                contents
                    ?.singleColumnBrowseResultsRenderer
                    ?.let { it["tabs"]?.jsonArray?.getOrNull(0)?.jsonObject }
                    ?.get("tabRenderer")
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?: contents
                        ?.twoColumnBrowseResultsRenderer
                        ?.let { it["tabs"]?.jsonArray?.getOrNull(0)?.jsonObject }
                        ?.get("tabRenderer")
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonObject
                        ?.get("sectionListRenderer")
                        ?.jsonObject
                    ?: contents?.sectionListRenderer
            val secondarySectionList =
                contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.get("secondaryContents")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
            listOfNotNull(primarySectionList, secondarySectionList)
                .distinct()
                .forEach { sectionList ->
                    sectionList["contents"]?.jsonArray?.forEach {
                        processBrowseSection(
                            it.jsonObject,
                            sections,
                            isPersonal = true,
                            setLogin = setLogin,
                        )
                    }
                }

            BrowsePageData(
                title = title ?: response.pageTitle(),
                sections = BlockedContent.filterSections(sections),
                continuation = primarySectionList?.continuationToken() ?: secondarySectionList?.continuationToken(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "getBrowsePageData failed type=${e::class.simpleName ?: "unknown"}")
            throw e
        }

    /**
     * Processes one top-level browse section. List-style shelves (playlist/song lists) follow their own
     * continuation so mixes whose first page holds no tracks still get populated.
     */
    private suspend fun processBrowseSection(
        sectionElement: JsonObject,
        sections: MutableList<HomeSection>,
        isPersonal: Boolean = false,
        setLogin: Boolean = false,
    ) {
        val itemSection = sectionElement["itemSectionRenderer"]?.jsonObject
        if (itemSection != null) {
            itemSection["contents"]?.jsonArray?.forEach {
                processBrowseSection(it.jsonObject, sections, isPersonal, setLogin)
            }
            return
        }

        val isListStyle = sectionElement.containsKey("musicShelfRenderer") || sectionElement.containsKey("musicPlaylistShelfRenderer")
        if (!isListStyle) {
            processShelfToSections(sectionElement, sections, isPersonal)
            return
        }

        val shelf =
            sectionElement["musicShelfRenderer"]?.jsonObject
                ?: sectionElement["musicPlaylistShelfRenderer"]?.jsonObject
                ?: return

        val title = shelf["title"]?.jsonObject.runText()
        val subtitle =
            shelf["header"]
                ?.jsonObject
                ?.get("musicCarouselShelfBasicHeaderRenderer")
                ?.jsonObject
                ?.get("strapline")
                ?.jsonObject
                .runText()
        val endpoint = shelf.shelfNavigationEndpoint()
        val browseId = endpoint.browseId()
        val sectionParams = endpoint.browseParams()

        val items = mutableListOf<YTItem>()
        (shelf["contents"]?.jsonArray ?: shelf["items"]?.jsonArray)?.forEach { element ->
            val itemObj = element.jsonObject
            parseItem(
                itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                    ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                    ?: itemObj["musicNavigationButtonRenderer"]?.jsonObject
                    ?: itemObj,
            )?.let(items::add)
        }
        items +=
            BrowseContinuationPager(
                pageSource =
                    BrowseContinuationPageSource { token, setLogin -> browseContinuation(token, setLogin) },
                itemParser = ::parseItem,
            ).collect(shelf.continuationToken(), maxPages = 50, setLogin = setLogin)

        if (items.isNotEmpty()) {
            sections.add(
                HomeSection(
                    title.orEmpty(),
                    items,
                    subtitle,
                    browseId,
                    sectionParams,
                    isListStyle = true,
                    hasTitle = title != null,
                    isPersonal = isPersonal,
                ),
            )
        }
    }

    private suspend fun browseContinuation(
        token: String,
        setLogin: Boolean,
    ): BrowseResponse {
        val session = innerTube.sessionSnapshot()
        val revision = SongLikeState.voteObservationRevision()
        val response = innerTube.browse(YouTubeClient.WEB_REMIX, continuation = token, setLogin = setLogin)
        check(response.status.isSuccess()) { "Browse continuation failed with HTTP ${response.status.value}" }
        return response.browseResponseWithVotes(innerTube, session, revision, setLogin || session.useLoginForBrowse)
    }

    /**
     * Follows a list shelf's pagination so playlists served with empty first pages (tracks behind a
     * continuation) are fully populated.
     */
    suspend fun getHomeSectionsContinuation(
        token: String,
        isPersonal: Boolean = false,
    ): Pair<List<HomeSection>, String?> {
        val setLogin = isPersonal || innerTube.useLoginForBrowse
        val response = browseContinuation(token, setLogin)
        val sections = mutableListOf<HomeSection>()
        val cont = response.continuationContents?.sectionListContinuation
        cont?.get("contents")?.jsonArray?.forEach {
            processShelfToSections(it.jsonObject, sections, isPersonal)
        }
        val next =
            cont
                ?.get("continuations")
                ?.jsonArray
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("nextContinuationData")
                ?.jsonObject
                ?.get("continuation")
                ?.jsonPrimitive
                ?.contentOrNull

        return sections
            .map { section ->
                if (section.continuation != null) {
                    val extraItems =
                        try {
                            BrowseContinuationPager(
                                pageSource =
                                    BrowseContinuationPageSource { token, setLogin -> browseContinuation(token, setLogin) },
                                itemParser = ::parseItem,
                            ).collect(section.continuation, maxPages = 4, setLogin = setLogin)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            emptyList()
                        }
                    if (extraItems.isNotEmpty()) {
                        section.copy(items = section.items + extraItems, continuation = null)
                    } else {
                        section.copy(continuation = null)
                    }
                } else {
                    section
                }
            }.let { filledSections ->
                BlockedContent.filterSections(filledSections) to next
            }
    }
}
