// Adapted from https://github.com/paigely/Navic/blob/master/composeApp/src/commonMain/kotlin/paige/navic/data/models/settings/Settings.kt
// Copyright 2026 paige and contributors
// SPDX-License-Identifier: GPL-3.0-only

package com.metrolist.shared.settings

import com.russhwolf.settings.Settings as KmpSettings

class Settings(
    settings: KmpSettings
) : BasePreferenceManager(settings) {
    var visitorData by preference("")
    var dataSyncId by preference("")
    var accountName by preference("")
    var accountEmail by preference("")
    var accountChannelHandle by preference("")
    var accountThumbnail by preference("")
    var useLoginForBrowse by preference(false)

    var contentLanguage by preference("en")
    var contentCountry by preference("US")
    var hideExplicit by preference(false)
    var hideVideoSongs by preference(false)
    var randomizeHomeOrder by preference(false)
    var enableHighRefreshRate by preference(false)
    var dynamicTheme by preference(false)
    var pureBlack by preference(false)
    var pureBlackMiniPlayer by preference(false)
    var miniPlayerBackgroundStyle by preference("DEFAULT")
    var hidePlayerThumbnail by preference(false)
    var hideStatusBarOnFullscreen by preference(false)
    var cropAlbumArt by preference(false)
    var sliderStyle by preference("DEFAULT")
    var useGoogleSans by preference(false)
    var pauseListenHistory by preference(false)
    var pauseSearchHistory by preference(false)
    var syncHistoryToYouTube by preference(false)
    var historyDuration by preference(30f)
    var disableScreenshot by preference(false)
    var developerMode by preference(false)
    var proxyEnabled by preference(false)
    var enableSongCache by preference(true)
    var maxSongCacheSize by preference(1024)
    var maxImageCacheSize by preference(512)
    var audioQuality by preference("AUTO")
    var audioNormalization by preference(false)
    var loudnessLevel by preference("BALANCED")
    var audioOffload by preference(false)
    var autoplay by preference(true)
    var persistentQueue by preference(true)
    var persistentShuffleAcrossQueues by preference(false)
    var rememberShuffleAndRepeat by preference(true)
    var showLyrics by preference(true)
    var seekExtraSeconds by preference(false)
    var pauseOnMute by preference(false)
    var androidAutoYouTubePlaylists by preference(false)
    var androidAutoSectionsOrder by preference("")
    var androidAutoTargetPlaylist by preference("")

    var enableDynamicIcon by preference(false)
    var swipeThumbnail by preference(false)
    var swipeSensitivity by preference(73f)
    var defaultOpenTab by preference("HOME")
    var defaultLibraryChip by preference("LIBRARY")
    var slimNavBar by preference(false)
    var swipeToSong by preference(false)
    var swipeToRemoveSong by preference(false)

    var visibleAutoPlaylists by preference("liked,downloaded,top,cached,uploaded")
    var crossfadeDuration by preference(0f)
    var skipSilence by preference(false)
    var skipSilenceInstant by preference(false)
    var autoSkipNextOnError by preference(false)
    var enableGoogleCast by preference(false)
    var crossfadeEnabled by preference(false)
    var crossfadeGapless by preference(true)
    var autoLoadMore by preference(true)
    var disableLoadMoreWhenRepeatAll by preference(false)
    var similarContent by preference(true)
    var shufflePlaylistFirst by preference(false)
    var preventDuplicateTracksInQueue by preference(false)
    var autoDownloadOnLike by preference(false)
    var stopMusicOnTaskClear by preference(false)
    var resumeOnBluetoothConnect by preference(false)
    var keepScreenOn by preference(false)
    var innerTubeCookie by preference("")
    var queueEditLock by preference(true)

    var isQueueLocked by preference(false)
    var enableDiscordIntegration by preference(false)

    var lyricsProviderOrder by preference("BetterLyrics,SimpMusic,LrcLib,KuGou,LyricsPlus,YouTubeSubtitle,YouTube")
    var lyricsEnabledProviders by preference("BetterLyrics,SimpMusic,LrcLib,KuGou,LyricsPlus,YouTubeSubtitle,YouTube")
    var respectAgentPositioning by preference(true)
    var showIntervalIndicator by preference(true)
    var simpMusicMigrationDone by preference(false)

    companion object {
        val shared = Settings(KmpSettings())
    }
}