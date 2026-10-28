package com.metrolist.desktop.ui.screens

import com.metrolist.desktop.history.AlbumStat
import com.metrolist.shared.model.AlbumItem

internal fun statisticsArtistName(id: String): String = id.removePrefix("artist:").substringAfter(':')

internal fun List<AlbumItem>.matchingStatisticsAlbum(album: AlbumStat): AlbumItem? =
    distinctBy(AlbumItem::id).singleOrNull { candidate ->
        candidate.title.trim().equals(album.name.trim(), ignoreCase = true) &&
            candidate.artists
                .joinToString(", ") { it.name }
                .trim()
                .equals(album.artists.trim(), ignoreCase = true)
    }
