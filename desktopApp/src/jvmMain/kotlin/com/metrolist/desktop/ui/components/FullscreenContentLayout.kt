package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.close_fullscreen_player
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.no_lyrics_for_this_track
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun FullscreenContentLayout(
    currentTrack: SongItem?,
    isPlaying: Boolean,
    artworkSize: Dp,
    isWide: Boolean,
    toggleWindowFullscreen: () -> Unit,
    closeExpandedPlayer: () -> Unit,
) {
    val lyricsFraction by animateFloatAsState(
        targetValue = if (UiState.showLyricsDrawer) 1f else 0f,
        animationSpec = tween(450, easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)),
        label = "lyricsFraction",
    )
    var subtitleOffset by remember { mutableStateOf(IntOffset.Zero) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .widthIn(max = 1800.dp)
                    .fillMaxHeight(),
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PlayerContentColumn(
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        artworkSize = artworkSize,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        toggleWindowFullscreen = toggleWindowFullscreen,
                    )

                    if (lyricsFraction > 0.001f) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(lyricsFraction)
                                    .fillMaxHeight()
                                    .clipToBounds()
                                    .graphicsLayer {
                                        alpha = (lyricsFraction * 1.5f).coerceIn(0f, 1f)
                                        translationX = (1f - lyricsFraction) * 120.dp.toPx()
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(640.dp)
                                        .fillMaxHeight()
                                        .padding(top = 80.dp, bottom = 48.dp, end = 32.dp, start = 16.dp),
                            ) {
                                LyricsSection()
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(24.dp))

                    IconButton(
                        onClick = closeExpandedPlayer,
                        modifier =
                            Modifier
                                .align(Alignment.End)
                                .padding(end = 24.dp)
                                .size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.close_fullscreen_player),
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    PlayerCoreContent(
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        artworkSize = artworkSize,
                        toggleWindowFullscreen = toggleWindowFullscreen,
                    )

                    Spacer(Modifier.height(24.dp))

                    AnimatedVisibility(
                        visible = UiState.showLyricsDrawer,
                        enter =
                            expandVertically(
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = 380f),
                            ) + fadeIn(spring(dampingRatio = 0.8f, stiffness = 380f)),
                        exit =
                            shrinkVertically(
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                            ) + fadeOut(spring(dampingRatio = 0.88f, stiffness = 450f)),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .heightIn(min = 200.dp, max = 400.dp),
                        ) {
                            LyricsSection()
                        }
                    }

                    Spacer(Modifier.height(32.dp))
                }
            }

            // Subtitle Overlay
            if (PlayerState.isSubtitleActive && !UiState.showLyricsDrawer) {
                val playbackPos by PlayerState.playbackPosition.collectAsState(0L)
                val castState by PlayerState.castManager.state.collectAsState()
                val smoothPosition =
                    rememberSmoothLyricsPosition(
                        currentPosition = playbackPos,
                        isPlaying = PlayerState.isPlaying,
                        songId = PlayerState.currentTrack?.id,
                        isCasting = castState.isConnected,
                    )
                SubtitleOverlay(
                    currentPosition = smoothPosition,
                    offset = subtitleOffset,
                    onOffsetChange = { subtitleOffset = it },
                    bottomPadding = 120.dp,
                )
            }
        }
    }
}

@Composable
private fun LyricsSection() {
    val colorScheme = MaterialTheme.colorScheme
    val isSolid = Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.SOLID
    val lyricsTextColor by animateColorAsState(
        targetValue = if (isSolid) colorScheme.onSurface else Color.White,
        label = "LyricsSectionTextColor",
    )
    DesktopLyricsContent(textColor = lyricsTextColor, textSizeMultiplier = 1.2f, showSelectionActions = true)
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun DesktopLyricsContent(
    textColor: Color,
    textSizeMultiplier: Float = 1.0f,
    showSelectionActions: Boolean = false,
) {
    val currentSongId = PlayerState.currentTrack?.id
    val isMatchingTrack = currentSongId != null && currentSongId == LyricsState.currentLyricsSongId
    val lyricsRaw = if (isMatchingTrack) LyricsState.currentLyrics ?: "" else ""
    val playerPos by PlayerState.playbackPosition.collectAsState(0L)
    val castState by PlayerState.castManager.state.collectAsState()
    val lyricsDoc = remember(lyricsRaw) { LyricsUtils.parseMlxDocument(lyricsRaw) }
    val enrichedLyrics = if (isMatchingTrack) LyricsState.currentLyricsEntries else emptyList()
    val lyrics =
        remember(lyricsDoc, enrichedLyrics, isMatchingTrack) {
            if (!isMatchingTrack) {
                emptyList()
            } else {
                enrichedLyrics.ifEmpty {
                    lyricsDoc?.lines ?: LyricsUtils.parseLyrics(lyricsRaw)
                }
            }
        }
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    val lyricsProvidedByFmt = stringResource(Res.string.lyrics_provided_by)

    Box(modifier = Modifier.fillMaxSize()) {
        LyricsView(
            noLyricsText = stringResource(Res.string.no_lyrics_for_this_track),
            translationErrorText =
                if (isMatchingTrack && LyricsState.translationFailed) {
                    stringResource(Res.string.error_occurred)
                } else {
                    null
                },
            autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
            lyricsProvidedBy = { provider -> String.format(lyricsProvidedByFmt, provider) },
            lyrics = lyrics,
            songwriters =
                if (isMatchingTrack) {
                    lyricsDoc?.song?.songwriters?.takeIf { it.isNotEmpty() } ?: LyricsState.currentLyricsSongwriters
                } else {
                    emptyList()
                },
            agents = if (isMatchingTrack) lyricsDoc?.agents ?: LyricsState.currentLyricsAgents else emptyMap(),
            provider =
                if (isMatchingTrack) {
                    if (isLocalLyricsProvider(LyricsState.currentLyricsProvider)) {
                        stringResource(Res.string.local)
                    } else {
                        LyricsState.currentLyricsProvider
                    }
                } else {
                    null
                },
            currentPosition = playerPos,
            timingOffsetMs = if (isMatchingTrack) LyricsState.currentLyricsOffsetMs else 0,
            isPlaying = PlayerState.isPlaying,
            onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.seekToPosition(pos) },
            isLoading = LyricsState.isLyricsLoading || (currentSongId != null && currentSongId != LyricsState.currentLyricsSongId),
            onLyricsClosed = { SkiaCacheCleaner.schedulePurge() },
            textSizeMultiplier = textSizeMultiplier,
            songId = PlayerState.currentTrack?.id,
            isCasting = castState.isConnected,
            isSelectionMode = isSelectionMode,
            selectedIndices = selectedIndices.toSet(),
            onToggleSelection = { index ->
                if (selectedIndices.remove(index)) {
                    if (selectedIndices.isEmpty()) isSelectionMode = false
                } else {
                    selectedIndices.add(index)
                }
            },
            textColor = textColor,
        )

        if (showSelectionActions && isSelectionMode) {
            val colorScheme = MaterialTheme.colorScheme
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        isSelectionMode = false
                        selectedIndices.clear()
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurfaceVariant,
                        ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(MetrolistIcons.Default.Close, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(Res.string.cancel))
                }
                Button(
                    onClick = {
                        AppState.copyToClipboard(selectedIndices.sorted().mapNotNull { lyrics.getOrNull(it)?.text }.joinToString("\n"))
                        isSelectionMode = false
                        selectedIndices.clear()
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primaryContainer,
                            contentColor = colorScheme.onPrimaryContainer,
                        ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(MetrolistIcons.Default.ContentCopy, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(Res.string.copy))
                }
            }
        }
    }
}
