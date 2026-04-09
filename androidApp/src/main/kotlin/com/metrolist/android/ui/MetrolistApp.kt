package com.metrolist.android.ui

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import com.metrolist.android.auth.AuthManager
import com.metrolist.music.constants.MiniPlayerBottomSpacing
import com.metrolist.music.constants.NavigationBarHeight
import com.metrolist.music.constants.getPreferences
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.ui.components.MiniPlayer
import com.metrolist.music.ui.player.PlayerScreen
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
        val navController = rememberNavController()
        val playerConnection = playbackViewModel.playerConnection
        val density = LocalDensity.current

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
            SharedTransitionLayout {
                Scaffold(
                    bottomBar = {
                        BottomBar(navController)
                    },
                ) { paddingValues ->
                    MetrolistNavHost(
                        navController = navController,
                        modifier = Modifier.padding(
                            start = paddingValues.calculateStartPadding(
                                LocalLayoutDirection.current
                            ),
                            end = paddingValues.calculateEndPadding(
                                LocalLayoutDirection.current
                            ),
                            bottom = paddingValues.calculateBottomPadding()
                        ),
                        playerConnection = playerConnection,
                        accountName = accountName,
                        accountThumbnail = accountThumbnail,
                        onToggleAccountPanel = { showAccountPanel = !showAccountPanel },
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
                                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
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
