/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.composeApp.state.SettingsState
import com.metrolist.composeApp.utils.DownloadManager
import com.metrolist.composeApp.utils.SongCacheManager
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
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Storage",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        SettingsGroup(
            title = "Downloaded Songs",
            colorScheme = colorScheme,
            searchKeywords = listOf("downloads", "cache", "storage"),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val downloadedFiles = LibraryState.downloadedFiles
                val totalSizeBytes =
                    downloadedFiles.sumOf { f ->
                        val a = File(f.audioFilePath).length()
                        val t = f.thumbnailFilePath?.let { File(it).length() } ?: 0L
                        a + t
                    }
                val count = downloadedFiles.size
                Text(text = "Total downloaded: $count song(s)")
                Text(text = "Total size: ${formatBytes(totalSizeBytes)}")
                Spacer(Modifier.padding(8.dp))
                androidx.compose.material3.TextButton(onClick = {
                    DownloadManager.clearAllDownloads()
                    LibraryState.downloadedFiles = DownloadManager.getDownloadedFiles()
                }) {
                    Text("Clear all downloads")
                }
            }
        }

        SettingsGroup(
            title = "Song Cache",
            colorScheme = colorScheme,
            searchKeywords = listOf("song", "cache", "download"),
        ) {
            SettingsToggle(
                title = "Enable Song Cache",
                subtitle = "Automatically cache songs during playback",
                checked = SettingsState.songCacheEnabled,
                onCheckedChange = { SettingsState.songCacheEnabled = it },
                colorScheme = colorScheme,
            )

            Column(modifier = Modifier.padding(16.dp)) {
                val maxCache = SongCacheManager.getMaxCacheSizeMB()
                val currentSizeMB = SongCacheManager.getCacheSizeMB()
                val values = listOf(0L, 128L, 256L, 512L, 1024L, 2048L, 4096L, 8192L, -1L)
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
        }

        SettingsGroup(
            title = "Image Cache",
            colorScheme = colorScheme,
            searchKeywords = listOf("image", "cache"),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val imageCacheDir = remember { java.io.File(System.getProperty("user.home"), ".metrolist/image_cache") }
                val imageFiles = remember { imageCacheDir.listFiles()?.filter { it.isFile } ?: emptyList() }
                val totalSize = imageFiles.sumOf { it.length() }
                val formatBytes = { bytes: Long ->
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
                Text(text = "Total size: ${formatBytes(totalSize)}")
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
        }
    }
}
