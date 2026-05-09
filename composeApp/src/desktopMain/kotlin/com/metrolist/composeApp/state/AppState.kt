/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.metrolist.composeApp.constants.SliderStyle
import com.metrolist.composeApp.listentogether.ListenTogetherClient
import com.metrolist.composeApp.listentogether.ListenTogetherManager
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.HttpURLConnection
import java.net.URI


object AppState {
    val client get() = GlobalInnerTube.client
    internal val scope = CoroutineScope(Dispatchers.Main + Job())

    val listenTogetherManager = ListenTogetherManager(ListenTogetherClient())

    val selectedPlaylistId get() = PlaylistAlbumState.selectedPlaylistId
    var selectedPlaylistIdSetter: String?
        get() = PlaylistAlbumState.selectedPlaylistId
        set(value) { PlaylistAlbumState.selectedPlaylistId = value }

    var isSignedIn by AuthState::isSignedIn
    var profilePicUrl by AuthState::profilePicUrl

    val useAnimatedAlbumGradient: Boolean = false
    fun mainShellContentAlpha(): Float = 1f

    init {
        scope.launch(Dispatchers.IO) {
            try {
                val conn =
                    URI("https://api.github.com/repos/LampDelivery/Metrolist-Desktop/releases/latest")
                        .toURL()
                        .openConnection() as HttpURLConnection
                conn.setRequestProperty("User-Agent", "Metrolist-Desktop/${BuildConfig.APP_VERSION}")
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                conn.connect()
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val tag =
                    Json
                        .parseToJsonElement(body)
                        .jsonObject["tag_name"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.trimStart('v') ?: return@launch
                if (isNewerVersion(tag, BuildConfig.APP_VERSION)) UiState.availableUpdate = tag
            } catch (_: Exception) {
            }
        }

        refreshHistory()
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val l = latest.split(".").mapNotNull { it.toIntOrNull() }
        val c = current.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(l.size, c.size)) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }

    fun addSearchQuery(query: String) = SearchState.addSearchQuery(query)
    fun removeSearchQuery(query: String) = SearchState.removeSearchQuery(query)
    fun search(query: String) = SearchState.search(query)
    fun updateSearchFilter(filter: SearchFilter?) = SearchState.updateSearchFilter(filter)
    fun clearSearchHistory() = SearchState.clearSearchHistory()

    fun shouldShowHomeSection(section: HomeSection): Boolean =
        SettingsState.shouldShowHomeSection(section)

    fun toggleHomeSectionVisibility(sectionTitle: String, visible: Boolean) =
        SettingsState.toggleHomeSectionVisibility(sectionTitle, visible)

    fun updateLyricsAnimationStyle(style: String) { SettingsState.lyricsAnimationStyle = style }
    fun updateLyricsGlowEffect(enabled: Boolean) { SettingsState.lyricsGlowEffect = enabled }
    fun updateLyricsTextSize(size: Float) { SettingsState.lyricsTextSize = size }
    fun updateLyricsLineSpacing(spacing: Float) { SettingsState.lyricsLineSpacing = spacing }

    var selectedLocalPlaylist: String?
        get() = PlaylistAlbumState.selectedLocalPlaylist
        set(value) { PlaylistAlbumState.selectedLocalPlaylist = value }

    internal fun isListenTogetherGuest(): Boolean = PlayerState.isListenTogetherGuest()

    fun playTrack(track: SongItem, list: List<SongItem>? = null) = PlayerState.playTrack(track, list)
    internal suspend fun fetchPlaybackResource(song: SongItem) = PlayerState.fetchPlaybackResource(song)
    internal suspend fun fetchPlaybackResource(videoId: String) = PlayerState.fetchPlaybackResource(videoId)
    internal suspend fun fetchPlaybackResource(videoId: String, hints: com.metrolist.shared.youtube.extraction.models.ContentHints) = PlayerState.fetchPlaybackResource(videoId, hints)
    internal fun playTrackInternal(track: SongItem, list: List<SongItem>? = null) = PlayerState.playTrackInternal(track, list)
    internal suspend fun playTrackInternalSuspend(track: SongItem, list: List<SongItem>? = null) = PlayerState.playTrackInternalSuspend(track, list)
    fun skipNext(fromEOF: Boolean = false) = PlayerState.skipNext(fromEOF)
    fun skipPrevious() = PlayerState.skipPrevious()
    fun addToQueue(songs: List<SongItem>) = PlayerState.addToQueue(songs)
    fun addToQueue(song: SongItem) = PlayerState.addToQueue(song)
    fun startSleepTimer(minutes: Int, stopAfterCurrentSong: Boolean, fadeOut: Boolean) = PlayerState.startSleepTimer(minutes, stopAfterCurrentSong, fadeOut)
    fun clearSleepTimer() = PlayerState.clearSleepTimer()
    fun refreshHistory() = PlayerState.refreshHistory()
    fun fetchRelated(videoId: String) = PlayerState.fetchRelated(videoId)
    fun playNext(songs: List<SongItem>) = PlayerState.playNext(songs)
    fun playNext(song: SongItem) = PlayerState.playNext(song)
    fun toggleLike(song: SongItem) = PlayerState.toggleLike(song)
    fun startRadio(song: SongItem) = PlayerState.startRadio(song)
    fun playFromId(videoId: String) = PlayerState.playFromId(videoId)
    fun fetchUserPlaylists() = PlayerState.fetchUserPlaylists()
    fun addToPlaylist(playlistId: String, song: SongItem) = PlayerState.addToPlaylist(playlistId, song)
    fun togglePlay() = PlayerState.togglePlay()
    internal fun togglePlayInternal() = PlayerState.togglePlayInternal()
    fun seekTo(fraction: Float) = PlayerState.seekTo(fraction)
    internal fun seekToInternal(fraction: Float) = PlayerState.seekToInternal(fraction)

    fun copyToClipboard(text: String) {
        try {
            val sel = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
        } catch (_: Exception) { }
    }

    // -- Settings wrappers --
    fun togglePersistentSideDrawer(enabled: Boolean) { SettingsState.persistentSideDrawer = enabled }
    fun updateFloatingPlayerMode(enabled: Boolean) { SettingsState.isFloatingPlayer = enabled }
    fun updateSliderStyle(style: SliderStyle) { SettingsState.sliderStyle = style.name }
    fun toggleRoundedRectPlayButton(enabled: Boolean) { SettingsState.useRoundedRectPlayButton = enabled }
    fun togglePureBlack(enabled: Boolean) { SettingsState.togglePureBlack(enabled) }
    fun toggleAutoNightMode(enabled: Boolean) { SettingsState.toggleAutoNightMode(enabled) }
    fun applyAutoNightMode(isBright: Boolean) { SettingsState.applyAutoNightMode(isBright) }
    fun toggleDynamicTheme(enabled: Boolean) { SettingsState.dynamicTheme = enabled }
    fun toggleFrostedGlassChrome(enabled: Boolean) { SettingsState.useFrostedGlassChrome = enabled }
    fun toggleHighRefreshRate(enabled: Boolean) { SettingsState.enableHighRefreshRate = enabled }
    fun toggleNewMiniPlayerDesign(enabled: Boolean) { SettingsState.newMiniPlayerDesign = enabled }
    fun toggleNewPlayerDesign(enabled: Boolean) { SettingsState.newPlayerDesign = enabled }
    fun toggleHidePlayerThumbnail(enabled: Boolean) { SettingsState.hidePlayerThumbnail = enabled }
    fun toggleCropAlbumArt(enabled: Boolean) { SettingsState.cropAlbumArt = enabled }
    fun toggleUseLoginForBrowse(enabled: Boolean) { SettingsState.useLoginForBrowse = enabled }
    fun toggleYtmSync(enabled: Boolean) { SettingsState.ytmSync = enabled }
    fun setSelectedThemeColor(color: ULong) { SettingsState.setSelectedThemeColor(color) }
    fun updateThemeMode(mode: ThemeMode) { SettingsState.themeMode = mode }
    fun updateThemeColor(color: Long) { SettingsState.updateThemeColor(color) }
    fun getCurrentThemeIsDark(): Boolean = SettingsState.getCurrentThemeIsDark()
    fun toggleHideExplicit(enabled: Boolean) { SettingsState.hideExplicit = enabled }
    fun toggleHideVideoSongs(enabled: Boolean) { SettingsState.hideVideoSongs = enabled }
    fun toggleShowArtistPhotos(enabled: Boolean) { SettingsState.showArtistPhotos = enabled }
    fun updateContentLanguage(language: String) { SettingsState.contentLanguage = language }
    fun updateContentCountry(country: String) { SettingsState.contentCountry = country }
    fun updateAppLanguage(language: String) { SettingsState.appLanguage = language }
    fun toggleShowArtistDescription(enabled: Boolean) { SettingsState.showArtistDescription = enabled }
    fun toggleShowArtistSubscriberCount(enabled: Boolean) { SettingsState.showArtistSubscriberCount = enabled }
    fun toggleShowMonthlyListeners(enabled: Boolean) { SettingsState.showMonthlyListeners = enabled }
    fun toggleRandomizeHomeOrder(enabled: Boolean) { SettingsState.randomizeHomeOrder = enabled }
    fun updateTopListLength(size: Float) { SettingsState.topListLength = size }
    fun updateQuickPicksMode(mode: String) { SettingsState.quickPicksMode = mode }
    fun togglePauseListenHistory(enabled: Boolean) { SettingsState.pauseListenHistory = enabled }
    fun togglePauseSearchHistory(enabled: Boolean) { SettingsState.pauseSearchHistory = enabled }
    fun toggleSyncHistoryToYouTube(enabled: Boolean) { SettingsState.syncHistoryToYouTube = enabled }
    fun updateHistoryDuration(duration: Float) { SettingsState.historyDuration = duration }
    fun resetPlaybackTracking(songId: String) { PlayerState.resetPlaybackTracking(songId) }
    fun startYouTubeSyncMonitor() { PlayerState.startYouTubeSyncMonitor() }
    fun stopYouTubeSyncMonitor() { PlayerState.stopYouTubeSyncMonitor() }
    fun trySyncCurrentSongToYouTube() { PlayerState.trySyncCurrentSongToYouTube() }
    fun updateAudioQuality(quality: String) { SettingsState.audioQuality = quality }
    fun toggleAudioOffload(enabled: Boolean) { SettingsState.audioOffload = enabled }
    fun togglePersistentQueue(enabled: Boolean) { SettingsState.persistentQueue = enabled }
    fun togglePersistentShuffleAcrossQueues(enabled: Boolean) { SettingsState.persistentShuffleAcrossQueues = enabled }
    fun toggleRememberShuffleAndRepeat(enabled: Boolean) { SettingsState.rememberShuffleAndRepeat = enabled }
    fun toggleSwipeToSong(enabled: Boolean) { SettingsState.swipeToSong = enabled }
    fun toggleSwipeToRemoveSong(enabled: Boolean) { SettingsState.swipeToRemoveSong = enabled }
    fun toggleShowLyrics(enabled: Boolean) { SettingsState.showLyrics = enabled }
    fun toggleSeekExtraSeconds(enabled: Boolean) { SettingsState.seekExtraSeconds = enabled }
    fun togglePauseOnMute(enabled: Boolean) { SettingsState.pauseOnMute = enabled }
    fun toggleResumeOnBluetoothConnect(enabled: Boolean) { SettingsState.resumeOnBluetoothConnect = enabled }
    fun toggleKeepScreenOn(enabled: Boolean) { SettingsState.keepScreenOn = enabled }
    fun toggleDeveloperMode(enabled: Boolean) { SettingsState.developerMode = enabled }
    fun toggleCheckForUpdates(enabled: Boolean) { SettingsState.checkForUpdates = enabled }
    fun openUpdatePage() {
        try {
            Desktop.getDesktop().browse(URI("https://github.com/LampDelivery/Metrolist-Desktop/releases/latest"))
        } catch (_: Exception) { }
    }
    fun clearListenHistory() { PlayerState.clearListenHistory() }
    fun updateDefaultOpenTab(tabId: String) { SettingsState.defaultOpenTab = tabId }
    fun toggleMiniplayerFocusMode() { SettingsState.miniplayerFocusMode = !SettingsState.miniplayerFocusMode }

    fun updateAuth(cookie: String, visitorData: String, dataSyncId: String) = AuthState.updateAuth(cookie, visitorData, dataSyncId)
    fun loadSession() = AuthState.loadSession()
    fun fetchAccountInfo() = AuthState.fetchAccountInfo()
    fun signOut() = AuthState.signOut()

    fun updateHomeSectionOrder(order: List<Int>) {
        SettingsState.homeSectionOrder = order
    }
    fun toggleShowMixedForYou(enabled: Boolean) { SettingsState.showMixedForYou = enabled }
    fun toggleShowListenAgain(enabled: Boolean) { SettingsState.showListenAgain = enabled }
    fun toggleShowRecentlyPlayed(enabled: Boolean) { SettingsState.showRecentlyPlayed = enabled }
    fun toggleShowQuickPicks(enabled: Boolean) { SettingsState.showQuickPicks = enabled }
    fun toggleShowCharts(enabled: Boolean) { SettingsState.showCharts = enabled }
    fun toggleShowNewReleases(enabled: Boolean) { SettingsState.showNewReleases = enabled }
    fun toggleShowMadeForYou(enabled: Boolean) { SettingsState.showMadeForYou = enabled }
    fun toggleShowSimilarTo(enabled: Boolean) { SettingsState.showSimilarTo = enabled }
    fun toggleShowTrendingMusic(enabled: Boolean) { SettingsState.showTrendingMusic = enabled }
    fun toggleShowLikedPlaylist(enabled: Boolean) { SettingsState.showLikedPlaylist = enabled }
    fun toggleShowDownloadedPlaylist(enabled: Boolean) { SettingsState.showDownloadedPlaylist = enabled }
    fun toggleShowTopPlaylist(enabled: Boolean) { SettingsState.showTopPlaylist = enabled }
    fun toggleShowUploadedPlaylist(enabled: Boolean) { SettingsState.showUploadedPlaylist = enabled }
    fun toggleShowCachedPlaylist(enabled: Boolean) { SettingsState.showCachedPlaylist = enabled }

    var likedAlbumsCache by AlbumLikeState::likedAlbumsCache
    fun isAlbumLiked(albumId: String): Boolean = AlbumLikeState.isAlbumLiked(albumId)
    fun toggleAlbumLike(album: AlbumItem) = AlbumLikeState.toggleAlbumLike(album)
    fun getLikedAlbums(): List<AlbumItem> = AlbumLikeState.getLikedAlbums()
}
