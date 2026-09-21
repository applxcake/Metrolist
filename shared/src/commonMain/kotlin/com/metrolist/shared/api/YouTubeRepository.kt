package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeHttpException
import com.metrolist.innertubex.bodyAsTextLimited
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.PlaybackTrackingData
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.models.AccountInfo
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.YouTubeDataPage
import com.metrolist.innertubex.models.response.AccountsListResponse
import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.innertubex.models.response.CreatePlaylistResponse
import com.metrolist.innertubex.models.response.GetQueueResponse
import com.metrolist.innertubex.models.response.PlayerResponse
import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.api.musicvideo.parseMusicVideoCounterpart
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.auth.invalidateYouTubeSession
import com.metrolist.shared.auth.invalidateYouTubeSessionIfCurrent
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
import com.metrolist.shared.model.RadioQueueChip
import com.metrolist.shared.model.RadioQueuePage
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummary
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.filterEpisodeSearchResults
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.monthlyListenersCount
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.StreamResolver
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.cancel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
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

private const val SMALL_RESPONSE_LIMIT = 2 * 1024 * 1024
private const val PLAYER_NEXT_RESPONSE_LIMIT = 4 * 1024 * 1024
private const val FEED_RESPONSE_LIMIT = 16 * 1024 * 1024
private const val MAX_SEARCH_HISTORY_CLEAR_PAGES = 100
private const val MAX_STALE_SEARCH_HISTORY_READS = 5

internal class YouTubeSessionExpiredException : Exception()

class PlaylistRemovalFailedException : Exception()

class PlaylistSongAlreadyPresentException : Exception()

private val repositoryJson =
    Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

private suspend inline fun <reified T> HttpResponse.bodyLimited(maxBytes: Int): T =
    repositoryJson.decodeFromString(bodyAsTextLimited(maxBytes))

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
                .parseToJsonElement(response.bodyAsTextLimited(SMALL_RESPONSE_LIMIT))
        val results = json.jsonObject["results"]?.jsonArray
        val iconUrl =
            results
                ?.firstOrNull()
                ?.jsonObject
                ?.get("artworkUrl100")
                ?.jsonPrimitive
                ?.contentOrNull
        iconUrl
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

data class YouTubeHistoryEntry(
    val song: SongItem,
    val playedText: String,
    val feedbackToken: String?,
)

data class YouTubeHistoryResult(
    val entries: List<YouTubeHistoryEntry>,
    val complete: Boolean,
)

data class YouTubeSearchHistoryEntry(
    val query: String,
    val feedbackToken: String?,
)

data class SongPlayerInformation(
    val title: String? = null,
    val artist: String? = null,
    val thumbnail: String? = null,
    val durationSeconds: Long? = null,
    val viewCount: Long? = null,
    val musicVideoType: String? = null,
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

internal data class SongVoteBatchResult(
    val authenticated: Boolean,
    val succeededIds: List<String>,
)

data class UploadSongResult(
    val success: Boolean,
    val errorMessage: String? = null,
)

data class LibraryItemsResult(
    val items: List<YTItem>,
    val complete: Boolean,
    val unresolvedPlaylistEditabilityIds: Set<String> = emptySet(),
)

fun Map<String, List<YTItem>>.playlistSongs(): List<SongItem> {
    fun List<YTItem>.asSongs(): List<SongItem> =
        mapNotNull { item ->
            when (item) {
                is SongItem -> item
                is EpisodeItem -> item.toSongItem()
                else -> null
            }
        }

    val namedTracks = (get("Tracks").orEmpty() + get("Continuation").orEmpty()).asSongs()
    if (namedTracks.isNotEmpty()) return namedTracks.distinctBy { it.id }

    return entries
        .asSequence()
        .filterNot { (section) ->
            section.equals("header", ignoreCase = true) || section.contains("suggest", ignoreCase = true)
        }.flatMap { (_, items) -> items.asSequence() }
        .mapNotNull { item ->
            when (item) {
                is SongItem -> item
                is EpisodeItem -> item.toSongItem()
                else -> null
            }
        }.distinctBy { it.id }
        .toList()
}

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
    val continuation = shelf.findContinuationToken()
    return SearchContinuationShelf(
        items = contents.filterNot { "continuationItemRenderer" in it },
        continuation = continuation,
    )
}

private fun JsonObject?.bestChannelThumbnailUrl(): String? {
    fun fromThumbnails(element: JsonElement?): String? {
        val objectValue = element as? JsonObject ?: return null
        return objectValue["thumbnails"]
            ?.jsonArray
            ?.lastOrNull()
            ?.jsonObject
            ?.get("url")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: objectValue["sources"]
                ?.jsonArray
                ?.lastOrNull()
                ?.jsonObject
                ?.get("url")
                ?.jsonPrimitive
                ?.contentOrNull
            ?: objectValue["url"]?.jsonPrimitive?.contentOrNull
    }

    fun fromAvatarObject(element: JsonElement?): String? {
        val objectValue = element as? JsonObject ?: return null
        return fromThumbnails(objectValue)
            ?: fromThumbnails(objectValue["thumbnail"])
            ?: fromThumbnails(objectValue["musicThumbnailRenderer"])
            ?: fromThumbnails(objectValue["croppedSquareThumbnailRenderer"])
            ?: fromThumbnails(objectValue["avatar"])
            ?: fromThumbnails(objectValue["image"])
            ?: fromThumbnails(objectValue["avatarViewModel"])
            ?: fromThumbnails(objectValue["channelAvatarViewModel"])
    }

    fun findAvatar(element: JsonElement?): String? =
        when (element) {
            is JsonObject -> {
                element.entries.firstNotNullOfOrNull { (key, value) ->
                    val keyIsAvatar =
                        key.contains("avatar", ignoreCase = true) ||
                            key.contains("profilePhoto", ignoreCase = true) ||
                            key.contains("channelPhoto", ignoreCase = true)
                    if (keyIsAvatar) fromAvatarObject(value) ?: findAvatar(value) else findAvatar(value)
                }
            }

            is JsonArray -> {
                element.firstNotNullOfOrNull(::findAvatar)
            }

            else -> {
                null
            }
        }

    val root = this ?: return null
    val direct =
        listOf(
            "channelAvatarViewModel",
            "avatarViewModel",
            "thumbnail",
            "foregroundThumbnail",
            "musicThumbnailRenderer",
            "backgroundImage",
        ).firstNotNullOfOrNull { key -> fromAvatarObject(root[key]) }
    return (direct ?: findAvatar(root))?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")
}

class YouTubeRepository(
    private val innerTube: InnerTube,
    private val streamResolverProvider: () -> StreamResolver? = { null },
) {
    companion object {
        private const val TAG = "YouTubeRepository"
        private const val UPLOAD_TRACKS_BROWSE_ID = "FEmusic_library_privately_owned_tracks"
        private const val MAX_UPLOAD_BYTES = 314_572_800L
        private val SUPPORTED_UPLOAD_EXTENSIONS = setOf("mp3", "m4a", "wma", "flac", "ogg")
        private const val PLAYLIST_EDIT_THROTTLE_MS = 500L
    }

    class PlaybackTrackingSession internal constructor(
        internal val snapshot: InnerTube.SessionSnapshot,
    )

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

    private fun JsonArray?.descriptionRunsToTextWithUrls(): String? {
        val runs = this ?: return null
        val raw =
            runs.joinToString("") { runEl ->
                val run = runEl.jsonObject
                val text = run["text"]?.jsonPrimitive?.contentOrNull ?: ""
                val url =
                    run["navigationEndpoint"]
                        ?.jsonObject
                        ?.get("urlEndpoint")
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                if (url != null) {
                    if (text.isNotBlank() && !text.contains("://")) "$text $url" else url
                } else {
                    text
                }
            }
        return raw
            .replace(Regex("\\s*\\(\\s*\\)"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .takeIf { it.isNotBlank() }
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
                    // No nested JSON object to inspect.
                }
            }
        }
        return null
    }

    private fun JsonElement?.findAllObjects(key: String): List<JsonObject> {
        val matches = mutableListOf<JsonObject>()

        fun visit(element: JsonElement) {
            when (element) {
                is JsonObject -> {
                    element[key].asObject()?.let(matches::add)
                    element.values.forEach(::visit)
                }

                is JsonArray -> {
                    element.forEach(::visit)
                }

                else -> {}
            }
        }

        if (this != null) visit(this)
        return matches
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
        fun JsonObject.tabSectionList(): JsonObject? {
            val tabs = this["tabs"]?.jsonArray
            return (
                tabs
                    ?.firstOrNull {
                        it.jsonObject["tabRenderer"]
                            ?.jsonObject
                            ?.get("selected")
                            ?.jsonPrimitive
                            ?.booleanOrNull == true
                    }
                    ?: tabs?.getOrNull(tabIndex)
            )?.jsonObject
                ?.get("tabRenderer")
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("sectionListRenderer")
                ?.jsonObject
        }

        val contents = contents
        return contents?.singleColumnBrowseResultsRenderer?.tabSectionList()
            ?: contents?.twoColumnBrowseResultsRenderer?.tabSectionList()
            ?: contents?.sectionListRenderer
            ?: contents
                ?.twoColumnBrowseResultsRenderer
                ?.get("secondaryContents")
                ?.jsonObject
                ?.get("sectionListRenderer")
                ?.jsonObject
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
            ?: findFirstObject("watchEndpoint")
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

    private fun parseUploadedSongRenderer(renderer: JsonObject): SongItem? {
        val videoId = renderer.uploadVideoId() ?: return null
        val title = renderer.flexColumnTextObject(0).runText() ?: return null
        val artistRuns = renderer.flexColumnTextObject(1)?.get("runs").asArray()
        val albumRuns = renderer.flexColumnTextObject(2)?.get("runs").asArray()
        return SongItem(
            id = videoId,
            title = title,
            thumbnail = renderer.thumbnailUrl(),
            artists = artistRuns.uploadArtists(),
            album = albumRuns.uploadAlbum(),
            duration = parseDurationSeconds(renderer.fixedColumnText(0)),
            isExplicit = renderer.hasExplicitBadge(),
            isUploaded = true,
            explicitness = renderer.hasExplicitBadge(),
            uploadEntityId = renderer.uploadEntityId(),
            musicVideoType = renderer.musicVideoType(),
        )
    }

    private fun parseUploadedSongItems(contents: JsonArray?): List<SongItem> =
        contents
            ?.mapNotNull { item ->
                val itemObject = item.asObject() ?: return@mapNotNull null
                val renderer =
                    itemObject["musicResponsiveListItemRenderer"].asObject()
                        ?: itemObject.takeIf { it.containsKey("flexColumns") }
                        ?: return@mapNotNull null
                parseUploadedSongRenderer(renderer)
            }.orEmpty()

    private fun BrowseResponse.uploadShelfObjects(): List<JsonObject> {
        val roots =
            listOfNotNull(
                contents?.singleColumnBrowseResultsRenderer,
                contents?.twoColumnBrowseResultsRenderer,
                contents?.sectionListRenderer,
                contents?.twoColumnBrowseResultsRenderer?.get("secondaryContents").asObject(),
                continuationContents?.sectionListContinuation,
                continuationContents?.musicShelfContinuation,
            )
        return roots
            .flatMap { root ->
                root.findAllObjects("musicShelfRenderer") +
                    root.findAllObjects("musicPlaylistShelfRenderer")
            }.distinctBy { it.toString() }
    }

    fun setCookie(cookie: String?) {
        innerTube.cookie = cookie
    }

    suspend fun getAccountInfo(): AccountInfo? =
        try {
            val requestSession = innerTube.sessionSnapshot()
            val httpResponse = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
            if (isExpiredYouTubeSessionResponse(
                    httpResponse.status.value,
                    innerTube.hasSapCookieAuth(requestSession),
                    forbiddenExpiresSession = true,
                )
            ) {
                invalidateExpiredSession(requestSession)
                return null
            }
            val info = parseAccountInfoResponse(httpResponse.bodyAsTextLimited(SMALL_RESPONSE_LIMIT))
            if (innerTube.sessionSnapshot() != requestSession) throw CancellationException("YouTube session changed")
            if (info != null) lastAccountInfo = info
            if (info == null) YtLogger.w(TAG, "getAccountInfo: active account details unavailable")
            info
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "getAccountInfo parse failed")
            null
        }

    suspend fun getAccountsList(): List<AccountsListResponse.Account> =
        try {
            val requestSession = innerTube.sessionSnapshot()
            val httpResponse = innerTube.accountsList(YouTubeClient.WEB_REMIX)
            if (httpResponse.status.value == 401) {
                if (isExpiredYouTubeSessionResponse(httpResponse.status.value, innerTube.hasSapCookieAuth())) {
                    invalidateExpiredSession(requestSession)
                }
                return emptyList()
            }
            parseAccountsListResponse(httpResponse.bodyAsTextLimited(SMALL_RESPONSE_LIMIT))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            YtLogger.e(TAG, "getAccountsList parse failed")
            emptyList()
        }

    private fun requireCurrentSession(requestSession: InnerTube.SessionSnapshot) {
        if (innerTube.sessionSnapshot() != requestSession) throw CancellationException("YouTube session changed")
    }

    private fun invalidateExpiredSession(expectedSession: InnerTube.SessionSnapshot? = null) {
        YtLogger.w(TAG, "YouTube session appears expired (401/403 received). Invalidating...")
        val invalidated =
            if (expectedSession == null) {
                invalidateYouTubeSession(innerTube)
                true
            } else {
                invalidateYouTubeSessionIfCurrent(innerTube, expectedSession)
            }
        if (!invalidated) return
        YtLogger.w(TAG, "YouTube session successfully invalidated; prompting user for re-login")
        lastAccountInfo = null
        YouTubeSessionState.notifyExpiredSession()
    }

    suspend fun getHomePageData(
        params: String? = null,
        browseId: String = "FEmusic_home",
        setLogin: Boolean = innerTube.useLoginForBrowse,
    ): HomePageData {
        val httpResponse =
            innerTube.browse(
                YouTubeClient.WEB_REMIX,
                browseId = browseId,
                params = params,
                setLogin = setLogin,
            )
        check(httpResponse.status.isSuccess()) { "Home browse failed with HTTP ${httpResponse.status.value}" }
        val response = httpResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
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
            val setLogin = browseId.startsWith("FEmusic_library") || browseId == "VLSE" || browseId == "VLRDPN"
            val httpResponse =
                innerTube.browse(
                    YouTubeClient.WEB_REMIX,
                    browseId = browseId,
                    params = params,
                    setLogin = setLogin,
                )
            check(httpResponse.status.isSuccess()) { "Browse failed with HTTP ${httpResponse.status.value}" }
            val response = httpResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)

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
        val response = innerTube.browse(YouTubeClient.WEB_REMIX, continuation = token, setLogin = setLogin)
        check(response.status.isSuccess()) { "Browse continuation failed with HTTP ${response.status.value}" }
        return response.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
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

    private fun processShelfToSections(
        shelfObj: JsonObject,
        sections: MutableList<HomeSection>,
        isPersonal: Boolean = false,
    ) {
        val itemSection = shelfObj["itemSectionRenderer"]?.jsonObject
        if (itemSection != null) {
            itemSection["contents"]?.jsonArray?.forEach {
                processShelfToSections(it.jsonObject, sections, isPersonal)
            }
            return
        }

        val isListStyle = shelfObj.containsKey("musicShelfRenderer") || shelfObj.containsKey("musicPlaylistShelfRenderer")
        val shelf =
            shelfObj["musicShelfRenderer"]?.jsonObject
                ?: shelfObj["musicCarouselShelfRenderer"]?.jsonObject
                ?: shelfObj["musicPlaylistShelfRenderer"]?.jsonObject
                ?: shelfObj["gridRenderer"]?.jsonObject
                ?: shelfObj["musicCategoryListRenderer"]?.jsonObject

        if (shelf != null) {
            val title =
                shelf["title"]?.jsonObject.runText()
                    ?: shelf["header"]
                        ?.jsonObject
                        ?.get(
                            "musicCarouselShelfBasicHeaderRenderer",
                        )?.jsonObject
                        ?.get("title")
                        ?.jsonObject
                        .runText()
                    ?: shelf["header"]
                        ?.jsonObject
                        ?.get(
                            "gridHeaderRenderer",
                        )?.jsonObject
                        ?.get("title")
                        ?.jsonObject
                        .runText()

            val subtitle =
                shelf["header"]
                    ?.jsonObject
                    ?.get(
                        "musicCarouselShelfBasicHeaderRenderer",
                    )?.jsonObject
                    ?.get(
                        "strapline",
                    )?.jsonObject
                    .runText()

            val endpoint = shelf.shelfNavigationEndpoint()

            val browseId = endpoint.browseId()
            val sectionParams = endpoint.browseParams()

            val itemsArray = shelf["contents"]?.jsonArray ?: shelf["items"]?.jsonArray
            val shelfContinuation = itemsArray?.findContinuationToken()
            val items =
                itemsArray?.mapNotNull { item ->
                    val itemObj = item.jsonObject
                    parseItem(
                        itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                            ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                            ?: itemObj["musicNavigationButtonRenderer"]?.jsonObject
                            ?: itemObj["musicCategoryListItemRenderer"]?.jsonObject
                            ?: itemObj,
                    )
                } ?: emptyList()

            if (items.isNotEmpty()) {
                sections.add(
                    HomeSection(
                        title.orEmpty(),
                        items,
                        subtitle,
                        browseId,
                        sectionParams,
                        isListStyle,
                        isCategoryComponent = shelfObj.containsKey("musicCategoryListRenderer"),
                        isMultiRow =
                            shelf["numItemsPerColumn"]
                                ?.jsonPrimitive
                                ?.contentOrNull
                                ?.toIntOrNull()
                                ?.let { it > 1 } == true,
                        continuation = shelfContinuation,
                        hasTitle = title != null,
                        isPersonal = isPersonal && isListStyle,
                    ),
                )
            }
        }
    }

    suspend fun getLibrary(): YouTubeDataPage<YTItem> =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "FEmusic_library_landing",
                        setLogin = true,
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
            val parsed = parseBrowseResponse(response)
            YouTubeDataPage(parsed.sections.values.flatten(), parsed.continuation)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            YouTubeDataPage(emptyList())
        }

    suspend fun getCompleteLibraryItemsResult(): LibraryItemsResult {
        val requestSession = innerTube.sessionSnapshot()
        if (!innerTube.hasSapCookieAuth(requestSession)) return LibraryItemsResult(getLibrary().items, complete = true)
        val results =
            listOf(
                "FEmusic_liked_videos",
                "FEmusic_liked_albums",
                "FEmusic_library_corpus_artists",
                "FEmusic_liked_playlists",
            ).map { browseId ->
                try {
                    Result.success(getAllBrowseItems(browseId, requestSession = requestSession))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        requireCurrentSession(requestSession)
        val unresolvedPlaylistEditabilityIds = mutableSetOf<String>()
        val items =
            results.flatMap { it.getOrNull()?.items.orEmpty() }.distinctBy { it.id }.map { item ->
                if (item is PlaylistItem && item.isUserPlaylist()) {
                    item
                        .withResolvedEditability(requestSession)
                        .also { resolution ->
                            if (!resolution.resolved) unresolvedPlaylistEditabilityIds += item.id
                        }.playlist
                } else {
                    item
                }
            }
        requireCurrentSession(requestSession)
        return LibraryItemsResult(
            items = items,
            complete = results.all { it.getOrNull()?.complete == true } && unresolvedPlaylistEditabilityIds.isEmpty(),
            unresolvedPlaylistEditabilityIds = unresolvedPlaylistEditabilityIds,
        )
    }

    suspend fun getCompleteLibraryItems(): List<YTItem> = getCompleteLibraryItemsResult().items

    private suspend fun getAllBrowseItems(
        browseId: String,
        params: String? = null,
        requestSession: InnerTube.SessionSnapshot = innerTube.sessionSnapshot(),
    ): PaginationResult<YTItem> {
        requireCurrentSession(requestSession)
        val httpResponse =
            innerTube
                .browse(YouTubeClient.WEB_REMIX, browseId = browseId, params = params, setLogin = true)
        requireCurrentSession(requestSession)
        check(httpResponse.status.isSuccess()) { "Library browse failed with HTTP ${httpResponse.status.value}" }
        val first = parseBrowseResponse(httpResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT))
        requireCurrentSession(requestSession)
        return collectPages(
            initial = ParsedPage(first.sections.values.flatten(), first.continuation, first.continuationAmbiguous),
            maxRequests = Int.MAX_VALUE,
        ) { continuation ->
            requireCurrentSession(requestSession)
            val nextResponse =
                innerTube
                    .browse(YouTubeClient.WEB_REMIX, continuation = continuation, setLogin = true)
            requireCurrentSession(requestSession)
            check(nextResponse.status.isSuccess()) { "Library continuation failed with HTTP ${nextResponse.status.value}" }
            val next = parseBrowseResponse(nextResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT))
            requireCurrentSession(requestSession)
            ParsedPage(next.sections.values.flatten(), next.continuation, next.continuationAmbiguous)
        }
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
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
            val shelves = response.uploadShelfObjects()
            shelves.forEach { shelf ->
                songs += parseUploadedSongItems(shelf["contents"].asArray())
            }
            // Some accounts return upload rows outside the expected tab/shelf path.
            if (songs.isEmpty()) {
                val roots =
                    listOfNotNull(
                        response.contents?.singleColumnBrowseResultsRenderer,
                        response.contents?.twoColumnBrowseResultsRenderer,
                        response.contents?.sectionListRenderer,
                    )
                roots.forEach { root ->
                    root.findAllObjects("musicResponsiveListItemRenderer").forEach { renderer ->
                        parseUploadedSongRenderer(renderer)?.let(songs::add)
                    }
                }
            }
            var continuation = shelves.firstNotNullOfOrNull { it.continuationToken() }
            while (continuation != null && (limit == null || songs.size < limit)) {
                val continuationResponse =
                    innerTube
                        .browse(
                            YouTubeClient.WEB_REMIX,
                            continuation = continuation,
                            setLogin = true,
                        ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
                val continuationShelves = continuationResponse.uploadShelfObjects()
                continuationShelves.forEach { shelf ->
                    songs += parseUploadedSongItems(shelf["contents"].asArray())
                }
                if (continuationShelves.isEmpty()) {
                    continuationResponse.continuationContents?.musicShelfContinuation?.let { shelf ->
                        songs += parseUploadedSongItems(shelf["contents"].asArray())
                    }
                }
                continuation = continuationShelves.firstNotNullOfOrNull { it.continuationToken() }
            }

            val distinctSongs = songs.distinctBy { it.id }
            if (limit == null) distinctSongs else distinctSongs.take(limit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "getLibraryUploadSongs failed type=${e::class.simpleName ?: "unknown"}")
            emptyList()
        }

    suspend fun getArtist(channelId: String): ArtistPageResult =
        try {
            val sectionBrowseIds = mutableMapOf<String, Pair<String?, String?>>()
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = channelId,
                        setLogin = true,
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
            val parsed = parseBrowseResponse(response, sectionBrowseIds)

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
            val h =
                header?.musicImmersiveHeaderRenderer
                    ?: header?.musicVisualHeaderRenderer
                    ?: header?.musicHeaderRenderer
                    ?: header?.musicDetailHeaderRenderer
                    ?: header?.musicResponsiveHeaderRenderer
                    ?: responsiveHeader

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
                    ?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")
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
                        ?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")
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
                        ?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")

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
                    ?.descriptionRunsToTextWithUrls()

            val monthlyListeners =
                h
                    ?.get("monthlyListenerCount")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::monthlyListenersCount)

            val exactArtistItem =
                parsed.sections.values
                    .asSequence()
                    .flatten()
                    .filterIsInstance<ArtistItem>()
                    .firstOrNull { it.id == channelId }

            val exactSongArtist =
                parsed.sections.values
                    .asSequence()
                    .flatten()
                    .filterIsInstance<SongItem>()
                    .flatMap { it.artists }
                    .firstOrNull { it.id == channelId }

            val exactAlbumArtist =
                parsed.sections.values
                    .asSequence()
                    .flatten()
                    .filterIsInstance<AlbumItem>()
                    .flatMap { it.artists }
                    .firstOrNull { it.id == channelId }

            val exactTitle = exactArtistItem?.title ?: exactSongArtist?.name ?: exactAlbumArtist?.name
            val exactThumbnail = exactArtistItem?.thumbnail ?: exactSongArtist?.thumbnail ?: exactAlbumArtist?.thumbnail

            val dominantArtist =
                parsed.sections.values
                    .asSequence()
                    .flatten()
                    .flatMap { item ->
                        when (item) {
                            is SongItem -> item.artists.asSequence()
                            is AlbumItem -> item.artists.asSequence()
                            else -> emptySequence()
                        }
                    }.filter { it.name.isNotBlank() }
                    .groupingBy { it.name }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key

            val dominantArtistItem =
                dominantArtist?.let { name ->
                    parsed.sections.values
                        .asSequence()
                        .flatten()
                        .flatMap { item ->
                            when (item) {
                                is SongItem -> item.artists.asSequence()
                                is AlbumItem -> item.artists.asSequence()
                                else -> emptySequence()
                            }
                        }.firstOrNull { it.name == name }
                }

            val headerTitle =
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

            val title =
                headerTitle
                    ?: exactTitle
                    ?: response.pageTitle()
                    ?: dominantArtist
                    ?: channelId.takeUnless { it.startsWith("UC") }
                    ?: ""

            var artistThumbnail =
                h.bestChannelThumbnailUrl()
                    ?: exactThumbnail
                    ?: dominantArtistItem?.thumbnail
                    ?: parsed.sections.values
                        .asSequence()
                        .flatten()
                        .mapNotNull { item ->
                            when (item) {
                                is ArtistItem -> item.thumbnail.takeIf { !it.isNullOrBlank() }
                                is SongItem -> item.artists.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
                                is AlbumItem -> item.artists.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
                                else -> null
                            }
                        }.firstOrNull { !it.isNullOrBlank() }

            if (artistThumbnail == null && title.isNotBlank()) {
                artistThumbnail = fetchArtistIconFromITunes(title, innerTube.httpClient)
            }

            val viewCount =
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
                    ?.get("contents")
                    ?.jsonArray
                    ?.firstNotNullOfOrNull { element ->
                        element.jsonObject["musicDescriptionShelfRenderer"]
                            ?.jsonObject
                            ?.get("subheader")
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    }

            val artistInfo =
                ArtistItem(
                    id = channelId,
                    title = title,
                    thumbnail = artistThumbnail,
                    subscribers = subscribers,
                    banner = banner,
                    description = description,
                    monthlyListeners = monthlyListeners,
                    viewCount = viewCount,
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
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            YtLogger.e(TAG, "getArtist failed type=${error::class.simpleName ?: "unknown"}")
            ArtistPageResult(emptyMap())
        }

    suspend fun getArtistSongs(channelId: String): List<SongItem> =
        getArtist(channelId)
            .sections
            .values
            .flatten()
            .filterIsInstance<SongItem>()
            .distinctBy { it.id }

    suspend fun getPlaylist(
        playlistId: String,
        applyContentFilters: Boolean = true,
    ): Map<String, List<YTItem>> {
        val id = playlistId.toPlaylistBrowseId()
        val requestSession = innerTube.sessionSnapshot()
        return try {
            requireCurrentSession(requestSession)
            val httpResponse =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = id,
                        setLogin = true,
                    )
            requireCurrentSession(requestSession)
            check(httpResponse.status.isSuccess()) { "Playlist browse failed with HTTP ${httpResponse.status.value}" }
            val response = httpResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
            requireCurrentSession(requestSession)
            val parsed = parseBrowseResponse(response)

            val header = response.header
            var title: String? = null
            var thumbnail: String? = null
            var author: String? = null
            var description: String? = null

            val responseText = response.toString()
            var isEditable = responseText.hasPlaylistEditControls()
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

            if (title == null && parsed.sections.values.all(List<YTItem>::isEmpty) && parsed.continuationBranches.isEmpty()) {
                return emptyMap()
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

            val continuationPages =
                collectPageBranches(
                    initial = BranchingParsedPage(emptyList(), parsed.continuationBranches),
                ) { branch ->
                    requireCurrentSession(requestSession)
                    val contResponse =
                        innerTube.browse(
                            YouTubeClient.WEB_REMIX,
                            continuation = branch.token,
                            setLogin = true,
                        )
                    requireCurrentSession(requestSession)
                    check(contResponse.status.isSuccess()) {
                        "Playlist continuation failed with HTTP ${contResponse.status.value}"
                    }
                    val contParsed = parseBrowseResponse(contResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT))
                    requireCurrentSession(requestSession)
                    val inheritedTitle = branch.sectionTitle
                    val normalizedSections =
                        if (inheritedTitle != null && "Continuation" in contParsed.sections) {
                            contParsed.sections.toMutableMap().apply {
                                val inheritedItems = remove("Continuation").orEmpty()
                                this[inheritedTitle] = this[inheritedTitle].orEmpty() + inheritedItems
                            }
                        } else {
                            contParsed.sections
                        }
                    val normalizedParsed = contParsed.copy(sections = normalizedSections)
                    val nextBranches =
                        contParsed.continuationBranches.mapTo(linkedSetOf()) { next ->
                            if (next.sectionTitle == null) next.copy(sectionTitle = inheritedTitle) else next
                        }
                    BranchingParsedPage(listOf(normalizedParsed), nextBranches)
                }
            if (!continuationPages.complete) {
                YtLogger.w(
                    TAG,
                    "Playlist pagination ended before the final page; returning ${continuationPages.items.size} partial items",
                )
            }
            continuationPages.items.forEach { continuationPage ->
                continuationPage.sections.forEach { (key, items) ->
                    if (items.isNotEmpty()) {
                        val existing = sections[key] ?: emptyList()
                        sections[key] = existing + items
                    }
                }
            }

            requireCurrentSession(requestSession)
            if (applyContentFilters) BlockedContent.filterItemSections(sections) else sections
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            YtLogger.e(TAG, "getPlaylist failed type=${error::class.simpleName ?: "unknown"}")
            emptyMap()
        }
    }

    suspend fun getPlaylistPage(
        playlistId: String,
        continuation: String? = null,
    ): YouTubeDataPage<YTItem> {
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
        val response = httpResponse.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
        val parsed = parseBrowseResponse(response)
        return YouTubeDataPage(
            items = BlockedContent.filterItems(parsed.sections.values.flatten()),
            continuation = parsed.continuation,
        )
    }

    suspend fun playlistSongIds(playlistId: String): Set<String> {
        var continuation: String? = null
        val seenContinuations = mutableSetOf<String>()
        val songIds = mutableSetOf<String>()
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
            val parsed = parseBrowseResponse(response.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT))
            parsed.sections.values
                .flatten()
                .filterIsInstance<SongItem>()
                .mapTo(songIds, SongItem::id)
            continuation = parsed.continuation
        } while (continuation != null && seenContinuations.add(continuation))
        return songIds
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
            val parsed = parseBrowseResponse(response.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT))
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
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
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
                        channelId = podcastAuthor?.id?.takeIf { it.startsWith("UC") },
                        episodeCount = episodes.size.takeIf { it > 0 }?.toString(),
                    ),
                episodes = episodes,
                description = description,
                saved = saved,
                continuation = parsed.continuation,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "getPodcast failed type=${e::class.simpleName ?: "unknown"}")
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
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
            val parsedItem = parsedEpisodeFromBrowse(response, episodeId)
            parsedItem ?: parseBrowseResponse(response)
                .sections.values
                .flatten()
                .filterIsInstance<EpisodeItem>()
                .firstOrNull()
        } catch (e: CancellationException) {
            throw e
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
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getLibraryPodcastsForSync(): List<PodcastItem> {
        require(innerTube.hasSapCookieAuth()) { "YouTube Music sign-in is required" }
        val result = getAllBrowseItems("FEmusic_library_non_music_audio_list")
        check(result.complete) { "Podcast library pagination ended before the final page" }
        return result.items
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
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSavedEpisodesForSync(): List<EpisodeItem> {
        require(innerTube.hasSapCookieAuth()) { "YouTube Music sign-in is required" }
        val result = getAllBrowseItems("VLSE")
        check(result.complete) { "Saved episode pagination ended before the final page" }
        return result.items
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "setPodcastSaved failed type=${e::class.simpleName ?: "unknown"}")
            false
        }

    suspend fun saveEpisode(episodeId: String): Boolean =
        try {
            val response = innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, "SE", episodeId.removePrefix("MPED"))
            check(response.status.isSuccess()) { "Episode save failed with HTTP ${response.status.value}" }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "saveEpisode failed type=${e::class.simpleName ?: "unknown"}")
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
        } catch (e: CancellationException) {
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
            val result = getAllBrowseItems(browseId, params)
            check(result.complete) { "Browse pagination ended before the final page" }
            result.items
        } catch (e: CancellationException) {
            throw e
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
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)

            val urlCanonical =
                response.microformat
                    ?.get(
                        "microformatDataRenderer",
                    )?.jsonObject
                    ?.get("urlCanonical")
                    ?.jsonPrimitive
                    ?.contentOrNull
            val playlistId =
                urlCanonical?.playlistIdFromCanonicalUrl()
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
                        if (name != null &&
                            (id == null || id.startsWith("UC") || id.startsWith("FEmusic_library_privately_owned_artist"))
                        ) {
                            parsedArtists.add(Pair(id, name))
                        }
                    }
                }
            } else if (subtitleRuns != null) {
                val artistRun =
                    subtitleRuns.firstOrNull { run ->
                        val runObj = run.jsonObject
                        val id =
                            runObj["navigationEndpoint"]
                                ?.jsonObject
                                ?.get(
                                    "browseEndpoint",
                                )?.jsonObject
                                ?.get("browseId")
                                ?.jsonPrimitive
                                ?.contentOrNull
                        id?.startsWith("UC") == true || id?.startsWith("FEmusic_library_privately_owned_artist") == true
                    } ?: subtitleRuns.getOrNull(2)

                if (artistRun != null) {
                    val runObj = artistRun.jsonObject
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
                    if (name != null) {
                        val validId = id?.takeIf { it.startsWith("UC") || it.startsWith("FEmusic_library_privately_owned_artist") }
                        parsedArtists.add(Pair(validId, name))
                    }
                }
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
                    ?.descriptionRunsToTextWithUrls()

            val albumItem =
                AlbumItem(
                    id = albumId,
                    title = title,
                    thumbnail = thumbnail,
                    artists = artists,
                    year = year,
                    playlistId = playlistId,
                )

            val secondaryContents =
                response.contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.get("secondaryContents")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray ?: JsonArray(emptyList())

            val songsShelf =
                secondaryContents
                    .mapNotNull {
                        it.jsonObject["musicShelfRenderer"]?.jsonObject
                            ?: it.jsonObject["musicPlaylistShelfRenderer"]?.jsonObject
                    }.firstOrNull()

            val songs =
                getAlbumSongs(playlistId, albumItem).ifEmpty {
                    if (songsShelf != null) {
                        val directSongs = mutableListOf<SongItem>()
                        val shelfContents = songsShelf["contents"]?.jsonArray ?: emptyList()
                        shelfContents.forEach {
                            val item = parseItem(it.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                            if (item is SongItem) {
                                directSongs.add(
                                    item.copy(
                                        album = AlbumTiny(albumItem.id, albumItem.title),
                                        thumbnail = item.thumbnail ?: albumItem.thumbnail,
                                    ),
                                )
                            }
                        }
                        directSongs
                    } else {
                        emptyList()
                    }
                }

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
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getAlbumVideoPage(albumId: String): AlbumPage? {
        return try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = albumId,
                        setLogin = true,
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)

            val secondaryContents =
                response.contents
                    ?.twoColumnBrowseResultsRenderer
                    ?.get("secondaryContents")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray ?: JsonArray(emptyList())

            val songsShelf =
                secondaryContents
                    .mapNotNull {
                        it.jsonObject["musicShelfRenderer"]?.jsonObject
                            ?: it.jsonObject["musicPlaylistShelfRenderer"]?.jsonObject
                    }.firstOrNull() ?: return null

            val directSongs = mutableListOf<SongItem>()
            val shelfContents = songsShelf["contents"]?.jsonArray ?: emptyList()
            shelfContents.forEach {
                val item = parseItem(it.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                if (item is SongItem) {
                    directSongs.add(item)
                }
            }
            if (directSongs.isEmpty()) return null

            AlbumPage(
                album = AlbumItem(id = albumId, title = "", thumbnail = null, artists = emptyList()),
                songs = directSongs,
            )
        } catch (e: CancellationException) {
            throw e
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
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)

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

            val continuationPages =
                collectPages(
                    initial =
                        ParsedPage(
                            emptyList(),
                            shelf.findContinuationToken(),
                            shelf.findContinuationTokens().size > 1,
                        ),
                    maxRequests = Int.MAX_VALUE,
                ) { continuation ->
                    val response =
                        innerTube.browse(
                            YouTubeClient.WEB_REMIX,
                            continuation = continuation,
                            setLogin = true,
                        )
                    check(response.status.isSuccess()) {
                        "Album continuation failed with HTTP ${response.status.value}"
                    }
                    val parsed = parseBrowseResponse(response.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT))
                    val pageSongs =
                        parsed.sections.values
                            .flatten()
                            .filterIsInstance<SongItem>()
                            .map { song ->
                                song.copy(
                                    album = AlbumTiny(album.id, album.title),
                                    thumbnail = song.thumbnail ?: album.thumbnail,
                                )
                            }
                    ParsedPage(pageSongs, parsed.continuation, parsed.continuationAmbiguous)
                }
            check(continuationPages.complete) { "Album pagination ended before the final page" }
            songs += continuationPages.items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException("Unable to load complete album tracks", e)
        }
        return songs.mapIndexed { index, song ->
            song.copy(
                year = album.year?.toIntOrNull(),
                trackNumber = index + 1,
                totalTrackCount = songs.size,
            )
        }
    }

    suspend fun search(
        query: String,
        recordSearchHistory: Boolean = true,
    ): List<YTItem> =
        try {
            val response =
                innerTube
                    .search(YouTubeClient.WEB_REMIX, query = query, setLogin = recordSearchHistory)
                    .bodyLimited<JsonObject>(FEED_RESPONSE_LIMIT)
            BlockedContent.filterItems(parseSearchResponse(response))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSearchSummary(
        query: String,
        recordSearchHistory: Boolean = true,
    ): SearchSummaryPage =
        try {
            val response =
                innerTube
                    .search(YouTubeClient.WEB_REMIX, query = query, setLogin = recordSearchHistory)
                    .bodyLimited<JsonObject>(FEED_RESPONSE_LIMIT)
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
            val shelfSummaries = mutableListOf<Pair<String, List<YTItem>>>()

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
                        val ytItem =
                            parseItem(
                                itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                                    ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                                    ?: itemObj,
                            )
                        if (ytItem is SongItem && ytItem.artists.isEmpty() && cardItem is ArtistItem) {
                            allItems.add(
                                ytItem.copy(
                                    artists = listOf(ArtistTiny(id = cardItem.id, name = cardItem.title, thumbnail = cardItem.thumbnail)),
                                ) to "Top result related",
                            )
                        } else if (ytItem != null) {
                            allItems.add(ytItem to "Top result related")
                        }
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
                        if (items.isNotEmpty() && !title.equals("Profiles", ignoreCase = true)) {
                            shelfSummaries.add(title to items)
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
                        if (typeLabel != "Profile") {
                            allItems.add(ytItem to typeLabel)
                        }
                    }
                }
            }

            val topItems = mutableListOf<YTItem>()
            val unlabeledItems = mutableListOf<YTItem>()
            val categoryItems = mutableMapOf<String, MutableList<YTItem>>()
            for ((item, label) in allItems) {
                when (label) {
                    "Top result", "Top result related" -> topItems.add(item)
                    "Single" -> categoryItems.getOrPut("Album") { mutableListOf() }.add(item)
                    null -> unlabeledItems.add(item)
                    else -> categoryItems.getOrPut(label) { mutableListOf() }.add(item)
                }
            }

            if (topItems.isNotEmpty()) {
                mergeSummary(summaries, "", topItems)
            }

            shelfSummaries.forEach { (title, items) ->
                mergeSummary(summaries, title, items)
            }

            if (unlabeledItems.isNotEmpty()) {
                groupItemsByType(unlabeledItems).forEach { mergeSummary(summaries, it.title, it.items) }
            }
            val categoryOrder = listOf("Song", "Video", "Album", "Artist", "Playlist", "Podcast")
            val categoryTitles =
                mapOf(
                    "Song" to "Songs",
                    "Video" to "Videos",
                    "Album" to "Albums",
                    "Artist" to "Artists",
                    "Playlist" to "Playlists",
                    "Podcast" to "Podcasts",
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
        } catch (e: CancellationException) {
            throw e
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
                            item.isVideoSong -> "Videos"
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
                    .bodyLimited<JsonObject>(SMALL_RESPONSE_LIMIT)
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
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SearchSuggestions(queries = emptyList(), recommendedItems = emptyList())
        }

    suspend fun getSearchHistory(): List<YouTubeSearchHistoryEntry>? {
        if (!innerTube.hasSapCookieAuth()) return null
        return try {
            val response =
                innerTube
                    .getSearchSuggestions(YouTubeClient.WEB_REMIX, input = "", setLogin = true)
                    .bodyLimited<JsonObject>(SMALL_RESPONSE_LIMIT)
            val currentRenderers = response.findAllObjects("historySuggestionRenderer").map { it to true }
            val legacyRenderers = response.findAllObjects("searchSuggestionRenderer").map { it to false }
            (currentRenderers + legacyRenderers)
                .mapNotNull { (renderer, isHistoryRenderer) ->
                    val feedbackToken =
                        renderer["serviceEndpoint"]?.jsonObject.feedbackToken()
                            ?: renderer["defaultServiceEndpoint"]?.jsonObject.feedbackToken()
                            ?: renderer["toggledServiceEndpoint"]?.jsonObject.feedbackToken()
                            ?: renderer
                                .findFirstObject("feedbackEndpoint")
                                ?.get("feedbackToken")
                                ?.jsonPrimitive
                                ?.contentOrNull
                    val iconType =
                        renderer["icon"]
                            ?.jsonObject
                            ?.get("iconType")
                            ?.jsonPrimitive
                            ?.contentOrNull
                    if (!isHistoryRenderer && iconType != "HISTORY" && iconType != "SEARCH_HISTORY" && feedbackToken == null) {
                        return@mapNotNull null
                    }
                    val query =
                        renderer["suggestion"]?.jsonObject.runText()
                            ?: renderer["navigationEndpoint"]
                                ?.jsonObject
                                ?.get("searchEndpoint")
                                ?.jsonObject
                                ?.get("query")
                                ?.jsonPrimitive
                                ?.contentOrNull
                    query
                        ?.trim()
                        ?.takeIf(String::isNotEmpty)
                        ?.let { YouTubeSearchHistoryEntry(it, feedbackToken) }
                }.distinctBy { it.query.lowercase() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun removeSearchHistoryItems(feedbackTokens: List<String>) {
        val tokens = feedbackTokens.filter(String::isNotBlank).distinct()
        if (tokens.isEmpty()) return
        val response = innerTube.feedback(YouTubeClient.WEB_REMIX, tokens)
        check(response.status.isSuccess()) { "Search history removal failed with HTTP ${response.status.value}" }
    }

    suspend fun clearSearchHistory(initialFeedbackTokens: List<String>) {
        var tokens = initialFeedbackTokens.filter(String::isNotBlank).distinct()
        val removedTokens = mutableSetOf<String>()
        var staleReads = 0
        repeat(MAX_SEARCH_HISTORY_CLEAR_PAGES) {
            if (tokens.isEmpty()) {
                tokens = getSearchHistory()?.mapNotNull(YouTubeSearchHistoryEntry::feedbackToken).orEmpty()
                if (tokens.isEmpty()) return
            }
            val pending = tokens.filterNot(removedTokens::contains)
            if (pending.isEmpty()) {
                if (++staleReads >= MAX_STALE_SEARCH_HISTORY_READS) error("Search history removal made no progress")
            } else {
                removeSearchHistoryItems(pending)
                removedTokens += pending
                staleReads = 0
            }
            tokens = emptyList()
            delay(200.milliseconds)
        }
        error("Search history exceeds the clear limit")
    }

    suspend fun searchFiltered(
        query: String,
        filter: SearchFilter,
        continuation: String? = null,
        recordSearchHistory: Boolean = true,
    ): SearchResultPage =
        try {
            val response =
                if (continuation != null) {
                    innerTube
                        .search(
                            YouTubeClient.WEB_REMIX,
                            continuation = continuation,
                            setLogin = recordSearchHistory,
                        ).bodyLimited<JsonObject>(FEED_RESPONSE_LIMIT)
                } else {
                    innerTube
                        .search(
                            YouTubeClient.WEB_REMIX,
                            query = query,
                            params = filter.value,
                            setLogin = recordSearchHistory,
                        ).bodyLimited<JsonObject>(FEED_RESPONSE_LIMIT)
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

            val shelves =
                contents
                    ?.flatMap { section ->
                        val sectionObj = section.jsonObject
                        buildList {
                            sectionObj["musicShelfRenderer"]?.jsonObject?.let(::add)
                            sectionObj["musicPlaylistShelfRenderer"]?.jsonObject?.let(::add)
                            sectionObj["musicCarouselShelfRenderer"]?.jsonObject?.let(::add)
                            sectionObj["itemSectionRenderer"]
                                ?.jsonObject
                                ?.get("contents")
                                ?.jsonArray
                                ?.forEach { nested ->
                                    val nestedObj = nested.jsonObject
                                    nestedObj["musicShelfRenderer"]?.jsonObject?.let(::add)
                                    nestedObj["musicPlaylistShelfRenderer"]?.jsonObject?.let(::add)
                                    nestedObj["musicCarouselShelfRenderer"]?.jsonObject?.let(::add)
                                }
                        }
                    }?.distinctBy { it.toString() }
                    .orEmpty()

            shelves.forEach { shelf ->
                shelf["contents"]?.jsonArray?.forEach { item ->
                    parseItem(item.jsonObject)?.let { items.add(it) }
                }
            }

            if (shelves.isEmpty()) {
                contents?.forEach { section ->
                    val sectionObj = section.jsonObject
                    sectionObj["itemSectionRenderer"]
                        ?.jsonObject
                        ?.get("contents")
                        ?.jsonArray
                        ?.forEach { item ->
                            parseItem(item.jsonObject)?.let(items::add)
                        }
                }
            }

            // Some filtered searches (especially Profiles and Podcasts) put their
            // result renderer below extra itemSection/carousel wrappers. Walk the
            // response as a fallback instead of assuming the first section shape.
            if (items.isEmpty() || filter in setOf(SearchFilter.PODCAST, SearchFilter.EPISODE, SearchFilter.PROFILE)) {
                fun collectNested(element: JsonElement) {
                    when (element) {
                        is JsonObject -> {
                            if (element.keys.any { it.endsWith("Renderer") }) {
                                parseItem(element)?.let(items::add)
                            }
                            element.values.forEach(::collectNested)
                        }

                        is JsonArray -> {
                            element.forEach(::collectNested)
                        }

                        else -> {}
                    }
                }
                collectNested(response)
            }

            val nextContinuation =
                continuationShelf?.continuation
                    ?: shelves
                        .lastOrNull()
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

            SearchResultPage(
                BlockedContent.filterItems(items.distinctBy { it.id }.filterEpisodeSearchResults(filter)),
                nextContinuation,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SearchResultPage(emptyList(), null)
        }

    /**
     * Loads YouTube Music's RDPN auto-playlist (New Episodes).
     * RDPN is not a normal playlist page: its episode shelves may be nested under
     * tabs, secondaryContents, carousel shelves, or continuationContents.
     */
    suspend fun getNewPodcastEpisodes(): List<SongItem> =
        try {
            val response =
                innerTube
                    .browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = "VLRDPN",
                        setLogin = true,
                    ).bodyLimited<JsonObject>(FEED_RESPONSE_LIMIT)

            val episodes = mutableListOf<SongItem>()

            fun runText(element: JsonElement?): String? =
                (element as? JsonObject)
                    ?.get("runs")
                    ?.let { runsElement ->
                        (runsElement as? JsonArray)
                            ?.joinToString("") { run ->
                                (run as? JsonObject)
                                    ?.get("text")
                                    ?.let { textElement ->
                                        (textElement as? JsonPrimitive)?.contentOrNull
                                    }.orEmpty()
                            }?.takeIf { it.isNotBlank() }
                    }
                    ?: (element as? JsonObject)
                        ?.get("simpleText")
                        ?.let { (it as? JsonPrimitive)?.contentOrNull }

            fun stringValue(element: JsonElement?): String? = (element as? JsonPrimitive)?.contentOrNull

            fun watchEndpoint(renderer: JsonObject): JsonObject? {
                fun findEndpoint(candidate: JsonElement?): JsonObject? {
                    val candidateObject = candidate as? JsonObject ?: return null
                    val direct = candidateObject["watchEndpoint"]?.jsonObject
                    if (direct?.get("videoId") != null) return direct
                    val command = candidateObject["innertubeCommand"]?.jsonObject
                    val commandEndpoint = command?.get("watchEndpoint")?.jsonObject
                    if (commandEndpoint?.get("videoId") != null) return commandEndpoint
                    val commandMetadata = candidateObject["commandMetadata"]?.jsonObject
                    val nestedCommand = commandMetadata?.get("webCommandMetadata")?.jsonObject
                    if (nestedCommand?.get("url") != null) {
                        val url = nestedCommand["url"]?.jsonPrimitive?.contentOrNull
                        val videoId = url?.substringAfter("watch?v=", "")?.substringBefore('&')
                        if (!videoId.isNullOrBlank()) {
                            return buildJsonObject { put("videoId", JsonPrimitive(videoId)) }
                        }
                    }
                    return null
                }

                listOf(
                    renderer["onTap"],
                    renderer["navigationEndpoint"],
                    renderer["playNavigationEndpoint"],
                    renderer["playlistItemData"],
                ).forEach { candidate ->
                    findEndpoint(candidate)?.let { return it }
                }
                return null
            }

            fun thumbnailUrl(renderer: JsonObject): String? {
                val thumbnailContainer = renderer["thumbnailRenderer"]?.jsonObject ?: renderer["thumbnail"]?.jsonObject
                val thumbnails =
                    thumbnailContainer
                        ?.get("musicThumbnailRenderer")
                        ?.jsonObject
                        ?.get("thumbnail")
                        ?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?: thumbnailContainer?.get("thumbnails")?.jsonArray
                return thumbnails
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.let { stringValue(it) }
                    ?.replace(Regex("=w\\d+-h\\d+.*$"), "=s0")
            }

            fun fallbackRdpnItem(element: JsonObject): SongItem? {
                val renderer =
                    element["musicMultiRowListItemRenderer"]?.jsonObject
                        ?: element["musicResponsiveListItemRenderer"]?.jsonObject
                        ?: element["musicTwoRowItemRenderer"]?.jsonObject
                        ?: return null
                val playlistItemData = renderer["playlistItemData"]?.jsonObject
                val endpoint = watchEndpoint(renderer)
                val videoId =
                    endpoint?.get("videoId")?.let(::stringValue)
                        ?: playlistItemData?.get("videoId")?.let(::stringValue)
                        ?: renderer["videoId"]?.let(::stringValue)
                        ?: return null
                val title =
                    runText(renderer["title"])
                        ?: runText(renderer["secondTitle"])
                        ?: renderer["flexColumns"]
                            ?.jsonArray
                            ?.firstOrNull()
                            ?.jsonObject
                            ?.get("musicResponsiveListItemFlexColumnRenderer")
                            ?.jsonObject
                            ?.get("text")
                            ?.let(::runText)
                        ?: return null
                val subtitleRuns =
                    renderer["secondSubtitle"]?.jsonObject?.get("runs")?.jsonArray
                        ?: renderer["secondarySubtitle"]?.jsonObject?.get("runs")?.jsonArray
                        ?: renderer["secondTitle"]?.jsonObject?.get("runs")?.jsonArray
                val artists =
                    subtitleRuns
                        ?.mapNotNull { run ->
                            val runObject = run as? JsonObject ?: return@mapNotNull null
                            val name = runObject["text"]?.let(::stringValue)?.trim().orEmpty()
                            val isDate =
                                name.matches(
                                    Regex(
                                        "(?i)^(?:today|yesterday|just now|\\d+\\s+(?:minute|minutes|hour|hours|day|days|week|weeks|month|months|year|years)\\s+ago|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\s+\\d{1,2}(?:,\\s*\\d{4})?|\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4})$",
                                    ),
                                ) || name.matches(Regex("\\d{4}"))
                            if (name.isBlank() || name == "•" || name == "|" || isDate) return@mapNotNull null
                            ArtistTiny(
                                runObject["navigationEndpoint"]
                                    ?.jsonObject
                                    ?.get("browseEndpoint")
                                    ?.jsonObject
                                    ?.get("browseId")
                                    ?.let(::stringValue),
                                name,
                            )
                        }.orEmpty()
                val durationText =
                    renderer["fixedColumns"]
                        ?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("musicResponsiveListItemFixedColumnRenderer")
                        ?.jsonObject
                        ?.get("text")
                        ?.let(::runText)
                        ?: renderer["playbackProgress"]
                            ?.jsonObject
                            ?.get("musicPlaybackProgressRenderer")
                            ?.jsonObject
                            ?.get("durationText")
                            ?.let(::runText)
                return SongItem(
                    id = videoId,
                    title = title,
                    thumbnail = thumbnailUrl(renderer),
                    artists = artists,
                    album = null,
                    duration = parseDurationSeconds(durationText),
                    playlistSetVideoId =
                        endpoint?.get("playlistSetVideoId")?.let(::stringValue)
                            ?: playlistItemData?.get("playlistSetVideoId")?.let(::stringValue),
                    musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                )
            }

            fun processItem(element: JsonObject) {
                val parsed = parseItem(element)
                when (parsed) {
                    is EpisodeItem -> episodes += parsed.toSongItem()
                    is SongItem -> episodes += parsed.copy(musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE")
                    else -> fallbackRdpnItem(element)?.let { episodes += it }
                }
            }

            fun processShelf(section: JsonObject) {
                listOf("musicShelfRenderer", "musicCarouselShelfRenderer", "musicPlaylistShelfRenderer")
                    .forEach { rendererKey ->
                        section[rendererKey]
                            ?.jsonObject
                            ?.get("contents")
                            ?.jsonArray
                            ?.forEach { item ->
                                val itemObject = item as? JsonObject ?: return@forEach
                                processItem(itemObject)
                            }
                    }
            }

            fun addSectionContents(
                contents: JsonArray?,
                target: MutableList<JsonObject>,
            ) {
                contents?.forEach { section ->
                    (section as? JsonObject)?.let(target::add)
                }
            }

            val allSections = mutableListOf<JsonObject>()
            val contents = response["contents"] as? JsonObject
            val twoColumn = contents?.get("twoColumnBrowseResultsRenderer") as? JsonObject

            val tabSectionContents =
                (
                    (twoColumn?.get("tabs") as? JsonArray)
                        ?.firstOrNull() as? JsonObject
                )?.get("tabRenderer")
                    ?.let { it as? JsonObject }
                    ?.get("content")
                    ?.let { it as? JsonObject }
                    ?.get("sectionListRenderer")
                    ?.let { it as? JsonObject }
                    ?.get("contents")
                    ?.let { it as? JsonArray }
            addSectionContents(tabSectionContents, allSections)

            val secondarySectionContents =
                (twoColumn?.get("secondaryContents") as? JsonObject)
                    ?.get("sectionListRenderer")
                    ?.let { it as? JsonObject }
                    ?.get("contents")
                    ?.let { it as? JsonArray }
            addSectionContents(secondarySectionContents, allSections)

            val singleColumn = contents?.get("singleColumnBrowseResultsRenderer") as? JsonObject
            val singleColumnSectionContents =
                (
                    (singleColumn?.get("tabs") as? JsonArray)
                        ?.firstOrNull() as? JsonObject
                )?.get("tabRenderer")
                    ?.let { it as? JsonObject }
                    ?.get("content")
                    ?.let { it as? JsonObject }
                    ?.get("sectionListRenderer")
                    ?.let { it as? JsonObject }
                    ?.get("contents")
                    ?.let { it as? JsonArray }
            addSectionContents(singleColumnSectionContents, allSections)

            allSections.forEach(::processShelf)

            if (episodes.isEmpty()) {
                fun visit(element: JsonElement) {
                    when (element) {
                        is JsonObject -> {
                            if (
                                element.containsKey("musicMultiRowListItemRenderer") ||
                                element.containsKey("musicResponsiveListItemRenderer") ||
                                element.containsKey("musicTwoRowItemRenderer")
                            ) {
                                processItem(element)
                            }
                            element.values.forEach(::visit)
                        }

                        is JsonArray -> {
                            element.forEach(::visit)
                        }

                        else -> {}
                    }
                }
                visit(response)
            }
            BlockedContent.filterSongs(episodes.distinctBy { it.id })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "getNewPodcastEpisodes failed type=${e::class.simpleName ?: "unknown"}")
            emptyList()
        }

    suspend fun getStreamUrl(videoId: String): String? {
        val startTime =
            kotlin.time.Clock.System
                .now()
                .toEpochMilliseconds()
        YtLogger.d(TAG, "getStreamUrl start")
        val resolver = streamResolverProvider() ?: return null
        return try {
            val resource =
                resolver.resolve(
                    videoId,
                    ContentHints(),
                )
            YtLogger.d(
                TAG,
                "getStreamUrl resolved elapsed=${kotlin.time.Clock.System
                    .now()
                    .toEpochMilliseconds() - startTime}ms",
            )
            resource.url
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "getStreamUrl resolver failed type=${e::class.simpleName ?: "unknown"}")
            null
        }
    }

    suspend fun getSongPlayerInformation(videoId: String): SongPlayerInformation? =
        try {
            val response = innerTube.player(YouTubeClient.WEB, videoId).bodyLimited<PlayerResponse>(PLAYER_NEXT_RESPONSE_LIMIT)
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
                musicVideoType = details.musicVideoType,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    suspend fun getSongWatchInformation(videoId: String): SongWatchInformation? =
        try {
            val response = innerTube.next(YouTubeClient.WEB, videoId = videoId).bodyLimited<JsonObject>(PLAYER_NEXT_RESPONSE_LIMIT)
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
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    suspend fun getSongVoteInformation(videoId: String): SongVoteInformation? =
        try {
            val response =
                innerTube.httpClient
                    .get("https://returnyoutubedislikeapi.com/votes") {
                        parameter("videoId", videoId)
                    }.bodyAsTextLimited(SMALL_RESPONSE_LIMIT)
            val json = Json.parseToJsonElement(response).jsonObject
            SongVoteInformation(
                likeCount = json.longValue("likes"),
                dislikeCount = json.longValue("dislikes"),
                viewCount = json.longValue("viewCount"),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    suspend fun likeVideo(videoId: String) {
        runSongVote { session -> innerTube.likeVideo(YouTubeClient.WEB_REMIX, videoId, session) }
    }

    internal suspend fun likeVideos(
        videoIds: List<String>,
        onLiked: suspend (String) -> Unit = {},
    ): SongVoteBatchResult {
        val requestSession = innerTube.sessionSnapshot()
        if (!innerTube.hasSapCookieAuth(requestSession)) return SongVoteBatchResult(authenticated = false, succeededIds = emptyList())
        val succeeded = mutableListOf<String>()
        videoIds.forEach { videoId ->
            val success =
                try {
                    runSongVote(requestSession) { session -> innerTube.likeVideo(YouTubeClient.WEB_REMIX, videoId, session) }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    false
                }
            if (success) {
                onLiked(videoId)
                succeeded += videoId
            }
        }
        return SongVoteBatchResult(authenticated = true, succeededIds = succeeded)
    }

    suspend fun dislikeVideo(videoId: String) {
        runSongVote { session -> innerTube.dislikeVideo(YouTubeClient.WEB_REMIX, videoId, session) }
    }

    suspend fun unlikeVideo(videoId: String) {
        runSongVote { session -> innerTube.unlikeVideo(YouTubeClient.WEB_REMIX, videoId, session) }
    }

    private suspend fun runSongVote(request: suspend (InnerTube.SessionSnapshot) -> HttpResponse): Boolean =
        runSongVote(innerTube.sessionSnapshot(), request)

    private suspend fun runSongVote(
        requestSession: InnerTube.SessionSnapshot,
        request: suspend (InnerTube.SessionSnapshot) -> HttpResponse,
    ): Boolean {
        if (!innerTube.hasSapCookieAuth(requestSession)) return false
        if (innerTube.sessionSnapshot() != requestSession) throw CancellationException("YouTube session changed")
        val response =
            try {
                request(requestSession)
            } catch (error: ResponseException) {
                if (isExpiredYouTubeSessionResponse(error.response.status.value, hasAuthenticatedSession = true)) {
                    invalidateExpiredSession(requestSession)
                    return false
                }
                throw error
            }
        if (innerTube.sessionSnapshot() != requestSession) throw CancellationException("YouTube session changed")
        if (isExpiredYouTubeSessionResponse(response.status.value, hasAuthenticatedSession = true)) {
            invalidateExpiredSession(requestSession)
            return false
        }
        check(response.status.isSuccess()) { "Song vote failed with HTTP ${response.status.value}" }
        return true
    }

    fun isYouTubeHistoryAvailable(): Boolean = innerTube.hasSapCookieAuth()

    suspend fun uploadSong(
        fileName: String,
        contentLength: Long,
        content: () -> ByteReadChannel,
    ): UploadSongResult =
        try {
            if (!innerTube.hasSapCookieAuth()) {
                return UploadSongResult(false, "Sign in to YouTube Music before uploading songs.")
            }
            val extension = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
            if (extension !in SUPPORTED_UPLOAD_EXTENSIONS) {
                return UploadSongResult(false, "Unsupported file type. Use mp3, m4a, wma, flac, or ogg.")
            }
            if (contentLength <= 0L) return UploadSongResult(false, "The selected file is empty or its size is unavailable.")
            if (contentLength >= MAX_UPLOAD_BYTES) {
                return UploadSongResult(false, "YouTube Music uploads must be smaller than 300 MB.")
            }

            val response = innerTube.uploadSong(fileName, contentLength, content)
            val status = response.status.value
            response.bodyAsChannel().cancel(null)
            if (status in 200..299) {
                UploadSongResult(true)
            } else {
                UploadSongResult(false, "Upload failed ($status).")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "uploadSong failed (${e::class.simpleName})")
            UploadSongResult(false, e.message ?: "Upload failed.")
        }

    fun isHistorySyncEnabled(): Boolean = isYouTubeHistoryAvailable() && Settings.shared.ytmSync && !Settings.shared.pauseListenHistory

    suspend fun getHistory(): List<YouTubeHistoryEntry> = getHistoryResult().entries

    suspend fun getHistoryResult(): YouTubeHistoryResult =
        try {
            val requestSession = innerTube.sessionSnapshot()
            if (!Settings.shared.ytmSync || Settings.shared.pauseListenHistory || !innerTube.hasSapCookieAuth(requestSession)) {
                return YouTubeHistoryResult(emptyList(), complete = true)
            }

            suspend fun loadPage(
                browseId: String? = null,
                continuation: String? = null,
            ): BrowseResponse {
                requireCurrentSession(requestSession)
                val response =
                    innerTube.browse(
                        YouTubeClient.WEB_REMIX,
                        browseId = browseId,
                        continuation = continuation,
                        setLogin = true,
                    )
                requireCurrentSession(requestSession)
                check(response.status.isSuccess()) { "History browse failed with HTTP ${response.status.value}" }
                return response.bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT).also { requireCurrentSession(requestSession) }
            }

            val first = parseHistoryResponse(loadPage(browseId = "FEmusic_history"))
            val result =
                collectPageBranches(first, maxRequests = Int.MAX_VALUE) { branch ->
                    parseHistoryResponse(loadPage(continuation = branch.token), branch.sectionTitle)
                }
            requireCurrentSession(requestSession)
            YouTubeHistoryResult(result.items, result.complete)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            YouTubeHistoryResult(emptyList(), complete = false)
        }

    suspend fun removeHistoryItems(feedbackTokens: List<String>) {
        val tokens = feedbackTokens.filter { it.isNotBlank() }
        if (tokens.isEmpty() || !isYouTubeHistoryAvailable()) return
        val response = innerTube.feedback(YouTubeClient.WEB_REMIX, tokens)
        check(response.status.isSuccess()) { "History removal failed with HTTP ${response.status.value}" }
    }

    suspend fun getPlaybackTrackingUrl(
        videoId: String,
        playlistId: String? = null,
    ): String? =
        fetchPlaybackTracking(
            videoId = videoId,
            playlistId = playlistId,
            clientPlaybackNonce = generateClientPlaybackNonce(),
            playbackSession = null,
        )?.playbackUrl

    fun playbackTrackingSession(): PlaybackTrackingSession = PlaybackTrackingSession(innerTube.sessionSnapshot())

    fun isPlaybackTrackingSessionCurrent(playbackSession: PlaybackTrackingSession): Boolean =
        innerTube.sessionSnapshot() == playbackSession.snapshot

    internal suspend fun getPlaybackTracking(
        videoId: String,
        clientPlaybackNonce: String,
        playbackSession: PlaybackTrackingSession,
    ): PlaybackTrackingData? =
        fetchPlaybackTracking(
            videoId = videoId,
            playlistId = null,
            clientPlaybackNonce = clientPlaybackNonce,
            playbackSession = playbackSession,
        )

    private suspend fun fetchPlaybackTracking(
        videoId: String,
        playlistId: String?,
        clientPlaybackNonce: String,
        playbackSession: PlaybackTrackingSession?,
    ): PlaybackTrackingData? =
        try {
            val response =
                if (playbackSession == null) {
                    innerTube.player(
                        client = YouTubeClient.WEB_REMIX,
                        videoId = videoId,
                        playlistId = playlistId,
                    )
                } else {
                    innerTube.playerWithSessionBound(
                        client = YouTubeClient.WEB_REMIX,
                        videoId = videoId,
                        playlistId = playlistId,
                        signatureTimestamp = null,
                        poToken = null,
                        requestVisitorData = null,
                        requestSession = playbackSession.snapshot,
                    )
                }.bodyLimited<PlayerResponse>(PLAYER_NEXT_RESPONSE_LIMIT)
            response.playbackTracking?.let { tracking ->
                PlaybackTrackingData(
                    clientPlaybackNonce = clientPlaybackNonce,
                    playbackUrl = tracking.videostatsPlaybackUrl?.baseUrl,
                    watchtimeUrl = tracking.videostatsWatchtimeUrl?.baseUrl,
                    scheduledFlushWalltimeSeconds = tracking.videostatsScheduledFlushWalltimeSeconds,
                    defaultFlushIntervalSeconds = tracking.videostatsDefaultFlushIntervalSeconds,
                    resolvedAtEpochMs =
                        kotlin.time.Clock.System
                            .now()
                            .toEpochMilliseconds(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    internal fun isPlaybackReportingEnabled(): Boolean = !Settings.shared.pauseListenHistory

    internal suspend fun registerPlayback(
        playbackTrackingUrl: String,
        clientPlaybackNonce: String,
        currentMediaTime: String,
        format: Int?,
        playbackSession: PlaybackTrackingSession,
    ): Boolean {
        if (!isPlaybackReportingEnabled() || !isPlaybackTrackingSessionCurrent(playbackSession)) return false
        val playbackUrl = normalizePlaybackStatsUrl(playbackTrackingUrl) ?: return false
        val response =
            innerTube.registerPlaybackWithSession(
                client = YouTubeClient.WEB_REMIX,
                url = playbackUrl,
                cpn = clientPlaybackNonce,
                playlistId = null,
                requestSession = playbackSession.snapshot,
                currentMediaTime = currentMediaTime,
                final = false,
                format = format,
            )
        return response.status.isSuccess()
    }

    internal suspend fun registerWatchtime(
        watchtimeTrackingUrl: String,
        clientPlaybackNonce: String,
        startTimes: String,
        endTimes: String,
        currentMediaTime: String,
        realTime: String,
        final: Boolean,
        format: Int?,
        playbackSession: PlaybackTrackingSession,
    ): Boolean {
        if (!isPlaybackReportingEnabled() || !isPlaybackTrackingSessionCurrent(playbackSession)) return false
        val watchtimeUrl = normalizePlaybackStatsUrl(watchtimeTrackingUrl) ?: return false
        val response =
            innerTube.registerWatchtimeWithSession(
                client = YouTubeClient.WEB_REMIX,
                url = watchtimeUrl,
                cpn = clientPlaybackNonce,
                startTimes = startTimes,
                endTimes = endTimes,
                currentMediaTime = currentMediaTime,
                realTime = realTime,
                final = final,
                format = format,
                requestSession = playbackSession.snapshot,
            )
        return response.status.isSuccess()
    }

    private fun normalizePlaybackStatsUrl(value: String): String? {
        val parsed = runCatching { Url(value) }.getOrNull() ?: return null
        if (parsed.protocol != URLProtocol.HTTPS || parsed.port != 443 || parsed.user != null || parsed.password != null) return null
        if (parsed.encodedPath !in setOf("/api/stats/playback", "/api/stats/watchtime")) return null
        return when (parsed.host) {
            "music.youtube.com" -> value
            "s.youtube.com" -> value.replaceFirst("https://s.youtube.com", "https://music.youtube.com")
            else -> null
        }
    }

    suspend fun getUserPlaylists(): List<PlaylistItem> = getUserPlaylistsResult().items.filterIsInstance<PlaylistItem>()

    suspend fun getUserPlaylistsResult(): LibraryItemsResult =
        try {
            val requestSession = innerTube.sessionSnapshot()
            val result = getAllBrowseItems("FEmusic_liked_playlists", requestSession = requestSession)
            check(result.complete) { "Playlist library pagination ended before the final page" }
            val unresolvedPlaylistEditabilityIds = mutableSetOf<String>()
            val playlists =
                result.items
                    .filterIsInstance<PlaylistItem>()
                    .filter(PlaylistItem::isUserPlaylist)
                    .map { playlist ->
                        playlist
                            .withResolvedEditability(requestSession)
                            .also { resolution ->
                                if (!resolution.resolved) unresolvedPlaylistEditabilityIds += playlist.id
                            }.playlist
                    }.also { requireCurrentSession(requestSession) }
            LibraryItemsResult(
                items = playlists,
                complete = unresolvedPlaylistEditabilityIds.isEmpty(),
                unresolvedPlaylistEditabilityIds = unresolvedPlaylistEditabilityIds,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            LibraryItemsResult(emptyList(), complete = false)
        }

    private data class PlaylistEditabilityResolution(
        val playlist: PlaylistItem,
        val resolved: Boolean,
    )

    private suspend fun PlaylistItem.withResolvedEditability(requestSession: InnerTube.SessionSnapshot): PlaylistEditabilityResolution =
        if (isEditable) {
            PlaylistEditabilityResolution(this, resolved = true)
        } else {
            try {
                val isEditable = resolvePlaylistEditability(id, requestSession)
                PlaylistEditabilityResolution(
                    playlist = if (isEditable == null) this else copy(isEditable = isEditable),
                    resolved = isEditable != null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                requireCurrentSession(requestSession)
                PlaylistEditabilityResolution(this, resolved = false)
            }
        }

    fun canManagePlaylists(): Boolean = innerTube.hasSapCookieAuth()

    private suspend fun resolvePlaylistEditability(
        playlistId: String,
        requestSession: InnerTube.SessionSnapshot,
    ): Boolean? {
        requireCurrentSession(requestSession)
        val response =
            try {
                innerTube.browse(
                    YouTubeClient.WEB_REMIX,
                    browseId = playlistId.toPlaylistBrowseId(),
                    setLogin = true,
                )
            } catch (e: InnerTubeHttpException) {
                if (
                    isExpiredYouTubeSessionResponse(
                        e.status.value,
                        innerTube.hasSapCookieAuth(requestSession),
                    )
                ) {
                    invalidateExpiredSession(requestSession)
                    throw YouTubeSessionExpiredException()
                }
                requireCurrentSession(requestSession)
                return null
            }
        requireCurrentSession(requestSession)
        if (
            isExpiredYouTubeSessionResponse(
                response.status.value,
                innerTube.hasSapCookieAuth(requestSession),
            )
        ) {
            invalidateExpiredSession(requestSession)
            throw YouTubeSessionExpiredException()
        }
        if (!response.status.isSuccess()) return null
        return response
            .bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
            .toString()
            .hasPlaylistEditControls()
            .also { requireCurrentSession(requestSession) }
    }

    suspend fun createPlaylist(title: String): Result<String> =
        try {
            require(canManagePlaylists()) { "YouTube Music sign-in is required" }
            val normalizedTitle = title.trim()
            require(normalizedTitle.isNotEmpty()) { "Playlist name cannot be empty" }
            val response = innerTube.createPlaylist(YouTubeClient.WEB_REMIX, normalizedTitle)
            check(response.status.isSuccess()) { "Create playlist failed with HTTP ${response.status.value}" }
            Result.success(response.bodyLimited<CreatePlaylistResponse>(SMALL_RESPONSE_LIMIT).playlistId)
        } catch (e: CancellationException) {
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
        } catch (e: CancellationException) {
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> =
        try {
            runQueuedPlaylistEdit {
                val requestSession = innerTube.sessionSnapshot()
                require(innerTube.hasSapCookieAuth(requestSession)) { "YouTube Music sign-in is required" }
                val ownershipResponse =
                    try {
                        innerTube.browse(
                            YouTubeClient.WEB_REMIX,
                            browseId = playlistId.toPlaylistBrowseId(),
                            setLogin = true,
                        )
                    } catch (e: InnerTubeHttpException) {
                        if (innerTube.sessionSnapshot() != requestSession) {
                            throw CancellationException("InnerTube session changed")
                        }
                        if (
                            isExpiredYouTubeSessionResponse(
                                e.status.value,
                                hasAuthenticatedSession = true,
                            )
                        ) {
                            invalidateExpiredSession(requestSession)
                            throw YouTubeSessionExpiredException()
                        }
                        if (e.status.value == 404) {
                            return@runQueuedPlaylistEdit
                        }
                        throw e
                    }
                if (innerTube.sessionSnapshot() != requestSession) {
                    throw CancellationException("InnerTube session changed")
                }
                if (
                    isExpiredYouTubeSessionResponse(
                        ownershipResponse.status.value,
                        hasAuthenticatedSession = true,
                    )
                ) {
                    invalidateExpiredSession(requestSession)
                    throw YouTubeSessionExpiredException()
                }
                if (ownershipResponse.status.value == 404) {
                    return@runQueuedPlaylistEdit
                }
                check(ownershipResponse.status.isSuccess()) {
                    "Resolve playlist ownership failed with HTTP ${ownershipResponse.status.value}"
                }
                val ownershipBody = ownershipResponse.bodyAsTextLimited(FEED_RESPONSE_LIMIT)
                repositoryJson.decodeFromString<BrowseResponse>(ownershipBody)
                val owned =
                    ownershipBody.contains("deletePlaylistEndpoint") ||
                        ownershipBody.contains("musicPlaylistEditHeaderRenderer")
                deleteRemotePlaylist(owned, playlistId, requestSession)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private suspend fun deleteRemotePlaylist(
        owned: Boolean,
        playlistId: String,
        requestSession: InnerTube.SessionSnapshot,
    ) {
        suspend fun runEndpoint(isDelete: Boolean): HttpResponse =
            if (isDelete) {
                innerTube.deletePlaylist(YouTubeClient.WEB_REMIX, playlistId, requestSession)
            } else {
                innerTube.unlikePlaylist(YouTubeClient.WEB_REMIX, playlistId, requestSession)
            }

        fun failRemoval(
            isDelete: Boolean,
            status: Int,
        ): Nothing =
            if (isDelete) {
                error("Delete playlist failed with HTTP $status")
            } else {
                throw PlaylistRemovalFailedException()
            }

        var isDelete = owned
        repeat(2) { attempt ->
            val response =
                try {
                    runEndpoint(isDelete)
                } catch (e: InnerTubeHttpException) {
                    if (
                        isExpiredYouTubeSessionResponse(
                            e.status.value,
                            hasAuthenticatedSession = true,
                        )
                    ) {
                        invalidateExpiredSession(requestSession)
                        throw YouTubeSessionExpiredException()
                    }
                    if (e.status.value == 404) return
                    if (attempt == 0 && e.status.value in 400..499) {
                        isDelete = !isDelete
                        return@repeat
                    }
                    failRemoval(isDelete, e.status.value)
                }
            if (
                isExpiredYouTubeSessionResponse(
                    response.status.value,
                    hasAuthenticatedSession = true,
                )
            ) {
                invalidateExpiredSession(requestSession)
                throw YouTubeSessionExpiredException()
            }
            if (response.status.value == 404) return
            if (response.status.isSuccess()) return
            if (attempt == 0 && response.status.value in 400..499) {
                isDelete = !isDelete
            } else {
                failRemoval(isDelete, response.status.value)
            }
        }
    }

    suspend fun addToPlaylist(
        playlistId: String,
        videoId: String,
        allowDuplicate: Boolean = true,
    ): Result<Unit> =
        try {
            val requestSession = innerTube.sessionSnapshot()
            runQueuedPlaylistEdit {
                require(innerTube.hasSapCookieAuth(requestSession))
                if (innerTube.sessionSnapshot() != requestSession) throw CancellationException("InnerTube session changed")
                val alreadyPresent = !allowDuplicate && playlistContainsSong(playlistId, videoId)
                if (innerTube.sessionSnapshot() != requestSession) throw CancellationException("InnerTube session changed")
                if (alreadyPresent) throw PlaylistSongAlreadyPresentException()
                val response = innerTube.addToPlaylist(YouTubeClient.WEB_REMIX, playlistId, videoId)
                check(response.status.isSuccess()) { "Add song failed with HTTP ${response.status.value}" }
                check(response.bodyLimited<JsonObject>(SMALL_RESPONSE_LIMIT)["status"]?.jsonPrimitive?.contentOrNull == "STATUS_SUCCEEDED")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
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
        } catch (e: CancellationException) {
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
        } catch (e: CancellationException) {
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun likeSong(videoId: String) {
        likeVideo(videoId)
    }

    suspend fun unlikeSong(videoId: String) {
        unlikeVideo(videoId)
    }

    suspend fun startRadio(videoId: String): List<SongItem> = startRadioQueue(videoId).songs

    suspend fun startRadioQueue(
        videoId: String,
        playlistId: String = "RDAMVM$videoId",
        params: String? = null,
    ): RadioQueuePage {
        val response =
            innerTube.next(
                YouTubeClient.WEB_REMIX,
                videoId = videoId,
                playlistId = playlistId,
                params = params,
            )
        check(response.status.isSuccess()) { "Radio request failed with HTTP ${response.status.value}" }
        val page = parseRadioQueueResponse(response.bodyLimited<JsonObject>(PLAYER_NEXT_RESPONSE_LIMIT))
        return page.copy(songs = BlockedContent.filterSongs(page.songs))
    }

    suspend fun continueRadioQueue(continuation: String): RadioQueuePage {
        val response = innerTube.next(YouTubeClient.WEB_REMIX, continuation = continuation)
        check(response.status.isSuccess()) { "Radio continuation failed with HTTP ${response.status.value}" }
        val page = parseRadioQueueResponse(response.bodyLimited<JsonObject>(PLAYER_NEXT_RESPONSE_LIMIT))
        return page.copy(songs = BlockedContent.filterSongs(page.songs))
    }

    suspend fun getMusicVideoCounterpart(
        videoId: String,
        params: String? = null,
    ): MusicVideoCounterpart? {
        val response =
            innerTube
                .next(
                    YouTubeClient.WEB_REMIX,
                    videoId = videoId,
                    params = params,
                ).bodyLimited<JsonObject>(PLAYER_NEXT_RESPONSE_LIMIT)
        return parseMusicVideoCounterpart(response, videoId).also { counterpart ->
            if (counterpart == null) {
                YtLogger.d(TAG, "No authoritative music video counterpart in /next response")
            }
        }
    }

    suspend fun startArtistRadio(channelId: String): List<SongItem> =
        try {
            val response =
                innerTube
                    .next(
                        YouTubeClient.WEB_REMIX,
                        playlistId = "RDAMCH$channelId",
                    ).bodyLimited<JsonObject>(PLAYER_NEXT_RESPONSE_LIMIT)
            BlockedContent.filterSongs(parseRadioResponse(response))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    suspend fun getSongMetadata(videoId: String): SongItem? =
        try {
            val response = innerTube.getQueue(YouTubeClient.WEB_REMIX, videoIds = listOf(videoId), playlistId = null)
            check(response.status.isSuccess())
            response
                .bodyLimited<GetQueueResponse>(PLAYER_NEXT_RESPONSE_LIMIT)
                .queueDatas
                ?.asSequence()
                ?.mapNotNull { it.content?.let(::parsePlaylistPanelItem) }
                ?.firstOrNull { it.id == videoId && it.title.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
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
                    ).bodyLimited<JsonObject>(PLAYER_NEXT_RESPONSE_LIMIT)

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
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun subscribeChannel(
        channelId: String,
        subscribe: Boolean,
    ): Boolean =
        try {
            val response =
                if (subscribe) {
                    innerTube.subscribeChannel(YouTubeClient.WEB_REMIX, channelId)
                } else {
                    innerTube.unsubscribeChannel(YouTubeClient.WEB_REMIX, channelId)
                }
            check(response.status.isSuccess()) { "Subscription update failed with HTTP ${response.status.value}" }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    internal fun parseRadioQueueResponse(response: JsonObject): RadioQueuePage {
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
        val queueRenderer =
            tabs
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("tabRenderer")
                ?.jsonObject
                ?.get("content")
                ?.jsonObject
                ?.get("musicQueueRenderer")
                ?.jsonObject

        val panelRenderer =
            queueRenderer
                ?.get("content")
                ?.jsonObject
                ?.get("playlistPanelRenderer")
                ?.jsonObject

        val queueContents =
            panelRenderer
                ?.get("contents")
                ?.jsonArray
                ?: response["continuationContents"]
                    ?.jsonObject
                    ?.get("playlistPanelContinuation")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray

        val songs =
            queueContents
                ?.mapNotNull { item -> runCatching { parsePlaylistPanelItem(item.jsonObject) }.getOrNull() }
                .orEmpty()
        val continuation = queueContents?.findContinuationToken()
        val chips =
            queueRenderer
                ?.get("subHeaderChipCloud")
                ?.jsonObject
                ?.get("chipCloudRenderer")
                ?.jsonObject
                ?.get("chips")
                ?.jsonArray
                ?.mapNotNull(::parseRadioQueueChip)
                .orEmpty()
        return RadioQueuePage(songs = songs, chips = chips, continuation = continuation)
    }

    private fun parseRadioResponse(response: JsonObject): List<SongItem> = parseRadioQueueResponse(response).songs

    private fun parseRadioQueueChip(element: JsonElement): RadioQueueChip? {
        val renderer = element.jsonObject["chipCloudChipRenderer"]?.jsonObject ?: return null
        val title =
            renderer["text"]
                ?.jsonObject
                ?.get("runs")
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull ?: return null
        val watchEndpoint =
            renderer["navigationEndpoint"]
                ?.jsonObject
                ?.get("queueUpdateCommand")
                ?.jsonObject
                ?.get("fetchContentsCommand")
                ?.jsonObject
                ?.get("watchEndpoint")
                ?.jsonObject ?: return null
        val playlistId = watchEndpoint["playlistId"]?.jsonPrimitive?.contentOrNull ?: return null
        val params = watchEndpoint["params"]?.jsonPrimitive?.contentOrNull
        val id = renderer["uniqueId"]?.jsonPrimitive?.contentOrNull ?: "$playlistId:${params.orEmpty()}"
        return RadioQueueChip(
            id = id,
            title = title,
            playlistId = playlistId,
            params = params,
            isSelected = renderer["isSelected"]?.jsonPrimitive?.booleanOrNull == true,
        )
    }

    private fun parsePlaylistPanelItem(item: JsonObject): SongItem? {
        val renderer =
            item["playlistPanelVideoRenderer"]?.jsonObject
                ?: item["playlistPanelVideoWrapperRenderer"]
                    ?.jsonObject
                    ?.get("primaryRenderer")
                    ?.jsonObject
                    ?.get("playlistPanelVideoRenderer")
                    ?.jsonObject
                ?: return null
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
        val metadata = YouTubeItemParser.extractMetadata(longBylineRuns)
        val artists = metadata.artists.toMutableList()
        var album = metadata.album
        if (artists.isEmpty()) {
            val shortMetadata =
                renderer["shortBylineText"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.let { YouTubeItemParser.extractMetadata(it) }
            if (shortMetadata != null) {
                artists.addAll(shortMetadata.artists)
                if (album == null) album = shortMetadata.album
            }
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
            musicVideoType = renderer.musicVideoType() ?: item.musicVideoType() ?: title.inferredMusicVideoType(),
            explicitness = renderer.hasExplicitBadge(),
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
                    ).bodyLimited<BrowseResponse>(FEED_RESPONSE_LIMIT)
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
        val continuationAmbiguous: Boolean = false,
        val continuationBranches: Set<ContinuationBranch> = emptySet(),
        val sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
    )

    private fun parseBrowseResponse(
        response: BrowseResponse,
        browseIds: MutableMap<String, Pair<String?, String?>>? = null,
    ): ParsedBrowse {
        val sections = mutableMapOf<String, List<YTItem>>()
        val continuationTokens = mutableSetOf<String>()
        val continuationBranches = linkedMapOf<String, ContinuationBranch>()

        fun recordContinuation(
            element: JsonElement?,
            sectionTitle: String? = null,
        ) {
            element.findContinuationTokens().forEach { token ->
                continuationTokens += token
                if (token !in continuationBranches) {
                    continuationBranches[token] = ContinuationBranch(token, sectionTitle)
                }
            }
        }

        fun recordContinuation(
            token: String?,
            sectionTitle: String? = null,
        ) {
            token?.takeIf(String::isNotBlank)?.let { normalizedToken ->
                continuationTokens += normalizedToken
                if (normalizedToken !in continuationBranches) {
                    continuationBranches[normalizedToken] = ContinuationBranch(normalizedToken, sectionTitle)
                }
            }
        }

        fun processContinuationItems(continuationItems: JsonArray) {
            val items =
                continuationItems.mapNotNull { element ->
                    val item = element.jsonObject
                    val renderer =
                        item["musicResponsiveListItemRenderer"]?.jsonObject
                            ?: item["musicTwoRowItemRenderer"]?.jsonObject
                            ?: item["musicNavigationButtonRenderer"]?.jsonObject
                            ?: item
                    parseItem(renderer)
                }
            if (items.isNotEmpty()) {
                sections["Continuation"] = sections["Continuation"].orEmpty() + items
            }
            recordContinuation(continuationItems)
        }

        fun processContinuationShelf(shelf: JsonObject) {
            val itemsArray = shelf["contents"]?.jsonArray ?: shelf["items"]?.jsonArray
            val sectionTitle = shelf.shelfTitle(default = "Continuation")
            if (itemsArray != null) {
                val items = itemsArray.mapNotNull { parseItem(it.jsonObject) }
                if (items.isNotEmpty()) {
                    sections[sectionTitle] = sections[sectionTitle].orEmpty() + items
                }
            }
            recordContinuation(shelf, sectionTitle.takeUnless { it == "Continuation" })
        }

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
                            recordContinuation(subObj, subObj.continuationSectionTitle())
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
                        recordContinuation(sectionObj, sectionObj.continuationSectionTitle())
                    }
                }

                recordContinuation(sectionList["continuations"])
            }

        response.continuationContents?.let { cont ->
            listOfNotNull(
                cont.musicShelfContinuation,
                cont.musicPlaylistShelfContinuation,
                cont.gridContinuation,
            ).forEach(::processContinuationShelf)

            cont.sectionListContinuation?.let { sectionList ->
                sectionList["contents"]?.jsonArray?.forEach { element ->
                    val section = element.jsonObject
                    val itemSection = section["itemSectionRenderer"]?.jsonObject
                    if (itemSection != null) {
                        itemSection["contents"]?.jsonArray?.forEach { child ->
                            val childObject = child.jsonObject
                            val before = sections.values.sumOf { it.size }
                            processShelf(childObject, sections, browseIds, defaultTitle = "Continuation")
                            recordContinuation(childObject, childObject.continuationSectionTitle())
                            if (sections.values.sumOf { it.size } == before) {
                                parseItem(childObject)?.let { item ->
                                    sections["Continuation"] = sections["Continuation"].orEmpty() + item
                                }
                            }
                        }
                    } else {
                        val before = sections.values.sumOf { it.size }
                        processShelf(section, sections, browseIds, defaultTitle = "Continuation")
                        recordContinuation(section, section.continuationSectionTitle())
                        if (sections.values.sumOf { it.size } == before) {
                            parseItem(section)?.let { item ->
                                sections["Continuation"] = sections["Continuation"].orEmpty() + item
                            }
                        }
                    }
                }
                recordContinuation(sectionList["continuations"])
            }
        }

        listOfNotNull(
            response.onResponseReceivedActions,
            response.onResponseReceivedCommands,
            response.onResponseReceivedEndpoints,
        ).forEach { actions ->
            actions.forEach { element ->
                val action = element.jsonObject
                val continuationItems =
                    action["appendContinuationItemsAction"]
                        ?.jsonObject
                        ?.get("continuationItems")
                        ?.jsonArray
                        ?: action["reloadContinuationItemsCommand"]
                            ?.jsonObject
                            ?.get("continuationItems")
                            ?.jsonArray
                        ?: action["appendContinuationItemsCommand"]
                            ?.jsonObject
                            ?.get("continuationItems")
                            ?.jsonArray
                continuationItems?.let(::processContinuationItems)
            }
        }

        return ParsedBrowse(
            sections = sections,
            continuation = continuationTokens.singleOrNull(),
            continuationAmbiguous = continuationTokens.size > 1,
            continuationBranches = continuationBranches.values.toSet(),
            sectionBrowseIds = browseIds ?: emptyMap(),
        )
    }

    private fun parseHistoryResponse(
        response: BrowseResponse,
        inheritedPlayedText: String? = null,
    ): BranchingParsedPage<YouTubeHistoryEntry> {
        val sectionList = response.sectionListRenderer()
        val shelfContinuation = response.continuationContents?.musicShelfContinuation
        val continuations = linkedSetOf<ContinuationBranch>()
        val items = mutableListOf<YouTubeHistoryEntry>()

        fun addItem(
            item: JsonObject,
            playedText: String?,
        ) {
            val renderer =
                item["musicResponsiveListItemRenderer"].asObject()
                    ?: item["musicTwoRowItemRenderer"].asObject()
                    ?: item
            val song = parseItem(renderer) as? SongItem ?: return
            items +=
                YouTubeHistoryEntry(
                    song = song,
                    playedText = playedText.orEmpty(),
                    feedbackToken = renderer.historyFeedbackToken(),
                )
        }

        fun addShelf(
            shelf: JsonObject,
            fallbackPlayedText: String?,
        ): String? {
            val playedText = shelf.historyShelfTitle() ?: fallbackPlayedText
            shelf.directHistoryContinuationTokens().forEach { token ->
                continuations += ContinuationBranch(token, playedText)
            }
            shelf["contents"].asArray().orEmpty().forEach { item ->
                item.asObject()?.let { addItem(it, playedText) }
            }
            return playedText
        }

        sectionList?.directHistoryContinuationTokens()?.forEach { continuations += ContinuationBranch(it) }
        sectionList?.findAllObjects("musicShelfRenderer").orEmpty().forEach { addShelf(it, null) }
        shelfContinuation?.let { addShelf(it, inheritedPlayedText) }

        listOfNotNull(
            response.onResponseReceivedActions,
            response.onResponseReceivedCommands,
            response.onResponseReceivedEndpoints,
        ).forEach { actions ->
            actions.forEach { element ->
                val action = element.asObject() ?: return@forEach
                val continuationItems =
                    action["appendContinuationItemsAction"].asObject()?.get("continuationItems").asArray()
                        ?: action["reloadContinuationItemsCommand"].asObject()?.get("continuationItems").asArray()
                        ?: action["appendContinuationItemsCommand"].asObject()?.get("continuationItems").asArray()
                        ?: return@forEach
                var playedText = inheritedPlayedText
                continuationItems.forEach { item ->
                    val itemObject = item.asObject() ?: return@forEach
                    itemObject["musicShelfRenderer"].asObject()?.let { shelf ->
                        playedText = addShelf(shelf, playedText)
                    } ?: run {
                        itemObject.directHistoryContinuationTokens().forEach { token ->
                            continuations += ContinuationBranch(token, playedText)
                        }
                        addItem(itemObject, playedText)
                    }
                }
            }
        }

        return BranchingParsedPage(items, continuations)
    }

    private fun JsonObject.directHistoryContinuationTokens(): Set<String> =
        buildSet {
            this@directHistoryContinuationTokens["continuations"].findContinuationTokens().forEach(::add)
            this@directHistoryContinuationTokens["continuationItemRenderer"].findContinuationTokens().forEach(::add)
            this@directHistoryContinuationTokens["contents"]
                .asArray()
                .orEmpty()
                .mapNotNull { it.asObject() }
                .mapNotNull { it["continuationItemRenderer"] }
                .flatMapTo(this) { it.findContinuationTokens() }
        }

    private fun processShelf(
        shelfObj: JsonObject,
        sections: MutableMap<String, List<YTItem>>,
        browseIds: MutableMap<String, Pair<String?, String?>>? = null,
        defaultTitle: String = "Tracks",
    ) {
        val shelf =
            shelfObj["musicShelfRenderer"]?.jsonObject
                ?: shelfObj["musicCarouselShelfRenderer"]?.jsonObject
                ?: shelfObj["musicPlaylistShelfRenderer"]?.jsonObject
                ?: shelfObj["gridRenderer"]?.jsonObject
                ?: return

        val title = shelf.shelfTitle(default = defaultTitle)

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

    private fun JsonObject.continuationSectionTitle(): String? {
        val shelf =
            this["musicShelfRenderer"]?.jsonObject
                ?: this["musicCarouselShelfRenderer"]?.jsonObject
                ?: this["musicPlaylistShelfRenderer"]?.jsonObject
                ?: this["gridRenderer"]?.jsonObject
                ?: return null
        return shelf.shelfTitle(default = "Continuation").takeUnless { it == "Continuation" }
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

    private fun parseItem(item: JsonObject?): YTItem? = YouTubeItemParser.parseItem(item)
}

internal fun String.hasPlaylistEditControls(): Boolean =
    contains("musicEditablePlaylistDetailHeaderRenderer") ||
        contains("editPlaylistEndpoint") ||
        contains("ACTION_MOVE_VIDEO_BEFORE") ||
        contains("ACTION_REMOVE_VIDEO")

internal fun PlaylistItem.isUserPlaylist(): Boolean =
    !id.equals("LM", ignoreCase = true) &&
        !id.equals("VLLM", ignoreCase = true) &&
        !id.equals("RDPN", ignoreCase = true) &&
        !id.equals("VLRDPN", ignoreCase = true) &&
        !id.equals("SE", ignoreCase = true) &&
        !id.equals("VLSE", ignoreCase = true)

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
