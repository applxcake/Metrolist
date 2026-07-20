/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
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
                    customActions = listOfNotNull(
                        onMoveUp?.let { action -> CustomAccessibilityAction("Move ${navItem.label} up") { action(); true } },
                        onMoveDown?.let { action -> CustomAccessibilityAction("Move ${navItem.label} down") { action(); true } },
                    )
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> onMoveUp?.let { it(); true } ?: false
                        Key.DirectionDown -> onMoveDown?.let { it(); true } ?: false
                        else -> false
                    }
                }
                .padding(horizontal = 12.dp),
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
                    customActions = listOfNotNull(
                        onMoveUp?.let { action -> CustomAccessibilityAction("Move ${playlist.title} up") { action(); true } },
                        onMoveDown?.let { action -> CustomAccessibilityAction("Move ${playlist.title} down") { action(); true } },
                    )
                }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> onMoveUp?.let { it(); true } ?: false
                        Key.DirectionDown -> onMoveDown?.let { it(); true } ?: false
                        else -> false
                    }
                }
                .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = playlist.thumbnail ?: "",
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(4.dp)),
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

@Composable
fun SidebarPlaylistEntry(
    playlist: PlaylistItem,
    colorScheme: ColorScheme,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    thumbSize: androidx.compose.ui.unit.Dp = 48.dp,
) {
    val isLikedMusic = playlist.title.contains("Liked", ignoreCase = true)
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val isFocused by hoverIS.collectIsFocusedAsState()
    val hoverAlpha by animateFloatAsState(if (isHovered || isFocused) 1f else 0f, label = "playlistHover")
    val thumbShape = RoundedCornerShape(6.dp)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isHovered || isFocused) colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)
                .hoverable(hoverIS)
                .clickable(
                    interactionSource = hoverIS,
                    indication = LocalIndication.current,
                ) {
                    PlayerState.isExpanded = false
                    PlaylistAlbumState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                    onClick()
                }.padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistThumbnailWithOverlay(
            thumbnailUrl = playlist.thumbnail,
            shape = thumbShape,
            size = thumbSize,
            hoverAlpha = hoverAlpha,
            colorScheme = colorScheme,
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                playlist.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isLikedMusic) FontWeight.Bold else FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLikedMusic) {
                    Icon(
                        MetrolistIcons.Default.PushPin,
                        null,
                        modifier = Modifier.size(11.dp).rotate(45f),
                        tint = colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    text = "Playlist" + (playlist.author?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SidebarPlaylistGridEntry(
    playlist: PlaylistItem,
    colorScheme: ColorScheme,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val isFocused by hoverIS.collectIsFocusedAsState()
    val hoverAlpha by animateFloatAsState(if (isHovered || isFocused) 1f else 0f, label = "gridHover")
    val thumbShape = RoundedCornerShape(8.dp)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isHovered || isFocused) colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)
                .hoverable(hoverIS)
                .clickable(interactionSource = hoverIS, indication = LocalIndication.current) {
                    PlayerState.isExpanded = false
                    PlaylistAlbumState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                    onClick()
                }.padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            AsyncImage(
                url = playlist.thumbnail ?: "",
                modifier = Modifier.fillMaxSize(),
                shape = thumbShape,
            )
            PlayOverlayBox(
                hoverAlpha = hoverAlpha,
                shape = thumbShape,
                iconSize = 15.dp,
                playButtonSize = 28.dp,
                colorScheme = colorScheme,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            playlist.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CollapsedPlaylistThumb(
    playlist: PlaylistItem,
    colorScheme: ColorScheme,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val isFocused by hoverIS.collectIsFocusedAsState()
    val hoverAlpha by animateFloatAsState(if (isHovered || isFocused) 1f else 0f, label = "collapsedThumbHover")
    val thumbShape = RoundedCornerShape(8.dp)

    Box(
        modifier =
            modifier
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .fillMaxWidth()
                .hoverable(hoverIS)
                .clickable(interactionSource = hoverIS, indication = LocalIndication.current) {
                    PlayerState.isExpanded = false
                    PlaylistAlbumState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                    onClick()
                },
        contentAlignment = Alignment.Center,
    ) {
        PlaylistThumbnailWithOverlay(
            thumbnailUrl = playlist.thumbnail,
            shape = thumbShape,
            size = 48.dp,
            hoverAlpha = hoverAlpha,
            colorScheme = colorScheme,
            playButtonSize = 24.dp,
            playIconSize = 14.dp,
        )
    }
}

@Composable
private fun PlaylistThumbnailWithOverlay(
    thumbnailUrl: String?,
    shape: RoundedCornerShape,
    size: androidx.compose.ui.unit.Dp,
    hoverAlpha: Float,
    colorScheme: ColorScheme,
    playButtonSize: androidx.compose.ui.unit.Dp = 28.dp,
    playIconSize: androidx.compose.ui.unit.Dp = 16.dp,
) {
    Box(modifier = Modifier.size(size)) {
        AsyncImage(
            url = thumbnailUrl ?: "",
            modifier = Modifier.fillMaxSize(),
            shape = shape,
        )
        PlayOverlayBox(
            hoverAlpha = hoverAlpha,
            shape = shape,
            iconSize = playIconSize,
            playButtonSize = playButtonSize,
            colorScheme = colorScheme,
        )
    }
}

@Composable
private fun BoxScope.PlayOverlayBox(
    hoverAlpha: Float,
    shape: RoundedCornerShape,
    iconSize: androidx.compose.ui.unit.Dp,
    playButtonSize: androidx.compose.ui.unit.Dp,
    colorScheme: ColorScheme,
) {
    Box(
        modifier =
            Modifier
                .matchParentSize()
                .alpha(hoverAlpha)
                .clip(shape)
                .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(playButtonSize)
                    .clip(CircleShape)
                    .background(colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                MetrolistIcons.Outlined.PlayArrow,
                null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
