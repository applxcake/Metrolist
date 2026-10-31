package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(InternalComposeUiApi::class)
class RomanizedWipeGeometryTest {
    init {
        registerSkikoComposeImplementation()
    }

    private val layout =
        TextMeasurer(createFontFamilyResolver(), LocaleList.current, Density(1f), LayoutDirection.Ltr)
            .measure(AnnotatedString("ga\u00A0"))

    @Test
    fun sourceGapTraversesOnlyTheRomanizedSpace() {
        val line = spacedLine()

        assertEquals(40f, line.mainStart[1])
        assertEquals(20f, line.romanizedWipePosition(20f))
        assertEquals(22.5f, line.romanizedWipePosition(30f))
        assertEquals(25f, line.romanizedWipePosition(40f))
        assertEquals(40f, line.romanizedWipePosition(50f))
        assertEquals(55f, line.romanizedWipePosition(60f))
        assertEquals(140f, line.drawX[1])
    }

    @Test
    fun sourceGapWithoutARomanizedSpaceDoesNotAdvanceTheNextSyllable() {
        val line = spacedLine(firstAdvance = 20f)

        for (x in 20..40) assertEquals(20f, line.romanizedWipePosition(x.toFloat()))
        assertEquals(35f, line.romanizedWipePosition(50f))
    }

    @Test
    fun whitespaceIncludedInSourceSyllablesIsExcludedFromGlyphSpans() {
        for (space in listOf(' ', '\u00A0')) {
            val line =
                buildLine(
                    mainText = "가${space}${space}나",
                    charXMap = floatArrayOf(0f, 20f, 30f, 40f, 60f),
                    clusters = listOf(cluster(0, 0, 2, 20f, 25f), cluster(1, 2, 4, 30f, 30f)),
                )

            assertEquals(20f, line.mainEnd[0])
            assertEquals(40f, line.mainStart[1])
            assertEquals(22.5f, line.romanizedWipePosition(30f))
        }
    }

    @Test
    fun adjacentSyllablesUseFractionalAdvancesWithoutRoundedLayoutPadding() {
        val line =
            buildLine(
                mainText = "가나",
                charXMap = floatArrayOf(0f, 20f, 40f),
                clusters = listOf(cluster(0, 0, 1, 20.25f, 20.25f), cluster(1, 1, 2, 30f, 30f)),
            )

        assertEquals(20.25f, line.localStart[1])
        assertEquals(20.25f, line.romanizedWipePosition(20f))
        assertEquals(35.25f, line.romanizedWipePosition(30f))
    }

    @Test
    fun rtlSourceUsesTheSameLogicalWipeAndPreservesRightAlignedPositions() {
        val line = spacedLine(isRtl = true)

        assertEquals(25f, line.drawX[0])
        assertEquals(50f, line.drawX[1])
        assertEquals(22.5f, line.romanizedWipePosition(30f))
        assertEquals(40f, line.romanizedWipePosition(50f))
    }

    @Test
    fun wrappedLinesRestartRomanizedCoordinatesAndRetainGlobalSourceCoordinates() {
        val line =
            buildLine(
                mainText = "가\n나 다",
                charXMap = floatArrayOf(0f, 20f, 20f, 40f, 60f, 80f),
                clusters = listOf(cluster(1, 2, 3, 20f, 25f, 1), cluster(2, 4, 5, 30f, 30f, 1)),
                lineIndex = 1,
            )

        assertEquals(0f, line.localStart[0])
        assertEquals(-5f, line.romanizedWipePosition(15f))
        assertEquals(0f, line.romanizedWipePosition(20f))
        assertEquals(22.5f, line.romanizedWipePosition(50f))
        assertEquals(55f, line.romanizedWipePosition(80f))
        assertEquals(60f, line.romanizedWipePosition(85f))
        val forward = (15..85).map { line.romanizedWipePosition(it.toFloat()) }
        assertTrue(forward.zipWithNext().all { (a, b) -> a <= b })
        assertEquals(forward.reversed(), (85 downTo 15).map { line.romanizedWipePosition(it.toFloat()) })
    }

    private fun spacedLine(
        firstAdvance: Float = 25f,
        isRtl: Boolean = false,
    ): RomanLineStatics =
        buildLine(
            mainText = if (isRtl) "א ב" else "가 나",
            charXMap = floatArrayOf(0f, 20f, 40f, 60f),
            clusters = listOf(cluster(0, 0, 1, 20f, firstAdvance), cluster(1, 2, 3, 30f, 30f)),
            isRtl = isRtl,
        )

    private fun cluster(
        wordIndex: Int,
        start: Int,
        end: Int,
        visibleWidth: Float,
        advance: Float,
        lineIndex: Int = 0,
    ) = RomanizedWordCluster(
        wordIndex = wordIndex,
        startIndex = start,
        endIndex = end,
        lineIdx = lineIndex,
        subLayout = layout,
        exactAdvance = advance,
        romanWidth = advance + 0.75f,
        visibleWidth = visibleWidth,
    )

    private fun buildLine(
        mainText: String,
        charXMap: FloatArray,
        clusters: List<RomanizedWordCluster>,
        isRtl: Boolean = false,
        lineIndex: Int = 0,
    ): RomanLineStatics {
        val count = lineIndex + 1
        return buildRomanStatics(
            romanLines = Array(count) { if (it == lineIndex) clusters else emptyList() },
            charXMap = charXMap,
            mainText = mainText,
            romanStartShift = floatArrayOf(0f, 100f, 200f),
            lineBaselines = FloatArray(count) { 20f },
            lineBottoms = FloatArray(count) { 25f },
            lineLefts = FloatArray(count) { if (isRtl) 20f else 0f },
            lineRights = FloatArray(count) { 80f },
            lineStarts = FloatArray(count) { it * 20f },
            lineIsRtl = BooleanArray(count) { isRtl },
            alignment = if (isRtl) TextAlign.Right else TextAlign.Left,
            canvasWidthPx = 100f,
            lineCount = count,
            fontSizePx = 20f,
            lineExtraHeight = 10f,
            totalWidth = charXMap.last(),
            extraPaddingPx = 0f,
        ).lines[lineIndex]!!
    }
}
