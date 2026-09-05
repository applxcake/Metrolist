package com.metrolist.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.navigation.rememberNavigationState
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.theme.MetrolistTheme
import platform.UIKit.UIViewController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetrolistIOSApp() {
    val navigationState = rememberNavigationState(
        startRoute = Screen.Home,
        topLevelRoutes = setOf(Screen.Home, Screen.Library, Screen.Search),
    )
    val navigator = remember(navigationState) { Navigator(navigationState) }

    CompositionLocalProvider(
        LocalNavigator provides navigator,
    ) {
        MetrolistTheme {
            val currentRoute = navigationState.currentRoute
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = when (currentRoute) {
                                    is Screen.Home -> "Home"
                                    is Screen.Library -> "Library"
                                    is Screen.Search -> "Search"
                                    is Screen.Settings -> "Settings"
                                    else -> "Metrolist"
                                },
                            )
                        },
                    )
                },
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) {
                    when (currentRoute) {
                        is Screen.Home -> HomeContent()
                        else -> {
                            Text(
                                text = "Screen: $currentRoute",
                            )
                        }
                    }
                }
            }
        }
    }
}

fun MainViewController(): UIViewController = ComposeUIViewController {
    MetrolistIOSApp()
}
