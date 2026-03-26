@file:OptIn(ExperimentalMaterial3Api::class)
package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.constants.BottomPlayerHeight
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.ui.components.WindowControls
import com.metrolist.desktop.ui.components.FloatingAccountPanel
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious

/**
 * Top bar with integrated player and search functionality
 * Extracted from Main.kt to reduce file size and improve organization
 */
@Composable
fun TopBarWithPlayer(
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    showSearchInTopBar: Boolean = false,
    showAccountPanel: Boolean = false,
    onShowAccountPanel: () -> Unit = {},
    onDismissAccountPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth().height(BottomPlayerHeight + 4.dp),
        color = colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSearchInTopBar) {
                    TopBarSearchField(
                        searchText = searchText,
                        onSearchChange = onSearchChange,
                        colorScheme = colorScheme,
                        modifier = Modifier.width(320.dp)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                IconButton(
                    onClick = onShowAccountPanel,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "Account menu",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.weight(1f))
                WindowControls(
                    onClose = onClose,
                    onMinimize = onMinimize,
                    onMaximize = onMaximize,
                    colorScheme = colorScheme
                )
            }
            StandardBottomPlayer(colorScheme)
        }
    }

    if (showAccountPanel) {
        FloatingAccountPanel(
            colorScheme = colorScheme,
            onDismiss = onDismissAccountPanel
        )
    }
}

/**
 * Search field for the top bar
 */
@Composable
private fun TopBarSearchField(
    searchText: String,
    onSearchChange: (String) -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(280.dp).height(36.dp),
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = "Search",
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchText.isEmpty()) {
                    Text(
                        "Search...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = searchText,
                    onValueChange = onSearchChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                    modifier = Modifier.fillMaxSize(),
                    singleLine = true,
                    cursorBrush = SolidColor(colorScheme.primary),
                    decorationBox = { innerTextField -> innerTextField() }
                )
            }
        }
    }
}

/**
 * Compact player for top bar with basic controls
 */
@Composable
fun MiniTopBarPlayer(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    val track = AppState.currentTrack

    Row(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Album artwork
        AsyncImage(
            url = track?.thumbnail ?: "",
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(4.dp))
        )

        // Track info
        Column {
            Text(
                track?.title ?: "",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp)
            )
            Text(
                track?.artists?.joinToString { it.name } ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp)
            )
        }

        // Player controls
        PlayerControls(
            isPlaying = AppState.isPlaying,
            onPrevious = { AppState.skipPrevious() },
            onPlayPause = { AppState.togglePlay() },
            onNext = { AppState.skipNext() },
            modifier = Modifier
        )
    }
}

/**
 * Mini player component for sidebar
 */
@Composable
fun MiniPlayerInSidebar(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    val track = AppState.currentTrack

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AsyncImage(
                url = track?.thumbnail ?: "",
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track?.title ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track?.artists?.joinToString { it.name } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { AppState.togglePlay() }) {
                Icon(
                    if (AppState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (AppState.isPlaying) "Pause" else "Play",
                    tint = colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Reusable player controls component
 */
@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(22.dp)
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.SkipNext, "Next", modifier = Modifier.size(18.dp))
        }
    }
}