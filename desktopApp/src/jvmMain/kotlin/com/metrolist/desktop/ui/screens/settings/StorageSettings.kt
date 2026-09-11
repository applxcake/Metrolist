/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cached_images_count
import com.metrolist.shared.generated.resources.cached_resolutions
import com.metrolist.shared.generated.resources.change_folder
import com.metrolist.shared.generated.resources.clear_all_downloads
import com.metrolist.shared.generated.resources.clear_image_cache
import com.metrolist.shared.generated.resources.clear_music_video_cache
import com.metrolist.shared.generated.resources.clear_song_cache
import com.metrolist.shared.generated.resources.current_usage_with_values
import com.metrolist.shared.generated.resources.custom_directory_audio_only
import com.metrolist.shared.generated.resources.default_app_storage
import com.metrolist.shared.generated.resources.download_location
import com.metrolist.shared.generated.resources.downloaded_songs_title
import com.metrolist.shared.generated.resources.downloads_storage
import com.metrolist.shared.generated.resources.enable_song_cache
import com.metrolist.shared.generated.resources.enable_song_cache_desc
import com.metrolist.shared.generated.resources.image_cache
import com.metrolist.shared.generated.resources.limit_with_value
import com.metrolist.shared.generated.resources.max_song_cache_size
import com.metrolist.shared.generated.resources.music_video_cache
import com.metrolist.shared.generated.resources.reset
import com.metrolist.shared.generated.resources.select_download_directory
import com.metrolist.shared.generated.resources.song_cache
import com.metrolist.shared.generated.resources.statistics_tracks
import com.metrolist.shared.generated.resources.total_size_label
import com.metrolist.shared.generated.resources.total_storage_used
import com.metrolist.shared.generated.resources.unlimited
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import java.io.File
import javax.swing.JFileChooser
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
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            var currentDir by remember { mutableStateOf(DownloadManager.getDownloadDir().absolutePath) }
            val downloadedFiles = LibraryState.downloadedFiles
            val count = downloadedFiles.size
            val totalSizeBytes =
                remember(downloadedFiles) {
                    downloadedFiles.sumOf { file ->
                        val audioSize = File(file.audioFilePath).length()
                        val thumbSize = file.thumbnailFilePath?.let { p -> File(p).length() } ?: 0L
                        audioSize + thumbSize
                    }
                }
            val isCustom = Settings.shared.customDownloadPath.isNotBlank()

            Material3SettingsGroup(
                title = stringResource(Res.string.downloads_storage),
                colorScheme = colorScheme,
                searchKeywords = listOf("download", "storage", "directory", "folder", "path"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    // Summary Stats Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = stringResource(Res.string.downloaded_songs_title),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colorScheme.onSurfaceVariant,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = pluralStringResource(Res.plurals.statistics_tracks, count, count),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colorScheme.onSurface,
                                                )
                                            }
                                        }

                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = stringResource(Res.string.total_storage_used),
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
                                                    text = stringResource(Res.string.download_location),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colorScheme.onSurface,
                                                )
                                                AnimatedContent(
                                                    targetState =
                                                        if (isCustom) {
                                                            stringResource(
                                                                Res.string.custom_directory_audio_only,
                                                            )
                                                        } else {
                                                            stringResource(Res.string.default_app_storage)
                                                        },
                                                    transitionSpec = {
                                                        fadeIn(animationSpec = tween(200)) +
                                                            slideInVertically(
                                                                animationSpec = tween(200),
                                                            ) { height -> -height / 2 } togetherWith
                                                            fadeOut(animationSpec = tween(150))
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

                                        Surface(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateContentSize(
                                                        animationSpec =
                                                            spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessLow,
                                                            ),
                                                    ),
                                            shape = RoundedCornerShape(16.dp),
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
                                                AnimatedContent(
                                                    targetState = currentDir,
                                                    transitionSpec = {
                                                        fadeIn(animationSpec = tween(220)) togetherWith
                                                            fadeOut(animationSpec = tween(180))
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
                                                            MutableInteractionSource()
                                                        }
                                                    val isChangePressed by changeInteractionSource.collectIsPressedAsState()
                                                    val changeScale by animateFloatAsState(
                                                        targetValue = if (isChangePressed) 0.92f else 1f,
                                                        animationSpec =
                                                            spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessMedium,
                                                            ),
                                                    )

                                                    val selectDownloadDirTitle = stringResource(Res.string.select_download_directory)
                                                    Button(
                                                        onClick = {
                                                            val chooser =
                                                                JFileChooser().apply {
                                                                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                                                                    dialogTitle = selectDownloadDirTitle
                                                                    currentDirectory = File(currentDir)
                                                                }
                                                            val result = chooser.showOpenDialog(null)
                                                            if (result == JFileChooser.APPROVE_OPTION) {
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
                                                        shape = CircleShape,
                                                        contentPadding =
                                                            PaddingValues(
                                                                horizontal = 20.dp,
                                                                vertical = 10.dp,
                                                            ),
                                                    ) {
                                                        Text(
                                                            stringResource(Res.string.change_folder),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }

                                                    AnimatedVisibility(
                                                        visible = isCustom,
                                                        enter =
                                                            fadeIn(animationSpec = tween(200)) +
                                                                scaleIn(
                                                                    initialScale = 0.8f,
                                                                    animationSpec =
                                                                        spring(
                                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                        ),
                                                                ),
                                                        exit =
                                                            fadeOut(animationSpec = tween(150)) +
                                                                scaleOut(targetScale = 0.8f),
                                                    ) {
                                                        val resetInteractionSource =
                                                            remember {
                                                                MutableInteractionSource()
                                                            }
                                                        val isResetPressed by resetInteractionSource.collectIsPressedAsState()
                                                        val resetScale by animateFloatAsState(
                                                            targetValue = if (isResetPressed) 0.92f else 1f,
                                                            animationSpec =
                                                                spring(
                                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                    stiffness = Spring.StiffnessMedium,
                                                                ),
                                                        )

                                                        OutlinedButton(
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
                                                            shape = CircleShape,
                                                            contentPadding =
                                                                PaddingValues(
                                                                    horizontal = 18.dp,
                                                                    vertical = 10.dp,
                                                                ),
                                                            border =
                                                                BorderStroke(
                                                                    width = 1.dp,
                                                                    color = colorScheme.outline.copy(alpha = 0.6f),
                                                                ),
                                                        ) {
                                                            Text(
                                                                stringResource(Res.string.reset),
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
                                    OutlinedButton(
                                        onClick = {
                                            DownloadManager.clearAllDownloads()
                                            LibraryState.downloadedFiles = DownloadManager.getDownloadedFiles()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(stringResource(Res.string.clear_all_downloads), color = colorScheme.error)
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
                title = stringResource(Res.string.song_cache),
                colorScheme = colorScheme,
                searchKeywords = listOf("song", "cache", "download"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.enable_song_cache)) },
                            description = { Text(stringResource(Res.string.enable_song_cache_desc)) },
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
                                    var cacheSize by remember { mutableStateOf(SongCacheManager.getCacheSizeBytes()) }
                                    val selectedIndex = values.indexOf(maxCache).takeIf { it >= 0 } ?: 0

                                    Text(
                                        text = stringResource(Res.string.max_song_cache_size),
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

                                    val limitLabel = if (maxCache == -1L) stringResource(Res.string.unlimited) else "$maxCache MB"
                                    Text(
                                        text = stringResource(Res.string.limit_with_value, limitLabel),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    Text(
                                        text =
                                            stringResource(
                                                Res.string.current_usage_with_values,
                                                formatBytes(cacheSize),
                                                if (maxCache ==
                                                    -1L
                                                ) {
                                                    stringResource(Res.string.unlimited)
                                                } else {
                                                    formatBytes(maxCache * 1024 * 1024)
                                                },
                                            ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )

                                    Spacer(Modifier.height(16.dp))

                                    Button(
                                        onClick = {
                                            SongCacheManager.clearCache()
                                            cacheSize = SongCacheManager.getCacheSizeBytes()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(stringResource(Res.string.clear_song_cache))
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
                title = stringResource(Res.string.image_cache),
                colorScheme = colorScheme,
                searchKeywords = listOf("image", "cache"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column {
                                    val imageCacheDir = remember { File(XdgUtils.getXdgCacheHome(), "metrolist/image_cache") }
                                    var imageFiles by remember {
                                        mutableStateOf(imageCacheDir.listFiles()?.filter { it.isFile }.orEmpty())
                                    }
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
                                    Text(text = stringResource(Res.string.cached_images_count, imageFiles.size))
                                    Text(text = stringResource(Res.string.total_size_label, formatBytesLocal(totalSize)))
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            imageFiles.forEach { it.delete() }
                                            imageFiles = imageCacheDir.listFiles()?.filter { it.isFile }.orEmpty()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(stringResource(Res.string.clear_image_cache))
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
                title = stringResource(Res.string.music_video_cache),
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
                                        text = stringResource(Res.string.cached_resolutions, entryCount),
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
                                        Text(stringResource(Res.string.clear_music_video_cache))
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
