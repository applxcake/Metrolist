package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem

/** An immutable cursor. Failed requests can retry it without dropping a page. */
@ConsistentCopyVisibility
data class PlaylistPage internal constructor(
    val sections: Map<String, List<YTItem>>,
    internal val pending: List<ContinuationBranch>,
    internal val seen: Set<String>,
    internal val session: InnerTube.SessionSnapshot,
    internal val album: AlbumItem? = null,
) {
    val hasMore: Boolean get() = pending.isNotEmpty()
    val songs: List<SongItem> = sections.playlistSongs()
}

internal fun PlaylistPage.withAlbumMetadata(): PlaylistPage {
    val album = album ?: return this
    var trackNumber = 0
    val total = songs.size.takeUnless { hasMore }
    return copy(
        sections =
            sections.mapValues { (_, items) ->
                items.map { item ->
                    if (item is SongItem) {
                        item.copy(
                            album = AlbumTiny(album.id, album.title),
                            artists = item.artists.ifEmpty { album.artists },
                            thumbnail = item.thumbnail ?: album.thumbnail,
                            year = album.year?.toIntOrNull(),
                            trackNumber = ++trackNumber,
                            totalTrackCount = total,
                        )
                    } else {
                        item
                    }
                }
            },
    )
}

fun shouldLoadPlaylistPage(
    lastVisibleSongIndex: Int,
    loadedSongCount: Int,
): Boolean = loadedSongCount > 0 && lastVisibleSongIndex >= (loadedSongCount - minOf(25, loadedSongCount / 4)).coerceAtLeast(1) - 1
