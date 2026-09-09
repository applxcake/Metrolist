package com.metrolist.shared.api.dingaling

import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.Song
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

internal const val MSP_BASE_URL = "https://msp.meowery.eu"

@Serializable
data class DingalingLyrics(
    val mlx: String,
    val kind: String,
    val source: String,
    val language: String = "",
)

@Serializable
data class DingalingDemand(
    val videoId: String,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0,
    val playCount: Long = 0,
    val watchMs: Long = 0,
    val liked: Boolean = false,
    val lyricsOpen: Long = 0,
)

@Serializable
internal data class ContributionBatch(
    val requestId: String,
    val items: List<DingalingDemand>,
)

@Serializable
internal data class DeviceStart(
    val flowId: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int,
)

@Serializable
internal data class SessionResponse(
    val token: String,
    val login: String,
    val entitled: Boolean,
    val balanceMicrousd: Long,
)

@Serializable
data class DingalingAccount(
    val login: String = "",
    val entitled: Boolean = false,
    @SerialName("balanceMicrousd") val balanceMicroUsd: Long = 0,
)

@Serializable
internal data class TranslationRequest(
    val videoId: String,
    val targetLanguage: String,
    val mode: String,
    val lines: List<String>,
)

@Serializable
internal data class TranslationResponse(
    val lines: List<String>,
)

data class DingalingState(
    val consent: String = Settings.shared.dingalingConsent,
    val sharing: Boolean = consent == "ACCEPTED",
    val account: DingalingAccount? = null,
    val error: Boolean = false,
)

data class DingalingAuthState(
    val userCode: String = "",
    val verificationUri: String = "",
    val waiting: Boolean = false,
)

fun interface DingalingHistorySource {
    suspend fun snapshot(): List<DingalingDemand>
}

class DingalingClient(
    private val httpClient: HttpClient,
    private val database: DatabaseDao,
    private val scope: CoroutineScope,
    private val platformHistory: DingalingHistorySource? = null,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val contributionMutex = Mutex()
    private val _state = MutableStateFlow(DingalingState())
    val state = _state.asStateFlow()
    private val _auth = MutableStateFlow(DingalingAuthState())
    val auth = _auth.asStateFlow()
    private val _dialogRequested = MutableStateFlow(false)
    val dialogRequested = _dialogRequested.asStateFlow()

    private val baseUrl = MSP_BASE_URL
    private val token: String
        get() = Settings.shared.dingalingSessionToken

    init {
        scope.launch {
            if (token.isNotBlank()) refreshAccount()
            flushContributions()
            backfill()
        }
        scope.launch {
            SongLikeState.newLikes.collect { song ->
                contribute(song.toDemand(liked = true))
            }
        }
    }

    fun openDialog() {
        _dialogRequested.value = true
    }

    fun dismissDialog() {
        _dialogRequested.value = false
    }

    fun acceptSharing() {
        Settings.shared.dingalingConsent = "ACCEPTED"
        _state.value = _state.value.copy(consent = "ACCEPTED", sharing = true)
        dismissDialog()
        scope.launch {
            flushContributions()
            backfill()
        }
    }

    fun stopSharing() {
        Settings.shared.dingalingConsent = "DECLINED"
        Settings.shared.dingalingPendingContributionsJson = "[]"
        _state.value = _state.value.copy(consent = "DECLINED", sharing = false)
        scope.launch { contributionMutex.withLock { writePending(emptyList()) } }
    }

    fun declineSharing() {
        stopSharing()
        dismissDialog()
    }

    fun logout() {
        val session = token
        Settings.shared.dingalingSessionToken = ""
        Settings.shared.dingalingLogin = ""
        _state.value = _state.value.copy(account = null, error = false)
        _auth.value = DingalingAuthState()
        if (session.isNotBlank()) {
            scope.launch {
                runCatchingCancellable { httpClient.delete("$baseUrl/v1/session") { bearerAuth(session) } }
            }
        }
    }

    fun beginSignIn() {
        if (_auth.value.waiting) return
        _state.value = _state.value.copy(error = false)
        scope.launch {
            try {
                val response = httpClient.post("$baseUrl/v1/auth/device")
                if (response.status != HttpStatusCode.OK) error(response.errorMessage())
                val start = json.decodeFromString<DeviceStart>(response.bodyAsText())
                _auth.value = DingalingAuthState(start.userCode, start.verificationUri, waiting = true)
                repeat((start.expiresIn / start.interval.coerceAtLeast(1)).coerceAtLeast(1)) {
                    delay(start.interval.coerceAtLeast(1) * 1_000L)
                    val poll =
                        runCatchingCancellable {
                            httpClient.post("$baseUrl/v1/auth/device/poll") {
                                contentType(ContentType.Application.Json)
                                setBody("{\"flowId\":${json.encodeToString(start.flowId)}}")
                            }
                        }.getOrNull() ?: return@repeat
                    if (poll.status == HttpStatusCode.OK) {
                        val session = json.decodeFromString<SessionResponse>(poll.bodyAsText())
                        val account = DingalingAccount(session.login, session.entitled, session.balanceMicrousd)
                        Settings.shared.dingalingSessionToken = session.token
                        Settings.shared.dingalingLogin = account.login
                        _state.value = DingalingState(account = account)
                        _auth.value = DingalingAuthState()
                        return@launch
                    }
                    if (!isRetryableDevicePollStatus(poll.status)) error(poll.errorMessage())
                }
                error("GitHub sign-in expired")
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                _auth.value = DingalingAuthState()
                _state.value = _state.value.copy(error = true)
            }
        }
    }

    suspend fun refreshAccount() {
        if (token.isBlank()) return
        try {
            val response = authorizedGet("/v1/account")
            if (response.status == HttpStatusCode.OK) {
                val account = json.decodeFromString<DingalingAccount>(response.bodyAsText())
                Settings.shared.dingalingLogin = account.login
                _state.value = _state.value.copy(account = account, error = false)
            } else if (response.status == HttpStatusCode.Unauthorized) {
                logout()
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            // Account status is refreshed again on the next paid request or app launch.
        }
    }

    suspend fun fetchLyrics(
        videoId: String,
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
    ): DingalingLyrics? {
        if (token.isBlank() || !isVideoId(videoId)) return null
        repeat(4) { attempt ->
            val response =
                runCatchingCancellable {
                    httpClient.get("$baseUrl/v1/lyrics/$videoId") {
                        bearerAuth(token)
                        url {
                            parameters.append("title", title)
                            parameters.append("artist", artist)
                            parameters.append("album", album)
                            parameters.append("durationMs", durationMs.toString())
                        }
                    }
                }.getOrNull() ?: return null
            when (response.status) {
                HttpStatusCode.OK -> {
                    return json.decodeFromString<DingalingLyrics>(response.bodyAsText())
                }

                HttpStatusCode.Accepted -> {
                    if (attempt < 3) delay(1_000)
                }

                HttpStatusCode.Unauthorized -> {
                    logout()
                    return null
                }

                HttpStatusCode.PaymentRequired -> {
                    refreshAccount()
                    return null
                }

                else -> {
                    return null
                }
            }
        }
        return null
    }

    suspend fun translate(
        videoId: String,
        targetLanguage: String,
        lines: List<String>,
        mode: String = "Literal",
    ): List<String>? {
        if (token.isBlank() || !isVideoId(videoId) || lines.isEmpty()) return null
        val response =
            runCatchingCancellable {
                httpClient.post("$baseUrl/v1/translations") {
                    bearerAuth(token)
                    contentType(ContentType.Application.Json)
                    setBody(
                        json.encodeToString(
                            TranslationRequest(videoId, targetLanguage, mode, lines),
                        ),
                    )
                }
            }.getOrNull() ?: return null
        return when (response.status) {
            HttpStatusCode.OK -> {
                json.decodeFromString<TranslationResponse>(response.bodyAsText()).lines
            }

            HttpStatusCode.Unauthorized -> {
                null.also { logout() }
            }

            HttpStatusCode.PaymentRequired -> {
                null.also { refreshAccount() }
            }

            else -> {
                null
            }
        }
    }

    fun reportPlaybackStarted(song: SongItem) {
        contribute(song.toDemand())
    }

    fun reportPlaybackFinished(
        song: SongItem,
        watchMs: Long,
    ) {
        if (watchMs > 0) contribute(song.toDemand(playCount = 1, watchMs = watchMs))
    }

    fun reportLyricsOpened(song: SongItem) {
        contribute(song.toDemand(lyricsOpen = 1))
    }

    private fun contribute(song: DingalingDemand) {
        if (Settings.shared.dingalingConsent != "ACCEPTED" || !isVideoId(song.videoId)) return
        scope.launch { enqueue(listOf(song), randomRequestId()) }
    }

    private suspend fun enqueue(
        songs: List<DingalingDemand>,
        requestId: String,
    ): Boolean =
        contributionMutex.withLock {
            val pending = readPending().toMutableList()
            if (pending.none { it.requestId == requestId }) {
                pending += ContributionBatch(requestId, songs)
                writePending(pending)
            }
            flushLocked(pending)
        }

    suspend fun flushContributions() {
        if (!canContribute()) return
        contributionMutex.withLock { flushLocked(readPending().toMutableList()) }
    }

    private suspend fun flushLocked(pending: MutableList<ContributionBatch>): Boolean {
        while (pending.isNotEmpty() && canContribute()) {
            val response =
                runCatchingCancellable {
                    httpClient.post("$baseUrl/v1/contributions") {
                        contentType(ContentType.Application.Json)
                        setBody(json.encodeToString(pending.first()))
                    }
                }.getOrNull() ?: return false
            if (response.status !in listOf(HttpStatusCode.Accepted, HttpStatusCode.OK)) return false
            if (Settings.shared.dingalingConsent != "ACCEPTED") {
                writePending(emptyList())
                return false
            }
            pending.removeAt(0)
            writePending(pending)
        }
        return pending.isEmpty()
    }

    private suspend fun backfill() {
        if (!canContribute() || Settings.shared.dingalingBackfillLogin == "anonymous") return
        val songs = database.allSongs().first()
        val events = database.events().first()
        val eventStats =
            events.groupBy { it.song.song.id }.mapValues { (_, entries) ->
                entries.size.toLong() to entries.sumOf { it.event.playTime.coerceAtLeast(0) }
            }
        val demand = linkedMapOf<String, DingalingDemand>()
        songs.forEach { song ->
            val stats = eventStats[song.song.id]
            if (song.song.liked || stats != null || song.song.totalPlayTime > 0) {
                demand.merge(
                    song.toDemand(
                        playCount = stats?.first ?: 0,
                        watchMs = maxOf(stats?.second ?: 0, song.song.totalPlayTime),
                        liked = song.song.liked,
                    ),
                )
            }
        }
        platformHistory?.snapshot()?.forEach { demand.merge(it) }
        val remoteLikes =
            runCatchingCancellable {
                if (GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()) {
                    GlobalYouTubeRepository.instance.getPlaylist("VLLM", requireComplete = true).playlistSongs()
                } else {
                    emptyList()
                }
            }.getOrElse { return }
        (SongLikeState.likedSongsFlow.value + remoteLikes).distinctBy { it.id }.forEach {
            demand.merge(it.toDemand(liked = true))
        }
        val installId =
            Settings.shared.dingalingInstallId.ifBlank {
                randomRequestId().also { Settings.shared.dingalingInstallId = it }
            }
        for ((index, chunk) in demand.values
            .filter { isVideoId(it.videoId) }
            .chunked(500)
            .withIndex()) {
            if (!enqueue(chunk, "backfill:$installId:v1:$index")) return
        }
        Settings.shared.dingalingBackfillLogin = "anonymous"
    }

    private fun canContribute(): Boolean = Settings.shared.dingalingConsent == "ACCEPTED"

    private fun readPending(): List<ContributionBatch> =
        runCatchingCancellable { json.decodeFromString<List<ContributionBatch>>(Settings.shared.dingalingPendingContributionsJson) }
            .getOrDefault(emptyList())

    private fun writePending(value: List<ContributionBatch>) {
        Settings.shared.dingalingPendingContributionsJson = json.encodeToString(value)
    }

    private suspend fun authorizedGet(path: String): HttpResponse = httpClient.get("$baseUrl$path") { bearerAuth(token) }

    private suspend fun HttpResponse.errorMessage(): String =
        runCatchingCancellable { bodyAsText().take(300) }.getOrDefault("HTTP ${status.value}")

    private fun randomRequestId(): String = Random.nextBytes(16).joinToString("") { it.toUByte().toString(16).padStart(2, '0') }

    private fun SongItem.toDemand(
        playCount: Long = 0,
        watchMs: Long = 0,
        liked: Boolean = false,
        lyricsOpen: Long = 0,
    ) = DingalingDemand(
        videoId = id,
        title = title,
        artist = artists.joinToString(", ") { it.name },
        album = album?.name.orEmpty(),
        durationMs = (duration ?: 0L) * 1_000,
        playCount = playCount,
        watchMs = watchMs,
        liked = liked,
        lyricsOpen = lyricsOpen,
    )

    private fun Song.toDemand(
        playCount: Long,
        watchMs: Long,
        liked: Boolean,
    ) = DingalingDemand(
        videoId = song.id,
        title = song.title,
        artist = artists.joinToString(", ") { it.name },
        album = album?.title.orEmpty(),
        durationMs = song.duration.toLong() * 1_000,
        playCount = playCount,
        watchMs = watchMs,
        liked = liked,
    )

    private fun MutableMap<String, DingalingDemand>.merge(item: DingalingDemand) {
        val current = this[item.videoId]
        this[item.videoId] =
            if (current == null) {
                item
            } else {
                current.copy(
                    title = item.title.ifBlank { current.title },
                    artist = item.artist.ifBlank { current.artist },
                    album = item.album.ifBlank { current.album },
                    durationMs = maxOf(current.durationMs, item.durationMs),
                    playCount = maxOf(current.playCount, item.playCount),
                    watchMs = maxOf(current.watchMs, item.watchMs),
                    liked = current.liked || item.liked,
                    lyricsOpen = maxOf(current.lyricsOpen, item.lyricsOpen),
                )
            }
    }

    private fun isVideoId(value: String): Boolean = value.length in 6..32 && value.all { it.isLetterOrDigit() || it == '_' || it == '-' }
}

internal fun isRetryableDevicePollStatus(status: HttpStatusCode): Boolean =
    status == HttpStatusCode.Accepted || status == HttpStatusCode.TooManyRequests || status.value >= 500

private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.failure(error)
    }
