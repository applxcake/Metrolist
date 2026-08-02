package com.metrolist.android.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.metrolist.android.R
import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import kotlin.math.roundToInt

private enum class MiniPlayerBg(
    @StringRes val labelRes: Int,
) {
    DEFAULT(R.string.themed),
    BLURRED_ARTWORK(R.string.blurred_artwork),
    GRADIENT(R.string.gradient),
    SOLID_BLACK(R.string.solid_black),
}

@Composable
fun PlayerStyleScreen(onNavigateBack: () -> Unit) {
    val playerThumbnailStyle = Settings.shared.playerThumbnailStyle
    val usesFullscreenThumbnail = playerThumbnailStyle == PlayerThumbnailStyle.FULLSCREEN

    LaunchedEffect(usesFullscreenThumbnail) {
        if (usesFullscreenThumbnail && Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.ANIMATED_GRADIENT) {
            Settings.shared.playerBackgroundStyle = PlayerBackgroundStyle.GRADIENT
        }
    }

    val playerBackgroundOptions =
        if (usesFullscreenThumbnail) {
            PlayerBackgroundStyle.entries.filter { it != PlayerBackgroundStyle.ANIMATED_GRADIENT }
        } else {
            PlayerBackgroundStyle.entries
        }

    SettingsSubScreen(
        title = stringResource(R.string.appearance_player_style),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.layout),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_thumbnail_style),
                        options = PlayerThumbnailStyle.entries,
                        selectedOption = Settings.shared.playerThumbnailStyle,
                        optionToString = { stringResource(it.labelRes()) },
                        onOptionSelected = { style ->
                            Settings.shared.playerThumbnailStyle = style
                            if (
                                style == PlayerThumbnailStyle.FULLSCREEN &&
                                Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.ANIMATED_GRADIENT
                            ) {
                                Settings.shared.playerBackgroundStyle = PlayerBackgroundStyle.GRADIENT
                            }
                        },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_type),
                        options = PlayerType.entries,
                        selectedOption = Settings.shared.playerType,
                        optionToString = { stringResource(it.labelRes()) },
                        onOptionSelected = { Settings.shared.playerType = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.immersive_player),
                        description = stringResource(R.string.immersive_player_description),
                        checked = Settings.shared.immersivePlayer,
                        onCheckedChange = { Settings.shared.immersivePlayer = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.use_rounded_rect_play_button),
                        checked = Settings.shared.useRoundedRectPlayButton,
                        onCheckedChange = { Settings.shared.useRoundedRectPlayButton = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.background),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_background_style),
                        options = playerBackgroundOptions,
                        selectedOption =
                            if (
                                usesFullscreenThumbnail &&
                                Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.ANIMATED_GRADIENT
                            ) {
                                PlayerBackgroundStyle.GRADIENT
                            } else {
                                Settings.shared.playerBackgroundStyle
                            },
                        optionToString = { stringResource(it.labelRes()) },
                        onOptionSelected = { Settings.shared.playerBackgroundStyle = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.progress_bar),
            items = listOf(SliderStyleSettingsItem()),
        )
    }
}

@Composable
fun PlayerArtworkSettingsScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.artwork),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.artwork_sources),
            items =
                buildList {
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.apple_music_artwork_title),
                            description = stringResource(R.string.apple_music_artwork_description),
                            checked = Settings.shared.enableAppleMusicArtwork,
                            onCheckedChange = { Settings.shared.enableAppleMusicArtwork = it },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.enable_animated_covers),
                            description = stringResource(R.string.enable_animated_covers_desc),
                            checked = Settings.shared.enableAnimatedCovers,
                            onCheckedChange = { Settings.shared.enableAnimatedCovers = it },
                        ),
                    )
                    add(
                        ListChooserSettingsItem(
                            title = stringResource(R.string.animated_cover_resolution),
                            options = AnimatedCoverResolution.entries,
                            selectedOption = Settings.shared.animatedCoverResolution,
                            optionToString = { stringResource(it.labelRes()) },
                            enabled = Settings.shared.enableAnimatedCovers,
                            onOptionSelected = { Settings.shared.animatedCoverResolution = it },
                        ),
                    )
                },
        )
    }
}

@Composable
fun MiniPlayerStyleSettingsScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.appearance_mini_player),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_style),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_mini_player_type),
                        options = MiniPlayerType.entries,
                        selectedOption = Settings.shared.miniPlayerType,
                        optionToString = { stringResource(it.labelRes()) },
                        onOptionSelected = { Settings.shared.miniPlayerType = it },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_background_style),
                        options = MiniPlayerBg.entries,
                        selectedOption =
                            runCatching { MiniPlayerBg.valueOf(Settings.shared.miniPlayerBackgroundStyle) }
                                .getOrDefault(MiniPlayerBg.DEFAULT),
                        optionToString = { stringResource(it.labelRes) },
                        onOptionSelected = { Settings.shared.miniPlayerBackgroundStyle = it.name },
                    ),
                ),
        )
    }
}

@Composable
private fun SliderStyleSettingsItem(): SettingsSubScreenItem {
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        SliderStyleDialog(onDismiss = { showDialog = false })
    }

    return SettingsSubScreenItem(
        title = stringResource(R.string.slider_style),
        description = stringResource(Settings.shared.sliderStyle.labelRes()),
        onClick = { showDialog = true },
    )
}

@Composable
private fun SliderStyleDialog(onDismiss: () -> Unit) {
    var pendingStyle by remember { mutableStateOf(Settings.shared.sliderStyle.toLegacyStyle()) }
    var pendingThickness by remember {
        mutableFloatStateOf(Settings.shared.sliderTrackThicknessDp.coerceIn(2f, 10f))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier =
                    Modifier
                        .heightIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
            ) {
                Text(
                    text = stringResource(R.string.slider_style),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SliderStyleOption(
                        style = SliderStyle.DEFAULT,
                        selected = pendingStyle == SliderStyle.DEFAULT,
                        thickness = pendingThickness,
                        onClick = { pendingStyle = SliderStyle.DEFAULT },
                        modifier = Modifier.weight(1f),
                    )
                    SliderStyleOption(
                        style = SliderStyle.WAVY,
                        selected = pendingStyle == SliderStyle.WAVY,
                        thickness = pendingThickness,
                        onClick = { pendingStyle = SliderStyle.WAVY },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SliderStyleOption(
                        style = SliderStyle.SLIM,
                        selected = pendingStyle == SliderStyle.SLIM,
                        thickness = pendingThickness,
                        onClick = { pendingStyle = SliderStyle.SLIM },
                        modifier = Modifier.weight(1f),
                    )
                    SliderStyleOption(
                        style = SliderStyle.SQUIGGLY,
                        selected = pendingStyle == SliderStyle.SQUIGGLY,
                        thickness = pendingThickness,
                        onClick = { pendingStyle = SliderStyle.SQUIGGLY },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.slider_track_thickness),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${pendingThickness.roundToInt()} dp",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Slider(
                    value = pendingThickness,
                    onValueChange = { pendingThickness = it },
                    valueRange = 2f..10f,
                    steps = 7,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            Settings.shared.sliderStyle = pendingStyle
                            Settings.shared.sliderTrackThicknessDp = pendingThickness
                            onDismiss()
                        },
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderStyleOption(
    style: SliderStyle,
    selected: Boolean,
    thickness: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier =
            modifier
                .aspectRatio(1f)
                .border(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                ).selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.RadioButton,
                ).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(4.dp))
        SliderStylePreview(
            style = style,
            trackThickness = thickness,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
            enabled = false,
        )
        Text(
            text = stringResource(style.labelRes()),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SliderStylePreview(
    style: SliderStyle,
    trackThickness: Float,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var value by remember { mutableFloatStateOf(0.6f) }
    val thickness = trackThickness.dp
    val defaultColors = SliderDefaults.colors()
    val colors =
        SliderDefaults.colors(
            disabledThumbColor = defaultColors.thumbColor,
            disabledActiveTrackColor = defaultColors.activeTrackColor,
            disabledActiveTickColor = defaultColors.activeTickColor,
            disabledInactiveTrackColor = defaultColors.inactiveTrackColor,
            disabledInactiveTickColor = defaultColors.inactiveTickColor,
        )
    val previewModifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp)
    when (style) {
        SliderStyle.LINEAR_WAVY, SliderStyle.WAVY -> {
            WavySlider(
                value = value,
                onValueChange = { value = it },
                modifier = previewModifier,
                colors = colors,
                strokeWidth = thickness,
                enabled = enabled,
            )
        }

        SliderStyle.SQUIGGLY -> {
            SquigglySlider(
                value = value,
                onValueChange = { value = it },
                modifier = previewModifier,
                colors = colors,
                strokeWidth = thickness,
                enabled = enabled,
            )
        }

        SliderStyle.LINEAR, SliderStyle.SLIM -> {
            Slider(
                value = value,
                onValueChange = { value = it },
                modifier = previewModifier,
                colors = colors,
                enabled = enabled,
                thumb = {},
                track = { state -> PlayerSliderTrack(state, colors = colors, trackHeight = thickness) },
            )
        }

        SliderStyle.DEFAULT -> {
            Slider(
                value = value,
                onValueChange = { value = it },
                modifier = previewModifier,
                colors = colors,
                enabled = enabled,
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        modifier = Modifier.height(thickness),
                        colors = colors,
                    )
                },
            )
        }
    }
}

@StringRes
private fun PlayerBackgroundStyle.labelRes(): Int =
    when (this) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> R.string.blurred_artwork
        PlayerBackgroundStyle.SOLID -> R.string.solid_color
        PlayerBackgroundStyle.GRADIENT -> R.string.gradient
        PlayerBackgroundStyle.ANIMATED_GRADIENT -> R.string.animated_gradient
        PlayerBackgroundStyle.LIQUID -> R.string.liquid
    }

@StringRes
private fun PlayerThumbnailStyle.labelRes(): Int =
    when (this) {
        PlayerThumbnailStyle.COMPACT -> R.string.compact_rounded
        PlayerThumbnailStyle.FULLSCREEN -> R.string.full_screen
    }

@StringRes
private fun SliderStyle.labelRes(): Int =
    when (this) {
        SliderStyle.DEFAULT -> R.string.slider
        SliderStyle.WAVY -> R.string.wavy
        SliderStyle.SLIM -> R.string.slim
        SliderStyle.SQUIGGLY -> R.string.squiggly
        SliderStyle.LINEAR -> R.string.linear
        SliderStyle.LINEAR_WAVY -> R.string.linear_wavy
    }

private fun SliderStyle.toLegacyStyle(): SliderStyle =
    when (this) {
        SliderStyle.LINEAR -> SliderStyle.SLIM
        SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
        else -> this
    }

@StringRes
private fun PlayerType.labelRes(): Int =
    when (this) {
        PlayerType.MODERN -> R.string.player_type_modern
        PlayerType.VINTAGE -> R.string.player_type_vintage
    }

@StringRes
private fun MiniPlayerType.labelRes(): Int =
    when (this) {
        MiniPlayerType.MODERN -> R.string.player_type_modern
        MiniPlayerType.VINTAGE -> R.string.player_type_vintage
    }

@StringRes
private fun AnimatedCoverResolution.labelRes(): Int =
    when (this) {
        AnimatedCoverResolution.LOW_360 -> R.string.animated_cover_resolution_low
        AnimatedCoverResolution.MEDIUM_720 -> R.string.animated_cover_resolution_medium
        AnimatedCoverResolution.HIGH_1080 -> R.string.animated_cover_resolution_high
        AnimatedCoverResolution.ORIGINAL -> R.string.animated_cover_resolution_original
    }
