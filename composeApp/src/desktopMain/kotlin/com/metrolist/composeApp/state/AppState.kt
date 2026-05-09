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

    fun togglePersistentSideDrawer(enabled: Boolean) {
        SettingsState.togglePersistentSideDrawer(enabled)
    }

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

    private fun isNewerVersion(
        latest: String,
        current: String,
    ): Boolean {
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

    fun toggleHomeSectionVisibility(
        sectionTitle: String,
        visible: Boolean,
    ) = SettingsState.toggleHomeSectionVisibility(sectionTitle, visible)

    fun updateLyricsAnimationStyle(style: String) {
        SettingsState.updateLyricsAnimationStyle(style)
    }

    fun updateLyricsGlowEffect(enabled: Boolean) {
        SettingsState.updateLyricsGlowEffect(enabled)
    }

    fun updateLyricsTextSize(size: Float) {
        SettingsState.updateLyricsTextSize(size)
    }

    fun updateLyricsLineSpacing(spacing: Float) {
        SettingsState.updateLyricsLineSpacing(spacing)
    }

    var selectedLocalPlaylist: String?
        get() = PlaylistAlbumState.selectedLocalPlaylist
        set(value) { PlaylistAlbumState.selectedLocalPlaylist = value }

    internal fun isListenTogetherGuest(): Boolean = PlayerState.isListenTogetherGuest()

    fun playTrack(
        track: SongItem,
        list: List<SongItem>? = null,
    ) = PlayerState.playTrack(track, list)

    internal suspend fun fetchPlaybackResource(song: SongItem) = PlayerState.fetchPlaybackResource(song)

    internal suspend fun fetchPlaybackResource(videoId: String) = PlayerState.fetchPlaybackResource(videoId)

    internal suspend fun fetchPlaybackResource(
        videoId: String,
        hints: com.metrolist.shared.youtube.extraction.models.ContentHints,
    ) = PlayerState.fetchPlaybackResource(videoId, hints)

    internal fun playTrackInternal(
        track: SongItem,
        list: List<SongItem>? = null,
    ) = PlayerState.playTrackInternal(track, list)

    internal suspend fun playTrackInternalSuspend(
        track: SongItem,
        list: List<SongItem>? = null,
    ) = PlayerState.playTrackInternalSuspend(track, list)

    fun skipNext(fromEOF: Boolean = false) = PlayerState.skipNext(fromEOF)

    fun skipPrevious() = PlayerState.skipPrevious()

    fun addToQueue(songs: List<SongItem>) = PlayerState.addToQueue(songs)

    fun addToQueue(song: SongItem) = PlayerState.addToQueue(song)

    fun startSleepTimer(
        minutes: Int,
        stopAfterCurrentSong: Boolean,
        fadeOut: Boolean,
    ) = PlayerState.startSleepTimer(minutes, stopAfterCurrentSong, fadeOut)

    fun clearSleepTimer() = PlayerState.clearSleepTimer()

    fun refreshHistory() = PlayerState.refreshHistory()

    fun fetchRelated(videoId: String) = PlayerState.fetchRelated(videoId)

    fun playNext(songs: List<SongItem>) = PlayerState.playNext(songs)

    fun playNext(song: SongItem) = PlayerState.playNext(song)

    fun toggleLike(song: SongItem) = PlayerState.toggleLike(song)

    fun startRadio(song: SongItem) = PlayerState.startRadio(song)

    fun playFromId(videoId: String) = PlayerState.playFromId(videoId)

    fun fetchUserPlaylists() = PlayerState.fetchUserPlaylists()

    fun addToPlaylist(
        playlistId: String,
        song: SongItem,
    ) = PlayerState.addToPlaylist(playlistId, song)

    fun copyToClipboard(text: String) {
        try {
            val sel = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
        } catch (_: Exception) {
        }
    }

    fun togglePlay() = PlayerState.togglePlay()

    internal fun togglePlayInternal() = PlayerState.togglePlayInternal()

    fun seekTo(fraction: Float) = PlayerState.seekTo(fraction)

    internal fun seekToInternal(fraction: Float) = PlayerState.seekToInternal(fraction)

    fun updateFloatingPlayerMode(enabled: Boolean) {
        SettingsState.updateFloatingPlayerMode(enabled)
    }

    fun updateSliderStyle(style: SliderStyle) {
        SettingsState.updateSliderStyle(style)
    }

    fun toggleRoundedRectPlayButton(enabled: Boolean) {
        SettingsState.toggleRoundedRectPlayButton(enabled)
    }

    fun togglePureBlack(enabled: Boolean) {
        SettingsState.togglePureBlack(enabled)
    }

    fun toggleAutoNightMode(enabled: Boolean) {
        SettingsState.toggleAutoNightMode(enabled)
    }

    fun applyAutoNightMode(isBright: Boolean) {
        SettingsState.applyAutoNightMode(isBright)
    }

    fun toggleDynamicTheme(enabled: Boolean) {
        SettingsState.toggleDynamicTheme(enabled)
    }

    fun toggleFrostedGlassChrome(enabled: Boolean) {
        SettingsState.toggleFrostedGlassChrome(enabled)
    }

    fun toggleHighRefreshRate(enabled: Boolean) {
        SettingsState.toggleHighRefreshRate(enabled)
    }

    fun toggleNewMiniPlayerDesign(enabled: Boolean) {
        SettingsState.toggleNewMiniPlayerDesign(enabled)
    }

    fun toggleNewPlayerDesign(enabled: Boolean) {
        SettingsState.toggleNewPlayerDesign(enabled)
    }

    fun toggleHidePlayerThumbnail(enabled: Boolean) {
        SettingsState.toggleHidePlayerThumbnail(enabled)
    }

    fun toggleCropAlbumArt(enabled: Boolean) {
        SettingsState.toggleCropAlbumArt(enabled)
    }

    fun toggleUseLoginForBrowse(enabled: Boolean) {
        SettingsState.toggleUseLoginForBrowse(enabled)
    }

    fun toggleYtmSync(enabled: Boolean) {
        SettingsState.toggleYtmSync(enabled)
    }

    fun setSelectedThemeColor(color: ULong) {
        SettingsState.setSelectedThemeColor(color)
    }

    fun updateThemeMode(mode: ThemeMode) {
        SettingsState.updateThemeMode(mode)
    }

    fun updateThemeColor(color: Long) {
        SettingsState.updateThemeColor(color)
    }

    fun getCurrentThemeIsDark(): Boolean = SettingsState.getCurrentThemeIsDark()

    fun toggleHideExplicit(enabled: Boolean) {
        SettingsState.toggleHideExplicit(enabled)
    }

    fun toggleHideVideoSongs(enabled: Boolean) {
        SettingsState.toggleHideVideoSongs(enabled)
    }

    fun toggleShowArtistPhotos(enabled: Boolean) {
        SettingsState.toggleShowArtistPhotos(enabled)
    }

    fun updateContentLanguage(language: String) {
        SettingsState.updateContentLanguage(language)
    }

    fun updateContentCountry(country: String) {
        SettingsState.updateContentCountry(country)
    }

    fun updateAppLanguage(language: String) {
        SettingsState.updateAppLanguage(language)
    }

    fun toggleShowArtistDescription(enabled: Boolean) {
        SettingsState.toggleShowArtistDescription(enabled)
    }

    fun toggleShowArtistSubscriberCount(enabled: Boolean) {
        SettingsState.toggleShowArtistSubscriberCount(enabled)
    }

    fun toggleShowMonthlyListeners(enabled: Boolean) {
        SettingsState.toggleShowMonthlyListeners(enabled)
    }

    fun toggleRandomizeHomeOrder(enabled: Boolean) {
        SettingsState.toggleRandomizeHomeOrder(enabled)
    }

    fun updateTopListLength(size: Float) {
        SettingsState.updateTopListLength(size)
    }

    fun updateQuickPicksMode(mode: String) {
        SettingsState.updateQuickPicksMode(mode)
    }

    fun togglePauseListenHistory(enabled: Boolean) {
        SettingsState.togglePauseListenHistory(enabled)
    }

    fun togglePauseSearchHistory(enabled: Boolean) {
        SettingsState.togglePauseSearchHistory(enabled)
    }

    fun toggleSyncHistoryToYouTube(enabled: Boolean) {
        SettingsState.toggleSyncHistoryToYouTube(enabled)
    }

    fun updateHistoryDuration(duration: Float) {
        SettingsState.updateHistoryDuration(duration)
    }

    fun resetPlaybackTracking(songId: String) {
        PlayerState.resetPlaybackTracking(songId)
    }

    fun startYouTubeSyncMonitor() {
        PlayerState.startYouTubeSyncMonitor()
    }

    fun stopYouTubeSyncMonitor() {
        PlayerState.stopYouTubeSyncMonitor()
    }

    fun trySyncCurrentSongToYouTube() {
        PlayerState.trySyncCurrentSongToYouTube()
    }

    fun updateAudioQuality(quality: String) {
        SettingsState.updateAudioQuality(quality)
    }

    fun toggleAudioOffload(enabled: Boolean) {
        SettingsState.toggleAudioOffload(enabled)
    }

    fun togglePersistentQueue(enabled: Boolean) {
        SettingsState.togglePersistentQueue(enabled)
    }

    fun togglePersistentShuffleAcrossQueues(enabled: Boolean) {
        SettingsState.togglePersistentShuffleAcrossQueues(enabled)
    }

    fun toggleRememberShuffleAndRepeat(enabled: Boolean) {
        SettingsState.toggleRememberShuffleAndRepeat(enabled)
    }

    fun toggleSwipeToSong(enabled: Boolean) {
        SettingsState.toggleSwipeToSong(enabled)
    }

    fun toggleSwipeToRemoveSong(enabled: Boolean) {
        SettingsState.toggleSwipeToRemoveSong(enabled)
    }

    fun toggleShowLyrics(enabled: Boolean) {
        SettingsState.toggleShowLyrics(enabled)
    }

    fun toggleSeekExtraSeconds(enabled: Boolean) {
        SettingsState.toggleSeekExtraSeconds(enabled)
    }

    fun togglePauseOnMute(enabled: Boolean) {
        SettingsState.togglePauseOnMute(enabled)
    }

    fun toggleResumeOnBluetoothConnect(enabled: Boolean) {
        SettingsState.toggleResumeOnBluetoothConnect(enabled)
    }

    fun toggleKeepScreenOn(enabled: Boolean) {
        SettingsState.toggleKeepScreenOn(enabled)
    }

    fun toggleDeveloperMode(enabled: Boolean) {
        SettingsState.toggleDeveloperMode(enabled)
    }

    fun toggleCheckForUpdates(enabled: Boolean) {
        SettingsState.toggleCheckForUpdates(enabled)
    }

    fun openUpdatePage() {
        try {
            Desktop.getDesktop().browse(URI("https://github.com/LampDelivery/Metrolist-Desktop/releases/latest"))
        } catch (_: Exception) {
        }
    }

    fun clearListenHistory() {
        PlayerState.clearListenHistory()
    }

    fun updateDefaultOpenTab(tabId: String) {
        SettingsState.updateDefaultOpenTab(tabId)
    }

    fun toggleMiniplayerFocusMode() {
        SettingsState.updateMiniplayerFocusMode(!SettingsState.miniplayerFocusMode)
    }

    fun updateAuth(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
    ) = AuthState.updateAuth(cookie, visitorData, dataSyncId)

    fun loadSession() = AuthState.loadSession()

    fun fetchAccountInfo() = AuthState.fetchAccountInfo()

    fun signOut() = AuthState.signOut()

    fun updateHomeSectionOrder(order: List<Int>) {
        SettingsState.updateHomeSectionOrder(order)
    }

    fun toggleShowMixedForYou(enabled: Boolean) {
        SettingsState.toggleShowMixedForYou(enabled)
    }

    fun toggleShowListenAgain(enabled: Boolean) {
        SettingsState.toggleShowListenAgain(enabled)
    }

    fun toggleShowRecentlyPlayed(enabled: Boolean) {
        SettingsState.toggleShowRecentlyPlayed(enabled)
    }

    fun toggleShowQuickPicks(enabled: Boolean) {
        SettingsState.toggleShowQuickPicks(enabled)
    }

    fun toggleShowCharts(enabled: Boolean) {
        SettingsState.toggleShowCharts(enabled)
    }

    fun toggleShowNewReleases(enabled: Boolean) {
        SettingsState.toggleShowNewReleases(enabled)
    }

    fun toggleShowMadeForYou(enabled: Boolean) {
        SettingsState.toggleShowMadeForYou(enabled)
    }

    fun toggleShowSimilarTo(enabled: Boolean) {
        SettingsState.toggleShowSimilarTo(enabled)
    }

    fun toggleShowTrendingMusic(enabled: Boolean) {
        SettingsState.toggleShowTrendingMusic(enabled)
    }

    fun toggleShowLikedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowLikedPlaylist(enabled)
    }

    fun toggleShowDownloadedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowDownloadedPlaylist(enabled)
    }

    fun toggleShowTopPlaylist(enabled: Boolean) {
        SettingsState.toggleShowTopPlaylist(enabled)
    }

    fun toggleShowUploadedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowUploadedPlaylist(enabled)
    }

    fun toggleShowCachedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowCachedPlaylist(enabled)
    }

    var likedAlbumsCache by AlbumLikeState::likedAlbumsCache

    fun isAlbumLiked(albumId: String): Boolean = AlbumLikeState.isAlbumLiked(albumId)

    fun toggleAlbumLike(album: AlbumItem) = AlbumLikeState.toggleAlbumLike(album)

    fun getLikedAlbums(): List<AlbumItem> = AlbumLikeState.getLikedAlbums()
}
