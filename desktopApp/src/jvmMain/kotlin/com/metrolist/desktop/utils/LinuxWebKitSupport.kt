package com.metrolist.desktop.utils

import com.metrolist.desktop.utils.WaylandScale.LibC
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal const val LINUX_WEBKIT_SONAME = "libwebkit2gtk-4.1.so.0"
internal const val LINUX_JAVASCRIPTCORE_SONAME = "libjavascriptcoregtk-4.1.so.0"

// WebKit constructors can start native threads; keep their code mapped for the process lifetime.
private val linuxWebKitLibraries = ConcurrentHashMap<String, NativeLibrary>()

internal fun configureLinuxWebKitRenderer(
    osName: String = System.getProperty("os.name"),
    setEnvironment: (String, String, Int) -> Int = { name, value, overwrite ->
        Native.load("c", LibC::class.java).setenv(name, value, overwrite)
    },
) {
    if (!osName.lowercase().contains("linux")) return
    // Keep compositing, but avoid GPU-buffer allocation failures in WebKitGTK's hardware transport.
    check(setEnvironment("WEBKIT_DMABUF_RENDERER_FORCE_SHM", "1", 0) == 0) {
        "Failed to configure WebKitGTK shared-memory buffer transport"
    }
}

/**
 * Wry / composewebview links against WebKitGTK 4.1 at load time. Missing system libs produce an
 * [UnsatisfiedLinkError] during WebView class init, so callers must probe before composing WebView.
 */
internal fun isLinuxWebKitAvailable(
    osName: String = System.getProperty("os.name"),
    librarySearchPaths: List<File> = linuxWebKitLibrarySearchPaths(),
    ldconfigOutput: () -> String? = ::readLdconfigCache,
    loadLibrary: (String) -> Unit = { linuxWebKitLibraries.computeIfAbsent(it, NativeLibrary::getInstance) },
): Boolean {
    if (!osName.lowercase().contains("linux")) return true
    val hasWebKit = librarySearchPaths.any { File(it, LINUX_WEBKIT_SONAME).isFile }
    val hasJavaScriptCore = librarySearchPaths.any { File(it, LINUX_JAVASCRIPTCORE_SONAME).isFile }
    if (!hasWebKit || !hasJavaScriptCore) {
        val cache = ldconfigOutput() ?: return false
        if (!cache.contains(LINUX_WEBKIT_SONAME) || !cache.contains(LINUX_JAVASCRIPTCORE_SONAME)) return false
    }
    return try {
        // Present libraries can still fail to load when a transitive system dependency is missing.
        loadLibrary(LINUX_WEBKIT_SONAME)
        loadLibrary(LINUX_JAVASCRIPTCORE_SONAME)
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }
}

internal fun linuxWebKitLibrarySearchPaths(
    appDir: String? = System.getenv("APPDIR"),
    ldLibraryPath: String? = System.getenv("LD_LIBRARY_PATH"),
    javaLibraryPath: String? = System.getProperty("java.library.path"),
): List<File> {
    val paths = linkedSetOf<File>()
    appDir
        ?.takeIf(String::isNotBlank)
        ?.let { directory ->
            paths += File(directory, "usr/lib")
            paths += File(directory, "usr/lib64")
            paths += File(directory, "lib")
            paths += File(directory, "lib64")
        }
    sequenceOf(ldLibraryPath, javaLibraryPath)
        .filterNotNull()
        .flatMap { it.split(File.pathSeparatorChar) }
        .map(String::trim)
        .filter(String::isNotEmpty)
        .map(::File)
        .forEach { paths += it }
    paths +=
        listOf(
            File("/usr/lib"),
            File("/usr/lib64"),
            File("/usr/lib/x86_64-linux-gnu"),
            File("/usr/lib/aarch64-linux-gnu"),
            File("/lib/x86_64-linux-gnu"),
            File("/lib/aarch64-linux-gnu"),
            File("/lib64"),
            File("/lib"),
        )
    return paths.toList()
}

internal fun linuxWebKitInstallHint(
    osRelease: String? = readOsRelease(),
    isAppImage: Boolean = !System.getenv("APPIMAGE").isNullOrBlank() || !System.getenv("APPDIR").isNullOrBlank(),
): String {
    val packageHint =
        when {
            osReleaseMatches(osRelease, "arch", "cachyos", "manjaro", "endeavouros", "garuda") -> {
                "sudo pacman -S webkit2gtk-4.1"
            }

            osReleaseMatches(osRelease, "fedora", "rhel", "centos", "nobara") -> {
                "sudo dnf install webkit2gtk4.1"
            }

            osReleaseMatches(osRelease, "opensuse", "suse") -> {
                "sudo zypper install libwebkit2gtk-4_1-0"
            }

            else -> {
                "sudo apt install libwebkit2gtk-4.1-0"
            }
        }
    val appImageNote =
        if (isAppImage) {
            "\n\nAppImage builds use the host WebKitGTK; installing the package above makes sign-in work for the AppImage as well."
        } else {
            ""
        }
    return "Metrolist needs WebKitGTK 4.1 ($LINUX_WEBKIT_SONAME) for embedded sign-in windows.\n\n" +
        "Install it with:\n$packageHint$appImageNote"
}

internal fun osReleaseMatches(
    osRelease: String?,
    vararg tokens: String,
): Boolean {
    if (osRelease.isNullOrBlank()) return false
    val normalized = osRelease.lowercase()
    return tokens.any { token ->
        Regex("""(?m)^id\s*=\s*"?${Regex.escape(token)}"?\s*$""").containsMatchIn(normalized) ||
            Regex("""(?m)^id_like\s*=\s*.*\b${Regex.escape(token)}\b.*$""").containsMatchIn(normalized)
    }
}

private fun readLdconfigCache(): String? =
    runCatching {
        val process =
            ProcessBuilder("ldconfig", "-p")
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (process.waitFor() == 0) output else null
    }.getOrNull()

internal fun readOsRelease(): String? =
    sequenceOf("/etc/os-release", "/usr/lib/os-release")
        .map(::File)
        .firstOrNull(File::isFile)
        ?.readText()
