/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

import com.metrolist.shared.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.time.Clock

/** AutoEq / Equalizer APO filter types. Names match the legacy app's stored JSON. */
@Serializable
enum class FilterType { PK, LSC, HSC, LPQ, HPQ }

@Serializable
data class ParametricEqBand(
    val frequency: Double,
    val gain: Double,
    val q: Double = 1.41,
    val filterType: FilterType = FilterType.PK,
    val enabled: Boolean = true,
)

/** Field names mirror the legacy app's `SavedEQProfile` so its stored JSON decodes as-is. */
@Serializable
data class EqualizerProfile(
    val id: String,
    val name: String,
    val bands: List<ParametricEqBand>,
    val preamp: Double = 0.0,
    val source: String = "unknown",
    val rig: String = "unknown",
    val addedTimestamp: Long = 0L,
)

class InvalidEqualizerProfileException : IllegalArgumentException()

object EqualizerProfiles {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cache: Pair<String, List<EqualizerProfile>> = "" to emptyList()

    /** Newest first, like the legacy screen. */
    val profiles: List<EqualizerProfile>
        get() = decode(Settings.shared.equalizerProfilesJson)

    val activeProfileId: String?
        get() = Settings.shared.equalizerActiveProfileId.ifEmpty { null }

    /** Read by audio threads on every buffer; cheap because decoding is cached per stored JSON string. */
    val activeProfile: EqualizerProfile?
        get() = activeProfileId?.let { id -> profiles.firstOrNull { it.id == id } }

    fun setActive(profileId: String?) {
        Settings.shared.equalizerActiveProfileId = profileId.orEmpty()
    }

    fun delete(profileId: String) {
        save(profiles.filterNot { it.id == profileId })
        if (activeProfileId == profileId) setActive(null)
    }

    /** Adds or replaces [profile] by id and makes it active. */
    fun add(profile: EqualizerProfile) {
        val stamped = profile.copy(addedTimestamp = Clock.System.now().toEpochMilliseconds())
        save(listOf(stamped) + profiles.filterNot { it.id == profile.id })
        setActive(profile.id)
    }

    fun importText(
        fileName: String,
        content: String,
    ): EqualizerProfile {
        val (preamp, bands) = parseParametricEq(content) ?: throw InvalidEqualizerProfileException()
        val name = fileName.substringBeforeLast('.').removeSuffix(" ParametricEQ").ifBlank { fileName }
        val profile =
            EqualizerProfile(
                id = "custom_${Clock.System.now().toEpochMilliseconds()}_${name.hashCode()}",
                name = name,
                bands = bands,
                preamp = preamp,
            )
        add(profile)
        return profile
    }

    /** Returns false when [legacyJson] is absent or unreadable, so the caller leaves the legacy store untouched. */
    fun migrateLegacy(
        legacyJson: String?,
        legacyActiveId: String?,
    ): Boolean {
        if (Settings.shared.equalizerProfilesJson.isNotEmpty() || legacyJson.isNullOrBlank()) return false
        val legacy = runCatching { json.decodeFromString<List<EqualizerProfile>>(legacyJson) }.getOrNull() ?: return false
        save(legacy)
        setActive(legacyActiveId?.takeIf { id -> legacy.any { it.id == id } })
        return true
    }

    private fun save(profiles: List<EqualizerProfile>) {
        Settings.shared.equalizerProfilesJson = json.encodeToString(profiles.sortedByDescending { it.addedTimestamp })
    }

    private fun decode(raw: String): List<EqualizerProfile> {
        cache.let { (cachedRaw, cachedProfiles) -> if (cachedRaw === raw) return cachedProfiles }
        val decoded =
            if (raw.isEmpty()) {
                emptyList()
            } else {
                runCatching {
                    json.decodeFromString<List<EqualizerProfile>>(raw)
                }.getOrDefault(emptyList())
            }
        cache = raw to decoded
        return decoded
    }
}

private val filterTypes =
    mapOf(
        "PK" to FilterType.PK,
        "PEQ" to FilterType.PK,
        "LS" to FilterType.LSC,
        "LSC" to FilterType.LSC,
        "HS" to FilterType.HSC,
        "HSC" to FilterType.HSC,
        "LP" to FilterType.LPQ,
        "LPQ" to FilterType.LPQ,
        "HP" to FilterType.HPQ,
        "HPQ" to FilterType.HPQ,
    )

/**
 * Parses AutoEq `ParametricEQ.txt` / Equalizer APO text:
 * `Preamp: -6.0 dB` and `Filter 1: ON PK Fc 105 Hz Gain 5.5 dB Q 0.70`.
 * Returns null when nothing usable is found or values are out of range.
 */
fun parseParametricEq(content: String): Pair<Double, List<ParametricEqBand>>? {
    var preamp = 0.0
    val bands = mutableListOf<ParametricEqBand>()
    for (line in content.lineSequence()) {
        val tokens = line.trim().split(Regex("\\s+"))

        fun after(key: String) =
            tokens
                .indexOfFirst {
                    it.equals(key, ignoreCase = true)
                }.takeIf { it >= 0 }
                ?.let { tokens.getOrNull(it + 1)?.toDoubleOrNull() }
        when {
            tokens.first().equals("Preamp:", ignoreCase = true) -> {
                preamp = tokens.getOrNull(1)?.toDoubleOrNull() ?: return null
            }

            tokens.first().startsWith("Filter", ignoreCase = true) -> {
                if (tokens.none { it.equals("ON", ignoreCase = true) }) continue
                val type = tokens.firstNotNullOfOrNull { filterTypes[it.uppercase()] } ?: continue
                val frequency = after("Fc") ?: continue
                // Pass filters carry no gain; shelves without Q use the cookbook's S=1 slope (Q 0.707).
                val gain = after("Gain") ?: if (type == FilterType.LPQ || type == FilterType.HPQ) 0.0 else continue
                bands += ParametricEqBand(frequency, gain, after("Q") ?: 0.707, type)
            }
        }
    }
    val valid =
        bands.isNotEmpty() &&
            bands.size <= MAX_BANDS &&
            preamp in -50.0..50.0 &&
            bands.all { it.frequency in 1.0..100_000.0 && it.gain in -30.0..30.0 && it.q > 0.0 && it.q <= 20.0 }
    return if (valid) preamp to bands else null
}

private const val MAX_BANDS = 20
