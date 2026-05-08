package com.metrolist.composeApp.state

enum class ThemeMode {
    LIGHT,
    DARK,
    AUTO, // Follows system theme
    PURE_BLACK, // Pure black dark mode
}

enum class AppLayout {
    EXPRESS, // Clean foundation - sidebar + main content + bottom player (default)
    COMFORTABLE, // Expanded sidebar, search at top, no top bar, floating controls
    FOCUSED, // Player in top bar, search in sidebar below player
    DYNAMIC, // Player in top bar, search in top left corner
}

data class NavItem(
    val id: String,
    val label: String,
    val visible: Boolean = true,
)
