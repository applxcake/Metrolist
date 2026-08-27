/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SleepTimerState
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CastDeviceDialog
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
    val isVideoModeActive by playerConnection?.isVideoModeActive?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isVideoViewerVisible by playerConnection?.isVideoViewerVisible?.collectAsState()
        ?: remember { mutableStateOf(true) }
    val castDevices by playerConnection?.castDevices?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val castState by playerConnection?.castState?.collectAsState() ?: remember { mutableStateOf(CastState()) }
    val context = LocalContext.current
    var showCastDialog by remember { mutableStateOf(false) }
    val localNetworkPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                showCastDialog = true
            } else {
                Toast.makeText(context, R.string.cast_permission_required, Toast.LENGTH_SHORT).show()
            }
        }
    var lastAudibleVolume by remember { mutableFloatStateOf(1f) }
    val showShuffle = !isListenTogetherGuest && playerType != PlayerType.VINTAGE
    val showRepeat = playerType != PlayerType.VINTAGE
    val showVideoButton =
        shouldShowVideoButton(
            isListenTogetherGuest = isListenTogetherGuest,
            musicVideosEnabled = Settings.shared.enableMusicVideos,
            hideVideoSongs = Settings.shared.hideVideoSongs,
            isVideoAvailable = isVideoAvailable,
            songId = currentSong?.id,
            musicVideoType = currentSong?.musicVideoType,
        )

    LaunchedEffect(volume) {
        if (volume > 0.01f) lastAudibleVolume = volume
    }

    Box(
        modifier = modifier.fillMaxWidth().height(controlHeight + navigationBarBottomPadding),
    ) {
        Box(modifier = Modifier.matchParentSize().clickable(onClick = onOpenQueue))
        Row(
            modifier =
                Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = navigationBarBottomPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            val sleepTimerProgress =
                if (sleepTimerState.isActive) {
                    val totalMs = sleepTimerState.totalDurationMs
                    val remainingMs = sleepTimerState.remainingMs
                    if (totalMs != null && totalMs > 0L && remainingMs != null) remainingMs.toFloat() / totalMs else null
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
                onVolumeChange = { playerConnection?.setVolume(it) },
                onShuffleClick =
                    if (showShuffle) {
                        {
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
                onVideoClick =
                    if (showVideoButton) {
                        {
                            if (currentSong?.isVideoSong == true) {
                                playerConnection?.toggleVideoViewer()
                            } else {
                                playerConnection?.toggleVideoMode()
                            }
                        }
                    } else {
                        null
                    },
                isVideoActive = if (currentSong?.isVideoSong == true) isVideoViewerVisible else isVideoModeActive,
                onFullscreenClick = onFullscreenClick,
                isFullscreen = isFullscreen,
                onCastClick =
                    if (!isListenTogetherGuest) {
                        {
                            if (
                                Build.VERSION.SDK_INT < 37 ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                showCastDialog = true
                            } else {
                                localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                            }
                        }
                    } else {
                        null
                    },
                isCasting = castState.isConnected,
                touchTarget = touchTarget,
            )

            if (isListenTogetherGuest) {
                Button(
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        if (volume > 0.01f) {
                            playerConnection?.setVolume(0f)
                        } else {
                            playerConnection?.setVolume(lastAudibleVolume.coerceAtLeast(0.25f))
                        }
                    },
                    shape = RoundedCornerShape(100.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.height(touchTarget).focusedPlayerBorder(RoundedCornerShape(100.dp)),
                ) {
                    Icon(
                        imageVector =
                            if (volume > 0.01f) {
                                MetrolistIcons.AutoMirrored.Filled.VolumeOff
                            } else {
                                MetrolistIcons.AutoMirrored.Filled.VolumeUp
                            },
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(if (volume > 0.01f) R.string.mute else R.string.unmute))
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
    if (showCastDialog) {
        CastDeviceDialog(
            devices = castDevices,
            state = castState,
            onDismiss = { showCastDialog = false },
            onStartDiscovery = { playerConnection?.startCastDiscovery() },
            onStopDiscovery = { playerConnection?.stopCastDiscovery() },
            onDeviceClick = { playerConnection?.castTo(it) },
            onDisconnect = { playerConnection?.disconnectCast() },
        )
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
    if (!isVideoAvailable) return false
    return musicVideosEnabled
}

@Composable
private fun sleepTimerContentDescription(state: SleepTimerState): String {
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
