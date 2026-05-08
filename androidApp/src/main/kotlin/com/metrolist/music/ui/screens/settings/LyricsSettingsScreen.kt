/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
import com.metrolist.music.constants.Preferences
import com.metrolist.music.constants.getPreferences
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun LyricsSettingsScreen(onNavigateBack: () -> Unit) {
    val prefs = getPreferences()
    var showPriorityDialog by remember { mutableStateOf(false) }

    val allProviders =
        remember {
            com.metrolist.shared.api.lyrics.LyricsProviderRegistry
                .getProviderNames()
        }

    val enabledProviders =
        remember(prefs.lyricsEnabledProviders.value) {
            prefs.lyricsEnabledProviders.value
                .split(",")
                .filter { it.isNotBlank() }
                .toSet()
        }

    if (showPriorityDialog) {
        LyricsProviderPriorityDialog(
            prefs = prefs,
            onDismiss = { showPriorityDialog = false },
        )
    }

    SettingsSubScreen(
        title = stringResource(R.string.lyrics_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_providers),
        ) {
            val items =
                allProviders.map { providerName ->
                    val checked = providerName in enabledProviders
                    SwitchSettingsItem(
                        title = providerName,
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            val newEnabled =
                                if (isChecked) {
                                    enabledProviders + providerName
                                } else {
                                    enabledProviders - providerName
                                }
                            prefs.lyricsEnabledProviders.value = newEnabled.joinToString(",")
                        },
                    )
                }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEachIndexed { index, item ->
                    SettingsSubScreenItemRow(
                        item = item,
                        isFirst = index == 0,
                        isLast = false,
                    )
                }

                SettingsSubScreenItemRow(
                    item =
                        NavigationSettingsItem(
                            title = stringResource(R.string.lyrics_provider_priority),
                            description = stringResource(R.string.lyrics_provider_priority_desc),
                            onClick = { showPriorityDialog = true },
                        ),
                    isFirst = false,
                    isLast = true,
                )
            }
        }

        SettingsSubScreenGroup(
            title = stringResource(R.string.lyrics_display),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.lyrics_show_source),
                        checked = prefs.showLyrics.value,
                        onCheckedChange = { prefs.showLyrics.value = it },
                    ),
                ),
        )
    }
}

@Composable
private fun LyricsProviderPriorityDialog(
    prefs: Preferences,
    onDismiss: () -> Unit,
) {
    val providerOrder =
        remember(prefs.lyricsProviderOrder.value) {
            prefs.lyricsProviderOrder.value
                .split(",")
                .filter { it.isNotBlank() }
        }

    var localOrder by remember { mutableStateOf(providerOrder) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.lyrics_provider_priority),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.lyrics_provider_priority_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                val listState = rememberLazyListState()
                val reorderableState =
                    rememberReorderableLazyListState(listState) { from, to ->
                        localOrder = localOrder.toMutableList().apply { add(to.index, removeAt(from.index)) }
                    }

                LazyColumn(
                    state = listState,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(localOrder, key = { it }) { providerName ->
                        ReorderableItem(reorderableState, key = providerName) { isDragging ->
                            val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, tween(200))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = elevation,
                                color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.DragIndicator,
                                        contentDescription = "Drag to reorder",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp).draggableHandle(),
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        providerName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    prefs.lyricsProviderOrder.value = localOrder.joinToString(",")
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
