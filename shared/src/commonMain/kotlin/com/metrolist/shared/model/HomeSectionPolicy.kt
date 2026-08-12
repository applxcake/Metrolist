package com.metrolist.shared.model

fun HomeSection.isDesktopHomeDiscoverySection(): Boolean {
    if (!hasTitle || isPersonal || browseId?.startsWith("FEmusic_library") == true) return false
    if (browseId == null && items.all { it is PlaylistItem && it.id.startsWith("VLPL") }) return false
    return true
}
