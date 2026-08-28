package com.metrolist.shared.ui.components

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun FocusOutlineProvider(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val fallback = LocalIndication.current
    val color = MaterialTheme.colorScheme.primary
    val indication: Indication =
        remember(enabled, fallback, color) {
            if (enabled) FocusOutlineIndication(color) else fallback
        }
    CompositionLocalProvider(LocalIndication provides indication, content = content)
}

private data class FocusOutlineIndication(
    val color: Color,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = FocusOutlineIndicationNode(interactionSource, color)
}

private class FocusOutlineIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
) : Modifier.Node(),
    DrawModifierNode {
    private val focusInteractions = mutableSetOf<FocusInteraction.Focus>()
    private val pressInteractions = mutableSetOf<PressInteraction.Press>()

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focusInteractions += interaction
                    is FocusInteraction.Unfocus -> focusInteractions -= interaction.focus
                    is PressInteraction.Press -> pressInteractions += interaction
                    is PressInteraction.Release -> pressInteractions -= interaction.press
                    is PressInteraction.Cancel -> pressInteractions -= interaction.press
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val cornerRadius = CornerRadius(12.dp.toPx())
        if (pressInteractions.isNotEmpty()) {
            drawRoundRect(
                color = color.copy(alpha = 0.18f),
                cornerRadius = cornerRadius,
            )
        }
        if (focusInteractions.isNotEmpty()) {
            val strokeWidth = 3.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                size =
                    Size(
                        width = (size.width - strokeWidth).coerceAtLeast(0f),
                        height = (size.height - strokeWidth).coerceAtLeast(0f),
                    ),
                cornerRadius = cornerRadius,
                style = Stroke(strokeWidth),
            )
        }
    }
}
