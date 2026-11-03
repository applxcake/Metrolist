package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem

// shortcut: queues loaded songs only, add watch playlist continuations when row playback must load the full list.
fun artistShelfQueue(
    song: SongItem,
    sections: Map<String, List<YTItem>>,
): List<SongItem> =
    sections.values
        .firstOrNull { items -> items.any { it is SongItem && it.id == song.id } }
        ?.filterIsInstance<SongItem>()
        ?: listOf(song)
