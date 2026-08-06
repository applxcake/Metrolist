package com.metrolist.desktop.utils

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinuxWebKitSupportTest {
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
    fun installHintUsesDistroPackageManager() {
        assertTrue(
            linuxWebKitInstallHint(
                osRelease = """ID=cachyos
ID_LIKE=arch""",
                isAppImage = false,
            ).contains("pacman -S webkit2gtk-4.1"),
        )
        assertTrue(
            linuxWebKitInstallHint(
                osRelease = """ID=fedora
VERSION_ID=42""",
                isAppImage = false,
            ).contains("dnf install webkit2gtk4.1"),
        )
        assertTrue(
            linuxWebKitInstallHint(
                osRelease = """ID=ubuntu
ID_LIKE=debian""",
                isAppImage = true,
            ).contains("AppImage builds use the host WebKitGTK"),
        )
    }

    @Test
    fun librarySearchPathsPreferAppDirAndLdLibraryPath() {
        val paths =
            linuxWebKitLibrarySearchPaths(
                appDir = "/tmp/Metrolist.AppDir",
                ldLibraryPath = "/custom/lib:/other/lib",
                javaLibraryPath = null,
            ).map { it.path }
        assertEquals("/tmp/Metrolist.AppDir/usr/lib", paths.first())
        assertTrue(paths.contains("/custom/lib"))
        assertTrue(paths.contains("/usr/lib"))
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
