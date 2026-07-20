package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.Settings

private enum class MiniPlayerBg(@StringRes val labelRes: Int) {
    DEFAULT(R.string.default_value),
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
            items = listOf(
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
                ListChooserSettingsItem(
                    title = stringResource(R.string.appearance_mini_player),
                    options = MiniPlayerBg.entries,
                    selectedOption = try {
                        MiniPlayerBg.valueOf(Settings.shared.miniPlayerBackgroundStyle)
                    } catch (e: Exception) {
                        MiniPlayerBg.DEFAULT
                    },
                    optionToString = { stringResource(it.labelRes) },
                    onOptionSelected = { Settings.shared.miniPlayerBackgroundStyle = it.name },
                ),
                ListChooserSettingsItem(
                                    title = stringResource(R.string.slider_style),
                                    options = listOf(
                                        SliderStyle.DEFAULT,
                                        SliderStyle.LINEAR,
                                        SliderStyle.LINEAR_WAVY,
                                        SliderStyle.SQUIGGLY,
                                    ),
                                    selectedOption = when (Settings.shared.sliderStyle) {
                                        SliderStyle.WAVY, SliderStyle.SLIM -> SliderStyle.DEFAULT
                                        else -> Settings.shared.sliderStyle
                                    },
                                    optionToString = { stringResource(it.labelRes()) },
                                    onOptionSelected = { Settings.shared.sliderStyle = it },
                                ),
                                ListChooserSettingsItem(
                                                                    title = stringResource(R.string.player_type),
                                                                    options = PlayerType.entries,
                                                                    selectedOption = Settings.shared.playerType,
                                                                    optionToString = { stringResource(it.labelRes()) },
                                                                    onOptionSelected = { Settings.shared.playerType = it },
                                                                ),
                                SwitchSettingsItem(
                    title = stringResource(R.string.use_rounded_rect_play_button),
                    checked = Settings.shared.useRoundedRectPlayButton,
                    onCheckedChange = { Settings.shared.useRoundedRectPlayButton = it },
                ),
            ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.artwork),
            items = listOf(
                SwitchSettingsItem(
                    title = stringResource(R.string.apple_music_artwork_title),
                    description = stringResource(R.string.apple_music_artwork_description),
                    checked = Settings.shared.enableAppleMusicArtwork,
                    onCheckedChange = { Settings.shared.enableAppleMusicArtwork = it },
                ),
                SwitchSettingsItem(
                    title = stringResource(R.string.enable_animated_covers),
                    description = stringResource(R.string.enable_animated_covers_desc),
                    checked = Settings.shared.enableAnimatedCovers,
                    onCheckedChange = { Settings.shared.enableAnimatedCovers = it },
                ),
            ),
        )
    }
}

@StringRes
private fun PlayerBackgroundStyle.labelRes(): Int =
    when (this) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> R.string.blurred_artwork
        PlayerBackgroundStyle.SOLID -> R.string.solid_color
        PlayerBackgroundStyle.GRADIENT -> R.string.gradient
        PlayerBackgroundStyle.ANIMATED_GRADIENT -> R.string.animated_gradient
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
        SliderStyle.WAVY -> R.string.slider
        SliderStyle.SLIM -> R.string.slider
        SliderStyle.SQUIGGLY -> R.string.squiggly
        SliderStyle.LINEAR -> R.string.linear
        SliderStyle.LINEAR_WAVY -> R.string.linear_wavy
    }

@StringRes
private fun PlayerType.labelRes(): Int =
    when (this) {
        PlayerType.MODERN -> R.string.player_type_modern
        PlayerType.VINTAGE -> R.string.player_type_vintage
    }
