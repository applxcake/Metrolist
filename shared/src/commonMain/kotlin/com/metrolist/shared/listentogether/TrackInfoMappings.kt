/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem

fun TrackInfo.toSongItem(
    fallbackArtist: String? = null,
    omitNonPositiveDuration: Boolean = false,
): SongItem {
    val durationSeconds = duration / 1000L
    return SongItem(
        id = id,
        title = title,
        thumbnail = thumbnail,
        artists = listOf(ArtistTiny(id = null, name = artist.ifBlank { fallbackArtist ?: artist })),
        album = album?.let { AlbumTiny(id = null, name = it) },
        duration = durationSeconds.takeUnless { omitNonPositiveDuration && it <= 0L },
    )
}
