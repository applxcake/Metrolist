package com.metrolist.music.ui.utils

import com.metrolist.music.playback.PlayerConnection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

fun playSong(song: SongItem, playerConnection: PlayerConnection?, scope: CoroutineScope) {
    playerConnection?.let { pc ->
        scope.launch {
            val url = GlobalYouTubeRepository.instance.getStreamUrl(song.id)
            if (url != null) pc.playSong(song, url)
        }
    }
}

fun playQueue(songs: List<SongItem>, index: Int, playerConnection: PlayerConnection?) {
    playerConnection?.playQueue(songs, index)
}