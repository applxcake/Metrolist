package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

private const val MAX_CACHED_ARTISTS = 50
private val REFRESH_INTERVAL = 24.hours

@Serializable
internal data class CachedLastFmArtist(
    val data: LastFmArtistData,
    val fetchedAtMillis: Long = 0,
    val language: String = "",
)

/**
 * The one source of an artist's Last.fm data, so every screen shows the same photos and bio. Screens render what is
 * stored right away; [refresh] replaces it in the background, and only a change reaches them.
 */
class LastFmArtistCache internal constructor(
    private val read: () -> String,
    private val write: (String) -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val contentLanguage: () -> String = LastFM::contentLanguage,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val entries =
        MutableStateFlow(
            runCatching { json.decodeFromString<Map<String, CachedLastFmArtist>>(read()) }.getOrDefault(emptyMap()),
        )

    // One refresh at a time, so screens opened together share a fetch instead of racing for the same artist.
    private val refreshLock = Mutex()

    internal fun currentLanguage(): String = contentLanguage()

    fun get(artistId: String): LastFmArtistData? = entries.value[artistId]?.current()

    fun artist(artistId: String): Flow<LastFmArtistData?> = entries.map { it[artistId]?.current() }.distinctUntilChanged()

    // A bio stored under another content language stays hidden until a refresh replaces it.
    private fun CachedLastFmArtist.current() = if (language == contentLanguage()) data else data.copy(summary = null)

    /** Fetches the artist unless the stored copy is recent. A failed fetch leaves the stored copy in place. */
    suspend fun refresh(
        artistId: String,
        artistName: String,
        catalogTitles: List<String>,
        client: HttpClient = GlobalInnerTube.client,
    ) = refreshLock.withLock {
        val cached = entries.value[artistId]
        val language = contentLanguage()
        val isRecent = cached != null && now() - cached.fetchedAtMillis < REFRESH_INTERVAL.inWholeMilliseconds
        if (isRecent && cached?.language == language) return@withLock
        val renderPage = LastFM.renderedPageLoader
        val matched = LastFM.getMatchedArtist(client, artistName, catalogTitles, language, renderPage) ?: return@withLock
        val fallbackPhotos = listOfNotNull(LastFM.parseArtistImage(matched.info), matched.page?.avatarUrl)
        val audience = LastFM.parseArtistAudience(matched.info, matched.page)

        fun toPhotos(vararg sources: List<String>) =
            sources
                .asSequence()
                .flatten()
                .filter { it.isNotBlank() && !it.contains(LASTFM_PLACEHOLDER_HASH) }
                .distinct()
                .map { ArtistPhoto(it, LastFM.photoPageUrl(artistName, it)) }
                .toList()
        val metadata =
            LastFmArtistData(
                photos =
                    cached
                        ?.data
                        ?.photos
                        .orEmpty()
                        .ifEmpty { toPhotos(fallbackPhotos) },
                tags = audience.genres,
                summary = LastFM.parseArtistBio(matched.info, matched.page, language),
            )
        store(artistId, metadata, cached?.fetchedAtMillis ?: 0, language)
        val gallery = LastFM.getArtistPhotos(client, artistName, renderPage)
        // An empty gallery may only mean Last.fm challenged the request, so it keeps the photos and retries next visit.
        if (gallery.isNotEmpty()) {
            store(artistId, metadata.copy(photos = toPhotos(gallery, fallbackPhotos)), now(), language)
        }
    }

    private fun store(
        artistId: String,
        data: LastFmArtistData,
        fetchedAtMillis: Long,
        language: String,
    ) {
        val entry = CachedLastFmArtist(data, fetchedAtMillis, language)
        if (entries.value[artistId] == entry) return
        entries.update { current ->
            // Reinserting keeps the most recently updated artists at the end, so the oldest are dropped first.
            (current - artistId + (artistId to entry)).toList().takeLast(MAX_CACHED_ARTISTS).toMap()
        }
        write(json.encodeToString(entries.value))
    }

    companion object {
        val shared by lazy {
            LastFmArtistCache(
                read = { Settings.shared.lastFmArtistCacheJson },
                write = { Settings.shared.lastFmArtistCacheJson = it },
            )
        }
    }
}
