package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close_fullscreen_player
import com.metrolist.shared.generated.resources.close_queue
import com.metrolist.shared.generated.resources.exit_expanded_mode
import com.metrolist.shared.generated.resources.lock_queue
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.no_recommendations
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.recommended
import com.metrolist.shared.generated.resources.removed_from_queue
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.undo
import com.metrolist.shared.generated.resources.unlock_queue
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.utils.OsUtil
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode

@Composable
fun FullscreenPlayerView(
    seedColor: Color,
    toggleFullscreen: () -> Unit,
    onFocus: (() -> Unit)? = null,
) {
    val playerBackgroundStyle = Settings.shared.playerBackgroundStyle
    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    val fullscreenFocusRequester = remember { FocusRequester() }
    LaunchedEffect(PlayerState.isExpanded) {
        if (PlayerState.isExpanded) fullscreenFocusRequester.requestFocus()
    }

    val colorScheme = MaterialTheme.colorScheme

    fun closeExpandedPlayer() {
        if (PlayerState.isFullscreen) toggleFullscreen()
        PlayerState.exitExpanded()
    }
    val isSolid = playerBackgroundStyle == PlayerBackgroundStyle.SOLID
    val baseBackgroundColor = if (isSolid) colorScheme.surfaceContainer else Color.Black
    val iconTint = if (isSolid) colorScheme.onSurface.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.8f)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(baseBackgroundColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ).focusRequester(fullscreenFocusRequester)
                .focusable(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = maxWidth
            val widthClass = currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp
            val preferredWidth =
                if (widthClass < 600) {
                    320.dp
                } else if (widthClass < 840) {
                    360.dp
                } else {
                    420.dp
                }
            val queueDrawerOpen = UiState.showPersistentPlayerDrawer
            val dockQueue = availableWidth >= 760.dp
            val queueDrawerWidth =
                if (queueDrawerOpen) {
                    minOf(preferredWidth, if (dockQueue) availableWidth - 480.dp else availableWidth)
                } else {
                    0.dp
                }
            val animatedQueueWidth by animateDpAsState(
                targetValue = queueDrawerWidth,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                label = "queueWidth",
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().padding(end = if (dockQueue) animatedQueueWidth.coerceAtLeast(0.dp) else 0.dp),
            ) {
                val maxW = maxWidth
                val maxH = maxHeight
                val isWide = maxW > 900.dp
                val targetArtworkSize =
                    remember(maxW, maxH, isWide, UiState.showLyricsDrawer) {
                        if (UiState.showLyricsDrawer && isWide) {
                            (minOf(maxW / 2, maxH) * 0.48f).coerceIn(300.dp, 480.dp)
                        } else {
                            (minOf(maxW, maxH) * 0.45f).coerceIn(320.dp, 560.dp)
                        }
                    }
                val animatedArtworkSize by androidx.compose.animation.core.animateDpAsState(
                    targetValue = targetArtworkSize,
                    animationSpec =
                        androidx.compose.animation.core.tween(
                            durationMillis = 400,
                            easing =
                                androidx.compose.animation.core
                                    .CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f),
                        ),
                    label = "animatedArtworkSize",
                )

                val content = @Composable {
                    FullscreenContentLayout(
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        artworkSize = animatedArtworkSize,
                        isWide = isWide,
                        toggleWindowFullscreen = toggleFullscreen,
                        closeExpandedPlayer = ::closeExpandedPlayer,
                    )
                }

                val closeButton = @Composable {
                    if (isWide) {
                        IconButton(
                            onClick = ::closeExpandedPlayer,
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(24.dp)
                                    .size(48.dp),
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.Default.Close,
                                contentDescription = stringResource(Res.string.close_fullscreen_player),
                                tint = iconTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                val backButton = @Composable {
                    if (isWide) {
                        IconButton(
                            onClick = {
                                PlayerState.toggleExpandedMode()
                            },
                            modifier =
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(24.dp)
                                    .size(48.dp),
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.exit_expanded_mode),
                                tint = iconTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                when (playerBackgroundStyle) {
                    PlayerBackgroundStyle.GRADIENT -> {
                        GradientBackground(seedColor) {
                            content()
                            if (!OsUtil.isWindows) {
                                if (PlayerState.isFullscreen) {
                                    closeButton()
                                } else {
                                    backButton()
                                }
                            }
                        }
                    }

                    PlayerBackgroundStyle.ANIMATED_GRADIENT -> {
                        AnimatedGradientBackground(seedColor) {
                            content()
                            if (!OsUtil.isWindows) {
                                if (PlayerState.isFullscreen) {
                                    closeButton()
                                } else {
                                    backButton()
                                }
                            }
                        }
                    }

                    PlayerBackgroundStyle.BLURRED_ARTWORK -> {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                        Box(modifier = Modifier.fillMaxSize().scale(1.6f).blur(80.dp)) {
                            AsyncImage(
                                url = PlayerState.currentArtworkUrl ?: "",
                                modifier = Modifier.fillMaxSize(),
                                extractColor = true,
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                        content()
                        if (!OsUtil.isWindows) {
                            if (PlayerState.isFullscreen) {
                                closeButton()
                            } else {
                                backButton()
                            }
                        }
                    }

                    PlayerBackgroundStyle.LIQUID -> {
                        LiquidBackground(artworkUrl = PlayerState.currentArtworkUrl)
                        content()
                        if (!OsUtil.isWindows) {
                            if (PlayerState.isFullscreen) {
                                closeButton()
                            } else {
                                backButton()
                            }
                        }
                    }

                    PlayerBackgroundStyle.SOLID -> {
                        Box(modifier = Modifier.fillMaxSize().background(colorScheme.surfaceContainer)) {
                            content()
                            if (!OsUtil.isWindows) {
                                if (PlayerState.isFullscreen) {
                                    closeButton()
                                } else {
                                    backButton()
                                }
                            }
                        }
                    }
                }
            }
            if (queueDrawerOpen && !dockQueue) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(colorScheme.scrim.copy(alpha = 0.4f))
                        .clickable { UiState.showPersistentPlayerDrawer = false },
                )
            }
            Row(
                modifier = Modifier.fillMaxHeight().align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = queueDrawerOpen,
                    modifier = Modifier.fillMaxHeight(),
                    enter =
                        expandHorizontally(
                            expandFrom = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                        ) +
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                            ) + fadeIn(),
                    exit =
                        shrinkHorizontally(
                            shrinkTowards = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                        ) +
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                            ) + fadeOut(),
                ) {
                    DesktopQueueContent(
                        onDismiss = { UiState.showPersistentPlayerDrawer = false },
                        colorScheme = MaterialTheme.colorScheme,
                        modifier = Modifier.width(animatedQueueWidth.coerceAtLeast(0.dp)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun GradientBackground(
    seedColor: Color,
    content: @Composable () -> Unit,
) {
    val colors = remember(seedColor) { getGradientColors(seedColor) }
    if (colors.isNotEmpty()) {
        val stops =
            if (colors.size >= 3) {
                arrayOf(0.0f to colors[0], 0.5f to colors[1], 1.0f to colors[2])
            } else {
                arrayOf(0.0f to colors[0], 0.6f to colors[0].copy(alpha = 0.7f), 1.0f to Color.Black)
            }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colorStops = stops)),
        ) {
            content()
        }
    } else {
        content()
    }
}

@Composable
internal fun AnimatedGradientBackground(
    seedColor: Color,
    content: @Composable () -> Unit,
) {
    val colors = remember(seedColor) { getGradientColors(seedColor) }
    if (colors.isNotEmpty()) {
        val transition = rememberInfiniteTransition(label = "animatedGradient")
        val phase =
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        tween(20000, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)),
                        AnimationRepeatMode.Reverse,
                    ),
                label = "phase",
            )
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = phase.value
                    val c0 = colors.getOrElse(0) { seedColor }.copy(alpha = 0.5f + p * 0.5f)
                    val c1 = colors.getOrElse(1) { seedColor.copy(alpha = 0.7f) }.copy(alpha = 0.7f + p * 0.3f)
                    val c2 = colors.getOrElse(2) { Color.Black }
                    drawRect(
                        Brush.verticalGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to c0,
                                    0.5f to c1,
                                    1.0f to c2,
                                ),
                        ),
                    )
                },
        ) {
            content()
        }
    } else {
        content()
    }
}
