/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.expand
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.lyrics_translation_unavailable
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.small_album_art
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.VintageAudioVideoModeSwitcher
import com.metrolist.shared.ui.components.VintageClassicActionButtons
import com.metrolist.shared.ui.components.VintageClassicBottomBar
import com.metrolist.shared.ui.components.VintageClassicControls
import com.metrolist.shared.ui.components.VintageClassicControlsText
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.formatSleepTimerRemaining
import com.metrolist.shared.ui.components.lyrics.ActiveLyricsLineContent
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.rememberCaptionLyricsPositionState
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.components.vintageOnButtonColor
import com.metrolist.shared.ui.haptics.HapticType
import com.metrolist.shared.ui.haptics.rememberHapticManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.artistNavigationMenuAction
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource
import kotlin.math.max

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun TabletPlayerContent(
    viewModel: PlayerViewModel,
    artworkOverlay: @Composable (Modifier) -> Unit,
    onToggleFullscreen: (() -> Unit)?,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    currentSong: PlayerViewModel.SongUiModel?,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    sleepTimerState: SleepTimerState,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onShowLyricsMenu: () -> Unit,
    onShowSleepTimerChange: (Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    onShareSong: () -> Unit,
    onAltShareSong: (() -> Unit)? = null,
    onToggleLike: () -> Unit,
    isListenTogetherGuest: Boolean,
    artworkSwipeEnabled: Boolean,
    artworkSwipeSensitivity: Float,
    onArtworkSeek: (Long) -> Unit,
    seekFeedback: SeekFeedback?,
    seekFeedbackVisible: Boolean,
    playerType: PlayerType = Settings.shared.playerType,
    playPauseFocusRequester: FocusRequester? = null,
    showVideoSurface: Boolean = false,
    onOpenCast: () -> Unit,
    onClose: () -> Unit,
    castState: CastState,
    showVideoButton: Boolean,
    isVideoModeActive: Boolean,
    isVideoModeResolving: Boolean,
) {
    val artistAction = artistNavigationMenuAction(currentSong?.artists.orEmpty(), onNavigateToArtist, onDismiss = {})
    val isTv = LocalIsTv.current
    val hapticManager = rememberHapticManager()
    val platform = LocalPlayerPlatform.current
    val playerConnection = LocalPlayerSession.current
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive()
    val artworkSeekStepMs = Settings.shared.seekDurationSeconds * 1000L

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .landscapePlayerInsets(),
    ) {
        val compactHeight = maxHeight < 720.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val sectionGap = if (compactHeight) 12.dp else 28.dp
        val artworkSize = minOf(LandscapePlayerArtworkSize, (maxHeight - 460.dp).coerceAtLeast(160.dp))
        val topButtonSize = 48.dp
        val lyricsFraction by animateFloatAsState(
            targetValue = if (uiState.isLyricsVisible) 1f else 0f,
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
        val contentMaxWidth = if (uiState.isLyricsVisible) drawerWidth else 760.dp

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                    .focusGroup(),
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
                            .verticalScrollWithDrag(rememberScrollState()),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.widthIn(max = contentMaxWidth).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                modifier =
                                    Modifier
                                        .padding(bottom = sectionGap)
                                        .zIndex(1f)
                                        .focusProperties { if (isTv && playPauseFocusRequester != null) down = playPauseFocusRequester },
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LandscapePlayerCollapseButton(
                                    textColor = textBackgroundColor,
                                    buttonSize = topButtonSize,
                                    onClick = {
                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                        onClose()
                                    },
                                )
                                if (showVideoButton) {
                                    if (playerType == PlayerType.CLASSIC) {
                                        VintageAudioVideoModeSwitcher(
                                            songDescription = stringResource(Res.string.song),
                                            videoDescription = stringResource(Res.string.video),
                                            isVideoActive = isVideoModeActive,
                                            isResolving = isVideoModeResolving,
                                            contentColor = textBackgroundColor,
                                            onSongClick = {
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                playerConnection?.setVideoMode(false)
                                            },
                                            onVideoClick = {
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                playerConnection?.setVideoMode(true)
                                            },
                                        )
                                    } else {
                                        LandscapePlayerModeSwitcher(
                                            isVideoActive = isVideoModeActive,
                                            isResolving = isVideoModeResolving,
                                            textColor = textBackgroundColor,
                                            buttonHeight = topButtonSize,
                                            onSongClick = {
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                playerConnection?.setVideoMode(false)
                                            },
                                            onVideoClick = {
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                playerConnection?.setVideoMode(true)
                                            },
                                        )
                                    }
                                }
                                if (!isListenTogetherGuest && platform.supportsCasting && Settings.shared.isPlayerCastButtonVisible) {
                                    LandscapePlayerCastButton(
                                        isCasting = castState.isConnected,
                                        textColor = textBackgroundColor,
                                        buttonSize = topButtonSize,
                                        onClick = {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onOpenCast()
                                        },
                                    )
                                }
                            }

                            if (currentSong?.displayThumbnail != null || showVideoSurface) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier =
                                        Modifier
                                            .requiredSize(artworkSize)
                                            .artworkSwipe(
                                                enabled = artworkSwipeEnabled,
                                                sensitivity = artworkSwipeSensitivity,
                                                onPrevious = viewModel::previous,
                                                onNext = viewModel::next,
                                            ).artworkSeekGestures(
                                                seekEnabled = !isListenTogetherGuest,
                                                stepMs = artworkSeekStepMs,
                                                onTap = null,
                                                tapLabel = null,
                                                progressive = Settings.shared.seekExtraSeconds,
                                                onSeek = onArtworkSeek,
                                            ),
                                ) {
                                    if (showVideoSurface) {
                                        platform.MusicVideoSurface(
                                            modifier = Modifier.requiredSize(artworkSize),
                                            cornerRadius = LandscapePlayerArtworkCornerRadius,
                                            showControls = true,
                                            useSurfaceView = false,
                                            onFullscreenClick = onToggleFullscreen,
                                            onPiPClick = { platform.enterPictureInPicture(isPlaying = isPlaying, hasVideo = true) },
                                        )
                                    } else {
                                        CrossfadeArtwork(
                                            animate = LocalPlayerContentActive.current,
                                            currentUrl = requireNotNull(currentSong?.displayThumbnail),
                                            nextUrl = crossfadeNextArtworkUrl,
                                            progress = artworkCrossfadeProgress,
                                            contentDescription = stringResource(Res.string.album_art),
                                            modifier =
                                                Modifier
                                                    .requiredSize(artworkSize)
                                                    .clip(RoundedCornerShape(LandscapePlayerArtworkCornerRadius)),
                                            contentScale = ContentScale.Crop,
                                        )
                                        artworkOverlay(
                                            Modifier.requiredSize(artworkSize).clip(RoundedCornerShape(LandscapePlayerArtworkCornerRadius)),
                                        )
                                    }
                                    SeekFeedbackOverlay(
                                        feedback = seekFeedback,
                                        visible = seekFeedbackVisible,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = currentSong?.title ?: stringResource(Res.string.unknown),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = textBackgroundColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = currentSong?.albumId != null) {
                                            currentSong?.albumId?.let(onNavigateToAlbum)
                                        }.then(
                                            currentSong?.let { song ->
                                                rememberTrackMarquee(
                                                    trackId = song.id,
                                                    enabled = LocalPlayerContentActive.current,
                                                    initialDelayMillis = 3000L,
                                                )
                                            } ?: Modifier,
                                        ),
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text =
                                    currentSong?.artists?.joinToString(
                                        ", ",
                                    ) { it.displayName } ?: stringResource(Res.string.unknown_artist),
                                style = MaterialTheme.typography.titleMedium,
                                color = textBackgroundColor.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .focusedPlayerBorder(RoundedCornerShape(10.dp))
                                        .clickable(enabled = artistAction != null) {
                                            artistAction?.onClick?.invoke()
                                        }.basicMarquee(
                                            iterations = if (LocalPlayerContentActive.current) 1 else 0,
                                            initialDelayMillis = 3000,
                                            velocity = 30.dp,
                                        ).padding(vertical = 4.dp),
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            PlayerLikeShareButtons(
                                isLiked = isLiked,
                                onLikeClick = onToggleLike,
                                onShareClick = onShareSong,
                                onAltShareClick = onAltShareSong,
                                groupHeight = 48.dp,
                                buttonWidth = 56.dp,
                                iconSize = 24.dp,
                            )
                            Spacer(modifier = Modifier.height(sectionGap))

                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = contentHorizontalPadding),
                            ) {
                                PlayerProgressSlider(
                                    viewModel = viewModel,
                                    duration = duration,
                                    isPlaying = isPlaying,
                                    textBackgroundColor = textBackgroundColor,
                                    canSeek = !isListenTogetherGuest,
                                    isCasting = castState.isConnected,
                                    songId = currentSong?.id,
                                    progressColor = textBackgroundColor.takeIf { playerType == PlayerType.CLASSIC },
                                    timerTextStyle = MaterialTheme.typography.labelLarge,
                                    isLive = uiState.isLive,
                                )
                            }

                            Spacer(modifier = Modifier.height(sectionGap))

                            Column(
                                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (!isListenTogetherGuest) {
                                    if (playerType == PlayerType.VINTAGE || playerType == PlayerType.CLASSIC) {
                                        VintagePlayerControls(
                                            playPauseFocusRequester = playPauseFocusRequester,
                                            text = vintagePlayerControlsText(),
                                            isShuffled = isShuffleOn,
                                            onShuffleClick =
                                                {
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    onToggleShuffle()
                                                }.takeIf { playerType == PlayerType.VINTAGE },
                                            repeatMode =
                                                when (repeatMode) {
                                                    1 -> RepeatMode.ONE
                                                    2 -> RepeatMode.ALL
                                                    else -> RepeatMode.OFF
                                                },
                                            onRepeatClick =
                                                {
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    onToggleRepeat()
                                                }.takeIf { playerType == PlayerType.VINTAGE },
                                            buttonSize = if (playerType == PlayerType.VINTAGE) 72.dp else 80.dp,
                                            iconSize = if (playerType == PlayerType.VINTAGE) 54.dp else 64.dp,
                                            isPlaying = isPlaying,
                                            isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                                            showLoadingIndicator = !(showVideoButton && isVideoModeResolving),
                                            onSkipPrevious = {
                                                Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                viewModel.previous()
                                            },
                                            onTogglePlay = {
                                                Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                                hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                viewModel.togglePlayPause()
                                            },
                                            onSkipNext = {
                                                Logger.d("Haptics", "Trigger PlayerScreen next click")
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                viewModel.next()
                                            },
                                            sideButtonColor = textBackgroundColor,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        PlayerPrimaryControls(
                                            isPlaying = isPlaying,
                                            isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                                            showLoadingIndicator = !(showVideoButton && isVideoModeResolving),
                                            playText = stringResource(Res.string.play),
                                            pauseText = stringResource(Res.string.pause),
                                            onSkipPrevious = {
                                                Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                viewModel.previous()
                                            },
                                            onTogglePlay = {
                                                Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                                hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                viewModel.togglePlayPause()
                                            },
                                            onSkipNext = {
                                                Logger.d("Haptics", "Trigger PlayerScreen next click")
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                viewModel.next()
                                            },
                                            showLabels = true,
                                            sideButtonContainerColor = sideButtonContainerColor,
                                            sideButtonContentColor = sideButtonContentColor,
                                            useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                            modifier = Modifier.fillMaxWidth(),
                                            buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                            playPauseFocusRequester = playPauseFocusRequester,
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))
                                }

                                PlayerVolumeControl()

                                PlayerBottomControls(
                                    showQueueHandle = false,
                                    showShuffleRepeat = playerType != PlayerType.VINTAGE || isListenTogetherGuest,
                                    sleepTimerState = sleepTimerState,
                                    onShowSleepTimerChange = onShowSleepTimerChange,
                                    isShuffleOn = isShuffleOn,
                                    onToggleShuffle = onToggleShuffle,
                                    repeatMode = repeatMode,
                                    onToggleRepeat = onToggleRepeat,
                                    navigationBarBottomPadding = 0.dp,
                                    onOpenQueue = onOpenQueue,
                                    onShowPlayerMenu = onShowPlayerMenu,
                                    isLyricsVisible = uiState.isLyricsVisible,
                                    onIsLyricsVisibleChange = onIsLyricsVisibleChange,
                                    isVideoAvailable = uiState.isVideoAvailable,
                                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                    isListenTogetherGuest = isListenTogetherGuest,
                                    controlHeight = if (compactHeight) 48.dp else 56.dp,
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
                    if (uiState.isLyricsVisible) {
                        LyricsViewWithPosition(
                            viewModel = viewModel,
                            lyrics = uiState.lyrics,
                            songwriters = uiState.lyricsSongwriters,
                            agents = uiState.lyricsAgents,
                            provider = uiState.lyricsProvider,
                            timingOffsetMs = uiState.lyricsOffsetMs,
                            onSeek = viewModel::seekToPosition,
                            isLoading = uiState.isLyricsLoading,
                            textColor = textBackgroundColor,
                            isCasting = castState.isConnected,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AnimatedVisibility(visible = showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = uiState.lyricsOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = textBackgroundColor,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Keeps landscape player content clear of the status bar, display cutout and the system
 * navigation bar, which sits on the side in three-button navigation.
 */
@Composable
private fun Modifier.landscapePlayerInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing)
        .windowInsetsPadding(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LandscapePlayerModeSwitcher(
    isVideoActive: Boolean,
    isResolving: Boolean,
    textColor: Color,
    buttonHeight: Dp,
    onSongClick: () -> Unit,
    onVideoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val songText =
        stringResource(Res.string.song)
    val videoText =
        stringResource(Res.string.video)
    val colors =
        ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = textColor.copy(alpha = 0.7f),
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            disabledContentColor = textColor.copy(alpha = 0.25f),
        )

    Row(
        modifier = modifier.height(buttonHeight),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val songSelected = !isVideoActive
        ToggleButton(
            checked = songSelected,
            enabled = !isResolving,
            onCheckedChange = { onSongClick() },
            shapes = staticConnectedLeadingButtonShapes(),
            contentPadding = PaddingValues(0.dp),
            colors = colors,
            modifier =
                Modifier.size(width = 46.dp, height = buttonHeight).tvFocusHighlight(
                    staticConnectedLeadingButtonShapes().shape,
                    color = if (songSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                ),
        ) {
            if (isResolving && isVideoActive && LocalPlayerContentActive.current) {
                LoadingIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = if (songSelected) MetrolistIcons.Filled.Headphones else MetrolistIcons.Outlined.Headphones,
                    contentDescription = songText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        ToggleButton(
            checked = isVideoActive,
            enabled = !isResolving,
            onCheckedChange = { onVideoClick() },
            shapes = staticConnectedTrailingButtonShapes(),
            contentPadding = PaddingValues(0.dp),
            colors = colors,
            modifier =
                Modifier.size(width = 46.dp, height = buttonHeight).tvFocusHighlight(
                    staticConnectedTrailingButtonShapes().shape,
                    color = if (isVideoActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                ),
        ) {
            if (isResolving && !isVideoActive && LocalPlayerContentActive.current) {
                LoadingIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector =
                        if (isVideoActive) MetrolistIcons.Filled.SmartDisplay else MetrolistIcons.Outlined.SmartDisplay,
                    contentDescription = videoText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun LandscapePlayerCollapseButton(
    textColor: Color,
    buttonSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                contentColor = textColor.copy(alpha = 0.7f),
            ),
        modifier = modifier.size(buttonSize).tvFocusHighlight(CircleShape),
    ) {
        Icon(
            imageVector = MetrolistIcons.Default.Close,
            contentDescription = stringResource(Res.string.close),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun LandscapePlayerCastButton(
    isCasting: Boolean,
    textColor: Color,
    buttonSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor =
                    if (isCasting) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                contentColor =
                    if (isCasting) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        textColor.copy(alpha = 0.7f)
                    },
            ),
        modifier =
            modifier.size(buttonSize).tvFocusHighlight(
                CircleShape,
                color = if (isCasting) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
            ),
    ) {
        Icon(
            imageVector = if (isCasting) MetrolistIcons.Filled.Cast else MetrolistIcons.Outlined.Cast,
            contentDescription = stringResource(Res.string.cast),
            modifier = Modifier.size(20.dp),
        )
    }
}

private val LandscapeRightPaneStartGap = 24.dp
private val LandscapeRightPaneEndGap = 32.dp
private val LandscapeTitleToSliderGap = 6.dp
private val LandscapeSliderToControlsGap = 6.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LandscapePlayerContent(
    viewModel: PlayerViewModel,
    artworkOverlay: @Composable (Modifier) -> Unit,
    onToggleFullscreen: (() -> Unit)?,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    currentSong: PlayerViewModel.SongUiModel?,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    sleepTimerState: SleepTimerState,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onShowLyricsMenu: () -> Unit,
    onShowSleepTimerChange: (Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    onShareSong: () -> Unit,
    onAltShareSong: (() -> Unit)? = null,
    onToggleLike: () -> Unit,
    isListenTogetherGuest: Boolean,
    artworkSwipeEnabled: Boolean,
    artworkSwipeSensitivity: Float,
    onArtworkSeek: (Long) -> Unit,
    seekFeedback: SeekFeedback?,
    seekFeedbackVisible: Boolean,
    playerType: PlayerType = Settings.shared.playerType,
    playPauseFocusRequester: FocusRequester? = null,
    showVideoSurface: Boolean = false,
    onOpenCast: () -> Unit = {},
    onClose: () -> Unit = {},
    castState: CastState = CastState(),
    showVideoButton: Boolean = false,
    isVideoModeActive: Boolean = false,
    isVideoModeResolving: Boolean = false,
) {
    val artistAction = artistNavigationMenuAction(currentSong?.artists.orEmpty(), onNavigateToArtist, onDismiss = {})
    val isTv = LocalIsTv.current
    val hapticManager = rememberHapticManager()
    val platform = LocalPlayerPlatform.current
    val controlsVisible = !uiState.isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen
    val playerConnection = LocalPlayerSession.current
    val artworkSeekStepMs = Settings.shared.seekDurationSeconds * 1000L
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive()
    val volume by playerConnection?.volume?.collectWhilePlayerActive() ?: remember { mutableFloatStateOf(1f) }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .landscapePlayerInsets(),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val topButtonSize = if (compactHeight) 36.dp else 40.dp
        val rightPaneWidth = maxWidth / 2 - LandscapeRightPaneStartGap - LandscapeRightPaneEndGap
        val isClassic = playerType == PlayerType.CLASSIC
        val isVintage = playerType == PlayerType.VINTAGE

        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = verticalPadding, end = LandscapeRightPaneEndGap)
                    .width(rightPaneWidth)
                    .zIndex(1f)
                    .focusProperties { if (isTv && playPauseFocusRequester != null) down = playPauseFocusRequester },
            contentAlignment = Alignment.TopStart,
        ) {
            LandscapePlayerCollapseButton(
                textColor = textBackgroundColor,
                buttonSize = topButtonSize,
                onClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onClose()
                },
            )
        }

        if (!showVideoButton && isClassic) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = verticalPadding, end = LandscapeRightPaneEndGap)
                        .width(rightPaneWidth)
                        .heightIn(min = topButtonSize)
                        .padding(horizontal = topButtonSize + 12.dp)
                        .zIndex(1f)
                        .focusProperties { if (isTv && playPauseFocusRequester != null) down = playPauseFocusRequester },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(Res.string.now_playing),
                        style = MaterialTheme.typography.titleMedium,
                        color = textBackgroundColor,
                        maxLines = 1,
                    )
                    uiState.queueTitle?.takeIf { it.isNotBlank() }?.let { playingFrom ->
                        Text(
                            text = playingFrom,
                            style = MaterialTheme.typography.titleMedium,
                            color = textBackgroundColor.copy(alpha = 0.8f),
                            maxLines = 1,
                            modifier =
                                Modifier.basicMarquee(
                                    iterations = if (LocalPlayerContentActive.current) 1 else 0,
                                    initialDelayMillis = 3000,
                                    velocity = 30.dp,
                                ),
                        )
                    }
                }
            }
        }

        if (showVideoButton) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = verticalPadding, end = LandscapeRightPaneEndGap)
                        .width(rightPaneWidth)
                        .zIndex(1f)
                        .focusProperties { if (isTv && playPauseFocusRequester != null) down = playPauseFocusRequester },
                contentAlignment = Alignment.TopCenter,
            ) {
                if (isClassic) {
                    VintageAudioVideoModeSwitcher(
                        songDescription = stringResource(Res.string.song),
                        videoDescription = stringResource(Res.string.video),
                        isVideoActive = isVideoModeActive,
                        isResolving = isVideoModeResolving,
                        contentColor = textBackgroundColor,
                        onSongClick = {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            playerConnection?.setVideoMode(false)
                        },
                        onVideoClick = {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            playerConnection?.setVideoMode(true)
                        },
                    )
                } else {
                    LandscapePlayerModeSwitcher(
                        isVideoActive = isVideoModeActive,
                        isResolving = isVideoModeResolving,
                        textColor = textBackgroundColor,
                        buttonHeight = topButtonSize,
                        onSongClick = {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            playerConnection?.setVideoMode(false)
                        },
                        onVideoClick = {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            playerConnection?.setVideoMode(true)
                        },
                    )
                }
            }
        }

        if (!isListenTogetherGuest && platform.supportsCasting && Settings.shared.isPlayerCastButtonVisible) {
            LandscapePlayerCastButton(
                isCasting = castState.isConnected,
                textColor = textBackgroundColor,
                buttonSize = topButtonSize,
                onClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onOpenCast()
                },
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = verticalPadding, end = LandscapeRightPaneEndGap)
                        .zIndex(1f)
                        .focusProperties { if (isTv && playPauseFocusRequester != null) down = playPauseFocusRequester },
            )
        }

        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(vertical = verticalPadding)
                    .focusGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = horizontalPadding),
                contentAlignment = Alignment.Center,
            ) {
                val artworkSize = minOf(LandscapePlayerArtworkSize, maxHeight, maxWidth)
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = uiState.isLyricsVisible,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "landscapeLyricsToggle",
                        // Fill the pane width so the artwork is centered in it instead of hugging the start edge.
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) { showLyrics ->
                        if (showLyrics) {
                            LyricsViewWithPosition(
                                viewModel = viewModel,
                                lyrics = uiState.lyrics,
                                songwriters = uiState.lyricsSongwriters,
                                agents = uiState.lyricsAgents,
                                provider = uiState.lyricsProvider,
                                timingOffsetMs = uiState.lyricsOffsetMs,
                                onSeek = viewModel::seekToPosition,
                                isLoading = uiState.isLyricsLoading,
                                textColor = textBackgroundColor,
                                isCasting = castState.isConnected,
                            )
                        } else if (showVideoSurface || currentSong?.displayThumbnail != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .requiredSize(artworkSize)
                                        .artworkSwipe(
                                            enabled = artworkSwipeEnabled,
                                            sensitivity = artworkSwipeSensitivity,
                                            onPrevious = viewModel::previous,
                                            onNext = viewModel::next,
                                        ).artworkSeekGestures(
                                            seekEnabled = !isListenTogetherGuest,
                                            stepMs = artworkSeekStepMs,
                                            onTap = null,
                                            tapLabel = null,
                                            progressive = Settings.shared.seekExtraSeconds,
                                            onSeek = onArtworkSeek,
                                        ),
                            ) {
                                if (showVideoSurface) {
                                    platform.MusicVideoSurface(
                                        modifier = Modifier.requiredSize(artworkSize),
                                        cornerRadius = LandscapePlayerArtworkCornerRadius,
                                        showControls = true,
                                        useSurfaceView = false,
                                        onFullscreenClick = onToggleFullscreen,
                                        onPiPClick = { platform.enterPictureInPicture(isPlaying = isPlaying, hasVideo = true) },
                                    )
                                } else {
                                    CrossfadeArtwork(
                                        animate = LocalPlayerContentActive.current,
                                        currentUrl = requireNotNull(currentSong?.displayThumbnail),
                                        nextUrl = crossfadeNextArtworkUrl,
                                        progress = artworkCrossfadeProgress,
                                        contentDescription = stringResource(Res.string.album_art),
                                        modifier =
                                            Modifier
                                                .requiredSize(artworkSize)
                                                .clip(RoundedCornerShape(LandscapePlayerArtworkCornerRadius)),
                                        contentScale = ContentScale.Crop,
                                    )
                                    artworkOverlay(
                                        Modifier.requiredSize(artworkSize).clip(RoundedCornerShape(LandscapePlayerArtworkCornerRadius)),
                                    )
                                }
                                SeekFeedbackOverlay(
                                    feedback = seekFeedback,
                                    visible = seekFeedbackVisible,
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = uiState.isLyricsVisible && showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = uiState.lyricsOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = textBackgroundColor,
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            // Start below the collapse / mode switcher / cast row so the two never overlap.
                            .padding(
                                start = LandscapeRightPaneStartGap,
                                end = LandscapeRightPaneEndGap,
                                top = verticalPadding + topButtonSize + 4.dp,
                            ).verticalScrollWithDrag(rememberScrollState())
                            .focusGroup(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedVisibility(
                            visible = uiState.isLyricsVisible && currentSong?.displayThumbnail != null,
                            enter = expandHorizontally(),
                            exit = shrinkHorizontally(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CrossfadeArtwork(
                                    animate = LocalPlayerContentActive.current,
                                    currentUrl = currentSong?.displayThumbnail,
                                    nextUrl = crossfadeNextArtworkUrl,
                                    progress = artworkCrossfadeProgress,
                                    contentDescription = stringResource(Res.string.small_album_art),
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSong?.title ?: stringResource(Res.string.unknown),
                                style = if (compactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                                color = textBackgroundColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .clickable(enabled = currentSong?.albumId != null) {
                                            currentSong?.albumId?.let(onNavigateToAlbum)
                                        }.then(
                                            currentSong?.let { song ->
                                                rememberTrackMarquee(
                                                    trackId = song.id,
                                                    enabled = LocalPlayerContentActive.current,
                                                    initialDelayMillis = 3000L,
                                                )
                                            } ?: Modifier,
                                        ),
                            )
                            Text(
                                text =
                                    currentSong?.artists?.joinToString(
                                        ", ",
                                    ) { it.displayName } ?: stringResource(Res.string.unknown_artist),
                                style =
                                    if (compactHeight) {
                                        MaterialTheme.typography.bodyMedium
                                    } else {
                                        MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 18.sp,
                                        )
                                    },
                                color = textBackgroundColor.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .focusedPlayerBorder(RoundedCornerShape(10.dp))
                                        .clickable(enabled = artistAction != null) {
                                            artistAction?.onClick?.invoke()
                                        }.basicMarquee(
                                            iterations = if (LocalPlayerContentActive.current) 1 else 0,
                                            initialDelayMillis = 3000,
                                            velocity = 30.dp,
                                        ).padding(vertical = 4.dp),
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))
                        if (isClassic) {
                            VintageClassicActionButtons(
                                isLyricsVisible = uiState.isLyricsVisible,
                                isLyricsExpanded = false,
                                shareDescription = stringResource(Res.string.share),
                                expandDescription = stringResource(Res.string.expand),
                                collapseDescription = stringResource(Res.string.collapse),
                                moreDescription = stringResource(Res.string.more_options),
                                moreLyricsDescription = stringResource(Res.string.more_lyrics_options),
                                onToggleLyricsExpanded = {},
                                onShowLyricsMenu = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onShowLyricsMenu()
                                },
                                onShareClick = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onShareSong()
                                },
                                onShowPlayerMenu = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onShowPlayerMenu()
                                },
                                buttonColor = textBackgroundColor,
                                onButtonColor = vintageOnButtonColor(textBackgroundColor),
                                showExpandButton = false,
                            )
                        } else {
                            PlayerActionButtons(
                                uiState = uiState,
                                isLiked = isLiked,
                                onShareSong = onShareSong,
                                onAltShareSong = onAltShareSong,
                                onToggleLike = onToggleLike,
                                onShowLyricsMenu = onShowLyricsMenu,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (compactHeight) 4.dp else LandscapeTitleToSliderGap))

                    PlayerProgressSlider(
                        viewModel = viewModel,
                        duration = duration,
                        isPlaying = isPlaying,
                        textBackgroundColor = textBackgroundColor,
                        canSeek = !isListenTogetherGuest,
                        isCasting = castState.isConnected,
                        songId = currentSong?.id,
                        progressColor = textBackgroundColor.takeIf { isClassic },
                        timerTextStyle = MaterialTheme.typography.labelLarge,
                        isLive = uiState.isLive,
                    )
                }
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                    modifier = Modifier.padding(start = LandscapeRightPaneStartGap, end = LandscapeRightPaneEndGap),
                ) {
                    Column {
                        PlayerVolumeControl()
                        Spacer(
                            modifier =
                                Modifier.height(
                                    if (compactHeight) {
                                        4.dp
                                    } else if (isClassic) {
                                        LandscapeSliderToControlsGap
                                    } else {
                                        20.dp
                                    },
                                ),
                        )
                        if (!isListenTogetherGuest) {
                            when {
                                isClassic -> {
                                    VintageClassicControls(
                                        playPauseFocusRequester = playPauseFocusRequester,
                                        text =
                                            VintageClassicControlsText(
                                                repeat = stringResource(Res.string.repeat),
                                                previous = stringResource(Res.string.previous),
                                                play = stringResource(Res.string.play),
                                                pause = stringResource(Res.string.pause),
                                                next = stringResource(Res.string.next),
                                                like = stringResource(Res.string.action_like),
                                                unlike = stringResource(Res.string.unlike),
                                            ),
                                        isPlaying = isPlaying,
                                        isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                                        showLoadingIndicator = !(showVideoButton && isVideoModeResolving),
                                        repeatMode = repeatMode,
                                        isLiked = isLiked,
                                        onToggleRepeat = {
                                            Logger.d("Haptics", "Trigger PlayerScreen repeat click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleRepeat()
                                        },
                                        onSkipPrevious = {
                                            Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.previous()
                                        },
                                        onTogglePlay = {
                                            Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                            hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                            viewModel.togglePlayPause()
                                        },
                                        onSkipNext = {
                                            Logger.d("Haptics", "Trigger PlayerScreen next click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.next()
                                        },
                                        onToggleLike = {
                                            Logger.d("Haptics", "Trigger PlayerScreen like click liked=$isLiked")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleLike()
                                        },
                                        contentColor = textBackgroundColor,
                                        buttonColor = textBackgroundColor,
                                        onButtonColor = vintageOnButtonColor(textBackgroundColor),
                                        modifier = Modifier.fillMaxWidth(),
                                        buttonSize = if (compactHeight) 48.dp else 72.dp,
                                    )
                                }

                                isVintage -> {
                                    VintagePlayerControls(
                                        playPauseFocusRequester = playPauseFocusRequester,
                                        text = vintagePlayerControlsText(),
                                        isShuffled = isShuffleOn,
                                        onShuffleClick = {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleShuffle()
                                        },
                                        repeatMode =
                                            when (repeatMode) {
                                                1 -> RepeatMode.ONE
                                                2 -> RepeatMode.ALL
                                                else -> RepeatMode.OFF
                                            },
                                        onRepeatClick = {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleRepeat()
                                        },
                                        buttonSize = if (compactHeight) 48.dp else 72.dp,
                                        iconSize = if (compactHeight) 36.dp else 54.dp,
                                        isPlaying = isPlaying,
                                        isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                                        showLoadingIndicator = !(showVideoButton && isVideoModeResolving),
                                        onSkipPrevious = {
                                            Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.previous()
                                        },
                                        onTogglePlay = {
                                            Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                            hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                            viewModel.togglePlayPause()
                                        },
                                        onSkipNext = {
                                            Logger.d("Haptics", "Trigger PlayerScreen next click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.next()
                                        },
                                        sideButtonColor = textBackgroundColor,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                else -> {
                                    PlayerPrimaryControls(
                                        isPlaying = isPlaying,
                                        isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                                        showLoadingIndicator = !(showVideoButton && isVideoModeResolving),
                                        playText = stringResource(Res.string.play),
                                        pauseText = stringResource(Res.string.pause),
                                        onSkipPrevious = {
                                            Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.previous()
                                        },
                                        onTogglePlay = {
                                            Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                            hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                            viewModel.togglePlayPause()
                                        },
                                        onSkipNext = {
                                            Logger.d("Haptics", "Trigger PlayerScreen next click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.next()
                                        },
                                        showLabels = true,
                                        sideButtonContainerColor = sideButtonContainerColor,
                                        sideButtonContentColor = sideButtonContentColor,
                                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                        modifier = Modifier.fillMaxWidth(),
                                        buttonHeight = if (compactHeight) 48.dp else 72.dp,
                                        playPauseFocusRequester = playPauseFocusRequester,
                                    )
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = LandscapeRightPaneStartGap, end = LandscapeRightPaneEndGap),
                ) {
                    if (isClassic) {
                        VintageClassicBottomBar(
                            queueText = stringResource(Res.string.queue),
                            sleepTimerText = stringResource(Res.string.sleep_timer),
                            lyricsText = stringResource(Res.string.lyrics),
                            sleepTimerRemaining =
                                sleepTimerState.remainingMs
                                    ?.takeIf { sleepTimerState.isActive }
                                    ?.let(::formatSleepTimerRemaining),
                            isSleepTimerEnabled = sleepTimerState.isActive,
                            onQueueClick = {
                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                onOpenQueue()
                            },
                            onSleepTimerClick = {
                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                if (!isListenTogetherGuest) {
                                    if (sleepTimerState.isActive) {
                                        playerConnection?.cancelSleepTimer()
                                    } else {
                                        onShowSleepTimerChange(true)
                                    }
                                }
                            },
                            onLyricsClick = {
                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                onIsLyricsVisibleChange(!uiState.isLyricsVisible)
                            },
                            contentColor = textBackgroundColor,
                            horizontalPadding = 0.dp,
                            verticalPadding = if (compactHeight) 0.dp else 12.dp,
                        )
                    } else {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = if (compactHeight) 6.dp else 12.dp)
                                    .height(if (compactHeight) 44.dp else 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerConnectedButtonGroup(
                                onQueueClick = onOpenQueue,
                                onLyricsClick = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onIsLyricsVisibleChange(!uiState.isLyricsVisible)
                                },
                                isLyricsActive = uiState.isLyricsVisible,
                                isQueueActive = false,
                                modifier = Modifier.weight(1f, fill = false),
                                compact = compactHeight,
                                volume = volume,
                                onVolumeChange = { newVolume -> playerConnection?.setVolume(newVolume) },
                                onShuffleClick =
                                    if (!isListenTogetherGuest && !isVintage) {
                                        {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleShuffle()
                                        }
                                    } else {
                                        null
                                    },
                                isShuffled = isShuffleOn,
                                onRepeatClick =
                                    if (!isVintage || isListenTogetherGuest) {
                                        {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleRepeat()
                                        }
                                    } else {
                                        null
                                    },
                                repeatMode =
                                    when (repeatMode) {
                                        1 -> RepeatMode.ONE
                                        2 -> RepeatMode.ALL
                                        else -> RepeatMode.OFF
                                    },
                                onSleepTimerClick =
                                    if (!isListenTogetherGuest) {
                                        {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onShowSleepTimerChange(true)
                                        }
                                    } else {
                                        null
                                    },
                                isSleepTimerActive = sleepTimerState.isActive,
                                sleepTimerDisplay =
                                    sleepTimerState.remainingMs
                                        ?.takeIf { sleepTimerState.isActive }
                                        ?.let(::formatSleepTimerRemaining),
                                sleepTimerContentDescription = sleepTimerContentDescription(sleepTimerState),
                                touchTarget = if (compactHeight) 36.dp else 40.dp,
                            )

                            FilledIconButton(
                                onClick = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onShowPlayerMenu()
                                },
                                shape = CircleShape,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ),
                                modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp).navigationPopupSource(),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.MoreVert,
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

@Composable
private fun PlayerActionButtons(
    uiState: PlayerViewModel.PlayerUiState,
    isLiked: Boolean,
    onShareSong: () -> Unit,
    onToggleLike: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    onAltShareSong: (() -> Unit)? = null,
) {
    val hapticManager = rememberHapticManager()

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (uiState.isLyricsVisible) {
            FocusedPlayerActionIconButton(
                onClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onShowLyricsMenu()
                },
                shape = CircleShape,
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
                onLikeClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onToggleLike()
                },
                onShareClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onShareSong()
                },
                onAltShareClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    (onAltShareSong ?: onShareSong).invoke()
                },
                groupHeight = 40.dp,
                buttonWidth = 48.dp,
                iconSize = 20.dp,
            )
        }
    }
}

@Composable
private fun FocusedPlayerActionIconButton(
    onClick: () -> Unit,
    shape: Shape,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    FilledIconButton(
        onClick = onClick,
        shape = shape,
        interactionSource = interactionSource,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        modifier =
            Modifier
                .size(48.dp)
                .focusedPlayerBorder(shape, color = MaterialTheme.colorScheme.onPrimary, borderWidth = 3.dp),
        content = content,
    )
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
    onAltShareClick: (() -> Unit)? = null,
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
                        shapes = staticConnectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = FilledTonalToggleButtonDefaults.colors(),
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
                        shapes = staticConnectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = FilledTonalToggleButtonDefaults.colors(),
                        interactionSource = menuInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics { contentDescription = moreLyricsOptionsDescription }
                                .navigationPopupSource(),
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
                        modifier = Modifier.navigationPopupSource(),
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
            onAltShareClick = onAltShareClick,
            groupHeight = 40.dp,
            buttonWidth = 48.dp,
            iconSize = 20.dp,
            modifier = modifier,
        )
    }
}

@Composable
internal fun LyricsViewWithPosition(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    songwriters: List<String> = emptyList(),
    agents: Map<String, AgentInfo> = emptyMap(),
    provider: String?,
    timingOffsetMs: Int,
    onSeek: (Long) -> Unit,
    isLoading: Boolean,
    textColor: Color,
    isCasting: Boolean,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectWhilePlayerActive()
    val shareLyrics = LocalPlayerPlatform.current.lyricsShareAction(viewModel)
    val displayedProvider = if (isLocalLyricsProvider(provider)) stringResource(Res.string.local) else provider
    val providedByText = displayedProvider?.let { stringResource(Res.string.lyrics_provided_by, it) }

    LyricsView(
        noLyricsText = stringResource(Res.string.lyrics_not_found),
        translationErrorText = if (uiState.lyricsTranslationFailed) stringResource(Res.string.lyrics_translation_unavailable) else null,
        autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
        onShareSelection = shareLyrics,
        lyricsProvidedBy = { providerName -> providedByText?.takeIf { providerName == displayedProvider } ?: providerName },
        lyrics = lyrics,
        songwriters = songwriters,
        agents = agents,
        provider = displayedProvider,
        currentPositionFlow = viewModel.currentPosition,
        timingOffsetMs = timingOffsetMs,
        isPlaying = uiState.isPlaying,
        isVisible = LocalPlayerContentActive.current && uiState.isLyricsVisible,
        onSeek = onSeek,
        isLoading = isLoading,
        textColor = textColor,
        songId = uiState.currentSong?.id,
        isCasting = isCasting,
        modifier = modifier,
    )
}

@Composable
internal fun ActiveLyricsLine(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    songId: String?,
    timingOffsetMs: Int,
    isPlaying: Boolean,
    showLyrics: Boolean,
    textColor: Color,
    isCasting: Boolean,
    hasBackground: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (!showLyrics || !LyricsUtils.hasPlaybackTiming(lyrics)) return
    val lyricsPositionState =
        rememberCaptionLyricsPositionState(
            lyrics = lyrics,
            currentPositionFlow = viewModel.currentPosition,
            isPlaying = isPlaying,
            enabled = LocalPlayerContentActive.current,
            songId = songId,
            timingOffsetMs = timingOffsetMs,
            isCasting = isCasting,
            finalLineDurationMs = LyricsUtils.FINAL_DYNAMIC_LINE_DURATION_MS,
        )

    // Resolve from the offset-adjusted lyrics clock so line changes do not wait for the next playback sample.
    val currentLineIndex by remember(lyrics, lyricsPositionState) {
        derivedStateOf(structuralEqualityPolicy()) { LyricsUtils.findCurrentLineIndex(lyrics, lyricsPositionState.value) }
    }
    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)

    val lineEndTime =
        currentLine?.let {
            LyricsUtils
                .getLineEndTime(it, nextLine, LyricsUtils.FINAL_DYNAMIC_LINE_DURATION_MS)
        } ?: 0L

    val isVisible by remember(lyrics, currentLineIndex, currentLine, nextLine, lineEndTime, lyricsPositionState) {
        derivedStateOf(structuralEqualityPolicy()) {
            val lyricsPosition = lyricsPositionState.value
            val inSignificantGap =
                currentLine != null &&
                    nextLine != null &&
                    lyricsPosition > lineEndTime &&
                    (nextLine.time - lineEndTime) > 5000L
            val afterLastLine = currentLine != null && nextLine == null && lyricsPosition > lineEndTime + 2000L
            val isBeforeFirstLine =
                currentLineIndex == -1 &&
                    (lyrics.firstOrNull()?.time ?: 0L) > 5000L &&
                    lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)
            currentLine != null && !inSignificantGap && !afterLastLine && !isBeforeFirstLine
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val style =
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            val reservedLineHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
            val lyricsContent = @Composable {
                AnimatedContent(
                    targetState = currentLine to lineEndTime,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400)))
                            .using(SizeTransform(clip = false))
                    },
                    contentAlignment = Alignment.Center,
                    label = "activeLyricLineSwitch",
                    modifier = Modifier.sizeIn(minHeight = reservedLineHeight),
                ) { (line, displayedLineEndTime) ->
                    if (line != null) {
                        val isActive by remember(line, displayedLineEndTime, lyricsPositionState) {
                            derivedStateOf(structuralEqualityPolicy()) { lyricsPositionState.value in line.time..displayedLineEndTime }
                        }
                        ActiveLyricsLineContent(
                            entry = line,
                            isActive = isActive,
                            positionProvider = { lyricsPositionState.value },
                            lineEndTimeMs = displayedLineEndTime,
                            isPlaying = isPlaying,
                            textColor = if (hasBackground) Color.White else textColor,
                            useFixedTone = true,
                            lyricStyle = style,
                            textMeasurer = rememberTextMeasurer(),
                            maxLines = 2,
                            alignment = TextAlign.Center,
                            fillWidth = !hasBackground,
                        )
                    }
                }
            }

            if (hasBackground) {
                Surface(
                    color = lerp(MaterialTheme.colorScheme.secondaryContainer, Color.Black, 0.25f).copy(alpha = 0.88f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        lyricsContent()
                    }
                }
            } else {
                lyricsContent()
            }
        }
    }
}

@Composable
internal fun vintagePlayerControlsText() =
    VintagePlayerControlsText(
        previous = stringResource(Res.string.previous),
        play = stringResource(Res.string.play),
        pause = stringResource(Res.string.pause),
        next = stringResource(Res.string.next),
    )
