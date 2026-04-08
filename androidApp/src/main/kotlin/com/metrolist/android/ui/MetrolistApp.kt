package com.metrolist.android.ui

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import androidx.navigation.compose.rememberNavController
import com.metrolist.android.auth.AuthManager
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.ui.components.MiniPlayer
import com.metrolist.music.ui.player.PlayerScreen
import com.metrolist.music.ui.theme.MetrolistTheme
import com.metrolist.music.viewmodels.PlaybackViewModel
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlinx.coroutines.launch
import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.QualifierValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetrolistApp() {
    val darkTheme = isSystemInDarkTheme()
    val dynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val authManager = AuthManager(context)

    LaunchedEffect(Unit) {
        authManager.restoreSession()
    }

    MetrolistTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
    ) {
        val navController = rememberNavController()
        val playbackViewModel: PlaybackViewModel = koinViewModel()
        val playerConnection = playbackViewModel.playerConnection

        val accountName by authManager.accountName.collectAsState(initial = "")
        val accountThumbnail by authManager.accountThumbnail.collectAsState(initial = "")
        val isLoggedIn by authManager.isLoggedIn.collectAsState(initial = false)
        var showAccountPanel by remember { mutableStateOf(false) }

        val currentSong by playerConnection.currentSong.collectAsState(initial = null)
        val hasMedia = currentSong != null
        var isPlayerExpanded by remember { mutableStateOf(false) }

        val coroutineScope = rememberCoroutineScope()

        CompositionLocalProvider(
            LocalPlayerConnection provides playerConnection,
        ) {
            Scaffold(
                bottomBar = {
                    Column {
                        AnimatedVisibility(
                            visible = hasMedia && !isPlayerExpanded,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it },
                        ) {
                            MiniPlayer(
                                playerConnection = playerConnection,
                                onExpand = { isPlayerExpanded = true },
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        BottomBar(navController)
                    }
                },
            ) { paddingValues ->
                MetrolistNavHost(
                    navController = navController,
                    modifier =
                        Modifier.padding(
                            start =
                                paddingValues.calculateStartPadding(
                                    LocalLayoutDirection.current,
                                ),
                            end =
                                paddingValues.calculateEndPadding(
                                    LocalLayoutDirection.current,
                                ),
                            /* TODO: somehow fix the random space that keeps leaking outside of the navbar */
                            bottom = paddingValues.calculateBottomPadding(),
                        ),
                    playerConnection = playerConnection,
                    accountName = accountName,
                    accountThumbnail = accountThumbnail,
                    onToggleAccountPanel = { showAccountPanel = !showAccountPanel },
                )
            }

            AnimatedVisibility(
                visible = isPlayerExpanded,
                enter = fadeIn(animationSpec = tween(300)),
                exit = fadeOut(animationSpec = tween(300)),
            ) {
                PlayerScreen(
                    viewModel = koinViewModel(),
                    onClose = { isPlayerExpanded = false },
                )
            }

            if (showAccountPanel) {
                AccountPanel(
                    accountName = accountName,
                    accountImageUrl = accountThumbnail.takeIf { it.isNotEmpty() },
                    isLoggedIn = isLoggedIn,
                    onDismiss = { showAccountPanel = false },
                    onNavigateToLogin = {
                        showAccountPanel = false
                        navController.navigate("login")
                    },
                    onNavigateToSettings = {
                        showAccountPanel = false
                        navController.navigate(Screen.Settings.route)
                    },
                    onNavigateToIntegrations = {
                        showAccountPanel = false
                        navController.navigate("integrations")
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
