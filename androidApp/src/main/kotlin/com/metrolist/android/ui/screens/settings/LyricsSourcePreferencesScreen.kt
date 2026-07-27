/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.R
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.api.lyrics.LyricsProviderRegistry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import sh.calvin.reorderable.ReorderableColumn

@Composable
private fun lyricsUpstreamDisplayLabel(canonicalName: String): String {
    val p = LyricsProvider.parseTokenFromSettings(canonicalName) ?: return canonicalName
    return when (p) {
        LyricsProvider.LYRICSPLUS -> stringResource(R.string.brand_lyrics_plus)
        LyricsProvider.BETTERLYRICS -> stringResource(R.string.brand_better_lyrics)
        LyricsProvider.UNISON -> stringResource(R.string.brand_unison)
        LyricsProvider.LRCLIB -> stringResource(R.string.brand_lrclib)
        LyricsProvider.KUGOU -> stringResource(R.string.brand_kugou)
        LyricsProvider.PAXSENIX -> stringResource(R.string.brand_paxsenix)
        else -> p.name
    }
}

@Composable
fun LyricsSourcePreferencesScreen(onNavigateBack: () -> Unit) {
    val orderKey = Settings.shared.lyricsProviderOrder
    val enabledKey = Settings.shared.lyricsEnabledProviders
    val isTv = LocalIsTv.current

    var providerOrder by remember { mutableStateOf(LyricsProviderRegistry.normalizedProviderOrder(orderKey)) }
    var enabledProviders by remember {
        mutableStateOf(
            enabledKey
                .let { LyricsProvider.parseEnabledFromStoredCsv(it) }
                .asSequence()
                .map { it.name }
                .filter { it.isNotBlank() }
                .toSet(),
        )
    }

    LaunchedEffect(orderKey, enabledKey) {
        providerOrder = LyricsProviderRegistry.normalizedProviderOrder(orderKey)
        enabledProviders =
            enabledKey
                .let { LyricsProvider.parseEnabledFromStoredCsv(it) }
                .asSequence()
                .map { it.name }
                .filter { it.isNotBlank() }
                .toSet()
    }

    SettingsSubScreen(
        title = stringResource(R.string.lyrics_source_preference),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            description = stringResource(R.string.lyrics_upstream_providers_desc),
        ) {
            ReorderableColumn(
                list = providerOrder,
                onSettle = { fromIndex, toIndex ->
                    providerOrder =
                        providerOrder.toMutableList().apply {
                            add(toIndex, removeAt(fromIndex))
                        }
                    Settings.shared.lyricsProviderOrder =
                        LyricsProviderRegistry.serializeProviderOrder(providerOrder)
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { index, providerName, isDragging ->
                ReorderableItem {
                    val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, tween(200))
                    val checked = providerName in enabledProviders
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(RoundedCornerShape(12.dp)),
                        onClick = {
                            enabledProviders = if (checked) enabledProviders - providerName else enabledProviders + providerName
                            Settings.shared.lyricsEnabledProviders = enabledProviders.joinToString(",")
                        },
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = elevation,
                        color =
                            if (isDragging) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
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
                                MetrolistIcons.Filled.DragIndicator,
                                contentDescription = stringResource(R.string.drag_to_reorder),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(24.dp).draggableHandle(),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    lyricsUpstreamDisplayLabel(providerName),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = stringResource(lyricsProviderDescriptionRes(providerName)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isTv) {
                                IconButton(
                                    onClick = {
                                        providerOrder = providerOrder.toMutableList().apply { add(index - 1, removeAt(index)) }
                                        Settings.shared.lyricsProviderOrder = LyricsProviderRegistry.serializeProviderOrder(providerOrder)
                                    },
                                    enabled = index > 0,
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.move_up),
                                        modifier = Modifier.graphicsLayer { rotationZ = 180f },
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        providerOrder = providerOrder.toMutableList().apply { add(index + 1, removeAt(index)) }
                                        Settings.shared.lyricsProviderOrder = LyricsProviderRegistry.serializeProviderOrder(providerOrder)
                                    },
                                    enabled = index < providerOrder.lastIndex,
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.move_down),
                                    )
                                }
                            }
                            ExpressiveSwitch(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    enabledProviders =
                                        if (isChecked) {
                                            enabledProviders + providerName
                                        } else {
                                            enabledProviders - providerName
                                        }
                                    Settings.shared.lyricsEnabledProviders = enabledProviders.joinToString(",")
                                },
                                modifier = Modifier.focusProperties { canFocus = !isTv },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun lyricsProviderDescriptionRes(providerName: String): Int =
    when (providerName.uppercase()) {
        "BETTERLYRICS" -> R.string.lyrics_provider_better_lyrics_description
        "LRCLIB" -> R.string.lyrics_provider_lrclib_description
        "KUGOU" -> R.string.lyrics_provider_kugou_description
        "PAXSENIX" -> R.string.lyrics_provider_paxsenix_description
        "LYRICSPLUS" -> R.string.lyrics_provider_lyrics_plus_description
        "UNISON" -> R.string.lyrics_provider_unison_description
        else -> R.string.lyrics_provider_unknown_description
    }
