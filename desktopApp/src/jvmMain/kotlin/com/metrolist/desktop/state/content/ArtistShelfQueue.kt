package com.metrolist.desktop.state.content

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem

internal fun artistShelfQueue(
    song: SongItem,
    sections: Map<String, List<YTItem>>,
): List<SongItem> =
    sections.values
        .firstOrNull { items -> items.any { it === song } }
        ?.filterIsInstance<SongItem>()
        ?.distinctBy { it.id }
        ?: listOf(song)
