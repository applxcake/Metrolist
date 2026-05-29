/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import kotlin.math.roundToInt

@Composable
fun LyricsSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToLyricsSource: () -> Unit,
    onNavigateToLyricsAiTranslation: () -> Unit,
    onNavigateToLyricsRomanization: () -> Unit,
) {
    SettingsSubScreen(
        title = stringResource(R.string.lyrics_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_alignment),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    listOf("LEFT", "CENTER", "RIGHT").forEachIndexed { index, value ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        val label =
                            when (value) {
                                "LEFT" -> stringResource(R.string.lyrics_text_position_left)
                                "RIGHT" -> stringResource(R.string.lyrics_text_position_right)
                                else -> stringResource(R.string.lyrics_text_position_center)
                            }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { Settings.shared.lyricsTextPosition = value }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = Settings.shared.lyricsTextPosition.uppercase() == value,
                                onClick = { Settings.shared.lyricsTextPosition = value },
                            )
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Settings.shared.respectAgentPositioning =
                                        !Settings.shared.respectAgentPositioning
                                }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.lyrics_respect_agent_positioning),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.W500,
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        letterSpacing = 0.15.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.lyrics_respect_agent_positioning_desc),
                                style =
                                    MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.W400,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        letterSpacing = 0.4.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ExpressiveSwitch(
                            checked = Settings.shared.respectAgentPositioning,
                            onCheckedChange = { Settings.shared.respectAgentPositioning = it },
                        )
                    }
                }
            }
        }

        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_behavior),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_show_source),
                        checked = Settings.shared.showLyrics,
                        onCheckedChange = { Settings.shared.showLyrics = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_change_on_tap),
                        description = stringResource(R.string.lyrics_change_on_tap_desc),
                        checked = Settings.shared.lyricsClickToSeek,
                        onCheckedChange = { Settings.shared.lyricsClickToSeek = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_auto_scroll),
                        description = stringResource(R.string.lyrics_auto_scroll_desc),
                        checked = Settings.shared.lyricsAutoScroll,
                        onCheckedChange = { Settings.shared.lyricsAutoScroll = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_hide_status_bar_fullscreen),
                        description = stringResource(R.string.lyrics_hide_status_bar_fullscreen_desc),
                        checked = Settings.shared.lyricsHideStatusBarInFullscreen,
                        onCheckedChange = { Settings.shared.lyricsHideStatusBarInFullscreen = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_display),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.lyrics_animation_style),
                        options = listOf("APPLE", "FADE", "GLOW", "SLIDE", "KARAOKE", "NONE"),
                        selectedOption = Settings.shared.lyricsAnimationStyle,
                        optionToString = {
                            when (it) {
                                "APPLE" -> stringResource(R.string.apple_music_style)
                                "FADE" -> stringResource(R.string.fade)
                                "GLOW" -> stringResource(R.string.glow)
                                "SLIDE" -> stringResource(R.string.slide)
                                "KARAOKE" -> stringResource(R.string.karaoke)
                                "NONE" -> stringResource(R.string.none)
                                else -> it
                            }
                        },
                        onOptionSelected = { Settings.shared.lyricsAnimationStyle = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_glow_effect),
                        description = stringResource(R.string.lyrics_glow_effect_desc),
                        checked = Settings.shared.lyricsGlowEffect,
                        onCheckedChange = { Settings.shared.lyricsGlowEffect = it },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.lyrics_text_size),
                        value = Settings.shared.lyricsTextSize.roundToInt(),
                        valueRange = 10f..40f,
                        steps = 30,
                        isPercentage = false,
                        onValueChange = { Settings.shared.lyricsTextSize = it.toFloat() },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.lyrics_line_spacing),
                        description = "%.1fx".format(Settings.shared.lyricsLineSpacing),
                        value = (Settings.shared.lyricsLineSpacing * 10).roundToInt(),
                        valueRange = 10f..25f,
                        steps = 15,
                        isPercentage = false,
                        onValueChange = { Settings.shared.lyricsLineSpacing = it / 10f },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_section_more),
            items =
                listOf(
                    NavigationSettingsItem(
                        title = stringResource(R.string.lyrics_source_preference),
                        onClick = onNavigateToLyricsSource,
                    ),
                    NavigationSettingsItem(
                        title = stringResource(R.string.settings_ai_lyrics_translation),
                        onClick = onNavigateToLyricsAiTranslation,
                    ),
                    NavigationSettingsItem(
                        title = stringResource(R.string.lyrics_romanize_title),
                        onClick = onNavigateToLyricsRomanization,
                    ),
                ),
        )
    }
}
