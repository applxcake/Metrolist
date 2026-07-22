package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsRomanizer
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.metrolist.shared.model.LyricsWithProvider as LyricsWithProviderModel

/**
 * Centralized repository for fetching and caching lyrics.
 */
class LyricsRepository(
    private val lyricsClient: LyricsFetcher,
    private val lyricsTranslationClient: LyricsTranslationClient,
    private val databaseDao: DatabaseDao? = null,
) {
    private val translationLocksGuard = Mutex()
    private val translationLocks = linkedMapOf<String, Mutex>()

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
                    lyricsClient.getLyrics(
                        title = title,
                        artist = artist,
                        duration = duration,
                        album = album,
                        videoId = videoId,
                        provider = provider,
                    )
                if (result != null) {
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
            currentCoroutineContext().ensureActive()
            tryProvider(provider)
            currentCoroutineContext().ensureActive()
            if (bestResult != null) break
        }

        val finalResult = bestResult ?: fallbackResult

        // 3. Save to database if found
        if (finalResult != null && databaseDao != null) {
            currentCoroutineContext().ensureActive()
            val offsetMs = savedLyricsOffset(videoId)
            databaseDao.upsert(
                LyricsEntity(
                    id = videoId,
                    lyrics = finalResult.lyrics,
                    provider = finalResult.provider,
                    offsetMs = offsetMs,
                ),
            )
        }

        return finalResult
    }

    suspend fun getProviderResults(
        videoId: String,
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        preferredProviders: List<LyricsProvider> = LyricsProvider.userConfigurable + LyricsProvider.afterUserLyricsFallbacks,
    ): List<LyricsProviderResult> {
        val providers = preferredProviders.filter { it != LyricsProvider.AUTO }.distinct()
        return buildList {
            for (provider in providers) {
                currentCoroutineContext().ensureActive()
                val result =
                    runCatching {
                        lyricsClient.getLyrics(
                            title = title,
                            artist = artist,
                            duration = duration,
                            album = album,
                            videoId = videoId,
                            provider = provider,
                        )
                    }.getOrNull()
                currentCoroutineContext().ensureActive()
                result ?: continue
                val parsed = LyricsUtils.parseLyrics(result.lyrics)
                if (parsed.isEmpty() || parsed.none { it.text.isNotBlank() }) continue
                add(
                    LyricsProviderResult(
                        provider = provider,
                        providerName = result.provider,
                        lyrics = result.lyrics,
                        timingKind = lyricsTimingKind(parsed),
                    ),
                )
            }
        }
    }

    suspend fun selectProviderResult(
        videoId: String,
        result: LyricsProviderResult,
    ) {
        val offsetMs = savedLyricsOffset(videoId)
        databaseDao?.upsert(
            LyricsEntity(
                id = videoId,
                lyrics = result.lyrics,
                provider = result.providerName,
                offsetMs = offsetMs,
            ),
        )
    }

    suspend fun getLyricsOffset(videoId: String): Int = savedLyricsOffset(videoId)

    suspend fun setLyricsOffset(
        videoId: String,
        offsetMs: Int,
    ): Boolean = databaseDao?.updateLyricsOffset(videoId, offsetMs.coerceIn(-3000, 3000)) == 1

    private suspend fun savedLyricsOffset(videoId: String): Int =
        databaseDao?.lyricsOffset(videoId) ?: databaseDao?.legacyLyricsOffset(videoId) ?: 0

    suspend fun enrichLyricsEntries(
        videoId: String,
        entries: List<LyricsEntry>,
        forceAiTranslation: Boolean = false,
    ): List<LyricsEntry> {
        if (entries.isEmpty()) return entries
        val nonEmpty = entries.mapIndexedNotNull { index, entry -> if (entry.text.isNotBlank()) index to entry else null }
        if (nonEmpty.isEmpty()) return entries

        var enriched = entries
        if (Settings.shared.lyricsAiTranslationEnabled) {
            val sourceLines = nonEmpty.map { it.second.text }
            val targetLanguage = Settings.shared.lyricsAiTargetLanguage
            val translationStyle = Settings.shared.lyricsAiTranslationMode
            val activationMode = Settings.shared.lyricsAiActivationMode
            val sourceHash = sourceLines.joinToString("\n").hashCode().toString()
            val configKey = buildTranslationConfigKey()
            val translatedLines =
                loadCachedTranslation(videoId, targetLanguage, translationStyle, sourceHash, configKey)
                    ?: if (activationMode == "Manual" && !forceAiTranslation) {
                        null
                    } else {
                        val lockKey = "$videoId|$targetLanguage|$translationStyle|$sourceHash|$configKey"
                        lockFor(lockKey).withLock {
                            loadCachedTranslation(videoId, targetLanguage, translationStyle, sourceHash, configKey)
                                ?: translateAndCache(
                                    videoId = videoId,
                                    sourceLines = sourceLines,
                                    targetLanguage = targetLanguage,
                                    translationStyle = translationStyle,
                                    sourceHash = sourceHash,
                                    configKey = configKey,
                                    skipLanguageDetection = forceAiTranslation || activationMode != "Automatic",
                                )
                        }
                    }
            if (!translatedLines.isNullOrEmpty()) {
                enriched =
                    enriched.toMutableList().also { mutable ->
                        nonEmpty.forEachIndexed { translationIndex, (entryIndex, entry) ->
                            val translated = translatedLines.getOrNull(translationIndex)?.takeIf { it.isNotBlank() }
                            mutable[entryIndex] = entry.copy(translatedText = translated)
                        }
                    }
            }
        }

        val enabledLanguages =
            Settings.shared.lyricsRomanizeLanguages
                .split(',')
                .mapNotNull { part ->
                    val pieces = part.split(':', limit = 2)
                    pieces.getOrNull(0)?.takeIf { pieces.getOrNull(1)?.toBooleanStrictOrNull() ?: false }
                }.toSet()
        if (enabledLanguages.isNotEmpty()) {
            val fullText = nonEmpty.joinToString("\n") { it.second.text }
            val romanized = enriched.toMutableList()
            nonEmpty.forEach { (index, entry) ->
                if (!entry.romanizedText.isNullOrBlank()) {
                    // Preserve official provider transliteration
                    return@forEach
                }
                if (!entry.words.isNullOrEmpty()) {
                    val wordRoman =
                        LyricsRomanizer.romanizeWords(
                            fullText = fullText,
                            line = entry.text,
                            words = entry.words,
                            enabledLanguages = enabledLanguages,
                            cyrillicByLine = Settings.shared.lyricsRomanizeCyrillicByLine,
                        )
                    if (wordRoman != null) {
                        romanized[index] =
                            romanized[index].copy(
                                romanizedText = wordRoman.first,
                                romanizedWords = wordRoman.second,
                            )
                    }
                } else {
                    val roman =
                        LyricsRomanizer.romanize(
                            fullText = fullText,
                            line = entry.text,
                            enabledLanguages = enabledLanguages,
                            cyrillicByLine = Settings.shared.lyricsRomanizeCyrillicByLine,
                        )
                    if (!roman.isNullOrBlank()) {
                        romanized[index] = romanized[index].copy(romanizedText = roman)
                    }
                }
            }
            enriched = romanized
        }

        return enriched
    }

    private suspend fun lockFor(key: String): Mutex =
        translationLocksGuard.withLock {
            translationLocks.getOrPut(key) {
                if (translationLocks.size >= 20) {
                    translationLocks.entries
                        .firstOrNull { !it.value.isLocked }
                        ?.let { translationLocks.remove(it.key) }
                }
                Mutex()
            }
        }

    private suspend fun loadCachedTranslation(
        videoId: String,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
    ): List<String>? {
        val entity = databaseDao?.lyrics(videoId)?.firstOrNull() ?: return null
        val valid =
            entity.translationLanguage == targetLanguage &&
                entity.translationMode == translationStyle &&
                entity.translationSourceHash == sourceHash &&
                entity.translationConfigKey == configKey
        if (!valid || entity.translationNotNeeded) return null
        return decodeCachedTranslation(entity.translatedLyrics)
    }

    private suspend fun translateAndCache(
        videoId: String,
        sourceLines: List<String>,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
        skipLanguageDetection: Boolean,
    ): List<String>? {
        val shouldTranslate =
            skipLanguageDetection ||
                lyricsTranslationClient
                    .shouldTranslateLyrics(
                        lines = sourceLines,
                        provider = Settings.shared.lyricsAiProvider,
                        targetLanguage = targetLanguage,
                        apiKey = Settings.shared.lyricsAiApiKey,
                        baseUrl = Settings.shared.lyricsAiBaseUrl,
                        model = Settings.shared.lyricsAiDetectorModel,
                        systemPrompt = Settings.shared.lyricsAiSystemPrompt,
                    ).getOrDefault(true)

        if (!shouldTranslate) {
            updateTranslationCache(videoId, emptyList(), targetLanguage, translationStyle, sourceHash, configKey, notNeeded = true)
            return null
        }

        val translated =
            lyricsTranslationClient
                .translateLyricsLines(
                    lines = sourceLines,
                    provider = Settings.shared.lyricsAiProvider,
                    targetLanguage = targetLanguage,
                    mode = translationStyle,
                    apiKey = Settings.shared.lyricsAiApiKey,
                    baseUrl = Settings.shared.lyricsAiBaseUrl,
                    model = Settings.shared.lyricsAiModel,
                    systemPrompt = Settings.shared.lyricsAiSystemPrompt,
                    deepLApiKey = Settings.shared.lyricsDeepLApiKey,
                    deepLFormality = Settings.shared.lyricsDeepLFormality,
                ).getOrNull() ?: return null
        updateTranslationCache(videoId, translated, targetLanguage, translationStyle, sourceHash, configKey, notNeeded = false)
        return translated
    }

    private suspend fun updateTranslationCache(
        videoId: String,
        translated: List<String>,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
        notNeeded: Boolean,
    ) {
        val current = databaseDao?.lyrics(videoId)?.firstOrNull() ?: return
        databaseDao.upsert(
            current.copy(
                translatedLyrics = if (notNeeded) "" else translated.joinToString("\n"),
                translationLanguage = targetLanguage,
                translationMode = translationStyle,
                translationSourceHash = sourceHash,
                translationConfigKey = configKey,
                translationNotNeeded = notNeeded,
            ),
        )
    }

    private fun buildTranslationConfigKey(): String =
        listOf(
            Settings.shared.lyricsAiProvider,
            Settings.shared.lyricsAiBaseUrl,
            Settings.shared.lyricsAiModel,
            Settings.shared.lyricsAiDetectorModel,
            Settings.shared.lyricsAiSystemPrompt
                .hashCode()
                .toString(),
            Settings.shared.lyricsDeepLFormality,
        ).joinToString("|")

    private fun decodeCachedTranslation(value: String): List<String>? =
        when {
            value.isBlank() -> {
                null
            }

            value.startsWith(SYNCED_TRANSLATION_PREFIX) -> {
                runCatching {
                    Json
                        .parseToJsonElement(value.removePrefix(SYNCED_TRANSLATION_PREFIX))
                        .jsonObject["lines"]
                        ?.jsonArray
                        ?.map { it.jsonPrimitive.contentOrNull.orEmpty() }
                }.getOrNull()
            }

            else -> {
                value.split("\n")
            }
        }

    /**
     * Persists a user-edited lyrics string directly to the database, overwriting any
     * previously cached or fetched lyrics for [videoId]. Translation fields are reset
     * because the edited text may differ from what was originally translated.
     */
    suspend fun saveCustomLyrics(
        videoId: String,
        lyricsText: String,
    ) {
        val offsetMs = savedLyricsOffset(videoId)
        databaseDao?.upsert(
            LyricsEntity(
                id = videoId,
                lyrics = lyricsText,
                provider = "Local",
                // Clear stale translation cache so it is re-evaluated if the user later
                // re-enables AI translation.
                translatedLyrics = "",
                translationLanguage = "",
                translationMode = "",
                translationSourceHash = "",
                translationConfigKey = "",
                translationNotNeeded = false,
                offsetMs = offsetMs,
            ),
        )
    }

    private companion object {
        const val SYNCED_TRANSLATION_PREFIX = "METROLIST_TRANSLATION_V2:"
    }
}

internal fun lyricsTimingKind(entries: List<LyricsEntry>): LyricsTimingKind =
    when {
        entries.any { !it.words.isNullOrEmpty() } -> LyricsTimingKind.WORD_SYNCED
        entries.any { it.time > 0L } -> LyricsTimingKind.LINE_SYNCED
        else -> LyricsTimingKind.UNSYNCED
    }
