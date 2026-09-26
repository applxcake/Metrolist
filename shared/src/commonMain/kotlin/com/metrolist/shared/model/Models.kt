package com.metrolist.shared.model

import com.metrolist.shared.api.PlaylistPage
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
sealed class YTItem {
    abstract val id: String
    abstract val title: String
    abstract val thumbnail: String?
    open val libraryAddedAt: Long? get() = null
    open val libraryUpdatedAt: Long? get() = null
}

@Serializable
data class SongItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String?,
    val artists: List<ArtistTiny>,
    val album: AlbumTiny?,
    val duration: Long? = null,
    val isExplicit: Boolean = false,
    val endpointParams: String? = null,
    val libraryAddToken: String? = null,
    val libraryRemoveToken: String? = null,
    val musicVideoType: String? = null,
    val isUploaded: Boolean = false,
    val isLocal: Boolean = false,
    val uploadEntityId: String? = null,
    val playlistSetVideoId: String? = null,
    val podcastId: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val totalTrackCount: Int? = null,
    val genre: String? = null,
    val queueSourceTitle: String? = null,
    val playCountText: String? = null,
    val isNew: Boolean = false,
    val customTitle: String? = null,
    val customArtist: String? = null,
    val canonicalTitle: String? = null,
    val canonicalArtists: List<ArtistTiny>? = null,
    val explicitness: Boolean? = null,
    override val libraryAddedAt: Long? = null,
    override val libraryUpdatedAt: Long? = null,
) : YTItem()

val SongItem.artworkExplicitness: Boolean?
    get() = if (isExplicit) true else explicitness

@Serializable
data class AlbumItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String?,
    val artists: List<ArtistTiny>,
    val year: String? = null,
    val playlistId: String? = null,
    val isExplicit: Boolean = false,
    val type: String? = null,
    val isNew: Boolean = false,
    val songCount: Int? = null,
    val duration: Long? = null,
    val playtime: Long? = null,
    override val libraryAddedAt: Long? = null,
    override val libraryUpdatedAt: Long? = null,
) : YTItem()

@Serializable
data class ArtistItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String?,
    val subscribers: String? = null,
    val banner: String? = null,
    val description: String? = null,
    val monthlyListeners: String? = null,
    val viewCount: String? = null,
    val radioEndpointParams: String? = null,
    val isSubscribed: Boolean = false,
    val songCount: Int? = null,
    val playtime: Long? = null,
    val isBlocked: Boolean = false,
    override val libraryAddedAt: Long? = null,
    override val libraryUpdatedAt: Long? = null,
) : YTItem()

fun ArtistItem.forArtistScreenMenu(): ArtistItem = copy(thumbnail = banner ?: thumbnail)

@Serializable
data class PlaylistItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String?,
    val author: String? = null,
    val songCount: String? = null,
    val playEndpointParams: String? = null,
    val radioEndpointParams: String? = null,
    val isEditable: Boolean = false,
    val description: String? = null,
    val isLocal: Boolean = false,
    val playtime: Long? = null,
    override val libraryAddedAt: Long? = null,
    override val libraryUpdatedAt: Long? = null,
) : YTItem()

@Serializable
data class PodcastItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String?,
    val author: String? = null,
    val episodeCount: String? = null,
    val channelId: String? = null,
    override val libraryAddedAt: Long? = null,
    override val libraryUpdatedAt: Long? = null,
) : YTItem()

@Serializable
data class EpisodeItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String?,
    val author: ArtistTiny? = null,
    val publishDateText: String? = null,
    val duration: Long? = null,
    val description: String? = null,
    val podcastId: String? = null,
    val saved: Boolean = false,
    val playlistSetVideoId: String? = null,
    override val libraryAddedAt: Long? = null,
    override val libraryUpdatedAt: Long? = null,
) : YTItem()

internal fun YTItem.isAvailableOffline(cachedSongIds: Set<String>): Boolean =
    when (this) {
        is SongItem -> isLocal || id in cachedSongIds
        is EpisodeItem -> id in cachedSongIds
        else -> true
    }

fun EpisodeItem.toSongItem(podcastTitle: String? = null): SongItem =
    SongItem(
        id = id,
        title = title,
        thumbnail = thumbnail,
        artists = listOfNotNull(author),
        album = podcastId?.let { AlbumTiny(it, podcastTitle ?: author?.name.orEmpty()) },
        duration = duration,
        musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
        playlistSetVideoId = playlistSetVideoId,
        podcastId = podcastId,
        libraryAddedAt = libraryAddedAt,
        libraryUpdatedAt = libraryUpdatedAt,
    )

@Serializable
data class BrowseItem(
    override val id: String,
    override val title: String,
    override val thumbnail: String? = null,
    val params: String? = null,
    val subtitle: String? = null,
) : YTItem()

@Serializable
data class ArtistTiny(
    val id: String?,
    val name: String,
    val thumbnail: String? = null,
)

@Serializable
data class AlbumTiny(
    val id: String?,
    val name: String,
)

@Serializable
data class HomeSection(
    val title: String,
    val items: List<YTItem>,
    val subtitle: String? = null,
    val browseId: String? = null,
    val params: String? = null,
    val isListStyle: Boolean = false,
    val isCategoryComponent: Boolean = false,
    val isMultiRow: Boolean = false,
    val continuation: String? = null,
    val hasTitle: Boolean = true,
    val isPersonal: Boolean = false,
    val thumbnail: String? = null,
    val headerBrowseId: String? = null,
)

@Serializable
data class AlbumPage(
    val album: AlbumItem,
    val songs: List<SongItem>,
    val otherVersions: List<AlbumItem> = emptyList(),
    val artistAlbums: List<AlbumItem> = emptyList(),
    val description: String? = null,
    @Transient val playlistPage: PlaylistPage? = null,
)

@Serializable
data class PodcastPage(
    val podcast: PodcastItem,
    val episodes: List<EpisodeItem>,
    val description: String? = null,
    val saved: Boolean = false,
    val continuation: String? = null,
)

/** Result of loading an artist page, including per-section "view all" browse IDs. */
data class ArtistPageResult(
    val sections: Map<String, List<YTItem>>,
    /** Maps section title -> (browseId, params?) for "See all" navigation. */
    val sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
) {
    // Video shelves can use the same playlist browse-ID prefix as the primary track shelf.
    val topTracksSection: String?
        get() =
            sections.entries
                .firstOrNull { (title, items) ->
                    sectionBrowseIds[title]?.first?.startsWith("VLOL") == true &&
                        items.isNotEmpty() && items.all { it is SongItem && !it.isVideoSong }
                }?.key
}

@Serializable
data class Chip(
    val title: String,
    val params: String? = null,
    val browseId: String? = null,
)

fun String?.isPodcastBrowseId(): Boolean =
    this != null &&
        (startsWith("FEmusic_podcast") || startsWith("FEmusic_episode") || startsWith("MPSP"))

val Chip.isPodcastChip: Boolean
    get() = browseId.isPodcastBrowseId()

fun List<Chip>.filterPodcastChips(hidePodcasts: Boolean): List<Chip> = if (hidePodcasts) filterNot { it.isPodcastChip } else this

@Serializable
data class HomePageData(
    val chips: List<Chip> = emptyList(),
    val sections: List<HomeSection> = emptyList(),
    val continuation: String? = null,
)

@Serializable
data class BrowsePageData(
    val title: String? = null,
    val sections: List<HomeSection> = emptyList(),
    val continuation: String? = null,
)

@Serializable
data class SearchSummary(
    val title: String,
    val items: List<YTItem>,
)

@Serializable
data class SearchSummaryPage(
    val summaries: List<SearchSummary>,
)

@Serializable
enum class SearchFilter(
    val value: String,
    val label: String,
) {
    SONG("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D", "Songs"),
    VIDEO("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D", "Videos"),
    ALBUM("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D", "Albums"),
    ARTIST("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D", "Artists"),
    FEATURED_PLAYLIST("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D", "Playlists"),
    COMMUNITY_PLAYLIST("EgeKAQQoAEABagoQAxAEEAoQCRAF", "Community Playlists"),
    PODCAST("EgWKAQJQAWoKEAkQChAFEAMQBA%3D%3D", "Podcasts"),
    EPISODE("EgWKAQJIAWoKEAkQChAFEAMQBA%3D%3D", "Episodes"),
    PROFILE("EgWKAQJYAWoSEAUQCRADEAQQEBAVEAoQDhAR", "Profiles"),
}

fun List<SearchFilter>.filterAvailableSearchFilters(
    hideVideoSongs: Boolean,
    hidePodcasts: Boolean,
): List<SearchFilter> =
    filterNot {
        (hideVideoSongs && it == SearchFilter.VIDEO) ||
            (hidePodcasts && (it == SearchFilter.PODCAST || it == SearchFilter.EPISODE))
    }

fun List<YTItem>.filterEpisodeSearchResults(filter: SearchFilter): List<YTItem> =
    if (filter == SearchFilter.EPISODE) {
        filter { it is EpisodeItem || (it is SongItem && it.isPodcast) }
    } else {
        this
    }

@Serializable
data class SearchResultPage(
    val items: List<YTItem>,
    val continuation: String? = null,
)

@Serializable
data class SearchSuggestions(
    val queries: List<String>,
    val recommendedItems: List<YTItem>,
)

// Filtering extensions for search results
const val MUSIC_VIDEO_TYPE_OMV = "MUSIC_VIDEO_TYPE_OMV"
const val MUSIC_VIDEO_TYPE_UNSPECIFIED_VIDEO = "MUSIC_VIDEO_TYPE_UNSPECIFIED_VIDEO"
const val MUSIC_VIDEO_TYPE_VIDEO = "MUSIC_VIDEO_TYPE_VIDEO"

val SongItem.isVideoSong: Boolean
    get() = isVideoType(musicVideoType)

val SongItem.isOfficialMusicVideo: Boolean
    get() = isOfficialVideoType(musicVideoType)

/** Video items that are not official music videos (e.g. UGC clips, regular videos). */
val SongItem.isNonMusicalVideo: Boolean
    get() =
        isVideoSong &&
            musicVideoType != MUSIC_VIDEO_TYPE_UNSPECIFIED_VIDEO &&
            !isOfficialMusicVideo

/** Stable identity shared by an audio track and its music video (same title and artists). */
fun SongItem.trackDedupKey(): String = "track:${title.trim().lowercase()}:${artists.mapNotNull { it.id }.sorted().joinToString(",")}"

val SongItem.canSwitchToMusicVideo: Boolean
    get() =
        !isVideoSong &&
            !isUploaded &&
            !isLocal &&
            !id.startsWith("local_") &&
            !isPodcast

val SongItem.canSwitchToAudioTrack: Boolean
    get() =
        isVideoSong &&
            !isUploaded &&
            !isLocal &&
            !id.startsWith("local_") &&
            !isPodcast

val SongItem.canToggleMusicVideo: Boolean
    get() = !isLocal && !id.startsWith("local_") && !isPodcast

/** 16:9 video preview thumbnail for video songs, else the standard square artwork. */
val SongItem.previewThumbnailUrl: String?
    get() =
        if (isVideoSong && id.isNotBlank() && (thumbnail == null || thumbnail.contains("i.ytimg.com/vi/"))) {
            "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        } else {
            thumbnail
        }

/** Aspect ratio for preview cards/lists: 16:9 for video songs, 1:1 otherwise. */
val SongItem.previewAspectRatio: Float
    get() =
        if (isVideoSong && (thumbnail == null || thumbnail.contains("i.ytimg.com/vi/"))) {
            16f / 9f
        } else {
            1f
        }

val YTItem.isPodcast: Boolean
    get() =
        when (this) {
            is PodcastItem, is EpisodeItem -> {
                true
            }

            is BrowseItem -> {
                id.isPodcastBrowseId()
            }

            is PlaylistItem -> {
                id.isPodcastBrowseId()
            }

            is SongItem -> {
                !podcastId.isNullOrBlank() ||
                    parseMusicVideoType(musicVideoType) == MusicVideoType.PODCAST_EPISODE
            }

            else -> {
                false
            }
        }

fun List<YTItem>.filterExplicit(hideExplicit: Boolean): List<YTItem> =
    if (!hideExplicit) {
        this
    } else {
        this.filter {
            when (it) {
                is SongItem -> !it.isExplicit
                else -> true
            }
        }
    }

fun List<YTItem>.filterExplicitOnly(explicitOnly: Boolean): List<YTItem> =
    if (explicitOnly) filterNot { it is SongItem && !it.isExplicit } else this

fun List<YTItem>.filterShortSongs(
    hideShortSongs: Boolean,
    minimumDurationSeconds: Int,
): List<YTItem> =
    if (hideShortSongs) {
        filterNot { item ->
            item is SongItem &&
                item.duration?.let { duration -> duration > 0L && duration < minimumDurationSeconds.toLong() } == true
        }
    } else {
        this
    }

fun List<YTItem>.filterVideoSongs(hideVideoSongs: Boolean): List<YTItem> =
    if (!hideVideoSongs) {
        this
    } else {
        this.filter { it !is SongItem || !it.isVideoSong }
    }

fun List<YTItem>.filterLocalizedAudioReleases(): List<YTItem> =
    filter { item ->
        when (item) {
            is SongItem -> !item.isVideoSong
            is AlbumItem -> true
            else -> false
        }
    }

fun List<YTItem>.filterPodcasts(hidePodcasts: Boolean): List<YTItem> = if (hidePodcasts) filterNot { it.isPodcast } else this

fun List<YTItem>.filterYoutubeShorts(hideYoutubeShorts: Boolean): List<YTItem> =
    if (!hideYoutubeShorts) {
        this
    } else {
        this.filter {
            when (it) {
                is SongItem -> it.endpointParams?.contains("shortsId") != true
                else -> true
            }
        }
    }

enum class LyricsProvider {
    AUTO,
    LYPRIO,
    BETTERLYRICS,
    UNISON,
    SIMPMUSIC,
    LRCLIB,
    KUGOU,
    PAXSENIX,
    YOUTUBESUBTITLE,
    LYRICSPLUS,
    ZEMER,
    YOUTUBE,
    ;

    companion object {
        /** Strips these from persisted user order; they are not shown in lyrics source settings. */
        val alwaysLastFallbacks: List<LyricsProvider> = listOf(YOUTUBESUBTITLE, YOUTUBE)

        /** Shown in lyrics source settings (reorder / enable). */
        val userConfigurable: List<LyricsProvider> =
            listOf(LYPRIO, BETTERLYRICS, UNISON, LRCLIB, KUGOU, PAXSENIX, LYRICSPLUS, ZEMER)

        private val legacyDefaultUserOrder = listOf(LYRICSPLUS, BETTERLYRICS, LRCLIB, KUGOU)
        private val previousDefaultUserOrder = listOf(BETTERLYRICS, UNISON, LRCLIB, KUGOU, PAXSENIX, LYRICSPLUS, ZEMER)

        /**
         * After all user-enabled sources are tried: YouTube subtitles, then YouTube Music lyrics.
         * These are not user-toggleable.
         */
        val afterUserLyricsFallbacks: List<LyricsProvider> = listOf(YOUTUBESUBTITLE, YOUTUBE)

        /**
         * Resolves a token from persisted settings (canonical [name] or legacy CSV labels).
         */
        fun parseTokenFromSettings(token: String): LyricsProvider? {
            val t = token.trim()
            if (t.isEmpty()) return null
            entries.find { it.name == t }?.let { return it }
            return when (t) {
                "Lyprio" -> LYPRIO
                "BetterLyrics" -> BETTERLYRICS
                "Unison" -> UNISON
                "LyricsPlus" -> LYRICSPLUS
                "LrcLib" -> LRCLIB
                "KuGou" -> KUGOU
                "Paxsenix" -> PAXSENIX
                "SimpMusic" -> SIMPMUSIC
                "Zemer" -> ZEMER
                "YouTubeSubtitle" -> YOUTUBESUBTITLE
                "YouTube Music", "YouTube" -> YOUTUBE
                else -> null
            }
        }

        /**
         * User-configurable order from stored CSV, stripping fixed fallbacks and deduplicating
         * while preserving order. Appends any missing user-configurable entries in default order.
         */
        fun parseUserOrderFromStoredCsv(csv: String): List<LyricsProvider> {
            val parsed =
                csv.split(",").mapNotNull { parseTokenFromSettings(it) }.filter { it != AUTO }
            if (parsed.isEmpty() || parsed == legacyDefaultUserOrder || parsed == previousDefaultUserOrder) return userConfigurable
            val withoutFallbacks = parsed.filter { it !in alwaysLastFallbacks }
            val seen = mutableSetOf<LyricsProvider>()
            for (p in withoutFallbacks) {
                if (p in userConfigurable) seen.add(p)
            }
            val ordered = seen.toMutableList()
            for (p in userConfigurable) {
                if (p !in ordered) ordered.add(p)
            }
            return ordered
        }

        fun parseEnabledFromStoredCsv(csv: String): Set<LyricsProvider> {
            val trimmed = csv.trim()
            if (trimmed.equals("NONE", ignoreCase = true)) return emptySet()
            if (trimmed.isBlank()) return userConfigurable.toSet()
            val parsed =
                trimmed.split(",").mapNotNull { parseTokenFromSettings(it) }.filter { it in userConfigurable }
            if (parsed == legacyDefaultUserOrder || parsed == previousDefaultUserOrder) return userConfigurable.toSet()
            return parsed.toSet()
        }

        fun preferredProvidersForFetch(
            userOrder: List<LyricsProvider>,
            enabled: Set<LyricsProvider>,
        ): List<LyricsProvider> {
            val userEnabled = userOrder.filter { it in enabled }
            if (userEnabled.isEmpty()) {
                return afterUserLyricsFallbacks
            }
            return userEnabled + afterUserLyricsFallbacks
        }
    }
}

enum class ArtistSource { YOUTUBE, ITUNES, LASTFM, CUSTOM }

data class ArtistPhoto(
    val url: String,
    val source: String,
)
