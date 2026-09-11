/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SleepTimerState
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.youtube.playback.PlaybackResource
import timber.log.Timber

@Composable
internal fun Modifier.focusedPlayerBorder(shape: Shape): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) 2.dp else 0.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun PlayerBottomControls(
    sleepTimerState: SleepTimerState,
    onShowSleepTimerChange: (Boolean) -> Unit,
    isShuffleOn: Boolean,
    onToggleShuffle: () -> Unit,
    repeatMode: Int,
    onToggleRepeat: () -> Unit,
    navigationBarBottomPadding: Dp,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    isLyricsVisible: Boolean,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    isVideoAvailable: Boolean = false,
    onFullscreenClick: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    modifier: Modifier = Modifier,
    isListenTogetherGuest: Boolean = false,
    playerType: PlayerType = Settings.shared.playerType,
    controlHeight: Dp = QueuePeekHeight,
    touchTarget: Dp = 40.dp,
) {
    val hapticManager = rememberHapticManager()
    val playerConnection = LocalPlayerConnection.current
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val currentSong by playerConnection?.currentSong?.collectAsState() ?: remember { mutableStateOf(null) }
    var lastAudibleVolume by remember { mutableFloatStateOf(1f) }
    val showShuffle = !isListenTogetherGuest && playerType != PlayerType.VINTAGE
    val showRepeat = playerType != PlayerType.VINTAGE

    LaunchedEffect(volume) {
        if (volume > 0.01f) lastAudibleVolume = volume
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        onOpenQueue()
                    },
                ).padding(bottom = navigationBarBottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Drag indicator
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier =
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val sleepTimerProgress =
                if (sleepTimerState.isActive) {
                    val totalMs = sleepTimerState.totalDurationMs
                    val remainingMs = sleepTimerState.remainingMs
                    if (totalMs != null && totalMs > 0L && remainingMs != null) {
                        remainingMs.toFloat() / totalMs
                    } else {
                        null
                    }
                } else {
                    null
                }

            PlayerConnectedButtonGroup(
                onQueueClick = onOpenQueue,
                onLyricsClick = {
                    Timber.tag("Haptics").d("Trigger PlayerScreen lyrics button click")
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onIsLyricsVisibleChange(!isLyricsVisible)
                },
                isLyricsActive = isLyricsVisible,
                isQueueActive = false,
                modifier = Modifier,
                compact = false,
                volume = volume,
                onVolumeChange = { newVolume -> playerConnection?.setVolume(newVolume) },
                onShuffleClick =
                    if (showShuffle) {
                        {
                            Timber.tag("Haptics").d("Trigger PlayerScreen shuffle button click")
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            onToggleShuffle()
                        }
                    } else {
                        null
                    },
                isShuffled = isShuffleOn,
                onRepeatClick =
                    if (showRepeat) {
                        {
                            Timber.tag("Haptics").d("Trigger PlayerScreen repeat button click")
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            onToggleRepeat()
                        }
                    } else {
                        null
                    },
                repeatMode =
                    when (repeatMode) {
                        1 -> RepeatMode.ONE
                        2 -> RepeatMode.ALL
                        else -> RepeatMode.OFF
                    },
                onSleepTimerClick =
                    if (!isListenTogetherGuest) {
                        {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            onShowSleepTimerChange(true)
                        }
                    } else {
                        null
                    },
                isSleepTimerActive = sleepTimerState.isActive,
                sleepTimerProgress = sleepTimerProgress,
                sleepTimerContentDescription = sleepTimerContentDescription(sleepTimerState),
                touchTarget = touchTarget,
            )

            // Right row with meatballs (and guest volume if applicable)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isListenTogetherGuest) {
                    IconButton(
                        onClick = {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            if (volume > 0.01f) {
                                playerConnection?.setVolume(0f)
                            } else {
                                playerConnection?.setVolume(lastAudibleVolume.coerceAtLeast(0.25f))
                            }
                        },
                        modifier = Modifier.size(touchTarget),
                    ) {
                        Icon(
                            imageVector =
                                if (volume > 0.01f) {
                                    MetrolistIcons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    MetrolistIcons.AutoMirrored.Filled.VolumeUp
                                },
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        onShowPlayerMenu()
                    },
                    shape = CircleShape,
                    modifier = Modifier.size(touchTarget).focusedPlayerBorder(CircleShape),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

internal fun shouldShowVideoButton(
    isListenTogetherGuest: Boolean,
    musicVideosEnabled: Boolean,
    hideVideoSongs: Boolean,
    isVideoAvailable: Boolean,
    songId: String?,
    musicVideoType: String?,
): Boolean {
    if (isListenTogetherGuest) return false
    if (hideVideoSongs) return false
    if (songId == null) return false
    if (parseMusicVideoType(musicVideoType) == MusicVideoType.PODCAST_EPISODE) return false
    if (songId.startsWith("local_")) return false
    val alreadyVideo = isVideoType(musicVideoType)
    if (alreadyVideo) return true
    return isVideoAvailable || musicVideosEnabled
}

@Composable
internal fun sleepTimerContentDescription(state: SleepTimerState): String {
    val remainingMs = state.remainingMs?.takeIf { state.isActive } ?: return stringResource(R.string.sleep_timer)
    val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val duration =
        when {
            hours > 0L && minutes > 0L -> {
                stringResource(
                    R.string.hours_and_minutes,
                    pluralStringResource(R.plurals.hours, hours.toInt(), hours),
                    pluralStringResource(R.plurals.minutes, minutes.toInt(), minutes),
                )
            }

            hours > 0L -> {
                pluralStringResource(R.plurals.hours, hours.toInt(), hours)
            }

            totalMinutes > 0L -> {
                pluralStringResource(R.plurals.minutes, totalMinutes.toInt(), totalMinutes)
            }

            else -> {
                stringResource(R.string.less_than_one_minute)
            }
        }
    return stringResource(R.string.sleep_timer_remaining, duration)
}
