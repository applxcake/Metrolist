/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.QueueMenu
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.formatQueueDuration
import com.metrolist.android.utils.formatQueueTime
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.deviceconnect.DcRoomRole
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.RadioQueueChip
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.NowPlayingBars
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

sealed class QueueEvent {
    data class PlayTrack(
        val entryKey: Long,
    ) : QueueEvent()

    data class OpenTrackMenu(
        val entryKey: Long,
    ) : QueueEvent()

    data class SelectChip(
        val id: String,
    ) : QueueEvent()

    data class SelectTrack(
        val entryKey: Long,
    ) : QueueEvent()

    data class DeselectTrack(
        val entryKey: Long,
    ) : QueueEvent()

    data class ReorderTrack(
        val fromEntryKey: Long,
        val toEntryKey: Long,
    ) : QueueEvent()

    data class RemoveTrack(
        val entryKey: Long,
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
    val isDownloaded: Boolean = false,
    val isSuggested: Boolean = false,
    val queueIndex: Int = -1,
    val sourceTitle: String? = null,
    val entryKey: Long = -1L,
    val uniqueKey: String = id,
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
    val repeatMode: Int = 0,
    val toolbarExpanded: Boolean = false,
    val isQueueLoading: Boolean = false,
    val selectedEntryKeys: Set<Long> = emptySet(),
    val canControlPlayback: Boolean = true,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QueueScreen(
    state: QueueScreenState,
    onEvent: (QueueEvent) -> Unit,
    onDismiss: () -> Unit,
    isListenTogetherGuest: Boolean = false,
    modifier: Modifier = Modifier,
    nestedScrollConnection: NestedScrollConnection? = null,
    backHandlerEnabled: Boolean = true,
    reorderEnabled: Boolean = true,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val lazyListState = rememberLazyListState()
    val hapticManager = rememberHapticManager()
    val hasSelection = state.selectedEntryKeys.isNotEmpty()
    val canControlPlayback = state.canControlPlayback && !isListenTogetherGuest
    val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = navigationBarBottomPadding + 84.dp),
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            modifier =
                Modifier
                    .fillMaxSize(),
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
                    selectedCount = state.selectedEntryKeys.size,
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
                        if (fromTrack != null && toTrack != null) {
                            onEvent(QueueEvent.ReorderTrack(fromTrack.entryKey, toTrack.entryKey))
                        }
                    }

                // Commit reorder to player when dragging stops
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
                        modifier = listModifier.focusGroup().focusRestorer(),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                        contentPadding =
                            PaddingValues(
                                top = 4.dp,
                                bottom = 90.dp + navigationBarBottomPadding,
                            ),
                    ) {
                        if (state.tracks.isNotEmpty()) {
                            item(key = "queue-heading") {
                                QueueSectionHeading(stringResource(R.string.queue))
                            }
                        }
                        itemsIndexed(
                            items = state.tracks,
                            key = { _, item -> item.uniqueKey },
                        ) { _, track ->
                            val queueIndex = track.queueIndex
                            val isSelected = track.entryKey in state.selectedEntryKeys

                            Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                ReorderableItem(
                                    state = reorderableState,
                                    key = track.uniqueKey,
                                ) {
                                    val dragModifier =
                                        if (canControlPlayback && reorderEnabled) {
                                            Modifier.draggableHandle(
                                                onDragStarted = {
                                                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                },
                                            )
                                        } else {
                                            Modifier
                                        }
                                    QueueTrackSwipeToDismissBox(
                                        trackKey = track.uniqueKey,
                                        enabled = !hasSelection && canControlPlayback && !isDragging,
                                        onDismiss = {
                                            if (canControlPlayback) {
                                                onEvent(QueueEvent.RemoveTrack(track.entryKey))
                                            }
                                        },
                                    ) {
                                        TrackItem(
                                            track = track,
                                            trackIndex = queueIndex,
                                            isSelected = isSelected,
                                            isReorderable = canControlPlayback,
                                            onEvent = onEvent,
                                            onClick = {
                                                if (hasSelection) {
                                                    onEvent(
                                                        if (isSelected) {
                                                            QueueEvent.DeselectTrack(track.entryKey)
                                                        } else {
                                                            QueueEvent.SelectTrack(track.entryKey)
                                                        },
                                                    )
                                                } else {
                                                    onEvent(
                                                        if (track.isActive) {
                                                            QueueEvent.TogglePlayPause
                                                        } else {
                                                            QueueEvent.PlayTrack(track.entryKey)
                                                        },
                                                    )
                                                }
                                            },
                                            onLongClick =
                                                if (hasSelection) {
                                                    null
                                                } else {
                                                    {
                                                        hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                        onEvent(QueueEvent.SelectTrack(track.entryKey))
                                                    }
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
                                QueueSectionHeading(stringResource(R.string.suggested_tracks))
                            }
                            itemsIndexed(
                                items = state.suggestedTracks,
                                key = { _, item -> item.uniqueKey },
                            ) { _, track ->
                                Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                                    QueueTrackSwipeToDismissBox(
                                        trackKey = track.uniqueKey,
                                        enabled = canControlPlayback,
                                        onDismiss = {
                                            if (canControlPlayback) {
                                                onEvent(QueueEvent.RemoveTrack(track.entryKey))
                                            }
                                        },
                                    ) {
                                        TrackItem(
                                            track = track,
                                            trackIndex = track.queueIndex,
                                            isSelected = false,
                                            isReorderable = false,
                                            onEvent = onEvent,
                                            onClick = {
                                                onEvent(
                                                    if (track.isActive) {
                                                        QueueEvent.TogglePlayPause
                                                    } else {
                                                        QueueEvent.PlayTrack(track.entryKey)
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
internal fun QueueSheetDragHandle(modifier: Modifier = Modifier) {
    BottomSheetDefaults.DragHandle(modifier = modifier)
}

@Composable
private fun QueueBottomToolbar(
    isShuffleOn: Boolean,
    repeatMode: Int,
    onEvent: (QueueEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hapticManager = rememberHapticManager()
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
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        onEvent(QueueEvent.ToggleSleepTimer)
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Bedtime,
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        onEvent(QueueEvent.ToggleShuffle)
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.shuffle),
                        tint = if (isShuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        onEvent(QueueEvent.CycleRepeat)
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (repeatMode == 1) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
                        contentDescription =
                            stringResource(
                                when (repeatMode) {
                                    1 -> R.string.repeat_mode_one
                                    2 -> R.string.repeat_mode_all
                                    else -> R.string.repeat_mode_off
                                },
                            ),
                        tint = if (repeatMode == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Surface(
            onClick = { onEvent(QueueEvent.Dismiss) },
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.tertiaryFixedDim,
            contentColor = MaterialTheme.colorScheme.onTertiaryFixedVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.collapse),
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
                    text = playlist?.name ?: stringResource(R.string.up_next),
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
                            contentDescription = stringResource(R.string.clear_selection),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QueueTrackSwipeToDismissBox(
    trackKey: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val hapticManager = rememberHapticManager()
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val dismissState =
        remember(trackKey) {
            SwipeToDismissBoxState(
                initialValue = SwipeToDismissBoxValue.Settled,
                positionalThreshold = positionalThreshold,
            )
        }

    val isThresholdReached = dismissState.targetValue != SwipeToDismissBoxValue.Settled
    LaunchedEffect(isThresholdReached) {
        if (isThresholdReached) {
            hapticManager.performHapticFeedback(HapticType.SELECTION)
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue =
            if (isThresholdReached) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
            },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "swipeBackgroundColor",
    )
    val iconColor by animateColorAsState(
        targetValue =
            if (isThresholdReached) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
            },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "swipeIconColor",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isThresholdReached) 1.2f else 0.9f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "swipeIconScale",
    )

    val shape = RoundedCornerShape(8.dp)

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.clip(shape),
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val alignment =
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                    SwipeToDismissBoxValue.Settled -> Alignment.Center
                }
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(backgroundColor)
                        .padding(horizontal = 20.dp),
                contentAlignment = alignment,
            ) {
                if (direction != SwipeToDismissBoxValue.Settled) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = iconColor,
                        modifier =
                            Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                    )
                }
            }
        },
        enableDismissFromStartToEnd = enabled,
        enableDismissFromEndToStart = enabled,
        gesturesEnabled = enabled,
        onDismiss = { _ ->
            onDismiss()
        },
        content = content,
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrackItem(
    track: QueueTrack,
    trackIndex: Int,
    isSelected: Boolean,
    isReorderable: Boolean,
    onEvent: (QueueEvent) -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
) {
    val hapticManager = rememberHapticManager()
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }

    val trackActionDescription =
        stringResource(
            if (isReorderable) R.string.select_track_by_artist else R.string.play_track_by_artist,
            track.title,
            track.artist,
        )
    val backgroundColor =
        when {
            isSelected -> {
                MaterialTheme.colorScheme.primaryContainer
            }

            track.isActive -> {
                MaterialTheme.colorScheme.secondaryContainer
                    .copy(alpha = 0.45f)
                    .compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
            }

            else -> {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        }

    Surface(
        color = backgroundColor,
        shape = shape,
        modifier =
            modifier
                .fillMaxWidth()
                .height(60.dp)
                .tvFocusHighlight(shape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).semantics {
                    contentDescription = trackActionDescription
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
                        contentDescription = stringResource(R.string.drag_to_reorder),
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
                        modifier = Modifier.size(24.dp),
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
                                playbackStateDescription = stringResource(R.string.queue_current_playing),
                            )
                        } else {
                            Icon(
                                imageVector = MetrolistIcons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.queue_current_paused),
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
                    MetadataIcons(track = track)
                    if (
                        track.isLiked ||
                        track.isExplicit ||
                        track.isSaved ||
                        track.isDownloaded
                    ) {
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
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Check,
                        contentDescription = stringResource(R.string.queue_selected),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        Timber.tag("Haptics").d("Trigger QueueScreen track menu click index=%s", trackIndex)
                        hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                        onEvent(QueueEvent.OpenTrackMenu(track.entryKey))
                    },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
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
        horizontalArrangement = Arrangement.spacedBy(1.3.dp),
    ) {
        if (track.isLiked) {
            Icon(
                imageVector = SongStatusIcons.Liked,
                contentDescription = stringResource(R.string.liked),
                tint = Color.Unspecified,
                modifier = Modifier.size(13.dp),
            )
        }
        if (track.isExplicit) {
            ExplicitTag(size = 13.dp)
        }
        if (track.isSaved) {
            Icon(
                imageVector = SongStatusIcons.Saved,
                contentDescription = stringResource(R.string.saved_to_library),
                tint = Color.Unspecified,
                modifier = Modifier.size(13.dp),
            )
        }
        if (track.isDownloaded) {
            Icon(
                imageVector = SongStatusIcons.Downloaded,
                contentDescription = stringResource(R.string.filter_downloaded),
                tint = Color.Unspecified,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun ExplicitTag(
    modifier: Modifier = Modifier,
    size: Dp = 10.dp,
) {
    Icon(
        imageVector = SongStatusIcons.Explicit,
        contentDescription = stringResource(R.string.explicit),
        tint = Color.Unspecified,
        modifier = modifier.size(size),
    )
}

@Composable
fun QueueScreen(
    onClose: () -> Unit,
    onShowSleepTimer: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
    nestedScrollConnection: NestedScrollConnection? = null,
    backHandlerEnabled: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedEntryKeys by remember { mutableStateOf(setOf<Long>()) }
    var reorderableTracks by remember { mutableStateOf(listOf<QueueTrack>()) }
    var trackMenuEntryKey by remember { mutableStateOf<Long?>(null) }
    var pendingReorder by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var awaitingReorder by remember { mutableStateOf(false) }
    var pendingRemovals by remember { mutableStateOf(emptyList<QueueRemoval>()) }
    DisposableEffect(viewModel) {
        onDispose { viewModel.discardQueueUndo(pendingRemovals) }
    }
    val context = LocalContext.current
    val resources = LocalResources.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isListenTogetherGuest = isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST
    val deviceConnectState by AndroidDeviceConnect.manager.playbackSync.state
        .collectAsState()
    val canControlPlayback =
        !isListenTogetherGuest &&
            !(deviceConnectState.sessionId != null && deviceConnectState.roomRole == DcRoomRole.GUEST)
    val coroutineScope = rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val database: MusicDatabase = koinInject()
    val downloadedAudio by database.dao().cachedAudioByKind(KIND_DOWNLOAD).collectAsState(initial = emptyList())
    val downloadedSongIds = remember(downloadedAudio) { downloadedAudio.mapTo(mutableSetOf()) { it.songId } }
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val snackbarHostState = remember { SnackbarHostState() }
    val startedFromFormat = stringResource(R.string.queue_source_started_from)

    val tracks =
        remember(
            uiState.queueItems,
            uiState.queueEntryKeys,
            uiState.currentQueueIndex,
            uiState.isPlaying,
            uiState.duration,
            uiState.queueTitle,
            startedFromFormat,
            downloadedSongIds,
        ) {
            val defaultSourceTitle =
                uiState.queueTitle?.takeIf { it.isNotBlank() }
                    ?: uiState.queueItems
                        .firstOrNull()
                        ?.title
                        ?.takeIf { it.isNotBlank() }
                        ?.let { startedFromFormat.format(it) }
            uiState.queueItems.mapIndexed { index, item ->
                val entryKey = uiState.queueEntryKeys[index]
                QueueTrack(
                    id = item.id,
                    title = item.title,
                    artist = item.artists,
                    thumbnailUrl = item.thumbnail,
                    duration =
                        formatQueueTime(
                            item.duration
                                ?: uiState.duration.takeIf { index == uiState.currentQueueIndex && it > 0L },
                        ),
                    isExplicit = item.isExplicit,
                    isLiked = item.isLiked,
                    isSaved = item.isSaved,
                    isActive = index == uiState.currentQueueIndex,
                    isPlaying = index == uiState.currentQueueIndex && uiState.isPlaying,
                    isDownloaded = item.id in downloadedSongIds,
                    isSuggested = item.isSuggested,
                    queueIndex = index,
                    sourceTitle = item.sourceTitle ?: defaultSourceTitle,
                    entryKey = entryKey,
                    uniqueKey = entryKey.toString(),
                )
            }
        }

    LaunchedEffect(uiState.queueEntryKeys, tracks) {
        selectedEntryKeys = selectedEntryKeys.intersect(uiState.queueEntryKeys.toSet())
        trackMenuEntryKey = trackMenuEntryKey?.takeIf { it in uiState.queueEntryKeys }
        reorderableTracks = reconcileReorderedTracks(reorderableTracks, tracks, pendingReorder != null)
        if (pendingReorder != null && reorderableTracks.map(QueueTrack::uniqueKey) == tracks.map(QueueTrack::uniqueKey)) {
            pendingReorder = null
            awaitingReorder = false
        }
    }

    val latestTracks by rememberUpdatedState(tracks)
    LaunchedEffect(awaitingReorder) {
        if (awaitingReorder) {
            // ponytail: Remote moves have no acknowledgement; roll back after 3s if no matching queue arrives.
            delay(3_000)
            reorderableTracks = latestTracks
            pendingReorder = null
            awaitingReorder = false
        }
    }

    val removals = pendingRemovals
    if (removals.isNotEmpty()) {
        val count = removals.sumOf { it.items.size }
        LaunchedEffect(removals) {
            val result =
                snackbarHostState.showSnackbar(
                    message = resources.getQuantityString(R.plurals.removed_from_queue, count, count),
                    actionLabel = resources.getString(R.string.undo),
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreQueueItems(removals)
            } else {
                viewModel.discardQueueUndo(removals)
            }
            pendingRemovals = pendingRemovals.drop(removals.size)
        }
    }

    fun downloadQueueSongs(entryKeys: Set<Long>) {
        val songs = viewModel.getQueueSongs(entryKeys)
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

    fun showRemovalUndo(removed: QueueRemoval?) {
        if (removed != null) pendingRemovals = viewModel.pendingQueueRemovals()
    }

    fun removeQueueSongs(entryKeys: Set<Long>) {
        val removed = viewModel.removeQueueEntries(entryKeys)
        selectedEntryKeys = emptySet()
        showRemovalUndo(removed)
    }

    val totalDuration =
        remember(uiState.queueItems, uiState.currentQueueIndex, uiState.duration) {
            val durations =
                uiState.queueItems.mapIndexed { index, item ->
                    item.duration
                        ?: uiState.duration.takeIf { index == uiState.currentQueueIndex && it > 0L }
                }
            if (durations.any { it == null }) null else durations.filterNotNull().sumOf { it.coerceAtLeast(0L) }
        }

    val state =
        remember(
            uiState.currentSong,
            uiState.isPlaying,
            uiState.queueTitle,
            uiState.queueChips,
            uiState.queueItems.size,
            uiState.isShuffleOn,
            uiState.repeatMode,
            uiState.isQueueLoading,
            selectedEntryKeys,
            tracks,
            totalDuration,
            reorderableTracks,
            canControlPlayback,
        ) {
            val displayedTracks = reorderableTracks.ifEmpty { tracks }
            val (queuedTracks, suggestedTracks) = displayedTracks.partition { !it.isSuggested }
            QueueScreenState(
                playlist =
                    PlaylistInfo(
                        name =
                            uiState.queueTitle?.takeIf { it.isNotBlank() }
                                ?: uiState.currentSong?.title?.takeIf { it.isNotBlank() }
                                ?: resources.getString(R.string.queue),
                        trackCount = uiState.queueItems.size,
                        totalDuration = formatQueueDuration(totalDuration),
                    ),
                chips = uiState.queueChips,
                tracks = queuedTracks,
                suggestedTracks = suggestedTracks,
                isShuffleOn = uiState.isShuffleOn,
                repeatMode = uiState.repeatMode,
                toolbarExpanded = false,
                isQueueLoading = uiState.isQueueLoading,
                selectedEntryKeys = selectedEntryKeys,
                canControlPlayback = canControlPlayback,
            )
        }

    QueueScreen(
        state = state,
        isListenTogetherGuest = isListenTogetherGuest,
        onEvent = { event ->
            if (!canControlPlayback &&
                (
                    event is QueueEvent.PlayTrack || event is QueueEvent.SelectChip || event is QueueEvent.ReorderTrack ||
                        event is QueueEvent.RemoveTrack ||
                        event == QueueEvent.CommitReorder ||
                        event == QueueEvent.DeleteSelected ||
                        event == QueueEvent.ToggleShuffle ||
                        event == QueueEvent.CycleRepeat ||
                        event == QueueEvent.TogglePlayPause ||
                        event == QueueEvent.Previous ||
                        event == QueueEvent.Next
                )
            ) {
                return@QueueScreen
            }
            when (event) {
                is QueueEvent.PlayTrack -> {
                    if (pendingReorder == null) viewModel.playQueueEntry(event.entryKey)
                }

                is QueueEvent.OpenTrackMenu -> {
                    trackMenuEntryKey = event.entryKey
                }

                is QueueEvent.SelectChip -> {
                    viewModel.selectQueueChip(event.id)
                }

                is QueueEvent.SelectTrack -> {
                    selectedEntryKeys = selectedEntryKeys + event.entryKey
                }

                is QueueEvent.DeselectTrack -> {
                    selectedEntryKeys = selectedEntryKeys - event.entryKey
                }

                is QueueEvent.ReorderTrack -> {
                    if (awaitingReorder) return@QueueScreen
                    val from = reorderableTracks.indexOfFirst { it.entryKey == event.fromEntryKey }
                    val to = reorderableTracks.indexOfFirst { it.entryKey == event.toEntryKey }
                    if (from in reorderableTracks.indices && to in reorderableTracks.indices) {
                        val mutable = reorderableTracks.toMutableList()
                        val item = mutable.removeAt(from)
                        mutable.add(to, item)
                        reorderableTracks = mutable.mapIndexed { index, track -> track.copy(queueIndex = index) }
                        awaitingReorder = false
                        pendingReorder = (pendingReorder?.first ?: event.fromEntryKey) to event.toEntryKey
                    }
                }

                QueueEvent.CommitReorder -> {
                    pendingReorder?.let { (fromEntryKey, toEntryKey) ->
                        if (viewModel.moveQueueEntry(fromEntryKey, toEntryKey)) {
                            awaitingReorder = true
                        } else {
                            reorderableTracks = tracks
                            pendingReorder = null
                        }
                    }
                }

                is QueueEvent.RemoveTrack -> {
                    showRemovalUndo(viewModel.removeQueueEntry(event.entryKey))
                }

                QueueEvent.ClearSelection -> {
                    selectedEntryKeys = emptySet()
                }

                QueueEvent.DeleteSelected -> {
                    removeQueueSongs(selectedEntryKeys)
                }

                QueueEvent.DownloadSelected -> {
                    downloadQueueSongs(selectedEntryKeys)
                    selectedEntryKeys = emptySet()
                }

                QueueEvent.LikeSelected -> {
                    viewModel.likeQueueEntries(selectedEntryKeys)
                    selectedEntryKeys = emptySet()
                }

                QueueEvent.ToggleShuffle -> {
                    viewModel.toggleShuffle()
                }

                QueueEvent.CycleRepeat -> {
                    viewModel.toggleRepeat()
                }

                QueueEvent.ToggleSleepTimer -> {
                    onShowSleepTimer()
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
        reorderEnabled = !awaitingReorder,
        snackbarHostState = snackbarHostState,
    )

    val menuEntryKey = trackMenuEntryKey
    if (menuEntryKey != null) {
        val track = tracks.firstOrNull { it.entryKey == menuEntryKey }
        val song = viewModel.getQueueSong(menuEntryKey)
        if (track != null && song != null) {
            QueueMenu(
                songTitle = track.title,
                artistName = track.artist,
                artists = song.artists,
                albumName = song.album?.name,
                duration = track.duration,
                thumbnailUrl = track.thumbnailUrl,
                isLiked = track.isLiked,
                onDismiss = { trackMenuEntryKey = null },
                onRemoveFromQueue = {
                    showRemovalUndo(viewModel.removeQueueEntry(menuEntryKey))
                },
                onPlayNext = {
                    viewModel.playNextQueueEntry(menuEntryKey)
                },
                onStartRadio = {
                    viewModel.startRadio(song)
                },
                onAddToQueue = {
                    viewModel.addQueueEntry(menuEntryKey)
                },
                onLike = {
                    viewModel.toggleLikeQueueEntry(menuEntryKey)
                },
                onGoToAlbum = song.album?.id?.let { albumId -> { onNavigateToAlbum(albumId) } },
                onGoToArtist = onNavigateToArtist,
                onShare = {
                    viewModel.shareSong(song)
                },
                onDownload = {
                    downloadQueueSongs(setOf(menuEntryKey))
                },
                onNavigateToListenTogether = {
                    listenTogetherManager?.prepareQueueImport(song.title, listOf(song))
                    onNavigateToListenTogether()
                },
            )
        } else {
            trackMenuEntryKey = null
        }
    }
}
