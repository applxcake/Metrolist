package com.metrolist.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.metrolist.android.auth.AuthManager
import com.metrolist.android.ui.AlbumScreen
import com.metrolist.android.ui.ArtistScreen
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.home.HomeScreen
import com.metrolist.music.ui.screens.*
import com.metrolist.music.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.music.ui.screens.settings.DiscordSettingsScreen
import com.metrolist.music.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.android.ui.PlaylistScreen as RealPlaylistScreen

sealed class Screen(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    object Home : Screen("home", "Home", Icons.Default.Home)

    object Library : Screen("library", "Library", Icons.AutoMirrored.Filled.List)

    object Search : Screen("search", "Search", Icons.Default.Search)

    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun rememberMetrolistNavController() = rememberNavController()

@UnstableApi
@Composable
fun MetrolistNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection? = null,
    accountName: String? = null,
    accountThumbnail: String? = null,
    onToggleAccountPanel: () -> Unit = {}
) {
    NavHost(navController, startDestination = Screen.Home.route, modifier = modifier) {
        composable(
            route = Screen.Home.route,
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            HomeScreen(
                onNavigateToAlbum = { albumId ->
                    navController.navigate("album/$albumId")
                },
                onNavigateToArtist = { artistId ->
                    navController.navigate("artist/$artistId")
                },
                onNavigateToPlaylist = { playlistId ->
                    navController.navigate("playlist/$playlistId")
                },
                onNavigateToAccount = {
                    onToggleAccountPanel()
                },
                onNavigateToPodcast = { podcastId ->
                    navController.navigate("podcast/$podcastId")
                },
                accountName = accountName,
                accountThumbnail = accountThumbnail,
            )
        }
        composable(
            route = Screen.Library.route,
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) { LibraryScreen() }
        composable(
            route = Screen.Search.route,
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) { SearchScreen() }
        composable(
            route = Screen.Settings.route,
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAppearance = { navController.navigate("appearance") },
                onNavigateToAndroidAuto = { navController.navigate("android_auto") },
                onNavigateToPlayerAudio = { navController.navigate("player_audio") },
                onNavigateToContentFilters = { navController.navigate("content_filters") },
                onNavigateToAiTranslation = { navController.navigate("ai_translation") },
                onNavigateToPrivacy = { navController.navigate("privacy") },
                onNavigateToStorage = { navController.navigate("storage") },
                onNavigateToBackupRestore = { navController.navigate("backup_restore") },
                onNavigateToUpdates = { navController.navigate("updates") },
                onNavigateToAbout = { navController.navigate("about") },
            )
        }

        // History screen
        composable(
            route = "history",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            HistoryScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        // Account screen
        composable(
            route = "account",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            AccountScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToLogin = { navController.navigate("login") },
            )
        }

        // Login screen
        composable(
            route = "login",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            LoginScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        // Playlist screen with argument
        composable(
            route = "playlist/{playlistId}",
            arguments =
                listOf(
                    navArgument("playlistId") { type = NavType.StringType },
                ),
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            RealPlaylistScreen(
                onBackClick = { navController.popBackStack() },
            )
        }

        // Album screen
        composable(
            route = "album/{albumId}",
            arguments = listOf(navArgument("albumId") { type = NavType.StringType }),
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getString("albumId") ?: ""
            AlbumScreen(
                albumId = albumId,
                onBackClick = { navController.popBackStack() },
            )
        }

        // Artist screen
        composable(
            route = "artist/{artistId}",
            arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) { backStackEntry ->
            val artistId = backStackEntry.arguments?.getString("artistId") ?: ""
            ArtistScreen(
                artistId = artistId,
                onBackClick = { navController.popBackStack() },
            )
        }

        // Podcast screen (placeholder - PodcastScreen not yet implemented)
        composable(
            route = "podcast/{podcastId}",
            arguments = listOf(navArgument("podcastId") { type = NavType.StringType }),
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) { backStackEntry ->
            val podcastId = backStackEntry.arguments?.getString("podcastId") ?: ""
            // TODO: Create PodcastScreen
            Text("Podcast: $podcastId")
        }

        // Settings sub-screens
        composable(
            route = "privacy",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement PrivacySettingsScreen
        }

        composable(
            route = "storage",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement StorageSettingsScreen
        }

        composable(
            route = "backup_restore",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "appearance",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            AppearanceSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(
            route = "android_auto",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "player_audio",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            PlayerSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPlayerStyle = { /* TODO: Navigate to player style screen */ },
            )
        }

        composable(
            route = "content_filters",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "ai_translation",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "privacy",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "storage",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "backup_restore",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "integrations",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            IntegrationsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToLastFM = { navController.navigate("integrations/lastfm") },
                onNavigateToDiscord = { navController.navigate("integrations/discord") },
                onNavigateToListenTogether = { navController.navigate("integrations/listentogether") },
            )
        }

        composable(
            route = "updates",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement UpdatesSettingsScreen
        }

        composable(
            route = "integrations/lastfm",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "integrations/discord",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            DiscordSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(
            route = "integrations/listentogether",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "updates",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }

        composable(
            route = "about",
            enterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            exitTransition = { fadeOut(tween(90)) },
            popEnterTransition = { fadeIn(tween(220, delayMillis = 90)) },
            popExitTransition = { fadeOut(tween(90)) },
        ) {
            // TODO: Implement
        }
    }
}

@Composable
fun BottomBar(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val items = listOf(Screen.Home, Screen.Search, Screen.Library)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val currentRoute = currentDestination?.route
    val showBottomBar = items.any { it.route == currentRoute }

    AnimatedVisibility(
        visible = showBottomBar,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        NavigationBar {
            items.forEach { screen ->
                NavigationBarItem(
                    icon = { Icon(screen.icon, contentDescription = screen.label) },
                    label = { Text(screen.label) },
                    selected = currentDestination?.route == screen.route,
                    onClick = {
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        }
    }
}
