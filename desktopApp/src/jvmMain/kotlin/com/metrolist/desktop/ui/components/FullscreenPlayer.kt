package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.no_recommendations
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.recommended
import com.metrolist.shared.generated.resources.removed_from_queue
import com.metrolist.shared.generated.resources.undo
import com.metrolist.shared.generated.resources.up_next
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

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ).focusRequester(fullscreenFocusRequester)
                .focusable(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxW = maxWidth
            val maxH = maxHeight
            val isWide = maxW > 900.dp
            val targetArtworkSize =
                remember(maxW, maxH, isWide, UiState.showLyricsDrawer) {
                    if (UiState.showLyricsDrawer && isWide) {
                        (minOf(maxW / 2, maxH) * 0.42f).coerceIn(240.dp, 440.dp)
                    } else {
                        (minOf(maxW, maxH) * 0.45f).coerceIn(320.dp, 600.dp)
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
                )
            }

            val closeButton = @Composable {
                if (isWide) {
                    IconButton(
                        onClick = toggleFullscreen,
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(24.dp)
                                .size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.close_fullscreen_player),
                            tint = Color.White.copy(alpha = 0.8f),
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
                            tint = Color.White.copy(alpha = 0.8f),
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
                    AnimatedGradientBackground(seedColor, animate = isPlaying) {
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
                    LiquidBackground(artworkUrl = PlayerState.currentArtworkUrl, animate = isPlaying)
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

        QueueSideSheet(
            visible = UiState.showPersistentPlayerDrawer,
            onDismiss = { UiState.showPersistentPlayerDrawer = false },
            colorScheme = MaterialTheme.colorScheme,
        )
    }
}

@Composable
internal fun QueueSideSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    colorScheme: androidx.compose.material3.ColorScheme = MaterialTheme.colorScheme,
) {
    val queueItems by PlayerState.queue.items.collectAsState()
    val currentIndex by PlayerState.queue.currentIndex.collectAsState()
    val drawerWidth = 380.dp
    val upNext =
        if (currentIndex >= 0 && currentIndex < queueItems.size) queueItems.drop(currentIndex + 1) else emptyList()
    var pendingRemoval by remember { mutableStateOf<com.metrolist.shared.playback.QueueRemoval?>(null) }

    LaunchedEffect(pendingRemoval) {
        val removal = pendingRemoval ?: return@LaunchedEffect
        kotlinx.coroutines.delay(5_000.milliseconds)
        if (pendingRemoval == removal) pendingRemoval = null
    }

    val videoId = PlayerState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) PlayerState.fetchRelated(videoId)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sheetWidth = minOf(drawerWidth, maxWidth * 0.85f)
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(animationSpec = tween(300)),
            exit = slideOutHorizontally { it } + fadeOut(animationSpec = tween(250)),
        ) {
            Surface(
                modifier = Modifier.fillMaxHeight().width(sheetWidth),
                shape = RectangleShape,
                color = colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.queue),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = stringResource(Res.string.close_queue),
                                modifier = Modifier.size(20.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    pendingRemoval?.let { removal ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(pluralStringResource(Res.plurals.removed_from_queue, removal.items.size, removal.items.size))
                            TextButton(onClick = {
                                PlayerState.restoreQueueItems(removal)
                                pendingRemoval = null
                            }) { Text(stringResource(Res.string.undo)) }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (upNext.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(Res.string.up_next),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                    Text(
                                        pluralStringResource(Res.plurals.n_song, upNext.size, upNext.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            itemsIndexed(
                                upNext,
                                key = { index, song -> "upnext_${currentIndex + index + 1}_${song.id}" },
                            ) { index, song ->
                                QueueListItem(
                                    song = song,
                                    colorScheme = colorScheme,
                                    index = index + 1,
                                    isActive = false,
                                    onClick = {
                                        PlayerState.playTrack(song, queueItems)
                                        onDismiss()
                                    },
                                    onRemove = {
                                        pendingRemoval = PlayerState.removeQueueItems(setOf(currentIndex + index + 1))
                                    },
                                )
                            }

                            item { Spacer(Modifier.height(24.dp)) }
                        }

                        item {
                            Text(
                                stringResource(Res.string.recommended),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }

                        when {
                            PlayerState.isRelatedLoading -> {
                                item {
                                    Box(
                                        Modifier.fillMaxWidth().padding(24.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ContainedLoadingIndicator(modifier = Modifier.width(100.dp))
                                    }
                                }
                            }

                            PlayerState.relatedSongs.isEmpty() -> {
                                item {
                                    Box(
                                        Modifier.fillMaxWidth().padding(24.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            stringResource(Res.string.no_recommendations),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            else -> {
                                itemsIndexed(PlayerState.relatedSongs, key = { _, song -> "rec_${song.id}" }) { index, song ->
                                    QueueListItem(
                                        song = song,
                                        colorScheme = colorScheme,
                                        index = null,
                                        isActive = false,
                                        showAddIcon = true,
                                        onClick = {
                                            PlayerState.playTrack(song, PlayerState.relatedSongs)
                                            onDismiss()
                                        },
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

@Composable
private fun GradientBackground(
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
private fun AnimatedGradientBackground(
    seedColor: Color,
    animate: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = remember(seedColor) { getGradientColors(seedColor) }
    if (colors.isNotEmpty()) {
        val transition = if (animate) rememberInfiniteTransition(label = "animatedGradient") else null
        val phase =
            transition?.animateFloat(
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
                    val p = phase?.value ?: 0f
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
