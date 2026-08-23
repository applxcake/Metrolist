package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.officialVideoThumbnailUrl

object CounterpartResolution {
    private val resolver = MusicVideoResolver()

    suspend fun resolveMusicVideo(song: SongItem): MusicVideoResult = resolver.resolveMusicVideo(song)

    suspend fun resolveMusicTrack(video: SongItem): MusicTrackResult = resolver.resolveMusicTrack(video)

    suspend fun evictMapping(song: SongItem) = resolver.evictMapping(song)

    suspend fun evictMappingById(id: String) = resolver.evictMappingById(id)

    suspend fun getCacheEntryCount(): Int = resolver.getCacheEntryCount()

    fun getCacheSizeBytes(): Long = resolver.getCacheSizeBytes()

    suspend fun clearCache() = resolver.clearCache()

    fun officialVideoThumbnailUrl(videoId: String): String = officialVideoThumbnailUrl(videoId)
}
