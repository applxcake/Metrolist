package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.expand
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.lyrics_written_by
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.sleep_timer_end_current_song
import com.metrolist.shared.generated.resources.sleep_timer_remaining
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.PlayerProgressSlider
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.formatSleepTimerRemaining
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.viewmodels.LyricsUiState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlayerBottomControls(
    sleepTimerState: SleepTimerState,
    onShowSleepTimerChange: (Boolean) -> Unit,
    isShuffleOn: Boolean,
    onToggleShuffle: () -> Unit,
    repeatMode: RepeatMode,
    onToggleRepeat: () -> Unit,
    navigationBarBottomPadding: Dp,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    isLyricsVisible: Boolean,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    touchTarget: Dp = 40.dp,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenQueue,
                ).padding(bottom = navigationBarBottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier =
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val sleepTimerDesc =
                if (sleepTimerState.isActive) {
                    if (sleepTimerState.stopAfterCurrentSong) {
                        stringResource(Res.string.sleep_timer_end_current_song)
                    } else {
                        stringResource(Res.string.sleep_timer_remaining, formatSleepTimerRemaining(sleepTimerState.remainingMs))
                    }
                } else {
                    stringResource(Res.string.sleep_timer)
                }

            PlayerConnectedButtonGroup(
                onQueueClick = onOpenQueue,
                onLyricsClick = { onIsLyricsVisibleChange(!isLyricsVisible) },
                isLyricsActive = isLyricsVisible,
                isQueueActive = false,
                modifier = Modifier,
                compact = false,
                onShuffleClick = onToggleShuffle,
                isShuffled = isShuffleOn,
                onRepeatClick = onToggleRepeat,
                repeatMode = repeatMode,
                onSleepTimerClick = { onShowSleepTimerChange(true) },
                isSleepTimerActive = sleepTimerState.isActive,
                sleepTimerDisplay =
                    sleepTimerState.remainingMs
                        ?.takeIf { sleepTimerState.isActive }
                        ?.let(::formatSleepTimerRemaining),
                sleepTimerContentDescription = sleepTimerDesc,
                touchTarget = touchTarget,
            )

            FilledTonalIconButton(
                onClick = onShowPlayerMenu,
                shape = CircleShape,
                modifier = Modifier.size(touchTarget),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(Res.string.more_options),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerActionRow(
    isLyricsVisible: Boolean,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isLyricsVisible) {
        val expandDescription = stringResource(Res.string.expand)
        val collapseDescription = stringResource(Res.string.collapse)
        val moreLyricsOptionsDescription = stringResource(Res.string.more_lyrics_options)
        val expandInteractionSource = remember { MutableInteractionSource() }
        val menuInteractionSource = remember { MutableInteractionSource() }

        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.height(40.dp),
        ) {
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = isLyricsExpanded,
                        onCheckedChange = { onToggleLyricsExpanded() },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = expandInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics {
                                    contentDescription = if (isLyricsExpanded) collapseDescription else expandDescription
                                },
                    ) {
                        Icon(
                            if (isLyricsExpanded) MetrolistIcons.Default.FullscreenExit else MetrolistIcons.Default.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isLyricsExpanded) MetrolistIcons.Default.FullscreenExit else MetrolistIcons.Default.Fullscreen,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(if (isLyricsExpanded) Res.string.collapse else Res.string.expand)) },
                        onClick = {
                            onToggleLyricsExpanded()
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { onShowLyricsMenu() },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = menuInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics { contentDescription = moreLyricsOptionsDescription },
                    ) {
                        Icon(
                            MetrolistIcons.Default.MoreHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(MetrolistIcons.Default.MoreHoriz, contentDescription = null) },
                        text = { Text(moreLyricsOptionsDescription) },
                        onClick = {
                            onShowLyricsMenu()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    } else {
        PlayerLikeShareButtons(
            isLiked = isLiked,
            onLikeClick = onLikeClick,
            onShareClick = onShareClick,
            groupHeight = 40.dp,
            buttonWidth = 48.dp,
            iconSize = 20.dp,
            modifier = modifier,
        )
    }
}

private val LandscapePlayerHorizontalPadding = 28.dp
private val LandscapePlayerVerticalPadding = 20.dp
private val LandscapePlayerPaneGap = 56.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabletPlayerContent(
    song: SongItem,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    state: PlaybackUiState,
    lyricsUiState: LyricsUiState,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    showLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onShowSleepTimer: () -> Unit,
    sleepTimerState: SleepTimerState,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onDismiss: () -> Unit,
    playbackController: PlaybackController,
    displayedPosition: Float,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    contentColor: Color,
    secondaryContentColor: Color,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val sectionGap = if (compactHeight) 12.dp else 28.dp
        val artworkSize = (minOf(maxWidth, maxHeight) * 0.45f).coerceIn(280.dp, 520.dp)
        val lyricsFraction by animateFloatAsState(
            targetValue = if (showLyrics) 1f else 0f,
            animationSpec =
                tween(
                    durationMillis = 300,
                    easing = FastOutSlowInEasing,
                ),
            label = "tabletLyricsDrawer",
        )

        val drawerWidth = (maxWidth - horizontalPadding * 2f) / 2f
        val drawerWidthPx = with(LocalDensity.current) { drawerWidth.toPx() }
        val contentHorizontalPadding = 32.dp
        val sliderMaxWidth = drawerWidth - contentHorizontalPadding * 2f

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -lyricsFraction * drawerWidthPx * 0.5f
                        },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .then(
                                if (compactHeight) {
                                    Modifier.verticalScroll(rememberScrollState())
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.widthIn(max = 760.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (song.thumbnail != null) {
                                AsyncImage(
                                    url = song.thumbnail,
                                    contentDescription = stringResource(Res.string.album_art),
                                    modifier =
                                        Modifier
                                            .size(artworkSize)
                                            .clip(RoundedCornerShape(4.dp))
                                            .artworkSwipe(
                                                enabled = Settings.shared.swipeThumbnail,
                                                sensitivity = Settings.shared.swipeSensitivity,
                                                onPrevious = playbackController::skipToPrevious,
                                                onNext = playbackController::skipToNext,
                                            ),
                                    contentScale = ContentScale.Crop,
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = song.title.ifBlank { stringResource(Res.string.unknown) },
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(
                                            iterations = 1,
                                            initialDelayMillis = 3000,
                                            velocity = 30.dp,
                                        ).clickable(enabled = song.album?.id != null) {
                                            song.album?.id?.let { albumId ->
                                                onDismiss()
                                                onAlbumClick?.invoke(albumId)
                                            }
                                        },
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val primaryArtistId = song.artists.firstOrNull { !it.id.isNullOrEmpty() }?.id
                            Text(
                                text =
                                    if (song.artists.isNotEmpty()) {
                                        song.artists.joinToString(", ") { it.name }
                                    } else {
                                        stringResource(Res.string.unknown_artist)
                                    },
                                style = MaterialTheme.typography.titleMedium,
                                color = secondaryContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                        .clickable(enabled = primaryArtistId != null) {
                                            primaryArtistId?.let { artistId ->
                                                onDismiss()
                                                onArtistClick?.invoke(artistId)
                                            }
                                        }.padding(vertical = 4.dp),
                            )

                            Spacer(modifier = Modifier.height(sectionGap))

                            Box(
                                modifier =
                                    Modifier
                                        .widthIn(max = sliderMaxWidth)
                                        .fillMaxWidth()
                                        .padding(horizontal = contentHorizontalPadding),
                            ) {
                                PlayerProgressSlider(
                                    positionMs = displayedPosition,
                                    durationMs = state.durationMs,
                                    isPlaying = state.isPlaying,
                                    enabled = state.durationMs > 0L && !state.isLoading,
                                    onValueChange = onSeekChange,
                                    onValueChangeFinished = onSeekFinished,
                                    textColor = contentColor,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Spacer(modifier = Modifier.height(sectionGap))

                            Column(
                                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (Settings.shared.playerType == PlayerType.VINTAGE) {
                                    VintagePlayerControls(
                                        text =
                                            VintagePlayerControlsText(
                                                previous = stringResource(Res.string.previous),
                                                play = stringResource(Res.string.play),
                                                pause = stringResource(Res.string.pause),
                                                next = stringResource(Res.string.next),
                                            ),
                                        isPlaying = state.isPlaying,
                                        isLoading = state.isLoading,
                                        onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                        onTogglePlay = playbackController::togglePlayPause,
                                        onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    PlayerPrimaryControls(
                                        isPlaying = state.isPlaying,
                                        isLoading = state.isLoading,
                                        playText = stringResource(Res.string.play),
                                        pauseText = stringResource(Res.string.pause),
                                        previousText = stringResource(Res.string.previous),
                                        nextText = stringResource(Res.string.next),
                                        onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                        onTogglePlay = playbackController::togglePlayPause,
                                        onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                        buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                        showLabels = true,
                                        sideButtonContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        sideButtonContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        centerButtonContainerColor = MaterialTheme.colorScheme.primary,
                                        centerButtonContentColor = MaterialTheme.colorScheme.onPrimary,
                                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))

                                PlayerBottomControls(
                                    sleepTimerState = sleepTimerState,
                                    onShowSleepTimerChange = { onShowSleepTimer() },
                                    isShuffleOn = state.isShuffled,
                                    onToggleShuffle = playbackController::toggleShuffle,
                                    repeatMode = state.repeatMode,
                                    onToggleRepeat = playbackController::toggleRepeat,
                                    navigationBarBottomPadding = 0.dp,
                                    onOpenQueue = onOpenQueue,
                                    onShowPlayerMenu = onShowPlayerMenu,
                                    isLyricsVisible = showLyrics,
                                    onIsLyricsVisibleChange = { onToggleLyrics() },
                                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                    touchTarget = 48.dp,
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(drawerWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = (1f - lyricsFraction) * drawerWidthPx
                            alpha = lyricsFraction
                        },
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(top = 72.dp, bottom = 24.dp, end = 32.dp, start = 8.dp),
                ) {
                    val providerText =
                        if (lyricsUiState.provider == "Local" || lyricsUiState.provider == "METROLIST_LOCAL") {
                            stringResource(Res.string.local)
                        } else {
                            lyricsUiState.provider
                        }
                    val providedByTemplate = stringResource(Res.string.lyrics_provided_by, "%s")
                    val writtenByTemplate = stringResource(Res.string.lyrics_written_by, "%s")

                    LyricsView(
                        noLyricsText = stringResource(Res.string.lyrics_not_found),
                        translationErrorText =
                            if (lyricsUiState.songId == song.id && lyricsUiState.translationFailed) {
                                stringResource(Res.string.error_occurred)
                            } else {
                                null
                            },
                        autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
                        lyricsProvidedBy = { providerName ->
                            providedByTemplate.replace("%s", providerName)
                        },
                        lyricsWrittenBy = { writers ->
                            writtenByTemplate.replace("%s", writers.joinToString())
                        },
                        lyrics = lyricsUiState.lyrics,
                        songwriters = lyricsUiState.songwriters,
                        agents = lyricsUiState.agents,
                        provider = providerText,
                        currentPosition = displayedPosition.toLong(),
                        timingOffsetMs = lyricsUiState.timingOffsetMs,
                        isPlaying = state.isPlaying,
                        onSeek = { playbackController.seekTo(it) },
                        isLoading = lyricsUiState.isLoading,
                        textColor = contentColor,
                        songId = song.id,
                        isCasting = state.castState.isConnected,
                        modifier = Modifier.weight(1f),
                    )
                    AnimatedVisibility(visible = showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = lyricsUiState.timingOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LandscapePlayerContent(
    song: SongItem,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    state: PlaybackUiState,
    lyricsUiState: LyricsUiState,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    showLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onShowSleepTimer: () -> Unit,
    sleepTimerState: SleepTimerState,
    sleepTimerContentDescription: String,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onDismiss: () -> Unit,
    playbackController: PlaybackController,
    displayedPosition: Float,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    contentColor: Color,
    secondaryContentColor: Color,
    onCastClick: (() -> Unit)?,
    isCasting: Boolean,
    onOpenCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controlsVisible = !isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen
    val haptic = LocalHapticFeedback.current
    val isCastingEffective = isCasting || state.castState.isConnected

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val paneGap = if (compactHeight) 24.dp else LandscapePlayerPaneGap
        val sectionGap = if (compactHeight) 12.dp else 28.dp

        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalArrangement = Arrangement.spacedBy(paneGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                val artworkSize = minOf(maxWidth, maxHeight)
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = showLyrics,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "landscapeLyricsToggle",
                        modifier = Modifier.weight(1f),
                    ) { isLyricsShowing ->
                        if (isLyricsShowing) {
                            val providerText =
                                if (lyricsUiState.provider == "Local" || lyricsUiState.provider == "METROLIST_LOCAL") {
                                    stringResource(Res.string.local)
                                } else {
                                    lyricsUiState.provider
                                }
                            val providedByTemplate = stringResource(Res.string.lyrics_provided_by, "%s")
                            val writtenByTemplate = stringResource(Res.string.lyrics_written_by, "%s")

                            LyricsView(
                                noLyricsText = stringResource(Res.string.lyrics_not_found),
                                translationErrorText =
                                    if (lyricsUiState.songId == song.id && lyricsUiState.translationFailed) {
                                        stringResource(Res.string.error_occurred)
                                    } else {
                                        null
                                    },
                                autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
                                lyricsProvidedBy = { providerName ->
                                    providedByTemplate.replace("%s", providerName)
                                },
                                lyricsWrittenBy = { writers ->
                                    writtenByTemplate.replace("%s", writers.joinToString())
                                },
                                lyrics = lyricsUiState.lyrics,
                                songwriters = lyricsUiState.songwriters,
                                agents = lyricsUiState.agents,
                                provider = providerText,
                                currentPosition = displayedPosition.toLong(),
                                timingOffsetMs = lyricsUiState.timingOffsetMs,
                                isPlaying = state.isPlaying,
                                onSeek = { playbackController.seekTo(it) },
                                isLoading = lyricsUiState.isLoading,
                                textColor = contentColor,
                                songId = song.id,
                                isCasting = isCastingEffective,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (song.thumbnail != null) {
                            AsyncImage(
                                url = song.thumbnail,
                                contentDescription = stringResource(Res.string.album_art),
                                modifier =
                                    Modifier
                                        .size(artworkSize)
                                        .clip(RoundedCornerShape(4.dp))
                                        .artworkSwipe(
                                            enabled = Settings.shared.swipeThumbnail,
                                            sensitivity = Settings.shared.swipeSensitivity,
                                            onPrevious = playbackController::skipToPrevious,
                                            onNext = playbackController::skipToNext,
                                        ),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }
                    AnimatedVisibility(visible = showLyrics && showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = lyricsUiState.timingOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = contentColor,
                        )
                    }
                }
            }

            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (compactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = song.title.ifBlank { stringResource(Res.string.unknown) },
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "titleAnimation",
                        ) { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                        .clickable(enabled = song.album?.id != null) {
                                            song.album?.id?.let { albumId ->
                                                onDismiss()
                                                onAlbumClick?.invoke(albumId)
                                            }
                                        },
                            )
                        }
                        val primaryArtistId = song.artists.firstOrNull { !it.id.isNullOrEmpty() }?.id
                        Text(
                            text =
                                if (song.artists.isNotEmpty()) {
                                    song.artists.joinToString(", ") { it.name }
                                } else {
                                    stringResource(Res.string.unknown_artist)
                                },
                            style = MaterialTheme.typography.titleMedium,
                            color = secondaryContentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                    .clickable(enabled = primaryArtistId != null) {
                                        primaryArtistId?.let { artistId ->
                                            onDismiss()
                                            onArtistClick?.invoke(artistId)
                                        }
                                    },
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))
                    if (showLyrics) {
                        FilledIconButton(
                            onClick = showLyricsMenu,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.MoreHoriz,
                                contentDescription = stringResource(Res.string.more_lyrics_options),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        PlayerLikeShareButtons(
                            isLiked = isLiked,
                            onLikeClick = onToggleLike,
                            onShareClick = onShareSong,
                            groupHeight = 40.dp,
                            buttonWidth = 48.dp,
                            iconSize = 20.dp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(sectionGap))

                PlayerProgressSlider(
                    positionMs = displayedPosition,
                    durationMs = state.durationMs,
                    isPlaying = state.isPlaying,
                    enabled = state.durationMs > 0L && !state.isLoading,
                    onValueChange = onSeekChange,
                    onValueChangeFinished = onSeekFinished,
                    textColor = contentColor,
                    modifier = Modifier.fillMaxWidth(),
                )

                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(sectionGap))

                        if (Settings.shared.playerType == PlayerType.VINTAGE) {
                            VintagePlayerControls(
                                text =
                                    VintagePlayerControlsText(
                                        previous = stringResource(Res.string.previous),
                                        play = stringResource(Res.string.play),
                                        pause = stringResource(Res.string.pause),
                                        next = stringResource(Res.string.next),
                                    ),
                                isPlaying = state.isPlaying,
                                isLoading = state.isLoading,
                                onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                onTogglePlay = playbackController::togglePlayPause,
                                onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            PlayerPrimaryControls(
                                isPlaying = state.isPlaying,
                                isLoading = state.isLoading,
                                playText = stringResource(Res.string.play),
                                pauseText = stringResource(Res.string.pause),
                                previousText = stringResource(Res.string.previous),
                                nextText = stringResource(Res.string.next),
                                onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                onTogglePlay = playbackController::togglePlayPause,
                                onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                showLabels = true,
                                sideButtonContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                sideButtonContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                centerButtonContainerColor = MaterialTheme.colorScheme.primary,
                                centerButtonContentColor = MaterialTheme.colorScheme.onPrimary,
                                useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth().height(if (compactHeight) 44.dp else 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerConnectedButtonGroup(
                                onQueueClick = onOpenQueue,
                                onLyricsClick = onToggleLyrics,
                                isLyricsActive = showLyrics,
                                isQueueActive = false,
                                compact = compactHeight,
                                onShuffleClick = playbackController::toggleShuffle,
                                isShuffled = state.isShuffled,
                                onRepeatClick = playbackController::toggleRepeat,
                                repeatMode = state.repeatMode,
                                onSleepTimerClick = onShowSleepTimer,
                                isSleepTimerActive = sleepTimerState.isActive,
                                sleepTimerDisplay =
                                    sleepTimerState.remainingMs
                                        ?.takeIf { sleepTimerState.isActive }
                                        ?.let(::formatSleepTimerRemaining),
                                sleepTimerContentDescription = sleepTimerContentDescription,
                                touchTarget = if (compactHeight) 36.dp else 40.dp,
                                modifier = Modifier,
                            )

                            if (playbackController.supportsVideoPlayback) {
                                val songText = stringResource(Res.string.song)
                                val videoText = stringResource(Res.string.video)
                                val isVideoActive = state.isVideoModeActive
                                val showVideoButton =
                                    shouldShowVideoButton(
                                        songId = song.id,
                                        musicVideoType = song.musicVideoType,
                                    )
                                ButtonGroup(
                                    overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                    modifier = Modifier.height(if (compactHeight) 36.dp else 40.dp),
                                ) {
                                    val songSelected = !isVideoActive
                                    customItem(
                                        buttonGroupContent = {
                                            ToggleButton(
                                                checked = songSelected,
                                                onCheckedChange = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    playbackController.setVideoMode(false)
                                                },
                                                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                                contentPadding = PaddingValues(0.dp),
                                                colors =
                                                    ToggleButtonDefaults.toggleButtonColors(
                                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                        contentColor = secondaryContentColor,
                                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ),
                                                modifier = Modifier.size(width = 46.dp, height = if (compactHeight) 36.dp else 40.dp),
                                            ) {
                                                Icon(
                                                    imageVector =
                                                        if (songSelected) {
                                                            MetrolistIcons.Filled.Headphones
                                                        } else {
                                                            MetrolistIcons.Outlined.Headphones
                                                        },
                                                    contentDescription = songText,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        },
                                        menuContent = {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector =
                                                            if (songSelected) {
                                                                MetrolistIcons.Filled.Headphones
                                                            } else {
                                                                MetrolistIcons.Outlined.Headphones
                                                            },
                                                        contentDescription = null,
                                                    )
                                                },
                                                text = { Text(songText) },
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    playbackController.setVideoMode(false)
                                                },
                                            )
                                        },
                                    )

                                    customItem(
                                        buttonGroupContent = {
                                            ToggleButton(
                                                checked = isVideoActive,
                                                enabled = showVideoButton,
                                                onCheckedChange = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    playbackController.setVideoMode(true)
                                                },
                                                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                                contentPadding = PaddingValues(0.dp),
                                                colors =
                                                    ToggleButtonDefaults.toggleButtonColors(
                                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                        contentColor = secondaryContentColor,
                                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                        disabledContainerColor =
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                                        disabledContentColor = secondaryContentColor.copy(alpha = 0.25f),
                                                    ),
                                                modifier = Modifier.size(width = 46.dp, height = if (compactHeight) 36.dp else 40.dp),
                                            ) {
                                                Icon(
                                                    imageVector =
                                                        if (isVideoActive) {
                                                            MetrolistIcons.Filled.SmartDisplay
                                                        } else {
                                                            MetrolistIcons.Outlined.SmartDisplay
                                                        },
                                                    contentDescription = videoText,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        },
                                        menuContent = {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector =
                                                            if (isVideoActive) {
                                                                MetrolistIcons.Filled.SmartDisplay
                                                            } else {
                                                                MetrolistIcons.Outlined.SmartDisplay
                                                            },
                                                        contentDescription = null,
                                                    )
                                                },
                                                text = { Text(videoText) },
                                                enabled = showVideoButton,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    playbackController.setVideoMode(true)
                                                },
                                            )
                                        },
                                    )
                                }
                            }

                            // Right: Cast and Meatballs
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (playbackController.supportsCasting || onCastClick != null) {
                                    FilledIconButton(
                                        onClick = {
                                            if (onCastClick != null) {
                                                onCastClick()
                                            } else {
                                                onOpenCast()
                                            }
                                        },
                                        shape = CircleShape,
                                        colors =
                                            IconButtonDefaults.filledIconButtonColors(
                                                containerColor =
                                                    if (isCastingEffective) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                                    },
                                                contentColor =
                                                    if (isCastingEffective) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        secondaryContentColor
                                                    },
                                            ),
                                        modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp),
                                    ) {
                                        Icon(
                                            imageVector =
                                                if (isCastingEffective) {
                                                    MetrolistIcons.Filled.Cast
                                                } else {
                                                    MetrolistIcons.Outlined.Cast
                                                },
                                            contentDescription = stringResource(Res.string.cast),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }

                                FilledIconButton(
                                    onClick = onShowPlayerMenu,
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            contentColor = contentColor,
                                        ),
                                    modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Default.MoreVert,
                                        contentDescription = stringResource(Res.string.more_options),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
