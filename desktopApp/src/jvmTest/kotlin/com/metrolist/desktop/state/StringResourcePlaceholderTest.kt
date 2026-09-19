package com.metrolist.desktop.state

import com.metrolist.shared.utils.formatLoudness
import com.metrolist.shared.utils.formatPlaybackSpeed
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StringResourcePlaceholderTest {
    private val specRegex = Regex("""%(\d+\$)?[-#+ 0,(<]*(\d+)?(\.\d+)?[a-zA-Z%]""")
    private val validCmpSpecRegex = Regex("""^%\d+\$[ds]$""")
    private val brokenSpecRegex = Regex("""%[0-9]+(?![0-9$])""")
    private val unindexedSpecRegex = Regex("""%[a-zA-Z]""")

    @Test
    fun allResourceFilesHaveValidAndIndexedFormatSpecifiers() {
        val rootDir = File(".").canonicalFile
        val resourcesDir =
            File(rootDir, "shared/src/commonMain/composeResources").takeIf { it.exists() }
                ?: File(rootDir.parentFile, "shared/src/commonMain/composeResources")

        assertTrue(resourcesDir.exists(), "composeResources directory should exist: ${resourcesDir.absolutePath}")

        val baseFile = File(resourcesDir, "values/strings.xml")
        assertTrue(baseFile.exists(), "Base strings.xml must exist")

        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()

        val baseDoc = builder.parse(baseFile)
        val baseStrings = mutableMapOf<String, String>()
        val basePlurals = mutableMapOf<String, Map<String, String>>()

        val stringNodes = baseDoc.getElementsByTagName("string")
        for (i in 0 until stringNodes.length) {
            val el = stringNodes.item(i) as Element
            baseStrings[el.getAttribute("name")] = el.textContent ?: ""
        }

        val pluralNodes = baseDoc.getElementsByTagName("plurals")
        for (i in 0 until pluralNodes.length) {
            val el = pluralNodes.item(i) as Element
            val items = mutableMapOf<String, String>()
            val itemNodes = el.getElementsByTagName("item")
            for (j in 0 until itemNodes.length) {
                val itemEl = itemNodes.item(j) as Element
                items[itemEl.getAttribute("quantity")] = itemEl.textContent ?: ""
            }
            basePlurals[el.getAttribute("name")] = items
        }

        // 1. Verify base strings use Compose's indexed placeholders and literal percent signs.
        for ((name, text) in baseStrings) {
            assertNoAndroidOnlyEscapes(name, text, "Base string")
            val unindexed = unindexedSpecRegex.findAll(text).map { it.value }.toList()
            assertTrue(
                unindexed.isEmpty(),
                "Base string '$name' has unindexed specifiers: $unindexed in '$text'",
            )
            for (match in specRegex.findAll(text)) {
                val spec = match.value
                assertTrue(
                    validCmpSpecRegex.matches(spec),
                    "Base string '$name' has specifier '$spec' unsupported by Compose Multiplatform in '$text'",
                )
            }
        }

        for ((name, items) in basePlurals) {
            for ((qty, text) in items) {
                assertNoAndroidOnlyEscapes(name, text, "Base plural $qty")
                val unindexed = unindexedSpecRegex.findAll(text).map { it.value }.toList()
                assertTrue(
                    unindexed.isEmpty(),
                    "Base plural '$name' [$qty] has unindexed specifiers: $unindexed in '$text'",
                )
                for (match in specRegex.findAll(text)) {
                    val spec = match.value
                    assertTrue(
                        validCmpSpecRegex.matches(spec),
                        "Base plural '$name' [$qty] has specifier '$spec' unsupported by Compose Multiplatform in '$text'",
                    )
                }
            }
        }

        // 2. Verify all localized resource files
        val valuesDirs = resourcesDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") } ?: emptyArray()

        for (dir in valuesDirs) {
            val file = File(dir, "strings.xml")
            if (!file.exists()) continue

            val content = file.readText()
            val broken = brokenSpecRegex.findAll(content).map { it.value }.toList()
            assertTrue(
                broken.isEmpty(),
                "File ${file.path} contains broken placeholders: $broken",
            )

            val doc = builder.parse(file)
            val locStrings = doc.getElementsByTagName("string")
            for (i in 0 until locStrings.length) {
                val el = locStrings.item(i) as Element
                val name = el.getAttribute("name")
                val text = el.textContent ?: ""
                assertNoAndroidOnlyEscapes(name, text, "File ${file.name} string")
                val unindexed = unindexedSpecRegex.findAll(text).map { it.value }.toList()
                assertTrue(
                    unindexed.isEmpty(),
                    "File ${file.path} string '$name' has unindexed specifiers: $unindexed in '$text'",
                )

                for (match in specRegex.findAll(text)) {
                    val spec = match.value
                    assertTrue(
                        validCmpSpecRegex.matches(spec),
                        "File ${file.path} string '$name' has specifier '$spec' unsupported by Compose Multiplatform in '$text'",
                    )
                }

                if (baseStrings.containsKey(name)) {
                    val baseText = baseStrings[name]!!
                    val baseSpecs =
                        specRegex
                            .findAll(baseText)
                            .map { it.value }
                            .toList()
                    val locSpecs =
                        specRegex
                            .findAll(text)
                            .map { it.value }
                            .toList()

                    assertEquals(
                        baseSpecs.size,
                        locSpecs.size,
                        "Specifier count mismatch in ${file.name} for '$name': base $baseSpecs vs loc $locSpecs",
                    )
                }
            }

            val locPlurals = doc.getElementsByTagName("plurals")
            for (i in 0 until locPlurals.length) {
                val el = locPlurals.item(i) as Element
                val name = el.getAttribute("name")
                val itemNodes = el.getElementsByTagName("item")
                for (j in 0 until itemNodes.length) {
                    val itemEl = itemNodes.item(j) as Element
                    val qty = itemEl.getAttribute("quantity")
                    val text = itemEl.textContent ?: ""
                    assertNoAndroidOnlyEscapes(
                        name,
                        text,
                        "File ${file.name} plural $qty",
                    )
                    val unindexed = unindexedSpecRegex.findAll(text).map { it.value }.toList()
                    assertTrue(
                        unindexed.isEmpty(),
                        "File ${file.path} plural '$name' [$qty] has unindexed specifiers: $unindexed in '$text'",
                    )

                    for (match in specRegex.findAll(text)) {
                        val spec = match.value
                        assertTrue(
                            validCmpSpecRegex.matches(spec),
                            "File ${file.path} plural '$name' [$qty] has specifier '$spec' unsupported by Compose Multiplatform in '$text'",
                        )
                    }
                }
            }
        }
    }

    private fun assertNoAndroidOnlyEscapes(
        name: String,
        text: String,
        context: String,
    ) {
        assertTrue(
            !text.contains("\\'"),
            "$context '$name' uses the Android-only backslash-apostrophe escape that the Compose Multiplatform desktop loader renders literally in '$text'",
        )
        assertTrue(
            !text.contains("%%"),
            "$context '$name' uses the Android-only '%%' escape that the Compose Multiplatform desktop loader renders literally in '$text'",
        )
    }

    private fun getBaseString(name: String): String {
        val rootDir = File(".").canonicalFile
        val resourcesDir =
            File(rootDir, "shared/src/commonMain/composeResources").takeIf { it.exists() }
                ?: File(rootDir.parentFile, "shared/src/commonMain/composeResources")
        val baseFile = File(resourcesDir, "values/strings.xml")
        val factory = DocumentBuilderFactory.newInstance()
        val builder = factory.newDocumentBuilder()
        val baseDoc = builder.parse(baseFile)
        val stringNodes = baseDoc.getElementsByTagName("string")
        for (i in 0 until stringNodes.length) {
            val el = stringNodes.item(i) as Element
            if (el.getAttribute("name") == name) {
                return el.textContent ?: ""
            }
        }
        error("String '$name' not found in base strings.xml")
    }

    @Test
    fun playbackSpeedValueFormatsCorrectly() {
        val template = getBaseString("playback_speed_value")
        val formattedSpeed = formatPlaybackSpeed(1.0f)
        val cmpSpecRegex = Regex("""%(\d+)\$[ds]""")
        val result =
            cmpSpecRegex.replace(template) { match ->
                if (match.groupValues[1] == "1") formattedSpeed else match.value
            }
        assertTrue(
            !result.contains("%"),
            "playback_speed_value should not contain literal '%' format placeholder, got: '$result'",
        )
        assertTrue(
            result.endsWith("×"),
            "playback_speed_value should end with '×', got: '$result'",
        )
    }

    @Test
    fun loudnessValueFormatsCorrectly() {
        val template = getBaseString("loudness_value")
        val formattedLoudness = formatLoudness(-7.5f)
        val cmpSpecRegex = Regex("""%(\d+)\$[ds]""")
        val result =
            cmpSpecRegex.replace(template) { match ->
                if (match.groupValues[1] == "1") formattedLoudness else match.value
            }
        assertTrue(
            !result.contains("%"),
            "loudness_value should not contain literal '%' format placeholder, got: '$result'",
        )
        assertTrue(
            result.endsWith(" dB"),
            "loudness_value should end with ' dB', got: '$result'",
        )
    }
}
