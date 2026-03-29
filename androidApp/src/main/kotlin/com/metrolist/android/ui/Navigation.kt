package com.metrolist.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.home.HomeScreen
import com.metrolist.music.ui.screens.*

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
) {
    NavHost(navController, startDestination = Screen.Home.route, modifier = modifier) {
        composable(Screen.Home.route) {
            HomeScreen(
                onNavigateToAlbum = { albumId ->
                    // TODO: Navigate to album
                },
                onNavigateToArtist = { artistId ->
                    // TODO: Navigate to artist
                },
                onNavigateToPlaylist = { playlistId ->
                    navController.navigate("playlist/$playlistId")
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
            )
        }
        composable(Screen.Library.route) { LibraryScreen() }
        composable(Screen.Search.route) { SearchScreen() }
        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateToHistory = { navController.navigate("history") },
                onNavigateToAccount = { navController.navigate("account") }
            )
        }

        // History screen
        composable("history") {
            HistoryScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Account screen
        composable("account") {
            AccountScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToLogin = { navController.navigate("login") }
            )
        }

        // Login screen
        composable("login") {
            LoginScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Playlist screen with argument
        composable(
            route = "playlist/{playlistId}",
            arguments =
                listOf(
                    navArgument("playlistId") { type = NavType.StringType },
                ),
        ) { backStackEntry ->
            PlaylistScreen(
                onBackClick = { navController.popBackStack() },
            )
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
        enter = fadeIn() + slideInVertically { it },
        exit = fadeOut() + slideOutVertically { it },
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
