package com.metrolist.shared.equalizer

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EqualizerTest {
    @BeforeTest
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun tearDown() = Settings.replaceSharedForTest(null)

    @Test
    fun parsesAutoEqProfile() {
        val (preamp, bands) =
            parseParametricEq(
                """
                Preamp: -6.0 dB
                Filter 1: ON LSC Fc 105 Hz Gain 5.5 dB Q 0.70
                Filter 2: ON PK Fc 180 Hz Gain -3.3 dB Q 0.57
                Filter 3: OFF PK Fc 900 Hz Gain 3.0 dB Q 1.00
                Filter 4: ON HSC Fc 10000 Hz Gain -1.1 dB Q 0.70
                Filter 5: ON HP Fc 20 Hz
                """.trimIndent(),
            )!!
        assertEquals(-6.0, preamp)
        assertEquals(listOf(FilterType.LSC, FilterType.PK, FilterType.HSC, FilterType.HPQ), bands.map { it.filterType })
        assertEquals(ParametricEqBand(180.0, -3.3, 0.57, FilterType.PK), bands[1])
    }

    @Test
    fun rejectsNonProfileText() {
        assertNull(parseParametricEq("hello world"))
        assertNull(parseParametricEq("Filter 1: ON PK Fc 100 Hz Gain 90 dB Q 1"))
    }

    @Test
    fun migratesLegacyProfilesOnce() {
        val legacyJson =
            """
            [{"id":"custom_1","name":"Unboost bass","deviceModel":"Unboost bass","preamp":-1.5,
              "bands":[{"frequency":100.0,"gain":-4.0,"q":0.7,"filterType":"LSC","enabled":true}],
              "source":"unknown","rig":"unknown","isCustom":true,"isActive":false,"addedTimestamp":10},
             {"id":"sony_0","name":"Sony WH-1000XM4","deviceModel":"Sony WH-1000XM4",
              "bands":[{"frequency":1000.0,"gain":2.0}],"source":"oratory1990","rig":"GRAS 43AG-7",
              "isCustom":true,"addedTimestamp":20}]
            """.trimIndent()

        assertTrue(EqualizerProfiles.migrateLegacy(legacyJson, "custom_1"))

        assertEquals(listOf("sony_0", "custom_1"), EqualizerProfiles.profiles.map { it.id })
        assertEquals("custom_1", EqualizerProfiles.activeProfile?.id)
        assertEquals(-1.5, EqualizerProfiles.activeProfile?.preamp)

        EqualizerProfiles.delete("sony_0")
        assertFalse(EqualizerProfiles.migrateLegacy(legacyJson, "custom_1"))
        assertEquals(listOf("custom_1"), EqualizerProfiles.profiles.map { it.id })
    }

    @Test
    fun unreadableLegacyDataIsNotMigrated() {
        assertFalse(EqualizerProfiles.migrateLegacy("{broken", null))
        assertEquals("", Settings.shared.equalizerProfilesJson)
    }

    @Test
    fun deletingActiveProfileDisablesEqualizer() {
        val profile = EqualizerProfiles.importText("Bass ParametricEQ.txt", "Filter 1: ON PK Fc 100 Hz Gain 3 dB Q 1")
        assertEquals("Bass", profile.name)
        assertEquals(profile.id, EqualizerProfiles.activeProfileId)

        EqualizerProfiles.delete(profile.id)

        assertNull(EqualizerProfiles.activeProfile)
        assertTrue(EqualizerProfiles.profiles.isEmpty())
    }

    @Test
    fun peakingFilterBoostsCenterFrequencyOnly() {
        val profile = EqualizerProfile("p", "p", listOf(ParametricEqBand(1000.0, 6.0, 1.0)))
        assertEquals(6.0, gainDb(profile, 1000.0), 0.2)
        assertEquals(0.0, gainDb(profile, 10_000.0), 0.3)
    }

    @Test
    fun shelvesAndPreampApply() {
        val profile =
            EqualizerProfile(
                "p",
                "p",
                listOf(ParametricEqBand(200.0, -6.0, 0.707, FilterType.LSC), ParametricEqBand(8000.0, 4.0, 0.707, FilterType.HSC)),
                preamp = -2.0,
            )
        assertEquals(-8.0, gainDb(profile, 30.0), 0.3)
        assertEquals(-2.0, gainDb(profile, 1500.0), 0.5)
        assertEquals(2.0, gainDb(profile, 18_000.0), 0.3)
    }

    @Test
    fun disabledEqualizerPassesAudioThrough() {
        val eq = ParametricEqualizer(48_000, 2)
        assertFalse(eq.update(null))
        assertEquals(0.25, eq.process(0.25, 1))
    }

    @Test
    fun parsesAutoEqIndexAndSearchesModels() {
        val entries =
            parseAutoEqIndex(
                """
                # Index
                - [Sony WH-1000XM4](./oratory1990/over-ear/Sony%20WH-1000XM4) by oratory1990
                - [Sony WH-1000XM4 (ANC Off)](./crinacle/GRAS%2043AG-7%20over-ear/Sony%20WH-1000XM4%20(ANC%20Off)) by crinacle on GRAS 43AG-7
                - [Sennheiser HD 600](./oratory1990/over-ear/Sennheiser%20HD%20600) by oratory1990
                """.trimIndent(),
            )
        assertEquals(
            AutoEqEntry(
                "Sony WH-1000XM4 (ANC Off)",
                "crinacle",
                "GRAS 43AG-7",
                "over-ear",
                "crinacle/GRAS%2043AG-7%20over-ear/Sony%20WH-1000XM4%20(ANC%20Off)",
            ),
            entries[1],
        )
        assertNull(entries[0].rig)

        val models = groupAutoEqModels(entries)
        assertEquals(listOf("Sennheiser HD 600", "Sony WH-1000XM4"), models.map { it.name })
        assertEquals(2, models[1].entries.size)
        assertEquals(listOf("Sony WH-1000XM4"), searchAutoEqModels(models, "sony 1000xm4").map { it.name })
        assertEquals(listOf("Sennheiser HD 600"), searchAutoEqModels(models, "hd 600").map { it.name })
    }

    private fun gainDb(
        profile: EqualizerProfile,
        frequency: Double,
    ): Double {
        val sampleRate = 48_000
        val eq = ParametricEqualizer(sampleRate, 1).apply { update(profile) }
        val samples = sampleRate / 2
        var sumIn = 0.0
        var sumOut = 0.0
        for (i in 0 until samples) {
            val x = 0.1 * sin(2 * PI * frequency * i / sampleRate)
            val y = eq.process(x, 0)
            // Skip the filter's settling time.
            if (i > samples / 2) {
                sumIn += x * x
                sumOut += y * y
            }
        }
        return 20 * log10(sqrt(sumOut / sumIn))
    }
}
