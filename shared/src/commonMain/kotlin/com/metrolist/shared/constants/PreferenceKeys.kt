/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.constants

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

val AppIconKey = stringPreferencesKey("appIcon")
val AndroidCustomFontFileKey = stringPreferencesKey("androidCustomFontFile")
val AndroidCustomFontNameKey = stringPreferencesKey("androidCustomFontName")
val AndroidActiveFontIdKey = stringPreferencesKey("androidActiveFontId")
val DynamicThemeKey = booleanPreferencesKey("dynamicTheme")
val EnableSystemWindowFrameKey = booleanPreferencesKey("enableSystemWindowFrame")
val EnableHapticFeedbackKey = booleanPreferencesKey("enableHapticFeedback")
val SlimNavBarKey = booleanPreferencesKey("slimNavBar")
val AndroidMiniPlayerVisibleKey = booleanPreferencesKey("androidMiniPlayerVisible")
val VideoViewerVisibleKey = booleanPreferencesKey("videoViewerVisible")
val PlayVideosInMiniPlayerKey = booleanPreferencesKey("playVideosInMiniPlayer")
val ShowLyricsOnPlayerKey = booleanPreferencesKey("showLyricsOnPlayer")

val SliderTrackThicknessDpKey = floatPreferencesKey("sliderTrackThicknessDp")
val PlaybackSpeedKey = floatPreferencesKey("playbackSpeed")
val SwipeToSongKey = booleanPreferencesKey("swipeToSong")
val SwipeToRemoveSongKey = booleanPreferencesKey("swipeToRemoveSong")
val SpeedDialSurprisePinnedKey = booleanPreferencesKey("speedDialSurprisePinned")
val RecentPlayedSearchSongsJsonKey = stringPreferencesKey("recentPlayedSearchSongsJson")
val PromptContinuePlaybackKey = booleanPreferencesKey("promptContinuePlayback")
val PendingContinuePlaybackKey = booleanPreferencesKey("pendingContinuePlayback")
val VoiceSearchEnabledKey = booleanPreferencesKey("voiceSearchEnabled")
val SentryEnabledKey = booleanPreferencesKey("sentryEnabled")
val ExplicitOnlyKey = booleanPreferencesKey("explicitOnly")
val HideShortSongsKey = booleanPreferencesKey("hideShortSongs")
val MinimumSongDurationSecondsKey = intPreferencesKey("minimumSongDurationSeconds")
val HideNonMusicalVideosKey = booleanPreferencesKey("hideNonMusicalVideos")
val EnableMusicVideosKey = booleanPreferencesKey("enableMusicVideos")
val BlockAiSlopArtistsKey = booleanPreferencesKey("blockAiSlopArtists")
val AiSlopBlocklistCacheKey = stringPreferencesKey("aiSlopBlocklistCache")
val AiSlopBlocklistUpdatedAtKey = longPreferencesKey("aiSlopBlocklistUpdatedAt")
val KnownUploadIdsJsonKey = stringPreferencesKey("knownUploadIdsJson")
val HasNewUploadsKey = booleanPreferencesKey("hasNewUploads")
val ShowBottomNavHomeKey = booleanPreferencesKey("showBottomNavHome")
val ShowBottomNavSearchKey = booleanPreferencesKey("showBottomNavSearch")
val ShowBottomNavLibraryKey = booleanPreferencesKey("showBottomNavLibrary")
val AndroidAutoPinnedPlaylistsJsonKey = stringPreferencesKey("androidAutoPinnedPlaylistsJson")
val AndroidAutoPinnedPlaylistPlaybackModeKey = stringPreferencesKey("androidAutoPinnedPlaylistPlaybackMode")
val PinnedAppItemIdsKey = stringPreferencesKey("pinnedAppItemIds")

// YouTube / network settings
val ContentCountryKey = stringPreferencesKey("contentCountry")
val ContentLanguageKey = stringPreferencesKey("contentLanguage")
val InnerTubeCookieKey = stringPreferencesKey("innerTubeCookie")
val GitHubNTransformEnabledKey = booleanPreferencesKey("githubNTransformEnabled")
val GitHubNTransformConfigUrlKey = stringPreferencesKey("githubNTransformConfigUrl")
val PlayerConfigRemoteSourceUrlKey = stringPreferencesKey("playerConfigRemoteSourceUrl")
val PlayerConfigRemoteEtagKey = stringPreferencesKey("playerConfigRemoteEtag")
val DevtoolsUnlockedKey = booleanPreferencesKey("devtoolsUnlocked")
val DevtoolsPlaybackClientKey = stringPreferencesKey("devtoolsPlaybackClient")
val DevtoolsBenchmarkClientsKey = stringPreferencesKey("devtoolsBenchmarkClients")
val PlaybackClientHealthJsonKey = stringPreferencesKey("playbackClientHealthJson")
val QueuedYouTubeHistoryJsonKey = stringPreferencesKey("queuedYouTubeHistoryJson")
val DownloadQueueJsonKey = stringPreferencesKey("downloadQueueJson")
val LastLibraryRefreshEpochKey = longPreferencesKey("lastLibraryRefreshEpoch")
val LastLibraryRefreshAccountKey = stringPreferencesKey("lastLibraryRefreshAccount")
val LastRemoteLibraryItemKeysJsonKey = stringPreferencesKey("lastRemoteLibraryItemKeysJson")
val PendingRemoteLibraryRemovalKeysJsonKey = stringPreferencesKey("pendingRemoteLibraryRemovalKeysJson")

// Cache settings
val MaxSongCacheSizeKey = intPreferencesKey("maxSongCacheSize")
val MusicVideoCacheJsonKey = stringPreferencesKey("musicVideoCacheJson")
val MusicVideoQualityKey = stringPreferencesKey("musicVideoQuality")
val SeekDurationSecondsKey = intPreferencesKey("seekDurationSeconds")

enum class LibrarySortOrder {
    NAME_ASC,
    NAME_DESC,
    ARTIST_ASC,
    ARTIST_DESC,
    DATE_ADDED_ASC,
    DATE_ADDED_DESC,
}

enum class LibrarySortBy {
    NAME,
    ARTIST,
    DATE_ADDED,
}

enum class TimePeriod {
    ALL_TIME,
    DAY,
    WEEK,
    MONTH,
    YEAR,
    ;

    fun toTimeMillis(): Long =
        when (this) {
            DAY -> {
                Clock.System
                    .now()
                    .minus(kotlin.time.Duration.parse("24h"))
                    .toLocalDateTime(TimeZone.UTC)
                    .toInstant(TimeZone.UTC)
                    .toEpochMilliseconds()
            }

            WEEK -> {
                Clock.System
                    .now()
                    .minus(kotlin.time.Duration.parse("168h"))
                    .toLocalDateTime(TimeZone.UTC)
                    .toInstant(TimeZone.UTC)
                    .toEpochMilliseconds()
            }

            MONTH -> {
                Clock.System
                    .now()
                    .minus(kotlin.time.Duration.parse("720h")) // Rough estimate for a month
                    .toLocalDateTime(TimeZone.UTC)
                    .toInstant(TimeZone.UTC)
                    .toEpochMilliseconds()
            }

            YEAR -> {
                Clock.System
                    .now()
                    .minus(kotlin.time.Duration.parse("8760h")) // Rough estimate for a year
                    .toLocalDateTime(TimeZone.UTC)
                    .toInstant(TimeZone.UTC)
                    .toEpochMilliseconds()
            }

            ALL_TIME -> {
                0
            }
        }
}

enum class QuickPicks {
    QUICK_PICKS,
    LAST_LISTEN,
}

enum class SongSortType {
    CREATE_DATE,
    NAME,
    ARTIST,
    PLAY_TIME,
}

enum class PlaylistSongSortType {
    CUSTOM,
    CREATE_DATE,
    NAME,
    ARTIST,
    PLAY_TIME,
}

enum class AutoPlaylistSongSortType {
    CREATE_DATE,
    NAME,
    ARTIST,
    PLAY_TIME,
}

enum class ArtistSortType {
    CREATE_DATE,
    NAME,
    SONG_COUNT,
    PLAY_TIME,
}

enum class ArtistSongSortType {
    CREATE_DATE,
    NAME,
    PLAY_TIME,
}

enum class AlbumSortType {
    CREATE_DATE,
    NAME,
    ARTIST,
    YEAR,
    SONG_COUNT,
    LENGTH,
    PLAY_TIME,
}

enum class PlaylistSortType {
    CREATE_DATE,
    NAME,
    SONG_COUNT,
    LAST_UPDATED,
}

enum class PodcastFilter {
    EPISODES,
    CHANNELS,
    DOWNLOADED,
}
