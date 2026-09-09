package com.metrolist.shared.repository

import com.metrolist.shared.api.dingaling.DingalingClient
import com.metrolist.shared.api.lyrics.LyricsAiResult
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.api.lyrics.MusicVideoLyricsRetimer
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.api.lyrics.YouTubeLyricsProvider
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
import com.metrolist.shared.utils.getSystemLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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

const val LOCAL_LYRICS_PROVIDER = "METROLIST_LOCAL"

fun isLocalLyricsProvider(provider: String?): Boolean = provider == LOCAL_LYRICS_PROVIDER || provider == "Local"

/**
 * Centralized repository for fetching and caching lyrics.
 */
class LyricsRepository(
    private val lyricsClient: LyricsFetcher,
    private val lyricsTranslationClient: LyricsTranslationClient,
    private val databaseDao: DatabaseDao? = null,
    private val youtubeLyricsApi: YouTubeLyricsApi? = null,
    private val dingalingClient: DingalingClient? = null,
) {
    private val translationLocksGuard = Mutex()
    private val translationLocks = linkedMapOf<String, Mutex>()
    private val songwritersCacheGuard = Mutex()
    private val songwritersCache = linkedMapOf<String, List<String>>()

    suspend fun getSongwriters(videoId: String): List<String> {
        songwritersCacheGuard.withLock {
            songwritersCache[videoId]?.let { return it }
        }
        val api = youtubeLyricsApi ?: return emptyList()
        return try {
            val browseResponse = api.browse("MPTC$videoId")
            val songwriters = YouTubeLyricsProvider.extractSongwriters(browseResponse)
            songwritersCacheGuard.withLock {
                if (songwritersCache.size >= 100) {
                    val oldestKey = songwritersCache.keys.firstOrNull()
                    if (oldestKey != null) songwritersCache.remove(oldestKey)
                }
                songwritersCache[videoId] = songwriters
            }
            songwriters
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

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
                    ?.takeIf { entity ->
                        entity.lyrics.isNotBlank() &&
                            LyricsUtils.parseLyrics(entity.lyrics).any { it.text.isNotBlank() }
                    }?.let { entity -> LyricsWithProviderModel(entity.lyrics, entity.provider) }
            }
        if (cachedResult != null) return cachedResult

        val upstream =
            preferredProviders
                .asSequence()
                .filter { it != LyricsProvider.AUTO }
                .distinct()
                .toList()

        val finalResult =
            upstream.firstNotNullOfOrNull { provider ->
                fetchProviderLyrics(videoId, title, artist, duration, album, provider)
                    ?.takeIf { result ->
                        result.lyrics.isNotBlank() &&
                            LyricsUtils.parseLyrics(result.lyrics).any { it.text.isNotBlank() }
                    }
            }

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
        flow {
            val providers = preferredProviders.filter { it != LyricsProvider.AUTO }.distinct()
            for (provider in providers) {
                val result = fetchProviderLyrics(videoId, title, artist, duration, album, provider) ?: continue
                val parsed = LyricsUtils.parseLyrics(result.lyrics)
                if (parsed.isEmpty() || parsed.none { it.text.isNotBlank() }) continue

                emit(
                    LyricsProviderResult(
                        provider = provider,
                        providerName = result.provider,
                        lyrics = result.lyrics,
                        timingKind = lyricsTimingKind(parsed),
                    ),
                )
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

    private suspend fun fetchProviderLyrics(
        videoId: String,
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        provider: LyricsProvider,
    ): LyricsWithProviderModel? =
        withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
            try {
                lyricsClient.getLyrics(title, artist, duration, album, videoId, provider)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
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
    ): Boolean {
        val dao = databaseDao ?: return false
        val clamped = offsetMs.coerceIn(-3000, 3000)
        if (dao.updateLyricsOffset(videoId, clamped) == 1) return true
        dao.upsert(
            LyricsEntity(
                id = videoId,
                lyrics = "",
                offsetMs = clamped,
            ),
        )
        return true
    }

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
        val unisonResult =
            try {
                lyricsClient.getLyrics(
                    title = title ?: richLyrics.song.title.orEmpty(),
                    artist = artist ?: richLyrics.song.artist.orEmpty(),
                    duration = duration,
                    album = album,
                    videoId = videoId,
                    provider = LyricsProvider.UNISON,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

        if (unisonResult != null) {
            val unisonDoc = withContext(Dispatchers.Default) { LyricsUtils.parseMlxDocument(unisonResult.lyrics) }
            if (unisonDoc != null) {
                val retimed =
                    withContext(Dispatchers.Default) {
                        MusicVideoLyricsRetimer.retimeLyrics(richLyrics, unisonDoc.toTranscriptCues())
                    }
                if (retimed != null && retimed.score >= MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE) {
                    return retimed.document
                }
            }
        }

        val api = youtubeLyricsApi ?: return null
        val subtitleProvider = YouTubeSubtitleLyricsProvider(api)

        val allCueTracks = subtitleProvider.getAllTranscriptCueTracks(videoId)
        if (allCueTracks.isEmpty()) {
            return null
        }

        val finalResult =
            withContext(Dispatchers.Default) {
                var bestResult: MusicVideoLyricsRetimer.RetimedLyricsResult? = null
                for (cues in allCueTracks) {
                    currentCoroutineContext().ensureActive()
                    val result = MusicVideoLyricsRetimer.retimeLyrics(richLyrics, cues) ?: continue
                    if (result.score >= MusicVideoLyricsRetimer.SCORE_MEDIUM_CONFIDENCE &&
                        (bestResult == null || result.score > bestResult.score)
                    ) {
                        bestResult = result
                    }
                    if (result.score >= 0.85f) break
                }
                bestResult
            } ?: return null

        return finalResult.document
    }

    private fun MlxDocument.toTranscriptCues(): List<YouTubeTranscriptCue> =
        lines.mapIndexedNotNull { index, line ->
            val text =
                line.words
                    ?.filterNot { it.isBackground }
                    ?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
                    ?.trim()
                    ?.ifBlank { line.text }
                    ?: line.text
            if (text.isBlank() || line.time < 0L) {
                null
            } else {
                val endMs = line.endTime ?: lines.getOrNull(index + 1)?.time ?: (line.time + 5_000L)
                YouTubeTranscriptCue(
                    text = text,
                    startMs = line.time,
                    durationMs = (endMs - line.time).coerceAtLeast(1L),
                )
            }
        }

    suspend fun enrichLyricsEntries(
        videoId: String,
        entries: List<LyricsEntry>,
        forceAiTranslation: Boolean = false,
    ): List<LyricsEntry> {
        if (entries.isEmpty()) return entries
        val nonEmpty =
            entries.mapIndexedNotNull { index, entry ->
                if (entry.text.isNotBlank() ||
                    !entry.words.isNullOrEmpty()
                ) {
                    index to entry
                } else {
                    null
                }
            }
        if (nonEmpty.isEmpty()) return entries

        var enriched = entries
        val sourceLines =
            nonEmpty.map { (_, entry) ->
                entry.words
                    ?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
                    ?.trim()
                    ?.ifBlank { entry.text }
                    ?: entry.text
            }
        val targetLanguage = resolveTargetLanguage(Settings.shared.lyricsAiTargetLanguage)
        val translationStyle = Settings.shared.lyricsAiTranslationMode
        val sourceHash = sourceLines.joinToString("\n").hashCode().toString()
        val configKey = buildTranslationConfigKey()

        if (Settings.shared.lyricsAiTranslationEnabled && targetLanguage.isNotBlank()) {
            val activationMode = Settings.shared.lyricsAiActivationMode
            val cachedTranslation =
                loadCachedTranslation(videoId, targetLanguage, translationStyle, sourceHash, configKey)
            val aiResult =
                if (cachedTranslation != null) {
                    cachedTranslation.result
                } else if (activationMode == "Manual" && !forceAiTranslation) {
                    null
                } else {
                    val lockKey = "$videoId|$targetLanguage|$translationStyle|$sourceHash|$configKey"
                    lockFor(lockKey).withLock {
                        val lockedCache =
                            loadCachedTranslation(videoId, targetLanguage, translationStyle, sourceHash, configKey)
                        if (lockedCache != null) {
                            lockedCache.result
                        } else {
                            translateAndCache(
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
                }
            if (aiResult != null) {
                enriched =
                    withContext(Dispatchers.Default) {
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
                                val mainRoman =
                                    wordRom
                                        ?.filter { !it.isBackground }
                                        ?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
                                        ?.trim()
                                        ?.takeIf { it.isNotBlank() }
                                mutable[entryIndex] =
                                    entry.copy(
                                        translatedText = translated ?: entry.translatedText,
                                        romanizedText =
                                            if (!entry.romanizedText.isNullOrBlank()) {
                                                entry.romanizedText
                                            } else {
                                                (
                                                    mainRoman
                                                        ?: romanized
                                                        ?: entry.romanizedText
                                                )
                                            },
                                        romanizedWords = if (!entry.romanizedWords.isNullOrEmpty()) entry.romanizedWords else wordRom,
                                    )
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
        if (Settings.shared.lyricsRomanizationEnabled && enabledLanguages.isNotEmpty()) {
            val fullText = sourceLines.joinToString("\n")
            val serverLanguage = serverRomanizationLanguage(fullText, enabledLanguages)
            val allWordInputs = nonEmpty.flatMap { (_, entry) -> entry.words?.map { it.text } ?: emptyList() }
            val wordInputs = allWordInputs.takeIf { sourceLines.size + it.size <= 5_000 }.orEmpty()
            val serverRomanized =
                serverLanguage
                    ?.let { dingalingClient?.translate(videoId, it, sourceLines + wordInputs, mode = "Romanized") }
                    ?.takeIf { it.size == sourceLines.size + wordInputs.size }
            enriched =
                withContext(Dispatchers.Default) {
                    val romanized = enriched.toMutableList()
                    var wordOffset = sourceLines.size
                    nonEmpty.forEachIndexed { i, (index, entry) ->
                        val serverWords =
                            entry.words?.takeIf { wordInputs.isNotEmpty() }?.let { words ->
                                serverRomanized?.subList(wordOffset, wordOffset + words.size).also { wordOffset += words.size }
                            }
                        val lineToRomanize = sourceLines[i]
                        if (romanized[index].romanizedText?.takeIf { it != lineToRomanize }?.isNotBlank() == true) {
                            // Preserve official provider transliteration
                            return@forEachIndexed
                        }
                        val serverLine = serverRomanized?.getOrNull(i)?.takeIf { it.isNotBlank() && it != lineToRomanize }
                        if (!entry.words.isNullOrEmpty()) {
                            val wordRoman =
                                if (serverLine != null && serverWords?.size == entry.words.size) {
                                    val guides = serverWords.map(LyricsRomanizer::stripAccents)
                                    val aligned = LyricsRomanizer.alignRomanizationAnchors(serverLine, guides, entry.words)
                                    serverLine to
                                        entry.words.mapIndexed { wordIndex, word ->
                                            word.copy(text = aligned.getOrNull(wordIndex)?.takeIf(String::isNotBlank) ?: guides[wordIndex])
                                        }
                                } else {
                                    LyricsRomanizer.romanizeWords(
                                        fullText = fullText,
                                        line = lineToRomanize,
                                        words = entry.words,
                                        enabledLanguages = enabledLanguages,
                                        cyrillicByLine = Settings.shared.lyricsRomanizeCyrillicByLine,
                                    )
                                }
                            if (wordRoman != null) {
                                val mainRomanText =
                                    wordRoman.second
                                        .filter { !it.isBackground }
                                        .joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }
                                        .trim()
                                        .ifBlank { wordRoman.first }
                                romanized[index] =
                                    romanized[index].copy(
                                        romanizedText = mainRomanText,
                                        romanizedWords = wordRoman.second,
                                    )
                            }
                        } else {
                            val roman =
                                serverLine
                                    ?: LyricsRomanizer.romanize(
                                        fullText = fullText,
                                        line = lineToRomanize,
                                        enabledLanguages = enabledLanguages,
                                        cyrillicByLine = Settings.shared.lyricsRomanizeCyrillicByLine,
                                    )
                            if (!roman.isNullOrBlank()) {
                                romanized[index] = romanized[index].copy(romanizedText = roman)
                            }
                        }
                    }
                    romanized
                }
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
            return runCatching {
                getSystemLanguage()
            }.getOrNull().orEmpty()
        }
        return configuredLanguage
    }

    private suspend fun loadCachedTranslation(
        videoId: String,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
    ): CachedLyricsTranslation? {
        val entity = databaseDao?.lyrics(videoId)?.firstOrNull() ?: return null
        return readCachedTranslation(entity, targetLanguage, translationStyle, sourceHash, configKey)
    }

    internal fun readCachedTranslation(
        entity: LyricsEntity,
        targetLanguage: String,
        translationStyle: String,
        sourceHash: String,
        configKey: String,
    ): CachedLyricsTranslation? {
        val valid =
            entity.translationLanguage == targetLanguage &&
                entity.translationMode == translationStyle &&
                entity.translationSourceHash == sourceHash &&
                entity.translationConfigKey == configKey
        if (!valid) return null
        if (entity.translationNotNeeded) return CachedLyricsTranslation(null)
        return decodeCachedTranslation(entity.translatedLyrics)?.let(::CachedLyricsTranslation)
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
                    videoId = videoId,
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
                provider = LOCAL_LYRICS_PROVIDER,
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
        const val PROVIDER_TIMEOUT_MS = 10_000L
    }
}

internal data class CachedLyricsTranslation(
    val result: LyricsAiResult?,
)

internal fun serverRomanizationLanguage(
    text: String,
    enabledLanguages: Set<String>,
): String? {
    val hasKana = text.any { it in '\u3040'..'\u30ff' }
    val hasHan = text.any { it in '\u3400'..'\u9fff' }
    return when {
        "Japanese" in enabledLanguages && (hasKana || (hasHan && "Chinese" !in enabledLanguages)) -> "Japanese"
        "Chinese" in enabledLanguages && hasHan -> "Chinese"
        else -> null
    }
}

internal fun lyricsTimingKind(entries: List<LyricsEntry>): LyricsTimingKind =
    when {
        entries.any { !it.words.isNullOrEmpty() } -> LyricsTimingKind.WORD_SYNCED
        entries.any { it.time > 0L } -> LyricsTimingKind.LINE_SYNCED
        else -> LyricsTimingKind.UNSYNCED
    }
