/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class QueueItem(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val duration: Long = 0L,
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QueueScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()

    var isLocked by rememberSaveable { mutableStateOf(true) }
    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var sleepTimerMinutes by remember { mutableFloatStateOf(30f) }

    val selectedItems = remember { mutableStateListOf<String>() }
    val queueItems =
        remember {
            mutableStateListOf(
                QueueItem("1", "Song 1", "Artist 1", null, 180000, true, isPlaying),
                QueueItem("2", "Song 2", "Artist 2", null, 200000),
                QueueItem("3", "Song 3", "Artist 3", null, 240000),
                QueueItem("4", "Song 4", "Artist 4", null, 190000),
                QueueItem("5", "Song 5", "Artist 5", null, 210000),
            )
        }

    val onExitSelectionMode = {
        inSelectMode = false
        selectedItems.clear()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column {
            TopAppBar(
                title = {
                    Text("Queue")
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Close",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSleepTimer = true }) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Sleep Timer",
                        )
                    }
                    IconButton(
                        onClick = { isLocked = !isLocked },
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (isLocked) "Unlock Queue" else "Lock Queue",
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )

            // Queue controls
            QueueControlsSection(
                repeatMode = repeatMode,
                isShuffleOn = isShuffleOn,
                onRepeatToggle = { viewModel.toggleRepeat() },
                onShuffleToggle = { viewModel.toggleShuffle() },
                inSelectMode = inSelectMode,
                selectedCount = selectedItems.size,
                onExitSelection = onExitSelectionMode,
                onSelectAll = {
                    selectedItems.clear()
                    selectedItems.addAll(queueItems.map { it.id })
                },
                onDeleteSelected = {
                    // Remove selected items
                    queueItems.removeAll { it.id in selectedItems }
                    onExitSelectionMode()
                },
            )

            // Queue list
            LazyColumn(
                state = listState,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                itemsIndexed(
                    items = queueItems,
                    key = { _, item -> item.id },
                ) { index, item ->
                    val dismissState = rememberSwipeToDismissBoxState()
                    var dismissed by remember { mutableStateOf(false) }

                    LaunchedEffect(dismissState.currentValue) {
                        if (dismissState.currentValue != SwipeToDismissBoxValue.Settled && !dismissed) {
                            dismissed = true
                            val removedItem = item
                            queueItems.removeAt(index)

                            val result =
                                snackbarHostState.showSnackbar(
                                    message = "Removed ${item.title}",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short,
                                )

                            if (result == SnackbarResult.ActionPerformed) {
                                queueItems.add(index, removedItem)
                            }
                        }
                    }

                    if (!isLocked) {
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.error)
                                            .padding(16.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Text(
                                        "Remove",
                                        color = MaterialTheme.colorScheme.onError,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            },
                            enableDismissFromStartToEnd = false,
                        ) {
                            QueueItemRow(
                                item = item,
                                index = index,
                                inSelectMode = inSelectMode,
                                isSelected = item.id in selectedItems,
                                isLocked = isLocked,
                                onSelectionToggle = { selected ->
                                    if (selected) {
                                        selectedItems.add(item.id)
                                    } else {
                                        selectedItems.remove(item.id)
                                    }
                                },
                                onLongPress = {
                                    if (!inSelectMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        inSelectMode = true
                                        selectedItems.add(item.id)
                                    }
                                },
                                onPlay = {
                                    // Simulate playing this item
                                    queueItems.forEachIndexed { i, queueItem ->
                                        queueItems[i] =
                                            queueItem.copy(
                                                isActive = i == index,
                                                isPlaying = i == index,
                                            )
                                    }
                                },
                            )
                        }
                    } else {
                        QueueItemRow(
                            item = item,
                            index = index,
                            inSelectMode = inSelectMode,
                            isSelected = item.id in selectedItems,
                            isLocked = isLocked,
                            onSelectionToggle = { selected ->
                                if (selected) {
                                    selectedItems.add(item.id)
                                } else {
                                    selectedItems.remove(item.id)
                                }
                            },
                            onLongPress = {
                                if (!inSelectMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    inSelectMode = true
                                    selectedItems.add(item.id)
                                }
                            },
                            onPlay = {
                                queueItems.forEachIndexed { i, queueItem ->
                                    queueItems[i] =
                                        queueItem.copy(
                                            isActive = i == index,
                                            isPlaying = i == index,
                                        )
                                }
                            },
                        )
                    }
                }

                // Add some spacing at the bottom
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }

        // Snackbar host at bottom
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            SnackbarHost(hostState = snackbarHostState)
        }
    }

    // Sleep Timer Dialog
    if (showSleepTimer) {
        SleepTimerDialog(
            initialMinutes = sleepTimerMinutes,
            onDismiss = { showSleepTimer = false },
            onConfirm = { minutes ->
                sleepTimerMinutes = minutes
                showSleepTimer = false
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Sleep timer set for ${minutes.roundToInt()} minutes",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }
}

@Composable
private fun QueueControlsSection(
    repeatMode: Int,
    isShuffleOn: Boolean,
    onRepeatToggle: () -> Unit,
    onShuffleToggle: () -> Unit,
    inSelectMode: Boolean,
    selectedCount: Int,
    onExitSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = inSelectMode,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$selectedCount selected",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Medium,
                )
                Row {
                    TextButton(onClick = onSelectAll) {
                        Text("Select All")
                    }
                    TextButton(onClick = onDeleteSelected) {
                        Text("Delete")
                    }
                    TextButton(onClick = onExitSelection) {
                        Text("Cancel")
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = !inSelectMode,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onShuffleToggle,
                modifier = Modifier.alpha(if (isShuffleOn) 1f else 0.6f),
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (isShuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(onClick = onRepeatToggle) {
                Icon(
                    imageVector =
                        when (repeatMode) {
                            1 -> Icons.Default.RepeatOne
                            2 -> Icons.Default.Repeat
                            else -> Icons.Default.Repeat
                        },
                    contentDescription = "Repeat",
                    tint = if (repeatMode > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "Queue",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun QueueItemRow(
    item: QueueItem,
    index: Int,
    inSelectMode: Boolean,
    isSelected: Boolean,
    isLocked: Boolean,
    onSelectionToggle: (Boolean) -> Unit,
    onLongPress: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (item.isActive) 1.02f else 1f,
        animationSpec = tween(300),
        label = "itemScale",
    )

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .scale(scale)
                .combinedClickable(
                    onClick = {
                        if (inSelectMode) {
                            onSelectionToggle(!isSelected)
                        } else {
                            onPlay()
                        }
                    },
                    onLongClick = onLongPress,
                ),
        shape = RoundedCornerShape(12.dp),
        color =
            if (item.isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        shadowElevation = if (item.isActive) 4.dp else 0.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (inSelectMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = onSelectionToggle,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }

            // Album art
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )

                if (item.isActive) {
                    Surface(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Playing",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Song info
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (item.isActive) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (item.title.length > 25) Modifier.basicMarquee() else Modifier,
                )
                Text(
                    text = item.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Duration
            Text(
                text = formatDuration(item.duration),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            // Actions
            if (!inSelectMode) {
                IconButton(
                    onClick = { /* Show menu */ },
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!isLocked) {
                    IconButton(
                        onClick = { /* Handle drag */ },
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimerDialog(
    initialMinutes: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    var minutes by remember { mutableFloatStateOf(initialMinutes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Sleep Timer",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp),
            )

            Text(
                text = "${minutes.roundToInt()} minutes",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Slider(
                value = minutes,
                onValueChange = { minutes = it },
                valueRange = 5f..120f,
                steps = 23, // 5-minute increments
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = { onConfirm(minutes) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Start Timer")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
