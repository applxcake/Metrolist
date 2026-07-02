package com.metrolist.android.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.screens.AlbumScreen
import com.metrolist.android.ui.screens.PlaylistScreen
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.TokenLoginScreen
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.android.constants.MiniPlayerBottomSpacing
import com.metrolist.android.constants.MiniPlayerHeight
import com.metrolist.android.constants.NavigationBarAnimationSpec
import com.metrolist.android.constants.NavigationBarHeight
import com.metrolist.android.constants.SlimNavBarHeight
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.LocalChangelogState
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.BottomSheet
import com.metrolist.android.ui.component.BottomSheetMenu
import com.metrolist.android.ui.component.LocalMenuState
import com.metrolist.android.ui.component.MenuState
import com.metrolist.android.ui.component.dismissedAnchor
import com.metrolist.android.ui.component.rememberBottomSheetState
import com.metrolist.android.ui.components.AccountPanel
import com.metrolist.android.ui.components.MiniPlayer
import com.metrolist.android.ui.player.PlayerScreen
import com.metrolist.android.ui.screens.ArtistScreen
import com.metrolist.android.ui.screens.BrowseScreen
import com.metrolist.android.ui.screens.HistoryScreen
import com.metrolist.android.ui.screens.HomeSectionScreen
import com.metrolist.android.ui.screens.HomeScreen
import com.metrolist.android.ui.screens.IntegrationsScreen
import com.metrolist.android.ui.screens.AutoPlaylistScreen
import com.metrolist.android.ui.screens.SearchScreen
import com.metrolist.android.ui.screens.SettingsScreen
import com.metrolist.android.ui.screens.settings.AboutScreen
import com.metrolist.android.ui.screens.settings.AndroidAutoScreen
import com.metrolist.android.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.android.ui.screens.settings.ChangelogScreen
import com.metrolist.android.ui.screens.settings.PlayerStyleScreen
import com.metrolist.android.ui.screens.settings.StyleScreen
import com.metrolist.android.ui.screens.settings.BackupRestoreScreen
import com.metrolist.android.ui.screens.settings.ContentFiltersScreen
import com.metrolist.android.ui.screens.settings.DiscordSettingsScreen
import com.metrolist.android.ui.screens.settings.LastFmSettingsScreen
import com.metrolist.android.ui.screens.settings.ListenTogetherScreen
import com.metrolist.android.ui.screens.settings.LyricsAiTranslationSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsRomanizationSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsSettingsScreen
import com.metrolist.android.ui.screens.settings.LyricsSourcePreferencesScreen
import com.metrolist.android.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.android.ui.screens.settings.PrivacySettingsScreen
import com.metrolist.android.ui.screens.settings.StatsScreen
import com.metrolist.android.ui.screens.settings.StorageSettingsScreen
import com.metrolist.android.ui.screens.settings.UpdatesScreen
import com.metrolist.android.ui.theme.MetrolistTheme
import com.metrolist.android.ui.utils.appBarScrollBehavior
import com.metrolist.android.ui.utils.resetHeightOffset
import com.metrolist.android.viewmodels.PlaybackViewModel
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.state.GlobalYouTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetrolistApp() {
    val hasDynamicColorSdk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val authManager = remember { AuthManager() }

    val themeMode = Settings.shared.themeMode
    val pureBlack = Settings.shared.pureBlack
    val dynamicThemeEnabled = Settings.shared.dynamicTheme

    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.PURE_BLACK -> true
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }

    LaunchedEffect(Unit) {
        authManager.restoreSession()
    }

    GlobalYouTube.updateLocale(
        YouTubeLocale(
            gl = Settings.shared.contentCountry,
            hl = Settings.shared.contentLanguage,
        ),
    )

    GlobalYouTube.updateCookie(Settings.shared.innerTubeCookie)

    val playbackViewModel: PlaybackViewModel = koinViewModel()
    val extractedSeedColor by playbackViewModel.seedColor.collectAsState()

    val animatedSeedColor by animateColorAsState(
        targetValue = extractedSeedColor,
        animationSpec = tween(600),
        label = "seedColor",
    )

    // dynamicTheme ON → use purple default, shift with album art
    // dynamicTheme OFF → use Android Material You system dynamic colors
    val useSystemDynamicColor = hasDynamicColorSdk && !dynamicThemeEnabled

    MetrolistTheme(
        darkTheme = darkTheme,
        dynamicColor = useSystemDynamicColor,
        themeColor = animatedSeedColor,
        pureBlack = pureBlack,
    ) {
        val topLevelRoutes = remember { setOf(Screen.Home, Screen.Search, Screen.Library) }
        val navigationState =
            rememberNavigationState(
                startRoute = Screen.Home,
                topLevelRoutes = topLevelRoutes,
            )

        val navigator = remember { Navigator(navigationState) }

        val showChangelog = remember { mutableStateOf(false) }

        val playerConnection = playbackViewModel.playerConnection
        val listenTogetherManager = remember { com.metrolist.android.listentogether.AndroidListenTogetherManager }

        LaunchedEffect(playerConnection) {
            listenTogetherManager.initialize(context, playerConnection)
        }

        val currentSong by playerConnection.currentSong.collectAsState(initial = null)
        val hasMedia = currentSong != null

        val currentRoute = navigationState.backStacks[navigationState.topLevelRoute]?.last()
        val shouldShowNavigationBar = currentRoute in topLevelRoutes || currentRoute == Screen.Account
        val hideMiniPlayer = currentRoute?.shouldHideMiniPlayerOverlay() == true

        val topLevelScreens = remember { setOf(Screen.Home, Screen.Library) }
        val shouldShowTopBar =
            navigationState.topLevelRoute in topLevelScreens && (currentRoute in topLevelScreens || currentRoute == Screen.Account)

        val topAppBarScrollBehavior = appBarScrollBehavior()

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
            targetValue = if (shouldShowNavigationBar) navigationBarContentHeight else 0.dp,
            animationSpec = NavigationBarAnimationSpec,
            label = "navBarHeight",
        )

        val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val navPadding = if (shouldShowNavigationBar) navigationBarContentHeight else 0.dp

        // Ensure enough space below the mini player for the swipe-down dismiss gesture,
        // even when the navigation bar is hidden (e.g. settings screens).
        val miniPlayerGestureClearance = 56.dp
        val miniPlayerBottomOffset = maxOf(
            navigationBarBottomPadding + navPadding + MiniPlayerBottomSpacing,
            miniPlayerGestureClearance,
        )
        val miniPlayerCollapsedBound =
            if (!hasMedia || hideMiniPlayer) {
                0.dp
            } else {
                MiniPlayerHeight + miniPlayerBottomOffset
            }

        val miniPlayerContentInset =
            if (hasMedia && !hideMiniPlayer) {
                MiniPlayerHeight + MiniPlayerBottomSpacing
            } else {
                0.dp
            }

        val coroutineScope = rememberCoroutineScope()
        val routeIndexMap = remember {
            mapOf(
                Screen.Home to 0,
                Screen.Search to 1,
                Screen.Library to 2,
            )
        }
        val quickSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        val quickEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

        CompositionLocalProvider(
            LocalPlayerConnection provides playerConnection,
            LocalListenTogetherManager provides listenTogetherManager,
            LocalMiniPlayerBottomInset provides miniPlayerContentInset,
            LocalShowIconContainer provides !dynamicThemeEnabled,
            LocalChangelogState provides showChangelog,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val maxHeight = this.maxHeight

                val playerBottomSheetState =
                    rememberBottomSheetState(
                        dismissedBound = 0.dp,
                        collapsedBound = miniPlayerCollapsedBound,
                        expandedBound = maxHeight,
                        initialAnchor = dismissedAnchor,
                    )

                LaunchedEffect(Unit) {
                    navigationState.topLevelRoute = Screen.Home
                    playerBottomSheetState.snapTo(0.dp)
                }

                // When the collapsed bound changes (e.g. rotation changes insets),
                // snap to the new bound immediately to avoid a frame where
                // isCollapsed is false (old value ≠ new bound), which would
                // briefly reveal the player screen.
                LaunchedEffect(miniPlayerCollapsedBound) {
                    if (hasMedia && !hideMiniPlayer && !playerBottomSheetState.isExpanded) {
                        playerBottomSheetState.snapTo(miniPlayerCollapsedBound)
                    }
                }

                LaunchedEffect(hasMedia, hideMiniPlayer) {
                    when {
                        !hasMedia -> playerBottomSheetState.dismiss()
                        hasMedia && hideMiniPlayer -> {
                            if (!playerBottomSheetState.isExpanded) {
                                playerBottomSheetState.snapTo(0.dp)
                            }
                        }

                        else -> {
                            if (hasMedia && !playerBottomSheetState.isExpanded) {
                                playerBottomSheetState.collapseSoft()
                            }
                        }
                    }
                }

                Scaffold(
                    contentWindowInsets = WindowInsets(0),
                    topBar = {
                        AnimatedVisibility(
                            visible = shouldShowTopBar,
                            enter = fadeIn(animationSpec = tween(durationMillis = 300)),
                            exit = fadeOut(animationSpec = tween(durationMillis = 200)),
                        ) {
                            val accountName = authManager.accountName
                            val accountThumbnail = authManager.accountThumbnail

                            TopAppBar(
                                title = {
                                    val showGreeting = Settings.shared.showHomeGreeting && navigationState.topLevelRoute == Screen.Home
                                    if (showGreeting) {
                                        Column {
                                            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                                            val greetingText = when (hour) {
                                                in 5..11 -> "Good morning"
                                                in 12..17 -> "Good afternoon"
                                                else -> "Good evening"
                                            }
                                            Text(
                                                text = greetingText,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (accountName.isNotEmpty()) {
                                                Text(
                                                    text = accountName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = when (navigationState.topLevelRoute) {
                                                Screen.Home -> "Home"
                                                Screen.Library -> "Library"
                                                else -> ""
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(onClick = { navigator.navigate(Screen.History) }) {
                                        Icon(
                                            MetrolistIcons.Filled.History,
                                            contentDescription = "History",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    IconButton(onClick = { navigator.navigate(Screen.Statistics) }) {
                                        Icon(
                                            MetrolistIcons.Filled.Whatshot,
                                            contentDescription = "Statistics",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    IconButton(onClick = { navigator.navigate(Screen.ListenTogether) }) {
                                        Icon(
                                            MetrolistIcons.Outlined.Group,
                                            contentDescription = "Listen Together",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    IconButton(onClick = { navigator.navigate(Screen.Account) }) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (accountName.isNotEmpty()) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (accountName.isNotEmpty() && accountThumbnail.isNotEmpty()) {
                                                AsyncImage(
                                                    url = accountThumbnail,
                                                    contentDescription = "Profile",
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(
                                                    MetrolistIcons.Outlined.AccountCircle,
                                                    contentDescription = "Profile",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                    }
                                },
                                scrollBehavior = topAppBarScrollBehavior,
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                    scrolledContainerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                windowInsets = TopAppBarDefaults.windowInsets,
                            )
                        }
                    },
                    modifier = Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection)
                ) { paddingValues ->
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = paddingValues.calculateBottomPadding())
                        ) {
                            NavDisplay(
                                entries =
                                    navigationState.toEntries(
                                        getEntryProvider(
                                            navigator,
                                            authManager,
                                            context,
                                            coroutineScope,
                                        ),
                                    ),
                                onBack = { navigator.goBack() },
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

                        if (showChangelog.value) {
                            ChangelogScreen(onDismiss = { showChangelog.value = false })
                        }

                        BottomBar(
                            navigator = navigator,
                            navigationState = navigationState,
                            playerBottomSheetState = playerBottomSheetState,
                            navigationBarHeight = navigationBarHeight,
                            navigationBarContentHeight = navigationBarContentHeight,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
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
                    collapsedContent = {
                        if (hasMedia && !hideMiniPlayer) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .padding(bottom = miniPlayerBottomOffset),
                            ) {
                                MiniPlayer(
                                    onExpand = { playerBottomSheetState.expandSoft() },
                                    onDismiss = { playerConnection.stop() },
                                    modifier = Modifier.align(Alignment.TopCenter),
                                    bottomSheetState = playerBottomSheetState,
                                    bottomOffset = miniPlayerBottomOffset,
                                )
                            }
                        }
                    },
                ) {
                    PlayerScreen(
                        bottomSheetState = playerBottomSheetState,
                        onClose = { playerBottomSheetState.collapseSoft() },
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

                    // BottomSheetMenu for lyrics overflow and other menus
                    val menuState = remember { MenuState() }
                    CompositionLocalProvider(LocalMenuState provides menuState) {
                        BottomSheetMenu(state = menuState)
                    }
                }
            }
        }
    }
}

val navTabMetadata = emptyMap<String, Any>()

fun getEntryProvider(
    navigator: Navigator,
    authManager: AuthManager,
    context: Context,
    coroutineScope: CoroutineScope,
): (NavKey) -> (NavEntry<NavKey>) =
    entryProvider {
        entry<Screen.Home>(metadata = navTabMetadata) {
            HomeScreen(
                onNavigateToAlbum = { albumId ->
                    navigator.navigate(Screen.Album(albumId))
                },
                onNavigateToArtist = { artistId ->
                    navigator.navigate(Screen.Artist(artistId))
                },
                onNavigateToPlaylist = { playlistId ->
                    navigator.navigate(Screen.Playlist(playlistId))
                },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
                onNavigateToHomeSection = { key, title ->
                    navigator.navigate(Screen.HomeSection(key, title))
                },
            )
        }

        entry<Screen.HomeSection>(metadata = navTabMetadata) { section ->
            HomeSectionScreen(
                sectionKey = section.key,
                title = section.title,
                onBackClick = { navigator.goBack() },
                onNavigateToAlbum = { albumId ->
                    navigator.navigate(Screen.Album(albumId))
                },
                onNavigateToArtist = { artistId ->
                    navigator.navigate(Screen.Artist(artistId))
                },
                onNavigateToPlaylist = { playlistId ->
                    navigator.navigate(Screen.Playlist(playlistId))
                },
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
                onNavigateToAlbum = { albumId ->
                    navigator.navigate(Screen.Album(albumId))
                },
                onNavigateToArtist = { artistId ->
                    navigator.navigate(Screen.Artist(artistId))
                },
                onNavigateToPlaylist = { playlistId ->
                    navigator.navigate(Screen.Playlist(playlistId))
                },
                onNavigateToBrowse = { browseId, params, title ->
                    navigator.navigate(Screen.Browse(browseId, params, title))
                },
            )
        }

        entry<Screen.Library>(metadata = navTabMetadata) {
            LibraryScreen(
                onNavigateToAlbum = { albumId ->
                    navigator.navigate(Screen.Album(albumId))
                },
                onNavigateToArtist = { artistId ->
                    navigator.navigate(Screen.Artist(artistId))
                },
                onNavigateToPlaylist = { playlistId ->
                    navigator.navigate(Screen.Playlist(playlistId))
                },
                onNavigateToAutoPlaylist = { type ->
                    navigator.navigate(Screen.AutoPlaylist(type))
                },
            )
        }

        entry<Screen.Search>(metadata = navTabMetadata) {
            SearchScreen(navigator)
        }

        entry<Screen.History>(metadata = navTabMetadata) {
            HistoryScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Login>(metadata = navTabMetadata) {
            LoginScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.TokenLogin>(metadata = navTabMetadata) {
            TokenLoginScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Album>(metadata = navTabMetadata) { album ->
            AlbumScreen(
                albumId = album.id,
                initialGallery = album.gallery,
                onBackClick = { navigator.goBack() },
                onArtistClick = { artistId ->
                    navigator.navigate(Screen.Artist(artistId))
                },
                onAlbumClick = { newAlbumId ->
                    navigator.navigate(Screen.Album(newAlbumId))
                }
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
                    navigator.navigate(Screen.Playlist(playlistId))
                },
                onNavigateToArtist = { artistId ->
                    navigator.navigate(Screen.Artist(artistId))
                },
            )
        }

        entry<Screen.Integrations>(metadata = navTabMetadata) {
            IntegrationsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToLastFM = { navigator.navigate(Screen.LastFm) },
                onNavigateToDiscord = { navigator.navigate(Screen.Discord) },
                onNavigateToListenTogether = { navigator.navigate(Screen.ListenTogether) },
            )
        }

        entry<Screen.Discord>(metadata = navTabMetadata) {
            DiscordSettingsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Playlist>(metadata = navTabMetadata) { playlist ->
            PlaylistScreen(
                playlistId = playlist.id,
                onBackClick = { navigator.goBack() },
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

        entry<Screen.ListenTogether>(metadata = navTabMetadata) {
            ListenTogetherScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.ContentFilters>(metadata = navTabMetadata) {
            ContentFiltersScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.BackupRestore>(metadata = navTabMetadata) {
            BackupRestoreScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Style>(metadata = navTabMetadata) {
            StyleScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.PlayerStyle>(metadata = navTabMetadata) {
            PlayerStyleScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.AndroidAuto>(metadata = navTabMetadata) {
            AndroidAutoScreen(onNavigateBack = { navigator.goBack() })
        }

        // Settings sub-screens
         entry<Screen.Settings>(metadata = navTabMetadata) {
             SettingsScreen(
                 onNavigateBack = { navigator.goBack() },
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
             )
         }

        entry<Screen.Account>(
            metadata = DialogSceneStrategy.dialog(
                DialogProperties(
                    usePlatformDefaultWidth = false,
                    dismissOnClickOutside = true,
                )
            )
        ) {
            val isLoggedIn = authManager.isLoggedIn
            AccountPanel(
                isLoggedIn = isLoggedIn,
                onDismiss = { navigator.goBack() },
                onNavigateToLogin = {
                    navigator.navigate(Screen.Login)
                },
                onNavigateToTokenLogin = {
                    navigator.navigate(Screen.TokenLogin)
                },
                onNavigateToSettings = {
                    navigator.navigate(Screen.Settings)
                },
                onNavigateToIntegrations = {
                    navigator.navigate(Screen.Integrations)
                },
                onLogout = {
                    coroutineScope.launch {
                        authManager.clearAllCredentials()
                        context.startActivity(
                            context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }
                        )
                    }
                },
            )
        }

        entry<Screen.Statistics>(metadata = navTabMetadata) {
            StatsScreen(onNavigateBack = { navigator.goBack() })
        }

        entry<Screen.Appearance>(metadata = navTabMetadata) {
            AppearanceSettingsScreen(
                onNavigateBack = { navigator.goBack() },
                onNavigateToStyle = { navigator.navigate(Screen.Style) },
                onNavigateToPlayerStyle = { navigator.navigate(Screen.PlayerStyle) },
            )
        }

        entry<Screen.PlayerAudio>(metadata = navTabMetadata) {
            PlayerSettingsScreen(
                onNavigateBack = { navigator.goBack() },
            )
        }

        entry<Screen.Privacy>(metadata = navTabMetadata) {
            PrivacySettingsScreen(onNavigateBack = { navigator.goBack() })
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
