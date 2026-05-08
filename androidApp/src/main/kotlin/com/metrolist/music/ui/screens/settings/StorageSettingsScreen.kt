/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.imageLoader
import com.metrolist.music.R
import com.metrolist.music.constants.MaxImageCacheSizeKey
import com.metrolist.music.constants.MaxSongCacheSizeKey
import com.metrolist.music.ui.utils.formatFileSize
import com.metrolist.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalCoilApi::class, DelicateCoilApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StorageSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val maxImageCacheSize = rememberPreference(MaxImageCacheSizeKey, 512)
    val maxSongCacheSize = rememberPreference(MaxSongCacheSizeKey, 1024)

    // Pre-compute strings for use in non-composable callbacks
    val songCacheTypeString = stringResource(R.string.song_cache).lowercase()
    val imageCacheTypeString = stringResource(R.string.image_cache).lowercase()

    var clearSongCacheDialog by remember { mutableStateOf(false) }
    var clearImageCacheDialog by remember { mutableStateOf(false) }
    var showCacheWarningDialog by remember { mutableStateOf(false) }
    var cacheWarningType by remember { mutableStateOf("") }
    var cacheWarningUsage by remember { mutableLongStateOf(0L) }
    var onCacheWarningConfirm by remember { mutableStateOf<() -> Unit>({}) }

    // Cache directories - legacy compatible paths
    val exoplayerDir = remember { context.filesDir.resolve("exoplayer") }
    val coilDir = remember { context.cacheDir.resolve("coil") }
    val imageDiskCache = context.imageLoader.diskCache

    var songCacheSize by remember { mutableLongStateOf(0L) }
    var imageCacheSize by remember { mutableLongStateOf(0L) }
    // Fake download size for now (downloads not implemented)
    val downloadSize by remember { mutableLongStateOf(0L) }

    val totalCacheSize = songCacheSize + imageCacheSize + downloadSize
    val totalLimitBytes =
        if (maxSongCacheSize.value == -1) {
            0L
        } else {
            (maxSongCacheSize.value + maxImageCacheSize.value) * 1024 * 1024L
        }
    val totalLimitLabel =
        if (maxSongCacheSize.value == -1) {
            stringResource(R.string.unlimited)
        } else {
            formatFileSize(totalLimitBytes)
        }
    val totalSizeText = formatFileSize(totalCacheSize)
    val totalSizeParts = totalSizeText.split(" ")
    val totalSizeValue = totalSizeParts.firstOrNull() ?: totalSizeText
    val totalSizeUnit = totalSizeParts.getOrNull(1) ?: ""

    val overallProgress by animateFloatAsState(
        targetValue =
            if (totalCacheSize > 0 && totalLimitBytes > 0) {
                (totalCacheSize.toFloat() / totalLimitBytes).coerceIn(0f, 1f)
            } else {
                0f
            },
        label = "overallProgress",
    )

    val downloadProgress =
        if (totalLimitBytes > 0) {
            (downloadSize.toFloat() / totalLimitBytes).coerceIn(0f, 1f)
        } else {
            0f
        }

    val songCacheProgress by animateFloatAsState(
        targetValue =
            if (maxSongCacheSize.value > 0 && songCacheSize > 0) {
                (songCacheSize.toFloat() / (maxSongCacheSize.value * 1024 * 1024L)).coerceIn(0f, 1f)
            } else {
                0f
            },
        label = "songCacheProgress",
    )

    val imageCacheProgress by animateFloatAsState(
        targetValue =
            if (maxImageCacheSize.value > 0 && imageCacheSize > 0) {
                (imageCacheSize.toFloat() / (maxImageCacheSize.value * 1024 * 1024L)).coerceIn(0f, 1f)
            } else {
                0f
            },
        label = "imageCacheProgress",
    )

    // Poll cache sizes every 500ms
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(500)
            songCacheSize = exoplayerDir.calculateDirectorySize()
            imageCacheSize = imageDiskCache?.size ?: coilDir.calculateDirectorySize()
        }
    }

    // Dialogs
    if (clearSongCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearSongCacheDialog = false },
            title = { Text(stringResource(R.string.clear_song_cache)) },
            text = { Text(stringResource(R.string.clear_song_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch(Dispatchers.IO) {
                            exoplayerDir.deleteRecursively()
                            exoplayerDir.mkdirs()
                        }
                        clearSongCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(R.string.clear_song_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearSongCacheDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (clearImageCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearImageCacheDialog = false },
            title = { Text(stringResource(R.string.clear_image_cache)) },
            text = { Text(stringResource(R.string.clear_image_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch(Dispatchers.IO) {
                            imageDiskCache?.clear()
                            coilDir.deleteRecursively()
                            coilDir.mkdirs()
                            SingletonImageLoader.reset()
                        }
                        clearImageCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(R.string.clear_image_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearImageCacheDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (showCacheWarningDialog) {
        AlertDialog(
            onDismissRequest = { showCacheWarningDialog = false },
            title = { Text(stringResource(R.string.cache_size_warning_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.cache_size_warning_message,
                        formatFileSize(cacheWarningUsage),
                        cacheWarningType,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCacheWarningConfirm()
                        showCacheWarningDialog = false
                    },
                ) {
                    Text(
                        stringResource(R.string.cache_size_warning_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCacheWarningDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    SettingsSubScreen(
        title = stringResource(R.string.storage),
        onNavigateBack = onNavigateBack,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = totalSizeValue,
                            style =
                                MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 57.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 64.sp,
                                    letterSpacing = (-0.25).sp,
                                ),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.size_used, totalSizeUnit),
                            style =
                                MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    letterSpacing = 0.25.sp,
                                ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }

                    Text(
                        text = stringResource(R.string.storage_in_total, totalLimitLabel),
                        style =
                            MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                letterSpacing = 0.25.sp,
                            ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(41.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Active part
                    Box(
                        modifier =
                            Modifier
                                .weight(overallProgress.coerceIn(0.01f, 0.99f))
                                .height(41.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(16.dp),
                                ),
                    )
                    // Inactive part
                    Box(
                        modifier =
                            Modifier
                                .weight((1f - overallProgress).coerceIn(0.01f, 0.99f))
                                .height(41.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(16.dp),
                                ),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        // Decorative dot at the end of the inactive track
                        Box(
                            modifier =
                                Modifier
                                    .padding(end = 12.dp)
                                    .size(5.dp)
                                    .clip(RoundedCornerShape(2.5.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                // Align with headers (24dp)
                verticalArrangement = Arrangement.spacedBy(3.dp), // Gap from CSS
            ) {
                CacheInfoCard(
                    icon = Icons.Outlined.Download,
                    label = stringResource(R.string.downloads),
                    size = downloadSize,
                    progress = downloadProgress,
                    isFirst = true,
                )
                CacheInfoCard(
                    icon = Icons.Outlined.MusicNote,
                    label = stringResource(R.string.song_cache),
                    size = songCacheSize,
                    progress = songCacheProgress,
                )
                CacheInfoCard(
                    icon = Icons.Outlined.Image,
                    label = stringResource(R.string.image_cache),
                    size = imageCacheSize,
                    progress = imageCacheProgress,
                    isLast = true,
                )
            }

            // ===== DOWNLOADS SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(R.string.downloads),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(R.string.downloaded_songs),
                                description = "${formatFileSize(downloadSize)}/Unlimited",
                                onClick = { /* Downloads not implemented yet */ },
                            ),
                        isFirst = true,
                        isLast = false,
                    )
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(R.string.clear_all_downloads),
                                onClick = { /* Downloads not implemented yet */ },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }

            // ===== SONG CACHE SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(R.string.song_cache),
            ) {
                val songCacheValues =
                    remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192, -1) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CacheSliderCard(
                        title = stringResource(R.string.max_song_cache_size),
                        subtitle =
                            when (maxSongCacheSize.value) {
                                0 -> "${formatFileSize(songCacheSize)}/${stringResource(R.string.disable)}"
                                -1 -> "${formatFileSize(songCacheSize)}/${stringResource(R.string.unlimited)}"
                                else -> "${formatFileSize(songCacheSize)}/${formatFileSize(maxSongCacheSize.value * 1024 * 1024L)}"
                            },
                        value =
                            songCacheValues
                                .indexOf(maxSongCacheSize.value)
                                .toFloat()
                                .coerceIn(0f, (songCacheValues.size - 1).toFloat()),
                        onValueChange = {
                            val newValue = songCacheValues[it.roundToInt()]
                            val newLimitInBytes =
                                if (newValue == -1) {
                                    Long.MAX_VALUE
                                } else {
                                    newValue * 1024 * 1024L
                                }

                            if (newLimitInBytes < songCacheSize && newValue != -1) {
                                cacheWarningUsage = songCacheSize
                                cacheWarningType = songCacheTypeString
                                onCacheWarningConfirm = { maxSongCacheSize.value = newValue }
                                showCacheWarningDialog = true
                            } else {
                                maxSongCacheSize.value = newValue
                            }
                        },
                        steps = songCacheValues.size - 1,
                        isFirst = true,
                        isLast = false,
                    )

                    // Clear button
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(R.string.clear_song_cache),
                                onClick = { clearSongCacheDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }

            // ===== IMAGE CACHE SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(R.string.image_cache),
            ) {
                val imageCacheValues = remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CacheSliderCard(
                        title = stringResource(R.string.max_image_cache_size),
                        subtitle =
                            when (maxImageCacheSize.value) {
                                0 -> "${formatFileSize(imageCacheSize)}/${stringResource(R.string.disable)}"
                                else -> "${formatFileSize(imageCacheSize)}/${formatFileSize(maxImageCacheSize.value * 1024 * 1024L)}"
                            },
                        value =
                            imageCacheValues
                                .indexOf(maxImageCacheSize.value)
                                .toFloat()
                                .coerceIn(0f, (imageCacheValues.size - 1).toFloat()),
                        onValueChange = {
                            val newValue = imageCacheValues[it.roundToInt()]
                            val newLimitInBytes = newValue * 1024 * 1024L

                            if (newLimitInBytes < imageCacheSize) {
                                cacheWarningUsage = imageCacheSize
                                cacheWarningType = imageCacheTypeString
                                onCacheWarningConfirm = { maxImageCacheSize.value = newValue }
                                showCacheWarningDialog = true
                            } else {
                                maxImageCacheSize.value = newValue
                            }
                        },
                        steps = imageCacheValues.size - 1,
                        isFirst = true,
                        isLast = false,
                    )

                    // Clear button
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(R.string.clear_image_cache),
                                onClick = { clearImageCacheDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun CacheInfoCard(
    icon: ImageVector,
    label: String,
    size: Long,
    progress: Float,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    modifier: Modifier = Modifier,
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

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = shape,
                ).padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.W500,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            letterSpacing = 0.15.sp,
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = formatFileSize(size),
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.W400,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.4.sp,
                        ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(16.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.secondaryContainer,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
        )
    }
}

@Composable
private fun DiscreteSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    steps: Int,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        valueRange = 0f..steps.toFloat(),
        steps = steps - 1,
        thumb = {
            Box(
                modifier =
                    Modifier
                        .width(4.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary),
            )
        },
        track = { sliderState ->
            val fraction = sliderState.coercedValueAsFraction
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Inactive track
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                )
                // Active track
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                            .height(16.dp)
                            .align(Alignment.CenterStart)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primary),
                )

                // Dots
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (i in 0..steps) {
                        val isActive = i.toFloat() / steps <= fraction
                        Box(
                            modifier =
                                Modifier
                                    .size(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (isActive) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
                                        },
                                    ),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun CacheSliderCard(
    title: String,
    subtitle: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    steps: Int,
    isFirst: Boolean = false,
    isLast: Boolean = false,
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

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = shape,
                ).padding(16.dp),
    ) {
        Text(
            text = title,
            style =
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.W500,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    letterSpacing = 0.15.sp,
                ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style =
                MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.W400,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.4.sp,
                ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        DiscreteSlider(
            value = value,
            onValueChange = onValueChange,
            steps = steps,
        )
    }
}

private fun File.calculateDirectorySize(): Long {
    if (!exists()) return 0L
    var size = 0L
    listFiles()?.forEach { file ->
        size +=
            if (file.isDirectory) {
                file.calculateDirectorySize()
            } else {
                file.length()
            }
    }
    return size
}
