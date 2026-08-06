package com.metrolist.desktop.utils

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DesktopWebViewStorageTest {
    @Test
    fun usesLocalAppDataWhenAvailable() {
        val localAppData = File("user", "local")
        assertEquals(
            File(localAppData, "Metrolist/WebView2"),
            windowsWebViewDataDirectory(localAppData.path, File("user").path),
        )
    }

    @Test
    fun fallsBackToUserLocalAppDataDirectory() {
        val userHome = File("user", "home")
        assertEquals(
            File(userHome, "AppData/Local/Metrolist/WebView2"),
            windowsWebViewDataDirectory(null, userHome.path),
        )
    }

    @Test
    fun usesAppOwnedLinuxProfileDirectory() {
        val userHome = File("user", "home")
        assertEquals(
            File(userHome, ".local/share/Metrolist/WebView"),
            desktopWebViewDataDirectory("Linux", null, userHome.path),
        )
    }

    @Test
    fun honorsAbsoluteXdgDataHome() {
        val xdgDataHome = File("xdg-data").absoluteFile
        assertEquals(
            File(xdgDataHome, "Metrolist/WebView"),
            desktopWebViewDataDirectory("Linux", null, File("user", "home").path, xdgDataHome.path),
        )
    }

    @Test
    fun rejectsProfilePathThroughSymlinkWhenSupported() {
        val dataRoot = Files.createTempDirectory("metrolist-data")
        val external = Files.createTempDirectory("metrolist-external")
        external.resolve("WebView").toFile().mkdirs()
        runCatching { Files.createSymbolicLink(dataRoot.resolve("Metrolist"), external) }.getOrElse { return }

        assertFailsWith<IllegalStateException> {
            prepareAppOwnedDirectory(dataRoot.resolve("Metrolist/WebView").toFile(), dataRoot.toFile())
        }
    }

    @Test
    fun usesAppOwnedMacProfileDirectory() {
        val userHome = File("user", "home")
        assertEquals(
            File(userHome, "Library/Application Support/Metrolist/WebView"),
            desktopWebViewDataDirectory("Mac OS X", null, userHome.path),
        )
    }

    @Test
    fun keepsSpotifyCookiesInASeparateProfile() {
        assertEquals(
            File("Metrolist", "WebView-Spotify"),
            spotifyWebViewDataDirectory(File("Metrolist", "WebView")),
        )
    }
}
