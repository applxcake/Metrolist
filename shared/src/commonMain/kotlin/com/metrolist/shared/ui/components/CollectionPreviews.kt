/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem

/**
 * Albums and playlists the user just tapped, so their screens can draw the known cover and title
 * while the full page loads. Touched only from the UI thread.
 */
object CollectionPreviews {
    private const val CAPACITY = 32
    private val items = LinkedHashMap<String, YTItem>()

    fun record(item: YTItem) {
        if (item !is AlbumItem && item !is PlaylistItem) return
        val key = previewKey(item.id)
        items.remove(key)
        items[key] = item
        if (items.size > CAPACITY) items.remove(items.keys.first())
    }

    fun album(id: String): AlbumItem? = items[previewKey(id)] as? AlbumItem

    fun playlist(id: String): PlaylistItem? = items[previewKey(id)] as? PlaylistItem

    // Browse IDs carry a "VL" prefix that navigation sometimes drops.
    private fun previewKey(id: String) = id.removePrefix("VL")
}
