package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.metrolist.desktop.utils.saveLyricsImage
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close_fullscreen_player
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.lyrics_share_filename
import com.metrolist.shared.generated.resources.lyrics_share_replace
import com.metrolist.shared.generated.resources.lyrics_share_save_image
import com.metrolist.shared.generated.resources.no_lyrics_for_this_track
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LyricsSelectionState
import com.metrolist.shared.ui.components.lyrics.LyricsShareDialog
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
    val activeSideMode =
        when {
            UiState.showLyricsDrawer -> SupportingPaneMode.LYRICS
            UiState.showPersistentPlayerDrawer -> SupportingPaneMode.QUEUE
            else -> null
        }
    val hasSidePane = activeSideMode != null

    var displaySideMode by remember { mutableStateOf(SupportingPaneMode.LYRICS) }
    if (activeSideMode != null) {
        displaySideMode = activeSideMode
    }

    val sideFraction by animateFloatAsState(
        targetValue = if (hasSidePane) 1f else 0f,
        animationSpec = tween(320, easing = EaseOutCubic),
        label = "fullscreenSideFraction",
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

                    if (sideFraction > 0.001f) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(sideFraction)
                                    .fillMaxHeight()
                                    .clipToBounds()
                                    .graphicsLayer {
                                        alpha = (sideFraction * 1.5f).coerceIn(0f, 1f)
                                        translationX = (1f - sideFraction) * 60.dp.toPx()
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = displaySideMode,
                                transitionSpec = {
                                    val toLyrics = targetState == SupportingPaneMode.LYRICS
                                    val slideDistance = 32
                                    (
                                        fadeIn(animationSpec = tween(220, easing = EaseOutCubic)) +
                                            slideInHorizontally(
                                                animationSpec = tween(220, easing = EaseOutCubic),
                                            ) { if (toLyrics) slideDistance else -slideDistance }
                                    ).togetherWith(
                                        fadeOut(animationSpec = tween(160, easing = EaseInCubic)) +
                                            slideOutHorizontally(
                                                animationSpec = tween(160, easing = EaseInCubic),
                                            ) { if (toLyrics) -slideDistance else slideDistance },
                                    )
                                },
                                label = "fullscreenSideContentTransition",
                                modifier = Modifier.fillMaxSize(),
                            ) { mode ->
                                when (mode) {
                                    SupportingPaneMode.LYRICS -> {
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

                                    SupportingPaneMode.QUEUE -> {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .width(520.dp)
                                                    .fillMaxHeight()
                                                    .padding(top = 80.dp, bottom = 48.dp, end = 32.dp, start = 16.dp),
                                        ) {
                                            DesktopQueueContent(
                                                onDismiss = { UiState.showPersistentPlayerDrawer = false },
                                                colorScheme = MaterialTheme.colorScheme,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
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
                                animationSpec = tween(280, easing = EaseOutCubic),
                            ) + fadeIn(tween(200)),
                        exit =
                            shrinkVertically(
                                animationSpec = tween(240, easing = EaseInCubic),
                            ) + fadeOut(tween(150)),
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
    DesktopLyricsContent(textColor = lyricsTextColor, textSizeMultiplier = 1.2f)
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun DesktopLyricsContent(
    textColor: Color,
    textSizeMultiplier: Float = 1.0f,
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
    val selection = remember(currentSongId, lyrics) { LyricsSelectionState() }
    var selectedText by remember(currentSongId) { mutableStateOf<String?>(null) }
    val cancelSelection = remember(selection) { { selection.clear() } }
    DisposableEffect(selection.isActive) {
        if (selection.isActive) {
            LyricsState.cancelSelection?.takeIf { it !== cancelSelection }?.invoke()
            LyricsState.cancelSelection = cancelSelection
        }
        onDispose { if (LyricsState.cancelSelection === cancelSelection) LyricsState.cancelSelection = null }
    }
    val saveTitle = stringResource(Res.string.lyrics_share_save_image)
    val replaceMessage = stringResource(Res.string.lyrics_share_replace)
    val filename = stringResource(Res.string.lyrics_share_filename)
    val track = PlayerState.currentTrack
    selectedText?.let { text ->
        if (track != null) {
            LyricsShareDialog(
                text = text,
                songId = track.id,
                title = track.title,
                artist = track.artists.joinToString { it.name },
                artworkUrl = PlayerState.currentArtworkUrl,
                exportLabel = saveTitle,
                onExport = { saveLyricsImage(it, saveTitle, replaceMessage, filename) },
                onShareText = AppState::copyToClipboard,
                onDismiss = { selectedText = null },
            )
        }
    }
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
            selectionState = selection,
            onShareSelection = { selectedText = it },
            textColor = textColor,
        )
    }
}
