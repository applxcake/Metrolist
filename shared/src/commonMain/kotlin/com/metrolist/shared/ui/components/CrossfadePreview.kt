package com.metrolist.shared.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun CrossfadePreview(
    durationSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val incoming = MaterialTheme.colorScheme.primary
    val outgoing = MaterialTheme.colorScheme.tertiary
    val waveform = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(144.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            val middle = size.height / 2f
            val halfHeight = size.height * 0.34f
            repeat(56) { index ->
                val x = index * size.width / 55f
                val amplitude = (0.25f + 0.75f * abs(sin(index * 1.73f))) * halfHeight
                drawLine(waveform, Offset(x, middle - amplitude), Offset(x, middle + amplitude), 2f)
            }

            val fadeOut = Path().apply {
                moveTo(0f, middle - halfHeight)
                cubicTo(size.width * 0.45f, middle - halfHeight, size.width * 0.55f, middle + halfHeight, size.width, middle + halfHeight)
            }
            val fadeIn = Path().apply {
                moveTo(0f, middle + halfHeight)
                cubicTo(size.width * 0.45f, middle + halfHeight, size.width * 0.55f, middle - halfHeight, size.width, middle - halfHeight)
            }
            drawPath(fadeOut, outgoing, style = Stroke(4f, cap = StrokeCap.Round))
            drawPath(fadeIn, incoming, style = Stroke(4f, cap = StrokeCap.Round))
            drawLine(incoming, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 2f)
        }
        Text(
            text = "$durationSeconds seconds",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
