package com.metrolist.android.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.metrolist.android.App
import com.metrolist.android.BuildConfig
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalSharedTransitionScope
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.MusicService
import com.metrolist.android.playback.PlaybackSnackbarEvents
import com.metrolist.android.ui.component.BottomSheet
import com.metrolist.android.ui.component.BottomSheetMenu
import com.metrolist.android.ui.component.LocalMenuState
import com.metrolist.android.ui.component.MenuState
import com.metrolist.android.ui.component.dismissedAnchor
import com.metrolist.android.ui.component.rememberBottomSheetState
import com.metrolist.android.ui.components.AccountMenu
import com.metrolist.android.ui.components.AccountPanel
import com.metrolist.android.ui.components.MiniPlayer
import com.metrolist.android.ui.components.PinnableAppItem
import com.metrolist.android.ui.player.PlayerScreen
import com.metrolist.android.ui.screens.AboutArtistScreen
import com.metrolist.android.ui.screens.AlbumScreen
import com.metrolist.android.ui.screens.ArtistScreen
import com.metrolist.android.ui.screens.AutoPlaylistScreen
import com.metrolist.android.ui.screens.BrowseScreen
import com.metrolist.android.ui.screens.HistoryScreen
import com.metrolist.android.ui.screens.HomeScreen
import com.metrolist.android.ui.screens.HomeSectionScreen
import com.metrolist.android.ui.screens.IntegrationsScreen
import com.metrolist.android.ui.screens.PlaylistScreen
import com.metrolist.android.ui.screens.PodcastScreen
import com.metrolist.android.ui.screens.RecognitionHistoryScreen
import com.metrolist.android.ui.screens.RecognitionScreen
import com.metrolist.android.ui.screens.SearchScreen
import com.metrolist.android.ui.screens.SettingsScreen
import com.metrolist.android.ui.screens.settings.AboutScreen
import com.metrolist.android.ui.screens.settings.AndroidAutoScreen
import com.metrolist.android.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.android.ui.screens.settings.BackupRestoreScreen
import com.metrolist.android.ui.screens.settings.BlockedArtistsSettingsScreen
import com.metrolist.android.ui.screens.settings.BlockedSongsSettingsScreen
import com.metrolist.android.ui.screens.settings.ContentFiltersScreen
import com.metrolist.android.ui.screens.settings.DevtoolsSettingsScreen
import com.metrolist.android.ui.screens.settings.DiscordSettingsScreen
import com.metrolist.android.ui.screens.settings.FontsSettingsScreen
import com.metrolist.android.ui.screens.settings.HiddenPlaylistsSettingsScreen
import com.metrolist.android.ui.screens.settings.LastFmSettingsScreen
import com.metrolist.android.ui.screens.settings.ListenBrainzSettingsScreen
import com.metrolist.android.ui.screens.settings.ListenTogetherBlockedUsersScreen
import com.metrolist.android.ui.screens.settings.ListenTogetherLogsScreen
import com.metrolist.android.ui.screens.settings.ListenTogetherScreen
import com.metrolist.android.ui.screens.settings.ListenTogetherServerScreen
import com.metrolist.android.ui.screens.settings.ListenTogetherSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsAiTranslationSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsRomanizationSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsSourcePreferencesScreen
import com.metrolist.android.ui.screens.settings.MiniPlayerStyleSettingsScreen
import com.metrolist.android.ui.screens.settings.PlaybackBenchmarkSettingsScreen
import com.metrolist.android.ui.screens.settings.PlayerArtworkSettingsScreen
import com.metrolist.android.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.android.ui.screens.settings.PlayerStyleScreen
import com.metrolist.android.ui.screens.settings.PrivacySettingsScreen
import com.metrolist.android.ui.screens.settings.ReleaseNotesSheet
import com.metrolist.android.ui.screens.settings.StatsDetailScreen
import com.metrolist.android.ui.screens.settings.StatsScreen
import com.metrolist.android.ui.screens.settings.StorageSettingsScreen
import com.metrolist.android.ui.screens.settings.UpdatesScreen
import com.metrolist.android.ui.theme.MetrolistTheme
import com.metrolist.android.ui.theme.resolveThemeColorPolicy
import com.metrolist.android.ui.utils.appBarScrollBehavior
import com.metrolist.android.ui.utils.resetHeightOffset
import com.metrolist.android.update.AppUpdateManager
import com.metrolist.android.update.AppUpdateState
import com.metrolist.android.update.GitHubRelease
import com.metrolist.android.utils.isAndroidTv
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.FriendsViewModel
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.android.viewmodels.PlaybackViewModel
import com.metrolist.innertubex.utils.YouTubeUrlParser
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.constants.MiniPlayerBottomSpacing
import com.metrolist.shared.constants.MiniPlayerHeight
import com.metrolist.shared.constants.NavigationBarAnimationSpec
import com.metrolist.shared.constants.NavigationBarHeight
import com.metrolist.shared.constants.SlimNavBarHeight
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.UploadNotificationState
import com.metrolist.shared.ui.TokenLoginScreen
import com.metrolist.shared.ui.TokenLoginText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.AlbumSeed
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.utils.BlockScreenshots
import com.metrolist.shared.viewmodels.FRIENDS_BACKGROUND_REFRESH_INTERVAL_MS
import com.metrolist.shared.viewmodels.HomeViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MetrolistApp(
    incomingIntent: Intent? = null,
    onExitApp: () -> Unit = {},
    onIncomingIntentConsumed: (Intent) -> Unit = {},
) {
    val hasDynamicColorSdk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val authManager = remember { AuthManager() }
    val globalPlaybackStatus by GlobalPlaybackStatusCoordinator.state.collectAsState()

    DisposableEffect(context) {
        val monitor = GlobalPlaybackNetworkMonitor(context)
        monitor.start()
        onDispose(monitor::stop)
    }

    val themeMode = Settings.shared.themeMode
    val pureBlack = Settings.shared.pureBlack || themeMode == ThemeMode.PURE_BLACK
    val materialYouEnabled = Settings.shared.materialYouEnabled
    val themeColorPolicy =
        resolveThemeColorPolicy(
            materialYouEnabled = materialYouEnabled,
            songArtworkColorsEnabled = Settings.shared.dynamicTheme,
            supportsSystemDynamicColors = hasDynamicColorSdk,
        )

    val darkTheme =
        when (themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.PURE_BLACK -> true
            ThemeMode.AUTO -> isSystemInDarkTheme()
        }

    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(authManager) {
        authManager.restorePersistedSession()
        authManager.restoreSession()
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { UploadNotificationState.refreshOnAppOpen(GlobalYouTubeRepository.instance) }
        }
    }

    val systemJvmLocale = LocalLocale.current.platformLocale
    val systemCountry = systemJvmLocale.country
    val systemLanguage = systemJvmLocale.language

    GlobalYouTube.applyContentRegion(
        contentCountry = Settings.shared.contentCountry,
        contentLanguage = Settings.shared.contentLanguage,
        systemCountry = systemCountry,
        systemLanguage = systemLanguage,
    )

    val playbackViewModel: PlaybackViewModel = koinViewModel()
    val libraryViewModel: LibraryViewModel = koinViewModel()
    val friendsViewModel: FriendsViewModel = koinViewModel()

    // Keep the friends feed warm while the app is visible, stop polling in the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        friendsViewModel.startPolling(FRIENDS_BACKGROUND_REFRESH_INTERVAL_MS)
                    }

                    Lifecycle.Event.ON_STOP -> {
                        friendsViewModel.stopPolling()
                    }

                    else -> {}
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val extractedSeedColor by playbackViewModel.seedColor.collectAsState()

    if (Settings.shared.blockScreenshots) {
        BlockScreenshots()
    }

    MetrolistTheme(
        darkTheme = darkTheme,
        dynamicColor = themeColorPolicy.useSystemDynamicColors,
        themeColor = if (themeColorPolicy.useSongArtworkColors) extractedSeedColor else DefaultThemeColor,
        pureBlack = pureBlack,
    ) {
        val initialStartRoute = remember { resolveAndPersistStartupScreen() }
        val topLevelRoutes = remember { setOf(Screen.Home, Screen.Search, Screen.Library, Screen.EasterEgg) }
        val navigationState =
            rememberNavigationState(
                startRoute = initialStartRoute,
                topLevelRoutes = topLevelRoutes,
            )

        val navigator = remember { Navigator(navigationState) }
        val homeScrollToTopEvents =
            remember {
                MutableSharedFlow<Unit>(
                    replay = 1,
                    extraBufferCapacity = 1,
                    onBufferOverflow = BufferOverflow.DROP_OLDEST,
                )
            }
        val libraryScrollToTopEvents =
            remember {
                MutableSharedFlow<Unit>(
                    replay = 1,
                    extraBufferCapacity = 1,
                    onBufferOverflow = BufferOverflow.DROP_OLDEST,
                )
            }

        fun requestScrollToTop(screen: Screen) {
            when (screen) {
                Screen.Home -> homeScrollToTopEvents.tryEmit(Unit)
                Screen.Library -> libraryScrollToTopEvents.tryEmit(Unit)
                else -> Unit
            }
        }
        if (YouTubeSessionState.showExpiredSessionNotice) {
            AlertDialog(
                onDismissRequest = YouTubeSessionState::dismissExpiredSessionNotice,
                title = { Text(stringResource(R.string.youtube_session_expired_title)) },
                text = { Text(stringResource(R.string.youtube_session_expired_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            YouTubeSessionState.dismissExpiredSessionNotice()
                            navigator.navigate(Screen.Login)
                        },
                    ) {
                        Text(stringResource(R.string.action_login))
                    }
                },
                dismissButton = {
                    TextButton(onClick = YouTubeSessionState::dismissExpiredSessionNotice) {
                        Text(stringResource(R.string.action_not_now))
                    }
                },
            )
        }
        var pendingSearchQuery by remember { mutableStateOf<String?>(null) }
        val shouldOfferContinuePlayback =
            Settings.shared.promptContinuePlayback && Settings.shared.pendingContinuePlayback
        var continuePlaybackPromptHandled by rememberSaveable { mutableStateOf(false) }
        var showContinuePlaybackPrompt by rememberSaveable { mutableStateOf(false) }

        var updatePrompt by remember { mutableStateOf<GitHubRelease?>(null) }
        var installedReleaseNotes by remember { mutableStateOf<GitHubRelease?>(null) }
        val updateScope = rememberCoroutineScope()
        val appUpdateState by AppUpdateManager.state.collectAsState()
        val hasPendingUpdate =
            when (val state = appUpdateState) {
                is AppUpdateState.Available,
                is AppUpdateState.Downloading,
                is AppUpdateState.Downloaded,
                -> true

                is AppUpdateState.Error -> state.release != null

                else -> false
            }

        LaunchedEffect(Unit) {
            if (!App.claimStartupUpdateCheck()) return@LaunchedEffect
            val previousVersion = Settings.shared.lastRunAppVersion
            val wasUpdated = previousVersion.isNotBlank() && previousVersion != BuildConfig.VERSION_NAME
            val available =
                AppUpdateManager.checkAtStartup(
                    context = context,
                    networkEnabled = Settings.shared.checkForUpdates,
                )
            if (available == null) {
                Settings.shared.updatePromptVersion = ""
                Settings.shared.launchesSinceUpdatePrompt = 0
            } else if (Settings.shared.updatePromptVersion != available.version) {
                Settings.shared.updatePromptVersion = available.version
                Settings.shared.launchesSinceUpdatePrompt = 0
                updatePrompt = available
            } else {
                val launches = Settings.shared.launchesSinceUpdatePrompt + 1
                if (launches >= 2) {
                    updatePrompt = available
                    Settings.shared.launchesSinceUpdatePrompt = 0
                } else {
                    Settings.shared.launchesSinceUpdatePrompt = launches
                }
            }
            if (wasUpdated) {
                installedReleaseNotes =
                    AppUpdateManager.pendingReleaseForInstalledVersion()
                        ?: AppUpdateManager.releaseForInstalledVersion()
            }
            if (!wasUpdated || installedReleaseNotes != null || AppUpdateManager.releases.value.isNotEmpty()) {
                Settings.shared.lastRunAppVersion = BuildConfig.VERSION_NAME
            }
        }

        updatePrompt?.let { release ->
            AlertDialog(
                onDismissRequest = { updatePrompt = null },
                title = { Text(stringResource(R.string.updates_available_title, release.version)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.updates_available_message))
                        Text(
                            text = stringResource(R.string.updates_changelog_preview),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = release.changelogSnippet(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 7,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            updatePrompt = null
                            navigator.navigate(Screen.Updates)
                            updateScope.launch { AppUpdateManager.download(context, release) }
                        },
                    ) {
                        Text(stringResource(R.string.updates_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { updatePrompt = null }) {
                        Text(stringResource(R.string.action_not_now))
                    }
                },
            )
        }

        val playerConnection = playbackViewModel.playerConnection
        val listenTogetherManager =
            remember(playerConnection) {
                com.metrolist.android.listentogether.AndroidListenTogetherManager
                    .initialize(context, playerConnection)
            }

        val currentSong by playerConnection.currentSong.collectAsState(initial = null)
        val isPlaying by playerConnection.isPlaying.collectAsState()
        val hasMedia = currentSong != null
        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(Unit) {
            PlaybackSnackbarEvents.messages.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }
        val showMiniPlayer = Settings.shared.androidMiniPlayerVisible

        LaunchedEffect(currentSong, isPlaying, shouldOfferContinuePlayback) {
            if (
                shouldOfferContinuePlayback &&
                !continuePlaybackPromptHandled &&
                currentSong != null &&
                !isPlaying
            ) {
                continuePlaybackPromptHandled = true
                showContinuePlaybackPrompt = true
            }
        }

        val currentRoute = navigationState.backStacks[navigationState.topLevelRoute]?.last()
        val shouldShowNavigationBar = currentRoute in topLevelRoutes || currentRoute == Screen.Account
        val configuration = LocalConfiguration.current
        val windowSize = LocalWindowInfo.current.containerSize
        val windowWidth = with(LocalDensity.current) { windowSize.width.toDp() }
        val isAndroidTv = remember(configuration.uiMode) { context.isAndroidTv() }
        val useNavigationRail =
            shouldShowNavigationBar &&
                (isAndroidTv || windowWidth >= 600.dp)
        val navigationRailWidth = if (useNavigationRail) 96.dp else 0.dp
        val shouldShowMiniPlayer = hasMedia && showMiniPlayer

        val topLevelScreens = remember { setOf(Screen.Home, Screen.Library, Screen.EasterEgg) }
        val shouldShowTopBar =
            navigationState.topLevelRoute in topLevelScreens && (currentRoute in topLevelScreens || currentRoute == Screen.Account)

        val topAppBarScrollBehavior = appBarScrollBehavior()
        val selectedRailFocusRequester = remember { FocusRequester() }

        // Uncollapse the header when switching tabs
        LaunchedEffect(navigationState.topLevelRoute) {
            topAppBarScrollBehavior.state.resetHeightOffset()
        }

        // Uncollapse the header when navigating back from a sub-screen
        LaunchedEffect(currentRoute) {
            if (currentRoute in topLevelScreens || currentRoute == Screen.Search) {
                topAppBarScrollBehavior.state.resetHeightOffset()
            }
        }

        val navigationBarContentHeight = if (Settings.shared.slimNavBar) SlimNavBarHeight else NavigationBarHeight
        val navigationBarHeight by animateDpAsState(
            targetValue = if (shouldShowNavigationBar && !useNavigationRail) navigationBarContentHeight else 0.dp,
            animationSpec = NavigationBarAnimationSpec,
            label = "navBarHeight",
        )

        val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val navPadding = if (shouldShowNavigationBar && !useNavigationRail) navigationBarContentHeight else 0.dp

        val gestureClearance = if (isAndroidTv || useNavigationRail) MiniPlayerBottomSpacing else 56.dp
        val miniPlayerBottomOffset =
            maxOf(
                navigationBarBottomPadding + navPadding + MiniPlayerBottomSpacing,
                gestureClearance,
            )
        val miniPlayerHeight = MiniPlayerHeight
        val miniPlayerCollapsedBound =
            if (!shouldShowMiniPlayer) {
                0.dp
            } else {
                miniPlayerHeight + miniPlayerBottomOffset
            }

        val miniPlayerContentInset =
            if (shouldShowMiniPlayer) {
                miniPlayerCollapsedBound
            } else {
                0.dp
            }

        val menuState = remember { MenuState() }
        val routeIndexMap =
            remember {
                mapOf(
                    Screen.Home to 0,
                    Screen.Search to 1,
                    Screen.Library to 2,
                    Screen.EasterEgg to 3,
                )
            }
        val quickSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        val quickEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

        CompositionLocalProvider(
            LocalPlayerConnection provides playerConnection,
            LocalListenTogetherManager provides listenTogetherManager,
            LocalMiniPlayerBottomInset provides miniPlayerContentInset,
            LocalIsTv provides isAndroidTv,
            LocalShowIconContainer provides !themeColorPolicy.useSongArtworkColors,
            LocalMenuState provides menuState,
        ) {
            Column(Modifier.fillMaxSize()) {
                val rootColumnScope = this
                GlobalPlaybackStatusStrip(globalPlaybackStatus)
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .then(
                            if (globalPlaybackStatus != null) {
                                Modifier.consumeWindowInsets(WindowInsets.statusBars)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    val maxHeight = this.maxHeight

                    val playerBottomSheetState =
                        rememberBottomSheetState(
                            dismissedBound = 0.dp,
                            collapsedBound = miniPlayerCollapsedBound,
                            expandedBound = maxHeight,
                            initialAnchor = dismissedAnchor,
                        )
                    var focusPlayPauseOnPlayerExpand by remember { mutableStateOf(false) }
                    var pendingOpenPlayer by rememberSaveable { mutableStateOf(false) }
                    val miniPlayerFocusRequester = remember { FocusRequester() }
                    val youtubeMusicLabel = stringResource(R.string.youtube_music)

                    LaunchedEffect(Unit) {
                        playerBottomSheetState.snapTo(0.dp)
                    }

                    LaunchedEffect(incomingIntent) {
                        val intent = incomingIntent ?: return@LaunchedEffect
                        val destination = intent.toIncomingDestination()
                        if (destination != null && destination !is IncomingDestination.Search) {
                            pendingSearchQuery = null
                        }
                        when (destination) {
                            null -> {}

                            IncomingDestination.Home -> {
                                navigationState.topLevelRoute = Screen.Home
                            }

                            IncomingDestination.Library -> {
                                navigationState.topLevelRoute = Screen.Library
                            }

                            IncomingDestination.Updates -> {
                                navigator.navigate(Screen.Updates)
                            }

                            IncomingDestination.Login -> {
                                navigator.navigate(Screen.Login)
                            }

                            IncomingDestination.BackupRestore -> {
                                navigator.navigate(Screen.BackupRestore)
                            }

                            IncomingDestination.Player -> {
                                pendingOpenPlayer = true
                            }

                            is IncomingDestination.Search -> {
                                pendingSearchQuery = destination.query
                                navigationState.topLevelRoute = Screen.Search
                            }

                            is IncomingDestination.PlaySearch -> {
                                if (!playerConnection.isConnected.value) {
                                    playerConnection.isConnected.first { it }
                                }
                                val songs =
                                    runCatching {
                                        GlobalYouTubeRepository.instance
                                            .searchFiltered(destination.query, SearchFilter.SONG)
                                            .items
                                            .filterIsInstance<SongItem>()
                                    }.getOrDefault(emptyList())
                                if (songs.isNotEmpty()) {
                                    playerConnection.playQueue(songs, finite = true)
                                } else {
                                    pendingSearchQuery = destination.query
                                    navigationState.topLevelRoute = Screen.Search
                                }
                            }

                            is IncomingDestination.Album -> {
                                navigator.navigate(Screen.Album(destination.id))
                            }

                            is IncomingDestination.Artist -> {
                                navigator.navigate(Screen.Artist(destination.id))
                            }

                            is IncomingDestination.Playlist -> {
                                navigator.navigate(Screen.Playlist(destination.id))
                            }

                            is IncomingDestination.AutoPlaylist -> {
                                navigator.navigate(Screen.AutoPlaylist(destination.type))
                            }

                            is IncomingDestination.Browse -> {
                                navigator.navigate(Screen.Browse(destination.id, destination.params, destination.title))
                            }

                            is IncomingDestination.ListenTogether -> {
                                listenTogetherManager.setPairedRoomCode(destination.roomCode)
                                listenTogetherManager.joinRoom(destination.roomCode)
                                navigator.navigate(Screen.ListenTogether)
                            }

                            is IncomingDestination.PlayVideo -> {
                                if (!playerConnection.isConnected.value) {
                                    playerConnection.isConnected.first { it }
                                }
                                val info =
                                    runCatching {
                                        GlobalYouTubeRepository.instance.getSongPlayerInformation(destination.videoId)
                                    }.getOrNull()
                                val song =
                                    SongItem(
                                        id = destination.videoId,
                                        title = info?.title ?: destination.videoId,
                                        thumbnail = info?.thumbnail,
                                        artists = listOf(ArtistTiny(id = null, name = info?.artist ?: youtubeMusicLabel)),
                                        album = null,
                                        duration = info?.durationSeconds,
                                    )
                                playerConnection.playSong(song, "")
                            }
                        }
                        onIncomingIntentConsumed(intent)
                    }

                    LaunchedEffect(pendingOpenPlayer, hasMedia) {
                        if (pendingOpenPlayer && hasMedia) {
                            playerBottomSheetState.expandSoft()
                            pendingOpenPlayer = false
                        }
                    }

                    // When the collapsed bound changes (e.g. rotation changes insets),
                    // snap to the new bound immediately to avoid a frame where
                    // isCollapsed is false (old value ≠ new bound), which would
                    // briefly reveal the player screen.
                    LaunchedEffect(miniPlayerCollapsedBound) {
                        if (shouldShowMiniPlayer && !playerBottomSheetState.isExpanded) {
                            playerBottomSheetState.snapTo(miniPlayerCollapsedBound)
                        }
                    }

                    LaunchedEffect(currentSong?.id, showMiniPlayer) {
                        when {
                            !hasMedia -> {
                                playerBottomSheetState.dismiss()
                            }

                            !showMiniPlayer -> {
                                playerBottomSheetState.dismiss()
                            }

                            else -> {
                                if (hasMedia && !playerBottomSheetState.isExpanded) {
                                    playerBottomSheetState.collapseSoft()
                                }
                            }
                        }
                    }

                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize(),
                    ) {
                        Scaffold(
                            containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface,
                            contentWindowInsets = WindowInsets(0),
                            topBar = {
                                rootColumnScope.AnimatedVisibility(
                                    visible = shouldShowTopBar,
                                    enter = fadeIn(animationSpec = tween(durationMillis = 300)),
                                    exit = fadeOut(animationSpec = tween(durationMillis = 200)),
                                ) {
                                    val accountName = authManager.accountName
                                    val accountThumbnail = authManager.accountThumbnail

                                    TopAppBar(
                                        modifier =
                                            Modifier
                                                .padding(start = navigationRailWidth),
                                        navigationIcon = {
                                        },
                                        title = {
                                            AppTitleWithUpdateWarning(
                                                title =
                                                    when (navigationState.topLevelRoute) {
                                                        Screen.Home -> stringResource(R.string.home)
                                                        Screen.Library -> stringResource(R.string.filter_library)
                                                        Screen.EasterEgg -> stringResource(R.string.mysterious_fourth_tab)
                                                        else -> ""
                                                    },
                                                showWarning = hasPendingUpdate && navigationState.topLevelRoute == Screen.Home,
                                            )
                                        },
                                        actions = {
                                            val pinnedIds = PinnableAppItem.loadPinnedIds()
                                            PinnableAppItem.entries.forEach { item ->
                                                val isPinned = item.id in pinnedIds
                                                rootColumnScope.AnimatedVisibility(
                                                    visible = isPinned,
                                                    enter =
                                                        expandHorizontally(
                                                            expandFrom = Alignment.End,
                                                            animationSpec = spring(stiffness = 200f),
                                                        ) + fadeIn(spring(stiffness = 200f)),
                                                    exit =
                                                        shrinkHorizontally(
                                                            shrinkTowards = Alignment.End,
                                                            animationSpec = spring(stiffness = 200f),
                                                        ) + fadeOut(spring(stiffness = 200f)),
                                                ) {
                                                    IconButton(onClick = {
                                                        when (item) {
                                                            PinnableAppItem.HISTORY -> navigator.navigate(Screen.History)
                                                            PinnableAppItem.STATISTICS -> navigator.navigate(Screen.Statistics)
                                                            PinnableAppItem.INTEGRATIONS -> navigator.navigate(Screen.Integrations)
                                                            PinnableAppItem.SETTINGS -> navigator.navigate(Screen.Settings)
                                                        }
                                                    }) {
                                                        Icon(
                                                            item.icon,
                                                            contentDescription = stringResource(item.labelResId),
                                                            modifier = Modifier.size(24.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (Settings.shared.devtoolsUnlocked) {
                                                IconButton(onClick = { navigator.navigate(Screen.Devtools) }) {
                                                    Icon(
                                                        MetrolistIcons.Outlined.Settings,
                                                        contentDescription = stringResource(R.string.devtools_title),
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { navigator.navigate(Screen.ListenTogether) }) {
                                                Icon(
                                                    MetrolistIcons.Outlined.Group,
                                                    contentDescription = stringResource(R.string.listen_together),
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                            val updatePending = stringResource(R.string.update_pending)
                                            val menuState = LocalMenuState.current
                                            IconButton(
                                                onClick = {
                                                    menuState.show {
                                                        AccountMenu(
                                                            onClose = { menuState.dismiss() },
                                                            onNavigateToLogin = { navigator.navigate(Screen.Login) },
                                                            onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
                                                            onNavigateToSwitchChannel = { navigator.navigate(Screen.SwitchChannel) },
                                                            onNavigateToHistory = { navigator.navigate(Screen.History) },
                                                            onNavigateToStatistics = { navigator.navigate(Screen.Statistics) },
                                                            onNavigateToIntegrations = { navigator.navigate(Screen.Integrations) },
                                                            onNavigateToSettings = { navigator.navigate(Screen.Settings) },
                                                            onLogout = {
                                                                coroutineScope.launch {
                                                                    authManager.clearAllCredentials()
                                                                    context.packageManager
                                                                        .getLaunchIntentForPackage(context.packageName)
                                                                        ?.apply {
                                                                            addFlags(
                                                                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                                                                    Intent.FLAG_ACTIVITY_CLEAR_TASK,
                                                                            )
                                                                        }?.let(context::startActivitySafely)
                                                                }
                                                            },
                                                        )
                                                    }
                                                },
                                                modifier =
                                                    if (hasPendingUpdate) {
                                                        Modifier.semantics { stateDescription = updatePending }
                                                    } else {
                                                        Modifier
                                                    },
                                            ) {
                                                TopBarProfileAvatar(
                                                    accountName = accountName,
                                                    accountThumbnail = accountThumbnail,
                                                    hasPendingUpdate = hasPendingUpdate,
                                                )
                                            }
                                        },
                                        scrollBehavior = topAppBarScrollBehavior,
                                        colors =
                                            TopAppBarDefaults.topAppBarColors(
                                                containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                                scrolledContainerColor =
                                                    if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                        windowInsets =
                                            if (globalPlaybackStatus != null) {
                                                WindowInsets(0)
                                            } else {
                                                TopAppBarDefaults.windowInsets
                                            },
                                    )
                                }
                            },
                            modifier = Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                        ) { paddingValues ->
                            Box(Modifier.fillMaxSize()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize(),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .padding(start = navigationRailWidth)
                                                .padding(bottom = paddingValues.calculateBottomPadding())
                                                .focusGroup()
                                                .focusRestorer()
                                                .then(
                                                    if (useNavigationRail) {
                                                        Modifier.focusProperties {
                                                            onExit = {
                                                                if (requestedFocusDirection == FocusDirection.Left) {
                                                                    selectedRailFocusRequester.requestFocus()
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        Modifier
                                                    },
                                                ),
                                    ) {
                                        NavDisplay(
                                            entries =
                                                navigationState.toEntries(
                                                    getEntryProvider(
                                                        navigator,
                                                        authManager,
                                                        context,
                                                        coroutineScope,
                                                        pendingSearchQuery,
                                                        libraryViewModel,
                                                        topAppBarScrollBehavior,
                                                        homeScrollToTopEvents,
                                                        libraryScrollToTopEvents,
                                                    ),
                                                ),
                                            onBack = {
                                                if (!navigator.goBack()) {
                                                    onExitApp()
                                                } else if (!navigationState.topLevelRoute.isVisibleNavigationScreen()) {
                                                    val target = resolveAndPersistStartupScreen()
                                                    navigationState.startRoute = target
                                                    navigator.navigate(target)
                                                }
                                            },
                                            sceneStrategies = remember { listOf(DialogSceneStrategy()) },
                                            modifier = Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
                                            transitionSpec = {
                                                val targetKey = targetState.key as? Screen
                                                val initialKey = initialState.key as? Screen

                                                val targetIndex = routeIndexMap[targetKey] ?: -1
                                                val initialIndex = routeIndexMap[initialKey] ?: -1

                                                val enterTransition =
                                                    if (targetIndex == -1 || targetIndex > initialIndex) {
                                                        slideInHorizontally(animationSpec = quickSpatialSpec) { it / 8 } +
                                                            fadeIn(quickEffectsSpec)
                                                    } else {
                                                        slideInHorizontally(animationSpec = quickSpatialSpec) { -it / 8 } +
                                                            fadeIn(quickEffectsSpec)
                                                    }

                                                val exitTransition =
                                                    if (targetIndex == -1 || targetIndex > initialIndex) {
                                                        slideOutHorizontally(animationSpec = quickSpatialSpec) { -it / 8 } +
                                                            fadeOut(quickEffectsSpec)
                                                    } else {
                                                        slideOutHorizontally(animationSpec = quickSpatialSpec) { it / 8 } +
                                                            fadeOut(quickEffectsSpec)
                                                    }

                                                enterTransition togetherWith exitTransition
                                            },
                                            popTransitionSpec = {
                                                val targetKey = targetState.key as? Screen
                                                val initialKey = initialState.key as? Screen

                                                val targetIndex = routeIndexMap[targetKey] ?: -1
                                                val initialIndex = routeIndexMap[initialKey] ?: -1

                                                val enterTransition =
                                                    if (initialIndex != -1 && initialIndex < targetIndex) {
                                                        slideInHorizontally(animationSpec = quickSpatialSpec) { it / 8 } +
                                                            fadeIn(quickEffectsSpec)
                                                    } else {
                                                        slideInHorizontally(animationSpec = quickSpatialSpec) { -it / 8 } +
                                                            fadeIn(quickEffectsSpec)
                                                    }

                                                val exitTransition =
                                                    if (initialIndex != -1 && initialIndex < targetIndex) {
                                                        slideOutHorizontally(animationSpec = quickSpatialSpec) { -it / 8 } +
                                                            fadeOut(quickEffectsSpec)
                                                    } else {
                                                        slideOutHorizontally(animationSpec = quickSpatialSpec) { it / 8 } +
                                                            fadeOut(quickEffectsSpec)
                                                    }

                                                enterTransition togetherWith exitTransition
                                            },
                                            predictivePopTransitionSpec = {
                                                val targetKey = targetState.key as? Screen
                                                val initialKey = initialState.key as? Screen

                                                val targetIndex = routeIndexMap[targetKey] ?: -1
                                                val initialIndex = routeIndexMap[initialKey] ?: -1

                                                val enterTransition =
                                                    if (initialIndex != -1 && initialIndex < targetIndex) {
                                                        slideInHorizontally { it / 8 } + fadeIn()
                                                    } else {
                                                        slideInHorizontally { -it / 8 } + fadeIn()
                                                    }

                                                val exitTransition =
                                                    if (initialIndex != -1 && initialIndex < targetIndex) {
                                                        slideOutHorizontally { -it / 8 } + fadeOut()
                                                    } else {
                                                        slideOutHorizontally { it / 8 } + fadeOut()
                                                    }

                                                enterTransition togetherWith exitTransition
                                            },
                                        )
                                    }

                                    installedReleaseNotes?.let { release ->
                                        ReleaseNotesSheet(
                                            release = release,
                                            onDismiss = {
                                                installedReleaseNotes = null
                                                AppUpdateManager.clearPendingRelease()
                                            },
                                        )
                                    }

                                    if (useNavigationRail) {
                                        SideNavigationRail(
                                            navigator = navigator,
                                            navigationState = navigationState,
                                            selectedItemFocusRequester = selectedRailFocusRequester,
                                            bottomExitFocusRequester =
                                                if (shouldShowMiniPlayer) {
                                                    miniPlayerFocusRequester
                                                } else {
                                                    FocusRequester.Default
                                                },
                                            onSearchLongClick = { navigator.navigate(Screen.Recognition) },
                                            onScrollToTop = ::requestScrollToTop,
                                            modifier = Modifier.align(Alignment.CenterStart),
                                        )
                                    }
                                }
                            }
                        }

                        BottomSheet(
                            state = playerBottomSheetState,
                            modifier = Modifier.fillMaxSize(),
                            background = {
                                if (hasMedia) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.5f)),
                                    )
                                }
                            },
                            onDismiss = null,
                            collapsedContentAlpha = { progress -> 1f - progress },
                            isCollapsedContentClickable = false,
                            isExpandable = !playerBottomSheetState.isCollapsed,
                            preserveContentWhenCollapsed = true,
                            collapsedContent = {
                                if (shouldShowMiniPlayer) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .padding(start = navigationRailWidth)
                                                .padding(bottom = miniPlayerBottomOffset),
                                    ) {
                                        MiniPlayer(
                                            onExpand = {
                                                focusPlayPauseOnPlayerExpand = false
                                                playerBottomSheetState.expandSoft()
                                            },
                                            onDpadExpand = {
                                                focusPlayPauseOnPlayerExpand = true
                                                playerBottomSheetState.expandSoft()
                                            },
                                            onDismiss = {
                                                playerConnection.stop()
                                                playerBottomSheetState.dismiss()
                                            },
                                            modifier = Modifier.align(Alignment.TopCenter),
                                            bottomSheetState = playerBottomSheetState,
                                            cardFocusRequester = miniPlayerFocusRequester,
                                        )
                                    }
                                }
                            },
                        ) {
                            PlayerScreen(
                                bottomSheetState = playerBottomSheetState,
                                requestPlayPauseFocus = focusPlayPauseOnPlayerExpand,
                                onPlayPauseFocusRequested = { focusPlayPauseOnPlayerExpand = false },
                                onClose = {
                                    playerBottomSheetState.collapseSoft()
                                    if (isAndroidTv) {
                                        coroutineScope.launch {
                                            delay(250.milliseconds)
                                            runCatching { miniPlayerFocusRequester.requestFocus() }
                                        }
                                    }
                                },
                                onNavigateToAlbum = { albumId ->
                                    playerBottomSheetState.collapseSoft()
                                    navigator.navigate(Screen.Album(albumId))
                                },
                                onNavigateToArtist = { artistId ->
                                    playerBottomSheetState.collapseSoft()
                                    navigator.navigate(Screen.Artist(artistId))
                                },
                                onNavigateToListenTogether = {
                                    playerBottomSheetState.collapseSoft()
                                    navigator.navigate(Screen.ListenTogether)
                                },
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = miniPlayerCollapsedBound + 16.dp).zIndex(100f),
                    )

                    if (!useNavigationRail) {
                        BottomBar(
                            navigator = navigator,
                            navigationState = navigationState,
                            playerBottomSheetState = playerBottomSheetState,
                            navigationBarHeight = navigationBarHeight,
                            navigationBarContentHeight = navigationBarContentHeight,
                            onSearchLongClick = { navigator.navigate(Screen.Recognition) },
                            onScrollToTop = ::requestScrollToTop,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }

                    if (showContinuePlaybackPrompt) {
                        AlertDialog(
                            onDismissRequest = {
                                Settings.shared.pendingContinuePlayback = false
                                showContinuePlaybackPrompt = false
                            },
                            title = { Text(stringResource(R.string.continue_playback_title)) },
                            text = {
                                Text(
                                    stringResource(
                                        R.string.continue_playback_message,
                                        currentSong?.title.orEmpty(),
                                    ),
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        Settings.shared.pendingContinuePlayback = false
                                        showContinuePlaybackPrompt = false
                                        if (!playerConnection.isPlaying.value) {
                                            playerConnection.togglePlayPause()
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.yes))
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        Settings.shared.pendingContinuePlayback = false
                                        showContinuePlaybackPrompt = false
                                    },
                                ) {
                                    Text(stringResource(R.string.no))
                                }
                            },
                        )
                    }

                    BottomSheetMenu(state = menuState)
                }
            }
        }
    }
}

@Composable
private fun TopBarProfileAvatar(
    accountName: String,
    accountThumbnail: String,
    hasPendingUpdate: Boolean,
) {
    Box(modifier = Modifier.size(30.dp)) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (Settings.shared.pureBlack) {
                            Color.Black
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (accountName.isNotEmpty() && accountThumbnail.isNotEmpty()) {
                AsyncImage(
                    url = accountThumbnail,
                    contentDescription = stringResource(R.string.profile),
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
            } else {
                Icon(
                    MetrolistIcons.Outlined.AccountCircle,
                    contentDescription = stringResource(R.string.profile),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        if (hasPendingUpdate) {
            Box(
                modifier =
                    Modifier
                        .size(14.dp)
                        .align(Alignment.TopEnd)
                        .background(MaterialTheme.colorScheme.error, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "!",
                    color = MaterialTheme.colorScheme.onError,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun AppTitleWithUpdateWarning(
    title: String,
    showWarning: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (showWarning) {
            Text(
                text = stringResource(R.string.updates_pending_parenthetical),
                modifier = Modifier.padding(start = 8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun GitHubRelease.changelogSnippet(): String {
    val lines =
        body
            .orEmpty()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()
    val versionHeading =
        lines.indexOfFirst { line ->
            line.trimStart('#', ' ').startsWith("Version $version", ignoreCase = true)
        }
    val firstChangesHeading =
        lines.indexOfFirst { line ->
            line.startsWith('#') && !line.contains("maintenance mode", ignoreCase = true)
        }
    val startIndex =
        when {
            versionHeading >= 0 -> versionHeading + 1
            firstChangesHeading >= 0 -> firstChangesHeading
            else -> 0
        }
    return lines
        .subList(startIndex, lines.size)
        .take(15)
        .joinToString("\n")
}

val navTabMetadata: Map<String, Any> = mapOf("nav_tab" to true)

sealed class IncomingDestination {
    object Home : IncomingDestination()

    object Library : IncomingDestination()

    object Updates : IncomingDestination()

    object Login : IncomingDestination()

    object BackupRestore : IncomingDestination()

    object Player : IncomingDestination()

    data class Search(
        val query: String?,
    ) : IncomingDestination()

    data class PlaySearch(
        val query: String,
    ) : IncomingDestination()

    data class Album(
        val id: String,
    ) : IncomingDestination()

    data class Artist(
        val id: String,
    ) : IncomingDestination()

    data class Playlist(
        val id: String,
    ) : IncomingDestination()

    data class AutoPlaylist(
        val type: String,
    ) : IncomingDestination()

    data class Browse(
        val id: String,
        val params: String?,
        val title: String?,
    ) : IncomingDestination()

    data class ListenTogether(
        val roomCode: String,
    ) : IncomingDestination()

    data class PlayVideo(
        val videoId: String,
        val playlistId: String?,
    ) : IncomingDestination()
}

fun Intent.toIncomingDestination(): IncomingDestination? {
    if (action == MainActivity.ACTION_OPEN_WIDGET_TARGET) {
        return widgetTargetDestination()
    }

    if (action == Intent.ACTION_VIEW) {
        val rawUri = dataString ?: return null
        when (val parsed = YouTubeUrlParser.parse(rawUri)) {
            is YouTubeUrlParser.ParsedUrl.Video -> {
                return IncomingDestination.PlayVideo(parsed.id, null)
            }

            is YouTubeUrlParser.ParsedUrl.Playlist -> {
                return IncomingDestination.Playlist(parsed.id)
            }

            is YouTubeUrlParser.ParsedUrl.Album -> {
                return IncomingDestination.Album(parsed.id)
            }

            is YouTubeUrlParser.ParsedUrl.Artist -> {
                return IncomingDestination.Artist(parsed.id)
            }

            null -> {
                if (rawUri.startsWith("metrolist://listen-together/")) {
                    return IncomingDestination.ListenTogether(rawUri.removePrefix("metrolist://listen-together/").sanitizeRoomCode())
                }
            }
        }
    }

    return when (action) {
        MainActivity.ACTION_SEARCH -> IncomingDestination.Search(null)
        MainActivity.ACTION_LIBRARY -> IncomingDestination.Library
        MainActivity.ACTION_UPDATES -> IncomingDestination.Updates
        MainActivity.ACTION_LOGIN -> IncomingDestination.Login
        MainActivity.ACTION_BACKUP_RESTORE -> IncomingDestination.BackupRestore
        else -> null
    }
}

fun Intent.widgetTargetDestination(): IncomingDestination? {
    val id = getStringExtra(MainActivity.EXTRA_WIDGET_TARGET_ID) ?: return null
    return when (getStringExtra(MainActivity.EXTRA_WIDGET_TARGET_TYPE)) {
        "ALBUM" -> IncomingDestination.Album(id)
        "ARTIST" -> IncomingDestination.Artist(id)
        "PLAYLIST" -> IncomingDestination.Playlist(id)
        "AUTO_PLAYLIST" -> IncomingDestination.AutoPlaylist(id)
        "SONG" -> IncomingDestination.PlayVideo(id, null)
        else -> null
    }
}

fun String.firstUrlOrSelf(): String {
    val startIndex = indexOf("http")
    if (startIndex == -1) return this
    val endIndex = indexOfAny(charArrayOf(' ', '\n', '\t'), startIndex)
    return if (endIndex == -1) substring(startIndex) else substring(startIndex, endIndex)
}

fun String.looksLikeUrl(): Boolean =
    startsWith("http://", ignoreCase = true) ||
        startsWith("https://", ignoreCase = true) ||
        contains("youtube.com", ignoreCase = true) ||
        contains("youtu.be", ignoreCase = true)

fun String.sanitizeRoomCode(): String = filter { it.isLetterOrDigit() }.uppercase().take(6)

fun String.isAlbumLikeId(): Boolean = startsValue("MPREb_") || startsValue("FEmusic_library_privately_owned_release_detail") || length >= 20

private fun String.startsValue(prefix: String): Boolean = startsWith(prefix)

fun resolveAndPersistStartupScreen(): Screen {
    val default =
        when (Settings.shared.defaultOpenTab) {
            "HOME" -> Screen.Home
            "SEARCH" -> Screen.Search
            "LIBRARY" -> Screen.Library
            else -> Screen.Home
        }
    Settings.shared.isExpanded = false
    return default
}

fun NavKey.isVisibleNavigationScreen(): Boolean =
    when (this) {
        Screen.Home, Screen.Search, Screen.Library, Screen.EasterEgg, Screen.Account -> true
        else -> false
    }

fun getEntryProvider(
    navigator: Navigator,
    authManager: AuthManager,
    context: Context,
    scope: CoroutineScope,
    pendingSearchQuery: String?,
    libraryViewModel: LibraryViewModel,
    topAppBarScrollBehavior: TopAppBarScrollBehavior,
    homeScrollToTopEvents: SharedFlow<Unit>,
    libraryScrollToTopEvents: SharedFlow<Unit>,
): (NavKey) -> NavEntry<NavKey> =
    entryProvider {
        entry<Screen.Home>(metadata = navTabMetadata) {
            HomeScreen(
                libraryViewModel = libraryViewModel,
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { playlistId -> navigator.navigate(Screen.Playlist(playlistId)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToRecognition = { navigator.navigate(Screen.Recognition) },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
                onNavigateToHomeSection = { key, title -> navigator.navigate(Screen.HomeSection(key, title)) },
                scrollToTopEvents = homeScrollToTopEvents,
            )
        }

        entry<Screen.EasterEgg>(metadata = navTabMetadata) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.mysterious_fourth_tab_description))
            }
        }

        entry<Screen.HomeSection>(metadata = navTabMetadata) { section ->
            HomeSectionScreen(
                sectionKey = section.key,
                title = section.title,
                onBackClick = { navigator.goBack() },
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { playlistId -> navigator.navigate(Screen.Playlist(playlistId)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
            )
        }

        entry<Screen.Browse>(metadata = navTabMetadata) { browse ->
            BrowseScreen(
                browseId = browse.browseId,
                params = browse.params,
                title = browse.title,
                onBackClick = { navigator.goBack() },
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { playlistId -> navigator.navigate(Screen.Playlist(playlistId)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
            )
        }

        entry<Screen.Library>(metadata = navTabMetadata) {
            LibraryScreen(
                viewModel = libraryViewModel,
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                scrollToTopEvents = libraryScrollToTopEvents,
                onNavigateToAlbum = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPlaylist = { playlistId -> navigator.navigate(Screen.Playlist(playlistId)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToAutoPlaylist = { type ->
                    // Keep auto playlists opened from Library on the Library stack,
                    // so system/back navigation returns to the podcast library.
                    navigator.navigate(Screen.Library)
                    navigator.navigate(Screen.AutoPlaylist(type))
                },
            )
        }

        entry<Screen.Search>(metadata = navTabMetadata) {
            SearchScreen(
                navigator = navigator,
                initialQuery = pendingSearchQuery,
            )
        }

        entry<Screen.Recognition>(metadata = navTabMetadata) {
            RecognitionScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToHistory = { navigator.navigate(Screen.RecognitionHistory) },
            )
        }
        entry<Screen.RecognitionHistory>(metadata = navTabMetadata) {
            RecognitionHistoryScreen(onNavigateBack = { navigator.goBack() })
        }
        entry<Screen.History>(metadata = navTabMetadata) {
            HistoryScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Login>(metadata = navTabMetadata) {
            LoginScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
            )
        }

        entry<Screen.SwitchChannel>(metadata = navTabMetadata) {
            LoginScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
                isSwitchingChannel = true,
            )
        }

        entry<Screen.TokenLogin>(metadata = navTabMetadata) {
            val resources = LocalResources.current
            val miniPlayerInset = LocalMiniPlayerBottomInset.current
            TokenLoginScreen(
                text =
                    TokenLoginText(
                        title = stringResource(R.string.token_login_title),
                        back = stringResource(R.string.back),
                        parsedCookieMissingAuthError = stringResource(R.string.token_login_error_parsed_missing_auth),
                        emptyCookieError = stringResource(R.string.token_login_error_empty_cookie),
                        missingAuthCookieError = stringResource(R.string.token_login_error_missing_auth_cookie),
                        loginFailed = { reason -> resources.getString(R.string.login_failed_with_error, reason) },
                        sensitiveWarningTitle = stringResource(R.string.token_login_sensitive_warning_title),
                        sensitiveWarning = stringResource(R.string.token_login_sensitive_warning),
                        description = stringResource(R.string.token_adv_login_description),
                        showToken = stringResource(R.string.token_login_show_token),
                        hideToken = stringResource(R.string.token_login_hide_token),
                        tokenLabel = stringResource(R.string.token_login_token_label),
                        tokenPlaceholder = stringResource(R.string.token_login_token_placeholder),
                        signIn = stringResource(R.string.account_sign_in),
                        saveChanges = stringResource(R.string.save_changes),
                    ),
                onNavigateBack = { navigator.goBack() },
                bottomContentPadding = miniPlayerInset,
            )
        }

        entry<Screen.Album>(metadata = navTabMetadata) { album ->
            AlbumScreen(
                albumId = album.id,
                initialGallery = album.gallery,
                onBackClick = { navigator.goBack() },
                onArtistClick = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onAlbumClick = { newAlbumId -> navigator.navigate(Screen.Album(newAlbumId)) },
            )
        }

        entry<Screen.Artist>(metadata = navTabMetadata) { artist ->
            ArtistScreen(
                artistId = artist.id,
                onBackClick = { navigator.goBack() },
                onNavigateToAlbum = { albumId, albums ->
                    navigator.navigate(
                        Screen.Album(
                            id = albumId,
                            gallery = albums.map { AlbumSeed(it.id, it.title, it.thumbnail) },
                        ),
                    )
                },
                onNavigateToPlaylist = { playlistId ->
                    navigator.navigate(Screen.Playlist(playlistId, galleryEnabled = true))
                },
                onNavigateToArtist = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                onNavigateToPodcast = { podcastId -> navigator.navigate(Screen.Podcast(podcastId)) },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
                onNavigateToAboutArtist = { artistId, artistName ->
                    navigator.navigate(Screen.AboutArtist(artistId, artistName))
                },
            )
        }

        entry<Screen.AboutArtist>(metadata = navTabMetadata) { aboutArtist ->
            AboutArtistScreen(
                artistId = aboutArtist.id,
                artistName = aboutArtist.name,
                onBackClick = { navigator.goBack() },
            )
        }

        entry<Screen.Integrations>(metadata = navTabMetadata) {
            IntegrationsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToLastFM = { navigator.navigate(Screen.LastFm) },
                onNavigateToListenBrainz = { navigator.navigate(Screen.ListenBrainz) },
                onNavigateToDiscord = { navigator.navigate(Screen.Discord) },
                onNavigateToListenTogether = { navigator.navigate(Screen.ListenTogetherSettings) },
            )
        }

        entry<Screen.Discord>(metadata = navTabMetadata) {
            DiscordSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Playlist>(metadata = navTabMetadata) { playlist ->
            if (playlist.id.isLikedMusicPlaylistId()) {
                AutoPlaylistScreen(
                    type = "liked",
                    onBackClick = { navigator.goBack() },
                )
            } else {
                PlaylistScreen(
                    playlistId = playlist.id,
                    galleryEnabled = playlist.galleryEnabled,
                    onBackClick = { navigator.goBack() },
                    onArtistClick = { artistId -> navigator.navigate(Screen.Artist(artistId)) },
                    onAlbumClick = { albumId -> navigator.navigate(Screen.Album(albumId)) },
                )
            }
        }

        entry<Screen.Podcast>(metadata = navTabMetadata) { podcast ->
            PodcastScreen(
                podcastId = podcast.id,
                onNavigateBack = { navigator.goBack() },
            )
        }

        entry<Screen.AutoPlaylist>(metadata = navTabMetadata) { autoPlaylist ->
            AutoPlaylistScreen(
                type = autoPlaylist.type,
                onBackClick = { navigator.goBack() },
            )
        }

        entry<Screen.About>(metadata = navTabMetadata) {
            AboutScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Updates>(metadata = navTabMetadata) {
            UpdatesScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.LastFm>(metadata = navTabMetadata) {
            LastFmSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ListenBrainz>(metadata = navTabMetadata) {
            ListenBrainzSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ListenTogether>(metadata = navTabMetadata) {
            ListenTogetherScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToSettings = { navigator.navigate(Screen.ListenTogetherSettings) },
            )
        }

        entry<Screen.ListenTogetherSettings>(metadata = navTabMetadata) {
            ListenTogetherSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToServer = { navigator.navigate(Screen.ListenTogetherServer) },
                onNavigateToBlockedUsers = { navigator.navigate(Screen.ListenTogetherBlockedUsers) },
                onNavigateToLogs = { navigator.navigate(Screen.ListenTogetherLogs) },
            )
        }

        entry<Screen.ListenTogetherServer>(metadata = navTabMetadata) {
            ListenTogetherServerScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ListenTogetherBlockedUsers>(metadata = navTabMetadata) {
            ListenTogetherBlockedUsersScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ListenTogetherLogs>(metadata = navTabMetadata) {
            ListenTogetherLogsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ContentFilters>(metadata = navTabMetadata) {
            ContentFiltersScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.BackupRestore>(metadata = navTabMetadata) {
            BackupRestoreScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Fonts>(metadata = navTabMetadata) {
            FontsSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.PlayerStyle>(metadata = navTabMetadata) {
            PlayerStyleScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.PlayerArtwork>(metadata = navTabMetadata) {
            PlayerArtworkSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.MiniPlayerStyle>(metadata = navTabMetadata) {
            MiniPlayerStyleSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.AndroidAuto>(metadata = navTabMetadata) {
            AndroidAutoScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Settings>(metadata = navTabMetadata) {
            SettingsScreen(
                onNavigateBack = {
                    val target = resolveAndPersistStartupScreen()
                    navigator.state.startRoute = target
                    navigator.goBack()
                    if (!navigator.state.topLevelRoute.isVisibleNavigationScreen()) navigator.navigate(target)
                },
                onNavigateToAppearance = { navigator.navigate(Screen.Appearance) },
                onNavigateToAndroidAuto = { navigator.navigate(Screen.AndroidAuto) },
                onNavigateToPlayerAudio = { navigator.navigate(Screen.PlayerAudio) },
                onNavigateToContentFilters = { navigator.navigate(Screen.ContentFilters) },
                onNavigateToLyrics = { navigator.navigate(Screen.Lyrics) },
                onNavigateToPrivacy = { navigator.navigate(Screen.Privacy) },
                onNavigateToStorage = { navigator.navigate(Screen.Storage) },
                onNavigateToBackupRestore = { navigator.navigate(Screen.BackupRestore) },
                onNavigateToUpdates = { navigator.navigate(Screen.Updates) },
                onNavigateToAbout = { navigator.navigate(Screen.About) },
                onNavigateToIntegrations = { navigator.navigate(Screen.Integrations) },
                onNavigateToDiscord = { navigator.navigate(Screen.Discord) },
                onNavigateToLastFm = { navigator.navigate(Screen.LastFm) },
                onNavigateToListenTogether = { navigator.navigate(Screen.ListenTogetherSettings) },
                onNavigateToFonts = { navigator.navigate(Screen.Fonts) },
                onNavigateToPlayerStyle = { navigator.navigate(Screen.PlayerStyle) },
                onNavigateToPlayerArtwork = { navigator.navigate(Screen.PlayerArtwork) },
                onNavigateToMiniPlayerStyle = { navigator.navigate(Screen.MiniPlayerStyle) },
                onNavigateToHiddenPlaylists = { navigator.navigate(Screen.HiddenPlaylists) },
                onNavigateToBlockedSongs = { navigator.navigate(Screen.BlockedSongs) },
                onNavigateToBlockedArtists = { navigator.navigate(Screen.BlockedArtists) },
                onNavigateToLyricsSource = { navigator.navigate(Screen.LyricsSource) },
                onNavigateToLyricsAiTranslation = { navigator.navigate(Screen.LyricsAiTranslation) },
                onNavigateToLyricsRomanization = { navigator.navigate(Screen.LyricsRomanization) },
                onNavigateToDevtools = { navigator.navigate(Screen.Devtools) },
            )
        }

        entry<Screen.Account>(
            metadata =
                DialogSceneStrategy.dialog(
                    DialogProperties(
                        usePlatformDefaultWidth = false,
                        dismissOnClickOutside = true,
                    ),
                ),
        ) {
            val isLoggedIn = authManager.isLoggedIn
            AccountPanel(
                isLoggedIn = isLoggedIn,
                onDismiss = { navigator.goBack() },
                onNavigateToLogin = { navigator.navigate(Screen.Login) },
                onNavigateToTokenLogin = { navigator.navigate(Screen.TokenLogin) },
                onNavigateToSwitchChannel = { navigator.navigate(Screen.SwitchChannel) },
                onNavigateToSettings = { navigator.navigate(Screen.Settings) },
                onNavigateToIntegrations = { navigator.navigate(Screen.Integrations) },
                onLogout = {
                    scope.launch {
                        authManager.clearAllCredentials()
                        context.packageManager
                            .getLaunchIntentForPackage(context.packageName)
                            ?.apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }?.let(context::startActivitySafely)
                    }
                },
            )
        }

        entry<Screen.Statistics>(metadata = navTabMetadata) {
            StatsScreen(
                onNavigateBack = { navigator.goBack() },
                onOpenDetail = { detail, period -> navigator.navigate(Screen.StatisticsDetail(detail, period)) },
            )
        }

        entry<Screen.StatisticsDetail>(metadata = navTabMetadata) { detail ->
            StatsDetailScreen(
                detail = detail.detail,
                period = detail.period,
                onNavigateBack = { navigator.goBack() },
            )
        }

        entry<Screen.Appearance>(metadata = navTabMetadata) {
            AppearanceSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToFonts = { navigator.navigate(Screen.Fonts) },
                onNavigateToPlayerStyle = { navigator.navigate(Screen.PlayerStyle) },
                onNavigateToPlayerArtwork = { navigator.navigate(Screen.PlayerArtwork) },
                onNavigateToMiniPlayerStyle = { navigator.navigate(Screen.MiniPlayerStyle) },
            )
        }

        entry<Screen.PlayerAudio>(metadata = navTabMetadata) {
            PlayerSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Devtools>(metadata = navTabMetadata) {
            DevtoolsSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToPlaybackBenchmark = { navigator.navigate(Screen.PlaybackBenchmark) },
            )
        }
        entry<Screen.PlaybackBenchmark>(metadata = navTabMetadata) {
            PlaybackBenchmarkSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Privacy>(metadata = navTabMetadata) {
            PrivacySettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToHiddenPlaylists = { navigator.navigate(Screen.HiddenPlaylists) },
                onNavigateToBlockedSongs = { navigator.navigate(Screen.BlockedSongs) },
                onNavigateToBlockedArtists = { navigator.navigate(Screen.BlockedArtists) },
            )
        }

        entry<Screen.HiddenPlaylists>(metadata = navTabMetadata) {
            HiddenPlaylistsSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.BlockedSongs>(metadata = navTabMetadata) {
            BlockedSongsSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.BlockedArtists>(metadata = navTabMetadata) {
            BlockedArtistsSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Storage>(metadata = navTabMetadata) {
            StorageSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Lyrics>(metadata = navTabMetadata) {
            LyricsSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToLyricsSource = { navigator.navigate(Screen.LyricsSource) },
                onNavigateToLyricsAiTranslation = { navigator.navigate(Screen.LyricsAiTranslation) },
                onNavigateToLyricsRomanization = { navigator.navigate(Screen.LyricsRomanization) },
            )
        }

        entry<Screen.LyricsSource>(metadata = navTabMetadata) {
            LyricsSourcePreferencesScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.LyricsAiTranslation>(metadata = navTabMetadata) {
            LyricsAiTranslationSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.LyricsRomanization>(metadata = navTabMetadata) {
            LyricsRomanizationSettingsScreen(onNavigateBack = { navigator.goBack() })
        }
    }

fun String.isLikedMusicPlaylistId(): Boolean =
    this == "LM" ||
        this == "VLLM" ||
        startsWith("LM:")
