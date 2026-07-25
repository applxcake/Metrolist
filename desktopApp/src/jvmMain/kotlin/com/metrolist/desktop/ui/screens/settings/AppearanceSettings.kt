/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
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

data class DesktopThemePalette(
    val name: String,
    val seedColor: Color,
)

private val desktopPaletteColors =
    listOf(
        DesktopThemePalette("Dynamic", Color.Transparent),
        DesktopThemePalette("Crimson", Color(0xFFEC5464)),
        DesktopThemePalette("Rose", Color(0xFFD81B60)),
        DesktopThemePalette("Purple", Color(0xFF8E24AA)),
        DesktopThemePalette("Deep Purple", Color(0xFF5E35B1)),
        DesktopThemePalette("Indigo", Color(0xFF3949AB)),
        DesktopThemePalette("Blue", Color(0xFF1E88E5)),
        DesktopThemePalette("Sky Blue", Color(0xFF039BE5)),
        DesktopThemePalette("Cyan", Color(0xFF00ACC1)),
        DesktopThemePalette("Teal", Color(0xFF00897B)),
        DesktopThemePalette("Green", Color(0xFF43A047)),
        DesktopThemePalette("Light Green", Color(0xFF7CB342)),
        DesktopThemePalette("Lime", Color(0xFFC0CA33)),
        DesktopThemePalette("Yellow", Color(0xFFFDD835)),
        DesktopThemePalette("Amber", Color(0xFFFFB300)),
        DesktopThemePalette("Orange", Color(0xFFFB8C00)),
        DesktopThemePalette("Deep Orange", Color(0xFFF4511E)),
        DesktopThemePalette("Brown", Color(0xFF6D4C41)),
        DesktopThemePalette("Grey", Color(0xFF757575)),
        DesktopThemePalette("Blue Grey", Color(0xFF546E7A)),
    )

@Composable
fun AppearanceSettingsScreen(colorScheme: ColorScheme) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
    ) {
        item {
            Text(
                "Appearance",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }

        item {
            SettingsGroup(
                title = "Display",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "display",
                        "theme",
                        "dynamic",
                        "black",
                        "contrast",
                        "palette",
                        "color",
                    ),
            ) {
                val isUsingDefaultColor =
                    Settings.shared.selectedThemeColor == DefaultThemeColor.value.toLong()
                if (isUsingDefaultColor) {
                    SettingsToggle(
                        title = "Enable dynamic theme",
                        subtitle = "Uses colors from album artwork and system accent color",
                        checked = Settings.shared.dynamicTheme,
                        onCheckedChange = { Settings.shared.dynamicTheme = it },
                        colorScheme = colorScheme,
                    )
                }

                var themeExpanded by remember { mutableStateOf(false) }

                SettingsExpandableActionRow(
                    title = "Theme",
                    subtitle = "Color palette and theme customization",
                    colorScheme = colorScheme,
                    expanded = themeExpanded,
                    onToggle = { themeExpanded = !themeExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Text(
                            text = "Theme mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ModeCircle(
                                mode = ThemeMode.AUTO,
                                pureBlack = Settings.shared.pureBlack,
                                showIcon = true,
                                isSelected = Settings.shared.themeMode == ThemeMode.AUTO,
                                onClick = { Settings.shared.themeMode = ThemeMode.AUTO },
                            )

                            ModeCircle(
                                mode = ThemeMode.LIGHT,
                                pureBlack = false,
                                showIcon = false,
                                isSelected = Settings.shared.themeMode == ThemeMode.LIGHT,
                                onClick = { Settings.shared.themeMode = ThemeMode.LIGHT },
                            )

                            ModeCircle(
                                mode = ThemeMode.DARK,
                                pureBlack = false,
                                showIcon = false,
                                isSelected = Settings.shared.themeMode == ThemeMode.DARK && !Settings.shared.pureBlack,
                                onClick = {
                                    Settings.shared.themeMode = ThemeMode.DARK
                                    Settings.shared.pureBlack = false
                                },
                            )

                            ModeCircle(
                                mode = ThemeMode.DARK,
                                pureBlack = true,
                                showIcon = false,
                                isSelected = Settings.shared.pureBlack,
                                onClick = {
                                    Settings.shared.themeMode = ThemeMode.DARK
                                    Settings.shared.pureBlack = true
                                },
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Color palette",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) {
                                items(desktopPaletteColors) { palette ->
                                    val isDynamicPalette = palette.seedColor == Color.Transparent
                                    val isSelected =
                                        if (isDynamicPalette) {
                                            Settings.shared.selectedThemeColor == DefaultThemeColor.value.toLong()
                                        } else {
                                            Settings.shared.selectedThemeColor == palette.seedColor.value.toLong()
                                        }

                                    PalettePreviewItem(
                                        palette = palette,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (isDynamicPalette) {
                                                Settings.shared.selectedThemeColor = DefaultThemeColor.value.toLong()
                                                Settings.shared.dynamicTheme = true
                                                UiState.seedColor = DefaultThemeColor
                                            } else {
                                                Settings.shared.selectedThemeColor = palette.seedColor.value.toLong()
                                                Settings.shared.dynamicTheme = false
                                                UiState.seedColor = palette.seedColor
                                            }
                                        },
                                    )
                                }
                            }

                            if (Settings.shared.dynamicTheme) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Dynamic palette style",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colorScheme.onSurface,
                                    )

                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                    ) {
                                        items(ThemePaletteStyle.entries.toList()) { paletteStyle ->
                                            ThemePaletteStyleChip(
                                                paletteStyle = paletteStyle,
                                                isSelected = Settings.shared.themePaletteStyle == paletteStyle,
                                                onClick = { Settings.shared.themePaletteStyle = paletteStyle },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                var fontExpanded by remember { mutableStateOf(false) }

                SettingsExpandableActionRow(
                    title = "App Font",
                    subtitle =
                        when (Settings.shared.appFont) {
                            FontOption.SYSTEM -> "System Default"
                            FontOption.INTER -> "Inter"
                            FontOption.GOOGLE_SANS -> "Google Sans"
                            FontOption.MAPLE_MONO -> "Maple Mono"
                        },
                    colorScheme = colorScheme,
                    expanded = fontExpanded,
                    onToggle = { fontExpanded = !fontExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FontOption.entries.forEach { option ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            Settings.shared.appFont = option
                                            fontExpanded = false
                                        }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = Settings.shared.appFont == option,
                                    onClick = {
                                        Settings.shared.appFont = option
                                        fontExpanded = false
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text =
                                        when (option) {
                                            FontOption.SYSTEM -> "System Default"
                                            FontOption.INTER -> "Inter"
                                            FontOption.GOOGLE_SANS -> "Google Sans"
                                            FontOption.MAPLE_MONO -> "Maple Mono"
                                        },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }

        item {
            SettingsGroup(
                title = "Layouts",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "layout",
                        "drawer",
                        "sidebar",
                        "gradient",
                        "persistent",
                        "cider",
                    ),
            ) {
                var appLayoutExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "App Layout",
                    subtitle =
                        when (Settings.shared.appLayout) {
                            AppLayout.EXPRESS -> "Canvas"
                            AppLayout.COMFORTABLE -> "Studio"
                            AppLayout.FOCUSED -> "Stage"
                            AppLayout.DYNAMIC -> "Flow"
                        },
                    colorScheme = colorScheme,
                    expanded = appLayoutExpanded,
                    onToggle = { appLayoutExpanded = !appLayoutExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val layouts =
                            listOf(
                                AppLayout.EXPRESS to "Canvas",
                                AppLayout.COMFORTABLE to "Studio",
                                AppLayout.FOCUSED to "Stage",
                                AppLayout.DYNAMIC to "Flow",
                            )
                        layouts.forEach { (layout, label) ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            Settings.shared.appLayout = layout
                                            appLayoutExpanded = false
                                        }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = Settings.shared.appLayout == layout,
                                    onClick = {
                                        Settings.shared.appLayout = layout
                                        appLayoutExpanded = false
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                SettingsToggle(
                    title = "Floating search",
                    subtitle = "Opens search into a spotlight popup",
                    checked = Settings.shared.floatingSearch,
                    onCheckedChange = { Settings.shared.floatingSearch = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "macOS window buttons",
                    subtitle = "Show macOS-style traffic light buttons on the title bar",
                    checked = Settings.shared.macosWindowButtons,
                    onCheckedChange = { Settings.shared.macosWindowButtons = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "System window frame",
                    subtitle = "Use the system window frame instead of custom decorations (requires restart)",
                    checked = Settings.shared.enableSystemWindowFrame,
                    onCheckedChange = {
                        Settings.shared.enableSystemWindowFrame = it
                        UiState.restartRequested = true
                    },
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Player",
                colorScheme = colorScheme,
                searchKeywords = listOf("player", "panel", "card", "artist", "art", "slider thickness", "track thickness"),
            ) {
                SettingsToggle(
                    title = "Hide player thumbnail",
                    subtitle = "Hide album artwork in the player interface",
                    checked = Settings.shared.hidePlayerThumbnail,
                    onCheckedChange = { Settings.shared.hidePlayerThumbnail = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Crop album art",
                    subtitle = "Crop album artwork to fit player interface",
                    checked = Settings.shared.cropAlbumArt,
                    onCheckedChange = { Settings.shared.cropAlbumArt = it },
                    colorScheme = colorScheme,
                )

                var sliderStyleExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "Slider Style",
                    subtitle =
                        when (Settings.shared.sliderStyle) {
                            SliderStyle.DEFAULT -> "Default"
                            SliderStyle.WAVY -> "Wavy"
                            SliderStyle.SLIM -> "Slim"
                            SliderStyle.SQUIGGLY -> "Squiggly"
                            SliderStyle.LINEAR -> "Linear"
                            SliderStyle.LINEAR_WAVY -> "Linear wavy"
                        },
                    colorScheme = colorScheme,
                    expanded = sliderStyleExpanded,
                    onToggle = { sliderStyleExpanded = !sliderStyleExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // First row: Default and Wavy
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SliderStyleOption(
                                style = SliderStyle.DEFAULT,
                                isSelected = Settings.shared.sliderStyle == SliderStyle.DEFAULT,
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    Settings.shared.sliderStyle = SliderStyle.DEFAULT
                                    sliderStyleExpanded = false
                                },
                            )
                            SliderStyleOption(
                                style = SliderStyle.WAVY,
                                isSelected = Settings.shared.sliderStyle == SliderStyle.WAVY,
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    Settings.shared.sliderStyle = SliderStyle.WAVY
                                    sliderStyleExpanded = false
                                },
                            )
                        }

                        // Second row: Slim and Squiggly
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SliderStyleOption(
                                style = SliderStyle.SLIM,
                                isSelected = Settings.shared.sliderStyle == SliderStyle.SLIM,
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    Settings.shared.sliderStyle = SliderStyle.SLIM
                                    sliderStyleExpanded = false
                                },
                            )
                            if (SliderStyle.entries.contains(SliderStyle.SQUIGGLY)) {
                                SliderStyleOption(
                                    style = SliderStyle.SQUIGGLY,
                                    isSelected = Settings.shared.sliderStyle == SliderStyle.SQUIGGLY,
                                    colorScheme = colorScheme,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        Settings.shared.sliderStyle = SliderStyle.SQUIGGLY
                                        sliderStyleExpanded = false
                                    },
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SliderStyleOption(
                                style = SliderStyle.LINEAR,
                                isSelected = Settings.shared.sliderStyle == SliderStyle.LINEAR,
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    Settings.shared.sliderStyle = SliderStyle.LINEAR
                                    sliderStyleExpanded = false
                                },
                            )
                            SliderStyleOption(
                                style = SliderStyle.LINEAR_WAVY,
                                isSelected = Settings.shared.sliderStyle == SliderStyle.LINEAR_WAVY,
                                colorScheme = colorScheme,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    Settings.shared.sliderStyle = SliderStyle.LINEAR_WAVY
                                    sliderStyleExpanded = false
                                },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Slider thickness: ${Settings.shared.sliderTrackThicknessDp.toInt()} dp")
                    Slider(
                        value = Settings.shared.sliderTrackThicknessDp.coerceIn(2f, 10f),
                        onValueChange = { Settings.shared.sliderTrackThicknessDp = it },
                        valueRange = 2f..10f,
                        steps = 7,
                    )
                }

                var playerBackgroundExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "Player background style",
                    subtitle =
                        when (Settings.shared.playerBackgroundStyle) {
                            PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred artwork"
                            PlayerBackgroundStyle.SOLID -> "Solid"
                            PlayerBackgroundStyle.GRADIENT -> "Gradient"
                            PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient"
                        },
                    colorScheme = colorScheme,
                    expanded = playerBackgroundExpanded,
                    onToggle = { playerBackgroundExpanded = !playerBackgroundExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlayerBackgroundStyle.entries.forEach { style ->
                            val label =
                                when (style) {
                                    PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred artwork"
                                    PlayerBackgroundStyle.SOLID -> "Solid"
                                    PlayerBackgroundStyle.GRADIENT -> "Gradient"
                                    PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient"
                                }
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            Settings.shared.playerBackgroundStyle = style
                                            playerBackgroundExpanded = false
                                        }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = Settings.shared.playerBackgroundStyle == style,
                                    onClick = {
                                        Settings.shared.playerBackgroundStyle = style
                                        playerBackgroundExpanded = false
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                SettingsToggle(
                    title = "Swap player buttons and song info",
                    subtitle = "Places the player controls in the middle and song info on the left",
                    checked = Settings.shared.swapPlayerControls,
                    onCheckedChange = { Settings.shared.swapPlayerControls = it },
                    colorScheme = colorScheme,
                )
            }
        }
    }
}

@Composable
private fun ModeCircle(
    mode: ThemeMode,
    pureBlack: Boolean,
    showIcon: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val isSystemDark = isSystemInDarkTheme()
    val effectiveDark =
        when (mode) {
            ThemeMode.AUTO -> isSystemDark
            ThemeMode.DARK -> true
            ThemeMode.PURE_BLACK -> true
            ThemeMode.LIGHT -> false
        }

    val modeColorScheme =
        rememberDynamicColorScheme(
            seedColor = DefaultThemeColor,
            isDark = effectiveDark,
            style = PaletteStyle.TonalSpot,
        )

    val fillColor =
        when {
            pureBlack -> Color.Black
            else -> modeColorScheme.surface
        }

    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "borderWidth",
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier =
            Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(CircleShape)
                .background(fillColor)
                .then(
                    if (borderWidth > 0.dp) {
                        Modifier.border(borderWidth, MaterialTheme.colorScheme.inversePrimary, CircleShape)
                    } else {
                        Modifier
                    },
                ).clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            showIcon -> {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Sync,
                    contentDescription = null,
                    tint = modeColorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }

            isSelected -> {
                AnimatedVisibility(visible = true) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.inversePrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            !effectiveDark -> {
                Icon(
                    imageVector = MetrolistIcons.Outlined.LightMode,
                    contentDescription = null,
                    tint = modeColorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }

            pureBlack -> {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Brightness4,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }

            else -> {
                Icon(
                    imageVector = MetrolistIcons.Outlined.DarkMode,
                    contentDescription = null,
                    tint = modeColorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemePaletteStyleChip(
    paletteStyle: ThemePaletteStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                ).clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text =
                paletteStyle.name
                    .lowercase()
                    .replace('_', ' ')
                    .split(' ')
                    .joinToString(" ") { it.replaceFirstChar(Char::uppercase) },
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PalettePreviewItem(
    palette: DesktopThemePalette,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val isSystemDark = isSystemInDarkTheme()
    val colorScheme =
        rememberDynamicColorScheme(
            seedColor = if (palette.seedColor == Color.Transparent) DefaultThemeColor else palette.seedColor,
            isDark = isSystemDark,
            style = PaletteStyle.TonalSpot,
        )

    val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) 12.dp else 24.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "cornerRadius",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "borderWidth",
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )

    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }.clip(shape)
                    .then(
                        if (borderWidth > 0.dp) {
                            Modifier.border(borderWidth, MaterialTheme.colorScheme.inversePrimary, shape)
                        } else {
                            Modifier
                        },
                    ).clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick,
                    ),
        ) {
            if (palette.seedColor == Color.Transparent) {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    drawRect(
                        color = colorScheme.onPrimary,
                        topLeft = Offset(0f, 0f),
                        size = Size(width, height / 2),
                    )
                    drawRect(
                        color = colorScheme.secondary,
                        topLeft = Offset(0f, height / 2),
                        size = Size(width / 2, height / 2),
                    )
                    drawRect(
                        color = colorScheme.tertiary,
                        topLeft = Offset(width / 2, height / 2),
                        size = Size(width / 2, height / 2),
                    )
                }
            }
        }

        Text(
            text = palette.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
