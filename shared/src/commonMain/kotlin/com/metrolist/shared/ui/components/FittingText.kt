package com.metrolist.shared.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints

@Composable
internal fun textFitsWidth(
    text: String,
    style: TextStyle,
    width: Int,
): Boolean =
    !rememberTextMeasurer()
        .measure(
            text = text,
            style = style,
            constraints = Constraints(maxWidth = width),
            maxLines = 1,
            softWrap = false,
        ).hasVisualOverflow

@Composable
fun FittingText(
    text: String,
    compactText: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val textMeasurer = rememberTextMeasurer()
    val measurePolicy =
        remember(textMeasurer, text, compactText, style) {
            object : MeasurePolicy {
                override fun MeasureScope.measure(
                    measurables: List<Measurable>,
                    constraints: Constraints,
                ): MeasureResult {
                    val fullTextFits =
                        if (constraints.hasBoundedWidth) {
                            !textMeasurer
                                .measure(
                                    text = text,
                                    style = style,
                                    constraints = Constraints(maxWidth = constraints.maxWidth),
                                    maxLines = 1,
                                    softWrap = false,
                                ).hasVisualOverflow
                        } else {
                            true
                        }

                    val placeable =
                        if (fullTextFits) {
                            measurables[0].measure(constraints)
                        } else {
                            measurables.getOrNull(1)?.measure(constraints) ?: measurables[0].measure(constraints)
                        }

                    return layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }

                override fun IntrinsicMeasureScope.minIntrinsicWidth(
                    measurables: List<IntrinsicMeasurable>,
                    height: Int,
                ): Int =
                    if (measurables.size >= 2) {
                        measurables[1].minIntrinsicWidth(height)
                    } else {
                        measurables.firstOrNull()?.minIntrinsicWidth(height) ?: 0
                    }

                override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                    measurables: List<IntrinsicMeasurable>,
                    height: Int,
                ): Int = measurables.firstOrNull()?.maxIntrinsicWidth(height) ?: 0

                override fun IntrinsicMeasureScope.minIntrinsicHeight(
                    measurables: List<IntrinsicMeasurable>,
                    width: Int,
                ): Int = measurables.firstOrNull()?.minIntrinsicHeight(width) ?: 0

                override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                    measurables: List<IntrinsicMeasurable>,
                    width: Int,
                ): Int = measurables.firstOrNull()?.maxIntrinsicHeight(width) ?: 0
            }
        }

    Layout(
        modifier = modifier,
        content = {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = compactText,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        },
        measurePolicy = measurePolicy,
    )
}
