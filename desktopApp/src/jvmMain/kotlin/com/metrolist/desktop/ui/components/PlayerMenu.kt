/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.content.ArtistState
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.utils.saveLyricsImage
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_romanization_below_lyrics
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.adjust_audio_equalizer
import com.metrolist.shared.generated.resources.ai_translation
import com.metrolist.shared.generated.resources.allow_song_to_be_liked_again
import com.metrolist.shared.generated.resources.automatic_mode
import com.metrolist.shared.generated.resources.block_artist
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_lyrics
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.details
import com.metrolist.shared.generated.resources.dislike_song
import com.metrolist.shared.generated.resources.dislike_this_song_on_youtube_music
import com.metrolist.shared.generated.resources.display_gaps_between_sections
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.edit_lyrics
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.follow_agent_positioning_hints
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.hide_lyrics
import com.metrolist.shared.generated.resources.hide_queue
import com.metrolist.shared.generated.resources.loading_provider_results
import com.metrolist.shared.generated.resources.lyrics_offset
import com.metrolist.shared.generated.resources.lyrics_respect_agent_positioning
import com.metrolist.shared.generated.resources.lyrics_share_filename
import com.metrolist.shared.generated.resources.lyrics_share_replace
import com.metrolist.shared.generated.resources.lyrics_share_save_image
import com.metrolist.shared.generated.resources.lyrics_show_translations
import com.metrolist.shared.generated.resources.manual_translate_this_track
import com.metrolist.shared.generated.resources.no_provider_results_found
import com.metrolist.shared.generated.resources.no_track_playing
import com.metrolist.shared.generated.resources.offset
import com.metrolist.shared.generated.resources.offset_ms
import com.metrolist.shared.generated.resources.positive_values_delay_lyrics
import com.metrolist.shared.generated.resources.refetch
import com.metrolist.shared.generated.resources.remove_dislike
import com.metrolist.shared.generated.resources.romanize_track
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_lyrics
import com.metrolist.shared.generated.resources.search_online
import com.metrolist.shared.generated.resources.select_to_cancel
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.share_lyrics
import com.metrolist.shared.generated.resources.show_interval_indicator
import com.metrolist.shared.generated.resources.show_lyrics
import com.metrolist.shared.generated.resources.show_queue
import com.metrolist.shared.generated.resources.sleep_label
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.song_artists
import com.metrolist.shared.generated.resources.song_title
import com.metrolist.shared.generated.resources.sources
import com.metrolist.shared.generated.resources.stop_music_after_set_time
import com.metrolist.shared.generated.resources.stopping_after_current_song
import com.metrolist.shared.generated.resources.suggest_to_host
import com.metrolist.shared.generated.resources.tempo_and_pitch
import com.metrolist.shared.generated.resources.view_album
import com.metrolist.shared.generated.resources.view_artist
import com.metrolist.shared.generated.resources.view_song_info
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.TempoPitchControls
import com.metrolist.shared.ui.components.lyrics.LyricsShareDialog
import com.metrolist.shared.ui.equalizer.EqualizerDialog
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.LyricsSearchDialog
import com.metrolist.shared.ui.menu.MediaContextMenu
import com.metrolist.shared.ui.theme.ComponentShapes
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun LyricsActionsMenuCard(
    expanded: Boolean,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentTrack = PlayerState.currentTrack
    var showShareDialog by remember(currentTrack?.id) { mutableStateOf(false) }
    val saveImageTitle = stringResource(Res.string.lyrics_share_save_image)
    val imageFilename = stringResource(Res.string.lyrics_share_filename)
    val replaceImageMessage = stringResource(Res.string.lyrics_share_replace)
    if (showShareDialog && currentTrack != null) {
        LyricsShareDialog(
            lyrics = LyricsState.currentLyricsEntries,
            songId = currentTrack.id,
            title = currentTrack.title,
            artist = currentTrack.artists.joinToString { it.name },
            artworkUrl = PlayerState.currentArtworkUrl,
            exportLabel = saveImageTitle,
            onExport = { saveLyricsImage(it, saveImageTitle, replaceImageMessage, imageFilename) },
            onShareText = AppState::copyToClipboard,
            onDismiss = { showShareDialog = false },
        )
    }
    var respectAgentPositioning by remember { mutableStateOf(Settings.shared.respectAgentPositioning) }
    var showIntervalIndicator by remember { mutableStateOf(true) }
    var romanizeChecked by remember { mutableStateOf(Settings.shared.lyricsRomanizationEnabled) }
    var aiTranslationChecked by remember { mutableStateOf(Settings.shared.lyricsAiTranslationEnabled) }
    var showTranslationsChecked by remember { mutableStateOf(Settings.shared.lyricsShowTranslations) }

    // --- Edit Lyrics Dialog ---
    var showEditDialog by remember { mutableStateOf(false) }
    var editText by remember { mutableStateOf("") }
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(PlayerState.currentTrack?.title ?: stringResource(Res.string.edit_lyrics)) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    singleLine = false,
                    label = { Text(stringResource(Res.string.edit_lyrics)) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    PlayerState.currentTrack?.let { LyricsState.saveCustomLyrics(it, editText) }
                    showEditDialog = false
                }) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }

    var showSearchDialog by remember { mutableStateOf(false) }
    var showProviderDialog by remember { mutableStateOf(false) }
    if (showSearchDialog) {
        LyricsSearchDialog(
            initialTitle = PlayerState.currentTrack?.title.orEmpty(),
            initialArtist =
                PlayerState.currentTrack
                    ?.artists
                    ?.joinToString { it.name }
                    .orEmpty(),
            onDismiss = { showSearchDialog = false },
            onSearch = { title, artist ->
                PlayerState.currentTrack?.let { LyricsState.fetchProviderResults(it, title, artist) }
                showSearchDialog = false
                showProviderDialog = true
            },
        )
    }

    var showOffsetDialog by remember { mutableStateOf(false) }
    var pendingOffsetMs by remember(LyricsState.currentLyricsOffsetMs) {
        mutableIntStateOf(LyricsState.currentLyricsOffsetMs)
    }
    if (showOffsetDialog) {
        AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text(stringResource(Res.string.lyrics_offset)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.offset_ms, pendingOffsetMs), style = MaterialTheme.typography.headlineSmall)
                    Slider(
                        value = pendingOffsetMs.toFloat(),
                        onValueChange = { pendingOffsetMs = (it / 50f).roundToInt() * 50 },
                        valueRange = -3000f..3000f,
                        steps = 119,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(Res.string.positive_values_delay_lyrics), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    LyricsState.updateLyricsOffset(pendingOffsetMs)
                    showOffsetDialog = false
                }) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showOffsetDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }

    if (showProviderDialog) {
        AlertDialog(
            onDismissRequest = { showProviderDialog = false },
            title = { Text(stringResource(Res.string.choose_lyrics)) },
            text = {
                when {
                    LyricsState.isProviderResultsLoading && LyricsState.providerResults.isEmpty() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(stringResource(Res.string.loading_provider_results), style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    LyricsState.providerResults.isEmpty() -> {
                        Text(stringResource(Res.string.no_provider_results_found))
                    }

                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (LyricsState.isProviderResultsLoading) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = stringResource(Res.string.loading_provider_results),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            LyricsState.providerResults.forEach { result ->
                                Surface(
                                    onClick = {
                                        PlayerState.currentTrack?.let { LyricsState.selectProviderResult(it, result) }
                                        showProviderDialog = false
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(result.providerName, fontWeight = FontWeight.Bold)
                                        Text(
                                            result.timingKind.name
                                                .lowercase()
                                                .replace('_', ' '),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showProviderDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }

    val transition = updateTransition(targetState = expanded, label = "LyricsMenuTransition")
    if (!transition.currentState && !transition.targetState) return

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(-8, 8),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        transition.AnimatedVisibility(
            visible = { it },
            enter =
                fadeIn(
                    animationSpec =
                        androidx.compose.animation.core
                            .spring(dampingRatio = 0.82f, stiffness = 400f),
                ) +
                    scaleIn(
                        animationSpec =
                            androidx.compose.animation.core
                                .spring(dampingRatio = 0.75f, stiffness = 420f),
                        initialScale = 0.70f,
                        transformOrigin =
                            androidx.compose.ui.graphics
                                .TransformOrigin(1.0f, 0.0f),
                    ),
            exit =
                fadeOut(
                    animationSpec =
                        androidx.compose.animation.core
                            .spring(dampingRatio = 0.8f, stiffness = 600f),
                ) +
                    scaleOut(
                        animationSpec =
                            androidx.compose.animation.core
                                .spring(dampingRatio = 0.8f, stiffness = 600f),
                        targetScale = 0.70f,
                        transformOrigin =
                            androidx.compose.ui.graphics
                                .TransformOrigin(1.0f, 0.0f),
                    ),
        ) {
            Surface(
                modifier = modifier.width(320.dp),
                shape = ComponentShapes.MenuExteriorShape,
                color = colorScheme.surfaceContainerLow,
                shadowElevation = 4.dp,
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(vertical = 8.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    // Action grid: Edit, Refetch, Search, Copy
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LyricsActionChip(
                            icon = MetrolistIcons.Outlined.Edit,
                            label = stringResource(Res.string.edit),
                            colorScheme = colorScheme,
                            modifier = Modifier.weight(1f),
                        ) {
                            editText = LyricsState.currentLyrics.orEmpty()
                            showEditDialog = true
                        }
                        LyricsActionChip(
                            icon = MetrolistIcons.Outlined.Cached,
                            label = stringResource(Res.string.refetch),
                            colorScheme = colorScheme,
                            modifier = Modifier.weight(1f),
                        ) {
                            PlayerState.currentTrack?.let { LyricsState.fetchLyrics(it, skipCache = true) }
                            onDismiss()
                        }
                        LyricsActionChip(
                            icon = MetrolistIcons.Outlined.Search,
                            label = stringResource(Res.string.search),
                            colorScheme = colorScheme,
                            modifier = Modifier.weight(1f),
                        ) {
                            showSearchDialog = true
                        }
                        LyricsActionChip(
                            icon = MetrolistIcons.Outlined.ContentCopy,
                            label = stringResource(Res.string.copy),
                            colorScheme = colorScheme,
                            modifier = Modifier.weight(1f),
                        ) {
                            val text = LyricsUtils.toPlainText(LyricsState.currentLyricsEntries)
                            if (text.isNotBlank()) {
                                AppState.copyToClipboard(text)
                            }
                            onDismiss()
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (currentTrack?.id == LyricsState.currentLyricsSongId &&
                            LyricsState.currentLyricsEntries.any { it.text.isNotBlank() }
                        ) {
                            LyricsActionChip(
                                icon = MetrolistIcons.Outlined.Share,
                                label = stringResource(Res.string.share_lyrics),
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                            ) { showShareDialog = true }
                        }
                        if (LyricsState.currentLyricsEntries.any { it.time > 0L }) {
                            LyricsActionChip(
                                icon = MetrolistIcons.Default.Speed,
                                label = stringResource(Res.string.offset),
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                            ) {
                                pendingOffsetMs = LyricsState.currentLyricsOffsetMs
                                showOffsetDialog = true
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = colorScheme.onSurface.copy(alpha = 0.12f),
                    )

                    // Settings toggles
                    LyricsToggleRow(
                        icon = MetrolistIcons.Outlined.Edit,
                        title = stringResource(Res.string.lyrics_respect_agent_positioning),
                        subtitle = stringResource(Res.string.follow_agent_positioning_hints),
                        checked = respectAgentPositioning,
                        colorScheme = colorScheme,
                        onCheckedChange = {
                            respectAgentPositioning = it
                            Settings.shared.respectAgentPositioning = it
                        },
                    )

                    LyricsToggleRow(
                        icon = MetrolistIcons.Outlined.Edit,
                        title = stringResource(Res.string.show_interval_indicator),
                        subtitle = stringResource(Res.string.display_gaps_between_sections),
                        checked = showIntervalIndicator,
                        colorScheme = colorScheme,
                        onCheckedChange = { showIntervalIndicator = it },
                    )

                    LyricsToggleRow(
                        icon = MetrolistIcons.Outlined.Translate,
                        title = stringResource(Res.string.ai_translation),
                        subtitle =
                            if (Settings.shared.lyricsAiActivationMode ==
                                "Manual"
                            ) {
                                stringResource(Res.string.manual_translate_this_track)
                            } else {
                                stringResource(Res.string.automatic_mode)
                            },
                        checked = aiTranslationChecked,
                        enabled = Settings.shared.lyricsAiTranslationEnabled,
                        colorScheme = colorScheme,
                        onCheckedChange = {
                            aiTranslationChecked = it
                            Settings.shared.lyricsAiTranslationEnabled = it
                        },
                    )

                    if (LyricsState.currentLyricsEntries.any { !it.translatedText.isNullOrBlank() }) {
                        LyricsToggleRow(
                            icon = MetrolistIcons.Outlined.Translate,
                            title = stringResource(Res.string.lyrics_show_translations),
                            checked = showTranslationsChecked,
                            colorScheme = colorScheme,
                            onCheckedChange = {
                                showTranslationsChecked = it
                                Settings.shared.lyricsShowTranslations = it
                            },
                        )
                    }

                    LyricsToggleRow(
                        icon = MetrolistIcons.Outlined.Translate,
                        title = stringResource(Res.string.romanize_track),
                        subtitle = stringResource(Res.string.add_romanization_below_lyrics),
                        checked = romanizeChecked,
                        colorScheme = colorScheme,
                        onCheckedChange = {
                            romanizeChecked = it
                            Settings.shared.lyricsRomanizationEnabled = it
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsActionChip(
    icon: ImageVector,
    label: String,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun LyricsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val contentAlpha = if (enabled) 1f else 0.5f
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary.copy(alpha = contentAlpha),
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(),
                )
            }
        }
        ExpressiveSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
fun PlayerMenuPanel(
    expanded: Boolean = true,
    offset: DpOffset = DpOffset.Zero,
    anchorOffset: DpOffset = DpOffset.Zero,
    animated: Boolean = true,
    onDismiss: () -> Unit,
    onShowAddToPlaylistDialog: () -> Unit,
    onShowDetailsDialog: (() -> Unit)?,
    onShowSleepTimerDialog: (() -> Unit)?,
    onToggleQueue: (() -> Unit)? = null,
    isQueueActive: Boolean = false,
    onToggleLyrics: (() -> Unit)? = null,
    isLyricsActive: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
) {
    val currentTrack = PlayerState.currentTrack
    val listenTogetherManager = ListenTogetherState.listenTogetherManager
    val isInListenTogetherRoom by listenTogetherManager.isInRoom.collectAsState()
    val listenTogetherRole by listenTogetherManager.role.collectAsState()
    val isListenTogetherGuest =
        PlayerState.isListenTogetherGuest() ||
            (isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST)
    var showTempoPitch by remember { mutableStateOf(false) }
    val speed by PlayerState.player.playbackSpeed.collectAsState()
    val pitch by PlayerState.player.playbackPitch.collectAsState()
    if (showTempoPitch) {
        AlertDialog(
            onDismissRequest = { showTempoPitch = false },
            title = { Text(stringResource(Res.string.tempo_and_pitch)) },
            text = {
                TempoPitchControls(
                    speed,
                    pitch,
                    PlayerState::setPlaybackSpeed,
                    PlayerState::setPlaybackPitch,
                    speedEnabled = !isInListenTogetherRoom,
                    onDone = { showTempoPitch = false },
                )
            },
            confirmButton = {},
        )
    }
    var showEqualizer by remember { mutableStateOf(false) }
    if (showEqualizer) {
        EqualizerDialog(
            onDismiss = { showEqualizer = false },
            onOpenSystemEqualizer = null,
            rememberProfilePicker = { onPicked ->
                val scope = rememberCoroutineScope()
                return@EqualizerDialog {
                    scope.launch {
                        val file = runCatching { FileKit.openFilePicker(type = FileKitType.File(listOf("txt"))) }.getOrNull()?.file
                        if (file != null) {
                            // Profiles are a few hundred bytes; anything large is not one.
                            val content = withContext(Dispatchers.IO) { file.takeIf { it.length() <= 1_000_000 }?.readText().orEmpty() }
                            onPicked(file.name, content)
                        }
                    }
                }
            },
        )
    }
    val sleepActive = PlayerState.sleepTimerEnabled
    MediaContextMenu(
        expanded = expanded,
        offset = offset,
        anchorOffset = anchorOffset,
        animated = animated,
        onDismiss = onDismiss,
        title = currentTrack?.title ?: stringResource(Res.string.no_track_playing),
        subtitle = currentTrack?.artists?.joinToString(", ") { it.displayName },
        thumbnail = PlayerState.currentArtworkUrl,
        isExplicit = currentTrack?.isExplicit == true,
        primaryActions =
            listOfNotNull(
                currentTrack?.let {
                    PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, stringResource(Res.string.add_to_playlist)) {
                        onShowAddToPlaylistDialog()
                        onDismiss()
                    }
                },
                currentTrack?.let { track ->
                    PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share)) {
                        AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                        onDismiss()
                    }
                },
            ),
        actionGroups =
            listOf(
                buildList {
                    currentTrack?.artists?.filter { it.id != null }?.forEach { artist ->
                        add(
                            PlayerMenuAction(
                                MetrolistIcons.Outlined.Person,
                                if (currentTrack.artists.count { it.id != null } ==
                                    1
                                ) {
                                    stringResource(Res.string.view_artist)
                                } else {
                                    stringResource(Res.string.view_artist) +
                                        " ${artist.displayName}"
                                },
                                artist.displayName,
                            ) {
                                ArtistState.fetchArtistData(requireNotNull(artist.id))
                                onDismiss()
                            },
                        )
                    }
                    val album = currentTrack?.album
                    album?.id?.let { albumId ->
                        add(
                            PlayerMenuAction(MetrolistIcons.Outlined.Album, stringResource(Res.string.view_album), album.name) {
                                PlaylistAlbumState.fetchAlbumData(albumId)
                                onDismiss()
                            },
                        )
                    }
                },
                listOfNotNull(
                    currentTrack?.let { track ->
                        val isDisliked = PlayerState.isDisliked(track.id)
                        PlayerMenuAction(
                            if (isDisliked) MetrolistIcons.Filled.ThumbDown else MetrolistIcons.Outlined.ThumbDown,
                            if (isDisliked) {
                                stringResource(Res.string.remove_dislike)
                            } else {
                                stringResource(Res.string.dislike_song)
                            },
                            if (isDisliked) {
                                stringResource(Res.string.allow_song_to_be_liked_again)
                            } else {
                                stringResource(Res.string.dislike_this_song_on_youtube_music)
                            },
                        ) {
                            PlayerState.toggleDislike(track)
                            onDismiss()
                        }
                    },
                    currentTrack?.artists?.firstOrNull { it.id != null }?.let { artist ->
                        PlayerMenuAction(MetrolistIcons.Outlined.Block, stringResource(Res.string.block_artist), artist.displayName) {
                            PlayerState.blockArtist(artist)
                            onDismiss()
                        }
                    },
                ),
                listOfNotNull(
                    PlayerMenuAction(
                        MetrolistIcons.Outlined.BarChart,
                        stringResource(Res.string.equalizer),
                        stringResource(Res.string.adjust_audio_equalizer),
                    ) {
                        showEqualizer = true
                    },
                    PlayerMenuAction(MetrolistIcons.Outlined.Tune, stringResource(Res.string.tempo_and_pitch)) {
                        showTempoPitch = true
                    },
                    onShowDetailsDialog?.let { action ->
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Info,
                            stringResource(Res.string.details),
                            stringResource(Res.string.view_song_info),
                        ) {
                            action()
                            onDismiss()
                        }
                    },
                    (onShowSleepTimerDialog != null || sleepActive).takeIf { it }?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Bedtime,
                            when {
                                PlayerState.sleepTimerStopAfterCurrentSong -> {
                                    stringResource(Res.string.stopping_after_current_song)
                                }

                                sleepActive -> {
                                    stringResource(Res.string.sleep_label) +
                                        ": ${formatSleepTime(PlayerState.sleepTimerTimeLeftMs)}"
                                }

                                else -> {
                                    stringResource(Res.string.sleep_timer)
                                }
                            },
                            if (sleepActive) {
                                stringResource(
                                    Res.string.select_to_cancel,
                                )
                            } else {
                                stringResource(Res.string.stop_music_after_set_time)
                            },
                        ) {
                            if (sleepActive) PlayerState.clearSleepTimer() else onShowSleepTimerDialog?.invoke()
                            onDismiss()
                        }
                    },
                    currentTrack?.let { track -> songDownloadAction(track, onDismiss) },
                ),
                listOfNotNull(
                    currentTrack?.takeIf { isListenTogetherGuest }?.let { track ->
                        PlayerMenuAction(
                            MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                            stringResource(Res.string.suggest_to_host),
                        ) {
                            ListenTogetherState.suggestTrack(track)
                            onDismiss()
                        }
                    },
                ),
                listOfNotNull(
                    onToggleQueue?.let { toggle ->
                        val queueIcon =
                            if (isQueueActive) {
                                MetrolistIcons.AutoMirrored.Filled.QueueMusic
                            } else {
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic
                            }
                        val queueLabel =
                            if (isQueueActive) {
                                stringResource(Res.string.hide_queue)
                            } else {
                                stringResource(Res.string.show_queue)
                            }
                        PlayerMenuAction(queueIcon, queueLabel) {
                            toggle()
                            onDismiss()
                        }
                    },
                    onToggleLyrics?.let { toggle ->
                        val lyricsLabel =
                            if (isLyricsActive) {
                                stringResource(Res.string.hide_lyrics)
                            } else {
                                stringResource(Res.string.show_lyrics)
                            }
                        PlayerMenuAction(MetrolistIcons.Filled.Lyrics, lyricsLabel) {
                            toggle()
                            onDismiss()
                        }
                    },
                    onToggleFullscreen?.let { toggle ->
                        val fullscreenIcon =
                            if (isFullscreen) {
                                MetrolistIcons.Outlined.FullscreenExit
                            } else {
                                MetrolistIcons.Outlined.Fullscreen
                            }
                        val fullscreenLabel =
                            if (isFullscreen) {
                                stringResource(Res.string.exit_fullscreen)
                            } else {
                                stringResource(Res.string.fullscreen)
                            }
                        PlayerMenuAction(fullscreenIcon, fullscreenLabel) {
                            toggle()
                            onDismiss()
                        }
                    },
                ),
            ),
    )
}

private fun formatSleepTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}
