package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.Settings

private enum class MiniPlayerBg(val displayName: String) {
    DEFAULT("Default"),
    BLURRED_ARTWORK("Blurred artwork"),
    SOLID_BLACK("Solid black")
}

@Composable
fun PlayerStyleScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.appearance_player_style),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_background_style),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_background_style),
                        options = PlayerBackgroundStyle.entries,
                        selectedOption = Settings.shared.playerBackgroundStyle,
                        optionToString = { it.toDisplayName() },
                        onOptionSelected = { Settings.shared.playerBackgroundStyle = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_mini_player),
            items = listOf(
                ListChooserSettingsItem(
                    title = stringResource(R.string.appearance_mini_player),
                    options = MiniPlayerBg.values().toList(),
                    selectedOption = try {
                        MiniPlayerBg.valueOf(Settings.shared.miniPlayerBackgroundStyle)
                    } catch (e: Exception) {
                        MiniPlayerBg.DEFAULT
                    },
                    optionToString = { it.displayName },
                    onOptionSelected = { Settings.shared.miniPlayerBackgroundStyle = it.name },
                ),
            ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.slider_style),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.slider_style),
                        options = SliderStyle.entries,
                        selectedOption = Settings.shared.sliderStyle,
                        optionToString = { it.toDisplayName() },
                        onOptionSelected = { Settings.shared.sliderStyle = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.button_style),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.use_rounded_rect_play_button),
                        checked = Settings.shared.useRoundedRectPlayButton,
                        onCheckedChange = { Settings.shared.useRoundedRectPlayButton = it },
                    ),
                ),
        )
    }
}

private fun PlayerBackgroundStyle.toDisplayName(): String =
    when (this) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred artwork"
        PlayerBackgroundStyle.GRADIENT -> "Gradient"
        PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient"
    }

private fun SliderStyle.toDisplayName(): String =
    when (this) {
        SliderStyle.DEFAULT -> "Default"
        SliderStyle.WAVY -> "Wavy"
        SliderStyle.SLIM -> "Slim"
        SliderStyle.SQUIGGLY -> "Squiggly"
    }