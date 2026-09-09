/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.constants

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

val AppIconKey = stringPreferencesKey("appIcon")
val AndroidCustomFontFileKey = stringPreferencesKey("androidCustomFontFile")
val AndroidCustomFontNameKey = stringPreferencesKey("androidCustomFontName")
val AndroidActiveFontIdKey = stringPreferencesKey("androidActiveFontId")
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
val LibraryManualOrderKey = stringPreferencesKey("libraryManualOrder")

// YouTube / network settings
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
val KeepDownloadedPlaylistsJsonKey = stringPreferencesKey("keepDownloadedPlaylistsJson")
val LastLibraryRefreshEpochKey = longPreferencesKey("lastLibraryRefreshEpoch")
val LastLibraryRefreshAccountKey = stringPreferencesKey("lastLibraryRefreshAccount")
val LastRemoteLibraryItemKeysJsonKey = stringPreferencesKey("lastRemoteLibraryItemKeysJson")
val PendingRemoteLibraryRemovalKeysJsonKey = stringPreferencesKey("pendingRemoteLibraryRemovalKeysJson")
val DeletedPlaylistIdsJsonKey = stringPreferencesKey("deletedPlaylistIdsJson")
val DingalingConsentKey = stringPreferencesKey("dingalingConsent")
val DingalingSessionTokenKey = stringPreferencesKey("dingalingSessionToken")
val DingalingLoginKey = stringPreferencesKey("dingalingLogin")
val DingalingBackfillLoginKey = stringPreferencesKey("dingalingBackfillLogin")
val DingalingInstallIdKey = stringPreferencesKey("dingalingInstallId")
val DingalingPendingContributionsJsonKey = stringPreferencesKey("dingalingPendingContributionsJson")

// Cache settings
val AppleMusicArtistImagesKey = booleanPreferencesKey("enableAppleMusicArtistArtwork")
val AppleMusicArtistVideosKey = booleanPreferencesKey("enableAppleMusicArtistVideos")
val AppleMusicArtistVideoResolutionKey = stringPreferencesKey("appleMusicArtistVideoResolution")
val MusicVideoCacheJsonKey = stringPreferencesKey("musicVideoCacheJson")
val MusicVideoQualityKey = stringPreferencesKey("musicVideoQuality")
val SeekDurationSecondsKey = intPreferencesKey("seekDurationSeconds")

enum class SongSortType {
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
