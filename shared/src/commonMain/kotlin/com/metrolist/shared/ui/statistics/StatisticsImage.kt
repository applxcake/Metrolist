package com.metrolist.shared.ui.statistics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsUiState

internal fun StatisticsUiState.canExportStatistics(): Boolean = hasLoaded && !isLoading && errorMessage == null && totalTracks > 0

internal fun renderStatisticsImage(
    appName: String,
    title: String,
    period: String,
    summary: String,
    sections: List<Pair<String, List<StatisticsItem>>>,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
): ImageBitmap {
    val width = 1080
    val padding = 64f
    val contentWidth = width - padding.toInt() * 2
    val density = Density(1f)
    val foreground = Color(0xFFF4F0FF)
    val secondary = Color(0xFFC9C3D8)
    val accent = Color(0xFFD0BCFF)

    fun measure(
        text: String,
        size: Int,
        color: Color,
        bold: Boolean = false,
        lines: Int = 1,
    ) = textMeasurer.measure(
        text,
        style =
            TextStyle(
                color = color,
                fontSize = size.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            ),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(minWidth = contentWidth, maxWidth = contentWidth),
        density = density,
        layoutDirection = layoutDirection,
    )
    val header =
        listOf(
            measure(appName, 28, accent, bold = true),
            measure(title, 58, foreground, bold = true, lines = 2),
            measure(period, 32, accent),
            measure(summary, 30, secondary, lines = 3),
        )
    val rankings =
        sections.filter { it.second.isNotEmpty() }.map { (label, items) ->
            measure(label, 36, accent, bold = true, lines = 2) to
                items.take(3).map { item ->
                    measure(item.title, 34, foreground, bold = true, lines = 2) to measure(item.subtitle, 26, secondary, lines = 2)
                }
        }
    val headerHeight = header.sumOf { it.size.height + 20 }
    val sectionHeights =
        rankings.map { (label, rows) ->
            label.size.height + 36 + rows.sumOf { (name, subtitle) -> name.size.height + subtitle.size.height + 28 }
        }
    val height = padding.toInt() * 2 + headerHeight + sectionHeights.sum() + rankings.size * 32
    val bitmap = ImageBitmap(width, height)
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(width.toFloat(), height.toFloat())) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF282139), Color(0xFF14121B))))
        var y = padding
        header.forEach { text ->
            drawText(text, topLeft = Offset(padding, y))
            y += text.size.height + 20
        }
        rankings.forEachIndexed { index, (label, rows) ->
            drawRoundRect(
                Color.White.copy(alpha = 0.045f),
                topLeft = Offset(padding - 20, y),
                size = Size(contentWidth + 40f, sectionHeights[index].toFloat()),
                cornerRadius = CornerRadius(24f),
            )
            y += 16
            drawText(label, topLeft = Offset(padding, y))
            y += label.size.height + 20
            rows.forEach { (name, subtitle) ->
                drawText(name, topLeft = Offset(padding, y))
                y += name.size.height + 4
                drawText(subtitle, topLeft = Offset(padding, y))
                y += subtitle.size.height + 24
            }
            y += 32
        }
    }
    return bitmap
}
