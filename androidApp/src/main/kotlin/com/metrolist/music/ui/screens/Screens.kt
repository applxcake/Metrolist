/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.music.R

@Immutable
sealed class Screens(
    @param:StringRes val titleId: Int,
    val iconIdInactive: ImageVector,
    val iconIdActive: ImageVector,
    val route: String,
) {
    object Home : Screens(
        titleId = R.string.home,
        iconIdInactive = Icons.Outlined.Home,
        iconIdActive = Icons.Filled.Home,
        route = "home",
    )

    object Search : Screens(
        titleId = R.string.search,
        iconIdInactive = Icons.Outlined.Search,
        iconIdActive = Icons.Filled.Search,
        route = "search_input",
    )

    object ListenTogether : Screens(
        titleId = R.string.together,
        iconIdInactive = Icons.Outlined.Group,
        iconIdActive = Icons.Filled.Group,
        route = "listen_together",
    )

    object Library : Screens(
        titleId = R.string.filter_library,
        iconIdInactive = Icons.Outlined.LibraryMusic,
        iconIdActive = Icons.Filled.LibraryMusic,
        route = "library",
    )

    companion object {
        val MainScreens = listOf(Home, Search, ListenTogether, Library)
    }
}
