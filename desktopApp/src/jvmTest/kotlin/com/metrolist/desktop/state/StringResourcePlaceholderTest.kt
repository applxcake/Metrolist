package com.metrolist.desktop.state

import com.metrolist.shared.utils.formatLoudness
import com.metrolist.shared.utils.formatPlaybackSpeed
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
        val unformattedBaseStrings = mutableSetOf<String>()
        val basePlurals = mutableMapOf<String, Map<String, String>>()

        val stringNodes = baseDoc.getElementsByTagName("string")
        for (i in 0 until stringNodes.length) {
            val el = stringNodes.item(i) as Element
            val name = el.getAttribute("name")
            baseStrings[name] = el.textContent ?: ""
            if (el.getAttribute("formatted") == "false") unformattedBaseStrings.add(name)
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

        for ((name, text) in baseStrings) {
            assertNoAndroidOnlyEscapes(name, text, "Base string")
            validatedFormatSpecifiers(text, name !in unformattedBaseStrings, "Base string '$name'")
        }

        for ((name, items) in basePlurals) {
            for ((qty, text) in items) {
                assertNoAndroidOnlyEscapes(name, text, "Base plural $qty")
                assertTrue(brokenSpecRegex.findAll(text).none(), "Base plural '$name' [$qty] contains broken placeholders")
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

        val valuesDirs = resourcesDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") } ?: emptyArray()

        for (dir in valuesDirs) {
            val file = File(dir, "strings.xml")
            if (!file.exists()) continue

            val doc = builder.parse(file)
            val locStrings = doc.getElementsByTagName("string")
            for (i in 0 until locStrings.length) {
                val el = locStrings.item(i) as Element
                val name = el.getAttribute("name")
                val text = el.textContent ?: ""
                assertNoAndroidOnlyEscapes(name, text, "File ${file.name} string")
                val locSpecs = validatedFormatSpecifiers(text, el.getAttribute("formatted") != "false", "File ${file.path} string '$name'")

                if (baseStrings.containsKey(name)) {
                    val baseSpecs = validatedFormatSpecifiers(baseStrings[name]!!, name !in unformattedBaseStrings, "Base string '$name'")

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
                    assertTrue(brokenSpecRegex.findAll(text).none(), "File ${file.path} plural '$name' [$qty] contains broken placeholders")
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

    @Test
    fun unformattedPercentagesDoNotBypassValidationOfFormattedResources() {
        val text = "Pular para 0% - 90%"
        assertTrue(validatedFormatSpecifiers(text, false, "Literal percentages").isEmpty())
        assertFailsWith<AssertionError> {
            validatedFormatSpecifiers(text, true, "Formatted percentages")
        }
        assertEquals(listOf("%1\$d", "%2\$s"), validatedFormatSpecifiers("%1\$d%2\$s", true, "Indexed arguments"))
        assertFailsWith<AssertionError> {
            validatedFormatSpecifiers("%1", true, "Broken argument")
        }
    }

    private fun validatedFormatSpecifiers(
        text: String,
        formatted: Boolean,
        context: String,
    ): List<String> {
        if (!formatted) return emptyList()
        val broken = brokenSpecRegex.findAll(text).map { it.value }.toList()
        assertTrue(broken.isEmpty(), "$context contains broken placeholders: $broken")
        val unindexed = unindexedSpecRegex.findAll(text).map { it.value }.toList()
        assertTrue(unindexed.isEmpty(), "$context has unindexed specifiers: $unindexed in '$text'")
        return specRegex
            .findAll(text)
            .map { match ->
                val spec = match.value
                assertTrue(
                    validCmpSpecRegex.matches(spec),
                    "$context has specifier '$spec' unsupported by Compose Multiplatform in '$text'",
                )
                spec
            }.toList()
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
