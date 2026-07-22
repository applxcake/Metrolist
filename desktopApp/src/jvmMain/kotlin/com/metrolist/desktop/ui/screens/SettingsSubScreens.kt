/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.desktop.ui.screens.settings.ContentSettingsScreen
import com.metrolist.desktop.ui.screens.settings.IntegrationsSettingsScreen
import com.metrolist.desktop.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.desktop.ui.screens.settings.PrivacySettingsScreen
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import sh.calvin.reorderable.ReorderableColumn

@Composable
fun ThemeColorGrid(colorScheme: ColorScheme) {
    val themeColors =
        listOf(
            0xFF6750A4,
            0xFFFF5722,
            0xFF2196F3,
            0xFF4CAF50,
            0xFFFFC107,
            0xFF9C27B0,
            0xFF00BCD4,
            0xFFE91E63,
            0xFF795548,
            0xFF607D8B,
            0xFF8BC34A,
            0xFFFF9800,
        )

    Column(modifier = Modifier.padding(16.dp)) {
        LazyRow(
            modifier = Modifier.semantics { selectableGroup() },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(themeColors) { color ->
                val isSelected = Settings.shared.selectedThemeColor == color
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.2f else 1f,
                    animationSpec = tween(200),
                )

                Box(
                    modifier =
                        Modifier
                            .size(48.dp)
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                            .background(
                                androidx.compose.ui.graphics
                                    .Color(color),
                                CircleShape,
                            ).selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { Settings.shared.selectedThemeColor = color },
                            ).then(
                                if (isSelected) {
                                    Modifier.border(3.dp, colorScheme.primary, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            MetrolistIcons.Filled.Check,
                            contentDescription = "Selected",
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Custom Color:",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface,
            )

            var customColor by remember { mutableStateOf("#6750A4") }
            val colorValid = customColor.matches(Regex("#[0-9a-fA-F]{6}"))

            OutlinedTextField(
                value = customColor,
                onValueChange = { newValue ->
                    customColor = newValue
                    if (newValue.matches(Regex("#[0-9a-fA-F]{6}"))) {
                        Settings.shared.selectedThemeColor = java.lang.Long.parseLong("FF${newValue.drop(1)}", 16)
                    }
                },
                label = { Text("HEX Color") },
                placeholder = { Text("#6750A4") },
                modifier = Modifier.weight(1f),
                isError = !colorValid,
                supportingText =
                    if (colorValid) {
                        null
                    } else {
                        { Text("Use a six-digit color such as #6750A4") }
                    },
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorScheme.primary,
                        unfocusedBorderColor = colorScheme.outline,
                    ),
            )
        }
    }
}

@Composable
fun LyricsProviderList(colorScheme: ColorScheme) {
    val order = LyricsState.lyricsProviderOrder
    ReorderableColumn(
        list = order,
        onSettle = { from, to ->
            val newOrder = order.toMutableList().apply { add(to, removeAt(from)) }
            LyricsState.updateLyricsProviderOrder(newOrder)
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { index, provider, isDragging ->
        ReorderableItem {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            if (isDragging) {
                                colorScheme.surfaceContainerHigh
                            } else {
                                colorScheme.surface
                            },
                    ),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .semantics {
                                customActions =
                                    buildList {
                                        if (index > 0) {
                                            add(
                                                CustomAccessibilityAction("Move up") {
                                                    LyricsState.updateLyricsProviderOrder(
                                                        order.toMutableList().apply { add(index - 1, removeAt(index)) },
                                                    )
                                                    true
                                                },
                                            )
                                        }
                                        if (index < order.lastIndex) {
                                            add(
                                                CustomAccessibilityAction("Move down") {
                                                    LyricsState.updateLyricsProviderOrder(
                                                        order.toMutableList().apply { add(index + 1, removeAt(index)) },
                                                    )
                                                    true
                                                },
                                            )
                                        }
                                    }
                            }.onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                                when {
                                    event.key == Key.DirectionUp && index > 0 -> {
                                        LyricsState.updateLyricsProviderOrder(
                                            order.toMutableList().apply { add(index - 1, removeAt(index)) },
                                        )
                                        true
                                    }

                                    event.key == Key.DirectionDown && index < order.lastIndex -> {
                                        LyricsState.updateLyricsProviderOrder(
                                            order.toMutableList().apply { add(index + 1, removeAt(index)) },
                                        )
                                        true
                                    }

                                    else -> {
                                        false
                                    }
                                }
                            }.focusable()
                            .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        MetrolistIcons.Filled.DragIndicator,
                        contentDescription = "Drag to reorder",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp).draggableHandle(),
                    )

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            provider.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            when (provider) {
                                LyricsProvider.BETTERLYRICS -> "BetterLyrics"
                                LyricsProvider.UNISON -> "Unison"
                                LyricsProvider.LRCLIB -> "LRCLib"
                                LyricsProvider.KUGOU -> "KuGou"
                                LyricsProvider.PAXSENIX -> "Paxsenix"
                                LyricsProvider.LYRICSPLUS -> "LyricsPlus"
                                LyricsProvider.YOUTUBE -> "YouTube"
                                LyricsProvider.SIMPMUSIC -> "SimpMusic"
                                LyricsProvider.YOUTUBESUBTITLE -> "YouTube Subtitle"
                                LyricsProvider.AUTO -> "Auto (detect best)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }

                    Switch(
                        checked = provider in LyricsState.lyricsEnabledProviders,
                        onCheckedChange = { enabled ->
                            LyricsState.toggleLyricsProvider(provider, enabled)
                        },
                        colors =
                            SwitchDefaults.colors(
                                checkedThumbColor = colorScheme.primary,
                                checkedTrackColor = colorScheme.primary.copy(alpha = 0.3f),
                                uncheckedThumbColor = colorScheme.outline,
                                uncheckedTrackColor = colorScheme.surfaceVariant,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
fun AppearanceSettingsWrapper(colorScheme: ColorScheme) {
    AppearanceSettingsScreen(colorScheme)
}

@Composable
fun ContentSettingsScreenWrapper(colorScheme: ColorScheme) {
    ContentSettingsScreen(colorScheme)
}

@Composable
fun PlayerSettingsWrapper(colorScheme: ColorScheme) {
    PlayerSettingsScreen(colorScheme)
}

@Composable
fun PrivacySettingsWrapper(colorScheme: ColorScheme) {
    PrivacySettingsScreen(colorScheme)
}

@Composable
fun IntegrationsSettingsWrapper(colorScheme: ColorScheme) {
    IntegrationsSettingsScreen(colorScheme)
}
