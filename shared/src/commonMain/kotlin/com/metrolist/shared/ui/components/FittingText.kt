package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    BoxWithConstraints(modifier) {
        Text(
            text = if (textFitsWidth(text, style, constraints.maxWidth)) text else compactText,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
