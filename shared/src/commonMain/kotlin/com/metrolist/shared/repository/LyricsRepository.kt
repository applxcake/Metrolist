package com.metrolist.shared.repository

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsResult
import kotlinx.coroutines.flow.firstOrNull
import com.metrolist.shared.model.LyricsWithProvider as LyricsWithProviderModel

/**
 * Centralized repository for fetching and caching lyrics.
 */
class LyricsRepository(
    private val youtubeRepository: YouTubeRepository,
    private val databaseDao: DatabaseDao? = null
) {
    suspend fun getLyrics(
        videoId: String,
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        preferredProviders: List<LyricsProvider> = LyricsProvider.entries.filter { it != LyricsProvider.AUTO }
    ): LyricsWithProviderModel? {
        // 1. Try to load from database first
        databaseDao?.lyrics(videoId)?.firstOrNull()?.let { entity ->
            return LyricsWithProviderModel(entity.lyrics ?: "", entity.provider)
        }

        // 2. Fetch from providers in order
        var bestResult: LyricsWithProviderModel? = null
        var fallbackResult: LyricsWithProviderModel? = null

        for (provider in preferredProviders) {
            try {
                val result = youtubeRepository.getLyrics(
                    title = title,
                    artist = artist,
                    duration = duration,
                    album = album,
                    videoId = videoId,
                    provider = provider
                )

                if (result.lyrics != null) {
                    val parsed = LyricsUtils.parseLyrics(result.lyrics!!)
                    val hasWordSync = parsed.any { it.words != null }

                    if (hasWordSync) {
                        bestResult = LyricsWithProviderModel(result.lyrics!!, result.provider)
                        break // Found best possible lyrics
                    } else if (fallbackResult == null) {
                        fallbackResult = LyricsWithProviderModel(result.lyrics!!, result.provider)
                    }
                }
            } catch (e: Exception) {
                // Continue to next provider
            }
        }

        val finalResult = bestResult ?: fallbackResult

        // 3. Save to database if found
        if (finalResult != null && databaseDao != null) {
            databaseDao.upsert(
                LyricsEntity(
                    id = videoId,
                    lyrics = finalResult.lyrics ?: "",
                    provider = finalResult.provider
                )
            )
        }

        return finalResult
    }
}
