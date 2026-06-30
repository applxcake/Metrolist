package com.metrolist.shared.repository

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.model.LyricsProvider
import kotlinx.coroutines.flow.firstOrNull
import com.metrolist.shared.model.LyricsWithProvider as LyricsWithProviderModel

/**
 * Centralized repository for fetching and caching lyrics.
 */
class LyricsRepository(
    private val youtubeRepository: YouTubeRepository,
    private val databaseDao: DatabaseDao? = null,
) {
    suspend fun getLyrics(
        videoId: String,
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        preferredProviders: List<LyricsProvider> = LyricsProvider.userConfigurable + LyricsProvider.afterUserLyricsFallbacks,
        skipCache: Boolean = false,
    ): LyricsWithProviderModel? {
        // 1. Try to load from database first
        if (!skipCache) {
            databaseDao?.lyrics(videoId)?.firstOrNull()?.let { entity ->
                return LyricsWithProviderModel(entity.lyrics, entity.provider)
            }
        }

        val upstream =
            preferredProviders
                .asSequence()
                .filter { it != LyricsProvider.AUTO }
                .distinct()
                .toList()

        var bestResult: LyricsWithProviderModel? = null
        var fallbackResult: LyricsWithProviderModel? = null

        suspend fun tryProvider(provider: LyricsProvider) {
            try {
                val result =
                    youtubeRepository.getLyrics(
                        title = title,
                        artist = artist,
                        duration = duration,
                        album = album,
                        videoId = videoId,
                        provider = provider,
                    )
                if (result.lyrics != null) {
                    val parsed = LyricsUtils.parseLyrics(result.lyrics)
                    val hasWordSync = parsed.any { it.words != null }
                    val model = LyricsWithProviderModel(result.lyrics, result.provider)
                    if (hasWordSync) {
                        bestResult = model
                    } else if (fallbackResult == null) {
                        fallbackResult = model
                    }
                }
            } catch (_: Exception) {
            }
        }

        for (provider in upstream) {
            tryProvider(provider)
            if (bestResult != null) break
        }

        val finalResult = bestResult ?: fallbackResult

        // 3. Save to database if found
        if (finalResult != null && databaseDao != null) {
            databaseDao.upsert(
                LyricsEntity(
                    id = videoId,
                    lyrics = finalResult.lyrics,
                    provider = finalResult.provider,
                ),
            )
        }

        return finalResult
    }
}
