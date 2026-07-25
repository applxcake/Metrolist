package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsAiResult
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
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
        val cachedResult =
            if (skipCache) {
                null
            } else {
                databaseDao
                    ?.lyrics(videoId)
                    ?.firstOrNull()
                    ?.let { entity -> LyricsWithProviderModel(entity.lyrics, entity.provider) }
            }
        if (cachedResult != null) return cachedResult

        val upstream =
            preferredProviders
                .asSequence()
                .filter { it != LyricsProvider.AUTO }
                .distinct()
                .toList()

        var bestResult = cachedResult
        var bestQuality = cachedResult?.let { lyricsQuality(it.lyrics) } ?: LYRICS_QUALITY_EMPTY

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
                    val quality = lyricsQuality(result.lyrics)
                    val model = LyricsWithProviderModel(result.lyrics, result.provider)
                    if (quality > bestQuality) {
                        bestResult = model
                        bestQuality = quality
                    }
                }
            } catch (_: Exception) {
            }
        }

        for (provider in upstream) {
            currentCoroutineContext().ensureActive()
            tryProvider(provider)
            currentCoroutineContext().ensureActive()
            if (bestQuality == LYRICS_QUALITY_WORD_SYNCED) break
        }

        val finalResult = bestResult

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
        val sourceLines = nonEmpty.map { it.second.text }
        val targetLanguage = resolveTargetLanguage(Settings.shared.lyricsAiTargetLanguage)
        val translationStyle = Settings.shared.lyricsAiTranslationMode
        val sourceHash = sourceLines.joinToString("\n").hashCode().toString()
        val configKey = buildTranslationConfigKey()

        if (Settings.shared.lyricsAiTranslationEnabled) {
            val activationMode = Settings.shared.lyricsAiActivationMode
            val aiResult =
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
            if (aiResult != null) {
                enriched =
                    enriched.toMutableList().also { mutable ->
                        nonEmpty.forEachIndexed { translationIndex, (entryIndex, entry) ->
                            val translated = aiResult.translatedLines?.getOrNull(translationIndex)?.takeIf { it.isNotBlank() }
                            val romanized = aiResult.romanizedLines?.getOrNull(translationIndex)?.takeIf { it.isNotBlank() }
                            val aiWords = aiResult.romanizedWordsPerLine?.getOrNull(translationIndex)
                            val wordRom =
                                if (!romanized.isNullOrBlank() && !entry.words.isNullOrEmpty()) {
                                    val guides =
                                        if (!aiWords.isNullOrEmpty() && aiWords.size == entry.words.size) {
                                            aiWords.map { LyricsRomanizer.stripAccents(it) }
                                        } else {
                                            entry.words.map { LyricsRomanizer.romanizeIsolatedWord(it.text) }
                                        }
                                    val aligned = LyricsRomanizer.alignRomanizationAnchors(romanized, guides, entry.words)
                                    entry.words.mapIndexed { i, w ->
                                        w.copy(text = aligned.getOrNull(i)?.takeIf { it.isNotBlank() } ?: guides[i])
                                    }
                                } else {
                                    null
                                }
                            mutable[entryIndex] =
                                entry.copy(
                                    translatedText = translated ?: entry.translatedText,
                                    romanizedText =
                                        if (!entry.romanizedText.isNullOrBlank()) {
                                            entry.romanizedText
                                        } else {
                                            (
                                                romanized
                                                    ?: entry.romanizedText
                                            )
                                        },
                                    romanizedWords = if (!entry.romanizedWords.isNullOrEmpty()) entry.romanizedWords else wordRom,
                                )
                        }
                    }
            }
        }

        val romanizationProvider = Settings.shared.lyricsRomanizationProvider
        if (romanizationProvider != "Local") {
            val nonLatinEntries =
                nonEmpty.filter { (_, entry) ->
                    entry.romanizedText.isNullOrBlank() && !LyricsRomanizer.isPurelyLatinScript(entry.text)
                }

            if (nonLatinEntries.isNotEmpty()) {
                val uniqueEntries = mutableListOf<LyricsEntry>()
                val lineKeyToUniqueIndex = mutableMapOf<String, Int>()

                for ((_, entry) in nonLatinEntries) {
                    val key = entry.text.trim() + "|" + (entry.words?.joinToString(",") { it.text } ?: "")
                    if (key !in lineKeyToUniqueIndex) {
                        lineKeyToUniqueIndex[key] = uniqueEntries.size
                        uniqueEntries.add(entry)
                    }
                }

                val existingCache = loadCachedTranslation(videoId, targetLanguage, translationStyle, sourceHash, configKey)
                val (romanLines, aiWordsPerLine) =
                    if (existingCache?.romanizedLines?.size == nonEmpty.size) {
                        Pair(existingCache.romanizedLines, existingCache.romanizedWordsPerLine)
                    } else {
                        val unromanizedLines = uniqueEntries.map { it.text }
                        val wordsPerLine = uniqueEntries.map { entry -> entry.words?.map { it.text } }
                        val aiRes =
                            lyricsTranslationClient
                                .translateLyricsLines(
                                    lines = unromanizedLines,
                                    provider = romanizationProvider,
                                    targetLanguage = resolveTargetLanguage(Settings.shared.lyricsAiTargetLanguage),
                                    mode = "Romanized",
                                    apiKey = Settings.shared.lyricsAiApiKey,
                                    baseUrl = Settings.shared.lyricsAiBaseUrl,
                                    model = Settings.shared.lyricsAiModel,
                                    systemPrompt = Settings.shared.lyricsAiSystemPrompt,
                                    deepLApiKey = Settings.shared.lyricsDeepLApiKey,
                                    deepLFormality = Settings.shared.lyricsDeepLFormality,
                                    wordsPerLine = wordsPerLine,
                                ).getOrNull()

                        if (aiRes != null) {
                            val uniqueRoman = aiRes.romanizedLines ?: aiRes.translatedLines
                            if (!uniqueRoman.isNullOrEmpty()) {
                                val keyToRomanLine = mutableMapOf<String, String>()
                                val keyToAiWords = mutableMapOf<String, List<String>?>()
                                uniqueEntries.forEachIndexed { i, entry ->
                                    val key = entry.text.trim() + "|" + (entry.words?.joinToString(",") { it.text } ?: "")
                                    val lineRom = uniqueRoman.getOrNull(i)?.takeIf { it.isNotBlank() }
                                    if (lineRom != null) {
                                        keyToRomanLine[key] = lineRom
                                        keyToAiWords[key] = aiRes.romanizedWordsPerLine?.getOrNull(i)
                                    }
                                }
                                val expandedRoman =
                                    nonEmpty.map { (_, entry) ->
                                        val key = entry.text.trim() + "|" + (entry.words?.joinToString(",") { it.text } ?: "")
                                        keyToRomanLine[key].orEmpty()
                                    }
                                val expandedWords =
                                    nonEmpty.map { (_, entry) ->
                                        val key = entry.text.trim() + "|" + (entry.words?.joinToString(",") { it.text } ?: "")
                                        keyToAiWords[key]
                                    }
                                val merged =
                                    LyricsAiResult(
                                        translatedLines = existingCache?.translatedLines,
                                        romanizedLines = expandedRoman,
                                        romanizedWordsPerLine = expandedWords,
                                    )
                                updateTranslationCache(
                                    videoId,
                                    merged,
                                    targetLanguage,
                                    translationStyle,
                                    sourceHash,
                                    configKey,
                                    notNeeded = false,
                                )
                                Pair(expandedRoman, expandedWords)
                            } else {
                                Pair(null, null)
                            }
                        } else {
                            Pair(null, null)
                        }
                    }

                if (romanLines != null) {
                    enriched =
                        enriched.toMutableList().also { mutable ->
                            nonEmpty.forEachIndexed { translationIndex, (entryIndex, entry) ->
                                if (!mutable[entryIndex].romanizedText.isNullOrBlank() &&
                                    !mutable[entryIndex].romanizedWords.isNullOrEmpty()
                                ) {
                                    return@forEachIndexed
                                }
                                if (LyricsRomanizer.isPurelyLatinScript(entry.text)) {
                                    return@forEachIndexed
                                }
                                val roman = romanLines.getOrNull(translationIndex)?.takeIf { it.isNotBlank() }
                                val aiWords = aiWordsPerLine?.getOrNull(translationIndex)
                                if (roman != null) {
                                    if (!entry.words.isNullOrEmpty()) {
                                        val guides =
                                            if (!aiWords.isNullOrEmpty() && aiWords.size == entry.words.size) {
                                                aiWords.map { LyricsRomanizer.stripAccents(it) }
                                            } else {
                                                entry.words.map { LyricsRomanizer.romanizeIsolatedWord(it.text) }
                                            }
                                        val aligned = LyricsRomanizer.alignRomanizationAnchors(roman, guides, entry.words)
                                        val wordRom =
                                            entry.words.mapIndexed { i, w ->
                                                w.copy(text = aligned.getOrNull(i)?.takeIf { it.isNotBlank() } ?: guides[i])
                                            }
                                        mutable[entryIndex] =
                                            mutable[entryIndex].copy(
                                                romanizedText =
                                                    if (!mutable[entryIndex].romanizedText.isNullOrBlank()) {
                                                        mutable[entryIndex]
                                                            .romanizedText
                                                    } else {
                                                        roman
                                                    },
                                                romanizedWords =
                                                    if (!mutable[entryIndex].romanizedWords.isNullOrEmpty()) {
                                                        mutable[entryIndex]
                                                            .romanizedWords
                                                    } else {
                                                        wordRom
                                                    },
                                            )
                                    } else {
                                        mutable[entryIndex] =
                                            mutable[entryIndex].copy(
                                                romanizedText =
                                                    if (!mutable[entryIndex].romanizedText.isNullOrBlank()) {
                                                        mutable[entryIndex]
                                                            .romanizedText
                                                    } else {
                                                        roman
                                                    },
                                            )
                                    }
                                }
                            }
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
                if (!romanized[index].romanizedText.isNullOrBlank()) {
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

    private fun resolveTargetLanguage(configuredLanguage: String): String {
        if (configuredLanguage == "device" || configuredLanguage.isBlank()) {
            val sysLang =
                runCatching {
                    java.util.Locale
                        .getDefault()
                        .language
                }.getOrNull().orEmpty()
            return if (sysLang.isNotBlank()) sysLang else "en"
        }
        return configuredLanguage
    }

    private suspend fun loadCachedTranslation(
        videoId: String,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
    ): LyricsAiResult? {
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
    ): LyricsAiResult? {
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
            updateTranslationCache(videoId, LyricsAiResult(), targetLanguage, translationStyle, sourceHash, configKey, notNeeded = true)
            return null
        }

        val aiResult =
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
        updateTranslationCache(videoId, aiResult, targetLanguage, translationStyle, sourceHash, configKey, notNeeded = false)
        return aiResult
    }

    private suspend fun updateTranslationCache(
        videoId: String,
        result: LyricsAiResult,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
        notNeeded: Boolean,
    ) {
        val current = databaseDao?.lyrics(videoId)?.firstOrNull() ?: return
        val serialized =
            if (notNeeded) {
                ""
            } else {
                SYNCED_TRANSLATION_PREFIX +
                    buildJsonObject {
                        put("lines", JsonArray((result.translatedLines ?: emptyList()).map { JsonPrimitive(it) }))
                        if (!result.romanizedLines.isNullOrEmpty()) {
                            put("romanizedLines", JsonArray(result.romanizedLines.map { JsonPrimitive(it) }))
                        }
                        if (!result.romanizedWordsPerLine.isNullOrEmpty()) {
                            put(
                                "romanizedWordsPerLine",
                                JsonArray(
                                    result.romanizedWordsPerLine.map { words ->
                                        words?.let { JsonArray(it.map(::JsonPrimitive)) } ?: JsonNull
                                    },
                                ),
                            )
                        }
                    }.toString()
            }
        databaseDao.upsert(
            current.copy(
                translatedLyrics = serialized,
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
            Settings.shared.lyricsRomanizationProvider,
        ).joinToString("|")

    private fun decodeCachedTranslation(value: String): LyricsAiResult? =
        when {
            value.isBlank() -> {
                null
            }

            value.startsWith(SYNCED_TRANSLATION_PREFIX) -> {
                runCatching {
                    val obj = Json.parseToJsonElement(value.removePrefix(SYNCED_TRANSLATION_PREFIX)).jsonObject
                    val lines = obj["lines"]?.jsonArray?.map { it.jsonPrimitive.contentOrNull.orEmpty() }
                    val romanized =
                        obj["romanizedLines"]?.jsonArray?.map { it.jsonPrimitive.contentOrNull.orEmpty() }
                            ?: obj["romanized_lines"]?.jsonArray?.map { it.jsonPrimitive.contentOrNull.orEmpty() }
                    val romanizedWords =
                        obj["romanizedWordsPerLine"]?.jsonArray?.map { line ->
                            if (line is JsonNull) null else line.jsonArray.map { it.jsonPrimitive.contentOrNull.orEmpty() }
                        }
                    LyricsAiResult(
                        translatedLines = lines,
                        romanizedLines = romanized,
                        romanizedWordsPerLine = romanizedWords,
                    )
                }.getOrNull()
            }

            else -> {
                LyricsAiResult(translatedLines = value.split("\n"))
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
        const val LYRICS_QUALITY_EMPTY = 0
        const val LYRICS_QUALITY_UNSYNCED = 1
        const val LYRICS_QUALITY_LINE_SYNCED = 2
        const val LYRICS_QUALITY_WORD_SYNCED = 3
    }

    private fun lyricsQuality(lyrics: String): Int =
        when (lyricsTimingKind(LyricsUtils.parseLyrics(lyrics))) {
            LyricsTimingKind.WORD_SYNCED -> LYRICS_QUALITY_WORD_SYNCED
            LyricsTimingKind.LINE_SYNCED -> LYRICS_QUALITY_LINE_SYNCED
            LyricsTimingKind.UNSYNCED -> if (lyrics.isBlank()) LYRICS_QUALITY_EMPTY else LYRICS_QUALITY_UNSYNCED
        }
}

internal fun lyricsTimingKind(entries: List<LyricsEntry>): LyricsTimingKind =
    when {
        entries.any { !it.words.isNullOrEmpty() } -> LyricsTimingKind.WORD_SYNCED
        entries.any { it.time > 0L } -> LyricsTimingKind.LINE_SYNCED
        else -> LyricsTimingKind.UNSYNCED
    }
