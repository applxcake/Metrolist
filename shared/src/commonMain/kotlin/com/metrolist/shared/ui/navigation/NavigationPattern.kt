package com.metrolist.shared.ui.navigation

enum class NavigationPattern {
    ContainerTransform,
    SharedAxisX,
    SharedAxisZ,
    FadeThrough,
    Fade,
}

fun navigationPattern(
    from: Screen,
    to: Screen,
    direction: NavigationDirection,
    topLevelSwitch: Boolean = false,
    hasContainer: Boolean = false,
): NavigationPattern {
    if (topLevelSwitch) return NavigationPattern.FadeThrough
    val child = if (direction == NavigationDirection.BACK) from else to
    if (hasContainer || child.containerSource != null || (child as? Screen.Album)?.artworkSource != null ||
        (from is Screen.Artist && to is Screen.AboutArtist && from.id == to.id) ||
        (from is Screen.AboutArtist && to is Screen.Artist && from.id == to.id)
    ) {
        return NavigationPattern.ContainerTransform
    }
    return when (child) {
        Screen.Login, Screen.TokenLogin, Screen.SwitchChannel -> NavigationPattern.SharedAxisZ
        else -> NavigationPattern.SharedAxisX
    }
}

val Screen.containerSource: String?
    get() =
        when (this) {
            is Screen.Album -> containerSource
            is Screen.Artist -> containerSource
            is Screen.Playlist -> containerSource
            is Screen.Podcast -> containerSource
            is Screen.AutoPlaylist -> containerSource
            else -> null
        }

internal fun Screen.withContainerSource(source: String?): Screen =
    when (this) {
        is Screen.Album -> copy(containerSource = source)
        is Screen.Artist -> copy(containerSource = source)
        is Screen.Playlist -> copy(containerSource = source)
        is Screen.Podcast -> copy(containerSource = source)
        is Screen.AutoPlaylist -> copy(containerSource = source)
        else -> this
    }

internal val Screen.containerDestinationKey: String
    get() =
        when (this) {
            is Screen.Album -> "album:$id"
            is Screen.Artist -> "artist:$id"
            is Screen.Playlist -> "playlist:$id"
            is Screen.Podcast -> "podcast:$id"
            is Screen.AutoPlaylist -> "collection:$type"
            else -> toString()
        }

fun Screen.hasSameDestination(other: Screen): Boolean = withContainerSource(null) == other.withContainerSource(null)
