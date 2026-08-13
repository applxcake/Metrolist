package com.metrolist.desktop.utils

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFailsWith

class DesktopWebViewStorageTest {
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
}
