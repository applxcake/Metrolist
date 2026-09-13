package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close_queue
import com.metrolist.shared.generated.resources.lock_queue
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.no_recommendations
import com.metrolist.shared.generated.resources.recommended
import com.metrolist.shared.generated.resources.removed_from_queue
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.undo
import com.metrolist.shared.generated.resources.unlock_queue
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun DesktopQueueContent(
    onDismiss: () -> Unit,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    modifier: Modifier = Modifier,
) {
    val queueState by PlayerState.queue.state.collectAsState()
    val queueItems = queueState.entries.map { it.song }
    val currentIndex = queueState.currentIndex
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val upNext = queueState.entries.drop((currentIndex + 1).coerceAtLeast(0))
    var pendingRemoval by remember { mutableStateOf<QueueRemoval?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var isQueueLocked by remember { mutableStateOf(Settings.shared.isQueueLocked) }

    LaunchedEffect(pendingRemoval) {
        val removal = pendingRemoval ?: return@LaunchedEffect
        delay(5_000.milliseconds)
        if (pendingRemoval == removal) pendingRemoval = null
    }

    val videoId = PlayerState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) PlayerState.fetchRelated(videoId)
    }

    val totalDuration = remember(upNext) { upNext.sumOf { it.song.duration ?: 0L } }
    val lazyListState = rememberLazyListState()
    val reorderableState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            val fromKey = from.key as? Long ?: return@rememberReorderableLazyListState
            val toKey = to.key as? Long ?: return@rememberReorderableLazyListState
            if (!isQueueLocked && !isListenTogetherGuest) PlayerState.moveQueueItem(fromKey, toKey)
        }

    val activeSeedColor = UiState.seedColor
    val isDark = colorScheme.surface.luminance() < 0.5f
    val baseDark = if (Settings.shared.isPureBlackTheme()) Color(0xFF080808) else Color(0xFF141414)
    val buttonBg =
        if (isDark) {
            activeSeedColor.copy(alpha = 0.40f).compositeOver(baseDark)
        } else {
            activeSeedColor.copy(alpha = 0.30f).compositeOver(Color.White)
        }
    val bottomToolbarBg =
        if (isDark) {
            activeSeedColor.copy(alpha = 0.45f).compositeOver(Color(0xFF181818))
        } else {
            activeSeedColor.copy(alpha = 0.30f).compositeOver(Color.White)
        }

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
        color = colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(Res.string.up_next),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            val durationStr = if (totalDuration > 0) " • ${formatQueueTime(totalDuration)}" else ""
                            Text(
                                pluralStringResource(Res.plurals.n_song, upNext.size, upNext.size) + durationStr,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                onClick = {
                                    isQueueLocked = !isQueueLocked
                                    Settings.shared.isQueueLocked = isQueueLocked
                                },
                                shape = CircleShape,
                                color = buttonBg,
                                tonalElevation = 2.dp,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isQueueLocked) MetrolistIcons.Rounded.Lock else MetrolistIcons.Rounded.LockOpen,
                                        contentDescription =
                                            stringResource(
                                                if (isQueueLocked) Res.string.unlock_queue else Res.string.lock_queue,
                                            ),
                                        tint = if (isQueueLocked) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.Close,
                                    contentDescription = stringResource(Res.string.close_queue),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                pendingRemoval?.let { removal ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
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

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (upNext.isNotEmpty()) {
                        itemsIndexed(
                            upNext,
                            key = { _, entry -> entry.key },
                        ) { index, entry ->
                            ReorderableItem(reorderableState, key = entry.key) {
                                QueueListItem(
                                    song = entry.song,
                                    colorScheme = colorScheme,
                                    index = index + 1,
                                    isActive = false,
                                    modifier =
                                        if (isQueueLocked || isListenTogetherGuest) {
                                            Modifier
                                        } else {
                                            Modifier.draggableHandle()
                                        },
                                    onClick = {
                                        PlayerState.playTrack(entry.song, queueItems)
                                    },
                                    onRemove =
                                        if (!isListenTogetherGuest && !isQueueLocked) {
                                            { pendingRemoval = PlayerState.removeQueueOccurrence(entry.key) }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }

                        item { Spacer(Modifier.height(16.dp)) }
                    }

                    item {
                        Text(
                            stringResource(Res.string.recommended),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        )
                    }

                    when {
                        PlayerState.isRelatedLoading -> {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ContainedLoadingIndicator(modifier = Modifier.width(100.dp))
                                }
                            }
                        }

                        PlayerState.relatedSongs.isEmpty() -> {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(24.dp),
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
                            itemsIndexed(
                                PlayerState.relatedSongs,
                                key = { _, song -> "rec_${song.id}" },
                            ) { _, song ->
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

            if (!isListenTogetherGuest) {
                // Mobile-style floating bottom toolbar with Sleep Timer, Shuffle, and Repeat (perfectly centered)
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = bottomToolbarBg,
                        tonalElevation = 4.dp,
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = { showSleepDialog = true },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Bedtime,
                                    contentDescription = stringResource(Res.string.sleep_timer),
                                    tint = colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = { PlayerState.toggleShuffle() },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Shuffle,
                                    contentDescription = stringResource(Res.string.shuffle),
                                    tint = if (PlayerState.shuffleEnabled) colorScheme.primary else colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    PlayerState.repeatMode =
                                        when (PlayerState.repeatMode) {
                                            RepeatMode.OFF -> RepeatMode.ALL
                                            RepeatMode.ALL -> RepeatMode.ONE
                                            RepeatMode.ONE -> RepeatMode.OFF
                                        }
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                val repeatIcon =
                                    if (PlayerState.repeatMode == RepeatMode.ONE) {
                                        MetrolistIcons.Outlined.RepeatOne
                                    } else {
                                        MetrolistIcons.Outlined.Repeat
                                    }
                                Icon(
                                    repeatIcon,
                                    contentDescription = stringResource(Res.string.repeat),
                                    tint = if (PlayerState.repeatMode != RepeatMode.OFF) colorScheme.primary else colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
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
internal fun QueueSideSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    drawerWidth: Dp = 400.dp,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sheetWidth = minOf(drawerWidth, maxWidth * 0.85f)
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(animationSpec = tween(300)),
            exit = slideOutHorizontally { it } + fadeOut(animationSpec = tween(250)),
        ) {
            DesktopQueueContent(
                onDismiss = onDismiss,
                colorScheme = colorScheme,
                modifier = Modifier.width(sheetWidth),
            )
        }
    }
}
