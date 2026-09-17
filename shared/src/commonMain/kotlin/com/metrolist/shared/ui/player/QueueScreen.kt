package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.clear_selection
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.drag_to_reorder
import com.metrolist.shared.generated.resources.explicit
import com.metrolist.shared.generated.resources.liked
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.n_selected
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.queue_current_paused
import com.metrolist.shared.generated.resources.queue_current_playing
import com.metrolist.shared.generated.resources.queue_loading
import com.metrolist.shared.generated.resources.queue_selected
import com.metrolist.shared.generated.resources.queue_source_started_from
import com.metrolist.shared.generated.resources.queue_track_count_duration
import com.metrolist.shared.generated.resources.removed_from_queue
import com.metrolist.shared.generated.resources.repeat_mode_all
import com.metrolist.shared.generated.resources.repeat_mode_off
import com.metrolist.shared.generated.resources.repeat_mode_one
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.suggested_tracks
import com.metrolist.shared.generated.resources.undo
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.model.RadioQueueChip
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.playback.accumulateQueueMove
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.SwipeGestureHandler
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.songMediaMenuModel
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

sealed class QueueEvent {
    data class PlayTrack(
        val index: Int,
    ) : QueueEvent()

    data class OpenTrackMenu(
        val song: SongItem,
    ) : QueueEvent()

    data class SelectChip(
        val id: String,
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

    data class RemoveTrack(
        val index: Int,
    ) : QueueEvent()

    data object ClearSelection : QueueEvent()

    data object DeleteSelected : QueueEvent()

    data object LikeSelected : QueueEvent()

    data object ToggleShuffle : QueueEvent()

    data object CycleRepeat : QueueEvent()

    data object ToggleSleepTimer : QueueEvent()

    data object TogglePlayPause : QueueEvent()

    data object CommitReorder : QueueEvent()

    data object Dismiss : QueueEvent()
}

data class QueueTrack(
    val song: SongItem,
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val duration: String,
    val isExplicit: Boolean,
    val isLiked: Boolean,
    val isActive: Boolean,
    val isPlaying: Boolean,
    val isSuggested: Boolean = false,
    val queueIndex: Int = -1,
    val uniqueKey: String = id,
)

data class PlaylistInfo(
    val name: String,
    val trackCount: Int,
    val totalDuration: String,
)

data class QueueScreenState(
    val playlist: PlaylistInfo? = null,
    val chips: List<RadioQueueChip> = emptyList(),
    val tracks: List<QueueTrack> = emptyList(),
    val suggestedTracks: List<QueueTrack> = emptyList(),
    val isShuffleOn: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isQueueLoading: Boolean = false,
    val selectedIndices: Set<Int> = emptySet(),
)

internal fun reconcileReorderedTracks(
    current: List<QueueTrack>,
    incoming: List<QueueTrack>,
    hasPendingReorder: Boolean,
): List<QueueTrack> {
    if (!hasPendingReorder || current.size != incoming.size) return incoming
    val incomingByKey = incoming.associateBy(QueueTrack::uniqueKey)
    if (incomingByKey.keys != current.mapTo(mutableSetOf(), QueueTrack::uniqueKey)) return incoming
    return current.mapIndexed { index, track -> incomingByKey.getValue(track.uniqueKey).copy(queueIndex = index) }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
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
    val hasSelection = state.selectedIndices.isNotEmpty()
    val navigationBarBottomPadding = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val allTracks = state.tracks + state.suggestedTracks
    var hasScrolledToCurrent by remember { mutableStateOf(false) }
    val currentListIndex =
        state.tracks
            .indexOfFirst(QueueTrack::isActive)
            .takeIf { it >= 0 }
            ?.plus(1)
            ?: state.suggestedTracks
                .indexOfFirst(QueueTrack::isActive)
                .takeIf { it >= 0 }
                ?.let { state.tracks.size + 3 + it }
            ?: -1

    LaunchedEffect(currentListIndex) {
        if (!hasScrolledToCurrent && currentListIndex >= 0) {
            lazyListState.scrollToItem(currentListIndex)
            hasScrolledToCurrent = true
        }
    }

    NavigationBackHandler(enabled = backHandlerEnabled) {
        if (hasSelection) {
            onEvent(QueueEvent.ClearSelection)
        } else {
            onDismiss()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.fillMaxSize(),
        ) { padding ->
            Column(
                modifier =
                    Modifier
                        .padding(padding)
                        .fillMaxSize(),
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                PlaylistHeader(
                    playlist = state.playlist,
                    isQueueLoading = state.isQueueLoading,
                    selectedCount = state.selectedIndices.size,
                    onClearSelection = { onEvent(QueueEvent.ClearSelection) },
                )

                if (state.chips.isNotEmpty()) {
                    ChipShelf(
                        options = state.chips,
                        selectedOption = state.chips.firstOrNull(RadioQueueChip::isSelected),
                        onSelectionChange = { chip -> chip?.let { onEvent(QueueEvent.SelectChip(it.id)) } },
                        label = { chip -> chip.title },
                        selectionRequired = true,
                        contentPadding = PaddingValues(horizontal = 18.dp),
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                val reorderableState =
                    rememberReorderableLazyListState(lazyListState) { from, to ->
                        val fromTrack = allTracks.firstOrNull { it.uniqueKey == from.key }
                        val toTrack = state.tracks.firstOrNull { it.uniqueKey == to.key }
                        if (!hasSelection && fromTrack != null && toTrack != null) {
                            onEvent(QueueEvent.ReorderTrack(fromTrack.queueIndex, toTrack.queueIndex))
                        }
                    }

                val isDragging = reorderableState.isAnyItemDragging
                LaunchedEffect(isDragging) {
                    if (!isDragging) {
                        onEvent(QueueEvent.CommitReorder)
                    }
                }

                Box(
                    modifier =
                        Modifier
                            .padding(horizontal = 11.dp)
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(
                                RoundedCornerShape(
                                    topStart = 8.dp,
                                    topEnd = 8.dp,
                                    bottomStart = 20.dp,
                                    bottomEnd = 20.dp,
                                ),
                            ),
                ) {
                    val listModifier =
                        if (nestedScrollConnection != null) {
                            Modifier.fillMaxSize().nestedScroll(nestedScrollConnection)
                        } else {
                            Modifier.fillMaxSize()
                        }

                    LazyColumn(
                        state = lazyListState,
                        modifier = listModifier,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                        contentPadding =
                            PaddingValues(
                                top = 4.dp,
                                bottom = 90.dp + navigationBarBottomPadding,
                            ),
                    ) {
                        if (state.tracks.isNotEmpty()) {
                            item(key = "queue-heading") {
                                QueueSectionHeading(stringResource(Res.string.queue))
                            }
                        }
                        itemsIndexed(
                            items = state.tracks,
                            key = { _, item -> item.uniqueKey },
                        ) { _, track ->
                            val queueIndex = track.queueIndex
                            val isSelected = state.selectedIndices.contains(queueIndex)

                            Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                ReorderableItem(
                                    state = reorderableState,
                                    key = track.uniqueKey,
                                ) {
                                    val dragModifier = if (hasSelection) Modifier else Modifier.draggableHandle()
                                    SwipeGestureHandler(
                                        onSwipeLeft = { onEvent(QueueEvent.RemoveTrack(queueIndex)) },
                                        onSwipeRight = { onEvent(QueueEvent.RemoveTrack(queueIndex)) },
                                        enabled = !hasSelection,
                                    ) {
                                        TrackItem(
                                            track = track,
                                            isSelected = isSelected,
                                            isReorderable = !hasSelection,
                                            onEvent = onEvent,
                                            onClick = {
                                                if (hasSelection) {
                                                    onEvent(
                                                        if (isSelected) {
                                                            QueueEvent.DeselectTrack(queueIndex)
                                                        } else {
                                                            QueueEvent.SelectTrack(queueIndex)
                                                        },
                                                    )
                                                } else {
                                                    onEvent(
                                                        if (track.isActive) {
                                                            QueueEvent.TogglePlayPause
                                                        } else {
                                                            QueueEvent.PlayTrack(queueIndex)
                                                        },
                                                    )
                                                }
                                            },
                                            onLongClick =
                                                if (hasSelection) {
                                                    null
                                                } else {
                                                    { onEvent(QueueEvent.SelectTrack(queueIndex)) }
                                                },
                                            dragHandleModifier = dragModifier,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.suggestedTracks.isNotEmpty()) {
                            item(key = "suggested-gap") {
                                Spacer(modifier = Modifier.height(3.dp))
                            }
                            item(key = "suggested-heading") {
                                QueueSectionHeading(stringResource(Res.string.suggested_tracks))
                            }
                            itemsIndexed(
                                items = state.suggestedTracks,
                                key = { _, item -> item.uniqueKey },
                            ) { _, track ->
                                Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                    TrackItem(
                                        track = track,
                                        isSelected = false,
                                        isReorderable = false,
                                        onEvent = onEvent,
                                        onClick = {
                                            onEvent(
                                                if (track.isActive) {
                                                    QueueEvent.TogglePlayPause
                                                } else {
                                                    QueueEvent.PlayTrack(track.queueIndex)
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!hasSelection) {
            QueueBottomToolbar(
                isShuffleOn = state.isShuffleOn,
                repeatMode = state.repeatMode,
                onEvent = onEvent,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = navigationBarBottomPadding + 6.dp),
            )
        }

        AnimatedVisibility(
            visible = hasSelection,
            enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 2 }),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navigationBarBottomPadding + 6.dp),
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
                            contentDescription = stringResource(Res.string.delete),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    IconButton(
                        onClick = { onEvent(QueueEvent.LikeSelected) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(Res.string.action_like),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSectionHeading(text: String) {
    Text(
        text = text,
        style =
            MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
            ),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheetDragHandle(modifier: Modifier = Modifier) {
    BottomSheetDefaults.DragHandle(modifier = modifier)
}

@Composable
private fun QueueBottomToolbar(
    isShuffleOn: Boolean,
    repeatMode: RepeatMode,
    onEvent: (QueueEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.width(240.dp).height(72.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.width(176.dp).height(72.dp),
            shape = RoundedCornerShape(36.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onEvent(QueueEvent.ToggleSleepTimer) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Bedtime,
                        contentDescription = stringResource(Res.string.sleep_timer),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = { onEvent(QueueEvent.ToggleShuffle) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Shuffle,
                        contentDescription = stringResource(Res.string.shuffle),
                        tint = if (isShuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = { onEvent(QueueEvent.CycleRepeat) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
                        contentDescription =
                            stringResource(
                                when (repeatMode) {
                                    RepeatMode.ONE -> Res.string.repeat_mode_one
                                    RepeatMode.ALL -> Res.string.repeat_mode_all
                                    RepeatMode.OFF -> Res.string.repeat_mode_off
                                },
                            ),
                        tint = if (repeatMode == RepeatMode.OFF) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Surface(
            onClick = { onEvent(QueueEvent.Dismiss) },
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(Res.string.collapse),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaylistHeader(
    playlist: PlaylistInfo?,
    isQueueLoading: Boolean,
    selectedCount: Int,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
        modifier =
            modifier
                .padding(horizontal = 11.dp)
                .fillMaxWidth()
                .height(64.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = playlist?.name ?: stringResource(Res.string.up_next),
                    style =
                        MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 28.sp,
                            letterSpacing = 0.sp,
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (selectedCount > 0) {
                            pluralStringResource(Res.plurals.n_selected, selectedCount, selectedCount)
                        } else if (isQueueLoading) {
                            stringResource(Res.string.queue_loading)
                        } else {
                            playlist?.let {
                                pluralStringResource(
                                    Res.plurals.queue_track_count_duration,
                                    it.trackCount,
                                    it.trackCount,
                                    it.totalDuration,
                                )
                            } ?: ""
                        },
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 16.sp,
                            letterSpacing = 0.5.sp,
                        ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (selectedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(Res.string.clear_selection),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackItem(
    track: QueueTrack,
    isSelected: Boolean,
    isReorderable: Boolean,
    onEvent: (QueueEvent) -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "trackScale",
    )

    val backgroundColor =
        when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            track.isActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            else -> Color.Transparent
        }

    Surface(
        color = backgroundColor,
        shape = shape,
        modifier =
            modifier
                .fillMaxWidth()
                .height(60.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin.Center
                }.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).semantics {
                    selected = isSelected
                },
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isReorderable) {
                Box(
                    modifier = Modifier.size(36.dp).then(dragHandleModifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.DragIndicator,
                        contentDescription = stringResource(Res.string.drag_to_reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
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
                if (track.isActive) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (track.isPlaying) {
                            NowPlayingBars(
                                isPlaying = true,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                                playbackStateDescription = stringResource(Res.string.queue_current_playing),
                            )
                        } else {
                            Icon(
                                imageVector = MetrolistIcons.Rounded.PlayArrow,
                                contentDescription = stringResource(Res.string.queue_current_paused),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = track.title,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 20.sp,
                            letterSpacing = 0.15.sp,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.height(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (track.isLiked) {
                        Icon(
                            imageVector = SongStatusIcons.Liked,
                            contentDescription = stringResource(Res.string.liked),
                            tint = Color.Unspecified,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    if (track.isExplicit) {
                        Icon(
                            imageVector = SongStatusIcons.Explicit,
                            contentDescription = stringResource(Res.string.explicit),
                            tint = Color.Unspecified,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text =
                            listOf(track.artist, track.duration)
                                .filter { it.isNotBlank() }
                                .joinToString(" \u00b7 "),
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 18.sp,
                                letterSpacing = 0.1.sp,
                            ),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isSelected) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Favorite,
                    contentDescription = stringResource(Res.string.queue_selected),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                IconButton(
                    onClick = { onEvent(QueueEvent.OpenTrackMenu(track.song)) },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.MoreVert,
                        contentDescription = stringResource(Res.string.more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private fun formatQueueDuration(durationMs: Long?): String {
    if (durationMs == null || durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    } else {
        "$minutes:${seconds.toString().padStart(2, '0')}"
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QueueScreen(
    playbackController: PlaybackController,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onAddToPlaylist: ((SongItem) -> Unit)? = null,
    onShowSleepTimer: (() -> Unit)? = null,
    nestedScrollConnection: NestedScrollConnection? = null,
    backHandlerEnabled: Boolean = true,
) {
    val uiState by playbackController.state.collectAsState()
    val likedSongs by SongLikeState.likedSongsFlow.collectAsState()
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    var selectedIndices by remember { mutableStateOf(setOf<Int>()) }
    var reorderableTracks by remember { mutableStateOf(listOf<QueueTrack>()) }
    var trackMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var pendingReorder by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var pendingRemovals by remember { mutableStateOf(emptyList<QueueRemoval>()) }
    val snackbarHostState = remember { SnackbarHostState() }
    val startedFromFormat = stringResource(Res.string.queue_source_started_from)
    val defaultQueueTitle = stringResource(Res.string.queue)

    val tracks =
        remember(
            uiState.queue,
            uiState.currentQueueIndex,
            uiState.isPlaying,
            uiState.durationMs,
            uiState.queueTitle,
            startedFromFormat,
            likedSongs,
        ) {
            val seenIds = mutableSetOf<String>()
            val defaultSourceTitle =
                uiState.queueTitle?.takeIf { it.isNotBlank() }
                    ?: uiState.queue
                        .firstOrNull()
                        ?.title
                        ?.takeIf { it.isNotBlank() }
                        ?.let { startedFromFormat.replace("%1\$s", it) }
            uiState.queue.mapIndexed { index, song ->
                val baseId = song.id
                val uniqueKey = if (baseId in seenIds) "${baseId}_dup$index" else baseId
                seenIds.add(baseId)
                val durationSec =
                    song.duration?.takeIf { it > 0L } ?: if (index == uiState.currentQueueIndex && uiState.durationMs > 0L) {
                        uiState.durationMs / 1000L
                    } else {
                        null
                    }
                QueueTrack(
                    song = song,
                    id = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name },
                    thumbnailUrl = song.thumbnail,
                    duration = durationSec?.let { formatQueueDuration(it * 1000L) } ?: "--:--",
                    isExplicit = song.isExplicit,
                    isLiked = likedSongs.any { it.id == song.id },
                    isActive = index == uiState.currentQueueIndex,
                    isPlaying = index == uiState.currentQueueIndex && uiState.isPlaying,
                    isSuggested = false,
                    queueIndex = index,
                    uniqueKey = uniqueKey,
                )
            }
        }

    val currentQueueSongIds =
        remember(uiState.queue, uiState.currentSong) {
            uiState.queue.map { it.id }.toSet() + setOfNotNull(uiState.currentSong?.id)
        }

    val suggestedTracks =
        remember(uiState.suggestedTracks, likedSongs, currentQueueSongIds, tracks.size) {
            val seenIds = mutableSetOf<String>()
            val filtered = uiState.suggestedTracks.filterNot { it.id in currentQueueSongIds }
            filtered.mapIndexed { index, song ->
                val baseId = song.id
                val uniqueKey = if (baseId in seenIds) "${baseId}_sug_dup$index" else "sug_$baseId"
                seenIds.add(baseId)
                val durationSec = song.duration?.takeIf { it > 0L }
                QueueTrack(
                    song = song,
                    id = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name },
                    thumbnailUrl = song.thumbnail,
                    duration = durationSec?.let { formatQueueDuration(it * 1000L) } ?: "--:--",
                    isExplicit = song.isExplicit,
                    isLiked = likedSongs.any { it.id == song.id },
                    isActive = false,
                    isPlaying = false,
                    isSuggested = true,
                    queueIndex = tracks.size + index,
                    uniqueKey = uniqueKey,
                )
            }
        }

    LaunchedEffect(tracks) {
        reorderableTracks = reconcileReorderedTracks(reorderableTracks, tracks, pendingReorder != null)
    }

    val totalDurationFormatted =
        remember(uiState.queue, uiState.currentQueueIndex, uiState.durationMs) {
            val durations =
                uiState.queue.mapIndexed { index, item ->
                    item.duration?.takeIf { it > 0L }
                        ?: (uiState.durationMs / 1000L).takeIf { index == uiState.currentQueueIndex && it > 0L }
                }
            val valid = durations.filterNotNull()
            if (valid.isEmpty()) {
                "--:--"
            } else {
                formatQueueDuration(valid.sum() * 1000L)
            }
        }

    val state =
        remember(
            uiState.currentSong,
            uiState.queueTitle,
            uiState.queueChips,
            uiState.queue.size,
            uiState.isShuffled,
            uiState.repeatMode,
            uiState.isQueueLoading,
            selectedIndices,
            tracks,
            suggestedTracks,
            totalDurationFormatted,
            reorderableTracks,
        ) {
            val displayedTracks = reorderableTracks.ifEmpty { tracks }
            QueueScreenState(
                playlist =
                    PlaylistInfo(
                        name =
                            uiState.queueTitle?.takeIf { it.isNotBlank() }
                                ?: uiState.currentSong?.title?.takeIf { it.isNotBlank() }
                                ?: defaultQueueTitle,
                        trackCount = uiState.queue.size,
                        totalDuration = totalDurationFormatted,
                    ),
                chips = uiState.queueChips,
                tracks = displayedTracks,
                suggestedTracks = suggestedTracks,
                isShuffleOn = uiState.isShuffled,
                repeatMode = uiState.repeatMode,
                isQueueLoading = uiState.isQueueLoading,
                selectedIndices = selectedIndices,
            )
        }

    val undoLabel = stringResource(Res.string.undo)
    val removals = pendingRemovals
    if (removals.isNotEmpty()) {
        val count = removals.sumOf { it.items.size }
        val message = pluralStringResource(Res.plurals.removed_from_queue, count, count)
        LaunchedEffect(removals) {
            if (snackbarHostState.showSnackbar(message = message, actionLabel = undoLabel) == SnackbarResult.ActionPerformed) {
                playbackController.restoreQueueItems(pendingRemovals)
                pendingRemovals = emptyList()
            } else {
                pendingRemovals = pendingRemovals.drop(removals.size)
            }
        }
    }

    QueueScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is QueueEvent.PlayTrack -> {
                    if (event.index < uiState.queue.size) {
                        playbackController.playQueueIndex(event.index)
                    } else {
                        val sugIdx = event.index - uiState.queue.size
                        suggestedTracks.getOrNull(sugIdx)?.song?.let { song ->
                            playbackController.playSuggestedTrack(song)
                        }
                    }
                }

                is QueueEvent.OpenTrackMenu -> {
                    trackMenuSong = event.song
                }

                is QueueEvent.SelectChip -> {
                    playbackController.selectQueueChip(event.id)
                }

                is QueueEvent.SelectTrack -> {
                    selectedIndices = selectedIndices + event.index
                }

                is QueueEvent.DeselectTrack -> {
                    selectedIndices = selectedIndices - event.index
                }

                is QueueEvent.ClearSelection -> {
                    selectedIndices = emptySet()
                }

                is QueueEvent.ReorderTrack -> {
                    val currentList = reorderableTracks.ifEmpty { tracks }.toMutableList()
                    if (selectedIndices.isEmpty() && event.fromIndex in currentList.indices && event.toIndex in currentList.indices) {
                        val moved = currentList.removeAt(event.fromIndex)
                        currentList.add(event.toIndex, moved)
                        reorderableTracks = currentList.mapIndexed { i, t -> t.copy(queueIndex = i) }
                        pendingReorder = accumulateQueueMove(pendingReorder, event.fromIndex, event.toIndex)
                    }
                }

                is QueueEvent.CommitReorder -> {
                    pendingReorder?.let { (from, to) ->
                        playbackController.moveQueueItem(from, to)
                        pendingReorder = null
                    }
                }

                is QueueEvent.RemoveTrack -> {
                    playbackController.removeQueueItems(setOf(event.index))?.let { pendingRemovals += it }
                    selectedIndices = selectedIndices - event.index
                }

                is QueueEvent.DeleteSelected -> {
                    playbackController.removeQueueItems(selectedIndices)?.let { pendingRemovals += it }
                    selectedIndices = emptySet()
                }

                is QueueEvent.LikeSelected -> {
                    val songsToLike = selectedIndices.mapNotNull { i -> uiState.queue.getOrNull(i) }
                    songsToLike.forEach { SongLikeState.addLike(it) }
                    selectedIndices = emptySet()
                }

                is QueueEvent.ToggleShuffle -> {
                    playbackController.toggleShuffle()
                }

                is QueueEvent.CycleRepeat -> {
                    playbackController.toggleRepeat()
                }

                is QueueEvent.ToggleSleepTimer -> {
                    onShowSleepTimer?.invoke()
                }

                is QueueEvent.TogglePlayPause -> {
                    playbackController.togglePlayPause()
                }

                is QueueEvent.Dismiss -> {
                    onDismiss()
                }
            }
        },
        onDismiss = onDismiss,
        modifier = modifier,
        nestedScrollConnection = nestedScrollConnection,
        backHandlerEnabled = backHandlerEnabled,
        snackbarHostState = snackbarHostState,
    )

    trackMenuSong?.let { song ->
        ModalBottomSheet(
            onDismissRequest = { trackMenuSong = null },
            shape = ComponentShapes.BottomSheetShape,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
            ) {
                MediaMenuSheetContent(
                    songMediaMenuModel(
                        song = song,
                        onDismiss = { trackMenuSong = null },
                        isLiked = likedSongs.any { it.id == song.id },
                        isDisliked = SongLikeState.isDisliked(song.id),
                        onPlay = { playbackController.play(song) },
                        onLike = { SongLikeState.toggleLike(song) },
                        onDislike = { SongLikeState.toggleDislike(song) },
                        onStartRadio = { playbackController.startRadio(song) },
                        onShare = {
                            coroutineScope.launch {
                                clipboard.setText("https://music.youtube.com/watch?v=${song.id}")
                            }
                        },
                        onPlayNext = { playbackController.playNext(listOf(song)) },
                        onAddToQueue = { playbackController.addToQueue(listOf(song)) },
                        onGoToArtist = onArtistClick?.let { nav -> { artistId -> nav(artistId) } },
                        onGoToAlbum = onAlbumClick?.let { nav -> song.album?.id?.let { albumId -> { nav(albumId) } } },
                        onAddToPlaylist =
                            onAddToPlaylist?.let { onClick ->
                                {
                                    trackMenuSong = null
                                    onClick(song)
                                }
                            },
                    ),
                )
            }
        }
    }
}
