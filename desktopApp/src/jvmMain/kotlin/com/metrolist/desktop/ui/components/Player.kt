/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInBack
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.constants.BottomPlayerHeight
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.layouts.LayoutConstants
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.basic_information
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.detail_add_token
import com.metrolist.shared.generated.resources.detail_album
import com.metrolist.shared.generated.resources.detail_artist
import com.metrolist.shared.generated.resources.detail_available
import com.metrolist.shared.generated.resources.detail_content
import com.metrolist.shared.generated.resources.detail_duration
import com.metrolist.shared.generated.resources.detail_endpoint_params
import com.metrolist.shared.generated.resources.detail_explicit
import com.metrolist.shared.generated.resources.detail_in_library
import com.metrolist.shared.generated.resources.detail_none
import com.metrolist.shared.generated.resources.detail_remove_token
import com.metrolist.shared.generated.resources.detail_thumbnail_url
import com.metrolist.shared.generated.resources.detail_title
import com.metrolist.shared.generated.resources.detail_video_id
import com.metrolist.shared.generated.resources.fade_out_audio
import com.metrolist.shared.generated.resources.library_status
import com.metrolist.shared.generated.resources.loading_details
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_menu
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.media_details
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.no
import com.metrolist.shared.generated.resources.no_lyrics_for_this_track
import com.metrolist.shared.generated.resources.no_media_information_available
import com.metrolist.shared.generated.resources.no_recommendations
import com.metrolist.shared.generated.resources.not_playing
import com.metrolist.shared.generated.resources.offset_ms
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.play_pause
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.recommended
import com.metrolist.shared.generated.resources.remove_from_queue
import com.metrolist.shared.generated.resources.removed_from_queue
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.sleep_timer_end_of_song
import com.metrolist.shared.generated.resources.sleep_timer_minutes
import com.metrolist.shared.generated.resources.start
import com.metrolist.shared.generated.resources.technical_information
import com.metrolist.shared.generated.resources.undo
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.generated.resources.yes
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun PersistentPlayerDrawer(
    colorScheme: ColorScheme,
    availableWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val widthClass = currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp
    val preferredWidth =
        if (widthClass < 600) {
            300.dp
        } else if (widthClass < 960) {
            320.dp
        } else {
            400.dp
        }
    val lyricsRequested = UiState.showLyricsDrawer && PlayerState.currentTrack != null
    val canShareSupportingSpace = availableWidth >= LayoutConstants.MinimumSupportingPaneWidth * 2
    val targetDrawerWidth =
        if (availableWidth < LayoutConstants.MinimumSupportingPaneWidth) {
            300.dp
        } else {
            minOf(preferredWidth, if (lyricsRequested && canShareSupportingSpace) availableWidth / 2 else availableWidth)
        }
    val animatedDrawerWidth by animateDpAsState(
        targetValue = targetDrawerWidth,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "queueDrawerWidth",
    )
    val drawerOpen =
        UiState.showPersistentPlayerDrawer &&
            PlayerState.currentTrack != null &&
            (!lyricsRequested || canShareSupportingSpace || availableWidth < LayoutConstants.MinimumSupportingPaneWidth)

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.fillMaxHeight(),
        enter =
            expandHorizontally(
                expandFrom = Alignment.End,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
            ) +
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                ) + fadeIn(animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)),
        exit =
            shrinkHorizontally(
                shrinkTowards = Alignment.End,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
            ) +
                slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                ) + fadeOut(animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f)),
    ) {
        Surface(
            modifier =
                Modifier
                    .width(animatedDrawerWidth)
                    .fillMaxHeight(),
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
                        stringResource(Res.string.queue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = { UiState.showPersistentPlayerDrawer = false },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.close),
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
    availableWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val widthClass = currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp
    val preferredWidth =
        if (widthClass < 600) {
            300.dp
        } else if (widthClass < 960) {
            320.dp
        } else {
            420.dp
        }
    val queueRequested = UiState.showPersistentPlayerDrawer && PlayerState.currentTrack != null
    val canShareSupportingSpace = availableWidth >= LayoutConstants.MinimumSupportingPaneWidth * 2
    val targetDrawerWidth =
        if (availableWidth < LayoutConstants.MinimumSupportingPaneWidth) {
            300.dp
        } else {
            minOf(preferredWidth, if (queueRequested && canShareSupportingSpace) availableWidth / 2 else availableWidth)
        }
    val animatedDrawerWidth by animateDpAsState(
        targetValue = targetDrawerWidth,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "lyricsDrawerWidth",
    )
    val drawerOpen =
        UiState.showLyricsDrawer &&
            PlayerState.currentTrack != null

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.fillMaxHeight(),
        enter =
            expandHorizontally(
                expandFrom = Alignment.End,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
            ) +
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                ) + fadeIn(animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)),
        exit =
            shrinkHorizontally(
                shrinkTowards = Alignment.End,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
            ) +
                slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                ) + fadeOut(animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f)),
    ) {
        Surface(
            modifier =
                Modifier
                    .width(animatedDrawerWidth)
                    .fillMaxHeight(),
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
                        stringResource(Res.string.lyrics),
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
                                    MetrolistIcons.Outlined.MoreVert,
                                    contentDescription = stringResource(Res.string.lyrics_menu),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorScheme.onSurfaceVariant,
                                )
                            }
                            LyricsActionsMenuCard(
                                expanded = showLyricsMenu,
                                colorScheme = colorScheme,
                                onDismiss = { showLyricsMenu = false },
                            )
                        }
                        IconButton(
                            onClick = {
                                showLyricsMenu = false
                                UiState.showLyricsDrawer = false
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = stringResource(Res.string.close),
                                modifier = Modifier.size(20.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    val lyricsRaw = LyricsState.currentLyrics ?: ""
                    val playerPos by PlayerState.playbackPosition.collectAsState(0L)
                    val lyricsDoc = remember(lyricsRaw) { LyricsUtils.parseMlxDocument(lyricsRaw) }
                    val enrichedLyrics = LyricsState.currentLyricsEntries
                    val lyrics =
                        remember(lyricsDoc, enrichedLyrics) {
                            enrichedLyrics.ifEmpty {
                                lyricsDoc?.lines
                                    ?: LyricsUtils.parseLyrics(lyricsRaw)
                            }
                        }
                    var isSelectionMode by remember { mutableStateOf(false) }
                    val selectedIndices = remember { mutableStateListOf<Int>() }

                    val lyricsProvidedByFmt = stringResource(Res.string.lyrics_provided_by)
                    LyricsView(
                        noLyricsText = stringResource(Res.string.no_lyrics_for_this_track),
                        autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
                        lyricsProvidedBy = { provider -> String.format(lyricsProvidedByFmt, provider) },
                        lyrics = lyrics,
                        agents = lyricsDoc?.agents ?: LyricsState.currentLyricsAgents,
                        provider =
                            if (isLocalLyricsProvider(LyricsState.currentLyricsProvider)) {
                                stringResource(Res.string.local)
                            } else {
                                LyricsState.currentLyricsProvider
                            },
                        currentPosition = playerPos,
                        timingOffsetMs = LyricsState.currentLyricsOffsetMs,
                        isPlaying = PlayerState.isPlaying,
                        onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.seekToPosition(pos) },
                        isLoading = LyricsState.isLyricsLoading,
                        onLyricsClosed = { SkiaCacheCleaner.schedulePurge() },
                        songId = PlayerState.currentTrack?.id,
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
                        textColor = if (Settings.shared.getCurrentThemeIsDark()) Color.White else Color.Black,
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
fun QueueContent(colorScheme: ColorScheme) {
    val queueItems by PlayerState.queue.items.collectAsState()
    val currentIndex by PlayerState.queue.currentIndex.collectAsState()
    val upNext =
        if (currentIndex >= 0 && currentIndex < queueItems.size) queueItems.drop(currentIndex + 1) else emptyList()
    var pendingRemoval by remember { mutableStateOf<com.metrolist.shared.playback.QueueRemoval?>(null) }

    LaunchedEffect(pendingRemoval) {
        val removal = pendingRemoval ?: return@LaunchedEffect
        delay(5_000.milliseconds)
        if (pendingRemoval == removal) pendingRemoval = null
    }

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
        pendingRemoval?.let { removal ->
            item(key = "queue_undo") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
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
        }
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
                    onClick = { PlayerState.playTrack(song, queueItems) },
                    onRemove = {
                        pendingRemoval = PlayerState.removeQueueItems(setOf(currentIndex + index + 1))
                    },
                )
            }

            item { Spacer(Modifier.height(24.dp)) }
        }

        // Recommended section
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
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.width(100.dp))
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
                            stringResource(Res.string.no_recommendations),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            else -> {
                itemsIndexed(PlayerState.relatedSongs, key = { _, song -> "rec_${song.id}" }) { _, song ->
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
internal fun QueueListItem(
    song: SongItem,
    colorScheme: ColorScheme,
    index: Int?,
    isActive: Boolean,
    showAddIcon: Boolean = false,
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val contextMenu = rememberCursorContextMenuState()

    val backgroundColor =
        if (isActive) {
            colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            Color.Transparent
        }

    Box(Modifier.cursorContextMenu(contextMenu)) {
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
                            MetrolistIcons.Default.Add,
                            contentDescription = stringResource(Res.string.add_to_queue),
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Thumbnail
                AsyncImage(
                    url = song.previewThumbnailUrl ?: "",
                    modifier =
                        Modifier
                            .songThumbSize(song, 48.dp)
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
                            modifier = Modifier.weight(1f, fill = false).basicMarquee(),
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
                            modifier = Modifier.weight(1f, fill = false).basicMarquee(),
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

                onRemove?.let { remove ->
                    IconButton(onClick = remove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            MetrolistIcons.Outlined.Delete,
                            contentDescription = stringResource(Res.string.remove_from_queue),
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // More options - now functional
                IconButton(
                    onClick = contextMenu::open,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.MoreVert,
                        contentDescription = stringResource(Res.string.more_options),
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Context menu for queue song
        SongContextMenu(
            song = song,
            expanded = contextMenu.expanded,
            offset = contextMenu.offset,
            onRemoveFromPlaylist = onRemove,
            removeLabel = stringResource(Res.string.remove_from_queue),
            onDismiss = contextMenu::dismiss,
        )
    }
}

internal fun formatQueueTime(durationSec: Long): String {
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

@Composable
private fun SleepTimerDialog(onDismiss: () -> Unit) {
    var minutes by remember { mutableIntStateOf(30) }
    var fadeOut by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(MetrolistIcons.Outlined.Bedtime, null) },
        title = { Text(stringResource(Res.string.sleep_timer)) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(Res.string.sleep_timer_minutes, minutes),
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
                    Text(stringResource(Res.string.sleep_timer_end_of_song))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { fadeOut = !fadeOut },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = fadeOut, onCheckedChange = { fadeOut = it })
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.fade_out_audio), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                PlayerState.startSleepTimer(minutes, stopAfterCurrentSong = false, fadeOut = fadeOut)
                onDismiss()
            }) { Text(stringResource(Res.string.start)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        },
    )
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
                    imageVector = if (playing) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(if (isWide) 24.dp else 32.dp),
                    tint = colorScheme.onPrimaryContainer,
                )
            }
            if (isWide) {
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    targetState = if (isPlaying) stringResource(Res.string.pause) else stringResource(Res.string.play),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    bufferedValue: Float = 0f,
) {
    val trackThickness =
        Settings.shared.sliderTrackThicknessDp
            .coerceIn(2f, 10f)
            .dp
    val sliderColors =
        SliderDefaults.colors(
            activeTrackColor = color,
            thumbColor = color,
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
        )
    when (style) {
        SliderStyle.WAVY,
        SliderStyle.LINEAR_WAVY,
        -> {
            WavySlider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                isPlaying = isPlaying,
                colors = sliderColors,
                strokeWidth = trackThickness,
                bufferedFraction = bufferedValue,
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
                strokeWidth = trackThickness,
                bufferedFraction = bufferedValue,
                modifier = modifier,
            )
        }

        SliderStyle.SLIM,
        SliderStyle.LINEAR,
        -> {
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = sliderColors,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                        trackHeight = trackThickness,
                        bufferedFraction = bufferedValue,
                    )
                },
                modifier = modifier,
            )
        }

        SliderStyle.DEFAULT -> {
            val defaultSliderColors =
                SliderDefaults.colors(
                    activeTrackColor = color,
                    thumbColor = color,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = defaultSliderColors,
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = defaultSliderColors,
                        trackHeight = trackThickness,
                        bufferedFraction = bufferedValue,
                    )
                },
                modifier = modifier,
            )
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
fun StandardBottomPlayer(
    colorScheme: ColorScheme,
    toggleWindowFullscreen: () -> Unit,
) {
    val playerPosition by PlayerState.playbackPosition.collectAsState()
    val playerBufferedPosition by PlayerState.playbackBufferedPosition.collectAsState()
    val playerDuration by PlayerState.playbackDuration.collectAsState()
    val castState by PlayerState.castManager.state.collectAsState()
    val isPlaying = PlayerState.isPlaying
    val currentSongId = PlayerState.currentTrack?.id

    val smoothPosition = rememberSmoothLyricsPosition(playerPosition, isPlaying, currentSongId)
    val progress = if (playerDuration > 0L) smoothPosition.toFloat() / playerDuration.toFloat() else 0f
    val bufferedProgress = if (playerDuration > 0L) (playerBufferedPosition.toFloat() / playerDuration.toFloat()).coerceIn(0f, 1f) else 0f

    var isDragging by remember { mutableStateOf(false) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var dragStartPosMs by remember { mutableLongStateOf(-1L) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    val playerMenu = rememberCursorContextMenuState()
    var showSleepDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            kotlinx.coroutines.delay(1200)
            pendingSeekTargetMs = null
        }
    }

    LaunchedEffect(playerPosition) {
        if (isDragging) return@LaunchedEffect
        val targetMs = pendingSeekTargetMs
        if (targetMs != null) {
            if (playerPosition != dragStartPosMs && kotlin.math.abs(playerPosition - targetMs) < 2000L) {
                pendingSeekTargetMs = null
            }
        }
    }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .cursorContextMenu(playerMenu)
                .background(colorScheme.surfaceContainer),
    ) {
        val width = maxWidth

        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            ) {
                val displayPosition =
                    if (isDragging || pendingSeekTargetMs != null) {
                        (sliderValue * playerDuration).toLong()
                    } else {
                        smoothPosition
                    }
                PlayerSlider(
                    value = if (isDragging || pendingSeekTargetMs != null) sliderValue else progress,
                    onValueChange = {
                        if (!isDragging) {
                            isDragging = true
                            dragStartPosMs = playerPosition
                        }
                        pendingSeekTargetMs = null
                        sliderValue = it
                    },
                    onValueChangeFinished = {
                        val targetMs = (sliderValue * playerDuration).toLong()
                        PlayerState.seekTo(sliderValue)
                        isDragging = false
                        pendingSeekTargetMs = targetMs
                    },
                    style = Settings.shared.sliderStyle,
                    isPlaying = PlayerState.isPlaying,
                    color = colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                    isFocused = false,
                    bufferedValue = bufferedProgress,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        formatTime(displayPosition),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    Text(
                        formatTime(playerDuration),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Build artists list
            val artists = PlayerState.currentTrack?.artists ?: emptyList()
            val isLiked = PlayerState.currentTrack?.let { PlayerState.isLiked(it.id) } == true

            // Adaptive breakpoints
            val isCompact = width < 600.dp
            val isMedium = width >= 600.dp && width < 960.dp
            val isExpanded = width >= 960.dp && width < 1280.dp
            val isLargeOrExtraLarge = width >= 1280.dp
            val isWide = isExpanded || isLargeOrExtraLarge

            val showAllActions = isWide
            val showLikeShare = isWide
            val showTimeLabels = isLargeOrExtraLarge
            val controlsButtonHeight =
                if (isCompact) {
                    40.dp
                } else if (isMedium) {
                    44.dp
                } else {
                    52.dp
                }

            if (isCompact) {
                // COMPACT MOBILE-LIKE LAYOUT: 2 columns
                Row(
                    modifier = Modifier.fillMaxWidth().height(BottomPlayerHeight).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // LEFT: Song Info
                    Row(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            url = PlayerState.currentArtworkUrl ?: "",
                            modifier =
                                Modifier
                                    .songThumbSize(PlayerState.currentTrack, 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                    ) { PlayerState.enterExpanded() },
                            extractColor = true,
                            contentScale = if (Settings.shared.cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                        )
                        Spacer(Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                PlayerState.currentTrack?.title ?: stringResource(Res.string.not_playing),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = colorScheme.onSurface,
                                modifier =
                                    Modifier
                                        .basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            initialDelayMillis = 10000,
                                            velocity = 30.dp,
                                        ).clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                        ) { PlayerState.enterExpanded() },
                            )

                            Row(
                                modifier =
                                    Modifier.basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        initialDelayMillis = 10000,
                                        velocity = 30.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (PlayerState.currentTrack?.isExplicit == true) {
                                    ExplicitBadge()
                                    Spacer(Modifier.width(4.dp))
                                }
                                artists.forEachIndexed { idx, artist ->
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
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
                                            ", ",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    // RIGHT: Like/Share, Play/Pause and Three dots
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        PlayerLikeShareButtons(
                            isLiked = isLiked,
                            onLikeClick = { PlayerState.currentTrack?.let { PlayerState.toggleLike(it) } },
                            onShareClick = {
                                PlayerState.currentTrack?.let { track ->
                                    AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                                }
                            },
                            groupHeight = 36.dp,
                            iconSize = 18.dp,
                        )

                        Spacer(Modifier.width(8.dp))

                        // Play/Pause button
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primaryContainer,
                            modifier = Modifier.size(36.dp),
                        ) {
                            IconButton(
                                onClick = { PlayerState.togglePlay() },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Icon(
                                    if (PlayerState.isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                                    contentDescription = stringResource(Res.string.play_pause),
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        // Three dots menu
                        Box {
                            val arrowRotation by animateFloatAsState(
                                targetValue = if (playerMenu.expanded) 180f else 0f,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            )
                            val containerColor by animateColorAsState(
                                targetValue = if (playerMenu.expanded) colorScheme.primaryContainer else colorScheme.secondaryContainer,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            )
                            val iconColor by animateColorAsState(
                                targetValue = if (playerMenu.expanded) colorScheme.onPrimaryContainer else colorScheme.onSecondaryContainer,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            )

                            Surface(
                                shape = CircleShape,
                                color = containerColor,
                                modifier = Modifier.size(36.dp),
                            ) {
                                IconButton(
                                    onClick = playerMenu::openAnchored,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.KeyboardArrowUp,
                                        contentDescription = stringResource(Res.string.more),
                                        tint = iconColor,
                                        modifier =
                                            Modifier
                                                .size(20.dp)
                                                .graphicsLayer { rotationZ = arrowRotation },
                                    )
                                }
                            }

                            PlayerMenuPanel(
                                expanded = playerMenu.expanded,
                                offset = playerMenu.offset,
                                anchorOffset = DpOffset((-6).dp, -(BottomPlayerHeight - 16.dp)),
                                animated = true,
                                onDismiss = playerMenu::dismiss,
                                onShowAddToPlaylistDialog = {
                                    playerMenu.dismiss()
                                    PlayerState.currentTrack?.let { song ->
                                        PlayerState.showAddToPlaylistSong = song
                                        PlayerState.fetchUserPlaylists()
                                    }
                                },
                                onShowDetailsDialog = {
                                    playerMenu.dismiss()
                                    showDetailsDialog = true
                                },
                                onShowSleepTimerDialog = {
                                    playerMenu.dismiss()
                                    showSleepDialog = true
                                },
                            )
                        }
                    }
                }
            } else {
                val swapControls = PlayerState.swapPlayerControls
                val horizontalPadding = if (isWide) 24.dp else 16.dp
                val sectionGap = if (isWide) 16.dp else 8.dp

                // STANDARD THREE COLUMN LAYOUT
                Row(
                    modifier = Modifier.fillMaxWidth().height(BottomPlayerHeight).padding(horizontal = horizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val songInfoSection: @Composable (Modifier, Boolean) -> Unit = { sectionModifier, isCentered ->
                        Row(
                            modifier = sectionModifier.fillMaxHeight(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (isCentered) Arrangement.Center else Arrangement.Start,
                        ) {
                            AsyncImage(
                                url = PlayerState.currentArtworkUrl ?: "",
                                modifier =
                                    Modifier
                                        .songThumbSize(PlayerState.currentTrack, 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                        ) { PlayerState.enterExpanded() },
                                extractColor = true,
                                contentScale = if (Settings.shared.cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                            )
                            Spacer(Modifier.width(8.dp))

                            // Title and artists - weight(1f, fill = false) bounds width so marquee activates smoothly
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    PlayerState.currentTrack?.title ?: stringResource(Res.string.not_playing),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    color = colorScheme.onSurface,
                                    modifier =
                                        Modifier
                                            .basicMarquee(
                                                iterations = Int.MAX_VALUE,
                                                initialDelayMillis = 10000,
                                                velocity = 30.dp,
                                            ).clickable(
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() },
                                            ) { PlayerState.enterExpanded() },
                                )

                                Row(
                                    modifier =
                                        Modifier.basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            initialDelayMillis = 10000,
                                            velocity = 30.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (PlayerState.currentTrack?.isExplicit == true) {
                                        ExplicitBadge()
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    artists.forEachIndexed { idx, artist ->
                                        Text(
                                            text = artist.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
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
                                                ", ",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            if (showLikeShare) {
                                Spacer(Modifier.width(12.dp))

                                // LikeShare - vertically centered alongside title AND artists
                                PlayerLikeShareButtons(
                                    isLiked = isLiked,
                                    onLikeClick = { PlayerState.currentTrack?.let { PlayerState.toggleLike(it) } },
                                    onShareClick = {
                                        PlayerState.currentTrack?.let { track ->
                                            AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                                        }
                                    },
                                    groupHeight = 36.dp,
                                    iconSize = 18.dp,
                                )
                            }

                            if (!isCentered && width >= 1100.dp) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    ActiveLyricsLine(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        textColor = colorScheme.onSurface,
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }

                    val controlsSection: @Composable (Modifier) -> Unit = { sectionModifier ->
                        Row(
                            modifier = sectionModifier.fillMaxHeight(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (swapControls) Arrangement.Start else Arrangement.Center,
                        ) {
                            PlayerPrimaryControls(
                                isPlaying = PlayerState.isPlaying,
                                playText = stringResource(Res.string.play),
                                pauseText = stringResource(Res.string.pause),
                                onSkipPrevious = { PlayerState.skipPrevious() },
                                onTogglePlay = { PlayerState.togglePlay() },
                                onSkipNext = { PlayerState.skipNext() },
                                modifier =
                                    Modifier.widthIn(
                                        max =
                                            when {
                                                isMedium -> 220.dp
                                                else -> 280.dp
                                            },
                                    ),
                                buttonHeight = controlsButtonHeight,
                                showLabels = showTimeLabels,
                                useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                            )
                        }
                    }

                    val songInfoWeight =
                        when {
                            isMedium -> 1.2f
                            else -> 1f
                        }
                    val controlsWeight =
                        when {
                            isMedium -> 1.1f
                            else -> 1f
                        }
                    val actionsWeight = 1f

                    if (swapControls) {
                        controlsSection(Modifier.weight(controlsWeight))
                        Spacer(Modifier.width(sectionGap))
                        songInfoSection(Modifier.weight(songInfoWeight), true)
                        Spacer(Modifier.width(sectionGap))
                    } else {
                        songInfoSection(Modifier.weight(songInfoWeight), false)
                        Spacer(Modifier.width(sectionGap))
                        controlsSection(Modifier.weight(controlsWeight))
                        Spacer(Modifier.width(sectionGap))
                    }

                    // RIGHT: Actions (balanced weight to center controls)
                    Row(
                        modifier = Modifier.weight(actionsWeight).fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        PlayerConnectedButtonGroup(
                            onQueueClick = {
                                UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
                            },
                            onLyricsClick = {
                                LyricsState.toggleLyricsDrawer()
                            },
                            isLyricsActive = UiState.showLyricsDrawer,
                            isQueueActive = UiState.showPersistentPlayerDrawer,
                            modifier = Modifier.weight(1f, fill = false),
                            compact = true,
                            volume = PlayerState.volume,
                            onVolumeChange = { PlayerState.setVolumeLevel(it) },
                            onMiniplayerClick = { PlayerState.showMiniplayer = !PlayerState.showMiniplayer },
                            showMiniplayer = PlayerState.showMiniplayer,
                            onFullscreenClick = toggleWindowFullscreen,
                            isFullscreen = PlayerState.isFullscreen,
                            onShuffleClick = { PlayerState.toggleShuffle() },
                            isShuffled = PlayerState.shuffleEnabled,
                            onRepeatClick = {
                                PlayerState.repeatMode = RepeatMode.entries[(PlayerState.repeatMode.ordinal + 1) % 3]
                            },
                            repeatMode = PlayerState.repeatMode,
                            onVideoClick =
                                if (shouldShowVideoButton()) {
                                    { PlayerState.requestVideoMode() }
                                } else {
                                    null
                                },
                            isVideoActive = UiState.showVideoViewer,
                            onCastClick = { showCastDialog = true },
                            isCasting = castState.isConnected,
                        )

                        Spacer(Modifier.width(8.dp))

                        // Three dot meatballs menu (always visible, 36.dp matching connected buttons height)
                        Box(modifier = Modifier.requiredSize(36.dp)) {
                            val arrowRotation by animateFloatAsState(
                                targetValue = if (playerMenu.expanded) 180f else 0f,
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            )
                            val containerColor by animateColorAsState(
                                targetValue =
                                    if (playerMenu.expanded) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            )
                            val iconColor by animateColorAsState(
                                targetValue =
                                    if (playerMenu.expanded) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                            )

                            Surface(
                                shape = CircleShape,
                                color = containerColor,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                IconButton(
                                    onClick = playerMenu::openAnchored,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.KeyboardArrowUp,
                                        contentDescription = stringResource(Res.string.more),
                                        tint = iconColor,
                                        modifier =
                                            Modifier
                                                .size(20.dp)
                                                .graphicsLayer { rotationZ = arrowRotation },
                                    )
                                }
                            }

                            // Player Menu Panel
                            PlayerMenuPanel(
                                expanded = playerMenu.expanded,
                                offset = playerMenu.offset,
                                anchorOffset = DpOffset((-6).dp, -(BottomPlayerHeight - 16.dp)),
                                animated = true,
                                onDismiss = playerMenu::dismiss,
                                onShowAddToPlaylistDialog = {
                                    playerMenu.dismiss()
                                    PlayerState.currentTrack?.let { song ->
                                        PlayerState.showAddToPlaylistSong = song
                                        PlayerState.fetchUserPlaylists()
                                    }
                                },
                                onShowDetailsDialog = {
                                    playerMenu.dismiss()
                                    showDetailsDialog = true
                                },
                                onShowSleepTimerDialog = {
                                    playerMenu.dismiss()
                                    showSleepDialog = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCastDialog) {
        DesktopCastDialog(onDismiss = { showCastDialog = false })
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

internal fun shouldShowVideoButton(): Boolean {
    val track = PlayerState.currentTrack
    if (PlayerState.isListenTogetherGuest()) return false
    if (Settings.shared.hideVideoSongs) return false
    if (track == null) return false
    if (track.isPodcast) return false
    if (track.id.startsWith("local_")) return false
    val alreadyVideo = isVideoType(track.musicVideoType)
    if (alreadyVideo) return true
    return Settings.shared.enableMusicVideos
}

@Composable
private fun MediaDetailsDialog(
    song: SongItem?,
    onDismiss: () -> Unit,
) {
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
                stringResource(Res.string.media_details),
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
                        Text(stringResource(Res.string.loading_details))
                    }
                } else if (song != null) {
                    // Basic Information
                    DetailSection(stringResource(Res.string.basic_information)) {
                        DetailRow(stringResource(Res.string.detail_title), song.title)
                        DetailRow(stringResource(Res.string.detail_artist), song.artists.joinToString(", ") { it.name })
                        song.album?.let { album ->
                            DetailRow(stringResource(Res.string.detail_album), album.name)
                        }
                        song.duration?.let { duration ->
                            val minutes = duration / 60
                            val seconds = duration % 60
                            DetailRow(stringResource(Res.string.detail_duration), "$minutes:${seconds.toString().padStart(2, '0')}")
                        }
                        DetailRow(stringResource(Res.string.detail_video_id), song.id)
                        if (song.isExplicit) {
                            DetailRow(stringResource(Res.string.detail_content), stringResource(Res.string.detail_explicit))
                        }
                    }

                    // Library Status
                    DetailSection(stringResource(Res.string.library_status)) {
                        DetailRow(
                            stringResource(Res.string.detail_in_library),
                            if (song.libraryAddToken != null ||
                                song.libraryRemoveToken != null
                            ) {
                                stringResource(Res.string.yes)
                            } else {
                                stringResource(Res.string.no)
                            },
                        )
                        if (song.libraryAddToken != null) {
                            DetailRow(stringResource(Res.string.detail_add_token), stringResource(Res.string.detail_available))
                        }
                        if (song.libraryRemoveToken != null) {
                            DetailRow(stringResource(Res.string.detail_remove_token), stringResource(Res.string.detail_available))
                        }
                    }

                    // Technical Information
                    DetailSection(stringResource(Res.string.technical_information)) {
                        song.endpointParams?.let { params ->
                            DetailRow(
                                stringResource(Res.string.detail_endpoint_params),
                                if (params.isNotEmpty()) {
                                    stringResource(
                                        Res.string.detail_available,
                                    )
                                } else {
                                    stringResource(Res.string.detail_none)
                                },
                            )
                        }
                        song.thumbnail?.let { thumbnail ->
                            DetailRow(stringResource(Res.string.detail_thumbnail_url), thumbnail)
                        }
                    }
                } else {
                    Text(
                        stringResource(Res.string.no_media_information_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.close))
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
