/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.update

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopUpdateManagerTest {
    @Test
    fun releaseListSupportsPrereleaseOnlyRepositoriesAndStableInstallerSelection() {
        val candidates = """[
            {"tag_name":"nightly","draft":false,"prerelease":true,"assets":[]},
            {"tag_name":"v14.0.0-rc7","draft":false,"prerelease":true,"assets":[]},
            {"tag_name":"v14.0.0-rc10","draft":false,"prerelease":true,"assets":[]},
            {"tag_name":"v14.0.0","draft":true,"prerelease":false,"assets":[]},
            {"tag_name":"v13.7.0","draft":false,"prerelease":false,"assets":[]}
        ]"""
        assertEquals("14.0.0-rc10", DesktopUpdateManager.findUpdate(candidates, "14.0.0-rc6")?.version)
        assertNull(DesktopUpdateManager.findUpdate(candidates, "14.0.0-rc10"))
        assertNull(DesktopUpdateManager.findUpdate(candidates, "14.0.0-rc6", includePrereleases = false))
        assertEquals("13.7.0", DesktopUpdateManager.findUpdate(candidates, "13.6.0", includePrereleases = false)?.version)
        assertEquals("https://api.github.com/repos/MetrolistGroup/Metrolist/releases?per_page=50", DesktopUpdateManager.RELEASES_URL)
    }

    @Test
    fun detectsRecoveryUpdatesBetweenReleaseCandidates() {
        assertTrue(isNewerDesktopVersion("14.0.0-rc10", "14.0.0-rc6"))
        assertTrue(isNewerDesktopVersion("14.0.0", "14.0.0-rc6"))
        assertFalse(isNewerDesktopVersion("14.0.0-rc6", "14.0.0"))
        assertFalse(isNewerDesktopVersion("14.0.0-rc6", "14.0.0-rc6"))
    }

    @Test
    fun portableAndDevelopmentProcessesCannotUpdateRegisteredInstallation() {
        val directory = Files.createTempDirectory("installed-desktop")
        try {
            val installed = Files.createDirectories(directory.resolve("installed/app")).resolve("Metrolist.exe")
            val portable = Files.createDirectories(directory.resolve("portable/app")).resolve("Metrolist.exe")
            Files.createFile(installed)
            Files.createFile(portable)
            val root = installed.parent.parent
            assertTrue(isRunningRegisteredDesktop(root, installed.toString()))
            assertFalse(isRunningRegisteredDesktop(root, portable.toString()))
            assertFalse(isRunningRegisteredDesktop(root, null))
            assertFalse(isRunningRegisteredDesktop(root, directory.resolve("java.exe").toString()))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun parsesRequiredGitHubDigest() {
        val digest = "00ff" + "11".repeat(30)
        assertContentEquals(byteArrayOf(0, -1) + ByteArray(30) { 0x11 }, parseGitHubSHA256("sha256:$digest"))
        assertFailsWith<IllegalArgumentException> { parseGitHubSHA256(null) }
        assertFailsWith<IllegalArgumentException> { parseGitHubSHA256("md5:${"0".repeat(32)}") }
    }
}
