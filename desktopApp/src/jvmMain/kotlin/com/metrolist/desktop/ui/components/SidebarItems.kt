/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun EditingSidebarNavItem(
    navItem: NavItem,
    icon: ImageVector,
    onToggleVisibility: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .semantics {
                    customActions =
                        listOfNotNull(
                            onMoveUp?.let { action ->
                                CustomAccessibilityAction("Move ${navItem.label} up") {
                                    action()
                                    true
                                }
                            },
                            onMoveDown?.let { action ->
                                CustomAccessibilityAction("Move ${navItem.label} down") {
                                    action()
                                    true
                                }
                            },
                        )
                }.onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> {
                            onMoveUp?.let {
                                it()
                                true
                            } ?: false
                        }

                        Key.DirectionDown -> {
                            onMoveDown?.let {
                                it()
                                true
                            } ?: false
                        }

                        else -> {
                            false
                        }
                    }
                }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            null,
            tint = if (navItem.visible) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(24.dp),
        )
        Text(
            navItem.label,
            modifier = Modifier.padding(start = 12.dp).weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = if (navItem.visible) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Checkbox(
            checked = navItem.visible,
            onCheckedChange = { onToggleVisibility() },
            colors = CheckboxDefaults.colors(checkedColor = colorScheme.primary),
        )

        Icon(
            MetrolistIcons.Default.DragIndicator,
            null,
            tint = colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = modifier.size(24.dp).padding(start = 4.dp),
        )
    }
}

@Composable
fun EditingPlaylistItem(
    playlist: PlaylistItem,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .semantics {
                    customActions =
                        listOfNotNull(
                            onMoveUp?.let { action ->
                                CustomAccessibilityAction("Move ${playlist.title} up") {
                                    action()
                                    true
                                }
                            },
                            onMoveDown?.let { action ->
                                CustomAccessibilityAction("Move ${playlist.title} down") {
                                    action()
                                    true
                                }
                            },
                        )
                }.onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> {
                            onMoveUp?.let {
                                it()
                                true
                            } ?: false
                        }

                        Key.DirectionDown -> {
                            onMoveDown?.let {
                                it()
                                true
                            } ?: false
                        }

                        else -> {
                            false
                        }
                    }
                }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = playlist.thumbnail ?: "",
            modifier = Modifier.size(36.dp).clip(MaterialTheme.shapes.extraSmall),
        )
        Text(
            playlist.title,
            modifier = Modifier.padding(start = 10.dp).weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (isVisible) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Checkbox(
            checked = isVisible,
            onCheckedChange = { onToggleVisibility() },
            colors = CheckboxDefaults.colors(checkedColor = colorScheme.primary),
        )
        Icon(
            MetrolistIcons.Default.DragIndicator,
            null,
            tint = colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = modifier.size(24.dp).padding(start = 4.dp),
        )
    }
}
