package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem

fun enqueueOrStartQueue(
    songs: List<SongItem>,
    currentSong: SongItem?,
    preventDuplicates: Boolean,
    startQueue: (List<SongItem>, Boolean) -> Unit,
    enqueue: (List<SongItem>) -> Unit,
) {
    if (songs.isEmpty()) return
    // A dismissed player can retain a selected queue item without a visible current song.
    if (currentSong == null) {
        startQueue(if (preventDuplicates) songs.distinctBy { it.id } else songs, false)
    } else {
        enqueue(songs)
    }
}
