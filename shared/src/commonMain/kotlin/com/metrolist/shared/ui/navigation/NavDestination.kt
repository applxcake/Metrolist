package com.metrolist.shared.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * A shared navigation destination that can be used across Android and Desktop.
 */
data class NavDestination(
    val route: String,
    val label: String,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector,
    val isTopLevel: Boolean = true,
)
