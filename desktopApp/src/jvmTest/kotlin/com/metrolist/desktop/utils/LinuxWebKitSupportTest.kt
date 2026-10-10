package com.metrolist.desktop.utils

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinuxWebKitSupportTest {
    @Test
    fun linuxUsesSharedMemoryUnlessTheEnvironmentAlreadySpecifiesTransport() {
        val variable = "WEBKIT_DMABUF_RENDERER_FORCE_SHM"
        for (override in listOf(null, "0", "1", "")) {
            val environment = mutableMapOf<String, String>()
            override?.let { environment[variable] = it }
            configureLinuxWebKitRenderer(osName = "Linux") { name, value, overwrite ->
                if (overwrite != 0 || name !in environment) environment[name] = value
                0
            }
            assertEquals(mapOf(variable to (override ?: "1")), environment)
        }
    }

    @Test
    fun nonLinuxRendererSetupNeverTouchesTheNativeEnvironment() {
        for (osName in listOf("Mac OS X", "Windows 11")) {
            configureLinuxWebKitRenderer(osName) { _, _, _ -> error("Native environment must remain unchanged") }
        }
    }

    @Test
    fun rendererSetupReportsNativeEnvironmentFailures() {
        assertFailsWith<IllegalStateException> {
            configureLinuxWebKitRenderer(osName = "Linux") { _, _, _ -> -1 }
        }
    }

    @Test
    fun nonLinuxIsAlwaysAvailable() {
        assertTrue(isLinuxWebKitAvailable(osName = "Windows 11", librarySearchPaths = emptyList(), ldconfigOutput = { null }))
        assertTrue(isLinuxWebKitAvailable(osName = "Mac OS X", librarySearchPaths = emptyList(), ldconfigOutput = { null }))
    }

    @Test
    fun linuxDetectsLibrariesOnSearchPath() {
        val root = File.createTempFile("webkit-probe", null).apply { delete() }
        val libDir = File(root, "lib").apply { mkdirs() }
        File(libDir, LINUX_WEBKIT_SONAME).writeText("")
        File(libDir, LINUX_JAVASCRIPTCORE_SONAME).writeText("")
        try {
            assertTrue(
                isLinuxWebKitAvailable(
                    osName = "Linux",
                    librarySearchPaths = listOf(libDir),
                    ldconfigOutput = { null },
                ),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun linuxRequiresBothWebKitAndJavaScriptCore() {
        val root = File.createTempFile("webkit-probe", null).apply { delete() }
        val libDir = File(root, "lib").apply { mkdirs() }
        File(libDir, LINUX_WEBKIT_SONAME).writeText("")
        try {
            assertFalse(
                isLinuxWebKitAvailable(
                    osName = "Linux",
                    librarySearchPaths = listOf(libDir),
                    ldconfigOutput = { null },
                ),
            )
            assertTrue(
                isLinuxWebKitAvailable(
                    osName = "Linux",
                    librarySearchPaths = emptyList(),
                    ldconfigOutput = {
                        """
                        $LINUX_WEBKIT_SONAME (libc6,x86-64) => /usr/lib/$LINUX_WEBKIT_SONAME
                        $LINUX_JAVASCRIPTCORE_SONAME (libc6,x86-64) => /usr/lib/$LINUX_JAVASCRIPTCORE_SONAME
                        """.trimIndent()
                    },
                ),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun linuxAcceptsLibrariesFromDifferentSearchPaths() {
        val root = File.createTempFile("webkit-probe", null).apply { delete() }
        val webKitDir = File(root, "webkit").apply { mkdirs() }
        val jscDir = File(root, "jsc").apply { mkdirs() }
        File(webKitDir, LINUX_WEBKIT_SONAME).writeText("")
        File(jscDir, LINUX_JAVASCRIPTCORE_SONAME).writeText("")
        try {
            assertTrue(
                isLinuxWebKitAvailable(
                    osName = "Linux",
                    librarySearchPaths = listOf(webKitDir, jscDir),
                    ldconfigOutput = { null },
                ),
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
