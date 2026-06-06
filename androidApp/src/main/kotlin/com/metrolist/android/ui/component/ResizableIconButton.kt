/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * ResizableIconButton - Animated icon button with press feedback
 */

package com.metrolist.android.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import timber.log.Timber

@Composable
fun ResizableIconButton(
    onClick: () -> Unit,
    onPressEnd: () -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    hapticType: HapticType = HapticType.VIRTUAL_KEY,
    content: @Composable () -> Unit,
) {
    val hapticManager = rememberHapticManager()

    // Track press interactions
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    Timber.tag("Haptics").d("Trigger animated ResizableIconButton press type=%s", hapticType)
                    hapticManager.performHapticFeedback(hapticType)
                }

                is PressInteraction.Release -> {
                    // Button released
                    onPressEnd()
                }

                is PressInteraction.Cancel -> {
                    // Press cancelled
                    onPressEnd()
                }
            }
        }
    }

    Box(
        modifier =
            modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(
                    onClick = onClick,
                    enabled = enabled,
                    role = Role.Button,
                    interactionSource = interactionSource,
                    indication =
                        ripple(
                            bounded = false,
                            radius = 28.dp,
                            color = Color.White.copy(alpha = 0.2f),
                        ),
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
