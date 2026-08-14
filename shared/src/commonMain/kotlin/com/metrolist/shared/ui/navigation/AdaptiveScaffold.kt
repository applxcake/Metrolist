package com.metrolist.shared.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * A shared adaptive scaffold that automatically switches between NavigationBar,
 * NavigationRail, and PermanentNavigationDrawer based on the window size.
 */
@Composable
fun MetrolistAdaptiveScaffold(
    selectedRoute: String,
    destinations: List<NavDestination>,
    onRouteSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth

        when {
            width < 600.dp -> {
                // Mobile: Bottom Navigation Bar
                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            destinations.filter { it.isTopLevel }.forEach { dest ->
                                NavigationBarItem(
                                    selected = selectedRoute == dest.route,
                                    onClick = { onRouteSelected(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedRoute == dest.route) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        content()
                    }
                }
            }

            width < 1200.dp -> {
                // Tablet/Foldable: Navigation Rail
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        destinations.filter { it.isTopLevel }.forEach { dest ->
                            NavigationRailItem(
                                selected = selectedRoute == dest.route,
                                onClick = { onRouteSelected(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedRoute == dest.route) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        content()
                    }
                }
            }

            else -> {
                // Desktop/Large Tablet: Permanent Navigation Drawer
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet {
                            destinations.filter { it.isTopLevel }.forEach { dest ->
                                NavigationDrawerItem(
                                    selected = selectedRoute == dest.route,
                                    onClick = { onRouteSelected(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedRoute == dest.route) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                )
                            }
                        }
                    },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}
