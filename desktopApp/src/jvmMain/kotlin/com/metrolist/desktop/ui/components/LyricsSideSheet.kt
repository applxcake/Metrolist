package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_menu
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.no_lyrics_for_this_track
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun LyricsDrawer(
    drawerOpen: Boolean,
    animatedDrawerWidth: Dp,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = { UiState.showLyricsDrawer = false },
) {
    val activeSeedColor = UiState.seedColor

    val isImmersiveBg = Settings.shared.playerBackgroundStyle != PlayerBackgroundStyle.SOLID

    val textBackgroundColor by animateColorAsState(
        targetValue =
            when (Settings.shared.playerBackgroundStyle) {
                PlayerBackgroundStyle.BLURRED_ARTWORK,
                PlayerBackgroundStyle.GRADIENT,
                PlayerBackgroundStyle.ANIMATED_GRADIENT,
                PlayerBackgroundStyle.LIQUID,
                -> Color.White

                PlayerBackgroundStyle.SOLID -> colorScheme.onSurface
            },
        label = "TextBackgroundColor",
    )

    val headerBg =
        if (isImmersiveBg) {
            Color.White.copy(alpha = 0.14f)
        } else {
            colorScheme.surfaceContainerHigh
        }
    val headerTextColor = if (isImmersiveBg) Color.White else colorScheme.onSurface
    val headerIconTint = if (isImmersiveBg) Color.White.copy(alpha = 0.85f) else colorScheme.onSurfaceVariant

    AnimatedVisibility(
        visible = drawerOpen,
        modifier = modifier.fillMaxHeight(),
        enter =
            expandHorizontally(
                expandFrom = Alignment.End,
                animationSpec = tween(durationMillis = 280, easing = EaseOutCubic),
            ) + fadeIn(animationSpec = tween(200)),
        exit =
            shrinkHorizontally(
                shrinkTowards = Alignment.End,
                animationSpec = tween(durationMillis = 250, easing = EaseOutCubic),
            ) + fadeOut(animationSpec = tween(150)),
    ) {
        Surface(
            modifier =
                Modifier
                    .width(animatedDrawerWidth)
                    .fillMaxHeight(),
            shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
            color = if (isImmersiveBg) Color.Black else colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
        ) {
            val drawerContent = @Composable {
                Column(modifier = Modifier.fillMaxSize()) {
                    var showLyricsMenu by remember { mutableStateOf(false) }
                    Surface(
                        color = headerBg,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = if (isImmersiveBg) 0.dp else 2.dp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(Res.string.lyrics),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = headerTextColor,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box {
                                    IconButton(
                                        onClick = { showLyricsMenu = !showLyricsMenu },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            MetrolistIcons.Outlined.MoreVert,
                                            contentDescription = stringResource(Res.string.lyrics_menu),
                                            modifier = Modifier.size(20.dp),
                                            tint = headerIconTint,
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
                                        onClose()
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.Close,
                                        contentDescription = stringResource(Res.string.close),
                                        modifier = Modifier.size(20.dp),
                                        tint = headerIconTint,
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        val currentSongId = PlayerState.currentTrack?.id
                        LaunchedEffect(
                            currentSongId,
                            drawerOpen,
                            Settings.shared.lyricsProviderOrder,
                            Settings.shared.lyricsEnabledProviders,
                        ) {
                            if (drawerOpen && currentSongId != null) {
                                PlayerState.currentTrack?.let { track ->
                                    val currentProvider =
                                        LyricsState.currentLyricsProvider?.let {
                                            LyricsProvider.parseTokenFromSettings(it)
                                        }
                                    val isCurrentProviderDisabled =
                                        currentProvider != null && currentProvider !in LyricsState.lyricsEnabledProviders
                                    if (LyricsState.currentLyrics == null || isCurrentProviderDisabled) {
                                        LyricsState.fetchLyrics(track, skipCache = isCurrentProviderDisabled)
                                    }
                                }
                            }
                        }
                        val isMatchingTrack = currentSongId != null && currentSongId == LyricsState.currentLyricsSongId
                        val lyricsRaw = if (isMatchingTrack) LyricsState.currentLyrics ?: "" else ""
                        val playerPos by PlayerState.playbackPosition.collectAsState(0L)
                        val castState by PlayerState.castManager.state.collectAsState()
                        val lyricsDoc = remember(lyricsRaw) { LyricsUtils.parseMlxDocument(lyricsRaw) }
                        val enrichedLyrics = if (isMatchingTrack) LyricsState.currentLyricsEntries else emptyList()
                        val lyrics =
                            remember(lyricsDoc, enrichedLyrics, isMatchingTrack) {
                                if (!isMatchingTrack) {
                                    emptyList()
                                } else {
                                    enrichedLyrics.ifEmpty {
                                        lyricsDoc?.lines
                                            ?: LyricsUtils.parseLyrics(lyricsRaw)
                                    }
                                }
                            }
                        var isSelectionMode by remember { mutableStateOf(false) }
                        val selectedIndices = remember { mutableStateListOf<Int>() }

                        val lyricsProvidedByFmt = stringResource(Res.string.lyrics_provided_by)
                        LyricsView(
                            noLyricsText = stringResource(Res.string.no_lyrics_for_this_track),
                            translationErrorText =
                                if (isMatchingTrack &&
                                    LyricsState.translationFailed
                                ) {
                                    stringResource(Res.string.error_occurred)
                                } else {
                                    null
                                },
                            autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
                            lyricsProvidedBy = { provider -> String.format(lyricsProvidedByFmt, provider) },
                            lyrics = lyrics,
                            songwriters =
                                if (isMatchingTrack) {
                                    val writers = lyricsDoc?.song?.songwriters
                                    if (!writers.isNullOrEmpty()) {
                                        writers
                                    } else {
                                        LyricsState.currentLyricsSongwriters
                                    }
                                } else {
                                    emptyList()
                                },
                            agents = if (isMatchingTrack) lyricsDoc?.agents ?: LyricsState.currentLyricsAgents else emptyMap(),
                            provider =
                                if (isMatchingTrack) {
                                    if (isLocalLyricsProvider(LyricsState.currentLyricsProvider)) {
                                        stringResource(Res.string.local)
                                    } else {
                                        LyricsState.currentLyricsProvider
                                    }
                                } else {
                                    null
                                },
                            currentPosition = playerPos,
                            timingOffsetMs = if (isMatchingTrack) LyricsState.currentLyricsOffsetMs else 0,
                            isPlaying = PlayerState.isPlaying,
                            onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.seekToPosition(pos) },
                            isLoading =
                                LyricsState.isLyricsLoading ||
                                    (currentSongId != null && currentSongId != LyricsState.currentLyricsSongId),
                            onLyricsClosed = { SkiaCacheCleaner.schedulePurge() },
                            songId = PlayerState.currentTrack?.id,
                            isCasting = castState.isConnected,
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
                            textColor = textBackgroundColor,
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

            Box(modifier = Modifier.fillMaxSize()) {
                when (Settings.shared.playerBackgroundStyle) {
                    PlayerBackgroundStyle.GRADIENT -> {
                        GradientBackground(activeSeedColor) {
                            drawerContent()
                        }
                    }

                    PlayerBackgroundStyle.ANIMATED_GRADIENT -> {
                        AnimatedGradientBackground(activeSeedColor) {
                            drawerContent()
                        }
                    }

                    PlayerBackgroundStyle.BLURRED_ARTWORK -> {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 1.6f
                                        scaleY = 1.6f
                                    }.blur(80.dp),
                        ) {
                            AsyncImage(
                                url = PlayerState.currentArtworkUrl ?: "",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                        drawerContent()
                    }

                    PlayerBackgroundStyle.LIQUID -> {
                        LiquidBackground(artworkUrl = PlayerState.currentArtworkUrl)
                        drawerContent()
                    }

                    PlayerBackgroundStyle.SOLID -> {
                        Box(modifier = Modifier.fillMaxSize().background(colorScheme.surfaceContainer)) {
                            drawerContent()
                        }
                    }
                }
            }
        }
    }
}
