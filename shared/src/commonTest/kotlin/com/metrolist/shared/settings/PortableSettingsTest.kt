package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.russhwolf.settings.Settings as KmpSettings

class PortableSettingsTest {
    @Test
    fun sentryReportingDefaultsEnabledAndPersistsOptOut() {
        val backing = FakeSettings()

        assertTrue(Settings(backing).sentryEnabled)
        Settings(backing).sentryEnabled = false

        assertFalse(Settings(backing).sentryEnabled)
    }

    @Test
    fun hidePodcastsIsPersisted() {
        val backing = FakeSettings()

        Settings(backing).hidePodcasts = true

        assertTrue(Settings(backing).hidePodcasts)
    }

    @Test
    fun songVisibilityFiltersUseSafeDefaultsAndPersist() {
        val backing = FakeSettings()
        val defaults = Settings(backing)

        assertFalse(defaults.explicitOnly)
        assertFalse(defaults.hideShortSongs)
        assertEquals(30, defaults.minimumSongDurationSeconds)

        defaults.explicitOnly = true
        defaults.hideShortSongs = true
        defaults.minimumSongDurationSeconds = 45

        val restored = Settings(backing)
        assertTrue(restored.explicitOnly)
        assertTrue(restored.hideShortSongs)
        assertEquals(45, restored.minimumSongDurationSeconds)
    }

    @Test
    fun hiddenLibraryItemsRemainPortableUnderLegacySettingKey() {
        val settings = Settings(FakeSettings())
        settings.hiddenLibraryPlaylistsJson = "[{\"type\":\"album\",\"id\":\"album-id\",\"title\":\"Album\"}]"

        val entry = settings.exportPortableSettings().entries.single { it.key == "hiddenLibraryPlaylistsJson" }

        assertEquals(settings.hiddenLibraryPlaylistsJson, entry.value)
    }

    @Test
    fun exportIncludesCredentialsAndPrivateIntegrationData() {
        val settings = Settings(FakeSettings())
        settings.dynamicTheme = false
        settings.materialYouEnabled = false
        settings.androidActiveFontId = "lato"
        settings.innerTubeCookie = "youtube-secret"
        settings.lastFmSession = "lastfm-secret"
        settings.listenBrainzToken = "listenbrainz-secret"
        settings.lyricsAiApiKey = "api-secret"
        settings.discordUsername = "private-discord-name"
        settings.listenTogetherDesktopSession = "room-secret"
        settings.listenTogetherUsername = "room-user"
        settings.listenTogetherBlockedUsers = "blocked-user"

        val backup = settings.exportPortableSettings()

        assertTrue(backup.entries.any { it.key == "dynamicTheme" && it.value == "false" })
        assertTrue(backup.entries.any { it.key == "materialYouEnabled" && it.value == "false" })
        assertTrue(backup.entries.any { it.key == "androidActiveFontId" && it.value == "lato" })
        assertTrue(backup.entries.any { it.key == "innerTubeCookie" && it.value == "youtube-secret" })
        assertTrue(backup.entries.any { it.key == "lastFmSession" && it.value == "lastfm-secret" })
        assertTrue(backup.entries.any { it.key == "listenBrainzToken" && it.value == "listenbrainz-secret" })
        assertTrue(backup.entries.any { it.key == "lyricsAiApiKey" && it.value == "api-secret" })
        assertTrue(backup.entries.any { it.key == "discordUsername" && it.value == "private-discord-name" })
        assertTrue(backup.entries.any { it.key == "listenTogetherDesktopSession" && it.value == "room-secret" })
    }

    @Test
    fun importRestoresSensitiveEntries() {
        val backing = FakeSettings()
        val settings = Settings(backing)

        settings.importPortableSettings(
            PortableSettings(
                entries =
                    listOf(
                        PortableSetting("contentCountry", SettingType.STRING, "DE"),
                        PortableSetting("innerTubeCookie", SettingType.STRING, "stolen-cookie"),
                        PortableSetting("listenBrainzToken", SettingType.STRING, "stolen-token"),
                    ),
            ),
        )

        val restored = Settings(backing)
        assertEquals("DE", restored.contentCountry)
        assertEquals("stolen-cookie", restored.innerTubeCookie)
        assertEquals("stolen-token", restored.listenBrainzToken)
    }

    @Test
    fun stringBackedDesktopSettingsKeepDeclaredTypes() {
        val desktop =
            Settings(FakeSettings(stringBacked = true)).apply {
                dynamicTheme = false
                maxSongCacheSize = 2048
                volume = 0.5f
            }
        val backup = desktop.exportPortableSettings()
        val androidBacking = FakeSettings()
        Settings(androidBacking).importPortableSettings(backup)
        val restored = Settings(androidBacking)

        assertFalse(restored.dynamicTheme)
        assertEquals(2048, restored.maxSongCacheSize)
        assertEquals(0.5f, restored.volume)
    }

    @Test
    fun importPreservesDestinationOnlySettingsMissingFromBackup() {
        val backing = FakeSettings()
        val settings =
            Settings(backing).apply {
                windowPlacement = "Floating"
                androidMiniPlayerVisible = false
            }

        settings.importPortableSettings(
            PortableSettings(entries = listOf(PortableSetting("contentCountry", SettingType.STRING, "DE"))),
        )

        val restored = Settings(backing)
        assertEquals("DE", restored.contentCountry)
        assertEquals("Floating", restored.windowPlacement)
        assertFalse(restored.androidMiniPlayerVisible)
    }

    @Test
    fun desktopOnboardingCompletionIsInstallLocal() {
        val settings =
            Settings(FakeSettings()).apply {
                desktopOnboardingComplete = true
                desktopOnboardingInitialized = true
                desktopPendingOnboardingSentryConsent = "false"
            }

        assertFalse(settings.exportPortableSettings().entries.any { it.key == "desktopOnboardingComplete" })
        assertFalse(settings.exportPortableSettings().entries.any { it.key == "desktopOnboardingInitialized" })
        assertFalse(settings.exportPortableSettings().entries.any { it.key == "desktopPendingOnboardingSentryConsent" })
    }

    @Test
    fun discordOAuthTokensAreNotPortable() {
        val settings =
            Settings(FakeSettings()).apply {
                discordAccessToken = "access-token"
                discordRefreshToken = "refresh-token"
            }

        val exportedKeys = settings.exportPortableSettings().entries.mapTo(mutableSetOf()) { it.key }

        assertFalse("discordAccessToken" in exportedKeys)
        assertFalse("discordRefreshToken" in exportedKeys)
    }

    @Test
    fun malformedPortableSettingsAreRejectedBeforeMutation() {
        val backing = FakeSettings()
        val settings = Settings(backing).apply { contentCountry = "US" }

        kotlin.test.assertFailsWith<IllegalArgumentException> {
            settings.importPortableSettings(
                PortableSettings(
                    entries =
                        listOf(
                            PortableSetting("contentCountry", SettingType.STRING, "DE"),
                            PortableSetting("dynamicTheme", SettingType.BOOLEAN, "not-a-boolean"),
                        ),
                ),
            )
        }

        assertEquals("US", Settings(backing).contentCountry)
    }

    @Test
    fun legacySettingsMapAliasesAndKeepSecrets() {
        val settings = Settings(FakeSettings())
        val portable =
            settings.portableSettingsFromLegacy(
                mapOf(
                    "crossfadeDurationFloat" to 3.5f,
                    "innerTubeCookie" to "secret-cookie",
                    "listenTogetherUsername" to "private-user",
                ),
            )

        assertFalse(portable.entries.any { it.key == "newPlayerDesign" })
        assertTrue(portable.entries.any { it.key == "crossfadeDuration" && it.value == "3.5" })
        assertTrue(portable.entries.any { it.key == "innerTubeCookie" && it.value == "secret-cookie" })
        assertTrue(portable.entries.any { it.key == "listenTogetherUsername" && it.value == "private-user" })
    }
}

private class FakeSettings(
    private val stringBacked: Boolean = false,
) : KmpSettings {
    private val values = mutableMapOf<String, Any>()
    override val keys get() = values.keys
    override val size get() = values.size

    override fun clear() = values.clear()

    override fun remove(key: String) {
        values.remove(key)
    }

    override fun hasKey(key: String) = key in values

    override fun putInt(
        key: String,
        value: Int,
    ) = put(key, value)

    override fun getInt(
        key: String,
        defaultValue: Int,
    ) = getIntOrNull(key) ?: defaultValue

    override fun getIntOrNull(key: String) = (values[key] as? Int) ?: values[key]?.toString()?.toIntOrNull()

    override fun putLong(
        key: String,
        value: Long,
    ) = put(key, value)

    override fun getLong(
        key: String,
        defaultValue: Long,
    ) = getLongOrNull(key) ?: defaultValue

    override fun getLongOrNull(key: String) = (values[key] as? Long) ?: values[key]?.toString()?.toLongOrNull()

    override fun putString(
        key: String,
        value: String,
    ) {
        values[key] = value
    }

    override fun getString(
        key: String,
        defaultValue: String,
    ) = values[key] as? String ?: defaultValue

    override fun getStringOrNull(key: String) = values[key] as? String

    override fun putFloat(
        key: String,
        value: Float,
    ) = put(key, value)

    override fun getFloat(
        key: String,
        defaultValue: Float,
    ) = getFloatOrNull(key) ?: defaultValue

    override fun getFloatOrNull(key: String) = (values[key] as? Float) ?: values[key]?.toString()?.toFloatOrNull()

    override fun putDouble(
        key: String,
        value: Double,
    ) = put(key, value)

    override fun getDouble(
        key: String,
        defaultValue: Double,
    ) = getDoubleOrNull(key) ?: defaultValue

    override fun getDoubleOrNull(key: String) = (values[key] as? Double) ?: values[key]?.toString()?.toDoubleOrNull()

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = put(key, value)

    override fun getBoolean(
        key: String,
        defaultValue: Boolean,
    ) = getBooleanOrNull(key) ?: defaultValue

    override fun getBooleanOrNull(key: String) = (values[key] as? Boolean) ?: values[key]?.toString()?.toBooleanStrictOrNull()

    private fun put(
        key: String,
        value: Any,
    ) {
        values[key] = if (stringBacked) value.toString() else value
    }
}
