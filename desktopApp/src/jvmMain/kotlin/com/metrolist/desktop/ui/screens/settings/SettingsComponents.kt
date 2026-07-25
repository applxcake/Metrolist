/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.CountryCodeToName
import com.metrolist.desktop.state.LanguageCodeToName
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import sh.calvin.reorderable.ReorderableColumn

@Composable
fun SettingsToggleWithIcon(
    title: String,
    subtitle: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Icon container to match Android app style
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(10.dp),
            color = colorScheme.secondaryContainer,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(8.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = {
                Icon(
                    imageVector = if (checked) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
        )
    }
}

@Composable
fun SettingsTextField(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
    colorScheme: ColorScheme,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
    ) {
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { UiState.isTextInputFocused = it.isFocused },
            label = { Text(title) },
            placeholder = placeholder?.let { { Text(it) } },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
    }
}

@Composable
fun SettingsNavigationWithIcon(
    title: String,
    subtitle: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        color = androidx.compose.ui.graphics.Color.Transparent,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Icon container to match Android app style
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.secondaryContainer,
            ) {
                Icon(
                    icon,
                    contentDescription = title,
                    tint = colorScheme.onSecondaryContainer,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsGroup(
    title: String,
    colorScheme: ColorScheme,
    searchKeywords: List<String> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val searchQuery = LocalSettingsSearchQuery.current.lowercase()

    // Filter based on search query
    if (searchQuery.isNotEmpty() && searchKeywords.isNotEmpty()) {
        val matches =
            searchKeywords.any { keyword ->
                keyword.lowercase().contains(searchQuery) || searchQuery.contains(keyword.lowercase())
            }
        if (!matches) return
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun SettingsToggle(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )

            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = {
                Icon(
                    imageVector = if (checked) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
        )
    }
}

@Composable
fun SettingsActionRow(
    title: String,
    subtitle: String,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SettingsExpandableActionRow(
    title: String,
    subtitle: String? = null,
    colorScheme: ColorScheme,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val rotation by animateFloatAsState(targetValue = if (expanded) 90f else 0f, animationSpec = tween(200))

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(16.dp)
                    .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                )
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Icon(
                imageVector = MetrolistIcons.Default.ChevronRight,
                contentDescription = if (expanded) "Collapse" else "Expand",
                modifier = Modifier.graphicsLayer { rotationZ = rotation },
                tint = colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                content()
            }
        }
    }
}

fun lyricsProviderLabel(provider: LyricsProvider) =
    when (provider) {
        LyricsProvider.AUTO -> "Auto"
        LyricsProvider.BETTERLYRICS -> "BetterLyrics"
        LyricsProvider.UNISON -> "Unison"
        LyricsProvider.SIMPMUSIC -> "SimpMusic"
        LyricsProvider.LRCLIB -> "LrcLib"
        LyricsProvider.KUGOU -> "KuGou"
        LyricsProvider.PAXSENIX -> "Paxsenix"
        LyricsProvider.YOUTUBESUBTITLE -> "YouTube Subtitle"
        LyricsProvider.LYRICSPLUS -> "LyricsPlus"
        LyricsProvider.YOUTUBE -> "YouTube"
    }

fun lyricsProviderDescription(provider: LyricsProvider) =
    when (provider) {
        LyricsProvider.BETTERLYRICS -> {
            "Word-synced TTML with singer roles, background vocals, and transliterations when available."
        }

        LyricsProvider.UNISON -> {
            "Crowdsourced source matching by YouTube ID or track metadata that can return word-synced, line-synced, or plain lyrics."
        }

        LyricsProvider.LRCLIB -> {
            "Community database with line-synced or plain lyrics."
        }

        LyricsProvider.KUGOU -> {
            "Line-synced LRC with duration matching, especially useful for Chinese and Asian music."
        }

        LyricsProvider.PAXSENIX -> {
            "Searches Apple Music and retrieves its word-synced lyrics, background vocals, and transliterations."
        }

        LyricsProvider.LYRICSPLUS -> {
            "Multi-backend source with word or line timing, singer roles, background vocals, and transliterations."
        }

        LyricsProvider.YOUTUBESUBTITLE -> {
            "Timed lyrics from YouTube subtitle tracks."
        }

        LyricsProvider.YOUTUBE -> {
            "Lyrics supplied directly by YouTube Music."
        }

        LyricsProvider.SIMPMUSIC -> {
            "Synced lyrics matched from the YouTube video ID."
        }

        LyricsProvider.AUTO -> {
            "Tries enabled providers in priority order."
        }
    }

@Composable
fun LyricsProviderPriorityDialog(
    onDismiss: () -> Unit,
    colorScheme: ColorScheme,
) {
    var localOrder by remember { mutableStateOf(LyricsState.lyricsProviderOrder) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    LyricsState.updateLyricsProviderOrder(localOrder)
                    onDismiss()
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text("Lyrics Provider Priority")
        },
        text = {
            Column {
                Text(
                    "Drag to reorder providers by preference. Higher position -> higher priority.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                ReorderableColumn(
                    list = localOrder,
                    onSettle = { fromIndex, toIndex ->
                        val newMutableList = localOrder.toMutableList()
                        val item = newMutableList.removeAt(fromIndex)
                        newMutableList.add(toIndex, item)
                        localOrder = newMutableList
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) { index, provider, isDragging ->
                    ReorderableItem {
                        val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp, tween(200))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            shadowElevation = elevation,
                            color = if (isDragging) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .semantics {
                                            customActions =
                                                buildList {
                                                    if (index > 0) {
                                                        add(
                                                            CustomAccessibilityAction("Move up") {
                                                                localOrder =
                                                                    localOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                                                                true
                                                            },
                                                        )
                                                    }
                                                    if (index < localOrder.lastIndex) {
                                                        add(
                                                            CustomAccessibilityAction("Move down") {
                                                                localOrder =
                                                                    localOrder.toMutableList().apply { add(index + 1, removeAt(index)) }
                                                                true
                                                            },
                                                        )
                                                    }
                                                }
                                        }.onPreviewKeyEvent { event ->
                                            if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                                            when {
                                                event.key == Key.DirectionUp && index > 0 -> {
                                                    localOrder = localOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                                                    true
                                                }

                                                event.key == Key.DirectionDown && index < localOrder.lastIndex -> {
                                                    localOrder = localOrder.toMutableList().apply { add(index + 1, removeAt(index)) }
                                                    true
                                                }

                                                else -> {
                                                    false
                                                }
                                            }
                                        }.focusable()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    MetrolistIcons.Default.DragIndicator,
                                    contentDescription = "Drag to reorder",
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(20.dp).draggableHandle(),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        lyricsProviderLabel(provider),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        lyricsProviderDescription(provider),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        containerColor = colorScheme.surface,
        modifier = Modifier.widthIn(max = 400.dp),
    )
}

@Composable
fun LanguageDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    title: String,
    current: String,
    colorScheme: ColorScheme,
) {
    val sortedLanguages = LanguageCodeToName.toList().sortedBy { it.second }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text(title)
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 400.dp).semantics { selectableGroup() },
            ) {
                items(sortedLanguages) { (code, name) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = current == code,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(code) },
                                ).padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = current == code,
                            onClick = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (code != sortedLanguages.last().first) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            thickness = 0.5.dp,
                            color = colorScheme.outline.copy(alpha = 0.3f),
                        )
                    }
                }
            }
        },
        containerColor = colorScheme.surface,
        modifier = Modifier.widthIn(max = 500.dp),
    )
}

@Composable
fun CountryDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    title: String,
    current: String,
    colorScheme: ColorScheme,
) {
    val sortedCountries = CountryCodeToName.toList().sortedBy { it.second }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text(title)
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 400.dp).semantics { selectableGroup() },
            ) {
                items(sortedCountries) { (code, name) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = current == code,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(code) },
                                ).padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = current == code,
                            onClick = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (code != sortedCountries.last().first) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            thickness = 0.5.dp,
                            color = colorScheme.outline.copy(alpha = 0.3f),
                        )
                    }
                }
            }
        },
        containerColor = colorScheme.surface,
        modifier = Modifier.widthIn(max = 500.dp),
    )
}

@Composable
fun TopListLengthDialog(
    onDismiss: () -> Unit,
    onSelect: (Float) -> Unit,
    current: Float,
    colorScheme: ColorScheme,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
        title = {
            Text("Top List Length")
        },
        text = {
            Column {
                Text(
                    "Number of items to show in Top playlist sections",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                var sliderValue by remember { mutableStateOf(current) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("1", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        onValueChangeFinished = { onSelect(sliderValue) },
                        valueRange = 1f..100f,
                        steps = 98,
                        modifier = Modifier.weight(1f),
                        colors =
                            SliderDefaults.colors(
                                thumbColor = colorScheme.primary,
                                activeTrackColor = colorScheme.primary,
                                inactiveTrackColor = colorScheme.outline,
                            ),
                    )
                    Text("100", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
                }
                Text(
                    "${sliderValue.toInt()} items",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                )
            }
        },
        containerColor = colorScheme.surface,
        modifier = Modifier.widthIn(max = 400.dp),
    )
}

@Composable
fun QuickPicksDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    current: String,
    colorScheme: ColorScheme,
) {
    val options =
        listOf(
            "QUICK_PICKS" to "Quick Picks",
            "LAST_LISTEN" to "Last Listen",
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = {
            Text("Quick Picks Algorithm")
        },
        text = {
            Column {
                Text(
                    "Choose the algorithm for home screen quick picks section",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                options.forEach { (code, name) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = current == code,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(code) },
                                ).padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = current == code,
                            onClick = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (code != options.last().first) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colorScheme.outline.copy(alpha = 0.3f),
                        )
                    }
                }
            }
        },
        containerColor = colorScheme.surface,
        modifier = Modifier.widthIn(max = 400.dp),
    )
}

@Composable
fun SliderStyleDialog(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onStyleSelected: (SliderStyle) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Slider Style", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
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
                        onClick = { onStyleSelected(SliderStyle.DEFAULT) },
                    )
                    SliderStyleOption(
                        style = SliderStyle.WAVY,
                        isSelected = Settings.shared.sliderStyle == SliderStyle.WAVY,
                        colorScheme = colorScheme,
                        modifier = Modifier.weight(1f),
                        onClick = { onStyleSelected(SliderStyle.WAVY) },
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
                        onClick = { onStyleSelected(SliderStyle.SLIM) },
                    )
                    if (SliderStyle.entries.contains(SliderStyle.SQUIGGLY)) {
                        SliderStyleOption(
                            style = SliderStyle.SQUIGGLY,
                            isSelected = Settings.shared.sliderStyle == SliderStyle.SQUIGGLY,
                            colorScheme = colorScheme,
                            modifier = Modifier.weight(1f),
                            onClick = { onStyleSelected(SliderStyle.SQUIGGLY) },
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SliderStyleOption(
    style: SliderStyle,
    isSelected: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val borderColor = if (isSelected) colorScheme.primary else colorScheme.outlineVariant
    var previewValue by remember { mutableStateOf(0.6f) }
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = colorScheme.primary,
            activeTrackColor = colorScheme.primary,
            inactiveTrackColor = colorScheme.outline.copy(alpha = 0.4f),
        )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .clickable { onClick() }
                .padding(12.dp),
    ) {
        // Slider preview based on style
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when (style) {
                SliderStyle.DEFAULT -> {
                    // Standard Material3 slider with vertical pill thumb
                    Slider(
                        value = previewValue,
                        onValueChange = { previewValue = it },
                        colors = sliderColors,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                    )
                }

                SliderStyle.WAVY,
                SliderStyle.LINEAR_WAVY,
                -> {
                    // Wavy slider preview
                    WavySlider(
                        value = previewValue,
                        onValueChange = { previewValue = it },
                        colors = sliderColors,
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                        isPlaying = true,
                        strokeWidth = 3.dp,
                        thumbRadius = 6.dp,
                    )
                }

                SliderStyle.SLIM,
                SliderStyle.LINEAR,
                -> {
                    // Slim slider preview - no thumb, only track
                    Slider(
                        value = previewValue,
                        onValueChange = { previewValue = it },
                        thumb = { },
                        track = { sliderState ->
                            PlayerSliderTrack(
                                sliderState = sliderState,
                                colors = sliderColors,
                                trackHeight = 6.dp,
                            )
                        },
                        modifier = Modifier.height(32.dp),
                    )
                }

                SliderStyle.SQUIGGLY -> {
                    // Squiggly slider preview
                    SquigglySlider(
                        value = previewValue,
                        onValueChange = { previewValue = it },
                        colors = sliderColors,
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        isPlaying = true,
                    )
                }
            }
        }

        Text(
            text = style.name.lowercase().replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PlayerBackgroundStyleDialog(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onStyleSelected: (PlayerBackgroundStyle) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Player Background Style", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                modifier = Modifier.semantics { selectableGroup() },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayerBackgroundStyle.entries.forEach { style ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = Settings.shared.playerBackgroundStyle == style,
                                    role = Role.RadioButton,
                                    onClick = { onStyleSelected(style) },
                                ).padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(
                            selected = Settings.shared.playerBackgroundStyle == style,
                            onClick = null,
                        )
                        Column {
                            Text(
                                text =
                                    when (style) {
                                        PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred Artwork"
                                        PlayerBackgroundStyle.SOLID -> "Solid"
                                        PlayerBackgroundStyle.GRADIENT -> "Gradient"
                                        PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated Gradient"
                                    },
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text =
                                    when (style) {
                                        PlayerBackgroundStyle.BLURRED_ARTWORK -> "Blurred album artwork as background"
                                        PlayerBackgroundStyle.SOLID -> "Solid surface background"
                                        PlayerBackgroundStyle.GRADIENT -> "Static gradient based on album color"
                                        PlayerBackgroundStyle.ANIMATED_GRADIENT -> "Animated gradient based on album color"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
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
