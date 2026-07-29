/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.update

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopUpdateManagerTest {
    @Test
    fun comparesStableAndPrereleaseVersions() {
        assertTrue(isNewerDesktopVersion("14.0.1", "14.0.0"))
        assertTrue(isNewerDesktopVersion("14.0.0", "14.0.0-a5"))
        assertFalse(isNewerDesktopVersion("14.0.0", "14.0.0"))
        assertFalse(isNewerDesktopVersion("13.9.9", "14.0.0"))
        assertFalse(isNewerDesktopVersion("not-a-version", "14.0.0"))
    }

    @Test
    fun parsesRequiredGitHubDigest() {
        val digest = "00ff" + "11".repeat(30)
        assertContentEquals(byteArrayOf(0, -1) + ByteArray(30) { 0x11 }, parseGitHubSHA256("sha256:$digest"))
        assertFailsWith<IllegalArgumentException> { parseGitHubSHA256(null) }
        assertFailsWith<IllegalArgumentException> { parseGitHubSHA256("md5:${"0".repeat(32)}") }
    }
}
