package com.metrolist.shared.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.MetrolistAdaptiveScaffold
import com.metrolist.shared.ui.navigation.NavDestination

/**
 * The unified entry point for the Metrolist application UI.
 * This component is shared between Android and Desktop.
 */
@Composable
fun MetrolistSharedApp(
    homeLabel: String = "Home",
    searchLabel: String = "Search",
    libraryLabel: String = "Library",
    settingsLabel: String = "Settings",
) {
    var currentRoute by remember { mutableStateOf("home") }

    val destinations =
        remember(homeLabel, searchLabel, libraryLabel, settingsLabel) {
            listOf(
                NavDestination("home", homeLabel, MetrolistIcons.Outlined.Home, MetrolistIcons.Filled.Home),
                NavDestination("search", searchLabel, MetrolistIcons.Outlined.Search, MetrolistIcons.Filled.Search),
                NavDestination("library", libraryLabel, MetrolistIcons.Outlined.LibraryMusic, MetrolistIcons.Filled.LibraryMusic),
                NavDestination("settings", settingsLabel, MetrolistIcons.Outlined.Settings, MetrolistIcons.Filled.Settings),
            )
        }

    MetrolistAdaptiveScaffold(
        selectedRoute = currentRoute,
        destinations = destinations,
        onRouteSelected = { currentRoute = it },
    ) {
        // Shared Screen Host
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (currentRoute) {
                "home" -> Text("Shared Home Screen Prototype")
                "search" -> Text("Shared Search Screen Prototype")
                "library" -> Text("Shared Library Screen Prototype")
                "settings" -> Text("Shared Settings Screen Prototype")
                else -> Text("Route: $currentRoute")
            }
        }
    }
}
