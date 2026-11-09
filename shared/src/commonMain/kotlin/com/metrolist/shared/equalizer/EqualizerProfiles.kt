/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

import com.metrolist.shared.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt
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

internal val ParametricEqBand.supportsGain: Boolean
    get() = filterType == FilterType.PK || filterType == FilterType.LSC || filterType == FilterType.HSC

internal fun ParametricEqBand.withAdjustedGain(gain: Double): ParametricEqBand =
    if (!supportsGain || gain == this.gain) this else copy(gain = (round(gain * 2) / 2).coerceIn(-30.0, 30.0))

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

/** Logarithmic starting layout; persisted profiles retain their own frequencies and band count. */
fun createEqualizerBands(
    count: Int = 10,
    minFrequency: Double = 20.0,
    maxFrequency: Double = 20_000.0,
): List<ParametricEqBand> {
    require(count in 1..MAX_EQUALIZER_BANDS)
    require(minFrequency.isFinite() && maxFrequency.isFinite() && minFrequency > 0.0 && maxFrequency > minFrequency)
    val ratio = (maxFrequency / minFrequency).pow(1.0 / count)
    // Use cell centers and derive Q from each cell's bandwidth.
    val q = sqrt(ratio) / (ratio - 1.0)
    return List(count) { index -> ParametricEqBand(minFrequency * ratio.pow(index + 0.5), 0.0, q) }
}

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

    /** The selected settings remain available to the editor while processing is disabled. */
    val selectedConfiguration: EqualizerConfiguration
        get() {
            workingProfile?.let { return EqualizerConfiguration(it, it.outputGainDb ?: Settings.shared.audioBoostDb.toDouble()) }
            val id = Settings.shared.equalizerActiveProfileId
            val profile = profiles.firstOrNull { it.id == id }
            return EqualizerConfiguration(profile, profile?.outputGainDb ?: Settings.shared.audioBoostDb.toDouble())
        }

    /** Audio backends observe one complete profile snapshot or a true bypass. */
    val configuration: EqualizerConfiguration
        get() = selectedConfiguration.takeIf { Settings.shared.equalizerEnabled } ?: EqualizerConfiguration(null, 0.0)

    val isEnabled: Boolean
        get() = Settings.shared.equalizerEnabled && (activeProfile != null || selectedConfiguration.preampDb != 0.0)

    fun setEnabled(enabled: Boolean) {
        Settings.shared.equalizerEnabled = enabled
    }

    fun ensureDefaultProfile() {
        if (activeProfile != null) return
        activate(
            presetProfile(EqualizerPreset.FLAT, EqualizerPreset.FLAT.name).copy(
                outputGainDb = Settings.shared.audioBoostDb.toDouble(),
            ),
            Settings.shared.equalizerEnabled,
        )
    }

    val activeProfile: EqualizerProfile? get() = selectedConfiguration.profile
    val activeProfileId: String? get() = activeProfile?.id

    val hasUnsavedChanges: Boolean
        get() {
            val current = selectedConfiguration
            val profile = current.profile ?: return current.preampDb != 0.0
            val baseline = baselineProfile(profile)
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
        if (active) {
            setEnabled(false)
            setActive(null)
        }
    }

    /** Imports and new named profiles are saved immediately; live edits use [editCurrent]. */
    fun add(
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

    fun importProfile(profile: EqualizerProfile) {
        add(profile.copy(id = "custom_${Uuid.random()}"))
    }

    fun createCustom(name: String): EqualizerProfile {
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
    ) = EqualizerProfile(
        id = preset.profileId,
        name = name,
        bands = createEqualizerBands(preset.gains.size).zip(preset.gains) { band, gain -> band.copy(gain = gain) },
        source = "preset",
        outputGainDb = 0.0,
    )

    fun editCurrent(profile: EqualizerProfile) {
        require(profile.id == activeProfileId)
        Settings.shared.equalizerCurrentProfileJson = json.encodeToString(profile.copy(outputGainDb = selectedConfiguration.preampDb))
    }

    /** Insert into the widest logarithmic gap without moving existing filters. */
    fun addBand(
        minFrequency: Double,
        maxFrequency: Double,
    ) {
        require(minFrequency.isFinite() && maxFrequency.isFinite() && minFrequency > 0.0 && maxFrequency > minFrequency)
        val current = activeProfile ?: return
        if (current.bands.size >= MAX_EQUALIZER_BANDS) return
        val boundaries =
            (
                listOf(minFrequency, maxFrequency) +
                    current.bands
                        .map { it.frequency }
                        .filter { it in minFrequency..maxFrequency }
            ).sorted()
        val (low, high) = boundaries.zipWithNext().maxBy { (low, high) -> high / low }
        val band = ParametricEqBand(sqrt(low * high), 0.0, q = sqrt(low * high) / (high - low))
        editCurrent(current.copy(bands = current.bands + band))
    }

    fun removeBand(index: Int) {
        val current = activeProfile ?: return
        require(index in current.bands.indices)
        editCurrent(current.copy(bands = current.bands.filterIndexed { bandIndex, _ -> bandIndex != index }))
    }

    fun setPreamp(db: Double) {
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
        add(saved, Settings.shared.equalizerEnabled)
        return checkNotNull(activeProfile)
    }

    fun resetBand(index: Int) {
        val current = activeProfile ?: return
        require(index in current.bands.indices)
        val original = baselineProfile(current)?.bands?.getOrNull(index) ?: current.bands[index].copy(gain = 0.0)
        val updated = current.bands.toMutableList()
        updated[index] = original
        editCurrent(current.copy(bands = updated))
    }

    fun resetAllBands() {
        val current = activeProfile ?: return
        val original = baselineProfile(current) ?: return
        editCurrent(current.copy(bands = original.bands))
    }

    fun bandHasChanges(index: Int): Boolean {
        val current = activeProfile ?: return false
        val band = current.bands.getOrNull(index) ?: return false
        return band != baselineProfile(current)?.bands?.getOrNull(index)
    }

    private fun baselineProfile(profile: EqualizerProfile): EqualizerProfile? {
        val preset = EqualizerPreset.entries.firstOrNull { it.profileId == profile.id }
        return preset?.let { presetProfile(it, profile.name) } ?: profiles.firstOrNull { it.id == profile.id }
    }

    private fun newCustom(name: String): EqualizerProfile {
        require(name.isNotBlank())
        return EqualizerProfile(
            id = "custom_${Uuid.random()}",
            name = name.trim(),
            bands = createEqualizerBands(),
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
            bands.size <= MAX_EQUALIZER_BANDS &&
            preamp in -50.0..50.0 &&
            bands.all { it.frequency in 1.0..100_000.0 && it.gain in -30.0..30.0 && it.q > 0.0 && it.q <= 20.0 }
    return if (valid) preamp to bands else null
}

const val MAX_EQUALIZER_BANDS = 20
