/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.AppLayout
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.PlayerBackgroundStyle

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.UiState

@Composable
fun AppearanceSettingsScreen(
    colorScheme: ColorScheme,
    onNavigateToTheme: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Appearance",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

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
                ),
        ) {
            // Only show dynamic theme when using default color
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
                // Inline theme controls: Theme mode buttons
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemeModeButton(
                        mode = ThemeMode.AUTO,
                        isSelected = Settings.shared.themeMode == ThemeMode.AUTO,
                        colorScheme = colorScheme,
                        onClick = { Settings.shared.themeMode = ThemeMode.AUTO },
                    )
                    ThemeModeButton(
                        mode = ThemeMode.LIGHT,
                        isSelected = Settings.shared.themeMode == ThemeMode.LIGHT,
                        colorScheme = colorScheme,
                        onClick = { Settings.shared.themeMode = ThemeMode.LIGHT },
                    )
                    ThemeModeButton(
                        mode = ThemeMode.DARK,
                        isSelected = Settings.shared.themeMode == ThemeMode.DARK && !Settings.shared.pureBlack,
                        colorScheme = colorScheme,
                        onClick = {
                            Settings.shared.themeMode = ThemeMode.DARK
                            Settings.shared.pureBlack = false
                        },
                    )
                    ThemeModeButton(
                        mode = ThemeMode.PURE_BLACK,
                        isSelected = Settings.shared.pureBlack,
                        colorScheme = colorScheme,
                        onClick = {
                            Settings.shared.themeMode = ThemeMode.DARK
                            Settings.shared.pureBlack = true
                        },
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Color palette
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        "Choose your preferred color scheme",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )

                    val colors =
                        listOf(
                            "Dynamic" to androidx.compose.ui.graphics.Color.Transparent,
                            "Red" to androidx.compose.ui.graphics.Color(0xFFED5564),
                            "Blue" to androidx.compose.ui.graphics.Color(0xFF1E88E5),
                            "Green" to androidx.compose.ui.graphics.Color(0xFF43A047),
                            "Purple" to androidx.compose.ui.graphics.Color(0xFF8E24AA),
                            "Orange" to androidx.compose.ui.graphics.Color(0xFFFB8C00),
                        )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(colors) { (name, color) ->
                            PaletteItem(
                                name = name,
                                color = color,
                                isSelected =
                                    if (name == "Dynamic") {
                                        Settings.shared.selectedThemeColor == DefaultThemeColor.value.toLong()
                                    } else {
                                        Settings.shared.selectedThemeColor == color.value.toLong()
                                    },
                                colorScheme = colorScheme,
                                onClick = {
                                    if (name == "Dynamic") {
                                        Settings.shared.selectedThemeColor = DefaultThemeColor.value.toLong()
                                        if (!Settings.shared.dynamicTheme) {
                                            UiState.seedColor = DefaultThemeColor
                                        }
                                        Settings.shared.dynamicTheme = true
                                    } else {
                                        Settings.shared.selectedThemeColor = color.value.toLong()
                                        if (!Settings.shared.dynamicTheme) {
                                            UiState.seedColor = color
                                        }
                                        Settings.shared.dynamicTheme = false
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))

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
            // App layout selector
            SettingsActionRow(
                title = "App Layout",
                subtitle =
                    when (Settings.shared.appLayout) {
                        AppLayout.EXPRESS -> "Canvas - Clean foundation"
                        AppLayout.COMFORTABLE -> "Studio - Expanded workspace"
                        AppLayout.FOCUSED -> "Stage - Performance focused"
                        AppLayout.DYNAMIC -> "Flow - Streamlined experience"
                    },
                colorScheme = colorScheme,
                onClick = { UiState.showLayoutDialog = true },
            )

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
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Player",
            colorScheme = colorScheme,
            searchKeywords = listOf("player", "panel", "card", "artist", "art"),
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

            SettingsActionRow(
                title = "Slider Style",
                subtitle = "Choose your preferred slider appearance",
                colorScheme = colorScheme,
                onClick = { UiState.showSliderStyleDialog = true },
            )

            SettingsActionRow(
                title = "Player background style",
                subtitle =
                    when (Settings.shared.playerBackgroundStyle) {
                        PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred artwork"
                        PlayerBackgroundStyle.GRADIENT -> "Gradient"
                        PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient"
                    },
                colorScheme = colorScheme,
                onClick = { UiState.showPlayerBackgroundStyleDialog = true },
            )

            SettingsToggle(
                title = "Swap player buttons and song info",
                subtitle = "Places the player controls in the middle and song info on the left",
                checked = Settings.shared.swapPlayerControls,
                onCheckedChange = { Settings.shared.swapPlayerControls = it },
                colorScheme = colorScheme,
            )
        }

        // Layout dialog
        if (UiState.showLayoutDialog) {
            AppLayoutDialog(
                colorScheme = colorScheme,
                onDismiss = { UiState.showLayoutDialog = false },
                onLayoutSelected = { layout ->
                    Settings.shared.appLayout = layout
                    UiState.showLayoutDialog = false
                },
            )
        }

        // Slider style dialog
        if (UiState.showSliderStyleDialog) {
            SliderStyleDialog(
                colorScheme = colorScheme,
                onDismiss = { UiState.showSliderStyleDialog = false },
                onStyleSelected = { style ->
                    Settings.shared.sliderStyle = style
                    UiState.showSliderStyleDialog = false
                },
            )
        }

        // Player background style dialog
        if (UiState.showPlayerBackgroundStyleDialog) {
            PlayerBackgroundStyleDialog(
                colorScheme = colorScheme,
                onDismiss = { UiState.showPlayerBackgroundStyleDialog = false },
                onStyleSelected = { style ->
                    Settings.shared.playerBackgroundStyle = style
                    UiState.showPlayerBackgroundStyleDialog = false
                },
            )
        }
    }
}

@Composable
fun ThemeSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        // Back button and title row
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { UiState.showThemeSettings = false }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Theme & Colors",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        SettingsGroup(
            title = "Theme Mode",
            colorScheme = colorScheme,
            searchKeywords = listOf("mode", "dark", "light", "auto", "pure black", "theme"),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ThemeModeButton(
                    mode = ThemeMode.AUTO,
                    isSelected = Settings.shared.themeMode == ThemeMode.AUTO,
                    colorScheme = colorScheme,
                    onClick = { Settings.shared.themeMode = ThemeMode.AUTO },
                )
                ThemeModeButton(
                    mode = ThemeMode.LIGHT,
                    isSelected = Settings.shared.themeMode == ThemeMode.LIGHT,
                    colorScheme = colorScheme,
                    onClick = { Settings.shared.themeMode = ThemeMode.LIGHT },
                )
                ThemeModeButton(
                    mode = ThemeMode.DARK,
                    isSelected = Settings.shared.themeMode == ThemeMode.DARK && !Settings.shared.pureBlack,
                    colorScheme = colorScheme,
                    onClick = {
                        Settings.shared.themeMode = ThemeMode.DARK
                        Settings.shared.pureBlack = false
                    },
                )
                ThemeModeButton(
                    mode = ThemeMode.PURE_BLACK,
                    isSelected = Settings.shared.pureBlack,
                    colorScheme = colorScheme,
                    onClick = {
                        Settings.shared.themeMode = ThemeMode.DARK
                        Settings.shared.pureBlack = true
                    },
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Color Palette",
            colorScheme = colorScheme,
            searchKeywords = listOf("color", "palette", "accent", "primary"),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Choose your preferred color scheme",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                // Color palette grid (like Android app)
                val colors =
                    listOf(
                        "Dynamic" to androidx.compose.ui.graphics.Color.Transparent,
                        "Red" to
                            androidx.compose.ui.graphics
                                .Color(0xFFED5564),
                        "Blue" to
                            androidx.compose.ui.graphics
                                .Color(0xFF1E88E5),
                        "Green" to
                            androidx.compose.ui.graphics
                                .Color(0xFF43A047),
                        "Purple" to
                            androidx.compose.ui.graphics
                                .Color(0xFF8E24AA),
                        "Orange" to
                            androidx.compose.ui.graphics
                                .Color(0xFFFB8C00),
                    )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(colors) { (name, color) ->
                        PaletteItem(
                            name = name,
                            color = color,
                            isSelected =
                                if (name == "Dynamic") {
                                    Settings.shared.selectedThemeColor == DefaultThemeColor.value.toLong()
                                } else {
                                    Settings.shared.selectedThemeColor == color.value.toLong()
                                },
                            colorScheme = colorScheme,
                            onClick = {
                                if (name == "Dynamic") {
                                    Settings.shared.selectedThemeColor = DefaultThemeColor.value.toLong()
                                    if (!Settings.shared.dynamicTheme) {
                                        UiState.seedColor = DefaultThemeColor
                                    }
                                    Settings.shared.dynamicTheme = true
                                } else {
                                    Settings.shared.selectedThemeColor = color.value.toLong()
                                    if (!Settings.shared.dynamicTheme) {
                                        UiState.seedColor = color
                                    }
                                    Settings.shared.dynamicTheme = false
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeModeButton(
    mode: ThemeMode,
    isSelected: Boolean,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    val borderWidth by animateFloatAsState(
        targetValue = if (isSelected) 3f else 1f,
        animationSpec = tween(200),
    )

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 1f,
        animationSpec = tween(200),
    )

    val backgroundColor =
        when (mode) {
            ThemeMode.LIGHT -> androidx.compose.ui.graphics.Color.White
            ThemeMode.DARK -> androidx.compose.ui.graphics.Color.Black
            ThemeMode.AUTO -> colorScheme.surface
            ThemeMode.PURE_BLACK -> androidx.compose.ui.graphics.Color.Black
        }

    val borderColor = if (isSelected) colorScheme.primary else colorScheme.outline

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
                    }.clip(CircleShape)
                    .background(backgroundColor)
                    .border(borderWidth.dp, borderColor, CircleShape)
                    .clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            when (mode) {
                ThemeMode.AUTO -> {
                    Icon(
                        Icons.Outlined.Sync,
                        contentDescription = "Auto",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }

                ThemeMode.LIGHT -> {
                    Icon(
                        Icons.Outlined.LightMode,
                        contentDescription = "Light",
                        tint = androidx.compose.ui.graphics.Color.Black,
                        modifier = Modifier.size(20.dp),
                    )
                }

                ThemeMode.DARK -> {
                    Icon(
                        Icons.Outlined.DarkMode,
                        contentDescription = "Dark",
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                ThemeMode.PURE_BLACK -> {
                    Icon(
                        Icons.Outlined.Brightness4,
                        contentDescription = "Pure Black",
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Text(
            text =
                when (mode) {
                    ThemeMode.AUTO -> "Auto"
                    ThemeMode.LIGHT -> "Light"
                    ThemeMode.DARK -> "Dark"
                    ThemeMode.PURE_BLACK -> "Pure Black"
                },
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PaletteItem(
    name: String,
    color: androidx.compose.ui.graphics.Color,
    isSelected: Boolean,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    val cornerRadius by animateFloatAsState(
        targetValue = if (isSelected) 12f else 24f,
        animationSpec = tween(200),
    )

    val borderWidth by animateFloatAsState(
        targetValue = if (isSelected) 3f else 1f,
        animationSpec = tween(200),
    )

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = tween(200),
    )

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
                    }.clip(RoundedCornerShape(cornerRadius.dp))
                    .background(if (name == "Dynamic") colorScheme.primary else color)
                    .border(
                        borderWidth.dp,
                        if (isSelected) colorScheme.primary else colorScheme.outline,
                        RoundedCornerShape(cornerRadius.dp),
                    ).clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            if (name == "Dynamic") {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = "Dynamic",
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}



@Composable
fun AppLayoutDialog(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onLayoutSelected: (AppLayout) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("App Layout", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Choose your preferred interface layout",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )

                val layouts =
                    listOf(
                        AppLayout.EXPRESS to "Canvas",
                        AppLayout.COMFORTABLE to "Studio",
                        AppLayout.FOCUSED to "Stage",
                        AppLayout.DYNAMIC to "Flow",
                    )

                layouts.forEach { (layout, name) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onLayoutSelected(layout) }
                                .background(
                                    if (Settings.shared.appLayout == layout) {
                                        colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        colorScheme.surface
                                    },
                                    RoundedCornerShape(8.dp),
                                ).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight =
                                if (Settings.shared.appLayout == layout) FontWeight.SemiBold
                                else FontWeight.Normal,
                            color = colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}


