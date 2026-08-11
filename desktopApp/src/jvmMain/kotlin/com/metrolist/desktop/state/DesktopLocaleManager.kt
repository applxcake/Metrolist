package com.metrolist.desktop.state

import java.io.File
import java.util.Locale
import java.util.jar.JarFile

data class DesktopLanguage(
    val tag: String,
    val displayName: String,
    val isSystem: Boolean = false,
)

object DesktopLocaleManager {
    const val SYSTEM = "SYSTEM"
    private val bundledTags: List<String> by lazy { discoverBundledLanguages() }
    private val systemLocale = Locale.getDefault()

    fun normalize(value: String?): String {
        val raw = value.orEmpty().trim()
        if (raw.isEmpty() || raw.equals("SYSTEM", true) || raw.equals("SYSTEM_DEFAULT", true)) return SYSTEM
        val locale = Locale.forLanguageTag(raw.replace('_', '-'))
        return locale.toLanguageTag().takeIf { it.isNotBlank() && it != "und" } ?: SYSTEM
    }

    fun apply(value: String?) {
        val normalized = normalize(value)
        Locale.setDefault(if (normalized == SYSTEM) systemLocale else Locale.forLanguageTag(normalized))
    }

    fun languages(system: Locale = Locale.getDefault()): List<DesktopLanguage> =
        listOf(DesktopLanguage(SYSTEM, "System Default", true)) +
            bundledTags.mapNotNull { tag ->
                val locale = Locale.forLanguageTag(tag)
                DesktopLanguage(tag, locale.getDisplayName(system))
            }

    fun displayName(
        value: String?,
        system: Locale = Locale.getDefault(),
    ): String {
        val normalized = normalize(value)
        if (normalized == SYSTEM) return "System Default"
        val displayName = Locale.forLanguageTag(normalized).getDisplayName(system).ifBlank { normalized }
        return if (isBundled(normalized)) displayName else displayName
    }

    fun isBundled(value: String?): Boolean {
        val normalized = normalize(value)
        return normalized != SYSTEM && Locale.forLanguageTag(normalized).language in bundledTags
    }

    fun selectionTag(value: String?): String {
        val normalized = normalize(value)
        if (normalized == SYSTEM) return SYSTEM
        val language = Locale.forLanguageTag(normalized).language
        return language.takeIf { it in bundledTags } ?: normalized
    }

    /**
     * Lists the language tags shipped with the app by scanning the
     * `composeResources/` classpath entry. Works both when resources are
     * extracted on disk (`file:` protocol) and when packaged inside a JAR
     * (`jar:` protocol). Compose Multiplatform converts `strings.xml` into a
     * binary `.cvr` at build time, so we look at the `values*` directory names
     * instead of probing for any particular file inside them.
     */
    private fun discoverBundledLanguages(): List<String> {
        val langs = mutableSetOf<String>()

        val classLoader = DesktopLocaleManager::class.java.classLoader
        val resourceUrls = classLoader.getResources("composeResources")
        while (resourceUrls.hasMoreElements()) {
            val resourceUrl = resourceUrls.nextElement()
            when (resourceUrl.protocol) {
                "file" -> {
                    val basePath = File(resourceUrl.toURI())
                    collectFromDirectory(basePath, langs)
                }
                "jar" -> {
                    val jarPath = resourceUrl.path.removePrefix("file:").substringBefore("!")
                    val jarFile = File(jarPath)
                    if (jarFile.isFile) {
                        collectFromJar(jarFile, langs)
                    }
                }
            }
        }

        return langs.sorted()
    }

    /**
     * Recursively scan `basePath` looking for directories named `values` or
     * `values-<tag>`. Compose Multiplatform renames the root directory to
     * `<package>.generated.resources`, so we walk into every subdirectory and
     * collect matches at any depth.
     */
    private fun collectFromDirectory(basePath: File, langs: MutableSet<String>) {
        if (!basePath.isDirectory) return
        basePath.listFiles()?.forEach { child ->
            when {
                !child.isDirectory -> return@forEach
                child.name == "values-xml" -> return@forEach
                child.name == "values" -> {
                    langs.add("en")
                    return@forEach
                }
                child.name.startsWith("values-") -> {
                    val tag = child.name.removePrefix("values-")
                    if (tag.isNotBlank()) langs.add(tag)
                    return@forEach
                }
                else -> collectFromDirectory(child, langs)
            }
        }
    }

    private fun collectFromJar(jarFile: File, langs: MutableSet<String>) {
        JarFile(jarFile).use { jar ->
            val seenDirs = mutableSetOf<String>()
            val entries = jar.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val valuesDir = valuesDirectory(entry.name) ?: continue
                if (!seenDirs.add(valuesDir)) continue
                if (valuesDir == "values-xml") continue
                if (valuesDir == "values") {
                    langs.add("en")
                } else {
                    val tag = valuesDir.removePrefix("values-")
                    if (tag.isNotBlank()) langs.add(tag)
                }
            }
        }
    }

    /**
     * Returns the trailing `values*` segment of a JAR/classpath entry, e.g.
     * `values-it` for `composeResources/values-it/strings.xml`, or null when
     * the entry does not live under a `values*` directory.
     */
    private fun valuesDirectory(entryPath: String): String? {
        val segments = entryPath.split('/')
        return segments.firstOrNull { it == "values" || it.startsWith("values-") }
    }
}
