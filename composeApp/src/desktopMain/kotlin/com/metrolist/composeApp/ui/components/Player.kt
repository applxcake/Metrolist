/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)

package com.metrolist.composeApp.ui.components

import com.metrolist.composeApp.state.ArtistState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.sliders.WavySlider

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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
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
import com.metrolist.composeApp.constants.BottomPlayerHeight
import com.metrolist.composeApp.constants.RepeatMode
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.composeApp.state.AppState
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import com.metrolist.composeApp.ui.theme.toHsv
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.LyricsState




@Composable
fun PersistentPlayerDrawer(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val drawerWidth = 380.dp
    val drawerOpen = UiState.showPersistentPlayerDrawer && PlayerState.currentTrack != null

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.width(drawerWidth).fillMaxHeight(),
        enter =
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(350),
            ) + fadeIn(animationSpec = tween(350)),
        exit =
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(350),
            ) + fadeOut(animationSpec = tween(350)),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Queue",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = { UiState.showPersistentPlayerDrawer = false },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(20.dp),
                            tint = colorScheme.onSurfaceVariant,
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
    modifier: Modifier = Modifier,
) {
    val drawerWidth = 420.dp
    val drawerOpen = UiState.showLyricsDrawer && PlayerState.currentTrack != null

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.width(drawerWidth).fillMaxHeight(),
        enter =
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(350),
            ) + fadeIn(animationSpec = tween(350)),
        exit =
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(350),
            ) + fadeOut(animationSpec = tween(350)),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
        ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    var showLyricsMenu by remember { mutableStateOf(false) }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Lyrics",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Box {
                                IconButton(
                                    onClick = { showLyricsMenu = !showLyricsMenu },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = "Lyrics menu",
                                        modifier = Modifier.size(20.dp),
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (showLyricsMenu) {
                                    LyricsActionsMenuCard(
                                        colorScheme = colorScheme,
                                        onDismiss = { showLyricsMenu = false },
                                        modifier =
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 40.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    showLyricsMenu = false
                                    UiState.showLyricsDrawer = false
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close",
                                    modifier = Modifier.size(20.dp),
                                    tint = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        val lyricsRaw = LyricsState.currentLyrics ?: ""
                        val playerPos by PlayerState.player.currentPosition.collectAsState(0L)
                        val lyrics = remember(lyricsRaw) { LyricsUtils.parseLyrics(lyricsRaw) }
                        var isSelectionMode by remember { mutableStateOf(false) }
                        val selectedIndices = remember { mutableStateListOf<Int>() }

                        LyricsView(
                            lyrics = lyrics,
                            provider = LyricsState.currentLyricsProvider,
                            currentPosition = playerPos,
                            onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.player.seekTo(pos) },
                            isLoading = LyricsState.isLyricsLoading,
                            textSize = Settings.shared.lyricsTextSize,
                            isSelectionMode = isSelectionMode,
                            selectedIndices = selectedIndices.toSet(),
                            onToggleSelection = { idx ->
                                if (selectedIndices.contains(idx)) {
                                    selectedIndices.remove(idx)
                                    if (selectedIndices.isEmpty()) isSelectionMode = false
                                } else {
                                    selectedIndices.add(idx)
                                }
                            },
                        )
                        if (showLyricsMenu) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                        ) { showLyricsMenu = false },
                            )
                        }
                    }
            }
        }
    }
}

@Composable
fun LyricsDrawerToggle(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val isOpen = UiState.showLyricsDrawer && PlayerState.currentTrack != null

    IconButton(
        onClick = {
            if (UiState.showLyricsDrawer) {
                UiState.showLyricsDrawer = false
            } else {
                UiState.showPersistentPlayerDrawer = false
                UiState.showLyricsDrawer = true
            }
        },
        modifier = modifier.size(28.dp),
    ) {
        Icon(
            Icons.Outlined.Lyrics,
            contentDescription = if (isOpen) "Close lyrics drawer" else "Open lyrics drawer",
            tint = if (isOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun PersistentPlayerToggle(
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val isOpen = UiState.showPersistentPlayerDrawer && PlayerState.currentTrack != null

    IconButton(
        onClick = {
            if (UiState.showPersistentPlayerDrawer) {
                UiState.showPersistentPlayerDrawer = false
            } else {
                UiState.showLyricsDrawer = false
                UiState.showPersistentPlayerDrawer = true
            }
        },
        modifier = modifier.size(28.dp),
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.QueueMusic,
            contentDescription = if (isOpen) "Close queue" else "Open queue",
            tint = if (isOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun QueueContent(colorScheme: ColorScheme) {
    val queueItems by PlayerState.queue.items.collectAsState()
    val currentIndex by PlayerState.queue.currentIndex.collectAsState()
    val upNext =
        if (currentIndex >= 0 && currentIndex < queueItems.size) queueItems.drop(currentIndex + 1) else emptyList()

    // Fetch related songs when drawer opens
    val videoId = PlayerState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) PlayerState.fetchRelated(videoId)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Up Next section
        if (upNext.isNotEmpty()) {
            item {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Up Next",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        "${upNext.size} songs",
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
                    onClick = { PlayerState.playTrack(song, queueItems) },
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
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }

        when {
            PlayerState.isRelatedLoading -> {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ContainedLoadingIndicator(color = colorScheme.primary, modifier = Modifier.width(100.dp))
                    }
                }
            }

            PlayerState.relatedSongs.isEmpty() -> {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No recommendations",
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
                        onClick = { PlayerState.playTrack(song, PlayerState.relatedSongs) },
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
    onClick: () -> Unit,
) {
    var showContextMenu by remember { mutableStateOf(false) }

    val backgroundColor =
        if (isActive) {
            colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            Color.Transparent
        }

    Box {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onClick),
            color = backgroundColor,
            shape = RoundedCornerShape(12.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Index number or drag handle
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (index != null) {
                        Text(
                            "$index",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        )
                    } else if (showAddIcon) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add to queue",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Thumbnail
                AsyncImage(
                    url = song.thumbnail ?: "",
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp)),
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
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (song.isExplicit) {
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    "E",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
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
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        song.duration?.let { duration ->
                            Text(
                                " • ${formatQueueTime(duration)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                    }
                }

                // More options - now functional
                IconButton(
                    onClick = { showContextMenu = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Outlined.MoreVert,
                        contentDescription = "More options",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Context menu for queue song
        SongContextMenu(
            song = song,
            expanded = showContextMenu,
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
    val videoId = PlayerState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) PlayerState.fetchRelated(videoId)
    }

    when {
        PlayerState.isRelatedLoading -> {
            LoadingScreen()
        }

        PlayerState.relatedSongs.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No related songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        else -> {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(PlayerState.relatedSongs) { song ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { PlayerState.playTrack(song, PlayerState.relatedSongs) }
                                .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            url = song.thumbnail ?: "",
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artists.joinToString { it.name },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
    val queueItems by PlayerState.queue.items.collectAsState()
    val currentIndex by PlayerState.queue.currentIndex.collectAsState()
    val upNext =
        if (currentIndex >= 0 && currentIndex < queueItems.size) queueItems.drop(currentIndex + 1) else queueItems

    if (upNext.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No songs in queue",
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(upNext) { song ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { PlayerState.playTrack(song, queueItems) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artists.joinToString { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RelatedContent() {
    val videoId = PlayerState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) PlayerState.fetchRelated(videoId)
    }

    when {
        PlayerState.isRelatedLoading -> {
            LoadingScreen()
        }

        PlayerState.relatedSongs.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No related songs",
                    color = Color.White.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        else -> {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(PlayerState.relatedSongs) { song ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { PlayerState.playTrack(song, PlayerState.relatedSongs) }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            url = song.thumbnail ?: "",
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artists.joinToString { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "$minutes min",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = it.roundToInt() },
                    valueRange = 5f..120f,
                    steps = 22,
                )
                OutlinedButton(
                    onClick = {
                        PlayerState.startSleepTimer(0, stopAfterCurrentSong = true, fadeOut = false)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("End of current song")
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { fadeOut = !fadeOut },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = fadeOut, onCheckedChange = { fadeOut = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Fade out audio", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                PlayerState.startSleepTimer(minutes, stopAfterCurrentSong = false, fadeOut = fadeOut)
                onDismiss()
            }) { Text("Start") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun formatSleepTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}


@Composable
fun MetrolistPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    isWide: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue =
            when {
                isPressed -> 0.92f
                isHovered -> 1.08f
                else -> 1f
            },
        animationSpec = spring(dampingRatio = 0.75f),
    )

    val width by animateDpAsState(if (isWide) 120.dp else 56.dp)
    val height = 48.dp
    val shapeRadius = 24.dp

    Surface(
        modifier =
            modifier
                .size(width = width, height = height)
                .scale(scale)
                .hoverable(interactionSource),
        shape = RoundedCornerShape(shapeRadius),
        color = if (isHovered) colorScheme.primaryContainer.copy(alpha = 0.9f) else colorScheme.primaryContainer,
        onClick = onClick,
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (scaleIn(animationSpec = tween(250, easing = EaseOutBack)) + fadeIn()).togetherWith(
                        scaleOut(animationSpec = tween(250, easing = EaseInBack)) + fadeOut(),
                    )
                },
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(if (isWide) 24.dp else 32.dp),
                    tint = colorScheme.onPrimaryContainer,
                )
            }
            if (isWide) {
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    targetState = if (isPlaying) "Pause" else "Play",
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()).togetherWith(
                            slideOutVertically { -it / 2 } + fadeOut(),
                        )
                    },
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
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
    isFocused: Boolean = false,
) {
    // Matching Android's inactive track color
    val inactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    val sliderColors =
        SliderDefaults.colors(
            activeTrackColor = color,
            thumbColor = color,
            inactiveTrackColor = inactiveTrackColor,
        )

    when (style) {
        SliderStyle.WAVY -> {
            WavySlider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                isPlaying = isPlaying,
                colors = sliderColors,
                modifier = modifier,
            )
        }

        SliderStyle.SQUIGGLY -> {
            SquigglySlider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                isPlaying = isPlaying,
                colors = sliderColors,
                modifier = modifier,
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
                        trackHeight = if (isFocused) 10.dp else 6.dp,
                    )
                },
                modifier = modifier.height(if (isFocused) 48.dp else 32.dp),
            )
        }

        else -> {
            // DEFAULT: vertical pill thumb with equal track thickness (matching Android BigSeekBar style)
            Box(
                modifier =
                    modifier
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
                                onDragCancel = { onValueChangeFinished() },
                            )
                        }.pointerInput(Unit) {
                            detectTapGestures { offset ->
                                onValueChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                                onValueChangeFinished()
                            }
                        },
                contentAlignment = Alignment.Center,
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
                            cap = StrokeCap.Round,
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
                            cap = StrokeCap.Round,
                        )
                    }

                    // Vertical pill thumb
                    drawLine(
                        color = color,
                        start = Offset(thumbX, cy - thumbHalfH),
                        end = Offset(thumbX, cy + thumbHalfH),
                        strokeWidth = thumbWidth,
                        cap = StrokeCap.Round,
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
    val playerPosition by PlayerState.player.currentPosition.collectAsState()
    val playerDuration by PlayerState.player.duration.collectAsState()

    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }

    // Real-time extrapolation: advance position at 60fps between player updates
    var extrapolatedProgress by remember { mutableStateOf(0f) }
    LaunchedEffect(playerPosition, playerDuration, PlayerState.isPlaying) {
        if (playerDuration <= 0L) {
            extrapolatedProgress = 0f
            return@LaunchedEffect
        }
        if (!PlayerState.isPlaying) {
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
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colorScheme.surfaceContainer),
    ) {
        val width = maxWidth
        val isWide = width > 900.dp
        val isNarrow = width < 650.dp

        Column(modifier = Modifier.fillMaxWidth()) {
            // Progress bar at top with time displays on either side
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Current position time
                Text(
                    formatTime(playerPosition),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp),
                )

                // Slider in the middle
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(4.dp),
                ) {
                    PlayerSlider(
                        value = displayProgress,
                        onValueChange = {
                            isDragging = true
                            dragValue = it
                        },
                        onValueChangeFinished = {
                            PlayerState.seekTo(dragValue)
                            isDragging = false
                        },
                        style = Settings.shared.sliderStyle,
                        isPlaying = PlayerState.isPlaying,
                        color = colorScheme.primary,
                        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                        isFocused = false,
                    )
                }

                // Duration time - right aligned
                Text(
                    formatTime(playerDuration),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(42.dp),
                )
            }

            val songInfo = @Composable {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.wrapContentWidth()) {
                    AsyncImage(
                        url = PlayerState.currentTrack?.thumbnail ?: "",
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                        extractColor = true,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.widthIn(max = 200.dp)) {
                        Text(
                            PlayerState.currentTrack?.title ?: "Not Playing",
                            style = if (isNarrow) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colorScheme.onSurface,
                        )
                        val artists = PlayerState.currentTrack?.artists ?: emptyList()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            artists.forEachIndexed { idx, artist ->
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier.clickable(
                                            enabled = artist.id != null,
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                        ) {
                                            artist.id?.let { ArtistState.fetchArtistData(it) }
                                        },
                                )
                                if (idx < artists.lastIndex) {
                                    Text(
                                        " / ",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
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
                        modifier = Modifier.height(40.dp),
                    ) {
                        // Heart button - only color changes when pressed
                        val isCurrentLiked = PlayerState.currentTrack?.let { PlayerState.isLiked(it.id) } == true
                        IconButton(
                            onClick = { PlayerState.currentTrack?.let { PlayerState.toggleLike(it) } },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                if (isCurrentLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isCurrentLiked) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Share button - only color changes when pressed
                        IconButton(
                            onClick = {
                                PlayerState.currentTrack?.let { track ->
                                    AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                                }
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "Share",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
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
                    targetValue =
                        if (isPlayPausePressed) {
                            2.2f
                        } else if (isBackPressed || isNextPressed) {
                            1.2f
                        } else {
                            1.8f
                        },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                )
                val backButtonWeight by animateFloatAsState(
                    targetValue =
                        if (isBackPressed) {
                            0.65f
                        } else if (isPlayPausePressed) {
                            0.35f
                        } else {
                            0.45f
                        },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                )
                val nextButtonWeight by animateFloatAsState(
                    targetValue =
                        if (isNextPressed) {
                            0.65f
                        } else if (isPlayPausePressed) {
                            0.35f
                        } else {
                            0.45f
                        },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                )

                Row(
                    modifier =
                        Modifier
                            .width(280.dp)
                            .wrapContentWidth(Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    // Previous button - weight animation
                    FilledTonalButton(
                        onClick = { PlayerState.skipPrevious() },
                        shape = RoundedCornerShape(28.dp),
                        interactionSource = backInteractionSource,
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentColor = colorScheme.onSurface,
                            ),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        modifier =
                            Modifier
                                .height(52.dp)
                                .weight(backButtonWeight),
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, null, modifier = Modifier.size(24.dp))
                    }

                    Spacer(Modifier.width(8.dp))

                    // Play/Pause - pill button with weight animation
                    val playButtonShape =
                        if (Settings.shared.useRoundedRectPlayButton) {
                            RoundedCornerShape(16.dp)
                        } else {
                            RoundedCornerShape(28.dp)
                        }

                    FilledTonalButton(
                        onClick = { PlayerState.togglePlay() },
                        shape = playButtonShape,
                        interactionSource = playPauseInteractionSource,
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary,
                            ),
                        contentPadding = PaddingValues(horizontal = 40.dp, vertical = 0.dp),
                        modifier =
                            Modifier
                                .height(56.dp)
                                .widthIn(min = 160.dp)
                                .weight(playPauseWeight),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (PlayerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                null,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (PlayerState.isPlaying) "Pause" else "Play",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // Next button - weight animation
                    FilledTonalButton(
                        onClick = { PlayerState.skipNext() },
                        shape = RoundedCornerShape(28.dp),
                        interactionSource = nextInteractionSource,
                        colors =
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = colorScheme.surfaceContainerHighest,
                                contentColor = colorScheme.onSurface,
                            ),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                        modifier =
                            Modifier
                                .height(52.dp)
                                .weight(nextButtonWeight),
                    ) {
                        Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(24.dp))
                    }
                }
            }

            // Fixed Layout: Left (Song Info), Middle (Controls), Right (Actions)
            Row(
                modifier = Modifier.fillMaxWidth().height(BottomPlayerHeight).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Section 1: Left - Song Info
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                    if (PlayerState.swapPlayerControls) playbackControls() else songInfo()
                }

                // Section 2: Middle - Playback Controls
                Box(
                    Modifier.wrapContentWidth().fillMaxHeight().padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (PlayerState.swapPlayerControls) songInfo() else playbackControls()
                }

                // Section 3: Right - Actions
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Volume control with functional slider (separate from group)
                        if (isWide) {
                            var isVolumeHovered by remember { mutableStateOf(false) }
                            Box(
                                modifier =
                                    Modifier
                                        .onPointerEvent(PointerEventType.Enter) { isVolumeHovered = true }
                                        .onPointerEvent(PointerEventType.Exit) { isVolumeHovered = false },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AnimatedVisibility(
                                        visible = isVolumeHovered,
                                        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                                        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
                                    ) {
                                        MetrolistVolumeSlider(
                                            value = PlayerState.volume,
                                            onValueChange = { PlayerState.setVolumeLevel(it) },
                                            modifier = Modifier.width(100.dp).padding(horizontal = 4.dp),
                                            accentColor = colorScheme.primary,
                                            showIconInside = false,
                                        )
                                    }
                                    // Volume icon button - only color changes when hovered
                                    IconButton(
                                        onClick = { },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            if (PlayerState.volume >
                                                0.66f
                                            ) {
                                                Icons.Default.VolumeUp
                                            } else if (PlayerState.volume >
                                                0.33f
                                            ) {
                                                Icons.Default.VolumeDown
                                            } else if (PlayerState.volume >
                                                0f
                                            ) {
                                                Icons.Default.VolumeMute
                                            } else {
                                                Icons.Default.VolumeOff
                                            },
                                            contentDescription = "Volume",
                                            tint = if (isVolumeHovered) colorScheme.primary else colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }

                            // Miniplayer toggle button - add after volume
                            IconButton(
                                onClick = { PlayerState.showMiniplayer = !PlayerState.showMiniplayer },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    if (PlayerState.showMiniplayer) Icons.Filled.PictureInPicture else Icons.Outlined.PictureInPicture,
                                    contentDescription = if (PlayerState.showMiniplayer) "Close Miniplayer" else "Open Miniplayer",
                                    tint = if (PlayerState.showMiniplayer) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Main action buttons (like Android) - no backgrounds, only color changes
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(40.dp),
                        ) {
                            // Lyrics button - only color changes when pressed
                            val isLyricsOpen = UiState.showLyricsDrawer
                            IconButton(
                                onClick = {
                                    if (UiState.showLyricsDrawer) {
                                        UiState.showLyricsDrawer = false
                                    } else {
                                        UiState.showPersistentPlayerDrawer = false
                                        UiState.showLyricsDrawer = true
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.FormatAlignCenter,
                                    contentDescription = "Lyrics",
                                    tint = if (isLyricsOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            // Queue button - only color changes when pressed
                            val isQueueOpen = UiState.showPersistentPlayerDrawer
                            IconButton(
                                onClick = {
                                    if (UiState.showPersistentPlayerDrawer) {
                                        UiState.showPersistentPlayerDrawer = false
                                    } else {
                                        UiState.showLyricsDrawer = false
                                        UiState.showPersistentPlayerDrawer = true
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.QueueMusic,
                                    contentDescription = "Queue",
                                    tint = if (isQueueOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            if (!isNarrow) {
                                // Repeat button - only color changes when pressed
                                IconButton(
                                    onClick = {
                                        PlayerState.repeatMode = RepeatMode.entries[(PlayerState.repeatMode.ordinal + 1) % 3]
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        when (PlayerState.repeatMode) {
                                            RepeatMode.OFF -> Icons.Outlined.Repeat
                                            RepeatMode.ALL -> Icons.Outlined.Repeat
                                            RepeatMode.ONE -> Icons.Outlined.RepeatOne
                                        },
                                        contentDescription = "Repeat",
                                        tint =
                                            if (PlayerState.repeatMode !=
                                                RepeatMode.OFF
                                            ) {
                                                colorScheme.primary
                                            } else {
                                                colorScheme.onSurfaceVariant
                                            },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                // Shuffle button - only color changes when pressed
                                IconButton(
                                    onClick = { PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (PlayerState.shuffleEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // Fullscreen toggle button (separate) - only color changes when pressed
                        IconButton(
                            onClick = { PlayerState.isExpanded = !PlayerState.isExpanded },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                if (PlayerState.isExpanded) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                contentDescription = if (PlayerState.isExpanded) "Exit fullscreen" else "Fullscreen",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Three dot menu button (separate) - only color changes when pressed
                        IconButton(
                            onClick = { showPlayerMenu = !showPlayerMenu },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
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
                PlayerState.currentTrack?.let { song ->
                    PlayerState.showAddToPlaylistSong = song
                    PlayerState.fetchUserPlaylists()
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
            },
        )
    }

    // Sleep Timer Dialog
    if (showSleepDialog) {
        SleepTimerDialog(onDismiss = { showSleepDialog = false })
    }

    // Media Details Dialog
    if (showDetailsDialog) {
        MediaDetailsDialog(
            song = PlayerState.currentTrack,
            onDismiss = { showDetailsDialog = false },
        )
    }
}

@Composable
private fun MediaDetailsDialog(
    song: SongItem?,
    onDismiss: () -> Unit,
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
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.width(100.dp))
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
                            DetailRow("Duration", "$minutes:${seconds.toString().padStart(2, '0')}")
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
                            if (song.libraryAddToken != null || song.libraryRemoveToken != null) "Yes" else "No",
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(2f),
            textAlign = TextAlign.End,
        )
    }
}

/**
 * Format milliseconds to mm:ss format
 */
fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
