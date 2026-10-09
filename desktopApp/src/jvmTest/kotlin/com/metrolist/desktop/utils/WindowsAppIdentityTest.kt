/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import java.nio.file.Files
import kotlin.io.path.writeBytes
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsAppIdentityTest {
    @Test
    fun identityIconSupportsBothPackagedResourceLayouts() {
        val resources = Files.createTempDirectory("metrolist-identity")
        try {
            assertNull(resolveWindowsIdentityIcon(resources.toFile()))
            val nested = Files.createDirectories(resources.resolve("windows")).resolve("logo.png")
            nested.writeBytes(byteArrayOf(1))
            assertTrue(Files.isSameFile(nested, assertNotNull(resolveWindowsIdentityIcon(resources.toFile())).toPath()))
            val flattened = Files.move(nested, resources.resolve("logo.png"))
            assertTrue(Files.isSameFile(flattened, assertNotNull(resolveWindowsIdentityIcon(resources.toFile())).toPath()))
        } finally {
            resources.toFile().deleteRecursively()
        }
    }
}
