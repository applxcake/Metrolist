package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.Settings

private enum class MiniPlayerBg(val displayName: String) {
    DEFAULT("Default"),
    BLURRED_ARTWORK("Blurred artwork"),
    GRADIENT("Gradient"),
    SOLID_BLACK("Solid black")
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
                    optionToString = { it.toDisplayName() },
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
                    optionToString = { it.toDisplayName() },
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
                    optionToString = { it.displayName },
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
                                    optionToString = { it.toDisplayName() },
                                    onOptionSelected = { Settings.shared.sliderStyle = it },
                                ),
                                ListChooserSettingsItem(
                                                                    title = stringResource(R.string.player_type),
                                                                    options = PlayerType.entries,
                                                                    selectedOption = Settings.shared.playerType,
                                                                    optionToString = { it.toDisplayName() },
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

private fun PlayerBackgroundStyle.toDisplayName(): String =
    when (this) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred artwork"
        PlayerBackgroundStyle.SOLID -> "Solid color"
        PlayerBackgroundStyle.GRADIENT -> "Gradient"
        PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient"
    }

private fun PlayerThumbnailStyle.toDisplayName(): String =
    when (this) {
        PlayerThumbnailStyle.COMPACT -> "Compact rounded"
        PlayerThumbnailStyle.FULLSCREEN -> "Full screen"
    }

private fun SliderStyle.toDisplayName(): String =
    when (this) {
        SliderStyle.DEFAULT -> "Slider"
        SliderStyle.WAVY -> "Slider"
        SliderStyle.SLIM -> "Slider"
        SliderStyle.SQUIGGLY -> "Squiggly"
        SliderStyle.LINEAR -> "Linear"
        SliderStyle.LINEAR_WAVY -> "Linear wavy"
    }

private fun PlayerType.toDisplayName(): String =
    when (this) {
        PlayerType.MODERN -> "Modern"
        PlayerType.VINTAGE -> "Vintage"
    }
