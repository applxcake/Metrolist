/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.shared.constants.MiniPlayerHeight
import com.metrolist.shared.constants.ModernMiniPlayerHeight
import com.metrolist.shared.constants.ModernMiniPlayerHorizontalPadding
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.mini_player_subscribe_artist
import com.metrolist.shared.generated.resources.mini_player_unsubscribe_artist
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(
    song: SongItem,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    isLiked: Boolean = false,
    onLike: (() -> Unit)? = null,
    artistId: String? = null,
    isArtistSubscribed: Boolean = false,
    onSubscribeToggle: (() -> Unit)? = null,
    canSkipNext: Boolean = true,
    canSkipPrevious: Boolean = true,
    error: String? = null,
    isVisible: Boolean = true,
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = isVisible && lifecycleState == Lifecycle.State.RESUMED
    val marqueeModifier = rememberTrackMarquee(song.id, active, 3_000L)
    val isModern = Settings.shared.miniPlayerType == MiniPlayerType.MODERN
    val cornerRadius = if (isModern) ModernMiniPlayerHeight / 2 else 16.dp

    val bgStyle = Settings.shared.miniPlayerBackgroundStyle
    val useSolidBlack = bgStyle == "SOLID_BLACK"
    val useBlur = bgStyle == "BLURRED_ARTWORK" && song.thumbnail != null
    val useGradient = bgStyle == "GRADIENT"
    val baseSeedColor = MaterialTheme.colorScheme.primary
    val artworkSeedColor = rememberArtworkSeedColor(song.thumbnail)
    val effectiveSeedColor = artworkSeedColor ?: baseSeedColor
    val gradientColors = remember(effectiveSeedColor) { getGradientColors(effectiveSeedColor) }

    val backgroundColor = if (useSolidBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
    val contentColor = if (useSolidBlack || useBlur || useGradient) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryContentColor = contentColor.copy(alpha = 0.7f)
    val buttonBorderColor = contentColor.copy(alpha = 0.25f)

    val coroutineScope = rememberCoroutineScope()
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .height(if (isModern) ModernMiniPlayerHeight else MiniPlayerHeight)
                .padding(horizontal = if (isModern) ModernMiniPlayerHorizontalPadding else 0.dp)
                .graphicsLayer {
                    translationX = dragOffsetX
                    alpha = if (isVisible) 1f else 0f
                }.pointerInput(canSkipNext, canSkipPrevious) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragOffsetX < -80f && canSkipNext) {
                                onSkipNext()
                            } else if (dragOffsetX > 80f && canSkipPrevious) {
                                onSkipPrevious()
                            }
                            coroutineScope.launch {
                                Animatable(dragOffsetX).animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                                ) {
                                    dragOffsetX = value
                                }
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                Animatable(dragOffsetX).animateTo(0f) { dragOffsetX = value }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            dragOffsetX += dragAmount
                            change.consume()
                        },
                    )
                }.clickable(onClick = onExpand),
        shape = RoundedCornerShape(cornerRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border =
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (useBlur) {
                AsyncImage(
                    url = song.thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().blur(24.dp),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                )
            } else if (useGradient) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Brush.horizontalGradient(gradientColors))
                            .background(Color.Black.copy(alpha = 0.2f)),
                )
            }

            if (isModern) {
                // Modern MiniPlayer: Circular thumbnail with progress arc on left, Like button on right
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    // Play Button with Circular Progress Arc
                    val trackColor = buttonBorderColor.copy(alpha = 0.2f)
                    val primaryColor = MaterialTheme.colorScheme.primary
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .drawWithContent {
                                    drawContent()
                                    val strokeWidthPx = 3.dp.toPx()
                                    val diameter = size.minDimension - strokeWidthPx
                                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                                    val arcSize = Size(diameter, diameter)

                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidthPx),
                                    )
                                    drawArc(
                                        color = primaryColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
                                    )
                                }.clickable(enabled = !isLoading, onClick = onTogglePlay),
                    ) {
                        AsyncImage(
                            url = song.thumbnail,
                            contentDescription = null,
                            modifier = Modifier.size(38.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )

                        if (isLoading && active) {
                            val loadingText = stringResource(Res.string.loading)
                            LoadingIndicator(
                                modifier = Modifier.size(24.dp).semantics { contentDescription = loadingText },
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else if (!isPlaying) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.Rounded.PlayArrow,
                                    contentDescription = stringResource(Res.string.play),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    // Title & Artist
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = song.title,
                            color = contentColor,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = marqueeModifier,
                        )

                        Text(
                            text = song.artists.joinToString { it.displayName }.takeIf { it.isNotBlank() } ?: "",
                            color = secondaryContentColor,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = marqueeModifier,
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Subscribe button (isolated circular button)
                    if (artistId != null && onSubscribeToggle != null) {
                        MiniPlayerSubscribeButton(
                            isSubscribed = isArtistSubscribed,
                            onClick = onSubscribeToggle,
                            borderColor = buttonBorderColor,
                            activeColor = MaterialTheme.colorScheme.primary,
                            idleColor = secondaryContentColor,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    // Like Button
                    if (onLike != null) {
                        Box(
                            modifier =
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, buttonBorderColor, CircleShape)
                                    .clickable(onClick = onLike),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(Res.string.action_like),
                                modifier = Modifier.size(20.dp),
                                tint = if (isLiked) MaterialTheme.colorScheme.error else secondaryContentColor,
                            )
                        }
                    } else {
                        IconButton(onClick = onTogglePlay, enabled = !isLoading) {
                            if (isLoading && active) {
                                val loadingText = stringResource(Res.string.loading)
                                LoadingIndicator(
                                    modifier = Modifier.size(24.dp).semantics { contentDescription = loadingText },
                                    color = contentColor,
                                )
                            } else {
                                AnimatedContent(
                                    targetState = isPlaying,
                                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) },
                                    label = "miniPlayerPlayPause",
                                ) { playing ->
                                    Icon(
                                        imageVector = if (playing) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                        contentDescription = stringResource(if (playing) Res.string.pause else Res.string.play),
                                        tint = contentColor,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Vintage MiniPlayer: Square thumbnail, Title, Play/Pause + SkipNext, linear progress at bottom
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        url = song.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(4.dp)),
                        contentScale = ContentScale.Crop,
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = song.title,
                            color = contentColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = marqueeModifier,
                        )
                        Text(
                            text = song.artists.joinToString { it.displayName }.takeIf { it.isNotBlank() } ?: "",
                            color = secondaryContentColor,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = marqueeModifier,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onTogglePlay,
                            enabled = !isLoading,
                        ) {
                            if (isLoading && active) {
                                val loadingText = stringResource(Res.string.loading)
                                LoadingIndicator(
                                    modifier = Modifier.size(24.dp).semantics { contentDescription = loadingText },
                                    color = contentColor,
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                    contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                                    tint = contentColor,
                                )
                            }
                        }

                        IconButton(
                            onClick = onSkipNext,
                            enabled = canSkipNext,
                            colors =
                                IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.Rounded.SkipNext,
                                contentDescription = stringResource(Res.string.next),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                // Bottom linear progress
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(contentColor.copy(alpha = 0.1f)),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerSubscribeButton(
    isSubscribed: Boolean,
    onClick: () -> Unit,
    borderColor: Color,
    activeColor: Color,
    idleColor: Color,
) {
    val label =
        stringResource(
            if (isSubscribed) Res.string.mini_player_unsubscribe_artist else Res.string.mini_player_subscribe_artist,
        )
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = if (isSubscribed) activeColor.copy(alpha = 0.5f) else borderColor,
                    shape = CircleShape,
                ).background(
                    color = if (isSubscribed) activeColor.copy(alpha = 0.1f) else Color.Transparent,
                    shape = CircleShape,
                ).clickable(onClick = onClick)
                .semantics {
                    contentDescription = label
                },
    ) {
        Icon(
            imageVector = if (isSubscribed) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Add,
            contentDescription = null,
            tint = if (isSubscribed) activeColor else idleColor,
            modifier = Modifier.size(20.dp),
        )
    }
}
