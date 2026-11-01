package com.metrolist.shared.ui.statistics

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.clearSkikoComposeImplementation
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsUiState
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(InternalComposeUiApi::class)
class StatisticsImageTest {
    @BeforeTest
    fun initializeRenderer() = registerSkikoComposeImplementation()

    @AfterTest
    fun releaseRenderer() = clearSkikoComposeImplementation()

    @Test
    fun unavailableOrStaleStatisticsCannotBeExported() {
        val loaded = StatisticsUiState(totalTracks = 10)
        assertTrue(loaded.canExportStatistics())
        assertFalse(loaded.copy(isLoading = true).canExportStatistics())
        assertFalse(loaded.copy(hasLoaded = false).canExportStatistics())
        assertFalse(loaded.copy(errorMessage = "Failed").canExportStatistics())
        assertFalse(loaded.copy(totalTracks = 0).canExportStatistics())
    }

    @Test
    fun rankingsAreBoundedAndEmptySectionsAreOmitted() {
        val firstThree = render(listOf("Top tracks" to items.take(3)))
        val fullHistory = render(listOf("Top tracks" to items, "Top albums" to emptyList()))
        assertEquals(1080, fullHistory.width)
        assertEquals(firstThree.height, fullHistory.height)
        assertContentEquals(firstThree.pixels(), fullHistory.pixels())
    }

    @Test
    fun longMultilingualTextAndBothDirectionsProduceBoundedPngs() {
        for (direction in LayoutDirection.entries) {
            val image =
                render(
                    listOf("الأغاني المفضلة" to items, "Top albums" to items, "アーティスト" to items),
                    direction,
                )
            assertTrue(image.height in 1000..3000)
            val bytes =
                ByteArrayOutputStream().use {
                    assertTrue(ImageIO.write(image.toAwtImage(), "png", it))
                    it.toByteArray()
                }
            val decoded = ImageIO.read(ByteArrayInputStream(bytes))
            assertEquals(image.width, decoded.width)
            assertEquals(image.height, decoded.height)
            assertTrue(image.pixels().distinct().size > 100)
        }
    }

    @Test
    fun rankingsRoundTripThroughPng() {
        val image =
            render(
                listOf(
                    "Top tracks" to
                        listOf(
                            item("1. Midnight City", "23 plays · 1h 33m"),
                            item("2. Everything in Its Right Place", "18 plays · 1h 14m"),
                            item("3. Intro", "16 plays · 34m"),
                        ),
                    "Top albums" to listOf(item("1. Hurry Up, We're Dreaming", "M83 · 3h 12m")),
                    "Top artists" to listOf(item("1. M83", "48 plays · 3h 12m"), item("2. Radiohead", "36 plays · 2h 41m")),
                ),
            )
        val output = File("build/reports/statistics-image.png")
        output.parentFile.mkdirs()
        assertTrue(ImageIO.write(image.toAwtImage(), "png", output))
        val decoded = ImageIO.read(output)
        assertEquals(image.width, decoded.width)
        assertEquals(image.height, decoded.height)
        assertContentEquals(
            image.toAwtImage().getRGB(0, 0, image.width, image.height, null, 0, image.width),
            decoded.getRGB(0, 0, decoded.width, decoded.height, null, 0, decoded.width),
        )
    }

    private fun render(
        sections: List<Pair<String, List<StatisticsItem>>>,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) = renderStatisticsImage(
        "Metrolist",
        "Statistics",
        "1 month",
        "In 1 month you listened to 128 plays for 9h 42m.",
        sections,
        TextMeasurer(createFontFamilyResolver(), LocaleList.current, Density(1f), direction),
        direction,
    )

    private fun ImageBitmap.pixels() = IntArray(width * height).also { readPixels(it) }

    private fun item(
        title: String,
        subtitle: String,
    ) = StatisticsItem(title, title, subtitle, null)

    private val items = List(100) { item("${it + 1}. " + "音楽 موسيقى Muzyka ".repeat(30), "100 plays · " + "詳細 ".repeat(30)) }
}
