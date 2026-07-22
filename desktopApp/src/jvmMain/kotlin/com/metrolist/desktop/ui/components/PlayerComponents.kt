/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.constants.BottomPlayerHeight
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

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
    onRefresh: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().height(BottomPlayerHeight + 4.dp),
        color = colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onRefresh?.let { refresh ->
                    IconButton(onClick = refresh, modifier = Modifier.size(48.dp)) {
                        Icon(
                            MetrolistIcons.Outlined.Refresh,
                            contentDescription = "Refresh Home",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (showSearchInTopBar) {
                    TopBarSearchField(
                        searchText = searchText,
                        onSearchChange = onSearchChange,
                        colorScheme = colorScheme,
                        modifier = Modifier.width(320.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                IconButton(
                    onClick = onShowAccountPanel,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.MoreVert,
                        contentDescription = "Account menu",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(Modifier.weight(1f))
                WindowControls(
                    onClose = onClose,
                    onMinimize = onMinimize,
                    onMaximize = onMaximize,
                    colorScheme = colorScheme,
                )
            }
            StandardBottomPlayer(colorScheme)
        }
    }

    if (showAccountPanel) {
        FloatingAccountPanel(
            colorScheme = colorScheme,
            onDismiss = onDismissAccountPanel,
        )
    }
}

@Composable
private fun TopBarSearchField(
    searchText: String,
    onSearchChange: (String) -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.width(280.dp).height(36.dp),
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                MetrolistIcons.Outlined.Search,
                contentDescription = "Search",
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchText.isEmpty()) {
                    Text(
                        "Search...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = searchText,
                    onValueChange = onSearchChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                    modifier = Modifier.fillMaxSize().semantics { contentDescription = "Search music" },
                    singleLine = true,
                    cursorBrush = SolidColor(colorScheme.primary),
                    decorationBox = { innerTextField -> innerTextField() },
                )
            }
        }
    }
}

@Composable
fun MiniTopBarPlayer(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val track = PlayerState.currentTrack

    Row(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AsyncImage(
            url = track?.thumbnail ?: "",
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(4.dp)),
        )

        Column {
            Text(
                track?.title ?: "",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
            Text(
                track?.artists?.joinToString { it.name } ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
        }

        PlayerControls(
            isPlaying = PlayerState.isPlaying,
            onPrevious = { PlayerState.skipPrevious() },
            onPlayPause = { PlayerState.togglePlay() },
            onNext = { PlayerState.skipNext() },
            modifier = Modifier,
        )
    }
}

@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
            Icon(MetrolistIcons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(18.dp))
        }
        IconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
            Icon(MetrolistIcons.Rounded.SkipNext, "Next", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun ExpandedControls(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expandedBackInteractionSource = remember { MutableInteractionSource() }
    val expandedNextInteractionSource = remember { MutableInteractionSource() }
    val expandedPlayPauseInteractionSource = remember { MutableInteractionSource() }

    val expandedIsBackPressed by expandedBackInteractionSource.collectIsPressedAsState()
    val expandedIsNextPressed by expandedNextInteractionSource.collectIsPressedAsState()
    val expandedIsPlayPausePressed by expandedPlayPauseInteractionSource.collectIsPressedAsState()

    val expandedPlayPauseWeight by animateFloatAsState(
        targetValue =
            if (expandedIsPlayPausePressed) {
                2.2f
            } else if (expandedIsBackPressed ||
                expandedIsNextPressed
            ) {
                1.2f
            } else {
                1.8f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val expandedBackButtonWeight by animateFloatAsState(
        targetValue =
            if (expandedIsBackPressed) {
                0.65f
            } else if (expandedIsPlayPausePressed) {
                0.35f
            } else {
                0.45f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val expandedNextButtonWeight by animateFloatAsState(
        targetValue =
            if (expandedIsNextPressed) {
                0.65f
            } else if (expandedIsPlayPausePressed) {
                0.35f
            } else {
                0.45f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )

    Row(
        modifier =
            modifier
                .width(280.dp)
                .wrapContentWidth(Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // Previous button - weight animation
        FilledTonalButton(
            onClick = onPrevious,
            shape = RoundedCornerShape(28.dp),
            interactionSource = expandedBackInteractionSource,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier =
                Modifier
                    .height(52.dp)
                    .weight(expandedBackButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipPrevious, "Previous", modifier = Modifier.size(24.dp))
        }

        Spacer(Modifier.width(8.dp))

        // Play/Pause - pill button with weight animation
        val playButtonShape =
            if (Settings.shared.useRoundedRectPlayButton) {
                RoundedCornerShape(16.dp)
            } else {
                RoundedCornerShape(28.dp)
            }

        FilledTonalButton(
            onClick = onPlayPause,
            shape = playButtonShape,
            interactionSource = expandedPlayPauseInteractionSource,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            contentPadding = PaddingValues(horizontal = 40.dp, vertical = 0.dp),
            modifier =
                Modifier
                    .height(56.dp)
                    .widthIn(min = 160.dp)
                    .weight(expandedPlayPauseWeight),
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    if (isPlaying) "Pause" else "Play",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Next button - weight animation
        FilledTonalButton(
            onClick = onNext,
            shape = RoundedCornerShape(28.dp),
            interactionSource = expandedNextInteractionSource,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier =
                Modifier
                    .height(52.dp)
                    .weight(expandedNextButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipNext, "Next", modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun LyricsSelectionActions(
    isSelectionMode: Boolean,
    selectedIndices: MutableList<Int>,
    lyrics: List<LyricsEntry>,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isSelectionMode) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onDismiss,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorScheme.surfaceVariant,
                        contentColor = colorScheme.onSurfaceVariant,
                    ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(MetrolistIcons.Default.Close, null, Modifier.padding(end = 8.dp))
                Text("Cancel")
            }
            Button(
                onClick = {
                    val text =
                        selectedIndices
                            .sorted()
                            .mapNotNull { lyrics.getOrNull(it)?.text }
                            .joinToString("\n")
                    AppState.copyToClipboard(text)
                    onDismiss()
                },
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                    ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(MetrolistIcons.Default.ContentCopy, null, Modifier.padding(end = 8.dp))
                Text("Copy")
            }
        }
    }
}
