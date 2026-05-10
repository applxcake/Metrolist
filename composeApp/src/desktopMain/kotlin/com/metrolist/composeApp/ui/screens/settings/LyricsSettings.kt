package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.shadow
import com.metrolist.shared.settings.Settings
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.LyricsState
import com.metrolist.shared.model.LyricsProvider
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun LyricsSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { UiState.showLyricsSettings = false }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Lyrics",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        SettingsGroup(
            title = "Lyrics Providers",
            colorScheme = colorScheme,
            searchKeywords = listOf("lyrics", "providers", "priority", "reorder"),
        ) {
            var showProviderDialog by remember { mutableStateOf(false) }

            SettingsActionRow(
                title = "Configure lyrics providers",
                subtitle = "Reorder and enable/disable providers",
                colorScheme = colorScheme,
                onClick = { showProviderDialog = true },
            )

            if (showProviderDialog) {
                UnifiedLyricsProviderDialog(
                    onDismiss = { showProviderDialog = false },
                    colorScheme = colorScheme,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Lyrics Display",
            colorScheme = colorScheme,
            searchKeywords = listOf("lyrics", "display", "show"),
        ) {
            SettingsToggle(
                title = "Show lyrics",
                subtitle = "Displays lyrics in the player when available",
                checked = Settings.shared.showLyrics,
                onCheckedChange = { Settings.shared.showLyrics = it },
                colorScheme = colorScheme,
            )
        }

        Spacer(Modifier.height(16.dp))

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

@Composable
fun UnifiedLyricsProviderDialog(
    onDismiss: () -> Unit,
    colorScheme: ColorScheme,
) {
    val listState = rememberLazyListState()

    // Initialize local state with current provider order and enabled states
    val allProviders = remember { 
        LyricsProvider.entries.filter { it != LyricsProvider.AUTO } 
    }
    
    var localOrder by remember { mutableStateOf(LyricsState.lyricsProviderOrder) }
    var localEnabledProviders by remember { mutableStateOf(LyricsState.lyricsEnabledProviders.toSet()) }
    
    // Sync with current settings when dialog opens
    LaunchedEffect(Unit) {
        localOrder = LyricsState.lyricsProviderOrder
        localEnabledProviders = LyricsState.lyricsEnabledProviders.toSet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    // Apply changes
                    LyricsState.updateLyricsProviderOrder(localOrder)
                    LyricsState.updateLyricsEnabledProviders(localEnabledProviders.toList())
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
            Text("Configure Lyrics Providers")
        },
        text = {
            Column {
                Text(
                    "Drag to reorder providers and toggle switches to enable/disable. Higher position = higher priority.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                val reorderableState =
                    rememberReorderableLazyListState(listState) { from, to ->
                        val newMutableList = localOrder.toMutableList()
                        val item = newMutableList.removeAt(from.index)
                        newMutableList.add(to.index, item)
                        localOrder = newMutableList
                    }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().height(400.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                ) {
                    items(localOrder, key = { it.toString() }) { provider ->
                        ReorderableItem(reorderableState, key = provider.toString()) { isDragging ->
                            val elevation by animateDpAsState(if (isDragging) 8.dp else 2.dp, tween(200))
                            
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(elevation, RoundedCornerShape(12.dp)),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDragging) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Drag handle
                                    Icon(
                                        Icons.Default.DragIndicator,
                                        contentDescription = "Drag to reorder",
                                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .size(24.dp)
                                            .draggableHandle(),
                                    )
                                    
                                    Spacer(Modifier.width(12.dp))
                                    
                                    // Provider name
                                    Text(
                                        text = lyricsProviderLabel(provider),
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                    
                                    Spacer(Modifier.width(12.dp))
                                    
                                    // Enable/disable toggle
                                    Switch(
                                        checked = localEnabledProviders.contains(provider),
                                        onCheckedChange = { enabled ->
                                            if (enabled) {
                                                localEnabledProviders = localEnabledProviders + provider
                                            } else {
                                                localEnabledProviders = localEnabledProviders - provider
                                            }
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (localEnabledProviders.contains(provider)) Icons.Filled.Check else Icons.Filled.Close,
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
        },
        containerColor = colorScheme.surface,
        modifier = Modifier.widthIn(max = 500.dp),
    )
}
