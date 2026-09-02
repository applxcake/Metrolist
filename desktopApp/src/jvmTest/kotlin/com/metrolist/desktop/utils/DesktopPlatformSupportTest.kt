package com.metrolist.desktop.utils

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopPlatformSupportTest {
    @Test
    fun windowsRequiresWindows10OrLater() {
        assertFalse(isDesktopPlatformSupported(osName = "Windows 8.1", windowsBuild = 9600, omarchy = false))
        assertTrue(isDesktopPlatformSupported(osName = "Windows 10", windowsBuild = 10240, omarchy = false))
        assertTrue(isDesktopPlatformSupported(osName = "Windows 11", windowsBuild = 22000, omarchy = false))
    }

    @Test
    fun linuxRejectsOmarchy() {
        assertFalse(isDesktopPlatformSupported(osName = "Linux", windowsBuild = 0, omarchy = true))
        assertTrue(isDesktopPlatformSupported(osName = "Linux", windowsBuild = 0, omarchy = false))
    }

    @Test
    fun omarchyUsesReleaseAndInstallationFootprints() {
        assertTrue(isOmarchy(osRelease = "ID=omarchy\nID_LIKE=arch", omarchyPath = null, installationDirectories = emptyList()))
        assertTrue(isOmarchy(osRelease = "ID=arch", omarchyPath = "/usr/share/omarchy", installationDirectories = emptyList()))

        val directory = createTempDirectory("omarchy").toFile()
        try {
            assertTrue(isOmarchy(osRelease = "ID=arch", omarchyPath = null, installationDirectories = listOf(directory)))
        } finally {
            directory.deleteRecursively()
        }

        assertFalse(isOmarchy(osRelease = "ID=arch", omarchyPath = null, installationDirectories = emptyList<File>()))
    }
}
