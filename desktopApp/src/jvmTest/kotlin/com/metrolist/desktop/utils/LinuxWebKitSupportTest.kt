package com.metrolist.desktop.utils

import com.sun.jna.NativeLibrary
import com.sun.jna.Platform
import org.junit.Assume.assumeNoException
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinuxWebKitSupportTest {
    @Test
    fun installCommandsMatchTheHostDistribution() {
        assertEquals("sudo pacman -S webkit2gtk-4.1", linuxWebKitInstallCommand("ID=arch"))
        assertEquals("sudo dnf install webkit2gtk4.1", linuxWebKitInstallCommand("ID_LIKE=\"rhel fedora\""))
        assertEquals("sudo zypper install libwebkit2gtk-4_1-0", linuxWebKitInstallCommand("ID=opensuse"))
        assertEquals("sudo apt install libwebkit2gtk-4.1-0", linuxWebKitInstallCommand("ID=ubuntu"))
        assertEquals(null, linuxWebKitInstallCommand("ID=unknown"))
        assertEquals(null, linuxWebKitInstallCommand(null))
    }

    @Test
    fun stalledLdconfigIsTerminatedWithoutWaitingForOutputEof() {
        assumeTrue(Platform.isLinux())
        val process = ProcessBuilder("sh", "-c", "printf 'partial output'; exec sleep 10").start()
        assertNull(readLdconfigCache(timeoutMillis = 50) { process })
        assertTrue(process.waitFor(2, TimeUnit.SECONDS))
    }

    @Test
    fun successfulLdconfigOutputIsReadBeforeCheckingLibraries() {
        assumeTrue(Platform.isLinux())
        assertEquals(
            "$LINUX_WEBKIT_SONAME\n$LINUX_JAVASCRIPTCORE_SONAME",
            readLdconfigCache {
                ProcessBuilder("sh", "-c", "printf '%s\\n%s' '$LINUX_WEBKIT_SONAME' '$LINUX_JAVASCRIPTCORE_SONAME'").start()
            },
        )
        assertNull(readLdconfigCache { ProcessBuilder("sh", "-c", "exit 1").start() })
    }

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
        for (osName in listOf("Windows 11", "Mac OS X")) {
            assertTrue(
                isLinuxWebKitAvailable(
                    osName = osName,
                    librarySearchPaths = emptyList(),
                    ldconfigOutput = { error("Linux library discovery must not run") },
                    loadLibrary = { error("Linux libraries must not load") },
                ),
            )
        }
    }

    @Test
    fun linuxDetectsLibrariesOnSearchPath() {
        val root = File.createTempFile("webkit-probe", null).apply { delete() }
        val libDir = File(root, "lib").apply { mkdirs() }
        File(libDir, LINUX_WEBKIT_SONAME).writeText("")
        File(libDir, LINUX_JAVASCRIPTCORE_SONAME).writeText("")
        try {
            val loaded = mutableListOf<String>()
            assertTrue(
                isLinuxWebKitAvailable(
                    osName = "Linux",
                    librarySearchPaths = listOf(libDir),
                    ldconfigOutput = { null },
                    loadLibrary = { loaded += it },
                ),
            )
            assertEquals(listOf(LINUX_WEBKIT_SONAME, LINUX_JAVASCRIPTCORE_SONAME), loaded)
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
                    loadLibrary = { error("Incomplete runtime must not load") },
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
                    loadLibrary = {},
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
                    loadLibrary = {},
                ),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun linuxRejectsPresentLibrariesWithMissingTransitiveDependencies() {
        val root =
            File.createTempFile("webkit-probe", null).apply {
                delete()
                mkdirs()
            }
        File(root, LINUX_WEBKIT_SONAME).writeText("")
        File(root, LINUX_JAVASCRIPTCORE_SONAME).writeText("")
        try {
            for (failingLibrary in listOf(LINUX_WEBKIT_SONAME, LINUX_JAVASCRIPTCORE_SONAME)) {
                assertFalse(
                    isLinuxWebKitAvailable(
                        osName = "Linux",
                        librarySearchPaths = listOf(root),
                        ldconfigOutput = { error("Both libraries were found on disk") },
                        loadLibrary = {
                            if (it == failingLibrary) {
                                throw UnsatisfiedLinkError("libSvtAv1Enc.so.3: cannot open shared object file")
                            }
                        },
                    ),
                )
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun repeatedAvailabilityProbesKeepExistingNativeHandlesUsable() {
        assumeTrue(Platform.isLinux())
        val libraries =
            try {
                listOf(
                    NativeLibrary.getInstance(LINUX_WEBKIT_SONAME),
                    NativeLibrary.getInstance(LINUX_JAVASCRIPTCORE_SONAME),
                )
            } catch (error: UnsatisfiedLinkError) {
                assumeNoException("WebKitGTK runtime is not installed", error)
                return
            }
        repeat(2) {
            assertTrue(
                isLinuxWebKitAvailable(
                    osName = "Linux",
                    librarySearchPaths = emptyList(),
                    ldconfigOutput = { "$LINUX_WEBKIT_SONAME\n$LINUX_JAVASCRIPTCORE_SONAME" },
                ),
            )
            assertTrue(libraries[0].getFunction("webkit_get_major_version").invokeInt(emptyArray()) > 0)
            libraries[1].getFunction("JSContextGroupCreate")
        }
    }

    @Test
    fun linuxRejectsCachedLibrariesThatCannotLoad() {
        assertFalse(
            isLinuxWebKitAvailable(
                osName = "Linux",
                librarySearchPaths = emptyList(),
                ldconfigOutput = { "$LINUX_WEBKIT_SONAME\n$LINUX_JAVASCRIPTCORE_SONAME" },
                loadLibrary = { throw UnsatisfiedLinkError("Missing dependency") },
            ),
        )
    }
}
