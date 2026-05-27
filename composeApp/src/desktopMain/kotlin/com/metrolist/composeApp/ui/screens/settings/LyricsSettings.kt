package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.LyricsState
import com.metrolist.composeApp.state.UiState
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.Settings
import kotlin.math.roundToInt
import sh.calvin.reorderable.ReorderableColumn
import sh.calvin.reorderable.ReorderableItem

@Composable
fun LyricsSettingsScreen(colorScheme: ColorScheme) {
    val orderKey = Settings.shared.lyricsProviderOrder
    val enabledKey = Settings.shared.lyricsEnabledProviders

    var localOrder by remember { mutableStateOf(LyricsProvider.parseUserOrderFromStoredCsv(orderKey)) }
    var localEnabled by remember {
        mutableStateOf(
            enabledKey.split(",")
                .mapNotNull { LyricsProvider.parseTokenFromSettings(it) }
                .filter { it != LyricsProvider.AUTO && it in LyricsProvider.userConfigurable }
                .toSet(),
        )
    }

    LaunchedEffect(orderKey, enabledKey) {
        localOrder = LyricsProvider.parseUserOrderFromStoredCsv(orderKey)
        localEnabled =
            enabledKey.split(",")
                .mapNotNull { LyricsProvider.parseTokenFromSettings(it) }
                .filter { it != LyricsProvider.AUTO && it in LyricsProvider.userConfigurable }
                .toSet()
    }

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
                    "Lyrics",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SettingsGroup(
                title = "Lyrics sources",
                colorScheme = colorScheme,
                searchKeywords = listOf("lyrics", "providers", "priority", "reorder"),
            ) {
                var sourcesExpanded by remember { mutableStateOf(false) }

                SettingsExpandableActionRow(
                    title = "Sources",
                    subtitle = "Drag to set priority. Toggle to enable or disable each source.",
                    colorScheme = colorScheme,
                    expanded = sourcesExpanded,
                    onToggle = { sourcesExpanded = !sourcesExpanded },
                ) {
                    ReorderableColumn(
                        list = localOrder,
                        onSettle = { fromIndex, toIndex ->
                            val newMutableList = localOrder.toMutableList()
                            val item = newMutableList.removeAt(fromIndex)
                            newMutableList.add(toIndex, item)
                            localOrder = newMutableList
                            LyricsState.updateLyricsProviderOrder(newMutableList)
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) { _, provider, isDragging ->
                        ReorderableItem {
                            val elevation by animateDpAsState(if (isDragging) 8.dp else 2.dp, tween(200))
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .shadow(elevation, RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                color =
                                    if (isDragging) {
                                        colorScheme.surfaceContainerHigh
                                    } else {
                                        colorScheme.surfaceContainerLow
                                    },
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.DragIndicator,
                                        contentDescription = "Drag to reorder",
                                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier =
                                            Modifier
                                                .size(24.dp)
                                                .draggableHandle(),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = lyricsProviderLabel(provider),
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Switch(
                                        checked = provider in localEnabled,
                                        onCheckedChange = { enabled ->
                                            localEnabled =
                                                if (enabled) {
                                                    localEnabled + provider
                                                } else {
                                                    localEnabled - provider
                                                }
                                            LyricsState.updateLyricsEnabledProviders(localEnabled.toList())
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (provider in localEnabled) Icons.Filled.Check else Icons.Filled.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsGroup(
                title = "Lyrics display",
                colorScheme = colorScheme,
                searchKeywords = listOf("lyrics", "display", "show"),
            ) {
                LyricsDisplayGroupContent(colorScheme)
            }
        }

        item {
            SettingsGroup(
                title = "AI Translation",
                colorScheme = colorScheme,
                searchKeywords = listOf("ai", "translation", "lyrics", "model", "api"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "AI-powered lyrics translation",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    Text(
                        "Coming soon - AI translation features will be available in a future update",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.LyricsDisplayGroupContent(colorScheme: ColorScheme) {
    SettingsToggle(
        title = "Show lyrics",
        subtitle = "Displays lyrics in the player when available",
        checked = Settings.shared.showLyrics,
        onCheckedChange = { Settings.shared.showLyrics = it },
        colorScheme = colorScheme,
    )

    var textPositionExpanded by remember { mutableStateOf(false) }
    SettingsExpandableActionRow(
        title = "Lyrics text position",
        subtitle =
            when (Settings.shared.lyricsTextPosition.uppercase()) {
                "LEFT" -> "Left"
                "RIGHT" -> "Right"
                else -> "Center"
            },
        colorScheme = colorScheme,
        expanded = textPositionExpanded,
        onToggle = { textPositionExpanded = !textPositionExpanded },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("LEFT", "CENTER", "RIGHT").forEach { value ->
                val label =
                    when (value) {
                        "LEFT" -> "Left"
                        "RIGHT" -> "Right"
                        else -> "Center"
                    }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Settings.shared.lyricsTextPosition = value
                                textPositionExpanded = false
                            }
                            .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = Settings.shared.lyricsTextPosition.uppercase() == value,
                        onClick = {
                            Settings.shared.lyricsTextPosition = value
                            textPositionExpanded = false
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
        title = "Respect agent positioning",
        subtitle =
            "When on, first agent is left and second is right. When off, both agents follow the lyrics text position.",
        checked = Settings.shared.respectAgentPositioning,
        onCheckedChange = { Settings.shared.respectAgentPositioning = it },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Change lyrics on tap",
        subtitle = "When on, tapping a line seeks to the start of that line. When off, taps do nothing.",
        checked = Settings.shared.lyricsClickToSeek,
        onCheckedChange = { Settings.shared.lyricsClickToSeek = it },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Auto-scroll lyrics",
        subtitle = "Scroll synced lyrics automatically with playback.",
        checked = Settings.shared.lyricsAutoScroll,
        onCheckedChange = { Settings.shared.lyricsAutoScroll = it },
        colorScheme = colorScheme,
    )
    SettingsToggle(
        title = "Glow effect",
        subtitle = "Add glowing animation and bounce effect to active lyrics",
        checked = Settings.shared.lyricsGlowEffect,
        onCheckedChange = { Settings.shared.lyricsGlowEffect = it },
        colorScheme = colorScheme,
    )
    AnimationStyleSelector(colorScheme)
    TextSizeSelector(colorScheme)
    LineSpacingSelector(colorScheme)
}

@Composable
private fun ColumnScope.AnimationStyleSelector(colorScheme: ColorScheme) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf("APPLE", "FADE", "GLOW", "SLIDE", "KARAOKE", "NONE")
    val labels =
        mapOf(
            "APPLE" to "Apple Music",
            "FADE" to "Fade",
            "GLOW" to "Glow",
            "SLIDE" to "Slide",
            "KARAOKE" to "Karaoke",
            "NONE" to "None",
        )

    SettingsExpandableActionRow(
        title = "Word-by-word animation style",
        subtitle = labels[Settings.shared.lyricsAnimationStyle] ?: Settings.shared.lyricsAnimationStyle,
        colorScheme = colorScheme,
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { value ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Settings.shared.lyricsAnimationStyle = value
                                expanded = false
                            }
                            .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = Settings.shared.lyricsAnimationStyle == value,
                        onClick = {
                            Settings.shared.lyricsAnimationStyle = value
                            expanded = false
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        labels[value] ?: value,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.TextSizeSelector(colorScheme: ColorScheme) {
    var showDialog by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(Settings.shared.lyricsTextSize) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    Settings.shared.lyricsTextSize = sliderValue
                    showDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            },
            title = { Text("Lyrics text size") },
            text = {
                Column {
                    Text(
                        "${sliderValue.roundToInt()}sp",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        valueRange = 10f..40f,
                        steps = 30,
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(
                            thumbColor = colorScheme.primary,
                            activeTrackColor = colorScheme.primary,
                            inactiveTrackColor = colorScheme.outline,
                        ),
                    )
                }
            },
            containerColor = colorScheme.surface,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().clickable { showDialog = true }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Lyrics text size",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Text(
                "${Settings.shared.lyricsTextSize.roundToInt()}sp",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ColumnScope.LineSpacingSelector(colorScheme: ColorScheme) {
    var showDialog by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(Settings.shared.lyricsLineSpacing * 10f) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    Settings.shared.lyricsLineSpacing = sliderValue / 10f
                    showDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            },
            title = { Text("Lyrics line spacing") },
            text = {
                Column {
                    Text(
                        "%.1fx".format(sliderValue / 10f),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        valueRange = 10f..25f,
                        steps = 15,
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(
                            thumbColor = colorScheme.primary,
                            activeTrackColor = colorScheme.primary,
                            inactiveTrackColor = colorScheme.outline,
                        ),
                    )
                }
            },
            containerColor = colorScheme.surface,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().clickable { showDialog = true }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Lyrics line spacing",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
            Text(
                "%.1fx".format(Settings.shared.lyricsLineSpacing),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
