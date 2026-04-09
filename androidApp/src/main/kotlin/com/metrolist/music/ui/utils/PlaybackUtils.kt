package com.metrolist.music.ui.utils

import com.metrolist.music.playback.PlayerConnection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun playSong(song: SongItem, playerConnection: PlayerConnection?, scope: CoroutineScope) {
    playerConnection?.let { pc ->
        scope.launch {
            val resource = withContext(Dispatchers.IO) {
                fetchPlaybackResource(song)
            }
            if (resource != null) pc.playSong(song, resource)
        }
    }
}

fun playQueue(songs: List<SongItem>, index: Int, playerConnection: PlayerConnection?) {
    playerConnection?.playQueue(songs, index)
}

private suspend fun fetchPlaybackResource(song: SongItem): PlaybackResource? {
    return try {
        val resolver = GlobalYouTubeRepository.streamResolver
        if (resolver != null) {
            resolver.resolve(song.id, song.toContentHints())
        } else {
            val url = GlobalYouTubeRepository.instance.getStreamUrl(song.id)
            url?.let {
                PlaybackResource(
                    videoId = song.id,
                    url = it,
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null
                )
            }
        }
    } catch (_: Exception) {
        null
    }
}
