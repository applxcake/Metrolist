package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.AccountInfo
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.AccountMenuResponse
import com.metrolist.shared.api.innertube.models.response.BrowseResponse
import com.metrolist.shared.api.innertube.models.response.CreatePlaylistResponse
import com.metrolist.shared.api.innertube.models.response.GetQueueResponse
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.auth.invalidateYouTubeSession
import com.metrolist.shared.auth.isExpiredYouTubeSessionResponse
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
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.HomeSection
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
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.time.Duration.Companion.milliseconds

private val YEAR_REGEX = Regex("\\d{4}")

// Fetch artist icon from iTunes
suspend fun fetchArtistIconFromITunes(
    artistName: String,
    httpClient: io.ktor.client.HttpClient,
): String? =
    try {
        val url = "https://itunes.apple.com/search?term=${artistName.replace(" ", "+")}&entity=musicArtist&limit=1"
        val response = httpClient.get(url)
        val json =
            Json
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

data class LibraryItemsResult(
    val items: List<YTItem>,
    val complete: Boolean,
)

fun Map<String, List<YTItem>>.playlistSongs(): List<SongItem> =
    (get("Tracks").orEmpty() + get("Continuation").orEmpty()).filterIsInstance<SongItem>()

fun Map<String, List<YTItem>>.playlistSuggestions(): List<SongItem> {
    val playlistSongIds = playlistSongs().mapTo(mutableSetOf()) { it.id }
    return entries
        .asSequence()
        .filter { (title) -> title.contains("suggest", ignoreCase = true) }
        .flatMap { (_, items) -> items.asSequence().filterIsInstance<SongItem>() }
        .filterNot { it.id in playlistSongIds }
        .distinctBy { it.id }
        .toList()
}

internal fun podcastLikePlaylistId(podcastId: String): String = podcastId.removePrefix("VL").removePrefix("MPSP")

internal data class SearchContinuationShelf(
    val items: List<JsonObject>,
    val continuation: String?,
)

internal fun JsonObject.searchContinuationShelf(): SearchContinuationShelf? {
    val shelf =
        this["continuationContents"]
            ?.jsonObject
            ?.get("musicShelfContinuation")
            ?.jsonObject
            ?: return null
    val contents = shelf["contents"]?.jsonArray.orEmpty().map { it.jsonObject }
    val continuation =
        shelf["continuations"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("nextContinuationData")
            ?.jsonObject
            ?.get("continuation")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: contents
                .lastOrNull()
                ?.get("continuationItemRenderer")
                ?.jsonObject
                ?.get("continuationEndpoint")
                ?.jsonObject
                ?.get("continuationCommand")
                ?.jsonObject
                ?.get("token")
                ?.jsonPrimitive
                ?.contentOrNull
    return SearchContinuationShelf(
        items = contents.filterNot { "continuationItemRenderer" in it },
        continuation = continuation,
    )
}

class YouTubeRepository(
    private val innerTube: InnerTube,
) {
    companion object {
        private const val TAG = "YouTubeRepository"
        private const val UPLOAD_TRACKS_BROWSE_ID = "FEmusic_library_privately_owned_tracks"
        private const val MAX_UPLOAD_BYTES = 314_572_800
        private val SUPPORTED_UPLOAD_EXTENSIONS = setOf("mp3", "m4a", "wma", "flac", "ogg")
        private const val PLAYLIST_EDIT_THROTTLE_MS = 500L
    }

    private val cipherService = YouTubeCipherService(innerTube.httpClient)
    private val playlistEditMutex = Mutex()
    private var lastPlaylistEditAtMs = 0L
    var lastAccountInfo: AccountInfo? = null

    private suspend fun runQueuedPlaylistEdit(block: suspend () -> Unit) {
        playlistEditMutex.withLock {
            val elapsed =
                kotlin.time.Clock.System
                    .now()
                    .toEpochMilliseconds() - lastPlaylistEditAtMs
            if (elapsed in 0L until PLAYLIST_EDIT_THROTTLE_MS) {
                delay((PLAYLIST_EDIT_THROTTLE_MS - elapsed).milliseconds)
            }
            try {
                block()
            } finally {
                lastPlaylistEditAtMs =
                    kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds()
            }
        }
    }

    private fun JsonObject?.runText(): String? {
        val obj = this ?: return null
        return obj["simpleText"]?.jsonPrimitive?.contentOrNull
            ?: obj["runs"]
                ?.jsonArray
                ?.joinToString("") {
                    it.jsonObject["text"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        .orEmpty()
                }?.takeIf { it.isNotBlank() }
            ?: obj["text"]?.jsonPrimitive?.contentOrNull
    }

    private fun JsonElement?.descriptionText(): String? {
        val primitive = (this as? JsonPrimitive)?.contentOrNull?.trim()
        if (!primitive.isNullOrEmpty()) return primitive
        val obj = this as? JsonObject ?: return null
        return obj.runText()?.trim()?.takeIf { it.isNotEmpty() }
            ?: obj["description"].descriptionText()
            ?: obj["musicDescriptionShelfRenderer"].descriptionText()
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
                is JsonObject -> {
                    value.findFirstObject(key)?.let { return it }
                }

                is JsonArray -> {
                    value.forEach { item ->
                        item.asObject()?.findFirstObject(key)?.let { return it }
                    }
                }

                else -> {
                    Unit
                }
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

    private fun JsonObject?.browseEndpoint(): JsonObject? = this?.get("browseEndpoint")?.jsonObject

    private fun JsonObject?.browseId(): String? = browseEndpoint()?.get("browseId")?.jsonPrimitive?.contentOrNull

    private fun JsonObject?.browseParams(): String? = browseEndpoint()?.get("params")?.jsonPrimitive?.contentOrNull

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

    private fun String?.isAlbumPageType(): Boolean = this == "MUSIC_PAGE_TYPE_ALBUM" || this == "MUSIC_PAGE_TYPE_AUDIOBOOK"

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
                ?: header?.musicResponsiveHeaderRenderer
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
            val children =
                sectionObj["itemSectionRenderer"]
                    .asObject()
                    ?.get("contents")
                    .asArray()
                    .orEmpty()
            for (child in children) {
                child
                    .asObject()
                    ?.get("musicShelfRenderer")
                    .asObject()
                    ?.let { return it }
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
                val name =
                    runObj["text"].primitiveText()?.trim()?.takeUnless { it.isMetadataSeparator() } ?: return@firstNotNullOfOrNull null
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
                    musicVideoType = renderer.musicVideoType(),
                )
            }.orEmpty()

    fun setCookie(cookie: String?) {
        innerTube.cookie = cookie
    }

    suspend fun getAccountInfo(): AccountInfo? =
        try {
            val httpResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
            if (httpResponse.status.value == 401) {
                if (isExpiredYouTubeSessionResponse(httpResponse.status.value, innerTube.hasSapCookieAuth())) {
                    invalidateExpiredSession()
                }
                return null
            }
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
                if (httpResponse.status.value == 401) {
                    if (isExpiredYouTubeSessionResponse(httpResponse.status.value, innerTube.hasSapCookieAuth())) {
                        invalidateExpiredSession()
                    }
                    return null
                }
                val rawBody = httpResponse.bodyAsText()
                YtLogger
                    .d(TAG, "getAccountInfo raw response (first 500 chars): ${rawBody.take(500)}")
                val json =
                    Json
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

    private fun invalidateExpiredSession() {
        YtLogger.w(TAG, "account_menu returned 401; invalidating expired YouTube session")
        lastAccountInfo = null
        invalidateYouTubeSession(innerTube)
        YouTubeSessionState.notifyExpiredSession()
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

            HomePageData(chips = chips, sections = BlockedContent.filterSections(sections), continuation = continuationToken)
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
                sections = BlockedContent.filterSections(sections),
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
            BlockedContent.filterSections(sections) to next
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

    suspend fun getCompleteLibraryItemsResult(): LibraryItemsResult {
        if (!innerTube.hasSapCookieAuth()) return LibraryItemsResult(getLibrary().items, complete = true)
        val results =
            listOf(
                "FEmusic_liked_videos",
                "FEmusic_liked_albums",
                "FEmusic_library_corpus_artists",
                "FEmusic_liked_playlists",
            ).map { browseId -> runCatching { getAllBrowseItems(browseId) } }
        return LibraryItemsResult(
            items = results.flatMap { it.getOrDefault(emptyList()) }.distinctBy { it.id },
            complete = results.all { it.isSuccess },
        )
    }

    suspend fun getCompleteLibraryItems(): List<YTItem> = getCompleteLibraryItemsResult().items

    private suspend fun getAllBrowseItems(browseId: String): List<YTItem> {
        val items = mutableListOf<YTItem>()
        var httpResponse =
            innerTube
                .browse(YouTubeClient.WEB_REMIX, browseId = browseId, setLogin = true)
        check(httpResponse.status.isSuccess()) { "Library browse failed with HTTP ${httpResponse.status.value}" }
        var response = httpResponse.body<BrowseResponse>()
        var parsed = parseBrowseResponse(response)
        items += parsed.sections.values.flatten()
        var continuation = parsed.continuation
        val seenContinuations = mutableSetOf<String>()
        while (continuation != null && seenContinuations.add(continuation)) {
            httpResponse =
                innerTube
                    .browse(YouTubeClient.WEB_REMIX, continuation = continuation, setLogin = true)
            check(httpResponse.status.isSuccess()) { "Library continuation failed with HTTP ${httpResponse.status.value}" }
            response = httpResponse.body()
            parsed = parseBrowseResponse(response)
            items += parsed.sections.values.flatten()
            continuation = parsed.continuation
        }
        return items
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
            BlockedContent.filterArtistPage(ArtistPageResult(sections, sectionBrowseIds))
        } catch (_: Exception) {
            ArtistPageResult(emptyMap())
        }

    suspend fun getArtistSongs(channelId: String): List<SongItem> =
        getArtist(channelId)
            .sections
            .values
            .flatten()
            .filterIsInstance<SongItem>()
            .distinctBy { it.id }

    suspend fun getPlaylist(playlistId: String): Map<String, List<YTItem>> {
        val id = playlistId.toPlaylistBrowseId()
        return try {
            val httpResponse =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = id,
                        setLogin = true,
                    )
            check(httpResponse.status.isSuccess()) { "Playlist browse failed with HTTP ${httpResponse.status.value}" }
            val response = httpResponse.body<BrowseResponse>()
            println("YouTubeRepository: getPlaylist response received for $id")
            val parsed = parseBrowseResponse(response)
            println("YouTubeRepository: parseBrowseResponse returned ${parsed.sections.size} sections")

            val header = response.header
            var title: String? = null
            var thumbnail: String? = null
            var author: String? = null
            var description: String? = null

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
                description = detailHeader["description"].descriptionText()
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
                    description =
                        h?.get("description").descriptionText()
                            ?: editableHeader["description"].descriptionText()
                }
            }

            if (title == null || thumbnail == null || author == null || description == null) {
                val contents = response.contents
                val h =
                    header?.musicResponsiveHeaderRenderer
                        ?: (contents?.singleColumnBrowseResultsRenderer ?: contents?.twoColumnBrowseResultsRenderer)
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
                if (description == null) {
                    description = h?.get("description").descriptionText()
                }
            }

            // Fallback to microformat for metadata omitted by renderer headers.
            if (title == null || thumbnail == null || description == null) {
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
                if (description == null) {
                    description = microformat?.get("description").descriptionText()
                }
            }

            val playlistInfo =
                PlaylistItem(
                    id = playlistId,
                    title = title ?: "Playlist",
                    thumbnail = thumbnail,
                    author = author,
                    isEditable = isEditable,
                    description = description,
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

            BlockedContent.filterItemSections(sections)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun getPlaylistPage(
        playlistId: String,
        continuation: String? = null,
    ): com.metrolist.shared.api.innertube.models.YouTubeDataPage<YTItem> {
        val httpResponse =
            if (continuation == null) {
                val browseId = playlistId.toPlaylistBrowseId()
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        setLogin = true,
                    )
            } else {
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        continuation = continuation,
                        setLogin = true,
                    )
            }
        check(httpResponse.status.isSuccess()) { "Playlist browse failed with HTTP ${httpResponse.status.value}" }
        val response = httpResponse.body<BrowseResponse>()
        val parsed = parseBrowseResponse(response)
        return com.metrolist.shared.api.innertube.models.YouTubeDataPage(
            items = BlockedContent.filterItems(parsed.sections.values.flatten()),
            continuation = parsed.continuation,
        )
    }

    suspend fun playlistContainsSong(
        playlistId: String,
        videoId: String,
    ): Boolean {
        var continuation: String? = null
        val seenContinuations = mutableSetOf<String>()
        do {
            val response =
                if (continuation == null) {
                    innerTube.browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = playlistId.toPlaylistBrowseId(),
                        setLogin = true,
                    )
                } else {
                    innerTube.browse(
                        YouTubeClient.WEB_REMIX,
                        continuation = continuation,
                        setLogin = true,
                    )
                }
            check(response.status.isSuccess()) {
                "Playlist membership check failed with HTTP ${response.status.value}"
            }
            val parsed = parseBrowseResponse(response.body<BrowseResponse>())
            if (parsed.sections.values
                    .flatten()
                    .filterIsInstance<SongItem>()
                    .any { it.id == videoId }
            ) {
                return true
            }
            continuation = parsed.continuation
        } while (continuation != null && seenContinuations.add(continuation))
        return false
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

            val savedEpisodesById = getSavedEpisodes(limit = null).associateBy { it.id }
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

            PodcastPage(
                podcast =
                    PodcastItem(
                        podcastId,
                        title,
                        thumbnail,
                        author = author,
                        episodeCount = episodes.size.takeIf { it > 0 }?.toString(),
                    ),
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
            parsedItem ?: parseBrowseResponse(response)
                .sections.values
                .flatten()
                .filterIsInstance<EpisodeItem>()
                .firstOrNull()
        } catch (_: Exception) {
            null
        }

    suspend fun getLibraryPodcasts(limit: Int? = 100): List<PodcastItem> =
        try {
            if (!innerTube.hasSapCookieAuth() || limit == 0) return emptyList()
            val page =
                getBrowseItems("FEmusic_library_non_music_audio_list")
                    .filterIsInstance<PodcastItem>()
                    .distinctBy { it.id }
            if (limit == null) page else page.take(limit)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getLibraryPodcastsForSync(): List<PodcastItem> {
        require(innerTube.hasSapCookieAuth()) { "YouTube Music sign-in is required" }
        return getAllBrowseItems("FEmusic_library_non_music_audio_list")
            .filterIsInstance<PodcastItem>()
            .distinctBy { it.id }
    }

    suspend fun getSavedEpisodes(limit: Int? = 100): List<EpisodeItem> =
        try {
            val items =
                getPlaylist("SE")
                    .playlistSongs()
                    .map { it.toEpisodeItem().copy(saved = true) }
                    .distinctBy { it.id }
            if (limit == null) items else items.take(limit)
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSavedEpisodesForSync(): List<EpisodeItem> {
        require(innerTube.hasSapCookieAuth()) { "YouTube Music sign-in is required" }
        return getAllBrowseItems("VLSE")
            .mapNotNull { item ->
                when (item) {
                    is EpisodeItem -> item.copy(saved = true)
                    is SongItem -> item.toEpisodeItem().copy(saved = true)
                    else -> null
                }
            }.distinctBy { it.id }
    }

    suspend fun setPodcastSaved(
        podcastId: String,
        saved: Boolean,
    ): Boolean =
        try {
            // Podcast browse IDs use MPSP as an alias; like endpoints require the underlying PL playlist ID.
            val playlistId = podcastLikePlaylistId(podcastId)
            val response =
                if (saved) {
                    innerTube.likePlaylist(YouTubeClient.WEB_REMIX, playlistId)
                } else {
                    innerTube.unlikePlaylist(YouTubeClient.WEB_REMIX, playlistId)
                }
            check(response.status.isSuccess()) { "Podcast save failed with HTTP ${response.status.value}" }
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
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

    suspend fun setEpisodeSaved(
        episodeId: String,
        saved: Boolean,
        playlistSetVideoId: String? = null,
    ): Result<Unit> =
        try {
            val videoId = episodeId.removePrefix("MPED")
            runQueuedPlaylistEdit {
                val response =
                    if (saved) {
                        innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, "SE", videoId)
                    } else {
                        val setVideoId =
                            playlistSetVideoId
                                ?: getSavedEpisodes(limit = null).firstOrNull { it.id == videoId }?.playlistSetVideoId
                                ?: error("Saved episode entry was not found")
                        innerTube.removePlaylistSong(YouTubeClient.WEB_REMIX, "SE", setVideoId, videoId)
                    }
                check(response.status.isSuccess()) { "Episode library update failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun SongItem.toEpisodeItem(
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
        val subtitleRuns =
            headerObj
                ?.get("subtitle")
                ?.jsonObject
                ?.get("runs")
                ?.jsonArray
        val authorName =
            subtitleRuns
                ?.firstOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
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
                header
                    ?.get("description")
                    ?.jsonObject
                    ?.get("musicDescriptionShelfRenderer")
                    ?.jsonObject
                    ?.get("description")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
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
                    shelf
                        ?.get("header")
                        ?.jsonObject
                        ?.get("musicCarouselShelfBasicHeaderRenderer")
                        ?.jsonObject
                        ?.get("title")
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull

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

            BlockedContent.filterAlbumPage(
                AlbumPage(
                    album = albumItem,
                    songs = songs,
                    otherVersions = otherVersions,
                    artistAlbums = artistAlbums,
                    description = description,
                ),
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
                        browseId = playlistId.toPlaylistBrowseId(),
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
                contents
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("musicPlaylistShelfRenderer")
                    ?.jsonObject
                    ?: contents
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("musicShelfRenderer")
                        ?.jsonObject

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
        return songs.mapIndexed { index, song ->
            song.copy(
                year = album.year?.toIntOrNull(),
                trackNumber = index + 1,
                totalTrackCount = songs.size,
            )
        }
    }

    suspend fun search(query: String): List<YTItem> =
        try {
            val response = innerTube.search(YouTubeClient.WEB_REMIX, query = query).body<JsonObject>()
            BlockedContent.filterItems(parseSearchResponse(response))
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
                    val cardItem =
                        parseItem(
                            buildJsonObject {
                                cardShelf["title"]?.jsonObject?.let { put("title", it) }
                                val nav =
                                    cardShelf["onTap"]?.jsonObject
                                        ?: cardShelf["title"]
                                            ?.jsonObject
                                            ?.get("runs")
                                            ?.jsonArray
                                            ?.getOrNull(0)
                                            ?.jsonObject
                                            ?.get("navigationEndpoint")
                                            ?.jsonObject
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
                val actualContents =
                    itemSection?.get("contents")?.jsonArray
                        ?: JsonArray(listOf(sectionElement))

                actualContents.forEach { contentElement ->
                    val contentObj = contentElement.jsonObject

                    val oldShelf = contentObj["musicShelfRenderer"]?.jsonObject
                    if (oldShelf != null) {
                        val title =
                            oldShelf["title"]
                                ?.jsonObject
                                ?.get("runs")
                                ?.jsonArray
                                ?.getOrNull(0)
                                ?.jsonObject
                                ?.get("text")
                                ?.jsonPrimitive
                                ?.contentOrNull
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

                    val typeLabel =
                        contentObj["musicResponsiveListItemRenderer"]
                            ?.jsonObject
                            ?.get("flexColumns")
                            ?.jsonArray
                            ?.getOrNull(1)
                            ?.jsonObject
                            ?.get("musicResponsiveListItemFlexColumnRenderer")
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

                    val ytItem =
                        parseItem(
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
            val categoryTitles =
                mapOf(
                    "Song" to "Songs",
                    "Video" to "Videos",
                    "Album" to "Albums",
                    "Artist" to "Artists",
                    "Playlist" to "Playlists",
                    "Podcast" to "Podcasts",
                    "Profile" to "Profiles",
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
        val visibleItems = BlockedContent.filterItems(items)
        if (visibleItems.isEmpty()) return
        val bucket = summaries.getOrPut(title) { mutableListOf() }
        val seen = HashSet<String>(bucket.size + visibleItems.size).apply { addAll(bucket.map { it.id }) }
        for (item in visibleItems) {
            if (seen.add(item.id)) bucket.add(item)
        }
    }

    private fun groupItemsByType(items: List<YTItem>): List<SearchSummary> {
        val grouped =
            items.groupBy { item ->
                when (item) {
                    is EpisodeItem -> {
                        "Episodes"
                    }

                    is PodcastItem -> {
                        "Podcasts"
                    }

                    is AlbumItem -> {
                        "Albums"
                    }

                    is ArtistItem -> {
                        if (item.subscribers != null && item.subscribers.contains("Verified")) "Verified Artists" else "Artists"
                    }

                    is PlaylistItem -> {
                        "Playlists"
                    }

                    is BrowseItem -> {
                        "Browse"
                    }

                    is SongItem -> {
                        when {
                            item.musicVideoType != null -> "Videos"
                            else -> "Songs"
                        }
                    }
                }
            }
        val sectionOrder =
            listOf(
                "Songs",
                "Videos",
                "Albums",
                "Artists",
                "Verified Artists",
                "Playlists",
                "Podcasts",
                "Episodes",
                "Other",
            )
        return sectionOrder.mapNotNull { sectionName ->
            grouped[sectionName]?.takeIf { it.isNotEmpty() }?.let { groupItems ->
                SearchSummary(title = sectionName, items = groupItems)
            }
        }
    }

    suspend fun getSearchSuggestions(query: String): SearchSuggestions =
        try {
            val response =
                innerTube
                    .getSearchSuggestions(YouTubeClient.WEB_REMIX, query)
                    .body<JsonObject>()
            val contents = response["contents"]?.jsonArray

            // Extract query suggestions from first section
            val queries =
                contents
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
            val items =
                contents
                    ?.getOrNull(1)
                    ?.jsonObject
                    ?.get("searchSuggestionsSectionRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray
                    ?.mapNotNull { content ->
                        parseItem(content.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                    }.orEmpty()

            SearchSuggestions(queries = queries, recommendedItems = BlockedContent.filterItems(items))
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

            val continuationShelf = response.searchContinuationShelf()
            continuationShelf?.items?.forEach { item ->
                parseItem(item)?.let(items::add)
            }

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
                continuationShelf?.continuation
                    ?: shelf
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

            SearchResultPage(BlockedContent.filterItems(items), nextContinuation)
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
            tryPlayer(YouTubeClient.ANDROID_VR_1_61_48)
                ?: tryPlayer(YouTubeClient.ANDROID_VR_1_65_10)
                ?: tryPlayer(YouTubeClient.VISIONOS)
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
                thumbnail =
                    details.thumbnail
                        ?.thumbnails
                        ?.lastOrNull()
                        ?.url,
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
            val owner =
                secondaryInfo
                    ?.get("owner")
                    .asObject()
                    ?.get("videoOwnerRenderer")
                    .asObject()
            val likeEntity = response.findFirstObject("likeCountEntity")
            val viewEntity = response.findFirstObject("viewCountEntity")

            SongWatchInformation(
                artist =
                    owner
                        ?.get("title")
                        .asObject()
                        .runText()
                        ?.takeIf { it.isNotBlank() },
                subscriberCount =
                    owner
                        ?.get("subscriberCountText")
                        .asObject()
                        .runText()
                        .cleanSubscriberCount(),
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
                        ?: secondaryInfo
                            ?.get("description")
                            .asObject()
                            .runText()
                            ?.takeIf { it.isNotBlank() },
            )
        } catch (_: Exception) {
            null
        }

    suspend fun getSongVoteInformation(videoId: String): SongVoteInformation? =
        try {
            val response =
                innerTube.httpClient
                    .get("https://returnyoutubedislikeapi.com/votes") {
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

    fun isHistorySyncEnabled(): Boolean = isYouTubeHistoryAvailable() && Settings.shared.ytmSync && !Settings.shared.pauseListenHistory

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

    fun canManagePlaylists(): Boolean = innerTube.hasSapCookieAuth()

    suspend fun createPlaylist(title: String): Result<String> =
        try {
            require(canManagePlaylists()) { "YouTube Music sign-in is required" }
            val normalizedTitle = title.trim()
            require(normalizedTitle.isNotEmpty()) { "Playlist name cannot be empty" }
            val response = innerTube.createPlaylist(YouTubeClient.WEB_REMIX, normalizedTitle)
            check(response.status.isSuccess()) { "Create playlist failed with HTTP ${response.status.value}" }
            Result.success(response.body<CreatePlaylistResponse>().playlistId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun renamePlaylist(
        playlistId: String,
        title: String,
    ): Result<Unit> =
        try {
            require(canManagePlaylists()) { "YouTube Music sign-in is required" }
            val normalizedTitle = title.trim()
            require(normalizedTitle.isNotEmpty()) { "Playlist name cannot be empty" }
            runQueuedPlaylistEdit {
                val response = innerTube.renamePlaylist(YouTubeClient.WEB_REMIX, playlistId, normalizedTitle)
                check(response.status.isSuccess()) { "Rename playlist failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun setPlaylistDescription(
        playlistId: String,
        description: String,
    ): Result<Unit> =
        try {
            require(canManagePlaylists()) { "YouTube Music sign-in is required" }
            val normalizedDescription = description.trim()
            runQueuedPlaylistEdit {
                val response = innerTube.setPlaylistDescription(YouTubeClient.WEB_REMIX, playlistId, normalizedDescription)
                check(response.status.isSuccess()) { "Set playlist description failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> =
        try {
            require(canManagePlaylists()) { "YouTube Music sign-in is required" }
            runQueuedPlaylistEdit {
                val response = innerTube.deletePlaylist(YouTubeClient.WEB_REMIX, playlistId)
                check(response.status.isSuccess()) { "Delete playlist failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun addToPlaylist(
        playlistId: String,
        videoId: String,
    ): Result<Unit> =
        try {
            runQueuedPlaylistEdit {
                val response = innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, playlistId, videoId)
                check(response.status.isSuccess()) { "Add song failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun movePlaylistSong(
        playlistId: String,
        setVideoId: String,
        successorSetVideoId: String?,
    ): Result<Unit> =
        try {
            runQueuedPlaylistEdit {
                val response = innerTube.movePlaylistSong(YouTubeClient.WEB_REMIX, playlistId, setVideoId, successorSetVideoId)
                check(response.status.isSuccess()) { "Move song failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun removePlaylistSong(
        playlistId: String,
        setVideoId: String,
        videoId: String,
    ): Result<Unit> =
        try {
            runQueuedPlaylistEdit {
                val response = innerTube.removePlaylistSong(YouTubeClient.WEB_REMIX, playlistId, setVideoId, videoId)
                check(response.status.isSuccess()) { "Remove song failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun removePlaylistSongs(
        playlistId: String,
        songs: List<Pair<String, String>>,
    ): Result<Unit> =
        try {
            if (songs.isEmpty()) return Result.success(Unit)
            runQueuedPlaylistEdit {
                val response = innerTube.removePlaylistSongs(YouTubeClient.WEB_REMIX, playlistId, songs)
                check(response.status.isSuccess()) { "Remove songs failed with HTTP ${response.status.value}" }
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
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
            BlockedContent.filterSongs(parseRadioResponse(response))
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
            BlockedContent.filterSongs(parseRadioResponse(response))
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSongMetadata(videoId: String): SongItem? =
        try {
            innerTube
                .getQueue(
                    YouTubeClient.WEB_REMIX,
                    videoIds = listOf(videoId),
                    playlistId = null,
                ).body<GetQueueResponse>()
                .queueDatas
                ?.asSequence()
                ?.mapNotNull { it.content?.let(::parsePlaylistPanelItem) }
                ?.firstOrNull { it.id == videoId }
        } catch (_: Exception) {
            null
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

        queueContents?.mapNotNullTo(items) { parsePlaylistPanelItem(it.jsonObject) }
        return items
    }

    private fun parsePlaylistPanelItem(item: JsonObject): SongItem? {
        val renderer = item["playlistPanelVideoRenderer"]?.jsonObject ?: return null
        val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull ?: return null
        val title =
            renderer["title"]
                ?.jsonObject
                ?.get("runs")
                ?.jsonArray
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull ?: return null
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
                val browseId =
                    run.jsonObject["navigationEndpoint"]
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
        return SongItem(
            id = videoId,
            title = title,
            thumbnail = thumbnail,
            artists = artists,
            album = album,
            duration = durationSec,
            isExplicit = renderer.hasExplicitBadge(),
            musicVideoType = renderer.musicVideoType(),
        )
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
        var continuationToken: String? = null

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

        listOfNotNull(primarySectionList, secondarySectionList, contents?.sectionListRenderer)
            .distinct()
            .forEach { sectionList ->
                sectionList["contents"]?.jsonArray?.forEach { sectionElement ->
                    val sectionObj = sectionElement.jsonObject
                    if (sectionObj.containsKey("itemSectionRenderer")) {
                        val itemSection = sectionObj["itemSectionRenderer"]?.jsonObject
                        val sectionTitle =
                            itemSection
                                ?.get(
                                    "header",
                                )?.jsonObject
                                ?.get(
                                    "itemSectionTabbedHeaderRenderer",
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
                                ?: ""
                        val itemContents = mutableListOf<YTItem>()
                        itemSection?.get("contents")?.jsonArray?.forEach { subElement ->
                            val subObj = subElement.jsonObject
                            val tempSections = mutableMapOf<String, List<YTItem>>()
                            processShelf(subObj, tempSections, browseIds)
                            continuationToken = extractShelfContinuation(subObj) ?: continuationToken
                            if (tempSections.isNotEmpty()) {
                                tempSections.forEach { (title, items) ->
                                    sections[title] = sections[title].orEmpty() + items
                                }
                            } else {
                                parseItem(subObj)?.let(itemContents::add)
                            }
                        }
                        if (itemContents.isNotEmpty() && sectionTitle.isNotEmpty()) {
                            sections[sectionTitle] = sections[sectionTitle].orEmpty() + itemContents
                        }
                    } else {
                        processShelf(sectionObj, sections, browseIds)
                        continuationToken = extractShelfContinuation(sectionObj) ?: continuationToken
                    }
                }

                continuationToken =
                    sectionList["continuations"]
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("nextContinuationData")
                        ?.jsonObject
                        ?.get("continuation")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?: continuationToken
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
                val items = mutableListOf<YTItem>()
                itemsArray?.forEach { element ->
                    val item = element.jsonObject
                    parseItem(item)?.let(items::add)
                    continuationToken = extractContinuationItemToken(item) ?: continuationToken
                }
                val sectionTitle = musicShelf.shelfTitle(default = "Continuation")
                sections[sectionTitle] = sections[sectionTitle].orEmpty() + items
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
                        ?: continuationToken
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

        val title = shelf.shelfTitle(default = "Tracks")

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

    private fun JsonObject.shelfTitle(default: String): String =
        this["title"].asObject().runText()
            ?: this["header"]
                .asObject()
                ?.get("musicCarouselShelfBasicHeaderRenderer")
                .asObject()
                ?.get("title")
                .asObject()
                .runText()
            ?: this["header"]
                .asObject()
                ?.get("gridHeaderRenderer")
                .asObject()
                ?.get("title")
                .asObject()
                .runText()
            ?: default

    private fun extractShelfContinuation(shelfObj: JsonObject): String? {
        val shelf =
            shelfObj["musicShelfRenderer"]?.jsonObject
                ?: shelfObj["musicCarouselShelfRenderer"]?.jsonObject
                ?: shelfObj["musicPlaylistShelfRenderer"]?.jsonObject
                ?: shelfObj["gridRenderer"]?.jsonObject
                ?: return null
        return shelf["continuations"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("nextContinuationData")
            ?.jsonObject
            ?.get("continuation")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: shelf["contents"]
                ?.jsonArray
                ?.lastOrNull()
                ?.jsonObject
                ?.let(::extractContinuationItemToken)
    }

    private fun extractContinuationItemToken(item: JsonObject): String? =
        item["continuationItemRenderer"]
            ?.jsonObject
            ?.get("continuationEndpoint")
            ?.jsonObject
            ?.get("continuationCommand")
            ?.jsonObject
            ?.get("token")
            ?.jsonPrimitive
            ?.contentOrNull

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
                val cardItem =
                    parseItem(
                        buildJsonObject {
                            cardShelf["title"]?.jsonObject?.let { put("title", it) }
                            val nav =
                                cardShelf["onTap"]?.jsonObject
                                    ?: cardShelf["title"]
                                        ?.jsonObject
                                        ?.get("runs")
                                        ?.jsonArray
                                        ?.getOrNull(0)
                                        ?.jsonObject
                                        ?.get("navigationEndpoint")
                                        ?.jsonObject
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
                    val ytItem =
                        parseItem(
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
            item["musicMultiRowListItemRenderer"]?.jsonObject?.let { return parseItem(it) }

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
                    val runPageType = nav.browsePageType()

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
                        if (runPageType.isAlbumPageType() ||
                            runBrowseId.startsWith("MPREb") || runBrowseId.contains("release_detail") ||
                            runBrowseId.startsWith("FEmusic_release_detail")
                        ) {
                            album = AlbumTiny(runBrowseId, text)
                        } else if (runPageType.isArtistPageType() || runBrowseId.startsWith("UC")) {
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
                    ?.joinToString("") {
                        it.jsonObject["text"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            .orEmpty()
                    }?.trim()
                    ?.takeIf { it.isNotEmpty() }

            fun extractYear(runs: JsonArray?): String? =
                runs?.firstNotNullOfOrNull { run ->
                    val text =
                        run.jsonObject["text"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.trim()
                    if (text != null && text.matches(YEAR_REGEX)) text else null
                }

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
                isEditable: Boolean = false,
                year: String? = null,
            ): YTItem =
                when {
                    pageType.isPodcastPageType() || browseId.startsWith("MPSP") -> {
                        PodcastItem(browseId, title, thumbnail, author = subtitle)
                    }

                    pageType.isArtistPageType() || browseId.startsWith("UC") -> {
                        ArtistItem(browseId, title, thumbnail)
                    }

                    pageType.isAlbumPageType() || browseId.startsWith("MPREb") || browseId.contains("release_detail") -> {
                        AlbumItem(browseId, title, thumbnail, artists, year = year)
                    }

                    pageType.isPlaylistPageType() || browseId.isPlaylistBrowseId() -> {
                        PlaylistItem(browseId, title, thumbnail, songCount = songCount, isEditable = isEditable)
                    }

                    else -> {
                        BrowseItem(browseId, title, thumbnail, params, subtitle)
                    }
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
                        return EpisodeItem(
                            videoId,
                            title,
                            thumbnail,
                            artists.firstOrNull(),
                            duration = duration,
                            playlistSetVideoId = playlistSetVideoId,
                        )
                    }
                    return SongItem(
                        videoId,
                        title,
                        thumbnail,
                        artists,
                        null,
                        duration,
                        isExplicit = item.hasExplicitBadge(),
                        playlistSetVideoId = playlistSetVideoId,
                        musicVideoType = item.musicVideoType(),
                    )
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
                        ?: flexColumns
                            .firstOrNull()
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
                            EpisodeItem(
                                videoId,
                                title,
                                thumbnail,
                                artists.firstOrNull(),
                                duration = duration,
                                playlistSetVideoId = playlistSetVideoId,
                            )
                        } else {
                            SongItem(
                                videoId,
                                title,
                                thumbnail,
                                artists,
                                album,
                                duration,
                                isExplicit = item.hasExplicitBadge(),
                                playlistSetVideoId = playlistSetVideoId,
                                musicVideoType = item.musicVideoType(),
                            )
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
                            isEditable = item.toString().contains("editPlaylistEndpoint"),
                            year = extractYear(subtitleRuns ?: flexSubtitleRuns),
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
                            EpisodeItem(
                                videoId,
                                title,
                                thumbnail,
                                artists.firstOrNull(),
                                duration = duration,
                                playlistSetVideoId = playlistSetVideoId,
                            )
                        } else {
                            SongItem(
                                videoId,
                                title,
                                thumbnail,
                                artists,
                                album,
                                duration,
                                isExplicit = item.hasExplicitBadge(),
                                playlistSetVideoId = playlistSetVideoId,
                                musicVideoType = item.musicVideoType(),
                            )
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
                            isEditable = item.toString().contains("editPlaylistEndpoint"),
                            year = extractYear(subtitleRuns),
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

internal fun String.toPlaylistBrowseId(): String =
    if (
        startsWith("FEmusic_library_") ||
        startsWith("VL") ||
        startsWith("RD") ||
        startsWith("LM:")
    ) {
        this
    } else {
        "VL$this"
    }
