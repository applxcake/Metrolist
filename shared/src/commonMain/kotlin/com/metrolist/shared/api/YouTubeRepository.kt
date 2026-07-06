package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.AccountMenuResponse
import com.metrolist.shared.api.innertube.models.response.BrowseResponse
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.api.lyrics.BetterLyricsProvider
import com.metrolist.shared.api.lyrics.KuGouLyricsProvider
import com.metrolist.shared.api.lyrics.LrcLibLyricsProvider
import com.metrolist.shared.api.lyrics.LyricsPlusProvider
import com.metrolist.shared.api.lyrics.PaxsenixLyricsProvider
import com.metrolist.shared.api.lyrics.SimpMusicLyricsProvider
import com.metrolist.shared.api.lyrics.UnisonProvider
import com.metrolist.shared.api.lyrics.YouTubeLyricsProvider
import com.metrolist.shared.api.lyrics.YouTubeSubtitleLyricsProvider
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPageResult
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummary
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.booleanOrNull

// Fetch artist icon from iTunes
suspend fun fetchArtistIconFromITunes(
    artistName: String,
    httpClient: io.ktor.client.HttpClient,
): String? =
    try {
        val url = "https://itunes.apple.com/search?term=${artistName.replace(" ", "+")}&entity=musicArtist&limit=1"
        val response = httpClient.get(url)
        val json =
            kotlinx.serialization.json.Json
                .parseToJsonElement(response.body<String>())
        val results = json.jsonObject["results"]?.jsonArray
        val iconUrl =
            results
                ?.firstOrNull()
                ?.jsonObject
                ?.get("artworkUrl100")
                ?.jsonPrimitive
                ?.contentOrNull
        iconUrl
    } catch (_: Exception) {
        null
    }

data class LyricsWithProvider(
    val lyrics: String?,
    val provider: String,
)

data class YouTubeHistoryEntry(
    val song: SongItem,
    val playedText: String,
    val feedbackToken: String?,
)

data class SongPlayerInformation(
    val title: String? = null,
    val artist: String? = null,
    val thumbnail: String? = null,
    val durationSeconds: Long? = null,
    val viewCount: Long? = null,
)

data class SongWatchInformation(
    val artist: String? = null,
    val subscriberCount: String? = null,
    val likeCount: Long? = null,
    val viewCount: Long? = null,
    val description: String? = null,
)

data class SongVoteInformation(
    val likeCount: Long? = null,
    val dislikeCount: Long? = null,
    val viewCount: Long? = null,
)

data class UploadSongResult(
    val success: Boolean,
    val errorMessage: String? = null,
)

class YouTubeRepository(
    private val innerTube: InnerTube,
) {
    private enum class AiProviderType { OPENAI_COMPATIBLE, ANTHROPIC_COMPATIBLE, GEMINI_COMPATIBLE }

    companion object {
        private const val TAG = "YouTubeRepository"
        private const val UPLOAD_TRACKS_BROWSE_ID = "FEmusic_library_privately_owned_tracks"
        private const val MAX_UPLOAD_BYTES = 314_572_800
        private val SUPPORTED_UPLOAD_EXTENSIONS = setOf("mp3", "m4a", "wma", "flac", "ogg")
        private const val PLAYLIST_EDIT_THROTTLE_MS = 500L
    }

    private val betterLyricsProvider = BetterLyricsProvider(innerTube.httpClient)
    private val unisonLyricsProvider = UnisonProvider(innerTube.httpClient)
    private val cipherService = YouTubeCipherService(innerTube.httpClient)
    private val lyricsProvider = LrcLibLyricsProvider(innerTube.httpClient)
    private val lyricsPlusProvider = LyricsPlusProvider(innerTube.httpClient)
    private val simpMusicProvider = SimpMusicLyricsProvider(innerTube.httpClient)
    private val youtubeLyricsProvider = YouTubeLyricsProvider(innerTube)
    private val kuGouLyricsProvider = KuGouLyricsProvider(innerTube.httpClient)
    private val paxsenixLyricsProvider = PaxsenixLyricsProvider(innerTube.httpClient)
    private val youtubeSubtitleLyricsProvider = YouTubeSubtitleLyricsProvider(innerTube)
    private val playlistEditMutex = Mutex()
    private var lastPlaylistEditAtMs = 0L
    var lastAccountInfo: AccountInfo? = null

    private suspend fun runQueuedPlaylistEdit(block: suspend () -> Unit) {
        playlistEditMutex.withLock {
            val elapsed = kotlin.time.Clock.System.now().toEpochMilliseconds() - lastPlaylistEditAtMs
            if (elapsed in 0L until PLAYLIST_EDIT_THROTTLE_MS) {
                delay(PLAYLIST_EDIT_THROTTLE_MS - elapsed)
            }
            try {
                block()
            } finally {
                lastPlaylistEditAtMs = kotlin.time.Clock.System.now().toEpochMilliseconds()
            }
        }
    }

    private fun JsonObject?.runText(): String? {
        val obj = this ?: return null
        return obj["simpleText"]?.jsonPrimitive?.contentOrNull
            ?: obj["runs"]
                ?.jsonArray
                ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                ?.takeIf { it.isNotBlank() }
            ?: obj["text"]?.jsonPrimitive?.contentOrNull
    }

    private fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

    private fun JsonElement?.asArray(): JsonArray? = this as? JsonArray

    private fun JsonElement?.primitiveText(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.primitiveLong(): Long? = (this as? JsonPrimitive)?.longOrNull

    private fun JsonElement?.textContent(): String? =
        primitiveText()
            ?: asObject().runText()
            ?: asObject()?.get("content").primitiveText()

    private fun JsonObject.findFirstObject(key: String): JsonObject? {
        this[key].asObject()?.let { return it }
        values.forEach { value ->
            when (value) {
                is JsonObject -> value.findFirstObject(key)?.let { return it }
                is JsonArray -> {
                    value.forEach { item ->
                        item.asObject()?.findFirstObject(key)?.let { return it }
                    }
                }

                else -> Unit
            }
        }
        return null
    }

    private fun JsonObject.longValue(key: String): Long? = this[key].primitiveLong()

    private fun String?.parseIntegerCount(): Long? =
        this
            ?.filter { it.isDigit() }
            ?.takeIf { it.isNotBlank() }
            ?.toLongOrNull()

    private fun String?.cleanSubscriberCount(): String? =
        this
            ?.replace(Regex("\\s+subscribers?$", RegexOption.IGNORE_CASE), "")
            ?.takeIf { it.isNotBlank() }

    private fun JsonObject?.feedbackToken(): String? =
        this
            ?.get("feedbackEndpoint")
            ?.jsonObject
            ?.get("feedbackToken")
            ?.jsonPrimitive
            ?.contentOrNull

    private fun JsonObject.historyFeedbackToken(): String? {
        val menuItems =
            this["menu"]
                ?.jsonObject
                ?.get("menuRenderer")
                ?.jsonObject
                ?.get("items")
                ?.jsonArray
                ?: return null

        for (item in menuItems) {
            val renderer =
                item.jsonObject["menuServiceItemRenderer"]?.jsonObject
                    ?: item.jsonObject["toggleMenuServiceItemRenderer"]?.jsonObject
                    ?: continue
            val iconType =
                renderer["icon"]
                    ?.jsonObject
                    ?.get("iconType")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: renderer["defaultIcon"]
                        ?.jsonObject
                        ?.get("iconType")
                        ?.jsonPrimitive
                        ?.contentOrNull
            if (iconType != "REMOVE_FROM_HISTORY") continue

            return renderer["serviceEndpoint"]?.jsonObject.feedbackToken()
                ?: renderer["defaultServiceEndpoint"]?.jsonObject.feedbackToken()
                ?: renderer["toggledServiceEndpoint"]?.jsonObject.feedbackToken()
        }
        return null
    }

    private fun JsonObject.historyShelfTitle(): String? =
        this["title"]?.jsonObject.runText()
            ?: this["header"]
                ?.jsonObject
                ?.get("musicShelfBasicHeaderRenderer")
                ?.jsonObject
                ?.get("title")
                ?.jsonObject
                .runText()
            ?: this["header"]
                ?.jsonObject
                ?.get("musicCarouselShelfBasicHeaderRenderer")
                ?.jsonObject
                ?.get("title")
                ?.jsonObject
                .runText()
            ?: this["header"]
                ?.jsonObject
                ?.get("musicHeaderRenderer")
                ?.jsonObject
                ?.get("title")
                ?.jsonObject
                .runText()

    private fun JsonObject?.browseEndpoint(): JsonObject? =
        this?.get("browseEndpoint")?.jsonObject

    private fun JsonObject?.browseId(): String? =
        browseEndpoint()?.get("browseId")?.jsonPrimitive?.contentOrNull

    private fun JsonObject?.browseParams(): String? =
        browseEndpoint()?.get("params")?.jsonPrimitive?.contentOrNull

    private fun JsonObject?.browsePageType(): String? =
        browseEndpoint()
            ?.get("browseEndpointContextSupportedConfigs")
            ?.jsonObject
            ?.get("browseEndpointContextMusicConfig")
            ?.jsonObject
            ?.get("pageType")
            ?.jsonPrimitive
            ?.contentOrNull

    private fun String?.isPlaylistPageType(): Boolean = this == "MUSIC_PAGE_TYPE_PLAYLIST"

    private fun String?.isAlbumPageType(): Boolean =
        this == "MUSIC_PAGE_TYPE_ALBUM" || this == "MUSIC_PAGE_TYPE_AUDIOBOOK"

    private fun String?.isArtistPageType(): Boolean =
        this == "MUSIC_PAGE_TYPE_ARTIST" || this == "MUSIC_PAGE_TYPE_LIBRARY_ARTIST" || this == "MUSIC_PAGE_TYPE_USER_CHANNEL"

    private fun String?.isPodcastPageType(): Boolean = this == "MUSIC_PAGE_TYPE_PODCAST_SHOW_DETAIL_PAGE"

    private fun JsonObject.shelfNavigationEndpoint(): JsonObject? =
        this["title"]
            ?.jsonObject
            ?.get("runs")
            ?.jsonArray
            ?.getOrNull(0)
            ?.jsonObject
            ?.get("navigationEndpoint")
            ?.jsonObject
            ?: this["header"]
                ?.jsonObject
                ?.get("musicCarouselShelfBasicHeaderRenderer")
                ?.jsonObject
                ?.let { header ->
                    header["title"]
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("navigationEndpoint")
                        ?.jsonObject
                        ?: header["moreContentButton"]
                            ?.jsonObject
                            ?.get("buttonRenderer")
                            ?.jsonObject
                            ?.get("navigationEndpoint")
                            ?.jsonObject
                }
            ?: this["header"]
                ?.jsonObject
                ?.get("gridHeaderRenderer")
                ?.jsonObject
                ?.let { header ->
                    header["title"]
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("navigationEndpoint")
                        ?.jsonObject
                        ?: header["callToActionButton"]
                            ?.jsonObject
                            ?.get("buttonRenderer")
                            ?.jsonObject
                            ?.get("navigationEndpoint")
                            ?.jsonObject
                }

    private fun BrowseResponse.sectionListRenderer(tabIndex: Int = 0): JsonObject? {
        val contents = contents
        return contents
            ?.singleColumnBrowseResultsRenderer
            ?.let { it["tabs"]?.jsonArray?.getOrNull(tabIndex)?.jsonObject }
            ?.get("tabRenderer")
            ?.jsonObject
            ?.get("content")
            ?.jsonObject
            ?.get("sectionListRenderer")
            ?.jsonObject
            ?: contents
                ?.twoColumnBrowseResultsRenderer
                ?.let { it["tabs"]?.jsonArray?.getOrNull(tabIndex)?.jsonObject }
                ?.get("tabRenderer")
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("sectionListRenderer")
                ?.jsonObject
            ?: contents?.sectionListRenderer
            ?: continuationContents?.sectionListContinuation
    }

    private fun BrowseResponse.pageTitle(): String? {
        val headerObj =
            header?.musicImmersiveHeaderRenderer
                ?: header?.musicDetailHeaderRenderer
                ?: header?.musicEditablePlaylistDetailHeaderRenderer
                ?: header?.musicVisualHeaderRenderer
                ?: header?.musicHeaderRenderer
        return headerObj?.get("title")?.jsonObject.runText()
            ?: microformat
                ?.get("microformatDataRenderer")
                ?.jsonObject
                ?.get("title")
                ?.jsonPrimitive
                ?.contentOrNull
    }

    private fun JsonObject.continuationToken(): String? =
        get("continuations")
            ?.jsonArray
            ?.getOrNull(0)
            ?.jsonObject
            ?.get("nextContinuationData")
            ?.jsonObject
            ?.get("continuation")
            ?.jsonPrimitive
            ?.contentOrNull

    private fun BrowseResponse.firstMusicShelf(tabIndex: Int = 0): JsonObject? {
        val sections = sectionListRenderer(tabIndex)?.get("contents").asArray() ?: return null
        for (section in sections) {
            val sectionObj = section.asObject() ?: continue
            sectionObj["musicShelfRenderer"].asObject()?.let { return it }
            sectionObj["musicPlaylistShelfRenderer"].asObject()?.let { return it }
            val children = sectionObj["itemSectionRenderer"].asObject()?.get("contents").asArray().orEmpty()
            for (child in children) {
                child.asObject()?.get("musicShelfRenderer").asObject()?.let { return it }
            }
        }
        return null
    }

    private fun JsonObject.flexColumnTextObject(index: Int): JsonObject? =
        get("flexColumns")
            .asArray()
            ?.getOrNull(index)
            .asObject()
            ?.get("musicResponsiveListItemFlexColumnRenderer")
            .asObject()
            ?.get("text")
            .asObject()

    private fun JsonObject.fixedColumnText(index: Int): String? =
        get("fixedColumns")
            .asArray()
            ?.getOrNull(index)
            .asObject()
            ?.get("musicResponsiveListItemFixedColumnRenderer")
            .asObject()
            ?.get("text")
            .asObject()
            .runText()

    private fun JsonObject.uploadVideoId(): String? =
        findFirstObject("queueAddEndpoint")
            ?.get("queueTarget")
            .asObject()
            ?.get("videoId")
            .primitiveText()
            ?: get("playlistItemData")
                .asObject()
                ?.get("videoId")
                .primitiveText()
            ?: get("navigationEndpoint")
                .asObject()
                ?.get("watchEndpoint")
                .asObject()
                ?.get("videoId")
                .primitiveText()
            ?: get("flexColumns")
                .asArray()
                ?.firstOrNull()
                .asObject()
                ?.get("musicResponsiveListItemFlexColumnRenderer")
                .asObject()
                ?.get("text")
                .asObject()
                ?.get("runs")
                .asArray()
                ?.firstOrNull()
                .asObject()
                ?.get("navigationEndpoint")
                .asObject()
                ?.get("watchEndpoint")
                .asObject()
                ?.get("videoId")
                .primitiveText()
            ?: get("overlay")
                .asObject()
                ?.get("musicItemThumbnailOverlayRenderer")
                .asObject()
                ?.get("content")
                .asObject()
                ?.get("musicPlayButtonRenderer")
                .asObject()
                ?.get("playNavigationEndpoint")
                .asObject()
                ?.get("watchEndpoint")
                .asObject()
                ?.get("videoId")
                .primitiveText()

    private fun JsonObject.uploadEntityId(): String? =
        findFirstObject("musicDeletePrivatelyOwnedEntityCommand")
            ?.get("entityId")
            .primitiveText()

    private fun JsonObject.thumbnailUrl(): String? =
        get("thumbnail")
            .asObject()
            ?.get("musicThumbnailRenderer")
            .asObject()
            ?.get("thumbnail")
            .asObject()
            ?.get("thumbnails")
            .asArray()
            ?.lastOrNull()
            .asObject()
            ?.get("url")
            .primitiveText()
            ?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")

    private fun parseDurationSeconds(text: String?): Long? {
        val parts = text?.split(":")?.mapNotNull { it.trim().toLongOrNull() } ?: return null
        return when (parts.size) {
            1 -> parts[0]
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    private fun String.isMetadataSeparator(): Boolean = isBlank() || this == "•" || this == "&" || this == ","

    private fun JsonArray?.uploadArtists(): List<ArtistTiny> =
        this
            ?.mapNotNull { run ->
                val runObj = run.asObject() ?: return@mapNotNull null
                val name = runObj["text"].primitiveText()?.trim()?.takeUnless { it.isMetadataSeparator() } ?: return@mapNotNull null
                ArtistTiny(runObj["navigationEndpoint"].asObject().browseId(), name)
            }.orEmpty()

    private fun JsonArray?.uploadAlbum(): AlbumTiny? =
        this
            ?.firstNotNullOfOrNull { run ->
                val runObj = run.asObject() ?: return@firstNotNullOfOrNull null
                val name = runObj["text"].primitiveText()?.trim()?.takeUnless { it.isMetadataSeparator() } ?: return@firstNotNullOfOrNull null
                AlbumTiny(runObj["navigationEndpoint"].asObject().browseId(), name)
            }

    private fun parseUploadedSongItems(contents: JsonArray?): List<SongItem> =
        contents
            ?.mapNotNull { item ->
                val renderer = item.asObject()?.get("musicResponsiveListItemRenderer").asObject() ?: return@mapNotNull null
                val videoId = renderer.uploadVideoId() ?: return@mapNotNull null
                val title = renderer.flexColumnTextObject(0).runText() ?: return@mapNotNull null
                val artistRuns = renderer.flexColumnTextObject(1)?.get("runs").asArray()
                val albumRuns = renderer.flexColumnTextObject(2)?.get("runs").asArray()
                SongItem(
                    id = videoId,
                    title = title,
                    thumbnail = renderer.thumbnailUrl(),
                    artists = artistRuns.uploadArtists(),
                    album = albumRuns.uploadAlbum(),
                    duration = parseDurationSeconds(renderer.fixedColumnText(0)),
                    isExplicit = renderer.hasExplicitBadge(),
                    isUploaded = true,
                    uploadEntityId = renderer.uploadEntityId(),
                )
            }.orEmpty()

    fun setCookie(cookie: String?) {
        innerTube.cookie = cookie
    }

    suspend fun getAccountInfo(): AccountInfo? =
        try {
            val httpResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
            val response = httpResponse.body<AccountMenuResponse>()
            val info =
                response.actions
                    .firstOrNull()
                    ?.openPopupAction
                    ?.popup
                    ?.multiPageMenuRenderer
                    ?.header
                    ?.activeAccountHeaderRenderer
                    ?.toAccountInfo()
            if (info != null) lastAccountInfo = info
            info
        } catch (e: Exception) {
            YtLogger
                .e(TAG, "getAccountInfo typed parse failed: ${e.message}", e)
            try {
                val httpResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
                val rawBody = httpResponse.bodyAsText()
                YtLogger
                    .d(TAG, "getAccountInfo raw response (first 500 chars): ${rawBody.take(500)}")
                val json =
                    kotlinx.serialization.json.Json
                        .parseToJsonElement(rawBody)
                        .jsonObject
                val header =
                    json["actions"]
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("openPopupAction")
                        ?.jsonObject
                        ?.get("popup")
                        ?.jsonObject
                        ?.get("multiPageMenuRenderer")
                        ?.jsonObject
                        ?.get("header")
                        ?.jsonObject
                        ?.get("activeAccountHeaderRenderer")
                        ?.jsonObject
                if (header != null) {
                    val name =
                        header["accountName"]
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    val thumbnailUrl =
                        header["accountPhoto"]
                            ?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    if (name != null) {
                        val info =
                            AccountInfo(
                                name = name,
                                email =
                                    header["email"]
                                        ?.jsonObject
                                        ?.get("runs")
                                        ?.jsonArray
                                        ?.getOrNull(0)
                                        ?.jsonObject
                                        ?.get("text")
                                        ?.jsonPrimitive
                                        ?.contentOrNull,
                                channelHandle =
                                    header["channelHandle"]
                                        ?.jsonObject
                                        ?.get("runs")
                                        ?.jsonArray
                                        ?.getOrNull(0)
                                        ?.jsonObject
                                        ?.get("text")
                                        ?.jsonPrimitive
                                        ?.contentOrNull,
                                thumbnailUrl = thumbnailUrl,
                            )
                        lastAccountInfo = info
                        return info
                    }
                }
                YtLogger
                    .w(TAG, "getAccountInfo: no activeAccountHeaderRenderer in response")
            } catch (e2: Exception) {
                YtLogger
                    .e(TAG, "getAccountInfo raw parse also failed: ${e2.message}", e2)
            }
            null
        }

    suspend fun getHomePageData(params: String? = null): HomePageData =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "FEmusic_home",
                        params = params,
                        setLogin = true,
                    ).body<BrowseResponse>()

            val chips = mutableListOf<Chip>()
            response.contents
                ?.singleColumnBrowseResultsRenderer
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
                    val p =
                        chipRenderer
                            ?.get(
                                "navigationEndpoint",
                            )?.jsonObject
                            ?.get("browseEndpoint")
                            ?.jsonObject
                            ?.get("params")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    if (text != null) {
                        chips.add(Chip(text, p))
                    }
                }

            val sections = mutableListOf<HomeSection>()
            val sectionList = response.sectionListRenderer()

            sectionList?.get("contents")?.jsonArray?.forEach { sectionElement ->
                val shelfObj = sectionElement.jsonObject
                processShelfToSections(shelfObj, sections)
            }

            val continuationToken = sectionList?.continuationToken()

            HomePageData(chips = chips, sections = sections, continuation = continuationToken)
        } catch (e: Exception) {
            e.printStackTrace()
            HomePageData()
        }

    suspend fun getBrowsePageData(
        browseId: String,
        params: String? = null,
        title: String? = null,
    ): BrowsePageData =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        params = params,
                        setLogin = browseId.startsWith("FEmusic_library") || browseId == "VLSE" || browseId == "VLRDPN",
                    ).body<BrowseResponse>()

            val sections = mutableListOf<HomeSection>()
            val sectionList = response.sectionListRenderer()
            sectionList?.get("contents")?.jsonArray?.forEach { processShelfToSections(it.jsonObject, sections) }

            BrowsePageData(
                title = title ?: response.pageTitle(),
                sections = sections,
                continuation = sectionList?.continuationToken(),
            )
        } catch (e: Exception) {
            YtLogger.e(TAG, "getBrowsePageData failed for $browseId: ${e.message}", e)
            BrowsePageData(title = title)
        }

    suspend fun getHomeSectionsContinuation(token: String): Pair<List<HomeSection>, String?> =
        try {
            val response =
                innerTube
                    .browse(YouTubeClient.WEB_REMIX, continuation = token, setLogin = true)
                    .body<BrowseResponse>()
            val sections = mutableListOf<HomeSection>()
            val cont = response.continuationContents?.sectionListContinuation
            cont?.get("contents")?.jsonArray?.forEach { processShelfToSections(it.jsonObject, sections) }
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
            sections to next
        } catch (_: Exception) {
            emptyList<HomeSection>() to null
        }

    private fun processShelfToSections(
        shelfObj: JsonObject,
        sections: MutableList<HomeSection>,
    ) {
        val itemSection = shelfObj["itemSectionRenderer"]?.jsonObject
        if (itemSection != null) {
            itemSection["contents"]?.jsonArray?.forEach { processShelfToSections(it.jsonObject, sections) }
            return
        }

        val isListStyle = shelfObj.containsKey("musicShelfRenderer") || shelfObj.containsKey("musicPlaylistShelfRenderer")
        val shelf =
            shelfObj["musicShelfRenderer"]?.jsonObject
                ?: shelfObj["musicCarouselShelfRenderer"]?.jsonObject
                ?: shelfObj["musicPlaylistShelfRenderer"]?.jsonObject
                ?: shelfObj["gridRenderer"]?.jsonObject

        if (shelf != null) {
            val title =
                shelf["title"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: shelf["title"]
                        ?.jsonObject
                        ?.get("simpleText")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: shelf["header"]
                        ?.jsonObject
                        ?.get(
                            "musicCarouselShelfBasicHeaderRenderer",
                        )?.jsonObject
                        ?.get(
                            "title",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: shelf["header"]
                        ?.jsonObject
                        ?.get(
                            "gridHeaderRenderer",
                        )?.jsonObject
                        ?.get(
                            "title",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: "Tracks"

            val subtitle =
                shelf["header"]
                    ?.jsonObject
                    ?.get(
                        "musicCarouselShelfBasicHeaderRenderer",
                    )?.jsonObject
                    ?.get(
                        "strapline",
                    )?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull

            val endpoint = shelf.shelfNavigationEndpoint()

            val browseId = endpoint.browseId()
            val sectionParams = endpoint.browseParams()

            val itemsArray = shelf["contents"]?.jsonArray ?: shelf["items"]?.jsonArray
            val items =
                itemsArray?.mapNotNull { item ->
                    val itemObj = item.jsonObject
                    parseItem(
                        itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                            ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                            ?: itemObj["musicNavigationButtonRenderer"]?.jsonObject
                            ?: itemObj,
                    )
                } ?: emptyList()

            if (items.isNotEmpty()) {
                sections.add(HomeSection(title, items, subtitle, browseId, sectionParams, isListStyle))
            }
        }
    }

    suspend fun getLibrary(): com.metrolist.shared.api.innertube.models.YouTubeDataPage<YTItem> =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "FEmusic_library_landing",
                        setLogin = true,
                    ).body<BrowseResponse>()
            val parsed = parseBrowseResponse(response)
            com.metrolist.shared.api.innertube.models
                .YouTubeDataPage(parsed.sections.values.flatten(), parsed.continuation)
        } catch (_: Exception) {
            com.metrolist.shared.api.innertube.models
                .YouTubeDataPage(emptyList())
        }

    suspend fun getLibraryUploadSongs(limit: Int? = 100): List<SongItem> =
        try {
            if (!innerTube.hasSapCookieAuth() || limit == 0) return emptyList()
            val songs = mutableListOf<SongItem>()
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = UPLOAD_TRACKS_BROWSE_ID,
                        setLogin = true,
                    ).body<BrowseResponse>()
            val shelf = response.firstMusicShelf(tabIndex = 1)
            songs += parseUploadedSongItems(shelf?.get("contents").asArray())
            var continuation = shelf?.continuationToken()

            while (continuation != null && (limit == null || songs.size < limit)) {
                val continuationResponse =
                    innerTube
                        .browse(
                            YouTubeClient.WEB_REMIX,
                            continuation = continuation,
                            setLogin = true,
                        ).body<BrowseResponse>()
                val continuationShelf = continuationResponse.continuationContents?.musicShelfContinuation
                songs += parseUploadedSongItems(continuationShelf?.get("contents").asArray())
                continuation = continuationShelf?.continuationToken()
            }

            val distinctSongs = songs.distinctBy { it.id }
            if (limit == null) distinctSongs else distinctSongs.take(limit)
        } catch (e: Exception) {
            YtLogger.e(TAG, "getLibraryUploadSongs failed: ${e.message}", e)
            emptyList()
        }

    // TODO: this somehow returns the wrong name and profile picture, but the correct songs and albums
    suspend fun getArtist(channelId: String): ArtistPageResult =
        try {
            val sectionBrowseIds = mutableMapOf<String, Pair<String?, String?>>()
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = channelId,
                        setLogin = true,
                    ).body<BrowseResponse>()
            val parsed = parseBrowseResponse(response, sectionBrowseIds)

            val header = response.header
            val h =
                header?.musicImmersiveHeaderRenderer
                    ?: header?.musicVisualHeaderRenderer
                    ?: header?.musicHeaderRenderer
                    ?: header?.musicDetailHeaderRenderer

            val banner =
                h
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get(
                        "musicThumbnailRenderer",
                    )?.jsonObject
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: h
                        ?.get(
                            "foregroundThumbnail",
                        )?.jsonObject
                        ?.get(
                            "musicThumbnailRenderer",
                        )?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: h
                        ?.get(
                            "backgroundImage",
                        )?.jsonObject
                        ?.get(
                            "musicThumbnailRenderer",
                        )?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull

            val subscribers =
                h
                    ?.get(
                        "subscriptionButton",
                    )?.jsonObject
                    ?.get(
                        "subscribeButtonRenderer",
                    )?.jsonObject
                    ?.get(
                        "subscriberCountText",
                    )?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: h
                        ?.get(
                            "subscriptionButton",
                        )?.jsonObject
                        ?.get(
                            "subscribeButtonRenderer",
                        )?.jsonObject
                        ?.get(
                            "longSubscriberCountText",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull

            val isSubscribed =
                h
                    ?.get("subscriptionButton")
                    ?.jsonObject
                    ?.get("subscribeButtonRenderer")
                    ?.jsonObject
                    ?.get("subscribed")
                    ?.jsonPrimitive
                    ?.booleanOrNull ?: false

            val description =
                h
                    ?.get("description")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
                    ?.takeIf { it.isNotBlank() }

            val title =
                h
                    ?.get("title")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: h
                        ?.get("title")
                        ?.jsonObject
                        ?.get("simpleText")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: h?.get("title")?.jsonPrimitive?.contentOrNull
                    ?: "Artist"

            var artistThumbnail =
                header
                    ?.musicImmersiveHeaderRenderer
                    ?.get("thumbnail")
                    ?.jsonObject
                    ?.get("musicThumbnailRenderer")
                    ?.jsonObject
                    ?.get("thumbnail")
                    ?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
                ?: header
                    ?.musicVisualHeaderRenderer
                    ?.get("foregroundThumbnail")
                    ?.jsonObject
                    ?.get("musicThumbnailRenderer")
                    ?.jsonObject
                    ?.get("thumbnail")
                    ?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
                ?: header
                    ?.musicDetailHeaderRenderer
                    ?.get("thumbnail")
                    ?.jsonObject
                    ?.get("musicThumbnailRenderer")
                    ?.jsonObject
                    ?.get("thumbnail")
                    ?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull

            if (artistThumbnail == null && title.isNotBlank()) {
                artistThumbnail = fetchArtistIconFromITunes(title, innerTube.httpClient)
            }

            val artistInfo =
                ArtistItem(
                    id = channelId,
                    title = title,
                    thumbnail = artistThumbnail,
                    subscribers = subscribers,
                    banner = banner,
                    description = description,
                    isSubscribed = isSubscribed,
                )

            // Propagate artist icon to ArtistTiny.thumbnail for all artists in all sections
            val sections = parsed.sections.toMutableMap()
            sections["header"] = listOf(artistInfo)
            sections.forEach { (key, items) ->
                sections[key] =
                    items.map { item ->
                        when (item) {
                            is SongItem -> {
                                item.copy(
                                    artists =
                                        item.artists.map { artist ->
                                            if (artist.name == title && artist.thumbnail == null) {
                                                artist.copy(thumbnail = artistThumbnail)
                                            } else {
                                                artist
                                            }
                                        },
                                )
                            }

                            is AlbumItem -> {
                                item.copy(
                                    artists =
                                        item.artists.map { artist ->
                                            if (artist.name == title && artist.thumbnail == null) {
                                                artist.copy(thumbnail = artistThumbnail)
                                            } else {
                                                artist
                                            }
                                        },
                                )
                            }

                            else -> {
                                item
                            }
                        }
                    }
            }
            ArtistPageResult(sections, sectionBrowseIds)
        } catch (_: Exception) {
            ArtistPageResult(emptyMap())
        }

    suspend fun getPlaylist(playlistId: String): Map<String, List<YTItem>> {
        val id =
            if (playlistId.isPlaylistBrowseId()) {
                playlistId
            } else {
                "VL$playlistId"
            }
        return try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = id,
                        setLogin = true,
                    ).body<BrowseResponse>()
            println("YouTubeRepository: getPlaylist response received for $id")
            val parsed = parseBrowseResponse(response)
            println("YouTubeRepository: parseBrowseResponse returned ${parsed.sections.size} sections")

            val header = response.header
            var title: String? = null
            var thumbnail: String? = null
            var author: String? = null

            val responseText = response.toString()
            var isEditable =
                responseText.contains("musicEditablePlaylistDetailHeaderRenderer") ||
                    responseText.contains("editPlaylistEndpoint") ||
                    responseText.contains("ACTION_MOVE_VIDEO_BEFORE") ||
                    responseText.contains("ACTION_REMOVE_VIDEO")
            val detailHeader = header?.musicDetailHeaderRenderer
            if (detailHeader != null) {
                title =
                    detailHeader["title"]
                        ?.jsonObject
                        ?.get(
                            "runs",
                        )?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?: detailHeader["title"]
                            ?.jsonObject
                            ?.get("simpleText")
                            ?.jsonPrimitive
                            ?.contentOrNull
                thumbnail =
                    detailHeader["thumbnail"]
                        ?.jsonObject
                        ?.get(
                            "croppedSquareThumbnailRenderer",
                        )?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                author =
                    detailHeader["subtitle"]
                        ?.jsonObject
                        ?.get(
                            "runs",
                        )?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
            } else {
                val editableHeader = header?.musicEditablePlaylistDetailHeaderRenderer
                if (editableHeader != null) {
                    isEditable = true
                    val h = editableHeader["header"]?.jsonObject?.get("musicResponsiveHeaderRenderer")?.jsonObject
                    title =
                        h
                            ?.get(
                                "title",
                            )?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    // Try thumbnail from inner musicResponsiveHeaderRenderer first, then root of editableHeader
                    thumbnail =
                        h
                            ?.get(
                                "thumbnail",
                            )?.jsonObject
                            ?.get(
                                "musicThumbnailRenderer",
                            )?.jsonObject
                            ?.get(
                                "thumbnail",
                            )?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?: editableHeader["thumbnail"]
                                ?.jsonObject
                                ?.get(
                                    "musicThumbnailRenderer",
                                )?.jsonObject
                                ?.get(
                                    "thumbnail",
                                )?.jsonObject
                                ?.get("thumbnails")
                                ?.jsonArray
                                ?.lastOrNull()
                                ?.jsonObject
                                ?.get("url")
                                ?.jsonPrimitive
                                ?.contentOrNull
                            ?: editableHeader["thumbnail"]
                                ?.jsonObject
                                ?.get(
                                    "croppedSquareThumbnailRenderer",
                                )?.jsonObject
                                ?.get(
                                    "thumbnail",
                                )?.jsonObject
                                ?.get("thumbnails")
                                ?.jsonArray
                                ?.lastOrNull()
                                ?.jsonObject
                                ?.get("url")
                                ?.jsonPrimitive
                                ?.contentOrNull
                    author =
                        h
                            ?.get(
                                "straplineTextOne",
                            )?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.contentOrNull
                }
            }

            if (title == null || thumbnail == null) {
                val contents = response.contents
                val h =
                    (contents?.singleColumnBrowseResultsRenderer ?: contents?.twoColumnBrowseResultsRenderer)
                        ?.let { it["tabs"]?.jsonArray?.getOrNull(0)?.jsonObject }
                        ?.get("tabRenderer")
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonObject
                        ?.get("sectionListRenderer")
                        ?.jsonObject
                        ?.get("contents")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("musicResponsiveHeaderRenderer")
                        ?.jsonObject

                if (title == null) {
                    title =
                        h
                            ?.get("title")
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.contentOrNull
                }
                if (thumbnail == null) {
                    thumbnail =
                        h
                            ?.get("thumbnail")
                            ?.jsonObject
                            ?.get("musicThumbnailRenderer")
                            ?.jsonObject
                            ?.get("thumbnail")
                            ?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                }
                if (author == null) {
                    author =
                        h
                            ?.get("straplineTextOne")
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.contentOrNull
                }
            }

            // Fallback to microformat if title/thumbnail are still missing
            if (title == null || thumbnail == null) {
                val microformat =
                    response.microformat?.get("microformatDataRenderer")?.jsonObject
                if (title == null) {
                    title = microformat?.get("title")?.jsonPrimitive?.contentOrNull
                }
                if (thumbnail == null) {
                    thumbnail =
                        microformat
                            ?.get("thumbnail")
                            ?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                }
            }

            val playlistInfo =
                PlaylistItem(
                    id = playlistId,
                    title = title ?: "Playlist",
                    thumbnail = thumbnail,
                    author = author,
                    isEditable = isEditable,
                )

            val sections = parsed.sections.toMutableMap()
            sections["header"] = listOf(playlistInfo)

            // Fetch all continuation pages for playlists
            var continuation = parsed.continuation
            val seenContinuations = mutableSetOf<String>()
            var requestCount = 0
            val maxRequests = 50
            var consecutiveEmptyResponses = 0

            while (continuation != null && requestCount < maxRequests) {
                if (continuation in seenContinuations) {
                    break
                }
                seenContinuations.add(continuation)
                requestCount++

                val contResponse =
                    try {
                        innerTube
                            .browse(
                                YouTubeClient.WEB_REMIX,
                                continuation = continuation,
                                setLogin = true,
                            ).body<BrowseResponse>()
                    } catch (_: Exception) {
                        break
                    }
                val contParsed = parseBrowseResponse(contResponse)

                // Merge continuation sections into existing sections
                contParsed.sections.forEach { (key, items) ->
                    if (items.isNotEmpty()) {
                        val existing = sections[key] ?: emptyList()
                        sections[key] = existing + items
                    }
                }

                if (contParsed.sections.values.all { it.isEmpty() }) {
                    consecutiveEmptyResponses++
                    if (consecutiveEmptyResponses >= 2) break
                } else {
                    consecutiveEmptyResponses = 0
                }

                continuation = contParsed.continuation
            }

            sections
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun getPodcast(podcastId: String): PodcastPage? =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = podcastId,
                        setLogin = true,
                    ).body<BrowseResponse>()
            val parsed = parseBrowseResponse(response)
            val header = response.header
            val headerObj =
                header?.musicDetailHeaderRenderer
                    ?: header?.musicVisualHeaderRenderer
                    ?: header?.musicImmersiveHeaderRenderer
                    ?: header?.musicHeaderRenderer

            val title =
                headerObj?.get("title")?.jsonObject.runText()
                    ?: response.pageTitle()
                    ?: parsed.sections.values.flatten().filterIsInstance<PodcastItem>().firstOrNull()?.title
                    ?: "Podcast"
            val thumbnail =
                headerObj
                    ?.get("thumbnail")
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
                    ?.replace(Regex("=w\\d+-h\\d+.*$"), "=w1000-h1000")
            val subtitleRuns =
                headerObj?.get("subtitle")?.jsonObject?.get("runs")?.jsonArray
                    ?: headerObj?.get("straplineTextOne")?.jsonObject?.get("runs")?.jsonArray
            val author = subtitleRuns?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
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
                    ?.get("menu")
                    ?.jsonObject
                    ?.get("menuRenderer")
                    ?.jsonObject
                    ?.toString()
                    ?.contains("MUSIC_LIBRARY_STATUS_IN_LIBRARY") == true

            val episodes = parsed.sections.values.flatten().mapNotNull { item ->
                when (item) {
                    is EpisodeItem -> item.copy(podcastId = podcastId)
                    is SongItem -> item.toEpisodeItem(author = author, podcastId = podcastId)
                    else -> null
                }
            }.distinctBy { it.id }

            PodcastPage(
                podcast = PodcastItem(podcastId, title, thumbnail, author = author, episodeCount = episodes.size.takeIf { it > 0 }?.toString()),
                episodes = episodes,
                description = description,
                saved = saved,
                continuation = parsed.continuation,
            )
        } catch (e: Exception) {
            YtLogger.e(TAG, "getPodcast failed for $podcastId: ${e.message}", e)
            null
        }

    suspend fun getEpisode(episodeId: String): EpisodeItem? =
        try {
            val browseId = if (episodeId.startsWith("MPED")) episodeId else "MPED$episodeId"
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        setLogin = true,
                    ).body<BrowseResponse>()
            val parsedItem = parsedEpisodeFromBrowse(response, episodeId)
            parsedItem ?: parseBrowseResponse(response).sections.values.flatten().filterIsInstance<EpisodeItem>().firstOrNull()
        } catch (_: Exception) {
            null
        }

    suspend fun getLibraryPodcasts(limit: Int? = 100): List<PodcastItem> =
        try {
            if (!innerTube.hasSapCookieAuth() || limit == 0) return emptyList()
            val page = getBrowseItems("FEmusic_library_non_music_audio_list")
                .filterIsInstance<PodcastItem>()
                .distinctBy { it.id }
            if (limit == null) page else page.take(limit)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSavedEpisodes(limit: Int? = 100): List<EpisodeItem> =
        try {
            val items = getPlaylist("SE").values.flatten().mapNotNull { item ->
                when (item) {
                    is EpisodeItem -> item
                    is SongItem -> item.toEpisodeItem()
                    else -> null
                }
            }.distinctBy { it.id }
            if (limit == null) items else items.take(limit)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun setPodcastSaved(
        podcastId: String,
        saved: Boolean,
    ): Boolean =
        try {
            if (saved) {
                innerTube.likePlaylist(YouTubeClient.WEB_REMIX, podcastId.removePrefix("VL"))
            } else {
                innerTube.unlikePlaylist(YouTubeClient.WEB_REMIX, podcastId.removePrefix("VL"))
            }
            true
        } catch (e: Exception) {
            YtLogger.e(TAG, "setPodcastSaved failed: ${e.message}", e)
            false
        }

    suspend fun saveEpisode(episodeId: String): Boolean =
        try {
            innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, "SE", episodeId.removePrefix("MPED"))
            true
        } catch (e: Exception) {
            YtLogger.e(TAG, "saveEpisode failed: ${e.message}", e)
            false
        }

    private fun SongItem.toEpisodeItem(
        author: String? = null,
        podcastId: String? = null,
    ): EpisodeItem =
        EpisodeItem(
            id = id,
            title = title,
            thumbnail = thumbnail,
            author = artists.firstOrNull() ?: author?.let { ArtistTiny(null, it) },
            duration = duration,
            podcastId = podcastId,
        )

    private fun parsedEpisodeFromBrowse(
        response: BrowseResponse,
        fallbackId: String,
    ): EpisodeItem? {
        val header = response.header
        val headerObj =
            header?.musicDetailHeaderRenderer
                ?: header?.musicVisualHeaderRenderer
                ?: header?.musicImmersiveHeaderRenderer
                ?: header?.musicHeaderRenderer
        val title = headerObj?.get("title")?.jsonObject.runText() ?: response.pageTitle() ?: return null
        val subtitleRuns = headerObj?.get("subtitle")?.jsonObject?.get("runs")?.jsonArray
        val authorName = subtitleRuns?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
        val authorId =
            subtitleRuns
                ?.firstOrNull()
                ?.jsonObject
                ?.get("navigationEndpoint")
                ?.jsonObject
                .browseId()
        val thumbnail =
            headerObj
                ?.get("thumbnail")
                ?.jsonObject
                ?.let { thumb -> thumb["musicThumbnailRenderer"]?.jsonObject ?: thumb["croppedSquareThumbnailRenderer"]?.jsonObject }
                ?.get("thumbnail")
                ?.jsonObject
                ?.get("thumbnails")
                ?.jsonArray
                ?.lastOrNull()
                ?.jsonObject
                ?.get("url")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.replace(Regex("=w\\d+-h\\d+.*$"), "=w1000-h1000")
        val description =
            headerObj
                ?.get("description")
                ?.jsonObject
                ?.get("musicDescriptionShelfRenderer")
                ?.jsonObject
                ?.get("description")
                ?.jsonObject
                .runText()
                ?: headerObj?.get("description")?.jsonObject.runText()
        return EpisodeItem(
            id = fallbackId.removePrefix("MPED"),
            title = title,
            thumbnail = thumbnail,
            author = authorName?.let { ArtistTiny(authorId, it) },
            description = description,
        )
    }

    suspend fun getBrowseItems(
        browseId: String,
        params: String? = null,
    ): List<YTItem> =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        params = params,
                        setLogin = true,
                    ).body<BrowseResponse>()
            parseBrowseResponse(response).sections.values.flatten()
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getAlbum(albumId: String): AlbumPage? {
        return try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = albumId,
                        setLogin = true,
                    ).body<BrowseResponse>()

            val urlCanonical =
                response.microformat
                    ?.get(
                        "microformatDataRenderer",
                    )?.jsonObject
                    ?.get("urlCanonical")
                    ?.jsonPrimitive
                    ?.contentOrNull
            val playlistId =
                (if (urlCanonical?.contains("=") == true) urlCanonical.substringAfterLast("=") else null)
                    ?: response.header
                        ?.musicDetailHeaderRenderer
                        ?.get(
                            "menu",
                        )?.jsonObject
                        ?.get(
                            "menuRenderer",
                        )?.jsonObject
                        ?.get(
                            "topLevelButtons",
                        )?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get(
                            "buttonRenderer",
                        )?.jsonObject
                        ?.get(
                            "navigationEndpoint",
                        )?.jsonObject
                        ?.get("watchPlaylistEndpoint")
                        ?.jsonObject
                        ?.get("playlistId")
                        ?.jsonPrimitive
                        ?.contentOrNull

            if (playlistId == null) return null

            val header =
                response.contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.let { it["tabs"]?.jsonArray?.getOrNull(0)?.jsonObject }
                    ?.get("tabRenderer")
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("musicResponsiveHeaderRenderer")
                    ?.jsonObject
                    ?: response.header?.musicDetailHeaderRenderer

            val title =
                header
                    ?.get(
                        "title",
                    )?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: header
                        ?.get("title")
                        ?.jsonObject
                        ?.get("simpleText")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: ""

            val artists = mutableListOf<ArtistTiny>()
            val artistRuns =
                header
                    ?.get("straplineTextOne")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
            val subtitleRuns =
                header
                    ?.get("subtitle")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
            val parsedArtists = mutableListOf<Pair<String?, String>>()
            if (artistRuns != null) {
                artistRuns.forEachIndexed { index, run ->
                    if (index % 2 == 0) {
                        val runObj = run.jsonObject
                        val name = runObj["text"]?.jsonPrimitive?.contentOrNull
                        val id =
                            runObj["navigationEndpoint"]
                                ?.jsonObject
                                ?.get(
                                    "browseEndpoint",
                                )?.jsonObject
                                ?.get("browseId")
                                ?.jsonPrimitive
                                ?.contentOrNull
                        parsedArtists.add(Pair(id, name ?: ""))
                    }
                }
            } else if (subtitleRuns != null && subtitleRuns.size >= 3) {
                val runObj = subtitleRuns[2].jsonObject
                val name = runObj["text"]?.jsonPrimitive?.contentOrNull
                val id =
                    runObj["navigationEndpoint"]
                        ?.jsonObject
                        ?.get(
                            "browseEndpoint",
                        )?.jsonObject
                        ?.get("browseId")
                        ?.jsonPrimitive
                        ?.contentOrNull
                parsedArtists.add(Pair(id, name ?: ""))
            }

            for ((id, name) in parsedArtists) {
                var thumb: String? = null
                // Try to fetch artist thumbnail if available
                if (header != null) {
                    val runs =
                        header["straplineTextOne"]
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                    if (runs != null) {
                        val runObj = runs.firstOrNull { r -> r.jsonObject["text"]?.jsonPrimitive?.contentOrNull == name }?.jsonObject
                        thumb =
                            runObj
                                ?.get(
                                    "thumbnail",
                                )?.jsonObject
                                ?.get("thumbnails")
                                ?.jsonArray
                                ?.lastOrNull()
                                ?.jsonObject
                                ?.get("url")
                                ?.jsonPrimitive
                                ?.contentOrNull
                    }
                }
                if (thumb == null && name.isNotBlank()) {
                    thumb = fetchArtistIconFromITunes(name, innerTube.httpClient)
                }
                artists.add(ArtistTiny(id, name, thumb))
            }

            val year =
                header
                    ?.get(
                        "subtitle",
                    )?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull

            val thumbnail =
                (
                    header
                        ?.get("thumbnail")
                        ?.jsonObject
                        ?.get("musicThumbnailRenderer")
                        ?.jsonObject
                        ?: header
                            ?.get("thumbnail")
                            ?.jsonObject
                            ?.get("croppedSquareThumbnailRenderer")
                            ?.jsonObject
                )?.get(
                    "thumbnail",
                )?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")

            val description =
                header?.get("description")?.jsonObject
                    ?.get("musicDescriptionShelfRenderer")?.jsonObject
                    ?.get("description")?.jsonObject
                    ?.get("runs")?.jsonArray
                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }

            val albumItem =
                AlbumItem(
                    id = albumId,
                    title = title,
                    thumbnail = thumbnail,
                    artists = artists,
                    year = year,
                    playlistId = playlistId,
                )

            val songs = getAlbumSongs(playlistId, albumItem)

            val secondaryContents =
                response.contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.get("secondaryContents")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray ?: JsonArray(emptyList())

            var otherVersions = emptyList<AlbumItem>()
            var artistAlbums = emptyList<AlbumItem>()

            secondaryContents.forEach { section ->
                val shelf = section.jsonObject["musicCarouselShelfRenderer"]?.jsonObject
                val shelfTitle =
                    shelf?.get("header")?.jsonObject
                        ?.get("musicCarouselShelfBasicHeaderRenderer")?.jsonObject
                        ?.get("title")?.jsonObject
                        ?.get("runs")?.jsonArray
                        ?.getOrNull(0)?.jsonObject
                        ?.get("text")?.jsonPrimitive?.contentOrNull

                val items =
                    shelf?.get("contents")?.jsonArray?.mapNotNull {
                        parseItem(it.jsonObject["musicTwoRowItemRenderer"]?.jsonObject) as? AlbumItem
                    } ?: emptyList()

                if (shelfTitle?.contains("Other versions", ignoreCase = true) == true) {
                    otherVersions = items
                } else if (shelfTitle?.contains("More from", ignoreCase = true) == true) {
                    artistAlbums = items
                }
            }

            AlbumPage(
                album = albumItem,
                songs = songs,
                otherVersions = otherVersions,
                artistAlbums = artistAlbums,
                description = description,
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun getAlbumSongs(
        playlistId: String,
        album: AlbumItem,
    ): List<SongItem> {
        val songs = mutableListOf<SongItem>()
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "VL$playlistId",
                        setLogin = true,
                    ).body<BrowseResponse>()

            val contents =
                response.contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.get("secondaryContents")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray

            val shelf =
                contents?.firstOrNull()?.jsonObject?.get("musicPlaylistShelfRenderer")?.jsonObject
                    ?: contents?.firstOrNull()?.jsonObject?.get("musicShelfRenderer")?.jsonObject

            val shelfContents = shelf?.get("contents")?.jsonArray ?: emptyList()
            shelfContents.forEach {
                val item = parseItem(it.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                if (item is SongItem) {
                    songs.add(
                        item.copy(
                            album = AlbumTiny(album.id, album.title),
                            thumbnail = item.thumbnail ?: album.thumbnail,
                        ),
                    )
                }
            }

            var continuationToken =
                shelf
                    ?.get(
                        "continuations",
                    )?.jsonArray
                    ?.getOrNull(
                        0,
                    )?.jsonObject
                    ?.get("nextContinuationData")
                    ?.jsonObject
                    ?.get("continuation")
                    ?.jsonPrimitive
                    ?.contentOrNull

            while (continuationToken != null) {
                val contResponse =
                    innerTube
                        .browse(
                            YouTubeClient.WEB_REMIX,
                            continuation = continuationToken,
                            setLogin = true,
                        ).body<BrowseResponse>()
                val contShelf = contResponse.continuationContents?.musicPlaylistShelfContinuation
                if (contShelf != null) {
                    contShelf["contents"]?.jsonArray?.forEach {
                        val item = parseItem(it.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                        if (item is SongItem) {
                            songs.add(
                                item.copy(
                                    album = AlbumTiny(album.id, album.title),
                                    thumbnail = item.thumbnail ?: album.thumbnail,
                                ),
                            )
                        }
                    }
                    continuationToken =
                        contShelf["continuations"]
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("nextContinuationData")
                            ?.jsonObject
                            ?.get("continuation")
                            ?.jsonPrimitive
                            ?.contentOrNull
                } else {
                    continuationToken = null
                }
            }
        } catch (_: Exception) {
        }
        return songs
    }

    suspend fun search(query: String): List<YTItem> =
        try {
            val response = innerTube.search(YouTubeClient.WEB_REMIX, query = query).body<JsonObject>()
            parseSearchResponse(response)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSearchSummary(query: String): SearchSummaryPage =
        try {
            val response = innerTube.search(YouTubeClient.WEB_REMIX, query = query).body<JsonObject>()
            // YtLogger.d("SearchResponse", "Full response: $response") // whoever added this should be executed
            // Keyed by title so the API shelves and the inferred categories don't produce
            // duplicate "Songs"/"Videos"/… sections (which used to crash the LazyColumn
            // because both rendered the same `header_<title>` key). Insertion order is
            // preserved so the section order matches the search results.
            val summaries = LinkedHashMap<String, MutableList<YTItem>>()

            val sectionList =
                response["contents"]
                    ?.jsonObject
                    ?.get("tabbedSearchResultsRenderer")
                    ?.jsonObject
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
                    ?: response["contents"]
                        ?.jsonObject
                        ?.get("sectionListRenderer")
                        ?.jsonObject
                        ?.get("contents")
                        ?.jsonArray

            val allItems = mutableListOf<Pair<YTItem, String?>>()

            sectionList?.forEach { sectionElement ->
                val sectionObj = sectionElement.jsonObject

                val cardShelf = sectionObj["musicCardShelfRenderer"]?.jsonObject
                if (cardShelf != null) {
                    val cardItem = parseItem(
                        buildJsonObject {
                            cardShelf["title"]?.jsonObject?.let { put("title", it) }
                            val nav = cardShelf["onTap"]?.jsonObject
                                ?: cardShelf["title"]?.jsonObject?.get("runs")?.jsonArray
                                    ?.getOrNull(0)?.jsonObject?.get("navigationEndpoint")?.jsonObject
                            if (nav != null) put("navigationEndpoint", nav)
                            cardShelf["thumbnail"]?.jsonObject?.let { put("thumbnail", it) }
                            cardShelf["subtitle"]?.jsonObject?.let { put("subtitle", it) }
                        },
                    )
                    if (cardItem != null) {
                        allItems.add(cardItem to "Top result")
                    }
                    cardShelf["contents"]?.jsonArray?.forEach { item ->
                        val itemObj = item.jsonObject
                        parseItem(
                            itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                                ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                                ?: itemObj,
                        )?.let { allItems.add(it to null) }
                    }
                    return@forEach
                }

                val itemSection = sectionObj["itemSectionRenderer"]?.jsonObject
                val actualContents = itemSection?.get("contents")?.jsonArray
                    ?: JsonArray(listOf(sectionElement))

                actualContents.forEach { contentElement ->
                    val contentObj = contentElement.jsonObject

                    val oldShelf = contentObj["musicShelfRenderer"]?.jsonObject
                    if (oldShelf != null) {
                        val title =
                            oldShelf["title"]?.jsonObject?.get("runs")?.jsonArray
                                ?.getOrNull(0)?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
                                ?: ""
                        val items = mutableListOf<YTItem>()
                        oldShelf["contents"]?.jsonArray?.forEach { item ->
                            val itemObj = item.jsonObject
                            parseItem(
                                itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                                    ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                                    ?: itemObj,
                            )?.let { items.add(it) }
                        }
                        if (items.isNotEmpty()) {
                            mergeSummary(summaries, title, items)
                        }
                        return@forEach
                    }

                    val typeLabel = contentObj["musicResponsiveListItemRenderer"]
                        ?.jsonObject?.get("flexColumns")?.jsonArray
                        ?.getOrNull(1)?.jsonObject
                        ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                        ?.get("text")?.jsonObject?.get("runs")?.jsonArray
                        ?.getOrNull(0)?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull

                    val ytItem = parseItem(
                        contentObj["musicResponsiveListItemRenderer"]?.jsonObject
                            ?: contentObj["musicTwoRowItemRenderer"]?.jsonObject
                            ?: contentObj,
                    )
                    if (ytItem != null) {
                        allItems.add(ytItem to typeLabel)
                    }
                }
            }

            val topItems = mutableListOf<YTItem>()
            val unlabeledItems = mutableListOf<YTItem>()
            val categoryItems = mutableMapOf<String, MutableList<YTItem>>()
            for ((item, label) in allItems) {
                when (label) {
                    "Top result" -> topItems.add(item)
                    "Single" -> categoryItems.getOrPut("Album") { mutableListOf() }.add(item)
                    null -> unlabeledItems.add(item)
                    else -> categoryItems.getOrPut(label) { mutableListOf() }.add(item)
                }
            }

            if (topItems.isNotEmpty()) {
                mergeSummary(summaries, "", topItems)
            }
            if (unlabeledItems.isNotEmpty()) {
                groupItemsByType(unlabeledItems).forEach { mergeSummary(summaries, it.title, it.items) }
            }
            val categoryOrder = listOf("Song", "Video", "Album", "Artist", "Playlist", "Podcast", "Profile")
            val categoryTitles = mapOf(
                "Song" to "Songs", "Video" to "Videos", "Album" to "Albums",
                "Artist" to "Artists", "Playlist" to "Playlists",
                "Podcast" to "Podcasts", "Profile" to "Profiles",
            )
            for (type in categoryOrder) {
                val items = categoryItems.remove(type)
                if (items != null) {
                    mergeSummary(summaries, categoryTitles[type] ?: type, items)
                }
            }
            categoryItems.forEach { (label, items) ->
                mergeSummary(summaries, label, items)
            }

            SearchSummaryPage(summaries.map { (title, items) -> SearchSummary(title, items.toList()) })
        } catch (e: Exception) {
            e.printStackTrace()
            SearchSummaryPage(emptyList())
        }

    /**
     * Append [items] to the section matching [title] inside [summaries], creating the
     * section on first sight. Items are de-duplicated by [YTItem.id] so the same track
     * doesn't appear twice when the API returns it via multiple shelves.
     */
    private fun mergeSummary(
        summaries: LinkedHashMap<String, MutableList<YTItem>>,
        title: String,
        items: List<YTItem>,
    ) {
        if (items.isEmpty()) return
        val bucket = summaries.getOrPut(title) { mutableListOf() }
        val seen = HashSet<String>(bucket.size + items.size).apply { addAll(bucket.map { it.id }) }
        for (item in items) {
            if (seen.add(item.id)) bucket.add(item)
        }
    }

    private fun groupItemsByType(items: List<YTItem>): List<SearchSummary> {
        val grouped = items.groupBy { item ->
            when (item) {
                is EpisodeItem -> "Episodes"
                is PodcastItem -> "Podcasts"
                is AlbumItem -> "Albums"
                is ArtistItem -> if (item.subscribers != null && item.subscribers.contains("Verified")) "Verified Artists" else "Artists"
                is PlaylistItem -> "Playlists"
                is BrowseItem -> "Browse"
                is SongItem -> when {
                    item.musicVideoType != null -> "Videos"
                    else -> "Songs"
                }
            }
        }
        val sectionOrder = listOf(
            "Songs", "Videos", "Albums", "Artists", "Verified Artists",
            "Playlists", "Podcasts", "Episodes", "Other",
        )
        return sectionOrder.mapNotNull { sectionName ->
            grouped[sectionName]?.takeIf { it.isNotEmpty() }?.let { groupItems ->
                SearchSummary(title = sectionName, items = groupItems)
            }
        }
    }

    suspend fun getSearchSuggestions(query: String): SearchSuggestions =
        try {
            val response = innerTube.getSearchSuggestions(YouTubeClient.WEB_REMIX, query)
                .body<JsonObject>()
            val contents = response["contents"]?.jsonArray

            // Extract query suggestions from first section
            val queries = contents
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("searchSuggestionsSectionRenderer")
                ?.jsonObject
                ?.get("contents")
                ?.jsonArray
                ?.mapNotNull { content ->
                    content.jsonObject["searchSuggestionRenderer"]
                        ?.jsonObject
                        ?.get("suggestion")
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
                }.orEmpty()

            // Extract recommended items from second section
            val items = contents
                ?.getOrNull(1)
                ?.jsonObject
                ?.get("searchSuggestionsSectionRenderer")
                ?.jsonObject
                ?.get("contents")
                ?.jsonArray
                ?.mapNotNull { content ->
                    parseItem(content.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                }.orEmpty()

            SearchSuggestions(queries = queries, recommendedItems = items)
        } catch (_: Exception) {
            SearchSuggestions(queries = emptyList(), recommendedItems = emptyList())
        }

    suspend fun searchFiltered(
        query: String,
        filter: SearchFilter,
        continuation: String? = null,
    ): SearchResultPage =
        try {
            val response =
                if (continuation != null) {
                    innerTube.search(YouTubeClient.WEB_REMIX, continuation = continuation).body<JsonObject>()
                } else {
                    innerTube.search(YouTubeClient.WEB_REMIX, query = query, params = filter.value).body<JsonObject>()
                }

            val items = mutableListOf<YTItem>()

            val contents =
                response["contents"]
                    ?.jsonObject
                    ?.get("tabbedSearchResultsRenderer")
                    ?.jsonObject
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
                    ?: response["contents"]
                        ?.jsonObject
                        ?.get("sectionListRenderer")
                        ?.jsonObject
                        ?.get("contents")
                        ?.jsonArray

            val shelf =
                contents
                    ?.mapNotNull {
                        it.jsonObject["musicShelfRenderer"]?.jsonObject
                            ?: it.jsonObject["itemSectionRenderer"]
                                ?.jsonObject
                                ?.get(
                                    "contents",
                                )?.jsonArray
                                ?.getOrNull(0)
                                ?.jsonObject
                                ?.get("musicShelfRenderer")
                                ?.jsonObject
                    }?.lastOrNull()

            if (shelf != null) {
                shelf["contents"]?.jsonArray?.forEach { item ->
                    val renderer = item.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject ?: item.jsonObject
                    parseItem(renderer)?.let { items.add(it) }
                }
            } else {
                contents?.forEach { section ->
                    val sectionObj = section.jsonObject
                    val itemSection = sectionObj["itemSectionRenderer"]?.jsonObject
                    itemSection?.get("contents")?.jsonArray?.forEach { item ->
                        val itemObj = item.jsonObject
                        val ytItem = parseItem(itemObj["musicResponsiveListItemRenderer"]?.jsonObject)
                        if (ytItem != null) items.add(ytItem)
                    }
                }
            }

            val nextContinuation =
                shelf
                    ?.get("continuations")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("nextContinuationData")
                    ?.jsonObject
                    ?.get("continuation")
                    ?.jsonPrimitive
                    ?.contentOrNull
                ?: response["continuationContents"]
                    ?.jsonObject
                    ?.get("musicShelfContinuation")
                    ?.jsonObject
                    ?.get("continuations")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("nextContinuationData")
                    ?.jsonObject
                    ?.get("continuation")
                    ?.jsonPrimitive
                    ?.contentOrNull

            SearchResultPage(items, nextContinuation)
        } catch (_: Exception) {
            SearchResultPage(emptyList(), null)
        }

    suspend fun getStreamUrl(videoId: String): String? {
        val startTime =
            kotlin.time.Clock.System
                .now()
                .toEpochMilliseconds()
        YtLogger.d(TAG, "getStreamUrl start videoId=$videoId")
        // Phase 1: delegate to new StreamResolver if available
        val resolver = com.metrolist.shared.state.GlobalYouTubeRepository.streamResolver
        if (resolver != null) {
            return try {
                val resource =
                    resolver.resolve(
                        videoId,
                        com.metrolist.shared.youtube.extraction.models
                            .ContentHints(),
                    )
                YtLogger.d(
                    TAG,
                    "getStreamUrl resolved via StreamResolver videoId=$videoId elapsed=${kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds() - startTime}ms",
                )
                resource.url
            } catch (_: Exception) {
                YtLogger.w(TAG, "getStreamUrl resolver failed, returning null videoId=$videoId")
                null
            }
        }

        // Legacy fallback path
        if (innerTube.visitorData == null) {
            innerTube.fetchFreshVisitorData()
        }

        suspend fun tryPlayer(client: YouTubeClient): PlayerResponse? =
            try {
                val resp = innerTube.player(client, videoId).body<PlayerResponse>()
                if (resp.playabilityStatus.status == "OK" && resp.streamingData != null) resp else null
            } catch (_: Exception) {
                null
            }

        val response =
            tryPlayer(YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER)
                ?: tryPlayer(YouTubeClient.ANDROID_VR_1_61_48)
                ?: tryPlayer(YouTubeClient.MOBILE)
                ?: tryPlayer(YouTubeClient.WEB_REMIX)

        if (response == null) {
            YtLogger.w(TAG, "getStreamUrl legacy path failed videoId=$videoId")
            return null
        }

        // Initialize cipher service if needed
        cipherService.initialize()

        // Process formats through cipher deobfuscation
        val allFormats =
            (response.streamingData?.formats ?: emptyList()) +
                (response.streamingData?.adaptiveFormats ?: emptyList())

        // Get player version from response headers or use fallback
        // In practice, YouTube returns player JS at a versioned URL
        val playerUrl = "https://www.youtube.com/s/player/default/player_ias.vflset/en_US/base.js"
        val processedFormats =
            cipherService.processFormats(
                playerUrl = playerUrl,
                formats = allFormats,
            )

        val audioFormat =
            processedFormats
                .filter { it.isAudio }
                .sortedByDescending { it.bitrate }
                .firstOrNull { it.mimeType.contains("audio/webm") }
                ?: processedFormats.filter { it.isAudio }.maxByOrNull { it.bitrate }

        val resolvedUrl = audioFormat?.url
        YtLogger.d(
            TAG,
            "getStreamUrl legacy success videoId=$videoId hasUrl=${resolvedUrl != null} elapsed=${kotlin.time.Clock.System
                .now()
                .toEpochMilliseconds() - startTime}ms",
        )
        return resolvedUrl
    }

    suspend fun getSongPlayerInformation(videoId: String): SongPlayerInformation? =
        try {
            val response = innerTube.player(YouTubeClient.WEB, videoId).body<PlayerResponse>()
            val details = response.videoDetails ?: return null
            SongPlayerInformation(
                title = details.title?.takeIf { it.isNotBlank() },
                artist = details.author?.takeIf { it.isNotBlank() },
                thumbnail = details.thumbnail?.thumbnails?.lastOrNull()?.url,
                durationSeconds = details.lengthSeconds?.toLongOrNull(),
                viewCount = details.viewCount?.toLongOrNull(),
            )
        } catch (_: Exception) {
            null
        }

    suspend fun getSongWatchInformation(videoId: String): SongWatchInformation? =
        try {
            val response = innerTube.next(YouTubeClient.WEB, videoId = videoId).body<JsonObject>()
            val secondaryInfo = response.findFirstObject("videoSecondaryInfoRenderer")
            val owner = secondaryInfo?.get("owner").asObject()?.get("videoOwnerRenderer").asObject()
            val likeEntity = response.findFirstObject("likeCountEntity")
            val viewEntity = response.findFirstObject("viewCountEntity")

            SongWatchInformation(
                artist = owner?.get("title").asObject().runText()?.takeIf { it.isNotBlank() },
                subscriberCount = owner?.get("subscriberCountText").asObject().runText().cleanSubscriberCount(),
                likeCount =
                    likeEntity?.longValue("likeCountIfIndifferentNumber")
                        ?: likeEntity?.longValue("likeCountIfLikedNumber")
                        ?: likeEntity?.get("expandedLikeCountIfIndifferent").textContent().parseIntegerCount()
                        ?: likeEntity?.get("expandedLikeCountIfLiked").textContent().parseIntegerCount(),
                viewCount =
                    viewEntity?.longValue("viewCountNumber")
                        ?: viewEntity?.get("unlabeledViewCountValue").textContent().parseIntegerCount(),
                description =
                    secondaryInfo
                        ?.get("attributedDescription")
                        .asObject()
                        ?.get("content")
                        .primitiveText()
                        ?.takeIf { it.isNotBlank() }
                        ?: secondaryInfo?.get("description").asObject().runText()?.takeIf { it.isNotBlank() },
            )
        } catch (_: Exception) {
            null
        }

    suspend fun getSongVoteInformation(videoId: String): SongVoteInformation? =
        try {
            val response =
                innerTube.httpClient.get("https://returnyoutubedislikeapi.com/votes") {
                    parameter("videoId", videoId)
                }.bodyAsText()
            val json = Json.parseToJsonElement(response).jsonObject
            SongVoteInformation(
                likeCount = json.longValue("likes"),
                dislikeCount = json.longValue("dislikes"),
                viewCount = json.longValue("viewCount"),
            )
        } catch (_: Exception) {
            null
        }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
        provider: LyricsProvider = LyricsProvider.AUTO,
    ): LyricsWithProvider {
        val durationMs = duration ?: 0L
        val durationSec = durationMs / 1000
        return when (provider) {
            LyricsProvider.BETTERLYRICS -> {
                LyricsWithProvider(betterLyricsProvider.getLyrics(title, artist, duration, album), "BetterLyrics")
            }

            LyricsProvider.UNISON -> {
                LyricsWithProvider(unisonLyricsProvider.getLyrics(title, artist, duration, album, videoId), "Unison")
            }

            LyricsProvider.SIMPMUSIC -> {
                LyricsWithProvider(videoId?.let { simpMusicProvider.getLyrics(it, duration) }, "SimpMusic")
            }

            LyricsProvider.LRCLIB -> {
                LyricsWithProvider(lyricsProvider.getLyrics(title, artist, duration, album), "LrcLib")
            }

            LyricsProvider.KUGOU -> {
                LyricsWithProvider(kuGouLyricsProvider.getLyrics(title, artist, durationSec.toInt(), album), "KuGou")
            }

            LyricsProvider.PAXSENIX -> {
                LyricsWithProvider(paxsenixLyricsProvider.getLyrics(title, artist, duration, album), "Paxsenix")
            }

            LyricsProvider.YOUTUBESUBTITLE -> {
                LyricsWithProvider(
                    videoId?.let { youtubeSubtitleLyricsProvider.getLyrics(it).getOrNull() },
                    "YouTube Subtitle",
                )
            }

            LyricsProvider.LYRICSPLUS -> {
                LyricsWithProvider(lyricsPlusProvider.getLyrics(title, artist, duration, videoId), "LyricsPlus")
            }

            LyricsProvider.YOUTUBE -> {
                LyricsWithProvider(videoId?.let { youtubeLyricsProvider.getLyrics(it) }, "YouTube Music")
            }

            LyricsProvider.AUTO -> {
                // Priority: BetterLyrics -> Unison -> LrcLib -> KuGou -> Paxsenix -> LyricsPlus -> YouTube Subtitle -> YouTube
                betterLyricsProvider
                    .getLyrics(title, artist, duration, album)
                    ?.let { return LyricsWithProvider(it, "BetterLyrics") }
                unisonLyricsProvider
                    .getLyrics(title, artist, duration, album, videoId)
                    ?.let { return LyricsWithProvider(it, "Unison") }
                lyricsProvider
                    .getLyrics(title, artist, duration, album)
                    ?.let { return LyricsWithProvider(it, "LrcLib") }
                kuGouLyricsProvider
                    .getLyrics(title, artist, durationSec.toInt(), album)
                    ?.let { return LyricsWithProvider(it, "KuGou") }
                paxsenixLyricsProvider
                    .getLyrics(title, artist, duration, album)
                    ?.let { return LyricsWithProvider(it, "Paxsenix") }
                lyricsPlusProvider
                    .getLyrics(title, artist, duration, videoId)
                    ?.let { return LyricsWithProvider(it, "LyricsPlus") }
                videoId
                    ?.let { youtubeSubtitleLyricsProvider.getLyrics(it).getOrNull() }
                    ?.let { return LyricsWithProvider(it, "YouTube Subtitle") }
                LyricsWithProvider(videoId?.let { youtubeLyricsProvider.getLyrics(it) }, "YouTube Music")
            }
        }
    }

    suspend fun translateLyricsLines(
        lines: List<String>,
        provider: String,
        targetLanguage: String,
        mode: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String = "",
        deepLApiKey: String = "",
        deepLFormality: String = "default",
    ): Result<List<String>> {
        val nonNullLines = lines.map { it.trimEnd() }
        if (nonNullLines.isEmpty() || nonNullLines.all { it.isBlank() }) {
            return Result.failure(IllegalArgumentException("No lyrics to translate"))
        }
        return if (provider.equals("DeepL", ignoreCase = true)) {
            translateWithDeepL(nonNullLines, targetLanguage, deepLApiKey, deepLFormality)
        } else {
            translateWithAiProvider(
                lines = nonNullLines,
                provider = provider,
                targetLanguage = languageName(targetLanguage),
                mode = mode,
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model,
                systemPrompt = systemPrompt,
            )
        }
    }

    suspend fun shouldTranslateLyrics(
        lines: List<String>,
        provider: String,
        targetLanguage: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String = "",
    ): Result<Boolean> {
        if (provider.equals("DeepL", ignoreCase = true)) return Result.success(true)
        val nonBlank = lines.map { it.trim() }.filter { it.isNotBlank() }
        if (nonBlank.isEmpty()) return Result.success(false)
        return try {
            val sample = nonBlank.take(32).joinToString("\n").take(4000)
            val target = languageName(targetLanguage)
            val prompt =
                "Determine whether these lyrics need translation to $target. " +
                    "Return true only when the dominant lyric language is not $target. " +
                    "Ignore names, short interjections, and repeated hooks that are already in $target.\n\n$sample"
            val schema = detectionSchema()
            val content = requestStructuredAi(
                provider = provider,
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model.ifBlank { "google/gemini-2.5-flash-lite" },
                systemPrompt = systemPrompt.takeIf { it.isNotBlank() }
                    ?: "You are a fast language detector. Return only the requested JSON object.",
                userPrompt = prompt,
                schemaName = "lyrics_language_detection",
                schema = schema,
                maxTokens = 256,
                temperature = 0.0,
            ).getOrThrow()
            val json = parseJsonObjectPayload(content) ?: return Result.failure(IllegalStateException("AI detector did not return JSON"))
            Result.success(
                json["needs_translation"]?.jsonPrimitive?.booleanOrNull
                    ?: json["same_language"]?.jsonPrimitive?.booleanOrNull?.not()
                    ?: true,
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun translateWithAiProvider(
        lines: List<String>,
        provider: String,
        targetLanguage: String,
        mode: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
    ): Result<List<String>> =
        try {
            if (apiKey.isBlank()) return Result.failure<List<String>>(IllegalArgumentException("AI API key is required"))
            val lineCount = lines.size
            val effectiveSystemPrompt =
                systemPrompt.takeIf { it.isNotBlank() }
                    ?: defaultLyricsSystemPrompt(lineCount)
            val inputJson = JsonArray(lines.map { JsonPrimitive(it) }).toString()
            val userPrompt =
                when (mode) {
                    "Transcribed" ->
                        "Transliterate the `lines` JSON array phonetically into $targetLanguage script. Do not translate meaning. Return exactly $lineCount output lines.\n\n{\"lines\":$inputJson}"
                    "Romanized" ->
                        "Romanize the `lines` JSON array into simple ASCII Latin script. Do not translate meaning. Return exactly $lineCount output lines.\n\n{\"lines\":$inputJson}"
                    else ->
                        "Translate the `lines` JSON array to $targetLanguage for synced song lyrics. Keep line order, repeated hooks, names, punctuation, and empty lines. Return exactly $lineCount output lines.\n\n{\"lines\":$inputJson}"
                }
            val content = requestStructuredAi(
                provider = provider,
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model,
                systemPrompt = effectiveSystemPrompt.replace("{lineCount}", lineCount.toString()),
                userPrompt = userPrompt,
                schemaName = "lyrics_translation",
                schema = lyricsLinesSchema(),
                maxTokens = (lineCount * 128 + 2048).coerceAtLeast(768),
                temperature = 0.1,
            ).getOrThrow()
            val parsed = parseJsonLinePayload(content, lineCount)
            if (parsed != null) Result.success(parsed) else Result.failure(IllegalStateException("AI response did not contain structured lyric lines"))
        } catch (e: Exception) {
            Result.failure(e)
        }

    private suspend fun requestStructuredAi(
        provider: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        schemaName: String,
        schema: JsonObject,
        maxTokens: Int,
        temperature: Double,
    ): Result<String> =
        when (aiProviderType(provider, baseUrl)) {
            AiProviderType.ANTHROPIC_COMPATIBLE -> requestAnthropicCompatible(apiKey, baseUrl, model, systemPrompt, userPrompt, schemaName, schema, maxTokens, temperature)
            AiProviderType.GEMINI_COMPATIBLE -> requestGeminiCompatible(apiKey, baseUrl, model, systemPrompt, userPrompt, schema, maxTokens, temperature)
            AiProviderType.OPENAI_COMPATIBLE -> requestOpenAiCompatible(provider, apiKey, baseUrl, model, systemPrompt, userPrompt, schemaName, schema, maxTokens, temperature)
        }

    private suspend fun requestOpenAiCompatible(
        provider: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        schemaName: String,
        schema: JsonObject,
        maxTokens: Int,
        temperature: Double,
    ): Result<String> {
        fun body(useStructuredOutput: Boolean) = buildJsonObject {
            if (model.isNotBlank()) put("model", JsonPrimitive(model))
            put("messages", JsonArray(listOf(
                buildJsonObject { put("role", JsonPrimitive("system")); put("content", JsonPrimitive(systemPrompt)) },
                buildJsonObject { put("role", JsonPrimitive("user")); put("content", JsonPrimitive(userPrompt)) },
            )))
            put("temperature", JsonPrimitive(temperature))
            put("max_tokens", JsonPrimitive(maxTokens))
            if (provider.equals("OpenRouter", ignoreCase = true) || baseUrl.contains("openrouter.ai")) {
                put("reasoning", buildJsonObject { put("exclude", JsonPrimitive(true)) })
            }
            if (useStructuredOutput) put("response_format", openAiResponseFormat(schemaName, schema))
        }

        return requestWithStructuredFallback(
            url = baseUrl.ifBlank { "https://openrouter.ai/api/v1/chat/completions" },
            structuredBody = body(true),
            fallbackBody = body(false),
            parse = ::extractOpenAiContent,
            applyHeaders = {
                header("Authorization", "Bearer ${apiKey.trim()}")
                header("HTTP-Referer", "https://github.com/MetrolistGroup/Metrolist")
                header("X-Title", "Metrolist")
            },
        )
    }

    private suspend fun requestAnthropicCompatible(
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        schemaName: String,
        schema: JsonObject,
        maxTokens: Int,
        temperature: Double,
    ): Result<String> {
        val toolName = "return_$schemaName"
        val body = buildJsonObject {
            put("model", JsonPrimitive(model.ifBlank { "claude-3-5-haiku-latest" }))
            put("max_tokens", JsonPrimitive(maxTokens))
            put("temperature", JsonPrimitive(temperature))
            put("system", JsonPrimitive(systemPrompt))
            put("messages", JsonArray(listOf(buildJsonObject {
                put("role", JsonPrimitive("user"))
                put("content", JsonPrimitive(userPrompt))
            })))
            put("tools", JsonArray(listOf(buildJsonObject {
                put("name", JsonPrimitive(toolName))
                put("description", JsonPrimitive("Return the structured lyrics result."))
                put("input_schema", schema)
            })))
            put("tool_choice", buildJsonObject {
                put("type", JsonPrimitive("tool"))
                put("name", JsonPrimitive(toolName))
            })
        }
        val response = innerTube.httpClient.post(baseUrl.ifBlank { "https://api.anthropic.com/v1/messages" }) {
            contentType(ContentType.Application.Json)
            header("x-api-key", apiKey.trim())
            header("anthropic-version", "2023-06-01")
            setBody(body)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) return Result.failure(IllegalStateException("AI request failed (${response.status.value}): ${text.take(200)}"))
        return extractAnthropicContent(text)?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Anthropic response did not contain structured output"))
    }

    private suspend fun requestGeminiCompatible(
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        schema: JsonObject,
        maxTokens: Int,
        temperature: Double,
    ): Result<String> {
        val effectiveModel = model.ifBlank { "gemini-2.5-flash-lite" }
        val url = baseUrl.ifBlank { "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent" }.replace("{model}", effectiveModel)
        val body = buildJsonObject {
            put("contents", JsonArray(listOf(buildJsonObject {
                put("role", JsonPrimitive("user"))
                put("parts", JsonArray(listOf(buildJsonObject { put("text", JsonPrimitive("$systemPrompt\n\n$userPrompt")) })))
            })))
            put("generationConfig", buildJsonObject {
                put("temperature", JsonPrimitive(temperature))
                put("maxOutputTokens", JsonPrimitive(maxTokens))
                put("responseMimeType", JsonPrimitive("application/json"))
                put("responseSchema", geminiSchema(schema))
            })
        }
        val response = innerTube.httpClient.post(url) {
            contentType(ContentType.Application.Json)
            if (!url.contains("key=")) header("x-goog-api-key", apiKey.trim())
            setBody(body)
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) return Result.failure(IllegalStateException("AI request failed (${response.status.value}): ${text.take(200)}"))
        return extractGeminiContent(text)?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Gemini response did not contain structured output"))
    }

    private suspend fun requestWithStructuredFallback(
        url: String,
        structuredBody: JsonObject,
        fallbackBody: JsonObject,
        parse: (String) -> String?,
        applyHeaders: io.ktor.client.request.HttpRequestBuilder.() -> Unit,
    ): Result<String> {
        var lastError: Throwable? = null
        listOf(structuredBody, fallbackBody).forEachIndexed { bodyIndex, body ->
            repeat(3) { attempt ->
                val response = innerTube.httpClient.post(url) {
                    contentType(ContentType.Application.Json)
                    applyHeaders()
                    setBody(body)
                }
                val responseText = response.bodyAsText()
                if (!response.status.isSuccess()) {
                    lastError = IllegalStateException("AI request failed (${response.status.value}): ${responseText.take(200)}")
                    if (bodyIndex == 0 && response.status.value in 400..499) return@forEachIndexed
                    if (response.status.value >= 500 && attempt < 2) {
                        kotlinx.coroutines.delay(1000L * (attempt + 1))
                        return@repeat
                    }
                    return Result.failure(lastError ?: IllegalStateException("AI request failed"))
                }
                val content = parse(responseText)
                if (content != null) return Result.success(content)
                lastError = IllegalStateException("AI response did not contain content")
            }
        }
        return Result.failure(lastError ?: IllegalStateException("AI request failed"))
    }

    private suspend fun translateWithDeepL(
        lines: List<String>,
        targetLanguage: String,
        apiKey: String,
        formality: String,
    ): Result<List<String>> =
        try {
            if (apiKey.isBlank()) return Result.failure(IllegalArgumentException("DeepL API key is required"))
            val language =
                when (targetLanguage.lowercase()) {
                    "zh", "zh-cn", "zh-hans", "zh-tw", "zh-hant" -> "ZH"
                    "en" -> "EN-US"
                    "pt" -> "PT-PT"
                    else -> targetLanguage.uppercase().take(2)
                }
            val body =
                buildJsonObject {
                    put("text", JsonArray(lines.map { JsonPrimitive(it) }))
                    put("target_lang", JsonPrimitive(language))
                    put("preserve_formatting", JsonPrimitive(true))
                    if (formality != "default") put("formality", JsonPrimitive(formality))
                }
            val endpoint = if (apiKey.endsWith(":fx")) "https://api-free.deepl.com/v2/translate" else "https://api.deepl.com/v2/translate"
            val response =
                innerTube.httpClient.post(endpoint) {
                    contentType(ContentType.Application.Json)
                    header("Authorization", "DeepL-Auth-Key ${apiKey.trim()}")
                    setBody(body)
                }
            val responseText = response.bodyAsText()
            if (!response.status.isSuccess()) {
                return Result.failure(IllegalStateException("DeepL translation failed (${response.status.value}): ${responseText.take(200)}"))
            }
            val json = Json.parseToJsonElement(responseText).jsonObject
            val translated =
                json["translations"]
                    ?.jsonArray
                    ?.map { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                    .orEmpty()
            Result.success(normalizeLineCount(translated, lines.size))
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun extractOpenAiContent(responseText: String): String? =
        runCatching {
            val message = Json.parseToJsonElement(responseText).jsonObject["choices"]
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("message")
                ?.jsonObject
                ?: return null
            message["content"]?.jsonPrimitive?.contentOrNull?.trim()
                ?: message["tool_calls"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("function")
                    ?.jsonObject
                    ?.get("arguments")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()
        }.getOrNull()

    private fun extractAnthropicContent(responseText: String): String? =
        runCatching {
            val content = Json.parseToJsonElement(responseText).jsonObject["content"]?.jsonArray ?: return null
            content.firstNotNullOfOrNull { part ->
                val obj = part.jsonObject
                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                    "tool_use" -> obj["input"]?.toString()
                    "text" -> obj["text"]?.jsonPrimitive?.contentOrNull
                    else -> null
                }
            }?.trim()
        }.getOrNull()

    private fun extractGeminiContent(responseText: String): String? =
        runCatching {
            Json.parseToJsonElement(responseText).jsonObject["candidates"]
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("parts")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.trim()
        }.getOrNull()

    private fun parseJsonObjectPayload(content: String): JsonObject? {
        val cleaned = content.replace("```json", "").replace("```", "").trim()
        val candidates = buildList {
            add(cleaned)
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) add(cleaned.substring(start, end + 1))
        }
        for (candidate in candidates) {
            val parsed = runCatching { Json.parseToJsonElement(candidate).jsonObject }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseJsonLinePayload(
        content: String,
        expectedLines: Int,
    ): List<String>? {
        val json = parseJsonObjectPayload(content)
        val lines = json?.get("lines")?.jsonArray?.map { it.jsonPrimitive.contentOrNull.orEmpty() }
        if (lines != null) return normalizeLineCount(lines, expectedLines)
        return parseJsonLineArray(content, expectedLines)
    }

    private fun parseJsonLineArray(
        content: String,
        expectedLines: Int,
    ): List<String>? {
        val cleaned = content.replace("```json", "").replace("```", "").trim()
        val candidates = buildList {
            add(cleaned)
            val start = cleaned.indexOf('[')
            val end = cleaned.lastIndexOf(']')
            if (start >= 0 && end > start) add(cleaned.substring(start, end + 1))
        }
        for (candidate in candidates) {
            val parsed = runCatching {
                Json.parseToJsonElement(candidate).jsonArray.map { it.jsonPrimitive.contentOrNull.orEmpty() }
            }.getOrNull()
            if (parsed != null) return normalizeLineCount(parsed, expectedLines)
        }
        return null
    }

    private fun openAiResponseFormat(name: String, schema: JsonObject): JsonObject =
        buildJsonObject {
            put("type", JsonPrimitive("json_schema"))
            put("json_schema", buildJsonObject {
                put("name", JsonPrimitive(name))
                put("strict", JsonPrimitive(true))
                put("schema", schema)
            })
        }

    private fun lyricsLinesSchema(): JsonObject =
        buildJsonObject {
            put("type", JsonPrimitive("object"))
            put("properties", buildJsonObject {
                put("lines", buildJsonObject {
                    put("type", JsonPrimitive("array"))
                    put("items", buildJsonObject { put("type", JsonPrimitive("string")) })
                })
            })
            put("required", JsonArray(listOf(JsonPrimitive("lines"))))
            put("additionalProperties", JsonPrimitive(false))
        }

    private fun detectionSchema(): JsonObject =
        buildJsonObject {
            put("type", JsonPrimitive("object"))
            put("properties", buildJsonObject {
                put("needs_translation", buildJsonObject { put("type", JsonPrimitive("boolean")) })
                put("detected_language", buildJsonObject { put("type", JsonPrimitive("string")) })
            })
            put("required", JsonArray(listOf(JsonPrimitive("needs_translation"), JsonPrimitive("detected_language"))))
            put("additionalProperties", JsonPrimitive(false))
        }

    private fun geminiSchema(schema: JsonObject): JsonObject =
        buildJsonObject {
            schema.forEach { (key, value) ->
                put(key, if (key == "type") JsonPrimitive(value.jsonPrimitive.content.uppercase()) else value.toGeminiSchemaValue())
            }
        }

    private fun JsonElement.toGeminiSchemaValue(): JsonElement =
        when (this) {
            is JsonObject -> geminiSchema(this)
            is JsonArray -> JsonArray(map { it.toGeminiSchemaValue() })
            is JsonPrimitive -> if (isString && contentOrNull in setOf("object", "array", "string", "boolean", "number", "integer")) {
                JsonPrimitive(content.uppercase())
            } else {
                this
            }
        }

    private fun aiProviderType(provider: String, baseUrl: String): AiProviderType =
        when {
            provider.contains("anthropic", ignoreCase = true) || baseUrl.contains("anthropic.com") -> AiProviderType.ANTHROPIC_COMPATIBLE
            provider.contains("gemini", ignoreCase = true) && !baseUrl.contains("/openai/") -> AiProviderType.GEMINI_COMPATIBLE
            baseUrl.contains("generativelanguage.googleapis.com") && !baseUrl.contains("/openai/") -> AiProviderType.GEMINI_COMPATIBLE
            else -> AiProviderType.OPENAI_COMPATIBLE
        }

    private fun defaultLyricsSystemPrompt(lineCount: Int): String =
        "You are a lyrics localization engine. Return only JSON that matches the provided schema. " +
            "Do not explain, think aloud, use markdown, merge lines, split lines, or add notes. " +
            "Return exactly $lineCount strings in `lines`, preserving input line order. Empty input lines must stay empty. " +
            "Make translations natural for music listening while staying faithful to meaning, tense, names, punctuation, and repeated hooks. " +
            "If a line is already in the target language or is untranslatable, keep it concise instead of inventing text."

    private fun normalizeLineCount(
        lines: List<String>,
        expectedLines: Int,
    ): List<String> =
        when {
            lines.size == expectedLines -> lines
            lines.size > expectedLines -> lines.take(expectedLines)
            else -> lines + List(expectedLines - lines.size) { "" }
        }

    private fun languageName(code: String): String =
        when (code.lowercase()) {
            "en" -> "English"
            "es" -> "Spanish"
            "fr" -> "French"
            "de" -> "German"
            "it" -> "Italian"
            "pt" -> "Portuguese"
            "ru" -> "Russian"
            "ja" -> "Japanese"
            "ko" -> "Korean"
            "zh" -> "Chinese"
            "ar" -> "Arabic"
            "hi" -> "Hindi"
            "bn" -> "Bengali"
            "pa" -> "Punjabi"
            "tr" -> "Turkish"
            "vi" -> "Vietnamese"
            "th" -> "Thai"
            "id" -> "Indonesian"
            "pl" -> "Polish"
            "nl" -> "Dutch"
            "sv" -> "Swedish"
            "uk" -> "Ukrainian"
            else -> code
        }

    suspend fun likeVideo(videoId: String) {
        try {
            innerTube.likeVideo(YouTubeClient.WEB_REMIX, videoId)
        } catch (_: Exception) {
        }
    }

    suspend fun dislikeVideo(videoId: String) {
        try {
            innerTube.dislikeVideo(YouTubeClient.WEB_REMIX, videoId)
        } catch (_: Exception) {
        }
    }

    suspend fun unlikeVideo(videoId: String) {
        try {
            innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, videoId)
        } catch (_: Exception) {
        }
    }

    fun isYouTubeHistoryAvailable(): Boolean = innerTube.hasSapCookieAuth()

    suspend fun uploadSong(
        fileName: String,
        bytes: ByteArray,
    ): UploadSongResult =
        try {
            if (!innerTube.hasSapCookieAuth()) {
                return UploadSongResult(false, "Sign in to YouTube Music before uploading songs.")
            }
            val extension = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
            if (extension !in SUPPORTED_UPLOAD_EXTENSIONS) {
                return UploadSongResult(false, "Unsupported file type. Use mp3, m4a, wma, flac, or ogg.")
            }
            if (bytes.isEmpty()) return UploadSongResult(false, "The selected file is empty.")
            if (bytes.size >= MAX_UPLOAD_BYTES) return UploadSongResult(false, "YouTube Music uploads must be smaller than 300 MB.")

            val response = innerTube.uploadSong(fileName, bytes)
            if (response.status.value in 200..299) {
                UploadSongResult(true)
            } else {
                UploadSongResult(false, "Upload failed (${response.status.value}): ${response.bodyAsText().take(200)}")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "uploadSong failed: ${e.message}", e)
            UploadSongResult(false, e.message ?: "Upload failed.")
        }

    fun isHistorySyncEnabled(): Boolean =
        isYouTubeHistoryAvailable() && Settings.shared.ytmSync && !Settings.shared.pauseListenHistory

    suspend fun getHistory(): List<YouTubeHistoryEntry> =
        try {
            if (!isHistorySyncEnabled()) return emptyList()
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "FEmusic_history",
                        setLogin = true,
                    ).body<BrowseResponse>()
            parseHistoryResponse(response)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun removeHistoryItems(feedbackTokens: List<String>) {
        val tokens = feedbackTokens.filter { it.isNotBlank() }
        if (tokens.isEmpty() || !isYouTubeHistoryAvailable()) return
        innerTube.feedback(YouTubeClient.WEB_REMIX, tokens)
    }

    suspend fun getPlaybackTrackingUrl(
        videoId: String,
        playlistId: String? = null,
    ): String? =
        try {
            val response =
                innerTube
                    .player(
                        client = YouTubeClient.WEB_REMIX,
                        videoId = videoId,
                        playlistId = playlistId,
                    ).body<PlayerResponse>()
            response.playbackTracking?.videostatsPlaybackUrl?.baseUrl
        } catch (_: Exception) {
            null
        }

    suspend fun registerPlayback(
        playbackTrackingUrl: String,
        playlistId: String? = null,
    ) {
        if (!isHistorySyncEnabled()) return
        val playbackUrl =
            playbackTrackingUrl.replace(
                "https://music.youtube.com/api/stats",
                "https://s.youtube.com/api/stats",
            )
        innerTube.registerPlayback(
            YouTubeClient.WEB_REMIX,
            playbackUrl,
            generateCpn(),
            playlistId,
        )
    }

    private fun generateCpn(): String {
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
        return buildString(16) {
            repeat(16) {
                append(
                    chars[
                        kotlin.random.Random
                            .nextInt(chars.length),
                    ],
                )
            }
        }
    }

    suspend fun getUserPlaylists(): List<PlaylistItem> =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "FEmusic_liked_playlists",
                        setLogin = true,
                    ).body<BrowseResponse>()
            parseBrowseResponse(response)
                .sections.values
                .flatten()
                .filterIsInstance<PlaylistItem>()
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun addToPlaylist(
        playlistId: String,
        videoId: String,
    ) {
        try {
            runQueuedPlaylistEdit {
                innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, playlistId, videoId)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun movePlaylistSong(
        playlistId: String,
        setVideoId: String,
        successorSetVideoId: String?,
    ) {
        try {
            runQueuedPlaylistEdit {
                innerTube.movePlaylistSong(YouTubeClient.WEB_REMIX, playlistId, setVideoId, successorSetVideoId)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun removePlaylistSong(
        playlistId: String,
        setVideoId: String,
        videoId: String,
    ) {
        try {
            runQueuedPlaylistEdit {
                innerTube.removePlaylistSong(YouTubeClient.WEB_REMIX, playlistId, setVideoId, videoId)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun likeSong(videoId: String) {
        try {
            innerTube.likeVideo(YouTubeClient.WEB_REMIX, videoId)
        } catch (_: Exception) {
        }
    }

    suspend fun unlikeSong(videoId: String) {
        try {
            innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, videoId)
        } catch (_: Exception) {
        }
    }

    suspend fun startRadio(videoId: String): List<SongItem> =
        try {
            val response =
                innerTube
                    .next(
                        YouTubeClient.WEB_REMIX,
                        videoId = videoId,
                        playlistId = "RDAMVM$videoId",
                    ).body<JsonObject>()
            parseRadioResponse(response)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun startArtistRadio(channelId: String): List<SongItem> =
        try {
            val response =
                innerTube
                    .next(
                        YouTubeClient.WEB_REMIX,
                        playlistId = "RDAMCH$channelId",
                    ).body<JsonObject>()
            parseRadioResponse(response)
        } catch (_: Exception) {
            emptyList()
        }

    /** Fetches album metadata for a single videoId via the /next endpoint.
     *  Songs from homepage carousels and artist pages often have album = null;
     *  this call fills it in without requiring a full album page browse. */
    suspend fun getSongAlbum(videoId: String): AlbumTiny? {
        return try {
            val response =
                innerTube
                    .next(
                        YouTubeClient.WEB_REMIX,
                        videoId = videoId,
                    ).body<JsonObject>()

            val contents =
                response["contents"]
                    ?.jsonObject
                    ?.get("singleColumnMusicWatchNextResultsRenderer")
                    ?.jsonObject
                    ?.get("tabbedRenderer")
                    ?.jsonObject
                    ?.get("watchNextTabbedResultsRenderer")
                    ?.jsonObject
                    ?.get("tabs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("tabRenderer")
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("musicQueueRenderer")
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("playlistPanelRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray

            val renderer =
                contents
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("playlistPanelVideoRenderer")
                    ?.jsonObject ?: return null

            // Verify the response is actually for this song
            if (renderer["videoId"]?.jsonPrimitive?.contentOrNull != videoId) return null

            // longBylineText.runs contains artist(s) and album, each with a browseId
            val runs = renderer["longBylineText"]?.jsonObject?.get("runs")?.jsonArray
            runs?.forEach { run ->
                val text = run.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                val browseId =
                    run.jsonObject["navigationEndpoint"]
                        ?.jsonObject
                        ?.get("browseEndpoint")
                        ?.jsonObject
                        ?.get("browseId")
                        ?.jsonPrimitive
                        ?.contentOrNull
                if (browseId != null &&
                    (browseId.startsWith("MPREb") || browseId.contains("release_detail"))
                ) {
                    return AlbumTiny(browseId, text)
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun subscribeChannel(
        channelId: String,
        subscribe: Boolean,
    ): Boolean =
        try {
            if (subscribe) {
                innerTube.subscribeChannel(YouTubeClient.WEB_REMIX, channelId)
            } else {
                innerTube.unsubscribeChannel(YouTubeClient.WEB_REMIX, channelId)
            }
            true
        } catch (_: Exception) {
            false
        }

    private fun parseRadioResponse(response: JsonObject): List<SongItem> {
        val items = mutableListOf<SongItem>()
        // Try tabbedRenderer.watchNextTabbedResultsRenderer path
        val tabs =
            response["contents"]
                ?.jsonObject
                ?.get("singleColumnMusicWatchNextResultsRenderer")
                ?.jsonObject
                ?.get("tabbedRenderer")
                ?.jsonObject
                ?.get("watchNextTabbedResultsRenderer")
                ?.jsonObject
                ?.get("tabs")
                ?.jsonArray

        // Queue tab (first tab) contains the playlist items
        val queueContents =
            tabs
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("tabRenderer")
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("musicQueueRenderer")
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("playlistPanelRenderer")
                ?.jsonObject
                ?.get("contents")
                ?.jsonArray

        queueContents?.forEach { item ->
            val renderer = item.jsonObject["playlistPanelVideoRenderer"]?.jsonObject ?: return@forEach
            val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val title =
                renderer["title"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull ?: return@forEach
            val thumbnail =
                renderer["thumbnail"]
                    ?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
            val longBylineRuns =
                renderer["longBylineText"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
            val artists = mutableListOf<ArtistTiny>()
            var album: AlbumTiny? = null
            if (longBylineRuns != null) {
                for (run in longBylineRuns) {
                    val text = run.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: continue
                    val browseId = run.jsonObject["navigationEndpoint"]
                        ?.jsonObject
                        ?.get("browseEndpoint")
                        ?.jsonObject
                        ?.get("browseId")
                        ?.jsonPrimitive
                        ?.contentOrNull ?: continue
                    if (browseId.startsWith("UC")) {
                        artists.add(ArtistTiny(browseId, text))
                    } else if (browseId.startsWith("MPREb") || browseId.contains("release_detail")) {
                        album = AlbumTiny(browseId, text)
                    }
                }
            }
            if (artists.isEmpty()) {
                renderer["shortBylineText"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.mapNotNull { run ->
                        val text = run.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val artistId =
                            run.jsonObject["navigationEndpoint"]
                                ?.jsonObject
                                ?.get("browseEndpoint")
                                ?.jsonObject
                                ?.get("browseId")
                                ?.jsonPrimitive
                                ?.contentOrNull
                        ArtistTiny(artistId, text)
                    }?.let { artists.addAll(it) }
            }
            val durationText =
                renderer["lengthText"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
            val durationSec =
                durationText?.split(":")?.mapNotNull { it.trim().toLongOrNull() }?.let { parts ->
                    when (parts.size) {
                        2 -> parts[0] * 60 + parts[1]
                        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                        else -> null
                    }
                }
            items.add(
                SongItem(
                    id = videoId,
                    title = title,
                    thumbnail = thumbnail,
                    artists = artists,
                    album = album,
                    duration = durationSec,
                    isExplicit = renderer.hasExplicitBadge(),
                ),
            )
        }
        return items
    }

    suspend fun fetchArtistThumbnail(browseId: String): String? =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        setLogin = true,
                    ).body<BrowseResponse>()
            val header = response.header
            val h =
                header?.musicImmersiveHeaderRenderer
                    ?: header?.musicVisualHeaderRenderer
                    ?: header?.musicHeaderRenderer
                    ?: header?.musicDetailHeaderRenderer
            val thumbnail =
                h
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get(
                        "musicThumbnailRenderer",
                    )?.jsonObject
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: h
                        ?.get(
                            "foregroundThumbnail",
                        )?.jsonObject
                        ?.get(
                            "musicThumbnailRenderer",
                        )?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                    ?: h
                        ?.get(
                            "backgroundImage",
                        )?.jsonObject
                        ?.get(
                            "musicThumbnailRenderer",
                        )?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
            thumbnail
        } catch (_: Exception) {
            null
        }

    private data class ParsedBrowse(
        val sections: Map<String, List<YTItem>>,
        val continuation: String?,
        val sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
    )

    private fun parseBrowseResponse(
        response: BrowseResponse,
        browseIds: MutableMap<String, Pair<String?, String?>>? = null,
    ): ParsedBrowse {
        val sections = mutableMapOf<String, List<YTItem>>()
        var continuationToken: String?

        val contents = response.contents

        val sectionList =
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
                ?: contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.get("secondaryContents")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                ?: contents?.sectionListRenderer

        sectionList?.get("contents")?.jsonArray?.forEach { sectionElement ->
            val sectionObj = sectionElement.jsonObject
            if (sectionObj.containsKey("itemSectionRenderer")) {
                val itemSection = sectionObj["itemSectionRenderer"]?.jsonObject
                val sectionTitle = itemSection?.get("header")?.jsonObject?.get("itemSectionTabbedHeaderRenderer")?.jsonObject?.get("title")?.jsonObject?.get("runs")?.jsonArray?.getOrNull(0)?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: ""
                val itemContents = mutableListOf<YTItem>()
                itemSection?.get("contents")?.jsonArray?.forEach { subElement ->
                    val subObj = subElement.jsonObject
                    // Try as shelf first
                    val tempSections = mutableMapOf<String, List<YTItem>>()
                    processShelf(subObj, tempSections, browseIds)
                    if (tempSections.isNotEmpty()) {
                        sections.putAll(tempSections)
                    } else {
                        // Handle direct item renderers
                        val item = parseItem(
                            subObj["musicResponsiveListItemRenderer"]?.jsonObject
                                ?: subObj["musicTwoRowItemRenderer"]?.jsonObject
                                ?: subObj["musicNavigationButtonRenderer"]?.jsonObject
                                ?: subObj
                        )
                        if (item != null) {
                            itemContents.add(item)
                        }
                    }
                }
                if (itemContents.isNotEmpty() && sectionTitle.isNotEmpty()) {
                    sections[sectionTitle] = itemContents
                }
            } else {
                processShelf(sectionObj, sections, browseIds)
            }
        }

        continuationToken =
            sectionList
                ?.get("continuations")
                ?.jsonArray
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("nextContinuationData")
                ?.jsonObject
                ?.get("continuation")
                ?.jsonPrimitive
                ?.contentOrNull

        // Handle musicPlaylistShelfRenderer which is common in playlist responses
        val secondaryContents = contents?.twoColumnBrowseResultsRenderer?.get("secondaryContents")?.jsonObject
        secondaryContents?.get("sectionListRenderer")?.jsonObject?.get("contents")?.jsonArray?.forEach { section ->
            val playlistShelf = section.jsonObject["musicPlaylistShelfRenderer"]?.jsonObject
            if (playlistShelf != null) {
                processShelf(section.jsonObject, sections, browseIds)
                // Extract continuation from continuationItemRenderer in shelf contents
                val shelfContents = playlistShelf["contents"]?.jsonArray
                val lastItem = shelfContents?.lastOrNull()?.jsonObject
                val continuationRenderer = lastItem?.get("continuationItemRenderer")?.jsonObject
                if (continuationRenderer != null) {
                    val token =
                        continuationRenderer["continuationEndpoint"]
                            ?.jsonObject
                            ?.get("continuationCommand")
                            ?.jsonObject
                            ?.get("token")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    if (token != null) {
                        continuationToken = token
                    }
                }
            }
        }

        response.continuationContents?.let { cont ->
            val musicShelf =
                cont.musicShelfContinuation
                    ?: cont.musicPlaylistShelfContinuation
                    ?: cont.gridContinuation
                    ?: cont.sectionListContinuation
                        ?.get("contents")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("musicShelfRenderer")
                        ?.jsonObject

            if (musicShelf != null) {
                val itemsArray = musicShelf["contents"]?.jsonArray ?: musicShelf["items"]?.jsonArray
                val items =
                    itemsArray?.mapNotNull { parseItem(it.jsonObject) }
                        ?: emptyList()
                sections["Continuation"] = items
                continuationToken =
                    musicShelf["continuations"]
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("nextContinuationData")
                        ?.jsonObject
                        ?.get("continuation")
                        ?.jsonPrimitive
                        ?.contentOrNull
            }
        }

        // Handle onResponseReceivedActions (used for playlist continuations)
        response.onResponseReceivedActions?.firstOrNull()?.jsonObject?.let { action ->
            val continuationItems =
                action["appendContinuationItemsAction"]
                    ?.jsonObject
                    ?.get("continuationItems")
                    ?.jsonArray
            if (continuationItems != null) {
                val items =
                    continuationItems.mapNotNull { item ->
                        val renderer = item.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject
                        parseItem(renderer ?: item.jsonObject)
                    }
                if (items.isNotEmpty()) {
                    val existing = sections["Continuation"] ?: emptyList()
                    sections["Continuation"] = existing + items
                }
                // Extract next continuation token from the last item
                val lastItem = continuationItems.lastOrNull()?.jsonObject
                val continuationRenderer = lastItem?.get("continuationItemRenderer")?.jsonObject
                if (continuationRenderer != null) {
                    val token =
                        continuationRenderer["continuationEndpoint"]
                            ?.jsonObject
                            ?.get("continuationCommand")
                            ?.jsonObject
                            ?.get("token")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    if (token != null) {
                        continuationToken = token
                    }
                }
            }
        }

        return ParsedBrowse(sections, continuationToken, browseIds ?: emptyMap())
    }

    private fun parseHistoryResponse(response: BrowseResponse): List<YouTubeHistoryEntry> {
        val sectionContents = response.sectionListRenderer()?.get("contents")?.jsonArray ?: return emptyList()
        return buildList {
            for (section in sectionContents) {
                val shelf = section.jsonObject["musicShelfRenderer"]?.jsonObject ?: continue
                val playedText = shelf.historyShelfTitle().orEmpty()
                val items = shelf["contents"]?.jsonArray ?: continue
                for (item in items) {
                    val renderer =
                        item.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject
                            ?: item.jsonObject["musicTwoRowItemRenderer"]?.jsonObject
                            ?: item.jsonObject
                    val song = parseItem(renderer) as? SongItem ?: continue
                    add(
                        YouTubeHistoryEntry(
                            song = song,
                            playedText = playedText,
                            feedbackToken = renderer.historyFeedbackToken(),
                        ),
                    )
                }
            }
        }
    }

    private fun processShelf(
        shelfObj: JsonObject,
        sections: MutableMap<String, List<YTItem>>,
        browseIds: MutableMap<String, Pair<String?, String?>>? = null,
    ) {
        val shelf =
            shelfObj["musicShelfRenderer"]?.jsonObject
                ?: shelfObj["musicCarouselShelfRenderer"]?.jsonObject
                ?: shelfObj["musicPlaylistShelfRenderer"]?.jsonObject
                ?: shelfObj["gridRenderer"]?.jsonObject
                ?: return

        val title =
            shelf["title"]
                ?.jsonObject
                ?.get("runs")
                ?.jsonArray
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
                ?: shelf["title"]
                    ?.jsonObject
                    ?.get("simpleText")
                    ?.jsonPrimitive
                    ?.contentOrNull
                ?: shelf["header"]
                    ?.jsonObject
                    ?.get(
                        "musicCarouselShelfBasicHeaderRenderer",
                    )?.jsonObject
                    ?.get(
                        "title",
                    )?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                ?: shelf["header"]
                    ?.jsonObject
                    ?.get(
                        "gridHeaderRenderer",
                    )?.jsonObject
                    ?.get(
                        "title",
                    )?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                ?: "Tracks"

        if (browseIds != null) {
            val endpoint = shelf.shelfNavigationEndpoint()
            val browseId = endpoint.browseId()
            val params = endpoint.browseParams()
            if (browseId != null) browseIds[title] = Pair(browseId, params)
        }

        val itemsArray = shelf["contents"]?.jsonArray ?: shelf["items"]?.jsonArray
        val items =
            itemsArray?.mapNotNull { item ->
                val itemObj = item.jsonObject
                parseItem(
                    itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                        ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                        ?: itemObj["musicNavigationButtonRenderer"]?.jsonObject
                        ?: itemObj,
                )
            } ?: emptyList()

        if (items.isNotEmpty()) {
            val existing = sections[title] ?: emptyList()
            sections[title] = existing + items
        }
    }

    private fun parseSearchResponse(response: JsonObject): List<YTItem> {
        val items = mutableListOf<YTItem>()
        val contents =
            response["contents"]
                ?.jsonObject
                ?.get("tabbedSearchResultsRenderer")
                ?.jsonObject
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
                ?: response["contents"]
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray

        contents?.forEach { section ->
            val sectionObj = section.jsonObject

            val cardShelf = sectionObj["musicCardShelfRenderer"]?.jsonObject
            if (cardShelf != null) {
                val cardItem = parseItem(
                    buildJsonObject {
                        cardShelf["title"]?.jsonObject?.let { put("title", it) }
                        val nav = cardShelf["onTap"]?.jsonObject
                            ?: cardShelf["title"]?.jsonObject?.get("runs")?.jsonArray
                                ?.getOrNull(0)?.jsonObject?.get("navigationEndpoint")?.jsonObject
                        if (nav != null) put("navigationEndpoint", nav)
                        cardShelf["thumbnail"]?.jsonObject?.let { put("thumbnail", it) }
                        cardShelf["subtitle"]?.jsonObject?.let { put("subtitle", it) }
                    },
                )
                if (cardItem != null) items.add(cardItem)

                cardShelf["contents"]?.jsonArray?.forEach { item ->
                    val ytItem = parseItem(item.jsonObject)
                    if (ytItem != null) items.add(ytItem)
                }
                return@forEach
            }

            val shelf = sectionObj["musicShelfRenderer"]?.jsonObject
            if (shelf != null) {
                shelf["contents"]?.jsonArray?.forEach { item ->
                    val ytItem = parseItem(item.jsonObject)
                    if (ytItem != null) items.add(ytItem)
                }
            } else {
                val itemSection = sectionObj["itemSectionRenderer"]?.jsonObject
                itemSection?.get("contents")?.jsonArray?.forEach { item ->
                    val itemObj = item.jsonObject
                    val ytItem = parseItem(
                        itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                            ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                            ?: itemObj["musicNavigationButtonRenderer"]?.jsonObject
                            ?: itemObj,
                    )
                    if (ytItem != null) items.add(ytItem)
                }
            }
        }
        return items
    }

    private fun parseItem(item: JsonObject?): YTItem? {
        if (item == null) return null
        return try {
            item["musicResponsiveListItemRenderer"]?.jsonObject?.let { return parseItem(it) }
            item["musicTwoRowItemRenderer"]?.jsonObject?.let { return parseItem(it) }
            item["musicNavigationButtonRenderer"]?.jsonObject?.let { return parseItem(it) }

            fun parseDuration(text: String?): Long? {
                if (text == null) return null
                val parts = text.split(":").mapNotNull { it.toLongOrNull() }
                return when (parts.size) {
                    1 -> parts[0]
                    2 -> parts[0] * 60 + parts[1]
                    3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                    else -> null
                }
            }

            fun extractMetadata(runs: JsonArray?): Triple<List<ArtistTiny>, AlbumTiny?, Long?> {
                val artists = mutableListOf<ArtistTiny>()
                var album: AlbumTiny? = null
                var duration: Long? = null
                val potentialAlbums = mutableListOf<AlbumTiny>()
                val metadataStrings = mutableListOf<String>()

                runs?.forEach { run ->
                    val runObj = run.jsonObject
                    val text = (runObj["text"]?.jsonPrimitive?.contentOrNull ?: "").trim()
                    val nav = runObj["navigationEndpoint"]?.jsonObject
                    val runBrowseId =
                        nav
                            ?.get("browseEndpoint")
                            ?.jsonObject
                            ?.get("browseId")
                            ?.jsonPrimitive
                            ?.contentOrNull

                    if (text == "•" || text == "&" || text == "," || text.isBlank()) return@forEach

                    // Filter out non-artist/album strings
                    val lower = text.lowercase()
                    if (lower == "song" || lower == "video" || lower.contains("views") || lower.contains("likes") ||
                        lower.contains("play count") ||
                        lower.contains("subscribers")
                    ) {
                        return@forEach
                    }

                    if (runBrowseId != null) {
                        if (runBrowseId.startsWith("MPREb") || runBrowseId.contains("release_detail") ||
                            runBrowseId.startsWith("FEmusic_release_detail")
                        ) {
                            album = AlbumTiny(runBrowseId, text)
                        } else if (runBrowseId.startsWith("UC")) {
                            artists.add(ArtistTiny(runBrowseId, text))
                        } else {
                            // Catch-all for linked items that aren't artists
                            potentialAlbums.add(AlbumTiny(runBrowseId, text))
                        }
                    } else {
                        val d = parseDuration(text)
                        if (d != null) {
                            duration = d
                        } else {
                            metadataStrings.add(text)
                        }
                    }
                }

                // If we didn't find an explicit album browseId, use the first potential album
                if (album == null && potentialAlbums.isNotEmpty()) {
                    album = potentialAlbums[0]
                }

                // Heuristic for unlinked metadata
                if (artists.isEmpty() || album == null) {
                    val filtered =
                        metadataStrings.filter { str ->
                            !str.matches(Regex("\\d{4}")) && // Year
                                !str.contains(Regex("\\d+.*", RegexOption.IGNORE_CASE)) // Likely views/likes
                        }

                    if (artists.isEmpty() && filtered.isNotEmpty()) {
                        artists.add(ArtistTiny(null, filtered[0]))
                        if (album == null && filtered.size >= 2) {
                            album = AlbumTiny(null, filtered[1])
                        }
                    } else if (album == null && filtered.isNotEmpty()) {
                        album = AlbumTiny(null, filtered[0])
                    }
                }

                return Triple(artists, album, duration)
            }

            fun subtitleText(runs: JsonArray?): String? =
                runs
                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

            fun JsonObject.isPodcastEpisodeRenderer(): Boolean =
                toString().contains("MUSIC_VIDEO_TYPE_PODCAST_EPISODE") ||
                    toString().contains("MUSIC_PAGE_TYPE_PODCAST_EPISODE_DETAIL_PAGE")

            fun itemFromBrowseEndpoint(
                browseId: String,
                title: String,
                thumbnail: String?,
                pageType: String?,
                params: String?,
                artists: List<ArtistTiny> = emptyList(),
                subtitle: String? = null,
                songCount: String? = null,
            ): YTItem =
                when {
                    pageType.isPodcastPageType() || browseId.startsWith("MPSP") ->
                        PodcastItem(browseId, title, thumbnail, author = subtitle)

                    pageType.isArtistPageType() || browseId.startsWith("UC") ->
                        ArtistItem(browseId, title, thumbnail)

                    pageType.isAlbumPageType() || browseId.startsWith("MPREb") || browseId.contains("release_detail") ->
                        AlbumItem(browseId, title, thumbnail, artists)

                    pageType.isPlaylistPageType() || browseId.isPlaylistBrowseId() ->
                        PlaylistItem(browseId, title, thumbnail, songCount = songCount)

                    else ->
                        BrowseItem(browseId, title, thumbnail, params, subtitle)
                }

            val navigationButtonTitle =
                item["buttonText"]?.jsonObject.runText()
                    ?: item["text"]?.jsonObject.runText()
            val navigationButtonEndpoint =
                item["clickCommand"]?.jsonObject
                    ?: item["navigationEndpoint"]?.jsonObject
            val navigationButtonBrowseId = navigationButtonEndpoint.browseId()
            if (navigationButtonTitle != null && navigationButtonBrowseId != null) {
                return BrowseItem(
                    id = navigationButtonBrowseId,
                    title = navigationButtonTitle,
                    params = navigationButtonEndpoint.browseParams(),
                )
            }

            // Check for musicMultiRowListItemRenderer first (has duration in playbackProgress)
            if (item.containsKey("playbackProgress")) {
                // musicMultiRowListItemRenderer
                val title =
                    item["title"]
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.content
                        ?: item["secondTitle"]
                            ?.jsonObject
                            ?.get(
                                "runs",
                            )?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.content
                        ?: return null

                val videoId =
                    item["onTap"]
                        ?.jsonObject
                        ?.get(
                            "watchEndpoint",
                        )?.jsonObject
                        ?.get("videoId")
                        ?.jsonPrimitive
                        ?.content

                val playlistSetVideoId =
                    item["onTap"]
                        ?.jsonObject
                        ?.get("watchEndpoint")
                        ?.jsonObject
                        ?.get("playlistSetVideoId")
                        ?.jsonPrimitive
                        ?.contentOrNull

                var thumbnail =
                    item["thumbnail"]
                        ?.jsonObject
                        ?.get("musicThumbnailRenderer")
                        ?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get(
                            "thumbnails",
                        )?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.content
                thumbnail = thumbnail?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")

                // Extract duration from playbackProgress
                val durationText =
                    item["playbackProgress"]
                        ?.jsonObject
                        ?.get(
                            "musicPlaybackProgressRenderer",
                        )?.jsonObject
                        ?.get(
                            "durationText",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(1)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.content
                val duration = durationText?.let { parseDuration(it) }

                val artists = mutableListOf<ArtistTiny>()
                item["secondTitle"]?.jsonObject?.get("runs")?.jsonArray?.forEach { run ->
                    val text = run.jsonObject["text"]?.jsonPrimitive?.content
                    val aBrowseId =
                        run.jsonObject["navigationEndpoint"]
                            ?.jsonObject
                            ?.get(
                                "browseEndpoint",
                            )?.jsonObject
                            ?.get("browseId")
                            ?.jsonPrimitive
                            ?.content
                    if (text != null) {
                        artists.add(ArtistTiny(aBrowseId, text, null))
                    }
                }

                if (videoId != null) {
                    if (item.isPodcastEpisodeRenderer()) {
                        return EpisodeItem(videoId, title, thumbnail, artists.firstOrNull(), duration = duration)
                    }
                    return SongItem(videoId, title, thumbnail, artists, null, duration, isExplicit = item.hasExplicitBadge(), playlistSetVideoId = playlistSetVideoId)
                }
            }

            val flexColumns = item["flexColumns"]?.jsonArray
            if (flexColumns != null) {
                // musicResponsiveListItemRenderer
                val titleColumn =
                    flexColumns
                        .getOrNull(0)
                        ?.jsonObject
                        ?.get("musicResponsiveListItemFlexColumnRenderer")
                        ?.jsonObject
                val title =
                    titleColumn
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
                        ?: return null

                val navigationEndpoint = item["navigationEndpoint"]?.jsonObject ?: item["onTap"]?.jsonObject
                val browseId = navigationEndpoint.browseId()
                val browseParams = navigationEndpoint.browseParams()
                val pageType = navigationEndpoint.browsePageType()
                val videoId =
                    item["playlistItemData"]
                        ?.jsonObject
                        ?.get("videoId")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?: navigationEndpoint
                            ?.get("watchEndpoint")
                            ?.jsonObject
                            ?.get("videoId")
                            ?.jsonPrimitive
                            ?.contentOrNull
                        ?: item["overlay"]
                            ?.jsonObject
                            ?.get("musicItemThumbnailOverlayRenderer")
                            ?.jsonObject
                            ?.get("content")
                            ?.jsonObject
                            ?.get("musicPlayButtonRenderer")
                            ?.jsonObject
                            ?.get("playNavigationEndpoint")
                            ?.jsonObject
                            ?.get("watchEndpoint")
                            ?.jsonObject
                            ?.get("videoId")
                            ?.jsonPrimitive
                            ?.contentOrNull
                        ?: flexColumns.firstOrNull()
                            ?.jsonObject
                            ?.get("musicResponsiveListItemFlexColumnRenderer")
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.firstOrNull()
                            ?.jsonObject
                            ?.get("navigationEndpoint")
                            ?.jsonObject
                            ?.get("watchEndpoint")
                            ?.jsonObject
                            ?.get("videoId")
                            ?.jsonPrimitive
                            ?.contentOrNull

                val playlistSetVideoId =
                    item["playlistItemData"]
                        ?.jsonObject
                        ?.get("playlistSetVideoId")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?: item["playlistSetVideoId"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                        ?: navigationEndpoint
                            ?.get("watchEndpoint")
                            ?.jsonObject
                            ?.get("playlistSetVideoId")
                            ?.jsonPrimitive
                            ?.contentOrNull

                var thumbnail =
                    item["thumbnail"]
                        ?.jsonObject
                        ?.get("musicThumbnailRenderer")
                        ?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                thumbnail = thumbnail?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")

                return when {
                    videoId != null -> {
                        var artists = emptyList<ArtistTiny>()
                        var album: AlbumTiny? = null
                        var duration: Long? = null
                        for (i in 1 until flexColumns.size) {
                            val runs =
                                flexColumns[i]
                                    .jsonObject["musicResponsiveListItemFlexColumnRenderer"]
                                    ?.jsonObject
                                    ?.get(
                                        "text",
                                    )?.jsonObject
                                    ?.get("runs")
                                    ?.jsonArray
                            if (runs != null) {
                                val meta = extractMetadata(runs)
                                if (meta.first.isNotEmpty()) artists = meta.first
                                if (meta.second != null) album = meta.second
                                if (meta.third != null) duration = meta.third
                            }
                        }
                        // Also check fixedColumns — playlist items store duration there, not in flexColumns
                        if (duration == null) {
                            val fixedColumns = item["fixedColumns"]?.jsonArray
                            val durationText =
                                fixedColumns
                                    ?.getOrNull(0)
                                    ?.jsonObject
                                    ?.get("musicResponsiveListItemFixedColumnRenderer")
                                    ?.jsonObject
                                    ?.get("text")
                                    ?.jsonObject
                                    ?.get("runs")
                                    ?.jsonArray
                                    ?.getOrNull(0)
                                    ?.jsonObject
                                    ?.get("text")
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                            if (durationText != null) duration = parseDuration(durationText)
                        }
                        if (item.isPodcastEpisodeRenderer()) {
                            EpisodeItem(videoId, title, thumbnail, artists.firstOrNull(), duration = duration)
                        } else {
                            SongItem(videoId, title, thumbnail, artists, album, duration, isExplicit = item.hasExplicitBadge(), playlistSetVideoId = playlistSetVideoId)
                        }
                    }

                    browseId != null -> {
                        val subtitleRuns = item["subtitle"]?.jsonObject?.get("runs")?.jsonArray
                        val flexSubtitleRuns =
                            flexColumns
                                .getOrNull(1)
                                ?.jsonObject
                                ?.get("musicResponsiveListItemFlexColumnRenderer")
                                ?.jsonObject
                                ?.get("text")
                                ?.jsonObject
                                ?.get("runs")
                                ?.jsonArray
                        val browseSubtitle = subtitleText(subtitleRuns ?: flexSubtitleRuns)
                        val (artists, _, _) = extractMetadata(subtitleRuns ?: flexSubtitleRuns)
                        itemFromBrowseEndpoint(
                            browseId = browseId,
                            title = title,
                            thumbnail = thumbnail,
                            pageType = pageType,
                            params = browseParams,
                            artists = artists,
                            subtitle = browseSubtitle,
                            songCount = browseSubtitle,
                        )
                    }

                    else -> {
                        null
                    }
                }
            }

            // musicTwoRowItemRenderer
            val titleNode = item["title"]?.jsonObject
            val title =
                titleNode
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: titleNode?.get("simpleText")?.jsonPrimitive?.contentOrNull
                    ?: item["title"]?.jsonPrimitive?.contentOrNull

            if (title != null) {
                val navigationEndpoint = item["navigationEndpoint"]?.jsonObject
                val browseId = navigationEndpoint.browseId()
                val browseParams = navigationEndpoint.browseParams()
                val pageType = navigationEndpoint.browsePageType()
                val videoId =
                    navigationEndpoint
                        ?.get("watchEndpoint")
                        ?.jsonObject
                        ?.get("videoId")
                        ?.jsonPrimitive
                        ?.contentOrNull

                val playlistSetVideoId =
                    navigationEndpoint
                        ?.get("watchEndpoint")
                        ?.jsonObject
                        ?.get("playlistSetVideoId")
                        ?.jsonPrimitive
                        ?.contentOrNull

                var thumbnail =
                    (item["thumbnailRenderer"]?.jsonObject ?: item["thumbnail"]?.jsonObject)
                        ?.get("musicThumbnailRenderer")
                        ?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                thumbnail = thumbnail?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")

                val subtitleRuns = item["subtitle"]?.jsonObject?.get("runs")?.jsonArray
                val (artists, album, duration) = extractMetadata(subtitleRuns)

                return when {
                    videoId != null -> {
                        if (item.isPodcastEpisodeRenderer()) {
                            EpisodeItem(videoId, title, thumbnail, artists.firstOrNull(), duration = duration)
                        } else {
                            SongItem(videoId, title, thumbnail, artists, album, duration, isExplicit = item.hasExplicitBadge(), playlistSetVideoId = playlistSetVideoId)
                        }
                    }

                    browseId != null -> {
                        val browseSubtitle = subtitleText(subtitleRuns)
                        itemFromBrowseEndpoint(
                            browseId = browseId,
                            title = title,
                            thumbnail = thumbnail,
                            pageType = pageType,
                            params = browseParams,
                            artists = artists,
                            subtitle = browseSubtitle,
                            songCount = browseSubtitle,
                        )
                    }

                    else -> {
                        null
                    }
                }
            }

            null
        } catch (_: Exception) {
            null
        }
    }

    private fun String.isPlaylistBrowseId(): Boolean =
        startsWith("FEmusic_library_") ||
            startsWith("VL") ||
            startsWith("PL") ||
            startsWith("RD") ||
            startsWith("LM:")
}
