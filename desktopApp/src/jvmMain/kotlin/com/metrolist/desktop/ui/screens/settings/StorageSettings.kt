/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun StorageSettingsScreen(colorScheme: ColorScheme) {
    fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024L * 1024L)
        val kb = bytes / 1024L
        return if (mb > 0) {
            "$mb MB"
        } else if (kb > 0) {
            "$kb KB"
        } else {
            "$bytes B"
        }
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
                    "Storage",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            Material3SettingsGroup(
                title = "Downloaded Songs",
                colorScheme = colorScheme,
                searchKeywords = listOf("downloads", "cache", "storage", "folder", "location"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    val downloadedFiles = LibraryState.downloadedFiles
                                    val totalSizeBytes =
                                        downloadedFiles.sumOf { f ->
                                            val a = File(f.audioFilePath).length()
                                            val t = f.thumbnailFilePath?.let { File(it).length() } ?: 0L
                                            a + t
                                        }
                                    val count = downloadedFiles.size
                                    var currentDir by remember { mutableStateOf(DownloadManager.getDownloadDir().absolutePath) }
                                    val isCustom = Settings.shared.customDownloadPath.isNotBlank()

                                    // Summary Stats Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        androidx.compose.material3.Surface(
                                            modifier = Modifier.weight(1f),
                                            shape =
                                                androidx.compose.foundation.shape
                                                    .RoundedCornerShape(12.dp),
                                            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = "Downloaded Songs",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = "$count tracks",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colorScheme.onSurface,
                                                )
                                            }
                                        }

                                        androidx.compose.material3.Surface(
                                            modifier = Modifier.weight(1f),
                                            shape =
                                                androidx.compose.foundation.shape
                                                    .RoundedCornerShape(12.dp),
                                            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = "Total Storage Used",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = formatBytes(totalSizeBytes),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }

                                    // Download Location Box
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text(
                                                    text = "Download Location",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colorScheme.onSurface,
                                                )
                                                androidx.compose.animation.AnimatedContent(
                                                    targetState = if (isCustom) "Custom directory (Audio only)" else "Default app storage",
                                                    transitionSpec = {
                                                        androidx.compose.animation.fadeIn(
                                                            animationSpec =
                                                                androidx.compose.animation.core
                                                                    .tween(200),
                                                        ) +
                                                            androidx.compose.animation.slideInVertically(
                                                                animationSpec =
                                                                    androidx.compose.animation.core
                                                                        .tween(200),
                                                            ) { height ->
                                                                -height /
                                                                    2
                                                            } togetherWith
                                                            androidx.compose.animation.fadeOut(
                                                                animationSpec =
                                                                    androidx.compose.animation.core
                                                                        .tween(150),
                                                            )
                                                    },
                                                ) { text ->
                                                    Text(
                                                        text = text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(8.dp))

                                        androidx.compose.material3.Surface(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateContentSize(
                                                        animationSpec =
                                                            androidx.compose.animation.core.spring(
                                                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
                                                            ),
                                                    ),
                                            shape =
                                                androidx.compose.foundation.shape
                                                    .RoundedCornerShape(16.dp),
                                            color = colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        ) {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                androidx.compose.animation.AnimatedContent(
                                                    targetState = currentDir,
                                                    transitionSpec = {
                                                        androidx.compose.animation.fadeIn(
                                                            animationSpec =
                                                                androidx.compose.animation.core
                                                                    .tween(220),
                                                        ) togetherWith
                                                            androidx.compose.animation.fadeOut(
                                                                animationSpec =
                                                                    androidx.compose.animation.core
                                                                        .tween(180),
                                                            )
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                ) { path ->
                                                    Text(
                                                        text = path,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = colorScheme.onSurface,
                                                        maxLines = 2,
                                                    )
                                                }

                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(start = 12.dp),
                                                ) {
                                                    val changeInteractionSource =
                                                        remember {
                                                            androidx.compose.foundation.interaction
                                                                .MutableInteractionSource()
                                                        }
                                                    val isChangePressed by changeInteractionSource.collectIsPressedAsState()
                                                    val changeScale by androidx.compose.animation.core.animateFloatAsState(
                                                        targetValue = if (isChangePressed) 0.92f else 1f,
                                                        animationSpec =
                                                            androidx.compose.animation.core.spring(
                                                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                                                            ),
                                                    )

                                                    Button(
                                                        onClick = {
                                                            val chooser =
                                                                javax.swing.JFileChooser().apply {
                                                                    fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
                                                                    dialogTitle = "Select Download Directory"
                                                                    currentDirectory = File(currentDir)
                                                                }
                                                            val result = chooser.showOpenDialog(null)
                                                            if (result == javax.swing.JFileChooser.APPROVE_OPTION) {
                                                                chooser.selectedFile?.let { selected ->
                                                                    Settings.shared.customDownloadPath = selected.absolutePath
                                                                    currentDir = DownloadManager.getDownloadDir().absolutePath
                                                                }
                                                            }
                                                        },
                                                        modifier =
                                                            Modifier.graphicsLayer {
                                                                scaleX = changeScale
                                                                scaleY = changeScale
                                                            },
                                                        interactionSource = changeInteractionSource,
                                                        shape = androidx.compose.foundation.shape.CircleShape,
                                                        contentPadding =
                                                            androidx.compose.foundation.layout.PaddingValues(
                                                                horizontal = 20.dp,
                                                                vertical = 10.dp,
                                                            ),
                                                    ) {
                                                        Text(
                                                            "Change Folder",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }

                                                    androidx.compose.animation.AnimatedVisibility(
                                                        visible = isCustom,
                                                        enter =
                                                            androidx.compose.animation.fadeIn(
                                                                animationSpec =
                                                                    androidx.compose.animation.core
                                                                        .tween(200),
                                                            ) +
                                                                androidx.compose.animation.scaleIn(
                                                                    initialScale = 0.8f,
                                                                    animationSpec =
                                                                        androidx.compose.animation.core.spring(
                                                                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                                        ),
                                                                ),
                                                        exit =
                                                            androidx.compose.animation.fadeOut(
                                                                animationSpec =
                                                                    androidx.compose.animation.core
                                                                        .tween(150),
                                                            ) +
                                                                androidx.compose.animation.scaleOut(targetScale = 0.8f),
                                                    ) {
                                                        val resetInteractionSource =
                                                            remember {
                                                                androidx.compose.foundation.interaction
                                                                    .MutableInteractionSource()
                                                            }
                                                        val isResetPressed by resetInteractionSource.collectIsPressedAsState()
                                                        val resetScale by androidx.compose.animation.core.animateFloatAsState(
                                                            targetValue = if (isResetPressed) 0.92f else 1f,
                                                            animationSpec =
                                                                androidx.compose.animation.core.spring(
                                                                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                                    stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                                                                ),
                                                        )

                                                        androidx.compose.material3.OutlinedButton(
                                                            onClick = {
                                                                Settings.shared.customDownloadPath = ""
                                                                currentDir = DownloadManager.getDownloadDir().absolutePath
                                                            },
                                                            modifier =
                                                                Modifier.graphicsLayer {
                                                                    scaleX = resetScale
                                                                    scaleY = resetScale
                                                                },
                                                            interactionSource = resetInteractionSource,
                                                            shape = androidx.compose.foundation.shape.CircleShape,
                                                            contentPadding =
                                                                androidx.compose.foundation.layout.PaddingValues(
                                                                    horizontal = 18.dp,
                                                                    vertical = 10.dp,
                                                                ),
                                                            border =
                                                                androidx.compose.foundation.BorderStroke(
                                                                    width = 1.dp,
                                                                    color = colorScheme.outline.copy(alpha = 0.6f),
                                                                ),
                                                        ) {
                                                            Text(
                                                                "Reset",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.SemiBold,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Action buttons
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = {
                                            DownloadManager.clearAllDownloads()
                                            LibraryState.downloadedFiles = DownloadManager.getDownloadedFiles()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape =
                                            androidx.compose.foundation.shape
                                                .RoundedCornerShape(10.dp),
                                    ) {
                                        Text("Clear All Downloads", color = colorScheme.error)
                                    }
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Song Cache",
                colorScheme = colorScheme,
                searchKeywords = listOf("song", "cache", "download"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Enable Song Cache") },
                            description = { Text("Automatically cache songs during playback") },
                            enabled = true,
                            checked = Settings.shared.songCacheEnabled,
                            onClick = { Settings.shared.songCacheEnabled = !Settings.shared.songCacheEnabled },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.songCacheEnabled, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = {
                                Column {
                                    val values = remember { listOf(0L, 128L, 256L, 512L, 1024L, 2048L, 4096L, 8192L, -1L) }
                                    var maxCache by remember { mutableStateOf(SongCacheManager.getMaxCacheSizeMB()) }
                                    val selectedIndex = values.indexOf(maxCache).takeIf { it >= 0 } ?: 0

                                    Text(
                                        text = "Max Song Cache Size",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = colorScheme.onSurface,
                                    )

                                    val currentValue = max(0, selectedIndex).toFloat()
                                    Slider(
                                        value = currentValue,
                                        onValueChange = { idx ->
                                            val intIdx = idx.roundToInt()
                                            val next = values.getOrNull(intIdx) ?: values.last()
                                            maxCache = next
                                            SongCacheManager.setMaxCacheSizeMB(next)
                                        },
                                        valueRange = 0f..(values.size - 1).toFloat(),
                                        colors =
                                            SliderDefaults.colors(
                                                thumbColor = colorScheme.primary,
                                                activeTrackColor = colorScheme.primary,
                                                inactiveTrackColor = colorScheme.outlineVariant,
                                            ),
                                    )

                                    val limitLabel = if (maxCache == -1L) "Unlimited" else "$maxCache MB"
                                    Text(
                                        text = "Limit: $limitLabel",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    Text(
                                        text = "Current usage: ${formatBytes(
                                            SongCacheManager.getCacheSizeBytes(),
                                        )} / ${if (maxCache == -1L) "Unlimited" else formatBytes(maxCache * 1024 * 1024)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )

                                    Spacer(Modifier.height(16.dp))

                                    Button(
                                        onClick = { SongCacheManager.clearCache() },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Clear Song Cache")
                                    }
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Image Cache",
                colorScheme = colorScheme,
                searchKeywords = listOf("image", "cache"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column {
                                    val imageCacheDir = remember { File(XdgUtils.getXdgCacheHome(), "metrolist/image_cache") }
                                    val imageFiles = remember { imageCacheDir.listFiles()?.filter { it.isFile } ?: emptyList() }
                                    val totalSize = imageFiles.sumOf { it.length() }
                                    val formatBytesLocal = { bytes: Long ->
                                        val mb = bytes / (1024L * 1024L)
                                        val kb = bytes / 1024L
                                        if (mb > 0) {
                                            "$mb MB"
                                        } else if (kb > 0) {
                                            "$kb KB"
                                        } else {
                                            "$bytes B"
                                        }
                                    }
                                    Text(text = "Cached images: ${imageFiles.size}")
                                    Text(text = "Total size: ${formatBytesLocal(totalSize)}")
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            imageFiles.forEach { it.delete() }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Clear Image Cache")
                                    }
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Music Video Cache",
                colorScheme = colorScheme,
                searchKeywords = listOf("music video", "mv", "video", "cache", "resolver"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column {
                                    val coroutineScope = rememberCoroutineScope()
                                    val musicVideoResolver = remember { GlobalContext.get().get<MusicVideoResolver>() }
                                    var entryCount by remember { mutableStateOf(0) }
                                    LaunchedEffect(Unit) {
                                        entryCount = musicVideoResolver.getCacheEntryCount()
                                    }

                                    Text(
                                        text = "Cached resolutions: $entryCount",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            coroutineScope.launch {
                                                musicVideoResolver.clearCache()
                                                entryCount = musicVideoResolver.getCacheEntryCount()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Clear Music Video Cache")
                                    }
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
        }
    }
}
