@file:OptIn(ExperimentalMaterial3Api::class)
package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.NavItem

/**
 * Sidebar item components extracted from Main.kt
 * Provides various playlist and navigation item display modes
 */

/**
 * Navigation item for editing mode with drag handle and visibility toggle
 */
@Composable
fun EditingSidebarNavItem(
    navItem: NavItem,
    icon: ImageVector,
    onToggleVisibility: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = if (navItem.visible) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(24.dp)
        )
        Text(
            navItem.label,
            modifier = Modifier.padding(start = 12.dp).weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = if (navItem.visible) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
            maxLines = 1
        )

        Checkbox(
            checked = navItem.visible,
            onCheckedChange = { onToggleVisibility() },
            colors = CheckboxDefaults.colors(checkedColor = colorScheme.primary)
        )

        Icon(
            Icons.Default.DragIndicator,
            null,
            tint = colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = modifier.size(24.dp).padding(start = 4.dp)
        )
    }
}

/**
 * Playlist item for editing mode with drag handle and visibility toggle
 */
@Composable
fun EditingPlaylistItem(
    playlist: PlaylistItem,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            url = playlist.thumbnail ?: "",
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(4.dp))
        )
        Text(
            playlist.title,
            modifier = Modifier.padding(start = 10.dp).weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (isVisible) colorScheme.onSurface else colorScheme.onSurface.copy(alpha = 0.3f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Checkbox(
            checked = isVisible,
            onCheckedChange = { onToggleVisibility() },
            colors = CheckboxDefaults.colors(checkedColor = colorScheme.primary)
        )
        Icon(
            Icons.Default.DragIndicator,
            null,
            tint = colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = modifier.size(24.dp).padding(start = 4.dp)
        )
    }
}

/**
 * Standard playlist entry for list view with hover effects
 */
@Composable
fun SidebarPlaylistEntry(
    playlist: PlaylistItem,
    colorScheme: ColorScheme,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isLikedMusic = playlist.title.contains("Liked", ignoreCase = true)
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val hoverAlpha by animateFloatAsState(if (isHovered) 1f else 0f, label = "playlistHover")
    val thumbShape = RoundedCornerShape(6.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isHovered) colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)
            .hoverable(hoverIS)
            .clickable {
                AppState.isExpanded = false
                AppState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Thumbnail with hover play overlay
        PlaylistThumbnailWithOverlay(
            thumbnailUrl = playlist.thumbnail,
            shape = thumbShape,
            size = 48.dp,
            hoverAlpha = hoverAlpha,
            colorScheme = colorScheme
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                playlist.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isLikedMusic) FontWeight.Bold else FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLikedMusic) {
                    Icon(
                        Icons.Default.PushPin, null,
                        modifier = Modifier.size(11.dp).rotate(45f),
                        tint = colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(
                    text = "Playlist" + (playlist.author?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Grid view playlist entry with square thumbnail
 */
@Composable
fun SidebarPlaylistGridEntry(
    playlist: PlaylistItem,
    colorScheme: ColorScheme,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val hoverAlpha by animateFloatAsState(if (isHovered) 1f else 0f, label = "gridHover")
    val thumbShape = RoundedCornerShape(8.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isHovered) colorScheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)
            .hoverable(hoverIS)
            .clickable {
                AppState.isExpanded = false
                AppState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                onClick()
            }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            AsyncImage(
                url = playlist.thumbnail ?: "",
                modifier = Modifier.fillMaxSize(),
                shape = thumbShape
            )
            PlayOverlayBox(
                hoverAlpha = hoverAlpha,
                shape = thumbShape,
                iconSize = 15.dp,
                playButtonSize = 28.dp,
                colorScheme = colorScheme
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            playlist.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Collapsed playlist thumbnail for compact sidebar
 */
@Composable
fun CollapsedPlaylistThumb(
    playlist: PlaylistItem,
    colorScheme: ColorScheme,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val hoverAlpha by animateFloatAsState(if (isHovered) 1f else 0f, label = "collapsedThumbHover")
    val thumbShape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .fillMaxWidth()
            .hoverable(hoverIS)
            .clickable {
                AppState.isExpanded = false
                AppState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        PlaylistThumbnailWithOverlay(
            thumbnailUrl = playlist.thumbnail,
            shape = thumbShape,
            size = 48.dp,
            hoverAlpha = hoverAlpha,
            colorScheme = colorScheme,
            playButtonSize = 24.dp,
            playIconSize = 14.dp
        )
    }
}

/**
 * Reusable component for playlist thumbnail with hover play overlay
 */
@Composable
private fun PlaylistThumbnailWithOverlay(
    thumbnailUrl: String?,
    shape: RoundedCornerShape,
    size: androidx.compose.ui.unit.Dp,
    hoverAlpha: Float,
    colorScheme: ColorScheme,
    playButtonSize: androidx.compose.ui.unit.Dp = 28.dp,
    playIconSize: androidx.compose.ui.unit.Dp = 16.dp
) {
    Box(modifier = Modifier.size(size)) {
        AsyncImage(
            url = thumbnailUrl ?: "",
            modifier = Modifier.fillMaxSize(),
            shape = shape
        )
        PlayOverlayBox(
            hoverAlpha = hoverAlpha,
            shape = shape,
            iconSize = playIconSize,
            playButtonSize = playButtonSize,
            colorScheme = colorScheme
        )
    }
}

/**
 * Play overlay box for hover effects
 */
@Composable
private fun BoxScope.PlayOverlayBox(
    hoverAlpha: Float,
    shape: RoundedCornerShape,
    iconSize: androidx.compose.ui.unit.Dp,
    playButtonSize: androidx.compose.ui.unit.Dp,
    colorScheme: ColorScheme
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .alpha(hoverAlpha)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(playButtonSize)
                .clip(CircleShape)
                .background(colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.PlayArrow,
                null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}