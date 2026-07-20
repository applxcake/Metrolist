/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.R
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LyricsView
import kotlinx.coroutines.delay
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
        LyricsSettingsPreview()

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

@Composable
private fun LyricsSettingsPreview() {
    var positionMs by remember { mutableLongStateOf(41_000L) }
    val durationMs = 55_000L
    val lyrics = remember {
        listOf(
            LyricsEntry(
                time = 41_000L,
                text = "Never gonna give you up",
                words = listOf(
                    WordTimestamp("Never", 41.0, 41.5),
                    WordTimestamp("gonna", 41.5, 42.0),
                    WordTimestamp("give", 42.0, 42.35),
                    WordTimestamp("you", 42.35, 42.65),
                    WordTimestamp("up", 42.65, 43.2, hasTrailingSpace = false),
                ),
                endTime = 43_200L,
            ),
            LyricsEntry(
                time = 44_000L,
                text = "Never gonna let you down",
                words = listOf(
                    WordTimestamp("Never", 44.0, 44.5),
                    WordTimestamp("gonna", 44.5, 45.0),
                    WordTimestamp("let", 45.0, 45.3),
                    WordTimestamp("you", 45.3, 45.65),
                    WordTimestamp("down", 45.65, 46.25, hasTrailingSpace = false),
                ),
                endTime = 46_250L,
            ),
            LyricsEntry(
                time = 47_000L,
                text = "Never gonna run around and desert you",
                words = listOf(
                    WordTimestamp("Never", 47.0, 47.45),
                    WordTimestamp("gonna", 47.45, 47.9),
                    WordTimestamp("run", 47.9, 48.25),
                    WordTimestamp("around", 48.25, 48.85),
                    WordTimestamp("and", 48.85, 49.15),
                    WordTimestamp("desert", 49.15, 49.8),
                    WordTimestamp("you", 49.8, 50.35, hasTrailingSpace = false),
                ),
                endTime = 50_350L,
            ),
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(120L)
            positionMs += 120L
            if (positionMs > durationMs) positionMs = 41_000L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(360.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 258.dp, height = 330.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            Color(0xFF8F563A),
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    ),
                )
                .padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            LyricsView(
                lyrics = lyrics,
                provider = "Preview",
                currentPosition = positionMs,
                isPlaying = true,
                onSeek = { positionMs = it },
                modifier = Modifier.fillMaxSize(),
                textSizeMultiplier = 0.42f,
                textColor = Color.White,
                noLyricsText = "",
            )
        }
    }
}
