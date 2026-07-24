package com.metrolist.android.ui.components

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@UnstableApi
@Composable
fun AnchoredMiniPlayer(
    onExpand: () -> Unit = {},
    modifier: Modifier = Modifier,
    bottomSheetState: BottomSheetState? = null,
) {
    val playerConnection = LocalPlayerConnection.current ?: return

    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val isPlaying by playerConnection.isPlaying.collectAsState(initial = false)
    val progress by playerConnection.progress.collectAsState(initial = 0f)
    val canSkipNext by playerConnection.canSkipNext.collectAsState(initial = true)
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState(initial = false)

    if (currentSong == null) return
    val song = currentSong!!

    val channelId = song.artists.firstOrNull { it.id?.startsWith("UC") == true }?.id
    val isLiked = SongLikeState.isLiked(song.id)
    val buttonBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val iconTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    val context = LocalContext.current
    val subscribedMessage = stringResource(R.string.subscribed)
    val subscribeFailedMessage = stringResource(R.string.subscribe_failed)
    var subscribedChannelId by remember { mutableStateOf<String?>(null) }

    val layoutDirection = LocalLayoutDirection.current
    val coroutineScope = rememberCoroutineScope()

    val offsetXAnimatable = remember { Animatable(0f) }

    val animationSpec =
        remember {
            spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
        }

    val swipeThreshold = 100f

    val backgroundColor = MaterialTheme.colorScheme.surfaceContainer
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outline

    val arcAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.5f,
        label = "arcAlpha",
    )

    val density = LocalDensity.current
    val verticalThresholdPx = with(density) { 120.dp.toPx() }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(120.dp)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                .offset(y = 9.dp)
                .pointerInput(Unit) {
                    var accumulatedX = 0f
                    var accumulatedY = 0f
                    var directionLocked = 0 // 0 = unknown, 1 = vertical, 2 = horizontal
                    val touchSlopPx = 8f
                    val velocityTracker = VelocityTracker()

                    detectDragGestures(
                        onDragStart = {
                            accumulatedX = 0f
                            accumulatedY = 0f
                            directionLocked = 0
                            velocityTracker.resetTracking()
                        },
                        onDrag = { change, dragAmount ->
                            // track velocity
                            velocityTracker.addPointerInputChange(change)

                            accumulatedX += dragAmount.x
                            accumulatedY += dragAmount.y

                            if (directionLocked == 0) {
                                if (kotlin.math.abs(accumulatedY) > touchSlopPx || kotlin.math.abs(accumulatedX) > touchSlopPx) {
                                    directionLocked = if (kotlin.math.abs(accumulatedY) > kotlin.math.abs(accumulatedX)) 1 else 2
                                }
                            }

                            if (directionLocked == 1 && bottomSheetState != null) {
                                // Vertical: forward to bottom sheet for interactive dragging
                                bottomSheetState.dispatchRawDelta(dragAmount.y)
                            } else {
                                // Horizontal: update offset for skip gesture
                                val adjustedDragAmount = if (layoutDirection == LayoutDirection.Rtl) -dragAmount.x else dragAmount.x
                                coroutineScope.launch {
                                    offsetXAnimatable.snapTo(offsetXAnimatable.value + adjustedDragAmount)
                                }
                            }

                            change.consume()
                        },
                        onDragCancel = {
                            directionLocked = 0
                            coroutineScope.launch {
                                offsetXAnimatable.animateTo(0f, animationSpec)
                            }
                        },
                        onDragEnd = {
                            // compute fling velocity
                            val velocity = -velocityTracker.calculateVelocity().y
                            velocityTracker.resetTracking()

                            if (directionLocked == 1 && bottomSheetState != null) {
                                // Let bottom sheet decide final anchor based on velocity and current position
                                bottomSheetState.performFling(velocity, null)
                            } else {
                                // horizontal end: treat as skip if large enough
                                val currentOffset = offsetXAnimatable.value

                                if (currentOffset.absoluteValue > swipeThreshold) {
                                    if (currentOffset > 0 && canSkipPrevious) {
                                        playerConnection.skipToPrevious()
                                    } else if (currentOffset < 0 && canSkipNext) {
                                        playerConnection.skipToNext()
                                    }
                                }

                                coroutineScope.launch {
                                    offsetXAnimatable.animateTo(0f, animationSpec)
                                }
                            }

                            directionLocked = 0
                        },
                    )
                },
    ) {
        // Determine whether to render blurred artwork as the miniplayer background.
        val useBlurMiniPlayer = Settings.shared.miniPlayerBackgroundStyle == "BLURRED_ARTWORK" && currentSong?.thumbnail != null
        val useGradientMiniPlayer = Settings.shared.miniPlayerBackgroundStyle == "GRADIENT" && currentSong?.thumbnail != null
        var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
        val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

        LaunchedEffect(song.id, useGradientMiniPlayer) {
            gradientColors = emptyList()
            if (useGradientMiniPlayer) {
                val cached = gradientColorsCache[song.id]
                if (cached != null) {
                    gradientColors = cached
                } else {
                    val thumbnailUrl = song.thumbnail
                    withContext(Dispatchers.IO) {
                        val request =
                            ImageRequest
                                .Builder(context)
                                .data(thumbnailUrl)
                                .size(100, 100)
                                .build()
                        val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                        val bitmap = (result as? SuccessResult)?.image?.toBitmap()
                        if (bitmap != null) {
                            val swBitmap = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                            if (swBitmap != null) {
                                val palette =
                                    withContext(Dispatchers.Default) {
                                        Palette
                                            .from(swBitmap)
                                            .maximumColorCount(8)
                                            .resizeBitmapArea(100 * 100)
                                            .generate()
                                    }
                                val extracted =
                                    PlayerColorExtractor.extractGradientColors(
                                        palette = palette,
                                        fallbackColor = 0xFF000000.toInt(),
                                    )
                                gradientColorsCache[song.id] = extracted
                                withContext(Dispatchers.Main) { gradientColors = extracted }
                            }
                        }
                    }
                }
            }
        }

        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .offset { IntOffset(offsetXAnimatable.value.roundToInt(), 0) }
                    .clip(
                        RoundedCornerShape(
                            topStart = 28.dp,
                            topEnd = 28.dp,
                            bottomStart = 0.dp,
                            bottomEnd = 0.dp,
                        ),
                    ).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onExpand,
                    ),
            shape =
                RoundedCornerShape(
                    topStart = 28.dp,
                    topEnd = 28.dp,
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp,
                ),
            // When using blurred artwork background, make the card container transparent
            // and draw the artwork behind the content so it is cropped to the miniplayer.
            colors =
                CardDefaults.cardColors(
                    containerColor = if (useBlurMiniPlayer || useGradientMiniPlayer) Color.Transparent else backgroundColor,
                ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (useBlurMiniPlayer) {
                    // Draw the blurred artwork cropped to miniplayer bounds.
                    AsyncImage(
                        url = currentSong?.thumbnail ?: "",
                        contentDescription = null,
                        modifier =
                            Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                        renderEffect =
                                            android.graphics.RenderEffect
                                                .createBlurEffect(30f, 30f, android.graphics.Shader.TileMode.CLAMP)
                                                .asComposeRenderEffect()
                                    }
                                },
                        contentScale = ContentScale.Crop,
                    )
                }

                if (useGradientMiniPlayer) {
                    val colors =
                        if (gradientColors.isNotEmpty()) {
                            gradientColors
                        } else {
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainer,
                                MaterialTheme.colorScheme.surfaceContainer,
                            )
                        }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(colors),
                            ).background(Color.Black.copy(alpha = 0.15f)),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    PlayButtonWithProgress(
                        isPlaying = isPlaying,
                        progress = progress,
                        thumbnailUrl = currentSong?.thumbnail,
                        primaryColor = primaryColor,
                        outlineColor = outlineColor,
                        onClick = { playerConnection.togglePlayPause() },
                        arcAlpha = arcAlpha,
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = currentSong?.title ?: "",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                        )

                        if (currentSong?.artists?.isNotEmpty() == true) {
                            Text(
                                text = currentSong?.artists?.joinToString { it.name } ?: "",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    val btnModifier =
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.dp, buttonBorderColor, CircleShape)

                    if (channelId != null) {
                        val isSubscribed = channelId == subscribedChannelId
                        Box(
                            modifier =
                                btnModifier
                                    .clickable(enabled = !isSubscribed) {
                                        coroutineScope.launch {
                                            val subscribed = GlobalYouTubeRepository.instance.subscribeChannel(channelId, true)
                                            if (subscribed) subscribedChannelId = channelId
                                            Toast
                                                .makeText(
                                                    context,
                                                    if (subscribed) subscribedMessage else subscribeFailedMessage,
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                        }
                                    },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) MetrolistIcons.Filled.Check else MetrolistIcons.Default.Add,
                                contentDescription = stringResource(R.string.subscribe),
                                modifier = Modifier.size(20.dp),
                                tint = iconTint,
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Box(
                        modifier =
                            btnModifier
                                .clickable { SongLikeState.toggleLike(song) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(if (isLiked) R.string.remove_from_favorites else R.string.add_to_favorites),
                            modifier = Modifier.size(20.dp),
                            tint = if (isLiked) MaterialTheme.colorScheme.error else iconTint,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayButtonWithProgress(
    isPlaying: Boolean,
    progress: Float,
    thumbnailUrl: String?,
    primaryColor: Color,
    outlineColor: Color,
    onClick: () -> Unit,
    arcAlpha: Float = 1f,
) {
    val trackColor = outlineColor.copy(alpha = 0.2f)
    val strokeWidth = 3.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .drawWithContent {
                    drawContent()
                    val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
                    val startAngle = -90f
                    val sweepAngle = 360f * progress.coerceIn(0f, 1f)
                    val diameter = size.minDimension
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)

                    drawArc(
                        color = trackColor.copy(alpha = arcAlpha),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = stroke,
                    )
                    drawArc(
                        color = primaryColor.copy(alpha = arcAlpha),
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = stroke,
                    )
                },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClick),
        ) {
            LoadingArtwork(
                url = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            if (!isPlaying) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f), CircleShape),
                )
                Icon(
                    imageVector = MetrolistIcons.Outlined.PlayArrow,
                    contentDescription = stringResource(R.string.play),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
