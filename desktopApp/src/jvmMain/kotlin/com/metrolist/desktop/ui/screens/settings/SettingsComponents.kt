/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.cd_collapse
import com.metrolist.desktop.generated.resources.cd_expand
import com.metrolist.desktop.state.LanguageCodeToName
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsToggle(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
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
                color = colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
                fontWeight = FontWeight.Medium,
            )

            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
                )
            }
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            thumbContent =
                if (checked) {
                    {
                        Icon(
                            imageVector = MetrolistIcons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
        )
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
    val trackThickness =
        Settings.shared.sliderTrackThicknessDp
            .coerceIn(2f, 10f)
            .dp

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
                        track = { sliderState ->
                            PlayerSliderTrack(
                                sliderState = sliderState,
                                colors = sliderColors,
                                trackHeight = trackThickness,
                            )
                        },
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
                        strokeWidth = trackThickness,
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
                                trackHeight = trackThickness,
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
                        strokeWidth = trackThickness,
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

/** Lampcord-style settings layout: a centered content column capped at 850dp with generous spacing. */
@Composable
fun SettingsLayout(content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 600.dp

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isCompact) 16.dp else 48.dp)
                    .padding(
                        top = if (isCompact) 20.dp else 28.dp,
                        bottom = if (isCompact) 20.dp else 28.dp,
                    ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 850.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 24.dp else 48.dp),
            ) {
                content()
            }
        }
    }
}

/**
 * Lampcord-style section: an icon + bold title header followed by [content].
 * Hides the whole section when [searchKeywords] don't match the active settings search query.
 */
@Composable
fun SettingsSectionHeader(
    title: String,
    icon: ImageVector,
    colorScheme: ColorScheme,
    searchKeywords: List<String> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val searchQuery = LocalSettingsSearchQuery.current.lowercase()

    if (searchQuery.isNotEmpty() && searchKeywords.isNotEmpty()) {
        val matches =
            searchKeywords.any { keyword ->
                keyword.lowercase().contains(searchQuery) || searchQuery.contains(keyword.lowercase())
            }
        if (!matches) return
    }

    BoxWithConstraints {
        val isCompact = maxWidth < 600.dp

        Column(verticalArrangement = Arrangement.spacedBy(if (isCompact) 16.dp else 24.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCompact) 20.dp else 24.dp),
                    tint = colorScheme.onSurface,
                )
                Text(
                    text = title,
                    style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 20.dp),
            ) {
                content()
            }
        }
    }
}

/**
 * Desktop port of the Android `Material3SettingsGroup`: flat `surfaceContainer`
 * tiles with connected rounding, 4dp gaps, and a pressed `surfaceContainerHigh` state.
 */
@Composable
fun Material3SettingsGroup(
    title: String? = null,
    colorScheme: ColorScheme,
    searchKeywords: List<String> = emptyList(),
    items: List<Material3SettingsItem>,
    horizontalPadding: Dp = 16.dp,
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

    Column(modifier = Modifier.fillMaxWidth()) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp, start = 16.dp, end = 32.dp),
            )
        }

        if (items.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEachIndexed { index, item ->
                    Material3SettingsItemRow(
                        item = item,
                        isFirst = index == 0,
                        isLast = index == items.lastIndex,
                        horizontalPadding = horizontalPadding,
                    )
                }
            }
        }
    }
}

/**
 * Individual settings tile with connected rounding: 20dp corners on the first/last
 * ends of the group, 5dp on shared edges, animated to `surfaceContainerHigh` while pressed.
 */
@Composable
private fun Material3SettingsItemRow(
    item: Material3SettingsItem,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    horizontalPadding: Dp = 16.dp,
) {
    val cornerRadius = 20.dp
    val reducedRadius = 5.dp
    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) cornerRadius else reducedRadius,
            topEnd = if (isFirst) cornerRadius else reducedRadius,
            bottomStart = if (isLast) cornerRadius else reducedRadius,
            bottomEnd = if (isLast) cornerRadius else reducedRadius,
        )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val backgroundColor by animateColorAsState(
        targetValue =
            if (isPressed) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        label = "backgroundColor",
    )

    Row(
        modifier =
            item.modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding)
                .clip(shape)
                .background(color = backgroundColor)
                .then(
                    if (item.checked != null) {
                        Modifier.toggleable(
                            value = item.checked,
                            enabled = item.enabled && item.onClick != null,
                            role = Role.Switch,
                            interactionSource = interactionSource,
                            indication = null,
                            onValueChange = { item.onClick?.invoke() },
                        )
                    } else {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = item.enabled && item.onClick != null,
                            onClick = { item.onClick?.invoke() },
                        )
                    },
                ).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.leadingContent != null) {
            item.leadingContent.invoke()
            Spacer(modifier = Modifier.width(16.dp))
        } else if (item.icon != null) {
            Box(
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            item.iconContainerColor
                                ?: MaterialTheme.colorScheme.primary.copy(alpha = if (item.isHighlighted) 0.15f else 0.1f),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint =
                        item.iconTint
                            ?: if (!item.enabled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            } else if (item.isHighlighted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                            },
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            ProvideTextStyle(
                MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Normal,
                    color =
                        if (!item.enabled) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                ),
            ) {
                item.title()
            }

            item.description?.let { desc ->
                Spacer(modifier = Modifier.height(2.dp))
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        color =
                            if (!item.enabled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    ),
                ) {
                    desc()
                }
            }
        }

        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Data class for Material 3 settings item (desktop port of the Android component).
 * A non-null [checked] renders the row as a switch toggle, otherwise it is a plain clickable row.
 */
data class Material3SettingsItem(
    val icon: ImageVector? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val title: @Composable () -> Unit,
    val description: (@Composable () -> Unit)? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val isHighlighted: Boolean = false,
    val enabled: Boolean = true,
    val iconContainerColor: Color? = null,
    val iconTint: Color? = null,
    val modifier: Modifier = Modifier,
    val checked: Boolean? = null,
    val onClick: (() -> Unit)? = null,
)

/** Desktop settings switch with the Metrolist check/close thumb. */
@Composable
fun SettingsSwitch(
    checked: Boolean,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        enabled = enabled,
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

/** Chevron indicator for expandable settings tiles, rotating from right to down. */
@Composable
fun SettingsChevron(
    expanded: Boolean,
    enabled: Boolean = true,
    colorScheme: ColorScheme,
) {
    val rotation by animateFloatAsState(targetValue = if (expanded) 90f else 0f, animationSpec = tween(200))
    Icon(
        imageVector = MetrolistIcons.Default.ChevronRight,
        contentDescription = stringResource(if (expanded) Res.string.cd_collapse else Res.string.cd_expand),
        modifier = Modifier.graphicsLayer { rotationZ = rotation },
        tint = colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f),
    )
}
