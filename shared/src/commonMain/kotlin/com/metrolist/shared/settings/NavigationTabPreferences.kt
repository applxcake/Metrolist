package com.metrolist.shared.settings

private val libraryStartupTabs = setOf("SONGS", "ARTISTS", "ALBUMS", "PLAYLISTS")

fun defaultOpenTabRoot(current: String): String =
    when (current) {
        "SEARCH" -> "SEARCH"
        "LIBRARY", in libraryStartupTabs -> "LIBRARY"
        else -> "HOME"
    }

fun normalizeDefaultOpenTab(
    current: String,
    showHome: Boolean,
    showSearch: Boolean,
    showLibrary: Boolean,
): String {
    val currentCategory =
        when (current) {
            "HOME" -> 0
            "SEARCH" -> 1
            in libraryStartupTabs -> 2
            else -> -1
        }
    val visible = listOf(showHome, showSearch, showLibrary)
    if (currentCategory in visible.indices && visible[currentCategory]) return current

    repeat(visible.size) { offset ->
        val index = (currentCategory + offset + 1).mod(visible.size)
        if (visible[index]) {
            return when (index) {
                0 -> "HOME"
                1 -> "SEARCH"
                else -> "SONGS"
            }
        }
    }
    return "MYSTERIOUS"
}

fun Settings.updateDefaultOpenTab(tab: String) {
    if (defaultOpenTab != tab) {
        defaultOpenTab = tab
        libraryFilter = LibraryFilterType.DEFAULT
    }
}
