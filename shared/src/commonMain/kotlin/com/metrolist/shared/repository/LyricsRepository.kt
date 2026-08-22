package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsAiResult
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.api.lyrics.MusicVideoLyricsRetimer
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.api.lyrics.YouTubeSubtitleLyricsProvider
import com.metrolist.shared.api.lyrics.YouTubeTranscriptCue
import com.metrolist.shared.api.lyrics.romanizer.LyricsRomanizer
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.MlxDocument
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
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
    private val youtubeLyricsApi: YouTubeLyricsApi? = null,
) {
    private val translationLocksGuard = Mutex()
    private val translationLocks = linkedMapOf<String, Mutex>()

    /** In-memory cache for MV-retimed lyrics. Keyed by videoId. */
    private val mvRetimedCache = linkedMapOf<String, MlxDocument>()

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

        for (provider in upstream) {
            currentCoroutineContext().ensureActive()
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

    fun getProviderResultsFlow(
        videoId: String,
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        preferredProviders: List<LyricsProvider> = LyricsProvider.userConfigurable + LyricsProvider.afterUserLyricsFallbacks,
    ): Flow<LyricsProviderResult> =
        channelFlow {
            val providers = preferredProviders.filter { it != LyricsProvider.AUTO }.distinct()
            for (provider in providers) {
                launch {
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
                        }.getOrNull() ?: return@launch

                    val parsed = LyricsUtils.parseLyrics(result.lyrics)
                    if (parsed.isEmpty() || parsed.none { it.text.isNotBlank() }) return@launch

                    send(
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

    suspend fun getProviderResults(
        videoId: String,
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        preferredProviders: List<LyricsProvider> = LyricsProvider.userConfigurable + LyricsProvider.afterUserLyricsFallbacks,
    ): List<LyricsProviderResult> =
        getProviderResultsFlow(
            videoId = videoId,
            title = title,
            artist = artist,
            duration = duration,
            album = album,
            preferredProviders = preferredProviders,
        ).toList()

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

    /**
     * Fetches YouTube subtitle cues for [videoId] and aligns them against [richLyrics] to
     * produce a version of [richLyrics] retimed to the music-video timeline.
     *
     * The algorithm detects piecewise offset blocks (intro shift, mid-song gaps, outros) and
     * applies per-block median offsets while preserving exact syllable durations, romanization,
     * agents, and background vocal data.
     *
     * @return The retimed [MlxDocument] if alignment confidence is >= [MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE],
     *         or null if no YouTube API is configured, no subtitles were found, or alignment quality is too low.
     */
    suspend fun getRetimedMvLyrics(
        videoId: String,
        richLyrics: MlxDocument,
        title: String? = null,
        artist: String? = null,
        duration: Long? = null,
        album: String? = null,
    ): MlxDocument? {
        val cacheKey = "$videoId|${richLyrics.lines.size}|${richLyrics.lines.firstOrNull()?.time ?: 0L}"
        mvRetimedCache[cacheKey]?.let {
            println("[LyricsRetimer] getRetimedMvLyrics: Cache hit for $cacheKey")
            return it
        }

        val unisonResult =
            runCatching {
                lyricsClient.getLyrics(
                    title = title ?: richLyrics.song.title.orEmpty(),
                    artist = artist ?: richLyrics.song.artist.orEmpty(),
                    duration = duration,
                    album = album,
                    videoId = videoId,
                    provider = LyricsProvider.UNISON,
                )
            }.getOrNull()

        if (unisonResult != null) {
            val unisonDoc = LyricsUtils.parseMlxDocument(unisonResult.lyrics)
            if (unisonDoc != null && unisonDoc.lines.isNotEmpty() && unisonDoc.lines.any { it.time > 0L }) {
                println(
                    "[LyricsRetimer] getRetimedMvLyrics: Found direct MV-synced lyrics on Unison for videoId=$videoId (${unisonDoc.lines.size} lines)",
                )
                if (mvRetimedCache.size >= MV_CACHE_MAX_ENTRIES) {
                    mvRetimedCache.iterator().let { iter ->
                        if (iter.hasNext()) {
                            iter.next()
                            iter.remove()
                        }
                    }
                }
                mvRetimedCache[cacheKey] = unisonDoc
                return unisonDoc
            }
        }

        val api = youtubeLyricsApi
        if (api == null) {
            println("[LyricsRetimer] getRetimedMvLyrics: youtubeLyricsApi is null, cannot fetch YouTube subtitles")
            return null
        }
        val subtitleProvider = YouTubeSubtitleLyricsProvider(api)

        println(
            "[LyricsRetimer] getRetimedMvLyrics: Fetching subtitle cues for videoId=$videoId (richLyrics=${richLyrics.lines.size} lines)...",
        )
        val allCueTracks = subtitleProvider.getAllTranscriptCueTracks(videoId)
        if (allCueTracks.isEmpty()) {
            println("[LyricsRetimer] getRetimedMvLyrics: No subtitle cue tracks found for videoId=$videoId")
            return null
        }
        println("[LyricsRetimer] getRetimedMvLyrics: Found ${allCueTracks.size} subtitle track(s) for videoId=$videoId")

        var bestResult: MusicVideoLyricsRetimer.RetimedLyricsResult? = null

        for ((index, cues) in allCueTracks.withIndex()) {
            val result = MusicVideoLyricsRetimer.retimeLyrics(richLyrics, cues)
            if (result == null) {
                println("[LyricsRetimer] getRetimedMvLyrics: Track #$index (${cues.size} cues) failed to align (result was null)")
                continue
            }
            val percent = (result.score * 100).toInt()
            println(
                "[LyricsRetimer] getRetimedMvLyrics: Track #$index (${cues.size} cues) alignment score: $percent% (${result.blocks.size} offset blocks)",
            )
            if (result.score >= MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE) {
                if (bestResult == null || result.score > bestResult.score) {
                    bestResult = result
                }
            }
            if (result.score >= 0.85f) {
                println("[LyricsRetimer] getRetimedMvLyrics: High confidence threshold reached ($percent%), breaking early")
                break
            }
        }

        val finalResult = bestResult
        if (finalResult == null) {
            println(
                "[LyricsRetimer] getRetimedMvLyrics: No subtitle track met minimum confidence threshold (${(MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE * 100).toInt()}%) for videoId=$videoId",
            )
            return null
        }

        println(
            "[LyricsRetimer] getRetimedMvLyrics: Successfully selected best alignment (score: ${(finalResult.score * 100).toInt()}%, ${finalResult.blocks.size} offset blocks)",
        )

        if (mvRetimedCache.size >= MV_CACHE_MAX_ENTRIES) {
            mvRetimedCache.iterator().let { iter ->
                if (iter.hasNext()) {
                    iter.next()
                    iter.remove()
                }
            }
        }
        mvRetimedCache[cacheKey] = finalResult.document
        return finalResult.document
    }

    /** Clears the MV retimed lyrics cache (call when the user changes lyrics settings). */
    fun clearMvRetimedCache() {
        println("[LyricsRetimer] clearMvRetimedCache: cleared ${mvRetimedCache.size} cached entries")
        mvRetimedCache.clear()
    }

    suspend fun enrichLyricsEntries(
        videoId: String,
        entries: List<LyricsEntry>,
        forceAiTranslation: Boolean = false,
    ): List<LyricsEntry> {
        if (entries.isEmpty()) return entries
        val nonEmpty = entries.mapIndexedNotNull { index, entry -> if (entry.text.isNotBlank()) index to entry else null }
        if (nonEmpty.isEmpty()) return entries

        var enriched = entries
        val sourceLines =
            nonEmpty.map { (_, entry) ->
                val words = entry.words
                if (words.isNullOrEmpty()) {
                    entry.text
                } else {
                    val mainText =
                        words
                            .filter { !it.isBackground }
                            .joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
                            .trim()
                    val bgText =
                        words
                            .filter { it.isBackground }
                            .joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
                            .trim()
                    val mainFirstStart = words.firstOrNull { !it.isBackground }?.startTime
                    val bgFirstStart = words.firstOrNull { it.isBackground }?.startTime
                    val bgBeforeMain = bgFirstStart != null && mainFirstStart != null && bgFirstStart < mainFirstStart
                    when {
                        bgText.isBlank() -> mainText.ifBlank { entry.text }
                        mainText.isBlank() -> bgText
                        bgBeforeMain -> "$bgText $mainText"
                        else -> "$mainText $bgText"
                    }
                }
            }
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
        const val MV_CACHE_MAX_ENTRIES = 20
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
