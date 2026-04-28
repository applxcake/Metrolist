/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInBack
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.constants.BottomPlayerHeight
import com.metrolist.desktop.constants.RepeatMode
import com.metrolist.desktop.constants.SliderStyle
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.ui.theme.MetrolistShareIcon
import com.metrolist.desktop.ui.theme.MetrolistVolumeDownIcon
import com.metrolist.desktop.ui.theme.MetrolistVolumeMuteIcon
import com.metrolist.desktop.ui.theme.MetrolistVolumeOffIcon
import com.metrolist.desktop.ui.theme.MetrolistVolumeUpIcon
import com.metrolist.desktop.ui.theme.toHsv
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode

@Composable
fun AnimatedGradientBackground(color: Color) {
    val thumbnailUrl = AppState.currentTrack?.thumbnail ?: ""

    // Smooth gradient using extracted colors - much more performant
    val hsv = remember(color) { color.toHsv() }
    val baseColor = remember(color) {
        Color.hsv(hsv[0], (hsv[1] * 0.8f).coerceIn(0.4f, 1f), 0.6f)
    }
    val highlightColor = remember(color) {
        Color.hsv((hsv[0] + 15f) % 360f, (hsv[1] * 0.9f).coerceIn(0.5f, 1f), 0.75f)
    }
    val darkColor = remember(color) {
        Color.hsv((hsv[0] - 20f + 360f) % 360f, (hsv[1] * 1.0f).coerceIn(0.6f, 1f), 0.35f)
    }

    // Single smooth animation
    val transition = rememberInfiniteTransition(label = "gradient")
    val phase by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(20000, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)),
            AnimationRepeatMode.Reverse
        ),
        label = "phase"
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Smooth gradient background
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Main gradient - uses phase to move the gradient center smoothly
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        darkColor,
                        baseColor.copy(alpha = 0.8f),
                        highlightColor.copy(alpha = 0.6f),
                        baseColor.copy(alpha = 0.4f),
                        darkColor
                    ),
                    start = Offset(w * (0.2f + 0.1f * phase), h * (0.1f + 0.05f * phase)),
                    end = Offset(w * (0.8f - 0.1f * phase), h * (0.9f - 0.05f * phase))
                )
            )
        }

        // Soft vignette
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.5f to Color.Transparent,
                        1f to Color.Black.copy(0.5f)
                    ),
                    center = center,
                    radius = size.maxDimension * 0.7f
                )
            )
        }
    }
}

@Composable
fun FloatingBottomPlayerContent(colorScheme: ColorScheme) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(if (isHovered) 1.02f else 1f)

    val smoothProgress by animateFloatAsState(
        targetValue = AppState.progress,
        animationSpec = if (AppState.isPlaying) tween(durationMillis = 500, easing = LinearEasing) else spring()
    )

    BoxWithConstraints {
        val width = maxWidth
        val playerWidth = if (width < 600.dp) width - 32.dp else 520.dp

        val frosted = AppState.useFrostedGlassChrome
        val playerBgColor =
            if (frosted) Color.White.copy(alpha = 0.10f) else colorScheme.surfaceContainer.copy(alpha = 0.98f)
        Surface(
            modifier = Modifier
                .width(playerWidth)
                .height(80.dp)
                .scale(scale)
                .hoverable(interactionSource)
                .clickable { AppState.isExpanded = !AppState.isExpanded }
                .then(if (frosted) Modifier.blur(32.dp) else Modifier),
            color = playerBgColor,
            shape = CircleShape,
            shadowElevation = if (frosted) 0.dp else 16.dp,
            border = BorderStroke(1.dp, colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(64.dp)) {
                        drawArc(
                            color = colorScheme.primary.copy(alpha = 0.15f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawArc(
                            color = colorScheme.primary,
                            startAngle = -90f,
                            sweepAngle = 360 * smoothProgress,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    AsyncImage(
                        url = AppState.currentTrack?.thumbnail ?: "",
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        extractColor = true
                    )
                    Box(
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.2f))
                            .clickable { AppState.togglePlay() }, contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (AppState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        AppState.currentTrack?.title ?: "Not Playing",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val artists = AppState.currentTrack?.artists ?: emptyList()
                    val album = AppState.currentTrack?.album
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        artists.forEachIndexed { idx, artist ->
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clickable(
                                        enabled = artist.id != null,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }) {
                                        artist.id?.let { AppState.fetchArtistData(it) }
                                    }
                            )
                            if (idx < artists.lastIndex) {
                                Text(
                                    " / ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (album != null && album.name.isNotBlank()) {
                            Text(
                                " • ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clickable(
                                        enabled = album.id != null,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }) {
                                        album.id?.let { AppState.fetchAlbumData(it) }
                                    }
                            )
                        }
                    }
                }
                // Compact player action buttons
                if (width > 450.dp) {
                    val isMiniLiked = AppState.currentTrack?.let { AppState.isLiked(it.id) } == true
                    MetrolistIconButton(
                        if (isMiniLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        { AppState.currentTrack?.let { AppState.toggleLike(it) } },
                        contentColor = if (isMiniLiked) colorScheme.primary else colorScheme.onSurfaceVariant,
                        buttonSize = 36.dp,
                        iconSize = 18.dp
                    )
                }

                if (width > 550.dp) {
                    // Share button
                    MetrolistIconButton(
                        Icons.Outlined.Share,
                        { AppState.currentTrack?.let { AppState.copyToClipboard("https://music.youtube.com/watch?v=${it.id}") } },
                        contentColor = colorScheme.onSurfaceVariant,
                        buttonSize = 36.dp,
                        iconSize = 18.dp
                    )
                }

                if (width > 650.dp) {
                    // Queue button
                    val isQueueOpen = AppState.showPersistentPlayerDrawer
                    MetrolistIconButton(
                        Icons.AutoMirrored.Outlined.QueueMusic,
                        {
                            if (AppState.showPersistentPlayerDrawer) {
                                AppState.showPersistentPlayerDrawer = false
                            } else {
                                AppState.showLyricsDrawer = false
                                AppState.showPersistentPlayerDrawer = true
                            }
                        },
                        contentColor = if (isQueueOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                        buttonSize = 36.dp,
                        iconSize = 18.dp
                    )
                }

                if (width > 750.dp) {
                    // Lyrics button
                    val isLyricsOpen = AppState.showLyricsDrawer
                    MetrolistIconButton(
                        Icons.Outlined.FormatAlignCenter,
                        {
                            if (AppState.showLyricsDrawer) {
                                AppState.showLyricsDrawer = false
                            } else {
                                AppState.showPersistentPlayerDrawer = false
                                AppState.showLyricsDrawer = true
                            }
                        },
                        contentColor = if (isLyricsOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                        buttonSize = 36.dp,
                        iconSize = 18.dp
                    )
                }

                // Expand/fullscreen toggle - always visible
                val expandRotation by animateFloatAsState(if (AppState.isExpanded) 180f else 0f)
                MetrolistIconButton(
                    Icons.Outlined.KeyboardArrowUp,
                    { AppState.isExpanded = !AppState.isExpanded },
                    contentColor = colorScheme.onSurfaceVariant,
                    buttonSize = 36.dp,
                    iconSize = 20.dp,
                    modifier = Modifier.rotate(expandRotation)
                )
            }
        }
    }
}

@Composable
fun ExpandedPlayerView(
    onMinimize: (() -> Unit)? = null,
    onMaximize: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null
) {
    val seedColor = AppState.seedColor

    val currentTrack = AppState.currentTrack
    val isPlaying = AppState.isPlaying
    var showPlayerMenu by remember { mutableStateOf(false) }

    // Extract color for dynamic theming
    LaunchedEffect(currentTrack?.thumbnail) {
        currentTrack?.thumbnail?.let { url ->
            if (url.isNotBlank()) {
                // Color extraction happens via AsyncImage with extractColor
            }
        }
    }

// Full-screen overlay that completely covers everything including top bar
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val width = maxWidth
            val height = maxHeight
            val isWide = width > 900.dp

            // Full-screen blurred artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(60.dp)
                    .scale(1.2f)
            ) {
                AsyncImage(
                    url = currentTrack?.thumbnail ?: "",
                    modifier = Modifier.fillMaxSize(),
                    extractColor = false
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
            )

            // ========================================
            // MAIN CONTENT LAYOUT
            // ========================================
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp, vertical = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)  // Takes 50% of screen
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                url = currentTrack?.thumbnail ?: "",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .shadow(24.dp, RoundedCornerShape(16.dp)),
                                extractColor = false
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // Song Info
                        Row(
                            modifier = Modifier.fillMaxWidth(0.8f), // Match album art width
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    currentTrack?.title ?: "Not Playing",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    currentTrack?.artists?.joinToString { it.name } ?: "",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // Three dot menu next to song info
                            IconButton(
                                onClick = { showPlayerMenu = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = "More options",
                                    tint = Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Progress Bar
                        val position by AppState.player.currentPosition.collectAsState()
                        val duration by AppState.player.duration.collectAsState()
                        val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f

                        var extrapolatedProgress by remember { mutableStateOf(progress) }
                        LaunchedEffect(position, duration, AppState.isPlaying) {
                            if (duration <= 0) {
                                extrapolatedProgress = 0f; return@LaunchedEffect
                            }
                            if (!AppState.isPlaying) {
                                extrapolatedProgress = progress
                                return@LaunchedEffect
                            }
                            val startPos = position
                            val startTime = System.currentTimeMillis()
                            while (isActive) {
                                val elapsed = System.currentTimeMillis() - startTime
                                extrapolatedProgress =
                                    ((startPos + elapsed).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                                delay(16L)
                            }
                        }

                        PlayerSlider(
                            value = extrapolatedProgress,
                            onValueChange = { newValue ->
                                AppState.seekTo(newValue)
                            },
                            onValueChangeFinished = {},
                            style = AppState.sliderStyleState,
                            isPlaying = AppState.isPlaying,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(0.8f).height(32.dp),
                            isFocused = true
                        )

                        // Time display - vertically stacked, matches slider width
                        Row(
                            modifier = Modifier.fillMaxWidth(0.8f).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                formatDuration(position),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                            Text(
                                formatDuration(duration),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }

                        Spacer(Modifier.height(24.dp))

                        // Main Controls - pill buttons with weight animation (matching non-expanded player)
                        val expandedBackInteractionSource = remember { MutableInteractionSource() }
                        val expandedNextInteractionSource = remember { MutableInteractionSource() }
                        val expandedPlayPauseInteractionSource = remember { MutableInteractionSource() }

                        val expandedIsBackPressed by expandedBackInteractionSource.collectIsPressedAsState()
                        val expandedIsNextPressed by expandedNextInteractionSource.collectIsPressedAsState()
                        val expandedIsPlayPausePressed by expandedPlayPauseInteractionSource.collectIsPressedAsState()

                        val expandedPlayPauseWeight by animateFloatAsState(
                            targetValue = if (expandedIsPlayPausePressed) 2.2f else if (expandedIsBackPressed || expandedIsNextPressed) 1.2f else 1.8f,
                            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                        )
                        val expandedBackButtonWeight by animateFloatAsState(
                            targetValue = if (expandedIsBackPressed) 0.65f else if (expandedIsPlayPausePressed) 0.35f else 0.45f,
                            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                        )
                        val expandedNextButtonWeight by animateFloatAsState(
                            targetValue = if (expandedIsNextPressed) 0.65f else if (expandedIsPlayPausePressed) 0.35f else 0.45f,
                            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                        )

                        Row(
                            modifier = Modifier
                                .width(280.dp)
                                .wrapContentWidth(Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Previous button - weight animation
                            FilledTonalButton(
                                onClick = { AppState.skipPrevious() },
                                shape = RoundedCornerShape(28.dp),
                                interactionSource = expandedBackInteractionSource,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .weight(expandedBackButtonWeight)
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, null, modifier = Modifier.size(24.dp))
                            }

                            Spacer(Modifier.width(8.dp))

                            // Play/Pause - pill button with weight animation
                            val playButtonShape = if (AppState.useRoundedRectPlayButton)
                                RoundedCornerShape(16.dp)
                            else
                                RoundedCornerShape(28.dp)

                            FilledTonalButton(
                                onClick = { AppState.togglePlay() },
                                shape = playButtonShape,
                                interactionSource = expandedPlayPauseInteractionSource,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 40.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(56.dp)
                                    .widthIn(min = 160.dp)
                                    .weight(expandedPlayPauseWeight)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        null,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        if (isPlaying) "Pause" else "Play",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }

                            Spacer(Modifier.width(8.dp))

                            // Next button - weight animation
                            FilledTonalButton(
                                onClick = { AppState.skipNext() },
                                shape = RoundedCornerShape(28.dp),
                                interactionSource = expandedNextInteractionSource,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .weight(expandedNextButtonWeight)
                            ) {
                                Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(24.dp))
                            }
                        }

                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)  // Takes 50% of screen
                            .fillMaxHeight()
                            .background(Color.Transparent)
                    ) {
                        BeautifulLyricsFullscreen()
                    }
                }
            } else {
                // Narrow: Album art on top, controls below, lyrics at bottom
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Close button (top)
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        IconButton(
                            onClick = { AppState.isExpanded = false }
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Exit",
                                tint = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }

                    // Album Art
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .fillMaxWidth(0.8f),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            url = currentTrack?.thumbnail ?: "",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .shadow(24.dp, RoundedCornerShape(12.dp)),
                            extractColor = false
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Song Info
                    Text(
                        currentTrack?.title ?: "Not Playing",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        currentTrack?.artists?.joinToString { it.name } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1
                    )

                    Spacer(Modifier.height(16.dp))

                    // Controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { AppState.shuffleEnabled = !AppState.shuffleEnabled }) {
                            Icon(Icons.Outlined.Shuffle, "Shuffle", tint = Color.White.copy(alpha = 0.7f))
                        }
                        IconButton(onClick = { AppState.skipPrevious() }) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        FilledIconButton(
                            onClick = { AppState.togglePlay() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                "Play",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        IconButton(onClick = { AppState.skipNext() }) {
                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = {
                            AppState.repeatMode = when (AppState.repeatMode) {
                                RepeatMode.OFF -> RepeatMode.ALL
                                RepeatMode.ALL -> RepeatMode.ONE
                                RepeatMode.ONE -> RepeatMode.OFF
                            }
                        }) {
                            Icon(Icons.Outlined.Repeat, "Repeat", tint = Color.White.copy(alpha = 0.7f))
                        }
                    }

                    // Progress - using PlayerSlider for consistent styling with bottom player
                    val position by AppState.player.currentPosition.collectAsState()
                    val duration by AppState.player.duration.collectAsState()
                    val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f

                    // Extrapolated progress for smooth animation
                    var extrapolatedProgress by remember { mutableStateOf(progress) }
                    LaunchedEffect(position, duration, AppState.isPlaying) {
                        if (duration <= 0) {
                            extrapolatedProgress = 0f; return@LaunchedEffect
                        }
                        if (!AppState.isPlaying) {
                            extrapolatedProgress = progress
                            return@LaunchedEffect
                        }
                        val startPos = position
                        val startTime = System.currentTimeMillis()
                        while (isActive) {
                            val elapsed = System.currentTimeMillis() - startTime
                            extrapolatedProgress =
                                ((startPos + elapsed).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                            delay(16L)
                        }
                    }

                    PlayerSlider(
                        value = extrapolatedProgress,
                        onValueChange = { newValue ->
                            AppState.seekTo(newValue)
                        },
                        onValueChangeFinished = {},
                        style = AppState.sliderStyleState,
                        isPlaying = AppState.isPlaying,
                        color = seedColor,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                        isFocused = true
                    )

                    Spacer(Modifier.height(8.dp))

                    // Lyrics below - transparent background
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color.Transparent)
                    ) {
                        BeautifulLyricsFullscreen()
                    }
                }
            }
        }

        // Overlay window controls - positioned on top of all content
        OverlayWindowControls(
            onClose = {
                onFocus?.invoke() // Bring to front before closing if callback provided
                AppState.isExpanded = false // Exit fullscreen when closing
            },
            onMinimize = {
                onMinimize?.invoke() // Just minimize, stay in fullscreen
            },
            onMaximize = {
                onMaximize?.invoke() // Just maximize/restore, stay in fullscreen
            },
            modifier = Modifier.align(Alignment.TopEnd)
        )
    } // End of full-screen Box

    // Player Menu Panel for expanded view
    if (showPlayerMenu) {
        PlayerMenuPanel(
            colorScheme = MaterialTheme.colorScheme,
            onDismiss = { showPlayerMenu = false },
            onShowAddToPlaylistDialog = {
                AppState.currentTrack?.let { song ->
                    AppState.showAddToPlaylistSong = song
                    AppState.fetchUserPlaylists()
                }
                showPlayerMenu = false
            },
            onShowDetailsDialog = {
                showPlayerMenu = false
            },
            onShowSleepTimerDialog = {
                showPlayerMenu = false
            }
        )
    }
}

@Composable
private fun ExpandedTabsContent() {
    var selectedTab by remember { mutableIntStateOf(1) } // Default to Lyrics tab
    val tabs = listOf(
        Pair("Up Next", Icons.AutoMirrored.Outlined.QueueMusic),
        Pair("Lyrics", Icons.Outlined.Lyrics),
        Pair("Related", Icons.Outlined.Explore)
    )
    var showSleepDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        // Medium-screen nav bar: rounded container, icon + label side-by-side, pill indicator
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, (title, icon) ->
                    val isSelected = selectedTab == index
                    val indicatorColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        animationSpec = tween(200),
                        label = "navIndicator$index"
                    )
                    val contentColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "navContent$index"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(indicatorColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { selectedTab = index }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            icon,
                            contentDescription = title,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { width -> direction * width } + fadeIn()).togetherWith(
                        slideOutHorizontally { width -> direction * -width } + fadeOut()
                    ).using(SizeTransform(clip = false))
                },
                label = "TabContentTransition"
            ) { targetIndex ->
                Box(Modifier.fillMaxSize()) {
                    when (targetIndex) {
                        0 -> UpNextContent()
                        1 -> DesktopLyricsView()
                        2 -> RelatedContent()
                    }
                }
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(onDismiss = { showSleepDialog = false })
    }
}

@Composable
fun PersistentPlayerDrawer(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    val drawerWidth = 380.dp
    val drawerOpen = AppState.showPersistentPlayerDrawer && AppState.currentTrack != null

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.width(drawerWidth).fillMaxHeight(),
        enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(350)
        ) + fadeIn(animationSpec = tween(350)),
        exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(350)
        ) + fadeOut(animationSpec = tween(350))
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = colorScheme.surfaceContainer,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Queue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { AppState.showPersistentPlayerDrawer = false },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(20.dp),
                            tint = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                QueueContent(colorScheme)
            }
        }
    }
}

@Composable
fun LyricsDrawer(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier
) {
    val drawerWidth = 420.dp
    val drawerOpen = AppState.showLyricsDrawer && AppState.currentTrack != null

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.width(drawerWidth).fillMaxHeight(),
        enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(350)
        ) + fadeIn(animationSpec = tween(350)),
        exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(350)
        ) + fadeOut(animationSpec = tween(350))
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = colorScheme.surfaceContainer,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Lyrics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { AppState.showLyricsDrawer = false },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(20.dp),
                            tint = colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    BeautifulLyricsView()

                }
            }
        }
    }
}

@Composable
fun LyricsDrawerToggle(colorScheme: ColorScheme, modifier: Modifier = Modifier) {
    val isOpen = AppState.showLyricsDrawer && AppState.currentTrack != null

    IconButton(
        onClick = {
            if (AppState.showLyricsDrawer) {
                AppState.showLyricsDrawer = false
            } else {
                AppState.showPersistentPlayerDrawer = false
                AppState.showLyricsDrawer = true
            }
        },
        modifier = modifier.size(28.dp)
    ) {
        Icon(
            Icons.Outlined.Lyrics,
            contentDescription = if (isOpen) "Close lyrics drawer" else "Open lyrics drawer",
            tint = if (isOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun PersistentPlayerToggle(colorScheme: ColorScheme, modifier: Modifier = Modifier) {
    val isOpen = AppState.showPersistentPlayerDrawer && AppState.currentTrack != null

    IconButton(
        onClick = {
            if (AppState.showPersistentPlayerDrawer) {
                AppState.showPersistentPlayerDrawer = false
            } else {
                AppState.showLyricsDrawer = false
                AppState.showPersistentPlayerDrawer = true
            }
        },
        modifier = modifier.size(28.dp)
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.QueueMusic,
            contentDescription = if (isOpen) "Close queue" else "Open queue",
            tint = if (isOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun QueueContent(colorScheme: ColorScheme) {
    val queueItems by AppState.queue.items.collectAsState()
    val currentIndex by AppState.queue.currentIndex.collectAsState()
    val upNext =
        if (currentIndex >= 0 && currentIndex < queueItems.size) queueItems.drop(currentIndex + 1) else emptyList()

    // Defensive deduplication to handle edge cases where duplicates exist in queue
    val uniqueUpNext = upNext.distinctBy { it.id }

    // Fetch related songs when drawer opens
    val videoId = AppState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) AppState.fetchRelated(videoId)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Up Next section
        if (uniqueUpNext.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Up Next",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface
                    )
                    Text(
                        "${uniqueUpNext.size} songs",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            itemsIndexed(uniqueUpNext, key = { index, song -> "upnext_${currentIndex + index + 1}_${song.id}" }) { index, song ->
                QueueListItem(
                    song = song,
                    colorScheme = colorScheme,
                    index = index + 1,
                    isActive = false,
                    onClick = { AppState.playTrack(song, queueItems) }
                )
            }

            item { Spacer(Modifier.height(24.dp)) }
        }

        // Recommended section
        item {
            Text(
                "Recommended",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }

        when {
            AppState.isRelatedLoading -> {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colorScheme.primary, modifier = Modifier.size(24.dp))
                    }
                }
            }

            AppState.relatedSongs.isEmpty() -> {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No recommendations",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            else -> {
                itemsIndexed(AppState.relatedSongs, key = { _, song -> "rec_${song.id}" }) { index, song ->
                    QueueListItem(
                        song = song,
                        colorScheme = colorScheme,
                        index = null,
                        isActive = false,
                        showAddIcon = true,
                        onClick = { AppState.playTrack(song, AppState.relatedSongs) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueListItem(
    song: com.metrolist.shared.model.SongItem,
    colorScheme: ColorScheme,
    index: Int?,
    isActive: Boolean,
    showAddIcon: Boolean = false,
    onClick: () -> Unit
) {
    var showContextMenu by remember { mutableStateOf(false) }

    val backgroundColor = if (isActive) {
        colorScheme.primaryContainer.copy(alpha = 0.5f)
    } else {
        Color.Transparent
    }

    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
            color = backgroundColor,
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Index number or drag handle
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (index != null) {
                        Text(
                            "$index",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                        )
                    } else if (showAddIcon) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add to queue",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Thumbnail
                AsyncImage(
                    url = song.thumbnail ?: "",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                )

                Spacer(Modifier.width(12.dp))

                // Title and artist
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            song.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (song.isExplicit) {
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    "E",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            song.artists.joinToString { it.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        song.duration?.let { duration ->
                            Text(
                                " • ${formatQueueTime(duration)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }

                // More options - now functional
                IconButton(
                    onClick = { showContextMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "More options",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Context menu for queue song
        SongContextMenu(
            song = song,
            expanded = showContextMenu
        ) { showContextMenu = false }
    }
}

private fun formatQueueTime(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}


@Composable
private fun PersistentRelatedContent(colorScheme: ColorScheme) {
    val videoId = AppState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) AppState.fetchRelated(videoId)
    }

    when {
        AppState.isRelatedLoading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colorScheme.primary, modifier = Modifier.size(24.dp))
            }
        }

        AppState.relatedSongs.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No related songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        else -> {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(AppState.relatedSongs) { song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { AppState.playTrack(song, AppState.relatedSongs) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            url = song.thumbnail ?: "",
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artists.joinToString { it.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpNextContent() {
    val queueItems by AppState.queue.items.collectAsState()
    val currentIndex by AppState.queue.currentIndex.collectAsState()
    val upNext =
        if (currentIndex >= 0 && currentIndex < queueItems.size) queueItems.drop(currentIndex + 1) else queueItems

    if (upNext.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No songs in queue",
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(upNext) { song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { AppState.playTrack(song, queueItems) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(url = song.thumbnail ?: "", modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        song.artists.joinToString { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RelatedContent() {
    val videoId = AppState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) AppState.fetchRelated(videoId)
    }

    when {
        AppState.isRelatedLoading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(32.dp))
            }
        }

        AppState.relatedSongs.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No related songs",
                    color = Color.White.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        else -> {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(AppState.relatedSongs) { song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { AppState.playTrack(song, AppState.relatedSongs) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            url = song.thumbnail ?: "",
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artists.joinToString { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepTimerDialog(onDismiss: () -> Unit) {
    var minutes by remember { mutableIntStateOf(30) }
    var fadeOut by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Bedtime, null) },
        title = { Text("Sleep Timer") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "$minutes min",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = it.roundToInt() },
                    valueRange = 5f..120f,
                    steps = 22
                )
                OutlinedButton(
                    onClick = {
                        AppState.startSleepTimer(0, stopAfterCurrentSong = true, fadeOut = false)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("End of current song")
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { fadeOut = !fadeOut },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = fadeOut, onCheckedChange = { fadeOut = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Fade out audio", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                AppState.startSleepTimer(minutes, stopAfterCurrentSong = false, fadeOut = fadeOut)
                onDismiss()
            }) { Text("Start") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatSleepTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}

@Composable
fun ShareHeartPill(colorScheme: ColorScheme) {
    val shareShape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 3.dp, bottomEnd = 3.dp)
    val favShape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 50.dp, bottomEnd = 50.dp)
    val pillBg = colorScheme.onSurface.copy(alpha = 0.08f)

    val isLiked = AppState.currentTrack?.let { AppState.isLiked(it.id) } == true
    var copyFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(copyFeedback) {
        if (copyFeedback) {
            delay(1500); copyFeedback = false
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Surface(
            modifier = Modifier.height(36.dp),
            shape = shareShape,
            color = pillBg,
            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.05f)),
            onClick = {
                AppState.currentTrack?.id?.let {
                    AppState.copyToClipboard("https://music.youtube.com/watch?v=$it")
                    copyFeedback = true
                }
            }
        ) {
            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(copyFeedback, label = "shareFeedback") { copied ->
                    Icon(
                        if (copied) Icons.Outlined.Check else MetrolistShareIcon,
                        null,
                        modifier = Modifier.size(16.dp),
                        tint = if (copied) colorScheme.primary else colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Surface(
            modifier = Modifier.height(36.dp),
            shape = favShape,
            color = pillBg,
            border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.05f)),
            onClick = { AppState.currentTrack?.let { AppState.toggleLike(it) } }
        ) {
            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Icon(
                    if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isLiked) colorScheme.primary else colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MetrolistPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    isWide: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.92f
            isHovered -> 1.08f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.75f)
    )

    val width by animateDpAsState(if (isWide) 120.dp else 56.dp)
    val height = 48.dp
    val shapeRadius = 24.dp

    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .scale(scale)
            .hoverable(interactionSource),
        shape = RoundedCornerShape(shapeRadius),
        color = if (isHovered) colorScheme.primaryContainer.copy(alpha = 0.9f) else colorScheme.primaryContainer,
        onClick = onClick,
        interactionSource = interactionSource
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (scaleIn(animationSpec = tween(250, easing = EaseOutBack)) + fadeIn()).togetherWith(
                        scaleOut(animationSpec = tween(250, easing = EaseInBack)) + fadeOut()
                    )
                }
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(if (isWide) 24.dp else 32.dp),
                    tint = colorScheme.onPrimaryContainer
                )
            }
            if (isWide) {
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    targetState = if (isPlaying) "Pause" else "Play",
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()).togetherWith(
                            slideOutVertically { -it / 2 } + fadeOut()
                        )
                    }
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedControlIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    contentColor: Color,
    iconSize: androidx.compose.ui.unit.Dp = 28.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.85f
            isHovered -> 1.15f
            else -> 1f
        }
    )

    IconButton(
        onClick = onClick,
        modifier = Modifier.scale(scale).hoverable(interactionSource),
        interactionSource = interactionSource
    ) {
        Icon(
            icon,
            null,
            modifier = Modifier.size(iconSize),
            tint = if (isHovered) contentColor.copy(alpha = 1f) else contentColor.copy(alpha = 0.8f)
        )
    }
}

@Composable
fun PlayerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    style: SliderStyle,
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    isFocused: Boolean = false
) {
    // Matching Android's inactive track color
    val inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    val sliderColors = SliderDefaults.colors(
        activeTrackColor = color,
        thumbColor = color,
        inactiveTrackColor = inactiveTrackColor
    )

    when (style) {
        SliderStyle.WAVY -> {
            WavySlider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                isPlaying = isPlaying,
                colors = sliderColors,
                modifier = modifier
            )
        }

        SliderStyle.SQUIGGLY -> {
            SquigglySlider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                isPlaying = isPlaying,
                colors = sliderColors,
                modifier = modifier
            )
        }

        SliderStyle.SLIM -> {
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                thumb = {
                    if (isFocused) {
                        Box(Modifier.size(12.dp).background(color, CircleShape))
                    }
                },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                        trackHeight = if (isFocused) 10.dp else 6.dp
                    )
                },
                modifier = modifier.height(if (isFocused) 48.dp else 32.dp)
            )
        }

        else -> {
            // DEFAULT: vertical pill thumb with equal track thickness (matching Android BigSeekBar style)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                onValueChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                            },
                            onHorizontalDrag = { change, _ ->
                                onValueChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                            },
                            onDragEnd = { onValueChangeFinished() },
                            onDragCancel = { onValueChangeFinished() }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            onValueChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                            onValueChangeFinished()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    val fraction = value.coerceIn(0f, 1f)
                    val trackStroke = 6.dp.toPx()
                    val cy = size.height / 2f
                    val thumbWidth = 6.dp.toPx()
                    val thumbHalfH = 10.dp.toPx()
                    val thumbX = (size.width * fraction).coerceIn(thumbWidth / 2f, size.width - thumbWidth / 2f)

                    // Active track: left of thumb (continuous, no gap)
                    val activeEnd = (thumbX - thumbWidth / 2f).coerceAtLeast(0f)
                    if (activeEnd > 0f) {
                        drawLine(
                            color = color,
                            start = Offset(0f, cy),
                            end = Offset(activeEnd, cy),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round
                        )
                    }

                    // Inactive track: right of thumb (continuous, no gap)
                    val inactiveStart = (thumbX + thumbWidth / 2f).coerceAtMost(size.width)
                    if (inactiveStart < size.width) {
                        drawLine(
                            color = inactiveTrackColor,
                            start = Offset(inactiveStart, cy),
                            end = Offset(size.width, cy),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round
                        )
                    }

                    // Vertical pill thumb
                    drawLine(
                        color = color,
                        start = Offset(thumbX, cy - thumbHalfH),
                        end = Offset(thumbX, cy + thumbHalfH),
                        strokeWidth = thumbWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val seconds = (ms / 1000) % 60
    val minutes = (ms / (1000 * 60)) % 60
    val hours = (ms / (1000 * 60 * 60))

    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

@Composable
fun StandardBottomPlayer(colorScheme: ColorScheme) {
    val playerPosition by AppState.player.currentPosition.collectAsState()
    val playerDuration by AppState.player.duration.collectAsState()

    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }

    // Real-time extrapolation: advance position at 60fps between player updates
    var extrapolatedProgress by remember { mutableStateOf(0f) }
    LaunchedEffect(playerPosition, playerDuration, AppState.isPlaying) {
        if (playerDuration <= 0L) {
            extrapolatedProgress = 0f; return@LaunchedEffect
        }
        if (!AppState.isPlaying) {
            extrapolatedProgress = playerPosition.toFloat() / playerDuration.toFloat()
            return@LaunchedEffect
        }
        val startPos = playerPosition
        val startTime = System.currentTimeMillis()
        while (isActive) {
            val elapsed = System.currentTimeMillis() - startTime
            extrapolatedProgress = ((startPos + elapsed).toFloat() / playerDuration.toFloat()).coerceIn(0f, 1f)
            delay(16L)
        }
    }

    val displayProgress = if (isDragging) dragValue else extrapolatedProgress

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainer)
    ) {
        val width = maxWidth
        val isWide = width > 900.dp
        val isNarrow = width < 650.dp

        Column(modifier = Modifier.fillMaxWidth()) {
            // Progress bar at top with time displays on either side
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Current position time
                Text(
                    formatTime(playerPosition),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp)
                )

                // Slider in the middle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                ) {
                    PlayerSlider(
                        value = displayProgress,
                        onValueChange = {
                            isDragging = true
                            dragValue = it
                        },
                        onValueChangeFinished = {
                            AppState.seekTo(dragValue)
                            isDragging = false
                        },
                        style = AppState.sliderStyleState,
                        isPlaying = AppState.isPlaying,
                        color = colorScheme.primary,
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                        isFocused = false
                    )
                }

                // Duration time - right aligned
                Text(
                    formatTime(playerDuration),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(42.dp)
                )
            }

            val songInfo = @Composable {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.wrapContentWidth()) {
                    AsyncImage(
                        url = AppState.currentTrack?.thumbnail ?: "",
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                        extractColor = true
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.widthIn(max = 200.dp)) {
                        Text(
                            AppState.currentTrack?.title ?: "Not Playing",
                            style = if (isNarrow) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colorScheme.onSurface
                        )
                        val artists = AppState.currentTrack?.artists ?: emptyList()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            artists.forEachIndexed { idx, artist ->
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable(
                                        enabled = artist.id != null,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }) {
                                        artist.id?.let { AppState.fetchArtistData(it) }
                                    }
                                )
                                if (idx < artists.lastIndex) {
                                    Text(
                                        " / ",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(16.dp))

                    // Heart and Share buttons - no backgrounds, only color changes
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(40.dp)
                    ) {
                        // Heart button - only color changes when pressed
                        val isCurrentLiked = AppState.currentTrack?.let { AppState.isLiked(it.id) } == true
                        IconButton(
                            onClick = { AppState.currentTrack?.let { AppState.toggleLike(it) } },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                if (isCurrentLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isCurrentLiked) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Share button - only color changes when pressed
                        IconButton(
                            onClick = {
                                AppState.currentTrack?.let { track ->
                                    AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Share",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            val playbackControls = @Composable {
                val backInteractionSource = remember { MutableInteractionSource() }
                val nextInteractionSource = remember { MutableInteractionSource() }
                val playPauseInteractionSource = remember { MutableInteractionSource() }

                val isBackPressed by backInteractionSource.collectIsPressedAsState()
                val isNextPressed by nextInteractionSource.collectIsPressedAsState()
                val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

                val playPauseWeight by animateFloatAsState(
                    targetValue = if (isPlayPausePressed) 2.2f else if (isBackPressed || isNextPressed) 1.2f else 1.8f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                )
                val backButtonWeight by animateFloatAsState(
                    targetValue = if (isBackPressed) 0.65f else if (isPlayPausePressed) 0.35f else 0.45f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                )
                val nextButtonWeight by animateFloatAsState(
                    targetValue = if (isNextPressed) 0.65f else if (isPlayPausePressed) 0.35f else 0.45f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)
                )

                Row(
                    modifier = Modifier
                        .width(280.dp)
                        .wrapContentWidth(Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    // Previous button - weight animation
                    FilledTonalButton(
                        onClick = { AppState.skipPrevious() },
                        shape = RoundedCornerShape(28.dp),
                        interactionSource = backInteractionSource,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.surfaceContainerHighest,
                            contentColor = colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .weight(backButtonWeight)
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, null, modifier = Modifier.size(24.dp))
                    }

                    Spacer(Modifier.width(8.dp))

                    // Play/Pause - pill button with weight animation
                    val playButtonShape = if (AppState.useRoundedRectPlayButton)
                        RoundedCornerShape(16.dp)
                    else
                        RoundedCornerShape(28.dp)

                    FilledTonalButton(
                        onClick = { AppState.togglePlay() },
                        shape = playButtonShape,
                        interactionSource = playPauseInteractionSource,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 40.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .widthIn(min = 160.dp)
                            .weight(playPauseWeight)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (AppState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                null,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (AppState.isPlaying) "Pause" else "Play",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Next button - weight animation
                    FilledTonalButton(
                        onClick = { AppState.skipNext() },
                        shape = RoundedCornerShape(28.dp),
                        interactionSource = nextInteractionSource,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.surfaceContainerHighest,
                            contentColor = colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .weight(nextButtonWeight)
                    ) {
                        Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(24.dp))
                    }
                }
            }

            // Fixed Layout: Left (Song Info), Middle (Controls), Right (Actions)
            Row(
                modifier = Modifier.fillMaxWidth().height(BottomPlayerHeight).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Section 1: Left - Song Info
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                    if (AppState.swapPlayerControls) playbackControls() else songInfo()
                }

                // Section 2: Middle - Playback Controls
                Box(
                    Modifier.wrapContentWidth().fillMaxHeight().padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (AppState.swapPlayerControls) songInfo() else playbackControls()
                }

                // Section 3: Right - Actions
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Volume control with functional slider (separate from group)
                        if (isWide) {
                            var isVolumeHovered by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .onPointerEvent(PointerEventType.Enter) { isVolumeHovered = true }
                                    .onPointerEvent(PointerEventType.Exit) { isVolumeHovered = false }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AnimatedVisibility(
                                        visible = isVolumeHovered,
                                        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                                        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End)
                                    ) {
                                        MetrolistVolumeSlider(
                                            value = AppState.volume,
                                            onValueChange = { AppState.setVolumeLevel(it) },
                                            modifier = Modifier.width(100.dp).padding(horizontal = 4.dp),
                                            accentColor = colorScheme.primary,
                                            showIconInside = false
                                        )
                                    }
                                    // Volume icon button - only color changes when hovered
                                    IconButton(
                                        onClick = { },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            if (AppState.volume > 0.66f) MetrolistVolumeUpIcon else if (AppState.volume > 0.33f) MetrolistVolumeDownIcon else if (AppState.volume > 0f) MetrolistVolumeMuteIcon else MetrolistVolumeOffIcon,
                                            contentDescription = "Volume",
                                            tint = if (isVolumeHovered) colorScheme.primary else colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Miniplayer toggle button - add after volume
                            IconButton(
                                onClick = { AppState.showMiniplayer = !AppState.showMiniplayer },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    if (AppState.showMiniplayer) Icons.Filled.PictureInPicture else Icons.Outlined.PictureInPicture,
                                    contentDescription = if (AppState.showMiniplayer) "Close Miniplayer" else "Open Miniplayer",
                                    tint = if (AppState.showMiniplayer) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Main action buttons (like Android) - no backgrounds, only color changes
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(40.dp)
                        ) {
                            // Lyrics button - only color changes when pressed
                            val isLyricsOpen = AppState.showLyricsDrawer
                            IconButton(
                                onClick = {
                                    if (AppState.showLyricsDrawer) {
                                        AppState.showLyricsDrawer = false
                                    } else {
                                        AppState.showPersistentPlayerDrawer = false
                                        AppState.showLyricsDrawer = true
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.FormatAlignCenter,
                                    contentDescription = "Lyrics",
                                    tint = if (isLyricsOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Queue button - only color changes when pressed
                            val isQueueOpen = AppState.showPersistentPlayerDrawer
                            IconButton(
                                onClick = {
                                    if (AppState.showPersistentPlayerDrawer) {
                                        AppState.showPersistentPlayerDrawer = false
                                    } else {
                                        AppState.showLyricsDrawer = false
                                        AppState.showPersistentPlayerDrawer = true
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.QueueMusic,
                                    contentDescription = "Queue",
                                    tint = if (isQueueOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (!isNarrow) {
                                // Repeat button - only color changes when pressed
                                IconButton(
                                    onClick = {
                                        AppState.repeatMode = RepeatMode.entries[(AppState.repeatMode.ordinal + 1) % 3]
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        when (AppState.repeatMode) {
                                            RepeatMode.OFF -> Icons.Outlined.Repeat
                                            RepeatMode.ALL -> Icons.Outlined.Repeat
                                            RepeatMode.ONE -> Icons.Outlined.RepeatOne
                                        },
                                        contentDescription = "Repeat",
                                        tint = if (AppState.repeatMode != RepeatMode.OFF) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Shuffle button - only color changes when pressed
                                IconButton(
                                    onClick = { AppState.shuffleEnabled = !AppState.shuffleEnabled },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (AppState.shuffleEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Fullscreen toggle button (separate) - only color changes when pressed
                        IconButton(
                            onClick = { AppState.isExpanded = !AppState.isExpanded },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                if (AppState.isExpanded) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                contentDescription = if (AppState.isExpanded) "Exit fullscreen" else "Fullscreen",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Three dot menu button (separate) - only color changes when pressed
                        IconButton(
                            onClick = { showPlayerMenu = !showPlayerMenu },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Player Menu Panel
    if (showPlayerMenu) {
        PlayerMenuPanel(
            colorScheme = colorScheme,
            onDismiss = { showPlayerMenu = false },
            onShowAddToPlaylistDialog = {
                AppState.currentTrack?.let { song ->
                    AppState.showAddToPlaylistSong = song
                    AppState.fetchUserPlaylists()
                }
                showPlayerMenu = false
            },
            onShowDetailsDialog = {
                showDetailsDialog = true
                showPlayerMenu = false
            },
            onShowSleepTimerDialog = {
                showSleepDialog = true
                showPlayerMenu = false
            }
        )
    }

    // Sleep Timer Dialog
    if (showSleepDialog) {
        SleepTimerDialog(onDismiss = { showSleepDialog = false })
    }

    // Media Details Dialog
    if (showDetailsDialog) {
        MediaDetailsDialog(
            song = AppState.currentTrack,
            onDismiss = { showDetailsDialog = false }
        )
    }
}

@Composable
private fun MediaDetailsDialog(
    song: SongItem?,
    onDismiss: () -> Unit
) {
    var playerResponse by remember { mutableStateOf<PlayerResponse?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(song?.id) {
        if (song != null) {
            isLoading = true
            try {
                // Try to get detailed information via getStreamUrl which internally uses PlayerResponse
                GlobalYouTubeRepository.instance.getStreamUrl(song.id)
                // For now, we'll display basic info. Later we can expose PlayerResponse from repository
            } catch (_: Exception) {
                // Handle error silently
            } finally {
                isLoading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Media Details",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Loading details...")
                    }
                } else if (song != null) {
                    // Basic Information
                    DetailSection("Basic Information") {
                        DetailRow("Title", song.title)
                        DetailRow("Artist", song.artists.joinToString(", ") { it.name })
                        song.album?.let { album ->
                            DetailRow("Album", album.name)
                        }
                        song.duration?.let { duration ->
                            val minutes = (duration / 1000) / 60
                            val seconds = (duration / 1000) % 60
                            DetailRow("Duration", "${minutes}:${seconds.toString().padStart(2, '0')}")
                        }
                        DetailRow("Video ID", song.id)
                        if (song.isExplicit) {
                            DetailRow("Content", "Explicit")
                        }
                    }

                    // Library Status
                    DetailSection("Library Status") {
                        DetailRow(
                            "In Library",
                            if (song.libraryAddToken != null || song.libraryRemoveToken != null) "Yes" else "No"
                        )
                        if (song.libraryAddToken != null) {
                            DetailRow("Add Token", "Available")
                        }
                        if (song.libraryRemoveToken != null) {
                            DetailRow("Remove Token", "Available")
                        }
                    }

                    // Technical Information
                    DetailSection("Technical Information") {
                        song.endpointParams?.let { params ->
                            DetailRow("Endpoint Params", if (params.isNotEmpty()) "Available" else "None")
                        }
                        song.thumbnail?.let { thumbnail ->
                            DetailRow("Thumbnail URL", thumbnail)
                        }
                    }
                } else {
                    Text(
                        "No media information available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(2f),
            textAlign = TextAlign.End
        )
    }
}

/**
 * Format milliseconds to mm:ss format
 */
private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
