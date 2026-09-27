@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.metrolist.innertubex.utils.YouTubeUrlParser
import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.discord.DiscordAuthSession
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account
import com.metrolist.shared.generated.resources.account_login_with_token
import com.metrolist.shared.generated.resources.account_logout_confirm
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.action_login
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.action_not_now
import com.metrolist.shared.generated.resources.add_anyway
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.app_font_import_custom
import com.metrolist.shared.generated.resources.app_font_picker_desc
import com.metrolist.shared.generated.resources.app_font_reset
import com.metrolist.shared.generated.resources.app_font_reset_description
import com.metrolist.shared.generated.resources.app_language_system
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_lyrics
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.continue_playback_message
import com.metrolist.shared.generated.resources.continue_playback_title
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.create_playlist
import com.metrolist.shared.generated.resources.device_language
import com.metrolist.shared.generated.resources.devtools_title
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.duplicates
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.export_logs
import com.metrolist.shared.generated.resources.filter_library
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.library
import com.metrolist.shared.generated.resources.liked_songs
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.login_failed_with_error
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.lyrics_written_by
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.mysterious_fourth_tab
import com.metrolist.shared.generated.resources.mysterious_fourth_tab_description
import com.metrolist.shared.generated.resources.new_playlist
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.no
import com.metrolist.shared.generated.resources.offline_mode
import com.metrolist.shared.generated.resources.open_website
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.platform_ios
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.playback_error_no_playable_stream
import com.metrolist.shared.generated.resources.playback_error_unable_to_play_link
import com.metrolist.shared.generated.resources.playlist_name
import com.metrolist.shared.generated.resources.playlist_update_failed
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.repeat_mode_all
import com.metrolist.shared.generated.resources.repeat_mode_off
import com.metrolist.shared.generated.resources.repeat_mode_one
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.save_changes
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.settings_diagnostic_logging_description
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sign_in
import com.metrolist.shared.generated.resources.song_already_in_named_playlist
import com.metrolist.shared.generated.resources.start_radio
import com.metrolist.shared.generated.resources.storage_in_total
import com.metrolist.shared.generated.resources.switch_youtube_channel
import com.metrolist.shared.generated.resources.token_adv_login_description
import com.metrolist.shared.generated.resources.token_login_error_empty_cookie
import com.metrolist.shared.generated.resources.token_login_error_missing_auth_cookie
import com.metrolist.shared.generated.resources.token_login_error_parsed_missing_auth
import com.metrolist.shared.generated.resources.token_login_hide_token
import com.metrolist.shared.generated.resources.token_login_sensitive_warning
import com.metrolist.shared.generated.resources.token_login_sensitive_warning_title
import com.metrolist.shared.generated.resources.token_login_show_token
import com.metrolist.shared.generated.resources.token_login_title
import com.metrolist.shared.generated.resources.token_login_token_label
import com.metrolist.shared.generated.resources.token_login_token_placeholder
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.yes
import com.metrolist.shared.generated.resources.youtube_music
import com.metrolist.shared.generated.resources.youtube_session_expired_message
import com.metrolist.shared.generated.resources.youtube_session_expired_title
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isAvailableOffline
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.playlist.addSongToStoredPlaylist
import com.metrolist.shared.playlist.createStoredLocalPlaylist
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.AiSlopBlocklist
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.defaultOpenTabRoot
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.UploadNotificationState
import com.metrolist.shared.storage.isAvailableCachedAudio
import com.metrolist.shared.storage.isAvailableDownload
import com.metrolist.shared.ui.TokenLoginScreen
import com.metrolist.shared.ui.TokenLoginText
import com.metrolist.shared.ui.components.AccountMenu
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.MiniPlayer
import com.metrolist.shared.ui.components.PinnableAppItem
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.SwipeBackLayout
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.MediaDownloadState
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.albumMediaMenuModel
import com.metrolist.shared.ui.menu.artistMediaMenuModel
import com.metrolist.shared.ui.menu.loadMediaItemSongs
import com.metrolist.shared.ui.menu.playlistMediaMenuModel
import com.metrolist.shared.ui.menu.podcastMediaMenuModel
import com.metrolist.shared.ui.menu.rememberSpeedDialToggle
import com.metrolist.shared.ui.menu.songMediaMenuModel
import com.metrolist.shared.ui.navigation.AdaptiveFormFactor
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem
import com.metrolist.shared.ui.navigation.AdaptiveNavigationScaffold
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.navigation.currentAdaptiveLayout
import com.metrolist.shared.ui.navigation.navigationEnterTransition
import com.metrolist.shared.ui.navigation.navigationExitTransition
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.playbackPositionReachedSeekTarget
import com.metrolist.shared.ui.player.PlayerScreen
import com.metrolist.shared.ui.screens.AboutScreen
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.screens.SearchScreen
import com.metrolist.shared.ui.screens.homeContentText
import com.metrolist.shared.ui.screens.searchScreenText
import com.metrolist.shared.ui.settings.PlaybackEventLogSection
import com.metrolist.shared.ui.settings.SettingsChangeEffect
import com.metrolist.shared.ui.settings.SettingsChoice
import com.metrolist.shared.ui.settings.SettingsHostAction
import com.metrolist.shared.ui.settings.SettingsHostChoice
import com.metrolist.shared.ui.settings.SettingsPageId
import com.metrolist.shared.ui.settings.SettingsPlatform
import com.metrolist.shared.ui.settings.SharedIntegrationsHost
import com.metrolist.shared.ui.settings.SharedIntegrationsScreen
import com.metrolist.shared.ui.settings.SharedSettingsHost
import com.metrolist.shared.ui.settings.SharedSettingsScreen
import com.metrolist.shared.ui.settings.applyIosAppLanguage
import com.metrolist.shared.ui.settings.rememberIosFontActions
import com.metrolist.shared.ui.settings.rememberIosLogExportAction
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.ui.theme.MetrolistTheme
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import com.metrolist.shared.ui.theme.parseThemeSeedColor
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.utils.BlockScreenshots
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.utils.formatFileSize
import com.metrolist.shared.utils.openUrl
import com.metrolist.shared.utils.parseYouTubeUrl
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.LibraryViewModel
import com.metrolist.shared.viewmodels.LyricsViewModel
import com.metrolist.shared.viewmodels.SearchViewModel
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import com.metrolist.shared.viewmodels.toSongItem as storedSongToSongItem

private sealed interface MobileRoute {
    data object Home : MobileRoute

    data object Search : MobileRoute

    data object Library : MobileRoute

    data object EasterEgg : MobileRoute

    data class Settings(
        val initialPage: SettingsPageId? = null,
    ) : MobileRoute

    data object History : MobileRoute

    data object Statistics : MobileRoute

    data object Integrations : MobileRoute

    data class Login(
        val isSwitchingChannel: Boolean,
    ) : MobileRoute

    data object TokenLogin : MobileRoute

    data object About : MobileRoute

    data class Album(
        val id: String,
        val title: String,
    ) : MobileRoute

    data class Artist(
        val id: String,
        val name: String,
    ) : MobileRoute

    data class Playlist(
        val id: String,
        val title: String,
    ) : MobileRoute

    data class Podcast(
        val id: String,
        val title: String = "",
    ) : MobileRoute

    data class Browse(
        val destination: MobileBrowseDestination,
    ) : MobileRoute

    data class SongCollection(
        val type: String,
        val title: String,
        val localPlaylistId: String? = null,
    ) : MobileRoute
}

private val youtubeVideoId = Regex("^[A-Za-z0-9_-]{11}$")

private suspend fun loadPlaylistSongsForDownload(
    item: PlaylistItem,
    database: MusicDatabase,
): List<SongItem> {
    val songs =
        if (item.isLocal) {
            database
                .dao()
                .playlistSongs(item.id)
                .first()
                .map { it.song.storedSongToSongItem() }
        } else {
            loadMediaItemSongs(item)
        }
    return songs.filterNot(SongItem::isLocal)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun MobileApp(
    database: MusicDatabase,
    playbackController: PlaybackController,
    resolveAndPlayVideo: suspend (String) -> Boolean,
    systemCountry: String,
    systemLanguage: String,
    contentLanguageChoices: List<SettingsChoice>,
    contentCountryChoices: List<SettingsChoice>,
    appLanguageChoices: List<SettingsChoice>,
    storageTotalBytes: Long,
    onDownloadSong: (SongItem) -> Unit,
    onRemoveDownloads: (List<String>) -> Unit,
    onDownloadSongs: (List<SongItem>) -> Unit,
    onDownloadPlaylist: (String) -> Unit,
    onRemovePlaylistDownloads: (String, List<String>) -> Unit,
    iosSettingsPageContent: @Composable (SettingsPageId) -> Unit,
    formatHistoryMonth: (Long) -> String,
    oauthCallbackUrls: Flow<String> = emptyFlow(),
    initialSettingsPage: SettingsPageId? = null,
    loginContent: @Composable (
        isSwitchingChannel: Boolean,
        onBack: () -> Unit,
        onComplete: () -> Unit,
        onTokenLogin: () -> Unit,
    ) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboard.current
    val likedSongsName = stringResource(Res.string.liked_songs)
    val authManager = remember { AuthManager().also(AuthManager::restorePersistedSession) }
    remember(systemCountry, systemLanguage) {
        GlobalYouTube.applyContentRegion(
            contentCountry = Settings.shared.contentCountry,
            contentLanguage = Settings.shared.contentLanguage,
            systemCountry = systemCountry,
            systemLanguage = systemLanguage,
        )
    }
    val homeViewModel = remember(database, scope) { HomeViewModel(database, scope, likedSongsName = likedSongsName) }
    val searchViewModel = remember(scope) { SearchViewModel(scope) }
    val libraryViewModel = remember(database, scope) { LibraryViewModel(scope, database) }
    val lyricsRepository = remember { KoinPlatform.getKoin().get<LyricsRepository>() }
    val lyricsViewModel = remember(lyricsRepository, scope) { LyricsViewModel(lyricsRepository, scope) }
    val homeState by homeViewModel.uiState.collectAsState()
    val searchState by searchViewModel.uiState.collectAsState()
    val playerState by playbackController.state.collectAsState()
    val homeListState = rememberLazyListState()
    val visibleTabRoutes =
        buildList {
            if (Settings.shared.showBottomNavHome) add(MobileRoute.Home)
            if (Settings.shared.showBottomNavSearch) add(MobileRoute.Search)
            if (Settings.shared.showBottomNavLibrary) add(MobileRoute.Library)
            if (isEmpty()) add(MobileRoute.EasterEgg)
        }
    val defaultTab =
        when (defaultOpenTabRoot(Settings.shared.defaultOpenTab)) {
            "SEARCH" -> MobileRoute.Search
            "LIBRARY" -> MobileRoute.Library
            else -> MobileRoute.Home
        }.takeIf { it in visibleTabRoutes } ?: visibleTabRoutes.first()
    var selectedTab by remember { mutableStateOf(defaultTab) }
    val routeStack =
        remember {
            mutableStateListOf<MobileRoute>().apply {
                initialSettingsPage?.let { add(MobileRoute.Settings(initialPage = it)) }
            }
        }
    val currentRoute = routeStack.lastOrNull() ?: selectedTab
    var showPlayer by remember { mutableStateOf(false) }
    var failedVideoId by remember { mutableStateOf<String?>(null) }
    var videoLookupJob by remember { mutableStateOf<Job?>(null) }

    fun cancelVideoLookup() {
        videoLookupJob?.cancel()
        videoLookupJob = null
        failedVideoId = null
    }

    fun setPlayerVisible(visible: Boolean) {
        cancelVideoLookup()
        showPlayer = visible
    }

    fun playVideo(videoId: String) {
        cancelVideoLookup()
        videoLookupJob =
            scope.launch {
                if (resolveAndPlayVideo(videoId)) {
                    showPlayer = true
                } else {
                    failedVideoId = videoId
                }
            }
    }
    var showAccountMenu by remember { mutableStateOf(false) }
    var pendingDiscordSession by remember { mutableStateOf<DiscordAuthSession?>(null) }
    var discordLoginInProgress by remember { mutableStateOf(false) }
    var menuItem by remember { mutableStateOf<Pair<YTItem, (() -> Unit)?>?>(null) }
    var addToPlaylistSong by remember { mutableStateOf<SongItem?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var playlistMutationInProgress by remember { mutableStateOf(false) }
    var playlistMutationFailed by remember { mutableStateOf(false) }
    var duplicatePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }

    suspend fun finishPlaylistAdd(
        playlist: PlaylistEntity,
        song: SongItem,
        allowDuplicate: Boolean = false,
    ) {
        val result = addSongToStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id, song, allowDuplicate)
        when {
            result.isSuccess -> addToPlaylistSong = null
            result.exceptionOrNull() is PlaylistSongAlreadyPresentException -> duplicatePlaylist = playlist
            else -> playlistMutationFailed = true
        }
    }

    LaunchedEffect(addToPlaylistSong) {
        playlistMutationFailed = false
        duplicatePlaylist = null
    }
    LaunchedEffect(showCreatePlaylistDialog) {
        if (showCreatePlaylistDialog) playlistMutationFailed = false
    }
    val userPlaylists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists =
        remember(userPlaylists) {
            userPlaylists.filter {
                it.isEditable &&
                    it.id != "LP_LIKED" &&
                    it.id != "LP_DOWNLOADED" &&
                    it.id != "LP_WEEKLY_MOST" &&
                    it.id != "LP_MONTHLY_MOST"
            }
        }
    var appRevision by remember { mutableIntStateOf(0) }
    val systemDark = isSystemInDarkTheme()

    val playbackNetworkState by PlaybackNetworkStateStore.state.collectAsState()
    val cachedAudio by database.dao().cachedAudio().collectAsState(initial = emptyList())
    val cachedSongIds = remember(cachedAudio) { cachedAudio.filter(::isAvailableCachedAudio).mapTo(mutableSetOf()) { it.songId } }
    val downloadedSongIds = remember(cachedAudio) { cachedAudio.filter(::isAvailableDownload).mapTo(mutableSetOf()) { it.songId } }
    val isOffline = !playbackNetworkState.connected
    val isHomeItemEnabled: (YTItem) -> Boolean = { item ->
        (!isOffline || item.isAvailableOffline(cachedSongIds)) &&
            (item is SongItem || item is EpisodeItem || item.mobileBrowseDestination() != null)
    }

    val shouldOfferContinuePlayback =
        Settings.shared.promptContinuePlayback && Settings.shared.pendingContinuePlayback
    var continuePlaybackPromptHandled by rememberSaveable { mutableStateOf(false) }
    var showContinuePlaybackPrompt by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(playerState.currentSong, playerState.isPlaying, shouldOfferContinuePlayback) {
        if (
            shouldOfferContinuePlayback &&
            !continuePlaybackPromptHandled &&
            playerState.currentSong != null &&
            !playerState.isPlaying
        ) {
            continuePlaybackPromptHandled = true
            showContinuePlaybackPrompt = true
        }
    }

    if (Settings.shared.blockScreenshots) {
        BlockScreenshots()
    }

    fun open(route: MobileRoute) {
        cancelVideoLookup()
        routeStack += route
    }

    fun dismissKeyboard() {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    fun back() {
        cancelVideoLookup()
        dismissKeyboard()
        if (routeStack.isNotEmpty()) routeStack.removeAt(routeStack.lastIndex)
    }

    fun selectTab(route: MobileRoute) {
        cancelVideoLookup()
        dismissKeyboard()
        if (selectedTab == route && routeStack.isEmpty()) {
            when (route) {
                MobileRoute.Home -> {
                    scope.launch { homeListState.animateScrollToItem(0) }
                }

                MobileRoute.Search -> {
                    searchViewModel.resetSearch()
                }

                MobileRoute.Library -> {
                    libraryViewModel.refresh()
                }

                else -> {}
            }
        } else {
            routeStack.clear()
            selectedTab = route
        }
    }

    LaunchedEffect(oauthCallbackUrls) {
        oauthCallbackUrls.collect { callback ->
            val session = pendingDiscordSession
            if (session != null && callback.substringBefore('?').substringBefore('#') == session.redirectUri) {
                pendingDiscordSession = null
                try {
                    val parameters = Url(callback).parameters
                    val code = parameters["code"]
                    val receivedState = parameters["state"]
                    when {
                        receivedState != session.state -> {
                            DiscordRpcManager.setError("discord_error_token_exchange_failed")
                        }

                        parameters["error"] != null -> {
                            DiscordRpcManager.setError("discord_error_denied")
                        }

                        code == null -> {
                            DiscordRpcManager.setError("discord_error_token_exchange_failed")
                        }

                        else -> {
                            val result =
                                DiscordRpcManager.auth.exchangeCode(
                                    code = code,
                                    verifier = session.pkceVerifier,
                                    state = receivedState,
                                    expectedState = session.state,
                                )
                            DiscordRpcManager.storeAndConnect(
                                accessToken = result.accessToken,
                                refreshToken = result.refreshToken,
                                expiresInSec = result.expiresInSec,
                            )
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    DiscordRpcManager.setError("discord_error_token_exchange_failed")
                } finally {
                    discordLoginInProgress = false
                }
            } else if (callback.startsWith("metrolist://")) {
                val parsedUri =
                    runCatching {
                        Url(callback.replace("metrolist://", "https://app.metrolist/"))
                    }.getOrNull()
                val path = parsedUri?.encodedPath?.trim('/') ?: callback.removePrefix("metrolist://").substringBefore('?').trim('/')
                when (path) {
                    "home" -> {
                        selectTab(MobileRoute.Home)
                    }

                    "library" -> {
                        selectTab(MobileRoute.Library)
                    }

                    "search" -> {
                        selectTab(MobileRoute.Search)
                        val q = parsedUri?.parameters?.get("q")?.trim()
                        if (!q.isNullOrBlank()) {
                            searchViewModel.onQueryChange(q)
                            searchViewModel.searchQuery(q)
                        }
                    }

                    "player" -> {
                        setPlayerVisible(true)
                    }

                    "history" -> {
                        open(MobileRoute.History)
                    }

                    "statistics" -> {
                        open(MobileRoute.Statistics)
                    }

                    "integrations" -> {
                        open(MobileRoute.Integrations)
                    }

                    "settings" -> {
                        open(MobileRoute.Settings())
                    }

                    "about" -> {
                        open(MobileRoute.About)
                    }

                    "login" -> {
                        open(MobileRoute.Login(isSwitchingChannel = false))
                    }

                    "token-login" -> {
                        open(MobileRoute.TokenLogin)
                    }

                    else -> {
                        when {
                            path.startsWith("playlist/") || path == "playlist" -> {
                                val id = parsedUri?.parameters?.get("id") ?: path.removePrefix("playlist/").substringBefore('/')
                                if (id.isNotBlank()) open(MobileRoute.Playlist(id = id, title = ""))
                            }

                            path.startsWith("album/") || path == "album" -> {
                                val id = parsedUri?.parameters?.get("id") ?: path.removePrefix("album/").substringBefore('/')
                                if (id.isNotBlank()) open(MobileRoute.Album(id = id, title = ""))
                            }

                            path.startsWith("artist/") || path == "artist" -> {
                                val id = parsedUri?.parameters?.get("id") ?: path.removePrefix("artist/").substringBefore('/')
                                if (id.isNotBlank()) open(MobileRoute.Artist(id = id, name = ""))
                            }

                            path.startsWith("podcast/") || path == "podcast" -> {
                                val id = parsedUri?.parameters?.get("id") ?: path.removePrefix("podcast/").substringBefore('/')
                                if (id.isNotBlank()) open(MobileRoute.Podcast(id = id, title = ""))
                            }

                            path.startsWith("auto-playlist/") || path == "auto-playlist" -> {
                                val type = parsedUri?.parameters?.get("type") ?: path.removePrefix("auto-playlist/").substringBefore('/')
                                if (type.isNotBlank()) open(MobileRoute.SongCollection(type = type, title = ""))
                            }

                            path.startsWith("browse/") || path == "browse" -> {
                                val id = parsedUri?.parameters?.get("id") ?: path.removePrefix("browse/").substringBefore('/')
                                if (id.isNotBlank()) open(MobileRoute.Browse(MobileBrowseDestination(id = id, params = null, title = "")))
                            }

                            youtubeVideoId.matches(path) -> {
                                playVideo(path)
                            }
                        }
                    }
                }
            } else {
                when (val parsed = parseYouTubeUrl(callback)) {
                    is YouTubeUrlParser.ParsedUrl.Video -> {
                        playVideo(parsed.id)
                    }

                    is YouTubeUrlParser.ParsedUrl.Playlist -> {
                        if (parsed.id.startsWith("MPSP")) {
                            open(MobileRoute.Podcast(id = parsed.id, title = ""))
                        } else {
                            open(MobileRoute.Playlist(id = parsed.id, title = ""))
                        }
                    }

                    is YouTubeUrlParser.ParsedUrl.Album -> {
                        open(MobileRoute.Album(id = parsed.id, title = ""))
                    }

                    is YouTubeUrlParser.ParsedUrl.Artist -> {
                        open(MobileRoute.Artist(id = parsed.id, name = ""))
                    }

                    null -> {
                        if (callback.contains("music.youtube.com/browse/MPSP") || callback.contains("/podcast/")) {
                            val podcastId = callback.substringAfter("browse/").substringBefore('?').substringBefore('&')
                            if (podcastId.startsWith("MPSP")) {
                                open(MobileRoute.Podcast(id = podcastId, title = ""))
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(discordLoginInProgress) {
        if (!discordLoginInProgress) return@LaunchedEffect
        delay(120_000L.milliseconds)
        if (pendingDiscordSession != null) {
            pendingDiscordSession = null
            discordLoginInProgress = false
            DiscordRpcManager.setError("discord_error_timeout")
        }
    }

    @Suppress("UNUSED_EXPRESSION")
    appRevision
    Settings.shared.systemInDarkTheme = systemDark
    val darkTheme = Settings.shared.getCurrentThemeIsDark()
    val pureBlack = Settings.shared.isPureBlackTheme()

    fun openItem(item: YTItem) {
        when (item) {
            is SongItem -> {
                playbackController.play(item)
            }

            is EpisodeItem -> {
                playbackController.play(item.toSongItem())
            }

            is PodcastItem -> {
                open(MobileRoute.Podcast(id = item.id, title = item.title))
            }

            is PlaylistItem -> {
                if (item.id.startsWith("MPSP")) {
                    open(MobileRoute.Podcast(id = item.id, title = item.title))
                } else if (item.isLocal) {
                    open(MobileRoute.SongCollection(type = "local", title = item.title, localPlaylistId = item.id))
                } else if (item.id.isLikedMusicPlaylistId()) {
                    open(MobileRoute.SongCollection(type = "liked", title = item.title))
                } else {
                    open(MobileRoute.Playlist(id = item.id, title = item.title))
                }
            }

            is AlbumItem -> {
                open(MobileRoute.Album(id = item.id, title = item.title))
            }

            is ArtistItem -> {
                open(MobileRoute.Artist(id = item.id, name = item.title))
            }

            else -> {
                val dest = item.mobileBrowseDestination()
                if (dest != null) {
                    when {
                        dest.id.startsWith("MPREb_") -> {
                            open(MobileRoute.Album(id = dest.id, title = dest.title))
                        }

                        dest.id.startsWith("UC") || dest.id.startsWith("FEmusic_library_privately_owned_artist") -> {
                            open(MobileRoute.Artist(id = dest.id, name = dest.title))
                        }

                        dest.id.startsWith("MPSP") -> {
                            open(MobileRoute.Podcast(id = dest.id, title = dest.title))
                        }

                        dest.id.startsWith("VL") || dest.id.startsWith("PL") -> {
                            open(MobileRoute.Playlist(id = dest.id, title = dest.title))
                        }

                        else -> {
                            open(MobileRoute.Browse(dest))
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        authManager.restoreSession()
        GlobalYouTube.applyContentRegion(
            contentCountry = Settings.shared.contentCountry,
            contentLanguage = Settings.shared.contentLanguage,
            systemCountry = systemCountry,
            systemLanguage = systemLanguage,
        )
        playbackController.setPlaybackSpeed(Settings.shared.playbackSpeed)
        GlobalYouTubeRepository.streamResolver?.prewarm()
        runCatching { UploadNotificationState.refreshOnAppOpen(GlobalYouTubeRepository.instance) }
        homeViewModel.refresh {}
        libraryViewModel.refresh()
    }

    LaunchedEffect(homeState.isLoading, homeState.sections.isEmpty()) {
        if (!homeState.isLoading && homeState.sections.isNotEmpty()) {
            libraryViewModel.refreshAfterHomeLoaded()
        }
    }

    LaunchedEffect(visibleTabRoutes) {
        if (selectedTab !in visibleTabRoutes) {
            cancelVideoLookup()
            selectedTab = visibleTabRoutes.first()
        }
    }

    LaunchedEffect(homeListState, homeState.continuation) {
        snapshotFlow {
            val info = homeListState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= info.totalItemsCount - 3
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) homeViewModel.loadMoreSections()
        }
    }

    val adaptiveLayout =
        currentAdaptiveLayout(AdaptiveFormFactor.TOUCH).let { layout ->
            val navType =
                if (Settings.shared.slimNavBar) {
                    NavigationSuiteType.ShortNavigationBarCompact
                } else {
                    NavigationSuiteType.NavigationBar
                }
            layout.copy(navigationSuiteType = navType)
        }
    val navigationItems: List<AdaptiveNavigationItem<MobileRoute>> =
        listOf(
            AdaptiveNavigationItem<MobileRoute>(
                MobileRoute.Home,
                stringResource(Res.string.home),
                MetrolistIcons.Outlined.Home,
                MetrolistIcons.Filled.Home,
            ),
            AdaptiveNavigationItem<MobileRoute>(
                MobileRoute.Search,
                stringResource(Res.string.search),
                MetrolistIcons.Outlined.Search,
                MetrolistIcons.Filled.Search,
            ),
            AdaptiveNavigationItem<MobileRoute>(
                MobileRoute.Library,
                stringResource(Res.string.library),
                MetrolistIcons.Outlined.LibraryMusic,
                MetrolistIcons.Filled.LibraryMusic,
            ),
            AdaptiveNavigationItem<MobileRoute>(
                MobileRoute.EasterEgg,
                stringResource(Res.string.mysterious_fourth_tab),
                MetrolistIcons.Filled.QuestionMark,
                MetrolistIcons.Filled.QuestionMark,
            ),
        ).filter { it.key in visibleTabRoutes }

    val playbackState by playbackController.state.collectAsState()
    val artworkSeedColor =
        rememberArtworkSeedColor(
            playbackState.currentSong
                ?.thumbnail
                ?.takeIf { Settings.shared.materialYouEnabled && Settings.shared.dynamicTheme },
        )
    MetrolistTheme(
        seedColor = artworkSeedColor ?: parseThemeSeedColor(Settings.shared.selectedThemeColor),
        darkTheme = darkTheme,
        pureBlack = pureBlack,
    ) {
        CompositionLocalProvider(LocalPlaybackController provides playbackController) {
            val isTopLevelRoute =
                routeStack.isEmpty() &&
                    (
                        selectedTab == MobileRoute.Home ||
                            selectedTab == MobileRoute.Library ||
                            selectedTab == MobileRoute.EasterEgg
                    )
            AdaptiveNavigationScaffold(
                layout = adaptiveLayout,
                items = navigationItems,
                selectedKey = selectedTab,
                onSelect = ::selectTab,
                navigationVisible = routeStack.isEmpty(),
                navigationSuiteType = adaptiveLayout.navigationSuiteType,
                navigationItemVerticalArrangement = Arrangement.Center,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Scaffold(
                    modifier = Modifier,
                    containerColor = MaterialTheme.colorScheme.surface,
                    topBar = {
                        if (isTopLevelRoute) {
                            TopAppBar(
                                title = {
                                    Text(
                                        text =
                                            when (selectedTab) {
                                                MobileRoute.Home -> {
                                                    val home = stringResource(Res.string.home)
                                                    if (playbackNetworkState.connected) {
                                                        home
                                                    } else {
                                                        "$home · ${stringResource(Res.string.offline_mode)}"
                                                    }
                                                }

                                                MobileRoute.Library -> {
                                                    stringResource(Res.string.filter_library)
                                                }

                                                MobileRoute.EasterEgg -> {
                                                    stringResource(Res.string.mysterious_fourth_tab)
                                                }

                                                else -> {
                                                    ""
                                                }
                                            },
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                actions = {
                                    val pinnedIds = PinnableAppItem.loadPinnedIds()
                                    PinnableAppItem.entries.forEach { item ->
                                        val isPinned = item.id in pinnedIds
                                        AnimatedVisibility(
                                            visible = isPinned,
                                            enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                                            exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    when (item) {
                                                        PinnableAppItem.HISTORY -> open(MobileRoute.History)
                                                        PinnableAppItem.STATISTICS -> open(MobileRoute.Statistics)
                                                        PinnableAppItem.INTEGRATIONS -> open(MobileRoute.Integrations)
                                                        PinnableAppItem.SETTINGS -> open(MobileRoute.Settings())
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    item.icon,
                                                    contentDescription = stringResource(item.labelRes),
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (Settings.shared.devtoolsUnlocked) {
                                        IconButton(
                                            onClick = { open(MobileRoute.Settings(initialPage = SettingsPageId.DEVTOOLS)) },
                                        ) {
                                            Icon(
                                                MetrolistIcons.Outlined.Settings,
                                                contentDescription = stringResource(Res.string.devtools_title),
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { showAccountMenu = true }) {
                                            if (authManager.isLoggedIn && authManager.accountThumbnail.isNotBlank()) {
                                                AsyncImage(
                                                    url = authManager.accountThumbnail,
                                                    modifier = Modifier.size(32.dp).clip(CircleShape),
                                                    contentDescription = stringResource(Res.string.account),
                                                )
                                            } else {
                                                Icon(
                                                    MetrolistIcons.Outlined.AccountCircle,
                                                    contentDescription = stringResource(Res.string.account),
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                        if (showAccountMenu) {
                                            AccountMenu(
                                                isSignedIn = authManager.isLoggedIn,
                                                accountName = authManager.accountName,
                                                accountSubtitle =
                                                    authManager.accountChannelHandle.ifBlank { authManager.accountEmail },
                                                accountImageUrl = authManager.accountThumbnail,
                                                onDismiss = { showAccountMenu = false },
                                                onSignIn = { open(MobileRoute.Login(isSwitchingChannel = false)) },
                                                onTokenLogin = { open(MobileRoute.TokenLogin) },
                                                onSwitchChannel = { open(MobileRoute.Login(isSwitchingChannel = true)) },
                                                onNavigateToHistory = { open(MobileRoute.History) },
                                                onNavigateToStatistics = { open(MobileRoute.Statistics) },
                                                onNavigateToIntegrations = { open(MobileRoute.Integrations) },
                                                onNavigateToSettings = { open(MobileRoute.Settings()) },
                                                onLogout = { complete ->
                                                    authManager.clearAllCredentials()
                                                    appRevision++
                                                    homeViewModel.refresh {}
                                                    libraryViewModel.refresh()
                                                    complete()
                                                },
                                                showHistory = true,
                                                showStatistics = true,
                                                showIntegrations = true,
                                                modal = true,
                                                menuMaxWidth = Dp.Infinity,
                                            )
                                        }
                                    }
                                },
                                colors =
                                    TopAppBarDefaults.topAppBarColors(
                                        containerColor =
                                            if (pureBlack) {
                                                Color.Black
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            },
                                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                                        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                            )
                        }
                    },
                    bottomBar = {
                        if (Settings.shared.androidMiniPlayerVisible) {
                            playbackState.currentSong?.let { song ->
                                val likedSongs by SongLikeState.likedSongsFlow.collectAsState()
                                val isLiked = likedSongs.any { it.id == song.id }
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (routeStack.isNotEmpty()) {
                                                    Modifier
                                                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                                                        .padding(bottom = 8.dp)
                                                } else {
                                                    Modifier.padding(bottom = 6.dp)
                                                },
                                            ).pointerInput(Unit) {
                                                detectVerticalDragGestures { _, dragAmount ->
                                                    if (dragAmount < -15f) {
                                                        setPlayerVisible(true)
                                                    }
                                                }
                                            },
                                ) {
                                    MiniPlayer(
                                        song = song,
                                        isPlaying = playbackState.isPlaying,
                                        isLoading = playbackState.isLoading,
                                        positionMs = playbackState.positionMs,
                                        durationMs = playbackState.durationMs,
                                        isLiked = isLiked,
                                        onLike = { SongLikeState.toggleLike(song) },
                                        onTogglePlay = playbackController::togglePlayPause,
                                        onSkipNext = playbackController::skipToNext,
                                        onSkipPrevious = playbackController::skipToPrevious,
                                        canSkipNext = playbackController.canSkipNext,
                                        canSkipPrevious = playbackController.canSkipPrevious,
                                        error = playbackState.error?.let { stringResource(Res.string.playback_error_no_playable_stream) },
                                        onExpand = { setPlayerVisible(true) },
                                    )
                                }
                            }
                        }
                    },
                ) { padding ->
                    val previousRoute =
                        when {
                            routeStack.size > 1 -> routeStack[routeStack.size - 2]
                            routeStack.size == 1 -> selectedTab
                            else -> null
                        }

                    NavigationBackHandler(enabled = showPlayer) {
                        setPlayerVisible(false)
                    }

                    NavigationBackHandler(enabled = !showPlayer && routeStack.isNotEmpty()) {
                        back()
                    }

                    @Composable
                    fun RenderRoute(route: MobileRoute) {
                        when (route) {
                            MobileRoute.Home -> {
                                val text = homeContentText()
                                var isRefreshing by remember { mutableStateOf(false) }
                                val showTopRefreshIndicator = isRefreshing || homeState.isLoading
                                var showFloatingActions by remember { mutableStateOf(true) }
                                val fabNestedScrollConnection =
                                    remember {
                                        object : NestedScrollConnection {
                                            override fun onPreScroll(
                                                available: Offset,
                                                source: NestedScrollSource,
                                            ): Offset {
                                                if (source == NestedScrollSource.UserInput) {
                                                    when {
                                                        available.y < -1f -> showFloatingActions = false
                                                        available.y > 1f -> showFloatingActions = true
                                                    }
                                                }
                                                return Offset.Zero
                                            }
                                        }
                                    }

                                if (homeState.isLoading && homeState.hasNoHomeContent()) {
                                    LoadingScreen(Modifier.fillMaxSize().padding(padding), text.loading)
                                } else {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .padding(padding)
                                                .nestedScroll(fabNestedScrollConnection),
                                    ) {
                                        val pullToRefreshState = rememberPullToRefreshState()
                                        PullToRefreshBox(
                                            isRefreshing = showTopRefreshIndicator,
                                            onRefresh = {
                                                isRefreshing = true
                                                homeViewModel.refresh { isRefreshing = false }
                                            },
                                            state = pullToRefreshState,
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            HomeContent(
                                                uiState = homeState,
                                                text = text,
                                                onItemClick = ::openItem,
                                                onItemLongClick = { menuItem = it to null },
                                                onShuffleSongs = { songs ->
                                                    songs.firstOrNull()?.let { playbackController.play(it, songs) }
                                                },
                                                onLibraryClick = { selectTab(MobileRoute.Library) },
                                                onArtistClick = { open(MobileRoute.Artist(it, "")) },
                                                onAlbumClick = { open(MobileRoute.Album(it, "")) },
                                                isItemEnabled = isHomeItemEnabled,
                                                listState = homeListState,
                                                onLoadMoreRetry = homeViewModel::loadMoreSections,
                                                modifier = Modifier.fillMaxSize(),
                                                header = {
                                                    if (!homeState.error.isNullOrBlank()) {
                                                        item(key = "home_error") {
                                                            Column(
                                                                Modifier.fillMaxWidth().padding(24.dp),
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                                            ) {
                                                                Text(text.homeUnavailable)
                                                                Button(onClick = { homeViewModel.refresh {} }) { Text(text.tryAgain) }
                                                            }
                                                        }
                                                    }
                                                    if (homeState.chips.isNotEmpty()) {
                                                        item(key = "home_chips") {
                                                            ChipShelf(
                                                                options = homeState.chips,
                                                                selectedOption = homeState.selectedChip,
                                                                onSelectionChange = homeViewModel::toggleChip,
                                                                label = { it.title },
                                                            )
                                                        }
                                                    }
                                                },
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = showFloatingActions,
                                            enter = fadeIn() + slideInVertically { it / 2 },
                                            exit = fadeOut() + slideOutVertically { it / 2 },
                                            modifier =
                                                Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(end = 16.dp, bottom = 16.dp),
                                        ) {
                                            FloatingActionButton(
                                                onClick = {
                                                    val songs = homeState.loadedHomeSongs().filter(isHomeItemEnabled).shuffled()
                                                    if (songs.isNotEmpty()) {
                                                        playbackController.play(songs.first(), songs)
                                                    }
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                            ) {
                                                Icon(
                                                    MetrolistIcons.Outlined.Shuffle,
                                                    contentDescription = stringResource(Res.string.shuffle),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            MobileRoute.Search -> {
                                SearchScreen(
                                    uiState = searchState,
                                    text = searchScreenText(),
                                    onQueryChange = { query ->
                                        cancelVideoLookup()
                                        searchViewModel.onQueryChange(query)
                                    },
                                    onSearch = { query ->
                                        cancelVideoLookup()
                                        when (val parsed = parseYouTubeUrl(query)) {
                                            is YouTubeUrlParser.ParsedUrl.Video -> {
                                                playVideo(parsed.id)
                                            }

                                            is YouTubeUrlParser.ParsedUrl.Playlist -> {
                                                if (parsed.id.startsWith("MPSP")) {
                                                    open(MobileRoute.Podcast(id = parsed.id, title = ""))
                                                } else {
                                                    open(MobileRoute.Playlist(id = parsed.id, title = ""))
                                                }
                                            }

                                            is YouTubeUrlParser.ParsedUrl.Album -> {
                                                open(MobileRoute.Album(id = parsed.id, title = ""))
                                            }

                                            is YouTubeUrlParser.ParsedUrl.Artist -> {
                                                open(MobileRoute.Artist(id = parsed.id, name = ""))
                                            }

                                            null -> {
                                                searchViewModel.searchQuery(query)
                                            }
                                        }
                                    },
                                    onBack = {
                                        cancelVideoLookup()
                                        searchViewModel.resetSearch()
                                    },
                                    onItemClick = { item ->
                                        if (item is SongItem) searchViewModel.addPlayedSearchSong(item)
                                        openItem(item)
                                    },
                                    onItemLongClick = { menuItem = it to null },
                                    onHistoryItemClick = { query ->
                                        cancelVideoLookup()
                                        searchViewModel.searchFromHistory(query)
                                    },
                                    onHistoryItemInsert = { query ->
                                        cancelVideoLookup()
                                        searchViewModel.onQueryChange(query)
                                    },
                                    onClearHistory = searchViewModel::clearSearchHistory,
                                    onFilterSelected = { filter ->
                                        cancelVideoLookup()
                                        if (filter == null) {
                                            searchViewModel.clearFilter()
                                        } else {
                                            searchViewModel.searchFiltered(filter)
                                        }
                                    },
                                    onLoadMore = searchViewModel::loadMoreFilteredResults,
                                    onRemoveHistoryItem = searchViewModel::removeSearchHistoryItem,
                                    onRemoveRecentItem = searchViewModel::removeRecentPlayedSearchSong,
                                    onClearRecentItems = searchViewModel::clearRecentPlayedSearchSongs,
                                    currentSongId = playerState.currentSong?.id,
                                    isPlaying = playerState.isPlaying,
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            MobileRoute.Library -> {
                                MobileLibrary(
                                    viewModel = libraryViewModel,
                                    onItemClick = ::openItem,
                                    onItemLongClick = { menuItem = it to null },
                                    onAutoPlaylistClick = { type, title -> open(MobileRoute.SongCollection(type, title)) },
                                    onCreatePlaylist = { showCreatePlaylistDialog = true },
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            MobileRoute.EasterEgg -> {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(Res.string.mysterious_fourth_tab_description),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(32.dp),
                                    )
                                }
                            }

                            MobileRoute.History -> {
                                MobileHistoryScreen(
                                    database = database,
                                    playbackController = playbackController,
                                    onBack = ::back,
                                    formatMonth = formatHistoryMonth,
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            MobileRoute.Statistics -> {
                                MobileStatisticsScreen(
                                    database = database,
                                    playbackController = playbackController,
                                    onBack = ::back,
                                    onBrowse = { open(MobileRoute.Browse(it)) },
                                    onAlbumClick = { id, title -> open(MobileRoute.Album(id, title)) },
                                    onArtistClick = { id, name -> open(MobileRoute.Artist(id, name)) },
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            MobileRoute.Integrations -> {
                                SharedIntegrationsScreen(
                                    host =
                                        SharedIntegrationsHost(
                                            platform = SettingsPlatform.IOS,
                                            onClose = ::back,
                                            bottomContentPadding = padding.calculateBottomPadding(),
                                            discordLoginInProgress = discordLoginInProgress,
                                            onStartDiscordLogin = { session ->
                                                pendingDiscordSession = session
                                                discordLoginInProgress = true
                                                openUrl(session.authorizeUrl)
                                            },
                                            onOpenUrl = ::openUrl,
                                        ),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            is MobileRoute.Settings -> {
                                val systemDefaultLabel = stringResource(Res.string.app_language_system)
                                val deviceLanguageLabel = stringResource(Res.string.device_language)
                                val languageChoices =
                                    remember(contentLanguageChoices, systemDefaultLabel) {
                                        listOf(SettingsChoice(GlobalYouTube.SYSTEM, systemDefaultLabel)) + contentLanguageChoices
                                    }
                                val countryChoices =
                                    remember(contentCountryChoices, systemDefaultLabel) {
                                        listOf(SettingsChoice(GlobalYouTube.SYSTEM, systemDefaultLabel)) + contentCountryChoices
                                    }
                                val lyricsLanguageChoices =
                                    remember(languageChoices, deviceLanguageLabel) {
                                        listOf(SettingsChoice("device", deviceLanguageLabel)) + languageChoices.drop(1)
                                    }
                                // The shared screen owns the top inset; pass player clearance as list padding.
                                SharedSettingsScreen(
                                    SharedSettingsHost(
                                        platform = SettingsPlatform.IOS,
                                        initialPage = route.initialPage,
                                        onClose = ::back,
                                        onOpenArtist = { open(MobileRoute.Artist(it, "")) },
                                        bottomContentPadding = padding.calculateBottomPadding(),
                                        showIconContainers = false,
                                        currentSeedColor =
                                            (artworkSeedColor ?: parseThemeSeedColor(Settings.shared.selectedThemeColor)).value.toLong(),
                                        onSeedColorSelected = { appRevision++ },
                                        onClearSearchHistory = searchViewModel::clearSearchHistory,
                                        blockAiSlopSourceAction =
                                            SettingsHostAction(
                                                id = "aiSlopSource",
                                                title = stringResource(Res.string.open_website),
                                                onClick = { openUrl(AiSlopBlocklist.CONTRIBUTION_URL) },
                                            ),
                                        availablePages =
                                            buildSet {
                                                addAll(
                                                    listOf(
                                                        SettingsPageId.APPEARANCE,
                                                        SettingsPageId.FONTS,
                                                        SettingsPageId.PLAYER,
                                                        SettingsPageId.CONTENT,
                                                        SettingsPageId.LYRICS,
                                                        SettingsPageId.PRIVACY,
                                                        SettingsPageId.PLAYER_STYLE,
                                                        SettingsPageId.PLAYER_ARTWORK,
                                                        SettingsPageId.MINI_PLAYER_STYLE,
                                                        SettingsPageId.LYRICS_SOURCES,
                                                        SettingsPageId.LYRICS_AI_TRANSLATION,
                                                        SettingsPageId.LYRICS_ROMANIZATION,
                                                        SettingsPageId.HIDDEN_LIBRARY_ITEMS,
                                                        SettingsPageId.BLOCKED_SONGS,
                                                        SettingsPageId.BLOCKED_ARTISTS,
                                                        SettingsPageId.STORAGE,
                                                        SettingsPageId.BACKUP_RESTORE,
                                                        SettingsPageId.ABOUT,
                                                        SettingsPageId.DISCORD,
                                                        SettingsPageId.LAST_FM,
                                                        SettingsPageId.LISTEN_BRAINZ,
                                                    ),
                                                )
                                                if (Settings.shared.devtoolsUnlocked) {
                                                    add(SettingsPageId.DEVTOOLS)
                                                }
                                            },
                                        inlinePages = setOf(SettingsPageId.DEVTOOLS, SettingsPageId.STORAGE, SettingsPageId.BACKUP_RESTORE),
                                        storageSummary =
                                            stringResource(Res.string.storage_in_total, formatFileSize(storageTotalBytes)),
                                        fontPrimaryActions =
                                            rememberIosFontActions(
                                                chooseTitle = stringResource(Res.string.app_font_import_custom),
                                                chooseDescription = stringResource(Res.string.app_font_picker_desc),
                                                resetTitle = stringResource(Res.string.app_font_reset),
                                                resetDescription = stringResource(Res.string.app_font_reset_description),
                                                onImportResult = { appRevision++ },
                                            ),
                                        privacyDiagnosticActions =
                                            listOf(
                                                rememberIosLogExportAction(
                                                    title = stringResource(Res.string.export_logs),
                                                    description = stringResource(Res.string.settings_diagnostic_logging_description),
                                                ),
                                            ),
                                        pageContent = { page ->
                                            when (page) {
                                                SettingsPageId.DEVTOOLS -> {
                                                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                                        PlaybackEventLogSection(
                                                            formatTimestamp = { Instant.fromEpochMilliseconds(it).toString() },
                                                            onCopy = { scope.launch { clipboard.setText(PlaybackEventLog.exportText()) } },
                                                            onClear = PlaybackEventLog::clear,
                                                            modifier = Modifier.padding(bottom = 24.dp),
                                                        )
                                                    }
                                                }

                                                SettingsPageId.STORAGE, SettingsPageId.BACKUP_RESTORE -> {
                                                    iosSettingsPageContent(page)
                                                }

                                                else -> {
                                                    Unit
                                                }
                                            }
                                        },
                                        onOpenPage = { page -> if (page == SettingsPageId.ABOUT) open(MobileRoute.About) },
                                        hostChoices =
                                            mapOf(
                                                SettingsHostChoice.CONTENT_LANGUAGE to languageChoices,
                                                SettingsHostChoice.CONTENT_COUNTRY to countryChoices,
                                                SettingsHostChoice.APP_LANGUAGE to
                                                    listOf(
                                                        SettingsChoice(
                                                            GlobalYouTube.SYSTEM,
                                                            stringResource(Res.string.app_language_system),
                                                        ),
                                                    ) +
                                                    appLanguageChoices,
                                                SettingsHostChoice.LYRICS_TARGET_LANGUAGE to lyricsLanguageChoices,
                                            ),
                                        onHostChoiceSelected = { choice, selected ->
                                            when (choice) {
                                                SettingsHostChoice.CONTENT_LANGUAGE -> {
                                                    Settings.shared.contentLanguage = selected
                                                }

                                                SettingsHostChoice.CONTENT_COUNTRY -> {
                                                    Settings.shared.contentCountry = selected
                                                }

                                                SettingsHostChoice.LYRICS_TARGET_LANGUAGE -> {
                                                    Settings.shared.lyricsAiTargetLanguage = selected
                                                }

                                                SettingsHostChoice.APP_LANGUAGE -> {
                                                    applyIosAppLanguage(selected)
                                                    appRevision++
                                                }

                                                else -> {}
                                            }
                                            if (
                                                choice == SettingsHostChoice.CONTENT_LANGUAGE ||
                                                choice == SettingsHostChoice.CONTENT_COUNTRY
                                            ) {
                                                GlobalYouTube.applyContentRegion(
                                                    Settings.shared.contentCountry,
                                                    Settings.shared.contentLanguage,
                                                    systemCountry,
                                                    systemLanguage,
                                                )
                                                homeViewModel.refresh {}
                                                libraryViewModel.refresh()
                                            }
                                        },
                                        onSettingChanged = { effect, value ->
                                            if (effect == SettingsChangeEffect.SENTRY) Settings.shared.sentryEnabled = value ?: false
                                            appRevision++
                                            if (effect == SettingsChangeEffect.CONTENT) {
                                                GlobalYouTube.applyContentRegion(
                                                    Settings.shared.contentCountry,
                                                    Settings.shared.contentLanguage,
                                                    systemCountry,
                                                    systemLanguage,
                                                )
                                                homeViewModel.refresh {}
                                                libraryViewModel.refresh()
                                            }
                                        },
                                        onFloatSettingChanged = { effect, value ->
                                            appRevision++
                                            if (effect == SettingsChangeEffect.PLAYBACK_SPEED) playbackController.setPlaybackSpeed(value)
                                        },
                                    ),
                                    Modifier
                                        .fillMaxSize()
                                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                                )
                            }

                            is MobileRoute.Login -> {
                                loginContent(
                                    route.isSwitchingChannel,
                                    ::back,
                                    {
                                        back()
                                        appRevision++
                                        homeViewModel.refresh {}
                                        libraryViewModel.refresh()
                                    },
                                    {
                                        back()
                                        open(MobileRoute.TokenLogin)
                                    },
                                )
                            }

                            MobileRoute.TokenLogin -> {
                                TokenLoginScreen(
                                    text = mobileTokenLoginText(),
                                    onNavigateBack = {
                                        back()
                                        homeViewModel.refresh {}
                                        libraryViewModel.refresh()
                                    },
                                    bottomContentPadding = padding.calculateBottomPadding(),
                                )
                            }

                            MobileRoute.About -> {
                                AboutScreen(
                                    platformLabel = stringResource(Res.string.platform_ios),
                                    logo = painterResource(Res.drawable.logo),
                                    appName = stringResource(Res.string.app_name),
                                    onNavigateBack = ::back,
                                    bottomInset = padding.calculateBottomPadding(),
                                    onDevtoolsUnlocked = {
                                        Settings.shared.devtoolsUnlocked = true
                                        appRevision++
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            is MobileRoute.Browse -> {
                                MobileBrowseScreen(
                                    destination = route.destination,
                                    onBack = ::back,
                                    onItemClick = { item, queue ->
                                        when (item) {
                                            is SongItem -> playbackController.play(item, queue)
                                            is EpisodeItem -> playbackController.play(item.toSongItem(), queue)
                                            else -> openItem(item)
                                        }
                                    },
                                    onOpenDestination = { open(MobileRoute.Browse(it)) },
                                    onSongMenu = { menuItem = it to null },
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            is MobileRoute.SongCollection -> {
                                MobileSongCollectionScreen(
                                    type = route.type,
                                    title = route.title,
                                    localPlaylistId = route.localPlaylistId,
                                    database = database,
                                    playbackController = playbackController,
                                    onBack = ::back,
                                    onSongMenu = { song, remove -> menuItem = song to remove },
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            is MobileRoute.Album -> {
                                MobileAlbumScreen(
                                    albumId = route.id,
                                    fallbackTitle = route.title,
                                    playbackController = playbackController,
                                    onBack = ::back,
                                    onArtistClick = { open(MobileRoute.Artist(it, "")) },
                                    onAlbumClick = { open(MobileRoute.Album(it, "")) },
                                    onSongMenu = { menuItem = it to null },
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }

                            is MobileRoute.Artist -> {
                                MobileArtistScreen(
                                    artistId = route.id,
                                    fallbackTitle = route.name,
                                    playbackController = playbackController,
                                    onBack = ::back,
                                    onItemClick = ::openItem,
                                    onSongMenu = { menuItem = it to null },
                                    onBrowse = { open(MobileRoute.Browse(it)) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            is MobileRoute.Playlist -> {
                                if (route.id.startsWith("MPSP")) {
                                    MobilePodcastScreen(
                                        podcastId = route.id,
                                        fallbackTitle = route.title,
                                        database = database,
                                        playbackController = playbackController,
                                        onBack = ::back,
                                        onShare = { scope.launch { clipboard.setText(it) } },
                                        onSongMenu = { menuItem = it to null },
                                        modifier = Modifier.fillMaxSize().padding(padding),
                                    )
                                } else if (route.id.isLikedMusicPlaylistId()) {
                                    MobileSongCollectionScreen(
                                        type = "liked",
                                        title = route.title.ifBlank { likedSongsName },
                                        localPlaylistId = null,
                                        database = database,
                                        playbackController = playbackController,
                                        onBack = ::back,
                                        onSongMenu = { song, remove -> menuItem = song to remove },
                                        modifier = Modifier.fillMaxSize().padding(padding),
                                    )
                                } else {
                                    MobilePlaylistScreen(
                                        playlistId = route.id,
                                        fallbackTitle = route.title,
                                        playbackController = playbackController,
                                        onBack = ::back,
                                        onArtistClick = { open(MobileRoute.Artist(it, "")) },
                                        onSongMenu = { menuItem = it to null },
                                        modifier = Modifier.fillMaxSize().padding(padding),
                                    )
                                }
                            }

                            is MobileRoute.Podcast -> {
                                MobilePodcastScreen(
                                    podcastId = route.id,
                                    fallbackTitle = route.title,
                                    database = database,
                                    playbackController = playbackController,
                                    onBack = ::back,
                                    onShare = { scope.launch { clipboard.setText(it) } },
                                    onSongMenu = { menuItem = it to null },
                                    modifier = Modifier.fillMaxSize().padding(padding),
                                )
                            }
                        }
                    }

                    SwipeBackLayout(
                        enabled = routeStack.isNotEmpty(),
                        onBack = ::back,
                        previousContent =
                            previousRoute?.let { prev ->
                                {
                                    RenderRoute(prev)
                                }
                            },
                    ) {
                        AnimatedContent(
                            targetState = currentRoute,
                            transitionSpec = {
                                navigationEnterTransition() togetherWith navigationExitTransition()
                            },
                            label = "mobileNavigation",
                        ) { route ->
                            RenderRoute(route)
                        }
                    }
                }
            }

            menuItem?.let { (item, removeFromPlaylist) ->
                when (item) {
                    is SongItem, is EpisodeItem -> {
                        val song = item as? SongItem ?: (item as EpisodeItem).toSongItem()
                        val likedSongs by SongLikeState.likedSongsFlow.collectAsState()
                        val pin = rememberSpeedDialToggle(song, database)
                        ModalBottomSheet(
                            onDismissRequest = { menuItem = null },
                            shape = ComponentShapes.BottomSheetShape,
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 16.dp),
                            ) {
                                MediaMenuSheetContent(
                                    songMediaMenuModel(
                                        song = song,
                                        onDismiss = { menuItem = null },
                                        isLiked = likedSongs.any { it.id == song.id },
                                        isDisliked = SongLikeState.isDisliked(song.id),
                                        isPinned = pin.isPinned,
                                        downloadState =
                                            if (song.id in
                                                downloadedSongIds
                                            ) {
                                                MediaDownloadState.DOWNLOADED
                                            } else {
                                                MediaDownloadState.NOT_DOWNLOADED
                                            },
                                        onDownload =
                                            if (song.isLocal) {
                                                null
                                            } else {
                                                {
                                                    if (song.id in
                                                        downloadedSongIds
                                                    ) {
                                                        onRemoveDownloads(listOf(song.id))
                                                    } else {
                                                        onDownloadSong(song)
                                                    }
                                                }
                                            },
                                        onPlay = { playbackController.play(song) },
                                        onLike = { SongLikeState.toggleLike(song) },
                                        onDislike = { SongLikeState.toggleDislike(song) },
                                        onStartRadio = { playbackController.startRadio(song) },
                                        onShare = {
                                            scope.launch {
                                                clipboard.setText("https://music.youtube.com/watch?v=${song.id}")
                                            }
                                        },
                                        onPlayNext = { playbackController.playNext(listOf(song)) },
                                        onAddToQueue = { playbackController.addToQueue(listOf(song)) },
                                        onTogglePin = pin.toggle,
                                        onAddToPlaylist = {
                                            addToPlaylistSong = song
                                            menuItem = null
                                        },
                                        onGoToArtist = { artistId ->
                                            menuItem = null
                                            open(MobileRoute.Artist(artistId, ""))
                                        },
                                        onGoToAlbum =
                                            song.album?.id?.let { albumId ->
                                                {
                                                    menuItem = null
                                                    open(MobileRoute.Album(albumId, song.album.name))
                                                }
                                            },
                                        onRemove =
                                            removeFromPlaylist?.let { remove ->
                                                {
                                                    menuItem = null
                                                    remove()
                                                }
                                            },
                                    ),
                                )
                            }
                        }
                    }

                    is PlaylistItem -> {
                        val pin = rememberSpeedDialToggle(item, database)
                        var playlistSongs by remember(item, database) { mutableStateOf<List<SongItem>?>(null) }
                        LaunchedEffect(item, database) {
                            playlistSongs =
                                try {
                                    loadPlaylistSongsForDownload(item, database)
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    null
                                }
                        }
                        val playlistId = item.id.removePrefix("VL")
                        val availableSongs = playlistSongs.orEmpty()
                        val playlistIsDownloaded =
                            availableSongs.isNotEmpty() && availableSongs.all { it.id in downloadedSongIds }
                        val playlistDownloadState =
                            if (playlistIsDownloaded) MediaDownloadState.DOWNLOADED else MediaDownloadState.NOT_DOWNLOADED
                        val downloadPlaylistAction: (() -> Unit)? =
                            playlistSongs?.takeIf { it.isNotEmpty() }?.let { songs ->
                                {
                                    menuItem = null
                                    scope.launch {
                                        if (playlistIsDownloaded) {
                                            onRemovePlaylistDownloads(item.id, songs.map(SongItem::id))
                                        } else if (!item.isLocal && (playlistId.startsWith("PL") || playlistId == "LM")) {
                                            onDownloadPlaylist(item.id)
                                        } else {
                                            onDownloadSongs(songs)
                                        }
                                    }
                                }
                            }
                        ModalBottomSheet(
                            onDismissRequest = { menuItem = null },
                            shape = ComponentShapes.BottomSheetShape,
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 16.dp),
                            ) {
                                MediaMenuSheetContent(
                                    playlistMediaMenuModel(
                                        playlist = item,
                                        onDismiss = { menuItem = null },
                                        isPinned = pin.isPinned,
                                        downloadState = playlistDownloadState,
                                        onDownload = downloadPlaylistAction,
                                        onPlay = {
                                            menuItem = null
                                            openItem(item)
                                        },
                                        onShuffle = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) {
                                                    val shuffled = songs.shuffled()
                                                    playbackController.play(shuffled.first(), shuffled)
                                                }
                                            }
                                        },
                                        onPlayNext = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.playNext(songs)
                                            }
                                        },
                                        onAddToQueue = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                            }
                                        },
                                        onTogglePin = pin.toggle,
                                        onShare = {
                                            menuItem = null
                                            scope.launch {
                                                clipboard.setText("https://music.youtube.com/playlist?list=${item.id}")
                                            }
                                        },
                                    ),
                                )
                            }
                        }
                    }

                    is AlbumItem -> {
                        val pin = rememberSpeedDialToggle(item, database)
                        ModalBottomSheet(
                            onDismissRequest = { menuItem = null },
                            shape = ComponentShapes.BottomSheetShape,
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 16.dp),
                            ) {
                                MediaMenuSheetContent(
                                    albumMediaMenuModel(
                                        album = item,
                                        onDismiss = { menuItem = null },
                                        isPinned = pin.isPinned,
                                        onPlay = {
                                            menuItem = null
                                            openItem(item)
                                        },
                                        onShuffle = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) {
                                                    val shuffled = songs.shuffled()
                                                    playbackController.play(shuffled.first(), shuffled)
                                                }
                                            }
                                        },
                                        onPlayNext = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.playNext(songs)
                                            }
                                        },
                                        onAddToQueue = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                            }
                                        },
                                        onTogglePin = pin.toggle,
                                        onShare = {
                                            menuItem = null
                                            scope.launch {
                                                clipboard.setText("https://music.youtube.com/browse/${item.id}")
                                            }
                                        },
                                        onGoToArtist = { artistId ->
                                            menuItem = null
                                            open(MobileRoute.Artist(artistId, ""))
                                        },
                                    ),
                                )
                            }
                        }
                    }

                    is ArtistItem -> {
                        val pin = rememberSpeedDialToggle(item, database)
                        ModalBottomSheet(
                            onDismissRequest = { menuItem = null },
                            shape = ComponentShapes.BottomSheetShape,
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 16.dp),
                            ) {
                                MediaMenuSheetContent(
                                    artistMediaMenuModel(
                                        artist = item,
                                        onDismiss = { menuItem = null },
                                        isPinned = pin.isPinned,
                                        onPlay = {
                                            menuItem = null
                                            openItem(item)
                                        },
                                        onShuffle = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) {
                                                    val shuffled = songs.shuffled()
                                                    playbackController.play(shuffled.first(), shuffled)
                                                }
                                            }
                                        },
                                        onPlayNext = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.playNext(songs)
                                            }
                                        },
                                        onAddToQueue = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                            }
                                        },
                                        onTogglePin = pin.toggle,
                                        onShare = {
                                            menuItem = null
                                            scope.launch {
                                                clipboard.setText("https://music.youtube.com/channel/${item.id}")
                                            }
                                        },
                                    ),
                                )
                            }
                        }
                    }

                    is PodcastItem -> {
                        val pin = rememberSpeedDialToggle(item, database)
                        ModalBottomSheet(
                            onDismissRequest = { menuItem = null },
                            shape = ComponentShapes.BottomSheetShape,
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 16.dp),
                            ) {
                                MediaMenuSheetContent(
                                    podcastMediaMenuModel(
                                        podcast = item,
                                        onDismiss = { menuItem = null },
                                        isPinned = pin.isPinned,
                                        onPlay = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) {
                                                    playbackController.play(songs.first(), songs)
                                                }
                                            }
                                        },
                                        onShuffle = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) {
                                                    val shuffled = songs.shuffled()
                                                    playbackController.play(shuffled.first(), shuffled)
                                                }
                                            }
                                        },
                                        onPlayNext = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.playNext(songs)
                                            }
                                        },
                                        onAddToQueue = {
                                            menuItem = null
                                            scope.launch {
                                                val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                                                if (songs.isNotEmpty()) playbackController.addToQueue(songs)
                                            }
                                        },
                                        onTogglePin = pin.toggle,
                                        onShare = {
                                            menuItem = null
                                            scope.launch {
                                                clipboard.setText("https://music.youtube.com/browse/${item.id}")
                                            }
                                        },
                                    ),
                                )
                            }
                        }
                    }

                    else -> {
                        AlertDialog(
                            onDismissRequest = { menuItem = null },
                            title = { Text(item.title) },
                            confirmButton = {
                                TextButton(onClick = {
                                    menuItem = null
                                    openItem(item)
                                }) { Text(stringResource(Res.string.play)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { menuItem = null }) { Text(stringResource(Res.string.dismiss)) }
                            },
                        )
                    }
                }
            }

            addToPlaylistSong?.let { targetSong ->
                ModalBottomSheet(
                    onDismissRequest = { if (!playlistMutationInProgress) addToPlaylistSong = null },
                    sheetState =
                        rememberModalBottomSheetState(
                            confirmValueChange = { !playlistMutationInProgress || it != SheetValue.Hidden },
                        ),
                    shape = ComponentShapes.BottomSheetShape,
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(Res.string.add_to_playlist),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(
                                onClick = { addToPlaylistSong = null },
                                enabled = !playlistMutationInProgress,
                            ) {
                                Text(stringResource(Res.string.cancel))
                            }
                        }
                        if (playlistMutationInProgress) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (playlistMutationFailed) {
                            Text(
                                stringResource(Res.string.playlist_update_failed),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        }

                        ListItem(
                            headlineContent = { Text(stringResource(Res.string.create_playlist)) },
                            leadingContent = {
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                    contentDescription = null,
                                )
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !playlistMutationInProgress) {
                                        showCreatePlaylistDialog = true
                                    },
                        )

                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                        ) {
                            itemsIndexed(editablePlaylists) { _, playlist ->
                                ListItem(
                                    headlineContent = { Text(playlist.name) },
                                    leadingContent = {
                                        Icon(
                                            MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                            contentDescription = null,
                                        )
                                    },
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !playlistMutationInProgress) {
                                                playlistMutationInProgress = true
                                                playlistMutationFailed = false
                                                scope.launch {
                                                    try {
                                                        finishPlaylistAdd(playlist, targetSong)
                                                    } finally {
                                                        playlistMutationInProgress = false
                                                    }
                                                }
                                            },
                                )
                            }
                        }
                    }
                }
            }

            duplicatePlaylist?.let { playlist ->
                addToPlaylistSong?.let { song ->
                    AlertDialog(
                        onDismissRequest = { duplicatePlaylist = null },
                        title = { Text(stringResource(Res.string.duplicates)) },
                        text = { Text(stringResource(Res.string.song_already_in_named_playlist, song.title, playlist.name)) },
                        confirmButton = {
                            TextButton(
                                enabled = !playlistMutationInProgress,
                                onClick = {
                                    duplicatePlaylist = null
                                    playlistMutationInProgress = true
                                    playlistMutationFailed = false
                                    scope.launch {
                                        try {
                                            finishPlaylistAdd(playlist, song, allowDuplicate = true)
                                        } finally {
                                            playlistMutationInProgress = false
                                        }
                                    }
                                },
                            ) { Text(stringResource(Res.string.add_anyway)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { duplicatePlaylist = null }) { Text(stringResource(Res.string.cancel)) }
                        },
                    )
                }
            }

            failedVideoId?.let { videoId ->
                AlertDialog(
                    onDismissRequest = { failedVideoId = null },
                    title = { Text(stringResource(Res.string.error)) },
                    text = { Text(stringResource(Res.string.playback_error_unable_to_play_link)) },
                    confirmButton = {
                        TextButton(onClick = { playVideo(videoId) }) { Text(stringResource(Res.string.retry)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { failedVideoId = null }) { Text(stringResource(Res.string.cancel)) }
                    },
                )
            }

            if (showCreatePlaylistDialog) {
                AlertDialog(
                    onDismissRequest = {
                        if (!playlistMutationInProgress) {
                            showCreatePlaylistDialog = false
                            newPlaylistName = ""
                        }
                    },
                    title = { Text(stringResource(Res.string.create_playlist)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newPlaylistName,
                                onValueChange = { newPlaylistName = it },
                                label = { Text(stringResource(Res.string.playlist_name)) },
                                singleLine = true,
                                enabled = !playlistMutationInProgress,
                            )
                            if (playlistMutationInProgress) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (playlistMutationFailed) {
                                Text(stringResource(Res.string.playlist_update_failed), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = newPlaylistName.isNotBlank() && !playlistMutationInProgress,
                            onClick = {
                                val name = newPlaylistName.trim()
                                val targetSong = addToPlaylistSong
                                playlistMutationInProgress = true
                                playlistMutationFailed = false
                                scope.launch {
                                    try {
                                        val playlist = createStoredLocalPlaylist(database, name).getOrNull()
                                        if (playlist == null) {
                                            playlistMutationFailed = true
                                            return@launch
                                        }
                                        showCreatePlaylistDialog = false
                                        newPlaylistName = ""
                                        if (targetSong != null) {
                                            finishPlaylistAdd(playlist, targetSong)
                                        }
                                    } finally {
                                        playlistMutationInProgress = false
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.save))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showCreatePlaylistDialog = false
                                newPlaylistName = ""
                            },
                            enabled = !playlistMutationInProgress,
                        ) {
                            Text(stringResource(Res.string.cancel))
                        }
                    },
                )
            }

            if (YouTubeSessionState.showExpiredSessionNotice) {
                AlertDialog(
                    onDismissRequest = YouTubeSessionState::dismissExpiredSessionNotice,
                    title = { Text(stringResource(Res.string.youtube_session_expired_title)) },
                    text = { Text(stringResource(Res.string.youtube_session_expired_message)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                YouTubeSessionState.dismissExpiredSessionNotice()
                                open(MobileRoute.Login(isSwitchingChannel = false))
                            },
                        ) {
                            Text(stringResource(Res.string.action_login))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = YouTubeSessionState::dismissExpiredSessionNotice) {
                            Text(stringResource(Res.string.action_not_now))
                        }
                    },
                )
            }

            if (showContinuePlaybackPrompt) {
                AlertDialog(
                    onDismissRequest = {
                        Settings.shared.pendingContinuePlayback = false
                        showContinuePlaybackPrompt = false
                    },
                    title = { Text(stringResource(Res.string.continue_playback_title)) },
                    text = {
                        Text(
                            stringResource(
                                Res.string.continue_playback_message,
                                playerState.currentSong?.title.orEmpty(),
                            ),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                Settings.shared.pendingContinuePlayback = false
                                showContinuePlaybackPrompt = false
                                if (!playerState.isPlaying) {
                                    playbackController.togglePlayPause()
                                }
                            },
                        ) {
                            Text(stringResource(Res.string.yes))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                Settings.shared.pendingContinuePlayback = false
                                showContinuePlaybackPrompt = false
                            },
                        ) {
                            Text(stringResource(Res.string.no))
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = showPlayer && playerState.currentSong != null,
                enter = slideInVertically(tween(260)) { it },
                exit = slideOutVertically(tween(220)) { it },
            ) {
                PlayerScreen(
                    playbackController = playbackController,
                    lyricsViewModel = lyricsViewModel,
                    onDismiss = { setPlayerVisible(false) },
                    onArtistClick = { artistId ->
                        showPlayer = false
                        open(
                            MobileRoute.Artist(
                                artistId,
                                playerState.currentSong
                                    ?.artists
                                    ?.firstOrNull { it.id == artistId }
                                    ?.name ?: "",
                            ),
                        )
                    },
                    onAlbumClick = { albumId ->
                        showPlayer = false
                        open(MobileRoute.Album(albumId, playerState.currentSong?.album?.name ?: (playerState.currentSong?.title ?: "")))
                    },
                    onAddToPlaylist = { song ->
                        addToPlaylistSong = song
                    },
                )
            }
        }
    }
}

@Composable
private fun mobileTokenLoginText(): TokenLoginText =
    TokenLoginText(
        title = stringResource(Res.string.token_login_title),
        back = stringResource(Res.string.back),
        parsedCookieMissingAuthError = stringResource(Res.string.token_login_error_parsed_missing_auth),
        emptyCookieError = stringResource(Res.string.token_login_error_empty_cookie),
        missingAuthCookieError = stringResource(Res.string.token_login_error_missing_auth_cookie),
        loginFailed = stringResource(Res.string.login_failed_with_error, stringResource(Res.string.error)),
        sensitiveWarningTitle = stringResource(Res.string.token_login_sensitive_warning_title),
        sensitiveWarning = stringResource(Res.string.token_login_sensitive_warning),
        description = stringResource(Res.string.token_adv_login_description),
        showToken = stringResource(Res.string.token_login_show_token),
        hideToken = stringResource(Res.string.token_login_hide_token),
        tokenLabel = stringResource(Res.string.token_login_token_label),
        tokenPlaceholder = stringResource(Res.string.token_login_token_placeholder),
        signIn = stringResource(Res.string.sign_in),
        saveChanges = stringResource(Res.string.save_changes),
    )

private fun String.isLikedMusicPlaylistId(): Boolean =
    this == "LM" ||
        this == "VLLM" ||
        startsWith("LM:")
