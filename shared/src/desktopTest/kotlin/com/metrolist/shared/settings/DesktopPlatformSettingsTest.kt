/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import java.io.File
import java.util.Properties
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopPlatformSettingsTest {
    @Test
    fun mergeFallbackSecretsCopiesAllFallbackEntries() {
        val secure =
            Properties().apply {
                setProperty("existingKey", "existingValue")
                setProperty("overrideKey", "oldValue")
            }
        val fallback =
            Properties().apply {
                setProperty("overrideKey", "newValue")
                setProperty("newKey", "addedValue")
            }

        mergeFallbackSecrets(secure, fallback)

        assertEquals("existingValue", secure.getProperty("existingKey"))
        assertEquals("newValue", secure.getProperty("overrideKey"))
        assertEquals("addedValue", secure.getProperty("newKey"))
    }

    @Test
    fun migratesAndRoutesDesktopSpotifySessionOutsidePublicSettings() {
        val tempDir =
            createTempDirectory("metrolist-spotify-settings")
                .toFile()
        try {
            val settingsFile = File(tempDir, "settings.properties").apply { writeText("spotifySession=own-cookie\n") }
            val public = Properties().apply { setProperty("spotifySession", "own-cookie") }
            val secrets = UnavailableSecretStore(File(tempDir, "secrets.properties"), RuntimeException("Test fallback"))

            migratePublicSecrets(public, secrets, settingsFile)
            assertFalse(public.containsKey("spotifySession"))
            assertFalse(settingsFile.readText().contains("own-cookie"))
            assertEquals("own-cookie", secrets.get("spotifySession"))

            val settings = DesktopFileSettings(settingsFile, public, secrets)
            settings.putString("spotifySession", "updated-cookie")
            assertEquals("updated-cookie", settings.getString("spotifySession", ""))
            assertEquals("updated-cookie", secrets.get("spotifySession"))
            assertFalse(settingsFile.readText().contains("updated-cookie"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun recoversPendingPublicSettingsAndPromotesThemOnNextWrite() {
        val tempDir = createTempDirectory("metrolist-pending-settings").toFile()
        try {
            val settingsFile = File(tempDir, "settings.properties").apply { writeText("themeMode=0\n") }
            val pendingFile = File(tempDir, ".settings.properties.pending").apply { writeText("themeMode=2\n") }
            val public = loadPublicProperties(settingsFile)
            assertEquals("2", public.getProperty("themeMode"))

            val secrets = UnavailableSecretStore(File(tempDir, "secrets.properties"), RuntimeException("Test fallback"))
            DesktopFileSettings(settingsFile, public, secrets).apply {
                putString("shuffleEnabled", "true")
                flush()
            }

            assertFalse(pendingFile.exists())
            val reloaded = loadPublicProperties(settingsFile)
            assertEquals("2", reloaded.getProperty("themeMode"))
            assertEquals("true", reloaded.getProperty("shuffleEnabled"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun coalescedWritesFlushTheLatestValuesAndRemovals() {
        val tempDir = createTempDirectory("metrolist-coalesced-settings").toFile()
        try {
            val file = File(tempDir, "settings.properties")
            val secrets = UnavailableSecretStore(File(tempDir, "secrets.properties"), RuntimeException("Test fallback"))
            val settings = DesktopFileSettings(file, Properties(), secrets)
            settings.flush()
            assertFalse(file.exists())
            repeat(1000) { settings.putInt("position", it) }
            settings.putString("removed", "value")
            settings.remove("removed")
            assertEquals(999, settings.getInt("position", -1))
            settings.flush()
            val persisted = loadPublicProperties(file)
            assertEquals("999", persisted.getProperty("position"))
            assertFalse(persisted.containsKey("removed"))
            settings.clear()
            settings.putString("queue", "latest")
            settings.flush()
            assertEquals(setOf("queue"), loadPublicProperties(file).stringPropertyNames())
            assertEquals("latest", loadPublicProperties(file).getProperty("queue"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun unavailableSecretStorePersistsAndRestoresSecrets() {
        val tempDir =
            createTempDirectory("metrolist-test-secrets")
                .toFile()
        try {
            val secretsFile = java.io.File(tempDir, "secrets.properties")
            val store = UnavailableSecretStore(secretsFile, RuntimeException("Test failure"))

            store.put("innerTubeCookie", "test-cookie-123")
            store.put("discordAccessToken", "test-discord-token")
            store.flush()

            assertTrue(secretsFile.exists())
            assertTrue(secretsFile.length() > 0L)

            val reloadedStore = UnavailableSecretStore(secretsFile, RuntimeException("Test reload"))
            assertEquals("test-cookie-123", reloadedStore.get("innerTubeCookie"))
            assertEquals("test-discord-token", reloadedStore.get("discordAccessToken"))

            reloadedStore.clear()
            reloadedStore.flush()

            val clearedStore = UnavailableSecretStore(secretsFile, RuntimeException("Test cleared"))
            assertNull(clearedStore.get("innerTubeCookie"))
            assertNull(clearedStore.get("discordAccessToken"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
