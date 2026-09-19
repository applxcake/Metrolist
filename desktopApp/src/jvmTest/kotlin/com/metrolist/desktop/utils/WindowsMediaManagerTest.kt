/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import java.nio.file.Files
import java.security.MessageDigest
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsMediaManagerTest {
    @Test
    fun bridgeMustMatchPackagedDigest() {
        val resources = Files.createTempDirectory("metrolist-smtc")
        try {
            val directory = Files.createDirectory(resources.resolve("windows"))
            val library = directory.resolve("metrolist-media-controls.dll")
            val digest = directory.resolve("metrolist-media-controls.dll.sha256")
            val original = "trusted bridge".encodeToByteArray()
            library.writeBytes(original)
            digest.writeText(
                MessageDigest
                    .getInstance("SHA-256")
                    .digest(original)
                    .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') },
            )

            val nestedResult = assertNotNull(resolvePackagedWindowsMediaLibrary(resources.toFile()))
            assertTrue(Files.isSameFile(library, nestedResult.toPath()))

            val flattenedLibrary = Files.move(library, resources.resolve(library.fileName))
            Files.move(digest, resources.resolve(digest.fileName))
            val flattenedResult = assertNotNull(resolvePackagedWindowsMediaLibrary(resources.toFile()))
            assertTrue(Files.isSameFile(flattenedLibrary, flattenedResult.toPath()))

            flattenedLibrary.writeBytes("tampered bridge".encodeToByteArray())
            assertNull(resolvePackagedWindowsMediaLibrary(resources.toFile()))
        } finally {
            resources.toFile().deleteRecursively()
        }
    }
}
