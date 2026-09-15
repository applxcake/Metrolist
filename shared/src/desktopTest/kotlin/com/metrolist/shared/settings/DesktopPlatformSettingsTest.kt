/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun unavailableSecretStorePersistsAndRestoresSecrets() {
        val tempDir =
            kotlin.io.path
                .createTempDirectory("metrolist-test-secrets")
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
