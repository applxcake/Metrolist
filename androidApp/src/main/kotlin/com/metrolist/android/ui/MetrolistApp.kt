package com.metrolist.android.ui

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy.Companion.listPane
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.NavDisplay.transitionSpec
import com.metrolist.android.auth.AuthManager
import com.metrolist.music.constants.MiniPlayerBottomSpacing
import com.metrolist.music.constants.NavigationBarHeight
import com.metrolist.music.constants.getPreferences
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.ui.components.MiniPlayer
import com.metrolist.music.ui.home.HomeScreen
import com.metrolist.music.ui.player.PlayerScreen
import com.metrolist.music.ui.screens.AccountScreen
import com.metrolist.music.ui.screens.HistoryScreen
import com.metrolist.music.ui.screens.IntegrationsScreen
import com.metrolist.music.ui.screens.SearchScreen
import com.metrolist.music.ui.screens.SettingsScreen
import com.metrolist.music.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.music.ui.screens.settings.DiscordSettingsScreen
import com.metrolist.music.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.music.ui.theme.DefaultThemeColor
import com.metrolist.music.ui.theme.MetrolistTheme
import com.metrolist.music.viewmodels.PlaybackViewModel
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.state.GlobalYouTube
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MetrolistApp() {
    val darkTheme = isSystemInDarkTheme()
    val dynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val authManager = remember { AuthManager(context) }
    val prefs = getPreferences()

    val pureBlack by prefs.pureBlack
    val dynamicThemeEnabled by prefs.dynamicTheme

    LaunchedEffect(Unit) {
        authManager.restoreSession()
    }

    GlobalYouTube.updateLocale(
        YouTubeLocale(
            gl = prefs.contentCountry.value,
            hl = prefs.contentLanguage.value
        )
    )

    GlobalYouTube.updateCookie(prefs.innerTubeCookie.value)

    var hasExtractedThemeColor by remember { mutableStateOf(false) }

    val playbackViewModel: PlaybackViewModel = koinViewModel()
    val extractedSeedColor by playbackViewModel.seedColor.collectAsState()

    val seedColor by animateColorAsState(
        targetValue = if (dynamicThemeEnabled) extractedSeedColor else DefaultThemeColor,
        animationSpec = tween(600),
        label = "seedColor"
    )

    val useSystemDynamicColor = dynamicColor && !dynamicThemeEnabled

    MetrolistTheme(
        darkTheme = darkTheme,
        dynamicColor = !hasExtractedThemeColor && useSystemDynamicColor,
        themeColor = seedColor,
        pureBlack = pureBlack,
    ) {
        val navigationState = rememberNavigationState(
            startRoute = Screen.Home,
            topLevelRoutes = setOf(Screen.Home, Screen.Search, Screen.Library)
        )

        val navigator = remember { Navigator(navigationState) }

        val density = LocalDensity.current
        val playerConnection = playbackViewModel.playerConnection

        val isLoggedIn by authManager.isLoggedIn.collectAsState(initial = false)
        var showAccountPanel by remember { mutableStateOf(false) }

        val currentSong by playerConnection.currentSong.collectAsState(initial = null)
        val hasMedia = currentSong != null
        var isPlayerExpanded by remember { mutableStateOf(false) }

        val coroutineScope = rememberCoroutineScope()

        CompositionLocalProvider(
            LocalPlayerConnection provides playerConnection,
        ) {
            SharedTransitionLayout {
                Scaffold(
                    bottomBar = {
                        BottomBar(navigator, navigationState)
                    },
                ) { paddingValues ->
                    NavDisplay(
                        entries = navigationState.toEntries(
                            getEntryProvider(
                                navigator
                            ) { showAccountPanel = !showAccountPanel }
                        ),
                        onBack = { navigator.goBack() },
                        sceneStrategies = remember { listOf(DialogSceneStrategy()) },
                        modifier = Modifier.padding(
                            start = paddingValues.calculateStartPadding(
                                LocalLayoutDirection.current
                            ),
                            end = paddingValues.calculateEndPadding(
                                LocalLayoutDirection.current
                            ),
                        ),
                        transitionSpec = {
                            ContentTransform(fadeIn(), fadeOut())
                        },
                        popTransitionSpec = {
                            ContentTransform(fadeIn(), fadeOut())
                        },
                        predictivePopTransitionSpec = {
                            ContentTransform(fadeIn(), fadeOut())
                        }
                    )
                }

                Box(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = hasMedia && !isPlayerExpanded,
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = NavigationBarHeight + MiniPlayerBottomSpacing)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        MiniPlayer(
                            playerConnection = playerConnection,
                            onExpand = { isPlayerExpanded = true },
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isPlayerExpanded,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                ) {
                    PlayerScreen(
                        viewModel = koinViewModel(),
                        onClose = { isPlayerExpanded = false },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                    )
                }

                if (showAccountPanel) {
                    AccountPanel(
                        isLoggedIn = isLoggedIn,
                        onDismiss = { showAccountPanel = false },
                        onNavigateToLogin = {
                            showAccountPanel = false
                            navigator.navigate(Screen.Login)
                        },
                        onNavigateToSettings = {
                            showAccountPanel = false
                            navigator.navigate(Screen.Settings)
                        },
                        onNavigateToIntegrations = {
                            showAccountPanel = false
                            navigator.navigate(Screen.Integrations)
                        },
                        onLogout = {
                            showAccountPanel = false
                            coroutineScope.launch {
                                authManager.clearAllCredentials()
                                val intent =
                                    context.packageManager.getLaunchIntentForPackage(context.packageName)
                                intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                context.startActivity(intent)
                                Runtime.getRuntime().exit(0)
                            }
                        },
                    )
                }
            }
        }
    }
}

val navtabMetadata = transitionSpec {
    ContentTransform(fadeIn(), fadeOut())
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun getEntryProvider(
    navigator: Navigator,
    onToggleAccountPanel: () -> Unit
): (NavKey) -> (NavEntry<NavKey>) = entryProvider {
    entry<Screen.Home>(metadata = navtabMetadata) {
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
            onNavigateToAccount = {
                onToggleAccountPanel()
            }
        )
    }

    entry<Screen.Library>(metadata = navtabMetadata) {
        LibraryScreen()
    }

    entry<Screen.Search>(metadata = navtabMetadata) {
        SearchScreen(navigator)
    }

    entry<Screen.History>(metadata = navtabMetadata) {
        HistoryScreen(onNavigateBack = { navigator.goBack() })
    }

    entry<Screen.Login>(metadata = navtabMetadata) {
        LoginScreen(onNavigateBack = { navigator.goBack() })
    }

    entry<Screen.Album>(metadata = navtabMetadata) { album ->
        AlbumScreen(
            albumId = album.id,
            onBackClick = { navigator.goBack() }
        )
    }

    entry<Screen.Artist>(metadata = navtabMetadata) { artist ->
        ArtistScreen(
            artistId = artist.id,
            onBackClick = { navigator.goBack() }
        )
    }

    entry<Screen.Integrations>(metadata = navtabMetadata) {
        IntegrationsScreen(
            onNavigateBack = { navigator.goBack() },
            onNavigateToLastFM = { /* TODO: add lastfm support */ },
            onNavigateToDiscord = { navigator.navigate(Screen.Discord) },
            onNavigateToListenTogether = { /* TODO: listen together support */ }
        )
    }

    entry<Screen.Discord>(metadata = navtabMetadata) {
        DiscordSettingsScreen(onNavigateBack = { navigator.goBack() })
    }

    entry<Screen.Playlist>(metadata = navtabMetadata) { playlist ->
        PlaylistScreen(playlist.id)
    }

    entry<Screen.About>(metadata = navtabMetadata) {
        // TODO: add about screen
    }

    // Settings sub-screens
    entry<Screen.Settings>(metadata = listPane("settings")) {
        SettingsScreen(
            onNavigateBack = { navigator.goBack() },
            onNavigateToAppearance = { navigator.navigate(Screen.Appearance) },
            onNavigateToAndroidAuto = { navigator.navigate(Screen.AndroidAuto) },
            onNavigateToPlayerAudio = { navigator.navigate(Screen.PlayerAudio) },
            onNavigateToContentFilters = { navigator.navigate(Screen.ContentFilters) },
            onNavigateToAiTranslation = { navigator.navigate(Screen.AiTranslation) },
            onNavigateToPrivacy = { navigator.navigate(Screen.Privacy) },
            onNavigateToStorage = { navigator.navigate(Screen.Storage) },
            onNavigateToBackupRestore = { navigator.navigate(Screen.BackupRestore) },
            onNavigateToUpdates = { navigator.navigate(Screen.Updates) },
            onNavigateToAbout = { navigator.navigate(Screen.About) },
        )
    }

    entry<Screen.Account>(metadata = navtabMetadata) {
        AccountScreen(
            onNavigateBack = { navigator.goBack() },
            onNavigateToLogin = { navigator.navigate(Screen.Login) }
        )
    }

    entry<Screen.Appearance>(metadata = navtabMetadata) {
        AppearanceSettingsScreen(onNavigateBack = { navigator.goBack() })
    }

    entry<Screen.PlayerAudio>(metadata = navtabMetadata) {
        PlayerSettingsScreen(
            onNavigateBack = { navigator.goBack() },
            onNavigateToPlayerStyle = { /* TODO: add support for this */ }
        )
    }

    entry<Screen.Privacy>(metadata = navtabMetadata) {
        /* TODO: add privacy screen */
    }

    entry<Screen.Storage>(metadata = navtabMetadata) {
        /* TODO: add storage screen */
    }

    entry<Screen.BackupRestore>(metadata = navtabMetadata) {
        /* TODO: backup & restore */
    }

    entry<Screen.AndroidAuto>(metadata = navtabMetadata) {
        /* TODO: android auto */
    }

    entry<Screen.ContentFilters>(metadata = navtabMetadata) {
        /* TODO: content filters */
    }

    entry<Screen.AiTranslation>(metadata = navtabMetadata) {
        /* TODO: ai translation */
    }

    entry<Screen.Updates>(metadata = navtabMetadata) {
        /* TODO: updates */
    }
}