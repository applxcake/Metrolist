package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.api.innertube.models.body.AccountMenuBody
import com.metrolist.shared.api.innertube.models.body.Action
import com.metrolist.shared.api.innertube.models.body.BrowseBody
import com.metrolist.shared.api.innertube.models.body.CreatePlaylistBody
import com.metrolist.shared.api.innertube.models.body.EditPlaylistBody
import com.metrolist.shared.api.innertube.models.body.PlaylistDeleteBody
import com.metrolist.shared.api.innertube.models.body.FeedbackBody
import com.metrolist.shared.api.innertube.models.body.GetQueueBody
import com.metrolist.shared.api.innertube.models.body.GetSearchSuggestionsBody
import com.metrolist.shared.api.innertube.models.body.GetTranscriptBody
import com.metrolist.shared.api.innertube.models.body.LikeBody
import com.metrolist.shared.api.innertube.models.body.NextBody
import com.metrolist.shared.api.innertube.models.body.PlayerBody
import com.metrolist.shared.api.innertube.models.body.SearchBody
import com.metrolist.shared.api.innertube.models.body.SubscribeBody
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.api.innertube.utils.sanitizeCookieString
import com.metrolist.shared.api.innertube.utils.sha1
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.headers
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.userAgent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

class InnerTube(
    val httpClient: HttpClient,
) {
    companion object {
        private const val TAG = "InnerTube"
        private const val ORIGIN_WWW = "https://www.youtube.com"
        private const val REFERER_WWW = "$ORIGIN_WWW/"
        private const val API_BASE_WWW = "$ORIGIN_WWW/youtubei/v1"

        private const val ORIGIN_MWEB = "https://m.youtube.com"
        private const val REFERER_MWEB = "$ORIGIN_MWEB/"
        private const val API_BASE_MWEB = "$ORIGIN_MWEB/youtubei/v1"

        private const val ORIGIN_MUSIC = "https://music.youtube.com"
        private const val REFERER_MUSIC = "$ORIGIN_MUSIC/"
        private const val API_BASE_MUSIC = "$ORIGIN_MUSIC/youtubei/v1"

        private const val ORIGIN_STUDIO = "https://studio.youtube.com"
        private const val REFERER_STUDIO = "$ORIGIN_STUDIO/"
        private const val API_BASE_STUDIO = "$ORIGIN_STUDIO/youtubei/v1"
    }

    var locale = YouTubeLocale(gl = "US", hl = "en")
    var visitorData: String? = null
    var dataSyncId: String? = null
    var authUser: String = "0"
        set(value) {
            field = value.filter { it.isDigit() }.ifBlank { "0" }
        }
    var cookie: String? = null
        set(value) {
            val sanitizedValue = value?.let(::sanitizeCookieString)
            field = sanitizedValue
            cookieMap = if (sanitizedValue == null) emptyMap() else parseCookieString(sanitizedValue)
        }
    private var cookieMap = emptyMap<String, String>()

    var useLoginForBrowse: Boolean = false

    private fun resolveSapisidValue(): String? =
        cookieMap["SAPISID"]
            ?: cookieMap["__Secure-3PAPISID"]
            ?: cookieMap["__Secure-1PAPISID"]

    private fun sapisidAuthHeader(origin: String): String? {
        val sapisid = resolveSapisidValue() ?: return null
        val currentTime = Clock.System.now().toEpochMilliseconds() / 1000
        val sapisidHash = sha1("$currentTime $sapisid $origin")
        return "SAPISIDHASH ${currentTime}_$sapisidHash"
    }

    /** SAPISID present so SAPISIDHASH auth can be sent for [YouTubeClient.loginSupported] clients. */
    fun hasSapCookieAuth(): Boolean = !cookie.isNullOrBlank() && !resolveSapisidValue().isNullOrBlank()

    private fun HttpRequestBuilder.uploadAuthHeaders() {
        userAgent(YouTubeClient.WEB_REMIX.userAgent)
        headers {
            append("X-Goog-Api-Format-Version", "1")
            append("X-YouTube-Client-Name", YouTubeClient.WEB_REMIX.clientId)
            append("X-YouTube-Client-Version", YouTubeClient.WEB_REMIX.clientVersion)
            append("Origin", ORIGIN_MUSIC)
            append("X-Origin", ORIGIN_MUSIC)
            append("Referer", REFERER_MUSIC)
            append("X-Goog-AuthUser", authUser)
            append("Accept-Language", "${locale.hl}-${locale.gl},${locale.hl};q=0.9")
            visitorData?.let { append("X-Goog-Visitor-Id", it) }
            cookie?.let { append(HttpHeaders.Cookie, it) }
            sapisidAuthHeader(ORIGIN_MUSIC)?.let { append(HttpHeaders.Authorization, it) }
        }
    }

    private fun HttpRequestBuilder.ytClient(
        client: YouTubeClient,
        setLogin: Boolean = false,
    ) {
        val (apiBase, origin, referer) =
            when (client.clientName) {
                "WEB_REMIX" -> Triple(API_BASE_MUSIC, ORIGIN_MUSIC, REFERER_MUSIC)
                "WEB_CREATOR" -> Triple(API_BASE_STUDIO, ORIGIN_STUDIO, REFERER_STUDIO)
                "MWEB" -> Triple(API_BASE_MWEB, ORIGIN_MWEB, REFERER_MWEB)
                else -> Triple(API_BASE_WWW, ORIGIN_WWW, REFERER_WWW)
            }

        contentType(ContentType.Application.Json)
        headers {
            append("X-Goog-Api-Format-Version", "1")
            append("X-YouTube-Client-Name", client.clientId)
            append("X-YouTube-Client-Version", client.clientVersion)
            append("Origin", origin)
            append("X-Origin", origin)
            append("Referer", referer)
            append(
                "Accept-Language",
                "${locale.hl}-${locale.gl},${locale.hl};q=0.9",
            )
            visitorData?.let { append("X-Goog-Visitor-Id", it) }
            if (setLogin && client.loginSupported) {
                append("X-Goog-AuthUser", authUser)
                cookie?.let { cookieValue ->
                    append(HttpHeaders.Cookie, cookieValue)
                    val sapisid = resolveSapisidValue()
                    if (!sapisid.isNullOrBlank()) {
                        val currentTime = Clock.System.now().toEpochMilliseconds() / 1000
                        val sapisidHash = sha1("$currentTime $sapisid $origin")
                        append("Authorization", "SAPISIDHASH ${currentTime}_$sapisidHash")
                    }
                }
            }
        }

        val endpoint = url.encodedPath.removePrefix("/")
        url("$apiBase/$endpoint")
        parameter("prettyPrint", false)
        userAgent(client.userAgent)
    }

    private suspend fun <T> withRetry(
        operation: String = "request",
        maxAttempts: Int = 3,
        initialDelay: Long = 500L,
        factor: Double = 2.0,
        block: suspend () -> T,
    ): T {
        var currentDelay = initialDelay
        var attempt = 0
        while (true) {
            try {
                val result = block()
                if (attempt > 0) {
                    YtLogger.w(TAG, "$operation succeeded on retry ${attempt + 1}/$maxAttempts")
                }
                return result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attempt++
                if (attempt >= maxAttempts) {
                    YtLogger.w(TAG, "$operation failed after $maxAttempts attempts: ${e.message}")
                    throw e
                }
                YtLogger.w(
                    TAG,
                    "$operation failed on attempt $attempt/$maxAttempts, retrying in ${currentDelay}ms: ${e.message}",
                )
                delay(currentDelay.milliseconds)
                currentDelay = (currentDelay * factor).toLong()
            }
        }
    }

    suspend fun browse(
        client: YouTubeClient,
        browseId: String? = null,
        params: String? = null,
        continuation: String? = null,
        setLogin: Boolean = false,
    ) = withRetry {
        httpClient.post("browse") {
            ytClient(client, setLogin = setLogin || useLoginForBrowse)
            setBody(
                BrowseBody(
                    context =
                        client.toContext(
                            locale,
                            visitorData,
                            if (setLogin || useLoginForBrowse) dataSyncId else null,
                        ),
                    browseId = browseId,
                    params = params,
                    continuation = continuation,
                ),
            )
        }
    }

    suspend fun player(
        client: YouTubeClient,
        videoId: String,
        playlistId: String? = null,
        signatureTimestamp: Int? = null,
        poToken: String? = null,
    ) = withRetry(operation = "player:${client.clientName}:$videoId") {
        val startTime = Clock.System.now().toEpochMilliseconds()
        val hasCookie = !cookie.isNullOrBlank()
        val hasSapisid = !resolveSapisidValue().isNullOrBlank()
        val authHeaderEligible = client.loginSupported
        YtLogger.d(
            TAG,
            "player request client=${client.clientName} version=${client.clientVersion} videoId=$videoId poToken=${poToken != null} sts=${signatureTimestamp != null} loginSupported=${client.loginSupported} loginRequired=${client.loginRequired} hasCookie=$hasCookie hasSapisid=$hasSapisid authEligible=$authHeaderEligible hasDataSync=${!dataSyncId
                .isNullOrBlank()}",
        )
        val response =
            httpClient.post("player") {
                ytClient(client, setLogin = true)
                setBody(
                    PlayerBody(
                        context = client.toContext(locale, visitorData, dataSyncId),
                        videoId = videoId,
                        playlistId = playlistId,
                        playbackContext =
                            PlayerBody.PlaybackContext(
                                PlayerBody.PlaybackContext.ContentPlaybackContext(
                                    html5Preference = "HTML5_PREF_WANTS",
                                    signatureTimestamp =
                                        if (client.useSignatureTimestamp) {
                                            signatureTimestamp
                                        } else {
                                            null
                                        },
                                ),
                            ),
                        thirdParty =
                            if (client.isEmbedded) {
                                PlayerBody.ThirdParty(embedUrl = "https://www.youtube.com/embed/$videoId")
                            } else {
                                null
                            },
                        serviceIntegrityDimensions =
                            if (client.useWebPoTokens && poToken != null) {
                                PlayerBody.ServiceIntegrityDimensions(poToken)
                            } else {
                                null
                            },
                        contentCheckOk = true,
                        racyCheckOk = true,
                    ),
                )
                userAgent(client.userAgent)
            }
        val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
        YtLogger.d(TAG, "player response client=${client.clientName} videoId=$videoId elapsed=${elapsed}ms")
        response
    }

    suspend fun next(
        client: YouTubeClient,
        videoId: String? = null,
        playlistId: String? = null,
        playlistSetVideoId: String? = null,
        index: Int? = null,
        params: String? = null,
        continuation: String? = null,
    ) = withRetry {
        httpClient.post("next") {
            ytClient(client, setLogin = true)
            setBody(
                NextBody(
                    context = client.toContext(locale, visitorData, dataSyncId),
                    videoId = videoId,
                    playlistId = playlistId,
                    playlistSetVideoId = playlistSetVideoId,
                    index = index,
                    params = params,
                    continuation = continuation,
                ),
            )
        }
    }

    suspend fun registerPlayback(
        client: YouTubeClient,
        url: String,
        cpn: String,
        playlistId: String? = null,
    ): HttpResponse {
        val origin = if (client.clientName == "WEB_REMIX") ORIGIN_MUSIC else ORIGIN_WWW
        return httpClient.get(url) {
            userAgent(client.userAgent)
            headers {
                append("X-Goog-Api-Format-Version", "1")
                append("X-YouTube-Client-Name", client.clientId)
                append("X-YouTube-Client-Version", client.clientVersion)
                append("Origin", origin)
                append("X-Origin", origin)
                append("Referer", if (client.clientName == "WEB_REMIX") REFERER_MUSIC else REFERER_WWW)
                append(
                    "Accept-Language",
                    "${locale.hl}-${locale.gl},${locale.hl};q=0.9",
                )
                append("Cache-Control", "no-cache")
                append("Content-Type", "application/json")
                visitorData?.let { append("X-Goog-Visitor-Id", it) }
                cookie?.let { cookieValue ->
                    append("Cookie", cookieValue)
                    append("X-Goog-AuthUser", authUser)
                    val sapisid = resolveSapisidValue()
                    if (!sapisid.isNullOrBlank()) {
                        val currentTime = Clock.System.now().toEpochMilliseconds() / 1000
                        val sapisidHash = sha1("$currentTime $sapisid $origin")
                        append("Authorization", "SAPISIDHASH ${currentTime}_$sapisidHash")
                    }
                }
            }
            url {
                parameters.append("prettyPrint", "false")
                parameters.append("ver", "2")
                parameters.append("c", client.clientName)
                parameters.append("cpn", cpn)
                if (playlistId != null) {
                    parameters.append("list", playlistId)
                }
            }
        }
    }

    suspend fun search(
        client: YouTubeClient,
        query: String? = null,
        params: String? = null,
        continuation: String? = null,
    ) = withRetry {
        httpClient.post("search") {
            ytClient(client, setLogin = useLoginForBrowse)
            setBody(
                SearchBody(
                    context =
                        client.toContext(
                            locale,
                            visitorData,
                            if (useLoginForBrowse) dataSyncId else null,
                        ),
                    query = query,
                    params = params,
                ),
            )
            if (continuation != null) {
                parameter("continuation", continuation)
                parameter("ctoken", continuation)
            }
        }
    }

    suspend fun getSearchSuggestions(
        client: YouTubeClient,
        input: String,
    ) = withRetry {
        httpClient.post("music/get_search_suggestions") {
            ytClient(client)
            setBody(
                GetSearchSuggestionsBody(
                    context = client.toContext(locale, visitorData, null),
                    input = input,
                ),
            )
        }
    }

    suspend fun feedback(
        client: YouTubeClient,
        tokens: List<String>,
    ) =
        httpClient.post("feedback") {
            ytClient(client, setLogin = true)
            setBody(
                FeedbackBody(
                    context = client.toContext(locale, visitorData, dataSyncId),
                    feedbackTokens = tokens,
                ),
            )
        }

    suspend fun getQueue(
        client: YouTubeClient,
        videoIds: List<String>?,
        playlistId: String?,
    ) = withRetry {
        httpClient.post("music/get_queue") {
            ytClient(client)
            setBody(
                GetQueueBody(
                    context = client.toContext(locale, visitorData, null),
                    videoIds = videoIds,
                    playlistId = playlistId,
                ),
            )
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun getTranscript(
        client: YouTubeClient,
        videoId: String,
    ) = withRetry {
        httpClient.post("https://music.youtube.com/youtubei/v1/get_transcript") {
            parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30")
            headers {
                append("Content-Type", "application/json")
            }
            setBody(
                GetTranscriptBody(
                    context = client.toContext(locale, null, null),
                    params =
                        Base64.encode(
                            "\n${11.toChar()}$videoId".encodeToByteArray(),
                        ),
                ),
            )
        }
    }

    suspend fun accountMenu(client: YouTubeClient) =
        withRetry {
            httpClient.post("account/account_menu") {
                ytClient(client, setLogin = true)
                setBody(AccountMenuBody(client.toContext(locale, visitorData, dataSyncId)))
            }
        }

    suspend fun uploadSong(
        fileName: String,
        bytes: ByteArray,
    ): HttpResponse {
        val startResponse =
            httpClient.post("https://upload.youtube.com/upload/usermusic/http?authuser=$authUser") {
                uploadAuthHeaders()
                contentType(ContentType.parse("application/x-www-form-urlencoded;charset=utf-8"))
                header("X-Goog-Upload-Command", "start")
                header("X-Goog-Upload-Header-Content-Length", bytes.size.toString())
                header("X-Goog-Upload-Protocol", "resumable")
                setBody("filename=$fileName")
            }
        val uploadUrl = startResponse.headers["X-Goog-Upload-URL"] ?: error("Missing upload session URL")
        return httpClient.post(uploadUrl) {
            uploadAuthHeaders()
            contentType(ContentType.Application.OctetStream)
            header("X-Goog-Upload-Command", "upload, finalize")
            header("X-Goog-Upload-Offset", "0")
            setBody(bytes)
        }
    }

    suspend fun likeVideo(
        client: YouTubeClient,
        videoId: String,
    ) =
        httpClient.post("like/like") {
            ytClient(client, setLogin = true)
            setBody(LikeBody(client.toContext(locale, visitorData, dataSyncId), LikeBody.Target.video(videoId)))
        }

    suspend fun unlikeVideo(
        client: YouTubeClient,
        videoId: String,
    ) =
        httpClient.post("like/removelike") {
            ytClient(client, setLogin = true)
            setBody(LikeBody(client.toContext(locale, visitorData, dataSyncId), LikeBody.Target.video(videoId)))
        }

    suspend fun dislikeVideo(
        client: YouTubeClient,
        videoId: String,
    ) =
        httpClient.post("like/dislike") {
            ytClient(client, setLogin = true)
            setBody(LikeBody(client.toContext(locale, visitorData, dataSyncId), LikeBody.Target.video(videoId)))
        }

    suspend fun subscribeChannel(
        client: YouTubeClient,
        channelId: String,
        params: String? = null,
    ) =
        httpClient.post("subscription/subscribe") {
            ytClient(client, setLogin = true)
            setBody(SubscribeBody(client.toContext(locale, visitorData, dataSyncId), listOf(channelId), params))
        }

    suspend fun unsubscribeChannel(
        client: YouTubeClient,
        channelId: String,
        params: String? = null,
    ) =
        httpClient.post("subscription/unsubscribe") {
            ytClient(client, setLogin = true)
            setBody(SubscribeBody(client.toContext(locale, visitorData, dataSyncId), listOf(channelId), params))
        }

    suspend fun likePlaylist(
        client: YouTubeClient,
        playlistId: String,
    ) =
        httpClient.post("like/like") {
            ytClient(client, setLogin = true)
            setBody(LikeBody(client.toContext(locale, visitorData, dataSyncId), LikeBody.Target.playlist(playlistId)))
        }

    suspend fun unlikePlaylist(
        client: YouTubeClient,
        playlistId: String,
    ) =
        httpClient.post("like/removelike") {
            ytClient(client, setLogin = true)
            setBody(LikeBody(client.toContext(locale, visitorData, dataSyncId), LikeBody.Target.playlist(playlistId)))
        }

    suspend fun addToPlaylist(
        client: YouTubeClient,
        playlistId: String,
        videoId: String,
    ) =
        httpClient.post("browse/edit_playlist") {
            ytClient(client, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(locale, visitorData, dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.AddVideoAction(addedVideoId = videoId)),
                ),
            )
        }

    suspend fun movePlaylistSong(
        client: YouTubeClient,
        playlistId: String,
        setVideoId: String,
        successorSetVideoId: String?,
    ) =
        httpClient.post("browse/edit_playlist") {
            ytClient(client, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(locale, visitorData, dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.MoveVideoAction(setVideoId = setVideoId, movedSetVideoIdSuccessor = successorSetVideoId)),
                ),
            )
        }

    suspend fun removePlaylistSong(
        client: YouTubeClient,
        playlistId: String,
        setVideoId: String,
        videoId: String,
    ) =
        httpClient.post("browse/edit_playlist") {
            ytClient(client, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(locale, visitorData, dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.RemoveVideoAction(setVideoId = setVideoId, removedVideoId = videoId)),
                ),
            )
        }

    suspend fun removePlaylistSongs(
        client: YouTubeClient,
        playlistId: String,
        songs: List<Pair<String, String>>,
    ) =
        httpClient.post("browse/edit_playlist") {
            ytClient(client, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(locale, visitorData, dataSyncId),
                    playlistId.removePrefix("VL"),
                    songs.map { (setVideoId, videoId) -> Action.RemoveVideoAction(setVideoId, videoId) },
                ),
            )
        }

    suspend fun createPlaylist(
        client: YouTubeClient,
        title: String,
    ) =
        httpClient.post("playlist/create") {
            ytClient(client, setLogin = true)
            setBody(CreatePlaylistBody(client.toContext(locale, visitorData, dataSyncId), title, "PRIVATE"))
        }

    suspend fun renamePlaylist(
        client: YouTubeClient,
        playlistId: String,
        title: String,
    ) =
        httpClient.post("browse/edit_playlist") {
            ytClient(client, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(locale, visitorData, dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.RenamePlaylistAction(title)),
                ),
            )
        }

    suspend fun setPlaylistDescription(
        client: YouTubeClient,
        playlistId: String,
        description: String,
    ) =
        httpClient.post("browse/edit_playlist") {
            ytClient(client, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(locale, visitorData, dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.SetPlaylistDescriptionAction(description)),
                ),
            )
        }

    suspend fun deletePlaylist(
        client: YouTubeClient,
        playlistId: String,
    ) =
        httpClient.post("playlist/delete") {
            ytClient(client, setLogin = true)
            setBody(
                PlaylistDeleteBody(
                    context = client.toContext(locale, visitorData, dataSyncId),
                    playlistId = playlistId.removePrefix("VL"),
                ),
            )
        }

    suspend fun fetchFreshVisitorData(): String? =
        try {
            val startTime = Clock.System.now().toEpochMilliseconds()
            YtLogger.d(TAG, "fetchFreshVisitorData start")
            val response =
                httpClient.get(ORIGIN_MUSIC) {
                    header("User-Agent", YouTubeClient.USER_AGENT_WEB)
                    header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    header(
                        HttpHeaders.AcceptLanguage,
                        "${locale.hl}-${locale.gl},${locale.hl};q=0.9",
                    )
                }
            val responseText = response.bodyAsText()
            val match = Regex(""""(?:VISITOR_DATA|visitorData)"\s*:\s*"([^"]+)"""").find(responseText)
            val data = match?.groupValues?.get(1)
            visitorData = data
            val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
            YtLogger.d(
                TAG,
                "fetchFreshVisitorData success hasVisitorData=${!data.isNullOrBlank()} elapsed=${elapsed}ms",
            )
            data
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "fetchFreshVisitorData failed: ${e.message}")
            null
        }
}
