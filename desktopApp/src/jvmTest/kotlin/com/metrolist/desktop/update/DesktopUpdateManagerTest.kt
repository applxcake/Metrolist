/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.update

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class DesktopUpdateManagerTest {
    @Test
    fun parsesRequiredGitHubDigest() {
        val digest = "00ff" + "11".repeat(30)
        assertContentEquals(byteArrayOf(0, -1) + ByteArray(30) { 0x11 }, parseGitHubSHA256("sha256:$digest"))
        assertFailsWith<IllegalArgumentException> { parseGitHubSHA256(null) }
        assertFailsWith<IllegalArgumentException> { parseGitHubSHA256("md5:${"0".repeat(32)}") }
    }
}
