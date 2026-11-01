/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

import com.metrolist.shared.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.math.round
import kotlin.time.Clock
import kotlin.uuid.Uuid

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

// Zero-gain peaking and shelf filters have identical numerator and denominator coefficients.
internal fun ParametricEqBand.isIdentity(): Boolean =
    !enabled || (gain == 0.0 && (filterType == FilterType.PK || filterType == FilterType.LSC || filterType == FilterType.HSC))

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
    val outputGainDb: Double? = null,
)

class InvalidEqualizerProfileException : IllegalArgumentException()

data class EqualizerConfiguration(
    val profile: EqualizerProfile?,
    val preampDb: Double,
) {
    val isIdentity: Boolean
        get() = preampDb == 0.0 && (profile == null || (profile.preamp == 0.0 && profile.bands.all { it.isIdentity() }))
}

enum class EqualizerPreset(
    val gains: List<Double>,
) {
    FLAT(List(10) { 0.0 }),
    BASS(listOf(6.0, 5.0, 4.0, 2.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
    TREBLE(listOf(0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 2.0, 3.0, 4.0, 5.0)),
    VOCAL(listOf(-3.0, -2.0, -1.0, 0.0, 2.0, 3.0, 3.0, 1.0, 0.0, -1.0)),
    ROCK(listOf(4.0, 3.0, 1.0, -1.0, -2.0, -1.0, 1.0, 2.0, 3.0, 4.0)),
    V_SHAPE(listOf(5.0, 4.0, 2.0, 0.0, -2.0, -2.0, 0.0, 2.0, 4.0, 5.0)),
    ;

    val profileId: String get() = "preset_${name.lowercase()}"
}

object EqualizerProfiles {
    private val customFrequencies = listOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var cache: Pair<String, List<EqualizerProfile>> = "" to emptyList()

    @Volatile private var currentCache: Pair<String, EqualizerProfile?> = "" to null

    val profiles: List<EqualizerProfile>
        get() = decode(Settings.shared.equalizerProfilesJson)

    private val workingProfile: EqualizerProfile?
        get() {
            val raw = Settings.shared.equalizerCurrentProfileJson
            currentCache.let { (cached, profile) -> if (cached == raw) return profile }
            val profile = if (raw.isEmpty()) null else runCatching { json.decodeFromString<EqualizerProfile>(raw) }.getOrNull()
            currentCache = raw to profile
            return profile
        }

    /** One serialized working profile keeps band and preamp edits together. */
    val selectedConfiguration: EqualizerConfiguration
        get() {
            workingProfile?.let { return EqualizerConfiguration(it, it.outputGainDb ?: Settings.shared.audioBoostDb.toDouble()) }
            val id = Settings.shared.equalizerActiveProfileId
            val profile = profiles.firstOrNull { it.id == id }
            return EqualizerConfiguration(profile, profile?.outputGainDb ?: Settings.shared.audioBoostDb.toDouble())
        }

    val configuration: EqualizerConfiguration
        get() = selectedConfiguration.takeIf { Settings.shared.equalizerEnabled } ?: EqualizerConfiguration(null, 0.0)

    val isEnabled: Boolean get() = Settings.shared.equalizerEnabled && (activeProfile != null || selectedConfiguration.preampDb != 0.0)

    fun setEnabled(enabled: Boolean) {
        Settings.shared.equalizerEnabled = enabled
    }

    fun ensureDefaultProfile() {
        if (activeProfile != null) return
        val profile =
            presetProfile(EqualizerPreset.FLAT, EqualizerPreset.FLAT.name)
                .copy(outputGainDb = Settings.shared.audioBoostDb.toDouble())
        activate(profile, Settings.shared.equalizerEnabled)
    }

    val activeProfile: EqualizerProfile? get() = selectedConfiguration.profile
    val activeProfileId: String? get() = activeProfile?.id

    val hasUnsavedChanges: Boolean
        get() {
            val current = selectedConfiguration
            val profile = current.profile ?: return current.preampDb != 0.0
            val preset = EqualizerPreset.entries.firstOrNull { it.profileId == profile.id }
            val baseline = preset?.let { presetProfile(it, profile.name) } ?: profiles.firstOrNull { it.id == profile.id }
            return baseline != profile.copy(outputGainDb = current.preampDb)
        }

    fun setActive(profileId: String?) {
        val profile = profiles.firstOrNull { it.id == profileId }
        if (profile != null) {
            activate(profile)
        } else {
            Settings.shared.equalizerActiveProfileId = ""
            Settings.shared.equalizerCurrentProfileJson = ""
        }
    }

    fun delete(profileId: String) {
        val active = activeProfileId == profileId
        save(profiles.filterNot { it.id == profileId })
        if (active) setActive(null)
    }

    /** Imports and new named profiles are saved immediately; live edits use [editCurrent]. */
    fun add(
        profile: EqualizerProfile,
        enabled: Boolean = true,
    ) {
        val imported = if (profiles.any { it.id == profile.id }) profile.copy(id = "${profile.id}:${Uuid.random()}") else profile
        saveAndActivate(imported, enabled)
    }

    private fun saveAndActivate(
        profile: EqualizerProfile,
        enabled: Boolean = true,
    ) {
        val stamped =
            profile.copy(
                addedTimestamp = Clock.System.now().toEpochMilliseconds(),
                outputGainDb =
                    (
                        profile.outputGainDb
                            ?: Settings.shared.audioBoostDb.toDouble()
                    ).coerceIn(MIN_AUDIO_PREAMP_DB, MAX_AUDIO_BOOST_DB),
            )
        save(listOf(stamped) + profiles.filterNot { it.id == profile.id })
        activate(stamped, enabled)
    }

    fun createCustom(name: String): EqualizerProfile {
        // Keep the user's current preamp instead of resetting it with the new flat bands.
        add(newCustom(name).copy(outputGainDb = null))
        return checkNotNull(activeProfile)
    }

    fun activatePreset(
        preset: EqualizerPreset,
        name: String,
    ) {
        activate(presetProfile(preset, name))
    }

    private fun presetProfile(
        preset: EqualizerPreset,
        name: String,
    ): EqualizerProfile =
        EqualizerProfile(
            id = preset.profileId,
            name = name,
            bands = customFrequencies.zip(preset.gains) { frequency, gain -> ParametricEqBand(frequency, gain, q = 1.0) },
            source = "preset",
            outputGainDb = 0.0,
        )

    fun editCurrent(profile: EqualizerProfile) {
        require(profile.id == activeProfileId)
        Settings.shared.equalizerCurrentProfileJson = json.encodeToString(profile.copy(outputGainDb = selectedConfiguration.preampDb))
    }

    fun resetBand(index: Int) {
        val current = activeProfile ?: return
        if (index !in current.bands.indices) return
        val original = originalBands(current)?.getOrNull(index) ?: return
        editCurrent(current.copy(bands = current.bands.toMutableList().apply { this[index] = original }))
    }

    fun resetAllBands() {
        val current = activeProfile ?: return
        val originals = originalBands(current) ?: return
        editCurrent(current.copy(bands = originals))
    }

    private fun originalBands(current: EqualizerProfile): List<ParametricEqBand>? =
        profiles.firstOrNull { it.id == current.id }?.bands
            ?: EqualizerPreset.entries.firstOrNull { it.profileId == current.id }?.let { preset ->
                customFrequencies.zip(preset.gains) { frequency, gain -> ParametricEqBand(frequency, gain, q = 1.0) }
            }

    fun setPreamp(db: Double) {
        // Slider steps land on float noise such as -0.9999995; store the half-dB step itself.
        val bounded = (round(db * 2) / 2).coerceIn(MIN_AUDIO_PREAMP_DB, MAX_AUDIO_BOOST_DB)
        val current = activeProfile
        Settings.shared.audioBoostDb = bounded.toFloat()
        if (current != null) Settings.shared.equalizerCurrentProfileJson = json.encodeToString(current.copy(outputGainDb = bounded))
    }

    fun saveCurrent(
        name: String,
        saveAs: Boolean = false,
    ): EqualizerProfile {
        require(name.isNotBlank())
        val current = selectedConfiguration
        val profile = current.profile ?: newCustom(name)
        val existing = profiles.any { it.id == profile.id }
        val saved =
            profile.copy(
                id = if (existing && !saveAs) profile.id else "custom_${Uuid.random()}",
                name = name.trim(),
                outputGainDb = current.preampDb.coerceIn(MIN_AUDIO_PREAMP_DB, MAX_AUDIO_BOOST_DB),
            )
        saveAndActivate(saved, Settings.shared.equalizerEnabled)
        return checkNotNull(activeProfile)
    }

    private fun newCustom(name: String): EqualizerProfile {
        require(name.isNotBlank())
        return EqualizerProfile(
            id = "custom_${Uuid.random()}",
            name = name.trim(),
            bands = customFrequencies.map { ParametricEqBand(it, 0.0, q = 1.0) },
            source = "custom",
            outputGainDb = 0.0,
        )
    }

    private fun activate(
        profile: EqualizerProfile,
        enabled: Boolean = true,
    ) {
        val bounded =
            profile.copy(
                outputGainDb =
                    (profile.outputGainDb ?: Settings.shared.audioBoostDb.toDouble()).coerceIn(
                        MIN_AUDIO_PREAMP_DB,
                        MAX_AUDIO_BOOST_DB,
                    ),
            )
        Settings.shared.audioBoostDb = checkNotNull(bounded.outputGainDb).toFloat()
        Settings.shared.equalizerActiveProfileId = bounded.id
        Settings.shared.equalizerEnabled = enabled
        Settings.shared.equalizerCurrentProfileJson = json.encodeToString(bounded)
    }

    fun importText(
        fileName: String,
        content: String,
    ): EqualizerProfile {
        val (preamp, bands) = parseParametricEq(content) ?: throw InvalidEqualizerProfileException()
        val name = fileName.substringBeforeLast('.').removeSuffix(" ParametricEQ").ifBlank { fileName }
        val profile = EqualizerProfile("custom_${Uuid.random()}", name, bands, preamp = preamp, outputGainDb = 0.0)
        add(profile)
        return checkNotNull(activeProfile)
    }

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
        cache.let { (cachedRaw, cachedProfiles) -> if (cachedRaw == raw) return cachedProfiles }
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
            bands.all {
                it.frequency in 1.0..100_000.0 && it.gain in MIN_EQUALIZER_BAND_GAIN_DB..MAX_EQUALIZER_BAND_GAIN_DB && it.q > 0.0 &&
                    it.q <= 20.0
            }
    return if (valid) preamp to bands else null
}

private const val MAX_BANDS = 20

const val MIN_EQUALIZER_BAND_GAIN_DB = -30.0
const val MAX_EQUALIZER_BAND_GAIN_DB = 30.0
