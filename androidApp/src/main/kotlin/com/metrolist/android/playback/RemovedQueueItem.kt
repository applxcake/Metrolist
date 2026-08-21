package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem

data class RemovedQueueItem(
    val index: Int,
    val song: SongItem,
)
