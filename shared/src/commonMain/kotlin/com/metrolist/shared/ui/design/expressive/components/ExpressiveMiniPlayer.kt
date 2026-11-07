/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Expressive design: ported from Expressive's MiniPlayerContentInternal.
 */

package com.metrolist.shared.ui.design.expressive.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.design.expressive.theme.ExpressiveMiniPlayerShape
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

val ExpressiveMiniPlayerHeight = 64.dp
private val ExpressiveMiniPlayerCornerRadius = 32.dp

/**
 * Expressive mini player: a tonal pill with circular artwork, title and artist, and three round
 * controls (previous, play/pause, next). Horizontal swipes skip tracks, as in Metrolist.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveMiniPlayer(
    song: SongItem,
    isPlaying: Boolean,
    isLoading: Boolean,
    active: Boolean,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpand: () -> Unit,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    playbackEnabled: Boolean,
    swipeThresholdPx: Float,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    swipeEnabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = scheme.primaryContainer
    val onContainer = scheme.onPrimaryContainer
    val marquee = rememberTrackMarquee(song.id, active, 3_000L)
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val shape = remember { ExpressiveMiniPlayerShape(ExpressiveMiniPlayerCornerRadius) }
    val playLabel = stringResource(if (isPlaying) Res.string.pause else Res.string.play)

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(ExpressiveMiniPlayerHeight)
                .graphicsLayer {
                    translationX = dragOffsetX
                    alpha = if (isVisible) 1f else 0f
                }.then(
                    if (swipeEnabled) {
                        Modifier.pointerInput(canSkipNext, canSkipPrevious, layoutDirection, swipeThresholdPx) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragOffsetX = 0f },
                                onDragEnd = {
                                    val logical = if (layoutDirection == LayoutDirection.Rtl) -dragOffsetX else dragOffsetX
                                    if (logical < -swipeThresholdPx && canSkipNext) {
                                        onSkipNext()
                                    } else if (logical > swipeThresholdPx && canSkipPrevious) {
                                        onSkipPrevious()
                                    }
                                    val from = dragOffsetX
                                    scope.launch {
                                        Animatable(from).animateTo(
                                            targetValue = 0f,
                                            animationSpec =
                                                spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessLow,
                                                ),
                                        ) { dragOffsetX = value }
                                    }
                                },
                                onDragCancel = { dragOffsetX = 0f },
                                onHorizontalDrag = { change, amount ->
                                    dragOffsetX += amount
                                    change.consume()
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        onClick = onExpand,
        shape = shape,
        color = containerColor,
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(ExpressiveMiniPlayerHeight).padding(start = 10.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center) {
                AsyncImage(
                    url = song.thumbnail,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
                if (isLoading && active) {
                    val loadingText = stringResource(Res.string.loading)
                    LoadingIndicator(
                        modifier = Modifier.size(24.dp).semantics { contentDescription = loadingText },
                        color = onContainer,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = song.title,
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp,
                        ),
                    color = onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = marquee,
                )
                Text(
                    text = song.artists.joinToString { it.displayName },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, letterSpacing = 0.sp),
                    color = onContainer.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = marquee,
                )
            }
            Spacer(Modifier.width(8.dp))
            ExpressiveMiniButton(
                icon = MetrolistIcons.Rounded.SkipPrevious,
                description = stringResource(Res.string.previous),
                background = scheme.onPrimary,
                tint = scheme.primary,
                enabled = canSkipPrevious,
                onClick = onSkipPrevious,
            )
            Spacer(Modifier.width(8.dp))
            ExpressiveMiniButton(
                icon = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                description = playLabel,
                background = scheme.primary,
                tint = scheme.onPrimary,
                enabled = playbackEnabled,
                onClick = onTogglePlay,
            )
            Spacer(Modifier.width(8.dp))
            ExpressiveMiniButton(
                icon = MetrolistIcons.Rounded.SkipNext,
                description = stringResource(Res.string.next),
                background = scheme.onPrimary,
                tint = scheme.primary,
                enabled = canSkipNext,
                onClick = onSkipNext,
            )
        }
    }
}

@Composable
private fun ExpressiveMiniButton(
    icon: ImageVector,
    description: String,
    background: Color,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(22.dp),
        )
    }
}
