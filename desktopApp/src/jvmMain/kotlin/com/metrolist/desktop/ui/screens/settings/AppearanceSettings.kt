/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.settings.AppLayout
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.DefaultThemeColor

private enum class PaletteOption { DYNAMIC, CUSTOM }

@Composable
fun AppearanceSettingsScreen(colorScheme: ColorScheme) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Appearance",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            var lastCustomColor by remember { mutableStateOf<Color?>(null) }
            val isDynamicPalette = Settings.shared.dynamicTheme
            val customSeedColor =
                if (!Settings.shared.dynamicTheme && Settings.shared.selectedThemeColor != 0L) {
                    Color(Settings.shared.selectedThemeColor.toULong())
                } else {
                    UiState.seedColor
                }

            Material3SettingsGroup(
                title = "Theme & Colors",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "theme",
                        "colors",
                        "display",
                        "mode",
                        "auto",
                        "black",
                        "dark",
                        "light",
                        "pure",
                        "dynamic",
                        "custom",
                        "palette",
                        "color",
                        "seed",
                    ),
                items =
                    buildList {
                        add(
                            Material3SettingsItem(
                                title = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Theme mode",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant,
                                        )

                                        SettingsButtonGroup(
                                            options = listOf(ThemeMode.AUTO, ThemeMode.LIGHT, ThemeMode.DARK),
                                            selectedOption =
                                                when {
                                                    Settings.shared.themeMode == ThemeMode.LIGHT -> ThemeMode.LIGHT

                                                    Settings.shared.themeMode == ThemeMode.DARK ||
                                                        Settings.shared.pureBlack -> ThemeMode.DARK

                                                    else -> ThemeMode.AUTO
                                                },
                                            onOptionSelected = { mode ->
                                                Settings.shared.themeMode = mode
                                                if (mode == ThemeMode.LIGHT) {
                                                    Settings.shared.pureBlack = false
                                                }
                                            },
                                            iconProvider = { mode, _ ->
                                                when (mode) {
                                                    ThemeMode.AUTO -> MetrolistIcons.Outlined.Sync
                                                    ThemeMode.LIGHT -> MetrolistIcons.Outlined.LightMode
                                                    ThemeMode.DARK -> MetrolistIcons.Outlined.DarkMode
                                                    else -> null
                                                }
                                            },
                                            labelProvider = { mode ->
                                                when (mode) {
                                                    ThemeMode.AUTO -> "Auto"
                                                    ThemeMode.LIGHT -> "Light"
                                                    ThemeMode.DARK -> "Dark"
                                                    else -> ""
                                                }
                                            },
                                        )
                                    }
                                },
                            ),
                        )

                        if (Settings.shared.themeMode != ThemeMode.LIGHT) {
                            add(
                                Material3SettingsItem(
                                    title = { Text("Pure Black") },
                                    description = { Text("Use pitch-black background in dark mode (ideal for OLED screens)") },
                                    checked = Settings.shared.pureBlack,
                                    onClick = {
                                        val isChecked = !Settings.shared.pureBlack
                                        Settings.shared.pureBlack = isChecked
                                        if (isChecked && Settings.shared.themeMode != ThemeMode.AUTO) {
                                            Settings.shared.themeMode = ThemeMode.DARK
                                        }
                                    },
                                    trailingContent = { SettingsSwitch(checked = Settings.shared.pureBlack) },
                                ),
                            )
                        }

                        add(
                            Material3SettingsItem(
                                title = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Color palette",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant,
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            SettingsButtonGroupCustomIcon(
                                                options = PaletteOption.entries.toList(),
                                                selectedOption = if (isDynamicPalette) PaletteOption.DYNAMIC else PaletteOption.CUSTOM,
                                                onOptionSelected = { option ->
                                                    if (option == PaletteOption.DYNAMIC) {
                                                        Settings.shared.dynamicTheme = true
                                                        Settings.shared.selectedThemeColor = DefaultThemeColor.value.toLong()
                                                        UiState.seedColor = DefaultThemeColor
                                                    } else {
                                                        val color = lastCustomColor ?: customSeedColor
                                                        lastCustomColor = color
                                                        Settings.shared.dynamicTheme = false
                                                        Settings.shared.selectedThemeColor = color.value.toLong()
                                                        UiState.seedColor = color
                                                    }
                                                },
                                                iconProvider = { option, isSelected ->
                                                    when (option) {
                                                        PaletteOption.DYNAMIC -> {
                                                            Icon(
                                                                MetrolistIcons.Outlined.AutoAwesome,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                                tint =
                                                                    if (isSelected) {
                                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                                    } else {
                                                                        MaterialTheme.colorScheme.primary
                                                                    },
                                                            )
                                                        }

                                                        PaletteOption.CUSTOM -> {
                                                            val swatchColor = lastCustomColor ?: customSeedColor
                                                            Box(
                                                                modifier =
                                                                    Modifier
                                                                        .size(18.dp)
                                                                        .clip(RoundedCornerShape(4.dp))
                                                                        .background(swatchColor)
                                                                        .border(
                                                                            1.dp,
                                                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                                                            RoundedCornerShape(4.dp),
                                                                        ),
                                                            )
                                                        }
                                                    }
                                                },
                                                labelProvider = { option ->
                                                    when (option) {
                                                        PaletteOption.DYNAMIC -> "Dynamic"
                                                        PaletteOption.CUSTOM -> "Custom"
                                                    }
                                                },
                                            )

                                            if (!isDynamicPalette) {
                                                ColorHexPicker(
                                                    color = lastCustomColor ?: customSeedColor,
                                                    onColorSelected = { color ->
                                                        lastCustomColor = color
                                                        Settings.shared.dynamicTheme = false
                                                        Settings.shared.selectedThemeColor = color.value.toLong()
                                                        UiState.seedColor = color
                                                    },
                                                )
                                            }
                                        }
                                    }
                                },
                            ),
                        )

                        if (Settings.shared.dynamicTheme) {
                            add(
                                Material3SettingsItem(
                                    title = {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "Dynamic palette style",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant,
                                            )

                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                ThemePaletteStyle.entries.forEach { style ->
                                                    val isSelected = Settings.shared.themePaletteStyle == style
                                                    FilterChip(
                                                        selected = isSelected,
                                                        onClick = { Settings.shared.themePaletteStyle = style },
                                                        colors =
                                                            FilterChipDefaults.filterChipColors(
                                                                containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                                                                labelColor = colorScheme.onSurfaceVariant,
                                                                selectedContainerColor = colorScheme.secondaryContainer,
                                                                selectedLabelColor = colorScheme.onSecondaryContainer,
                                                                selectedLeadingIconColor = colorScheme.onSecondaryContainer,
                                                            ),
                                                        border =
                                                            FilterChipDefaults.filterChipBorder(
                                                                enabled = true,
                                                                selected = isSelected,
                                                                borderColor = Color.Transparent,
                                                                selectedBorderColor = Color.Transparent,
                                                            ),
                                                        label = {
                                                            Text(
                                                                style.name
                                                                    .lowercase()
                                                                    .replace('_', ' ')
                                                                    .split(' ')
                                                                    .joinToString(" ") { it.replaceFirstChar(Char::uppercase) },
                                                                style = MaterialTheme.typography.labelMedium,
                                                            )
                                                        },
                                                        leadingIcon =
                                                            if (isSelected) {
                                                                {
                                                                    Icon(
                                                                        imageVector = MetrolistIcons.Filled.Check,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(16.dp),
                                                                    )
                                                                }
                                                            } else {
                                                                null
                                                            },
                                                    )
                                                }
                                            }
                                        }
                                    },
                                ),
                            )
                        }
                    },
            )
        }

        item {
            Material3SettingsGroup(
                title = "Typography",
                colorScheme = colorScheme,
                searchKeywords = listOf("font", "typography", "text", "system", "inter", "google", "maple"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "App Font",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    SettingsButtonGroup(
                                        options = FontOption.entries.toList(),
                                        selectedOption = Settings.shared.appFont,
                                        onOptionSelected = { Settings.shared.appFont = it },
                                        labelProvider = { option ->
                                            when (option) {
                                                FontOption.SYSTEM -> "System Default"
                                                FontOption.INTER -> "Inter"
                                                FontOption.GOOGLE_SANS -> "Google Sans"
                                                FontOption.MAPLE_MONO -> "Maple Mono"
                                            }
                                        },
                                    )
                                }
                            },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Layouts",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "layout",
                        "canvas",
                        "studio",
                        "stage",
                        "flow",
                        "drawer",
                        "sidebar",
                        "gradient",
                        "search",
                        "window",
                        "frame",
                        "position",
                    ),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "App Layout",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    SettingsButtonGroup(
                                        options = listOf(AppLayout.EXPRESS, AppLayout.COMFORTABLE, AppLayout.FOCUSED, AppLayout.DYNAMIC),
                                        selectedOption = Settings.shared.appLayout,
                                        onOptionSelected = { Settings.shared.appLayout = it },
                                        labelProvider = { layout ->
                                            when (layout) {
                                                AppLayout.EXPRESS -> "Canvas"
                                                AppLayout.COMFORTABLE -> "Studio"
                                                AppLayout.FOCUSED -> "Stage"
                                                AppLayout.DYNAMIC -> "Flow"
                                            }
                                        },
                                    )
                                }
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text("Floating search") },
                            description = { Text("Opens search into a spotlight popup") },
                            checked = Settings.shared.floatingSearch,
                            onClick = { Settings.shared.floatingSearch = !Settings.shared.floatingSearch },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.floatingSearch) },
                        ),
                        Material3SettingsItem(
                            title = { Text("System window frame") },
                            description = { Text("Use the system window frame instead of custom decorations (requires restart)") },
                            checked = Settings.shared.enableSystemWindowFrame,
                            onClick = {
                                Settings.shared.enableSystemWindowFrame = !Settings.shared.enableSystemWindowFrame
                                UiState.restartRequested = true
                            },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.enableSystemWindowFrame) },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Player",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "player",
                        "panel",
                        "card",
                        "artist",
                        "art",
                        "crop",
                        "slider",
                        "track",
                        "thickness",
                        "background",
                        "swap",
                        "controls",
                    ),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Crop album art") },
                            description = { Text("Crop album artwork to fit player interface") },
                            checked = Settings.shared.cropAlbumArt,
                            onClick = { Settings.shared.cropAlbumArt = !Settings.shared.cropAlbumArt },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.cropAlbumArt) },
                        ),
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Slider style",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    val sliderStyles =
                                        listOf(
                                            SliderStyle.DEFAULT,
                                            SliderStyle.WAVY,
                                            SliderStyle.SLIM,
                                            SliderStyle.SQUIGGLY,
                                        )
                                    val selectedSliderStyle =
                                        when (Settings.shared.sliderStyle) {
                                            SliderStyle.LINEAR -> SliderStyle.SLIM
                                            SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
                                            else -> Settings.shared.sliderStyle
                                        }
                                    SettingsButtonGroup(
                                        options = sliderStyles,
                                        selectedOption = selectedSliderStyle,
                                        onOptionSelected = { style ->
                                            Settings.shared.sliderStyle =
                                                when (style) {
                                                    SliderStyle.WAVY -> SliderStyle.LINEAR_WAVY
                                                    SliderStyle.SLIM -> SliderStyle.LINEAR
                                                    else -> style
                                                }
                                        },
                                        labelProvider = { style ->
                                            when (style) {
                                                SliderStyle.DEFAULT -> "Default"
                                                SliderStyle.WAVY -> "Wavy"
                                                SliderStyle.SLIM -> "Slim"
                                                SliderStyle.SQUIGGLY -> "Squiggly"
                                                else -> style.name.lowercase().replaceFirstChar(Char::uppercase)
                                            }
                                        },
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Slider thickness: ${Settings.shared.sliderTrackThicknessDp.toInt()} dp",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                        Slider(
                                            value = Settings.shared.sliderTrackThicknessDp.coerceIn(2f, 10f),
                                            onValueChange = { Settings.shared.sliderTrackThicknessDp = it },
                                            valueRange = 2f..10f,
                                            steps = 7,
                                        )
                                    }
                                }
                            },
                        ),
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Player background style",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    SettingsButtonGroup(
                                        options = PlayerBackgroundStyle.entries.toList(),
                                        selectedOption = Settings.shared.playerBackgroundStyle,
                                        onOptionSelected = { Settings.shared.playerBackgroundStyle = it },
                                        labelProvider = { style ->
                                            when (style) {
                                                PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred artwork"
                                                PlayerBackgroundStyle.SOLID -> "Solid"
                                                PlayerBackgroundStyle.GRADIENT -> "Gradient"
                                                PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient"
                                                PlayerBackgroundStyle.LIQUID -> "Liquid"
                                            }
                                        },
                                    )
                                }
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text("Swap player buttons and song info") },
                            description = { Text("Places the player controls in the middle and song info on the left") },
                            checked = Settings.shared.swapPlayerControls,
                            onClick = { Settings.shared.swapPlayerControls = !Settings.shared.swapPlayerControls },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.swapPlayerControls) },
                        ),
                    ),
            )
        }
    }
}

@Composable
fun ThemeSettingsScreen() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { UiState.showThemeSettings = false }) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Theme & Colors",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** Hex display row that opens the [HsvColorPicker] popup when tapped. */
@Composable
private fun ColorHexPicker(
    color: Color,
    onColorSelected: (Color) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }

    val hex =
        remember(color) {
            val r = (color.red * 255).toInt().toString(16).padStart(2, '0')
            val g = (color.green * 255).toInt().toString(16).padStart(2, '0')
            val b = (color.blue * 255).toInt().toString(16).padStart(2, '0')
            "#$r$g$b".uppercase()
        }

    Surface(
        modifier = Modifier.fillMaxWidth().height(44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
        onClick = { showPicker = true },
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(16.dp).clip(CircleShape).background(color),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = hex,
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    ),
            )

            Spacer(Modifier.weight(1f))

            Text(
                "Pick color",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    if (showPicker) {
        Popup(
            alignment = Alignment.TopStart,
            onDismissRequest = { showPicker = false },
            offset = IntOffset(0, 52),
        ) {
            HsvColorPicker(
                initialColor = color,
                onColorSelected = {
                    onColorSelected(it)
                    showPicker = false
                },
            )
        }
    }
}
