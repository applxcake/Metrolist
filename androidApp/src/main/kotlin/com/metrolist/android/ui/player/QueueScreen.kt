/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.QueueMenu
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

sealed class QueueEvent {
    data class PlayTrack(
        val index: Int,
    ) : QueueEvent()

    data class OpenTrackMenu(
        val index: Int,
    ) : QueueEvent()

    data class SelectTrack(
        val index: Int,
    ) : QueueEvent()

    data class DeselectTrack(
        val index: Int,
    ) : QueueEvent()

    data class ReorderTrack(
        val fromIndex: Int,
        val toIndex: Int,
    ) : QueueEvent()

    data object ClearSelection : QueueEvent()

    data object DeleteSelected : QueueEvent()

    data object DownloadSelected : QueueEvent()

    data object LikeSelected : QueueEvent()

    data object ToggleShuffle : QueueEvent()

    data object CycleRepeat : QueueEvent()

    data object ToggleSleepTimer : QueueEvent()

    data object TogglePlayPause : QueueEvent()

    data object Previous : QueueEvent()

    data object Next : QueueEvent()

    data object ToggleQueueLock : QueueEvent()

    data object CommitReorder : QueueEvent()

    data object CollapseToolbar : QueueEvent()

    data object Dismiss : QueueEvent()
}

data class QueueTrack(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val duration: String,
    val isExplicit: Boolean,
    val isLiked: Boolean,
    val isSaved: Boolean,
    val isActive: Boolean,
    val isPlaying: Boolean,
    val sourceTitle: String? = null,
    val uniqueKey: String = id,
)

data class NowPlaying(
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val isExplicit: Boolean,
    val isPlaying: Boolean,
)

data class PlaylistInfo(
    val name: String,
    val trackCount: Int,
    val totalDuration: String,
)

data class QueueScreenState(
    val nowPlaying: NowPlaying? = null,
    val playlist: PlaylistInfo? = null,
    val tracks: List<QueueTrack> = emptyList(),
    val showSuggestions: Boolean = false,
    val suggestedTracks: List<QueueTrack> = emptyList(),
    val isShuffleOn: Boolean = false,
    val repeatMode: Int = 0,
    val toolbarExpanded: Boolean = false,
    val isQueueLoading: Boolean = false,
    val showSleepTimer: Boolean = false,
    val isQueueLocked: Boolean = true,
    val selectedIndices: Set<Int> = emptySet(),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QueueScreen(
    state: QueueScreenState,
    onEvent: (QueueEvent) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    nestedScrollConnection: NestedScrollConnection? = null,
    backHandlerEnabled: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val lazyListState = rememberLazyListState()
    val isAtEnd by remember {
        derivedStateOf {
            val lastVisible = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()
            lastVisible != null && lastVisible.index >= state.tracks.size + 1 // +1 for headers
        }
    }

    var showSuggestions by remember { mutableStateOf(false) }

    LaunchedEffect(isAtEnd) {
        if (isAtEnd) {
            delay(150.milliseconds)
            showSuggestions = true
        } else {
            showSuggestions = false
        }
    }

    val hasSelection = state.selectedIndices.isNotEmpty()
    val isUnlocked = !state.isQueueLocked

    if (backHandlerEnabled) {
        BackHandler {
            if (hasSelection) {
                onEvent(QueueEvent.ClearSelection)
            } else if (state.toolbarExpanded) {
                onEvent(QueueEvent.CollapseToolbar)
            } else {
                onDismiss()
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            modifier =
                Modifier
                    .fillMaxSize(),
        ) { padding ->
            Box(
                modifier =
                    Modifier
                        .padding(padding)
                        .fillMaxSize(),
            ) {
                val listModifier =
                    if (nestedScrollConnection != null) {
                        Modifier.fillMaxSize().nestedScroll(nestedScrollConnection)
                    } else {
                        Modifier.fillMaxSize()
                    }

                val reorderableState =
                    if (isUnlocked) {
                        rememberReorderableLazyListState(lazyListState) { from, to ->
                            onEvent(QueueEvent.ReorderTrack(from.index - 2, to.index - 2))
                        }
                    } else {
                        null
                    }

                // Commit reorder to player when dragging stops
                val isDragging = reorderableState?.isAnyItemDragging == true
                LaunchedEffect(isDragging) {
                    if (!isDragging) {
                        onEvent(QueueEvent.CommitReorder)
                    }
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = listModifier.focusGroup().focusRestorer(),
                    contentPadding = PaddingValues(bottom = if (hasSelection) 180.dp else 120.dp),
                ) {
                    state.nowPlaying?.let { nowPlaying ->
                        stickyHeader {
                            NowPlayingBar(
                                nowPlaying = nowPlaying,
                                onEvent = onEvent,
                            )
                        }
                    }

                    stickyHeader {
                        PlaylistHeader(
                            playlist = state.playlist,
                            isQueueLoading = state.isQueueLoading,
                            isQueueLocked = state.isQueueLocked,
                            selectedCount = state.selectedIndices.size,
                            onToggleQueueLock = { onEvent(QueueEvent.ToggleQueueLock) },
                            onClearSelection = { onEvent(QueueEvent.ClearSelection) },
                        )
                    }

                    itemsIndexed(
                        items = state.tracks,
                        key = { _, item -> item.uniqueKey },
                    ) { index, track ->
                        val isSelected = state.selectedIndices.contains(index)

                        if (isUnlocked && reorderableState != null) {
                            ReorderableItem(
                                state = reorderableState,
                                key = track.uniqueKey,
                            ) {
                                val dragModifier = Modifier.draggableHandle()
                                TrackItem(
                                    track = track,
                                    trackIndex = index,
                                    isFirst = index == 0,
                                    isLast = index == state.tracks.lastIndex,
                                    isSelected = isSelected,
                                    isUnlocked = true,
                                    onEvent = onEvent,
                                    onClick = {
                                        if (isSelected) {
                                            onEvent(QueueEvent.DeselectTrack(index))
                                        } else {
                                            onEvent(QueueEvent.SelectTrack(index))
                                        }
                                    },
                                    dragHandleModifier = dragModifier,
                                    onMoveUp =
                                        if (index > 0) {
                                            {
                                                onEvent(QueueEvent.ReorderTrack(index, index - 1))
                                                onEvent(QueueEvent.CommitReorder)
                                            }
                                        } else {
                                            null
                                        },
                                    onMoveDown =
                                        if (index < state.tracks.lastIndex) {
                                            {
                                                onEvent(QueueEvent.ReorderTrack(index, index + 1))
                                                onEvent(QueueEvent.CommitReorder)
                                            }
                                        } else {
                                            null
                                        },
                                )
                            }
                        } else {
                            TrackItem(
                                track = track,
                                trackIndex = index,
                                isFirst = index == 0,
                                isLast = index == state.tracks.lastIndex,
                                isSelected = false,
                                isUnlocked = false,
                                onEvent = onEvent,
                                onClick = { onEvent(QueueEvent.PlayTrack(index)) },
                            )
                        }
                    }

                    if (showSuggestions && state.suggestedTracks.isNotEmpty()) {
                        item {
                            SuggestedTracksSection(
                                suggestedTracks = state.suggestedTracks,
                                onEvent = onEvent,
                            )
                        }
                    }
                }
            }
        }

        // Selection FAB
        AnimatedVisibility(
            visible = hasSelection,
            enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 2 }),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onEvent(QueueEvent.DeleteSelected) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Delete,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    IconButton(
                        onClick = { onEvent(QueueEvent.DownloadSelected) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Download,
                            contentDescription = stringResource(R.string.action_download),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    IconButton(
                        onClick = { onEvent(QueueEvent.LikeSelected) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.action_like),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingBar(
    nowPlaying: NowPlaying,
    onEvent: (QueueEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = 8.dp),
    ) {
        // Drag handle indicator
        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(32.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
        )

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (nowPlaying.thumbnailUrl != null) {
                    AsyncImage(
                        url = nowPlaying.thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = nowPlaying.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (nowPlaying.isExplicit) {
                        ExplicitTag()
                    }
                    Text(
                        text = nowPlaying.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            PlaybackControls(
                isPlaying = nowPlaying.isPlaying,
                onTogglePlayPause = { onEvent(QueueEvent.TogglePlayPause) },
                onPrevious = { onEvent(QueueEvent.Previous) },
                onNext = { onEvent(QueueEvent.Next) },
            )
        }
    }
}

@Composable
private fun PlaybackControls(
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hapticManager = rememberHapticManager()

    PlayerPrimaryControls(
        isPlaying = isPlaying,
        playText = stringResource(R.string.play),
        pauseText = stringResource(R.string.pause),
        onSkipPrevious = {
            Timber.tag("Haptics").d("Trigger QueueScreen previous click")
            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
            onPrevious()
        },
        onTogglePlay = {
            Timber.tag("Haptics").d("Trigger QueueScreen play pause click isPlaying=%s", isPlaying)
            hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
            onTogglePlayPause()
        },
        onSkipNext = {
            Timber.tag("Haptics").d("Trigger QueueScreen next click")
            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
            onNext()
        },
        showLabels = false,
        buttonHeight = 56.dp,
        sideButtonContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        sideButtonContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.width(200.dp),
    )
}

@Composable
private fun PlaylistHeader(
    playlist: PlaylistInfo?,
    isQueueLoading: Boolean,
    isQueueLocked: Boolean,
    selectedCount: Int,
    onToggleQueueLock: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist?.name ?: stringResource(R.string.up_next),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        if (selectedCount > 0) {
                            pluralStringResource(R.plurals.n_selected, selectedCount, selectedCount)
                        } else if (isQueueLoading) {
                            stringResource(R.string.queue_loading)
                        } else {
                            playlist?.let {
                                pluralStringResource(
                                    R.plurals.queue_track_count_duration,
                                    it.trackCount,
                                    it.trackCount,
                                    it.totalDuration,
                                )
                            } ?: ""
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (selectedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.padding(start = 8.dp),
                ) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.clear_selection),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.padding(start = 8.dp),
            ) {
                IconButton(
                    onClick = onToggleQueueLock,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isQueueLocked) MetrolistIcons.Rounded.Lock else MetrolistIcons.Rounded.LockOpen,
                        contentDescription = stringResource(if (isQueueLocked) R.string.unlock_queue else R.string.lock_queue),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrackItem(
    track: QueueTrack,
    trackIndex: Int,
    isFirst: Boolean,
    isLast: Boolean,
    isSelected: Boolean,
    isUnlocked: Boolean,
    onEvent: (QueueEvent) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val hapticManager = rememberHapticManager()
    val isTv = LocalIsTv.current
    val cornerRadius = 20.dp
    val reducedRadius = 5.dp
    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) cornerRadius else reducedRadius,
            topEnd = if (isFirst) cornerRadius else reducedRadius,
            bottomStart = if (isLast) cornerRadius else reducedRadius,
            bottomEnd = if (isLast) cornerRadius else reducedRadius,
        )

    val interactionSource = remember { MutableInteractionSource() }
    val trackActionDescription =
        stringResource(
            if (isUnlocked) R.string.select_track_by_artist else R.string.play_track_by_artist,
            track.title,
            track.artist.toString(),
        )
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "trackScale",
    )

    val backgroundColor =
        when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        }

    Surface(
        color = backgroundColor,
        shape = shape,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .tvFocusHighlight(shape)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin.Center
                }.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ).semantics {
                    contentDescription = trackActionDescription
                },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (track.thumbnailUrl != null) {
                    AsyncImage(
                        url = track.thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (track.isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (track.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        listOfNotNull(track.artist, track.duration, track.sourceTitle)
                            .filter { it.isNotBlank() }
                            .joinToString(" \u2022 "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isUnlocked) {
                if (isTv) {
                    IconButton(onClick = { onMoveUp?.invoke() }, enabled = onMoveUp != null) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.move_up),
                            modifier = Modifier.graphicsLayer { rotationZ = 180f },
                        )
                    }
                    IconButton(onClick = { onMoveDown?.invoke() }, enabled = onMoveDown != null) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.move_down),
                        )
                    }
                } else {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.DragHandle,
                        contentDescription = stringResource(R.string.drag_to_reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp).then(dragHandleModifier),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            if (isSelected && isUnlocked) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Favorite,
                    contentDescription = stringResource(R.string.queue_selected),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                IconButton(
                    onClick = {
                        Timber.tag("Haptics").d("Trigger QueueScreen track menu click index=%s", trackIndex)
                        hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                        onEvent(QueueEvent.OpenTrackMenu(trackIndex))
                    },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataIcons(
    track: QueueTrack,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (track.isLiked) {
            Icon(
                imageVector = SongStatusIcons.Liked,
                contentDescription = stringResource(R.string.liked),
                tint = Color.Unspecified,
                modifier = Modifier.size(11.dp, 10.dp),
            )
        }
        if (track.isSaved) {
            Icon(
                imageVector = SongStatusIcons.Saved,
                contentDescription = stringResource(R.string.saved_to_library),
                tint = Color.Unspecified,
                modifier = Modifier.size(10.dp),
            )
        }
        if (track.isExplicit) {
            ExplicitTag()
        }
    }
}

@Composable
private fun ExplicitTag(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SongStatusIcons.Explicit,
        contentDescription = stringResource(R.string.explicit),
        tint = Color.Unspecified,
        modifier = modifier.size(10.dp),
    )
}

@Composable
private fun SuggestedTracksSection(
    suggestedTracks: List<QueueTrack>,
    onEvent: (QueueEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = suggestedTracks.isNotEmpty(),
        enter = fadeIn(tween(300)) + slideInVertically(initialOffsetY = { it / 3 }),
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.suggested_tracks),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp),
            )

            suggestedTracks.forEachIndexed { index, track ->
                TrackItem(
                    track = track,
                    trackIndex = index,
                    isFirst = index == 0,
                    isLast = index == suggestedTracks.lastIndex,
                    isSelected = false,
                    isUnlocked = false,
                    onEvent = onEvent,
                    onClick = { onEvent(QueueEvent.PlayTrack(index)) },
                )
            }
        }
    }
}

@Composable
fun QueueScreen(
    onClose: () -> Unit,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
    nestedScrollConnection: NestedScrollConnection? = null,
    backHandlerEnabled: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsState()
    var isQueueLocked by remember { mutableStateOf(Settings.shared.isQueueLocked) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var selectedIndices by remember { mutableStateOf(setOf<Int>()) }
    var reorderableTracks by remember { mutableStateOf(listOf<QueueTrack>()) }
    var trackMenuIndex by remember { mutableStateOf<Int?>(null) }
    var pendingReorder by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val context = LocalContext.current
    val resources = LocalResources.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val coroutineScope = rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val snackbarHostState = remember { SnackbarHostState() }
    val startedFromFormat = stringResource(R.string.started_from_track)

    val tracks =
        remember(uiState.queueItems, uiState.currentQueueIndex, uiState.isPlaying, uiState.queueTitle, startedFromFormat) {
            val seenIds = mutableSetOf<String>()
            val defaultSourceTitle =
                uiState.queueTitle?.takeIf { it.isNotBlank() }
                    ?: uiState.queueItems
                        .firstOrNull()
                        ?.title
                        ?.takeIf { it.isNotBlank() }
                        ?.let { startedFromFormat.format(it) }
            uiState.queueItems.mapIndexed { index, item ->
                val baseId = item.id
                val uniqueKey = if (baseId in seenIds) "${baseId}_dup$index" else baseId
                seenIds.add(baseId)
                QueueTrack(
                    id = item.id,
                    title = item.title,
                    artist = item.artists,
                    thumbnailUrl = item.thumbnail,
                    duration = formatQueueTime(item.duration),
                    isExplicit = item.isExplicit,
                    isLiked = item.isLiked,
                    isSaved = item.isSaved,
                    isActive = index == uiState.currentQueueIndex,
                    isPlaying = index == uiState.currentQueueIndex && uiState.isPlaying,
                    sourceTitle = item.sourceTitle ?: defaultSourceTitle,
                    uniqueKey = uniqueKey,
                )
            }
        }

    LaunchedEffect(tracks) {
        reorderableTracks = tracks
    }

    fun downloadQueueSongs(indices: Set<Int>) {
        val songs = indices.mapNotNull { viewModel.getQueueSongAt(it) }
        requireDownloadNotifications {
            coroutineScope.launch {
                val completed = downloadManager.downloadAll(songs)
                Toast
                    .makeText(
                        context,
                        resources.getQuantityString(
                            R.plurals.queued_songs,
                            songs.distinctBy { it.id }.size,
                            completed,
                            songs.distinctBy { it.id }.size,
                        ),
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }
    }

    val suggestedTracks =
        remember(uiState.queueItems, uiState.currentQueueIndex, uiState.queueTitle, startedFromFormat) {
            val defaultSourceTitle =
                uiState.queueTitle?.takeIf { it.isNotBlank() }
                    ?: uiState.queueItems
                        .firstOrNull()
                        ?.title
                        ?.takeIf { it.isNotBlank() }
                        ?.let { startedFromFormat.format(it) }
            uiState.queueItems
                .drop((uiState.currentQueueIndex + 1).coerceAtLeast(0))
                .take(8)
                .mapIndexed { index, item ->
                    QueueTrack(
                        id = item.id,
                        title = item.title,
                        artist = item.artists,
                        thumbnailUrl = item.thumbnail,
                        duration = formatQueueTime(item.duration),
                        isExplicit = item.isExplicit,
                        isLiked = item.isLiked,
                        isSaved = item.isSaved,
                        isActive = false,
                        isPlaying = false,
                        sourceTitle = item.sourceTitle ?: defaultSourceTitle,
                        uniqueKey = "suggested_${item.id}_$index",
                    )
                }
        }

    val totalDuration =
        remember(uiState.queueItems) {
            uiState.queueItems.sumOf { it.duration.coerceAtLeast(0L) }
        }

    val state =
        remember(
            uiState.currentSong,
            uiState.isPlaying,
            uiState.queueTitle,
            uiState.queueItems.size,
            uiState.isShuffleOn,
            uiState.repeatMode,
            uiState.isQueueLoading,
            isQueueLocked,
            showSleepTimer,
            selectedIndices,
            tracks,
            suggestedTracks,
            totalDuration,
            reorderableTracks,
        ) {
            val nowPlaying =
                uiState.currentSong?.let { song ->
                    NowPlaying(
                        title = song.title,
                        artist = song.artists.joinToString(", ") { it.name },
                        thumbnailUrl = song.displayThumbnail,
                        isExplicit = song.isExplicit,
                        isPlaying = uiState.isPlaying,
                    )
                }

            QueueScreenState(
                nowPlaying = nowPlaying,
                playlist =
                    PlaylistInfo(
                        name =
                            uiState.queueTitle?.takeIf { it.isNotBlank() }
                                ?: uiState.currentSong?.title?.takeIf { it.isNotBlank() }
                                ?: resources.getString(R.string.queue),
                        trackCount = uiState.queueItems.size,
                        totalDuration = formatQueueDuration(totalDuration),
                    ),
                tracks = if (isQueueLocked) tracks else reorderableTracks,
                showSuggestions = suggestedTracks.isNotEmpty(),
                suggestedTracks = suggestedTracks,
                isShuffleOn = uiState.isShuffleOn,
                repeatMode = uiState.repeatMode,
                toolbarExpanded = false,
                isQueueLoading = uiState.isQueueLoading,
                showSleepTimer = showSleepTimer,
                isQueueLocked = isQueueLocked,
                selectedIndices = selectedIndices,
            )
        }

    QueueScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is QueueEvent.PlayTrack -> {
                    viewModel.playQueueItem(event.index)
                }

                is QueueEvent.OpenTrackMenu -> {
                    trackMenuIndex = event.index
                }

                is QueueEvent.SelectTrack -> {
                    selectedIndices = selectedIndices + event.index
                }

                is QueueEvent.DeselectTrack -> {
                    selectedIndices = selectedIndices - event.index
                }

                is QueueEvent.ReorderTrack -> {
                    val from = event.fromIndex
                    val to = event.toIndex
                    if (from in reorderableTracks.indices && to in reorderableTracks.indices) {
                        val mutable = reorderableTracks.toMutableList()
                        val item = mutable.removeAt(from)
                        mutable.add(to, item)
                        reorderableTracks = mutable.toList()
                        // Track for commit when drag ends
                        pendingReorder = (pendingReorder?.first ?: from) to to
                    }
                }

                QueueEvent.CommitReorder -> {
                    pendingReorder?.let { (from, to) ->
                        if (from in tracks.indices && to in tracks.indices) {
                            viewModel.moveQueueItem(from, to)
                        }
                        pendingReorder = null
                    }
                }

                QueueEvent.ClearSelection -> {
                    selectedIndices = emptySet()
                }

                QueueEvent.DeleteSelected -> {
                    val removed = viewModel.removeQueueItems(selectedIndices)
                    selectedIndices = emptySet()
                    if (removed.isNotEmpty()) {
                        coroutineScope.launch {
                            val result =
                                snackbarHostState.showSnackbar(
                                    resources.getQuantityString(R.plurals.removed_from_queue, removed.size, removed.size),
                                    resources.getString(R.string.undo),
                                )
                            if (result == SnackbarResult.ActionPerformed) viewModel.restoreQueueItems(removed)
                        }
                    }
                }

                QueueEvent.DownloadSelected -> {
                    downloadQueueSongs(selectedIndices)
                    selectedIndices = emptySet()
                }

                QueueEvent.LikeSelected -> {
                    viewModel.likeQueueItems(selectedIndices)
                    selectedIndices = emptySet()
                }

                QueueEvent.ToggleShuffle -> {
                    viewModel.toggleShuffle()
                }

                QueueEvent.CycleRepeat -> {
                    viewModel.toggleRepeat()
                }

                QueueEvent.ToggleSleepTimer -> {
                    showSleepTimer = !showSleepTimer
                }

                QueueEvent.TogglePlayPause -> {
                    viewModel.togglePlayPause()
                }

                QueueEvent.Previous -> {
                    viewModel.previous()
                }

                QueueEvent.Next -> {
                    viewModel.next()
                }

                QueueEvent.ToggleQueueLock -> {
                    isQueueLocked = !isQueueLocked
                    Settings.shared.isQueueLocked = isQueueLocked
                    if (isQueueLocked) {
                        // Commit any pending reorder before locking
                        pendingReorder?.let { (from, to) ->
                            if (from in tracks.indices && to in tracks.indices) {
                                viewModel.moveQueueItem(from, to)
                            }
                            pendingReorder = null
                        }
                        selectedIndices = emptySet()
                        reorderableTracks = tracks
                    }
                }

                QueueEvent.CollapseToolbar -> { }

                QueueEvent.Dismiss -> {
                    onClose()
                }
            }
        },
        onDismiss = onClose,
        modifier = modifier,
        nestedScrollConnection = nestedScrollConnection,
        backHandlerEnabled = backHandlerEnabled,
        snackbarHostState = snackbarHostState,
    )

    val menuIndex = trackMenuIndex
    if (menuIndex != null) {
        val track = tracks.getOrNull(menuIndex)
        val song = viewModel.getQueueSongAt(menuIndex)
        if (track != null && song != null) {
            QueueMenu(
                songTitle = track.title,
                artistName = track.artist,
                albumName = song.album?.name,
                duration = track.duration,
                thumbnailUrl = track.thumbnailUrl,
                isLiked = track.isLiked,
                onDismiss = { trackMenuIndex = null },
                onRemoveFromQueue = {
                    viewModel.removeQueueItems(setOf(menuIndex))
                },
                onPlayNext = {
                    viewModel.playNext(menuIndex)
                },
                onStartRadio = {
                    viewModel.startRadio(song)
                },
                onAddToQueue = {
                    viewModel.addToQueue(song)
                },
                onLike = {
                    viewModel.toggleLikeQueueItem(menuIndex)
                },
                onGoToAlbum = song.album?.id?.let { albumId -> { onNavigateToAlbum(albumId) } },
                onGoToArtist =
                    song.artists
                        .firstOrNull()
                        ?.id
                        ?.let { artistId -> { onNavigateToArtist(artistId) } },
                onShare = {
                    viewModel.shareSong(song)
                },
                onDownload = {
                    downloadQueueSongs(setOf(menuIndex))
                },
                onNavigateToListenTogether = {
                    listenTogetherManager?.prepareQueueImport(song.title, listOf(song))
                    onNavigateToListenTogether()
                },
            )
        } else {
            trackMenuIndex = null
        }
    }
}

private fun formatQueueTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

private fun formatQueueDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"

    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
