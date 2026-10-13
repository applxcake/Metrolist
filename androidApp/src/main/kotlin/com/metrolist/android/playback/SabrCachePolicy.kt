package com.metrolist.android.playback

import androidx.media3.common.Player
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource

internal fun activeSabrCacheTargets(
    current: PlaybackResource?,
    currentSongId: String?,
    playbackState: Int,
    preloaded: PlaybackResource?,
    preloadedSongId: String?,
): Set<String> =
    buildSet {
        if (current?.isSabr == true && playbackState != Player.STATE_ENDED && playbackState != Player.STATE_IDLE) {
            add(current.videoId)
            current.musicVideoId?.let(::add)
            currentSongId?.let(::add)
        }
        if (preloaded?.isSabr == true) {
            add(preloaded.videoId)
            preloaded.musicVideoId?.let(::add)
            preloadedSongId?.let(::add)
        }
    }

internal suspend fun cacheWhenSabrReleased(
    song: SongItem,
    deferred: MutableMap<String, SongItem>,
    activeIds: () -> Set<String>,
    resolve: suspend () -> PlaybackResource?,
    store: suspend (PlaybackResource) -> Boolean,
) {
    deferred[song.id] = song
    if (song.id in activeIds()) return
    val resource = resolve() ?: return
    // Resolution may suspend while playback takes ownership of this stream.
    val active = activeIds()
    if (resource.isSabr && (song.id in active || resource.videoId in active || resource.musicVideoId in active)) return
    if (store(resource)) deferred.remove(song.id)
}
