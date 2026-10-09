/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.annotation.ExperimentalCoilApi
import coil3.imageLoader
import com.metrolist.android.R
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.player.AnimatedCoverCache
import com.metrolist.android.ui.player.CanvasCache
import com.metrolist.android.ui.utils.formatFileSize
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.animated_cover_cache
import com.metrolist.shared.generated.resources.cache_size_warning_message
import com.metrolist.shared.generated.resources.cache_size_warning_title
import com.metrolist.shared.generated.resources.calculating
import com.metrolist.shared.generated.resources.canvas_cache
import com.metrolist.shared.generated.resources.change_folder
import com.metrolist.shared.generated.resources.clear_all_downloads
import com.metrolist.shared.generated.resources.clear_all_downloads_dialog
import com.metrolist.shared.generated.resources.clear_animated_cover_cache
import com.metrolist.shared.generated.resources.clear_animated_cover_cache_dialog
import com.metrolist.shared.generated.resources.clear_canvas_cache
import com.metrolist.shared.generated.resources.clear_canvas_cache_dialog
import com.metrolist.shared.generated.resources.clear_image_cache
import com.metrolist.shared.generated.resources.clear_image_cache_dialog
import com.metrolist.shared.generated.resources.clear_music_video_cache
import com.metrolist.shared.generated.resources.clear_music_video_cache_desc
import com.metrolist.shared.generated.resources.clear_music_video_cache_dialog
import com.metrolist.shared.generated.resources.clear_song_cache
import com.metrolist.shared.generated.resources.clear_song_cache_dialog
import com.metrolist.shared.generated.resources.continue_action
import com.metrolist.shared.generated.resources.disable
import com.metrolist.shared.generated.resources.download_location
import com.metrolist.shared.generated.resources.downloaded_songs
import com.metrolist.shared.generated.resources.downloads
import com.metrolist.shared.generated.resources.image_cache
import com.metrolist.shared.generated.resources.max_animated_cover_cache_size
import com.metrolist.shared.generated.resources.max_canvas_cache_size
import com.metrolist.shared.generated.resources.max_image_cache_size
import com.metrolist.shared.generated.resources.max_song_cache_size
import com.metrolist.shared.generated.resources.music_video_quality
import com.metrolist.shared.generated.resources.music_video_quality_auto
import com.metrolist.shared.generated.resources.music_video_quality_resolution
import com.metrolist.shared.generated.resources.select_download_directory
import com.metrolist.shared.generated.resources.size_used
import com.metrolist.shared.generated.resources.song_cache
import com.metrolist.shared.generated.resources.song_cache_directory
import com.metrolist.shared.generated.resources.song_cache_location
import com.metrolist.shared.generated.resources.song_cache_location_custom
import com.metrolist.shared.generated.resources.song_cache_location_custom_desc
import com.metrolist.shared.generated.resources.song_cache_location_internal
import com.metrolist.shared.generated.resources.song_cache_location_internal_desc
import com.metrolist.shared.generated.resources.song_cache_location_shared_media
import com.metrolist.shared.generated.resources.song_cache_location_shared_media_desc
import com.metrolist.shared.generated.resources.storage
import com.metrolist.shared.generated.resources.storage_in_total
import com.metrolist.shared.generated.resources.unlimited
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import timber.log.Timber
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource as androidStringResource

@OptIn(
    ExperimentalCoilApi::class,
    DelicateCoilApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun StorageSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDownloads: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val audioCacheManager: AudioCacheManager = koinInject()
    val songDownloadManager: SongDownloadManager = koinInject()
    val musicVideoResolver: MusicVideoResolver = koinInject()
    val animatedArtworkService: AnimatedArtworkService = koinInject()

    // Pre-compute strings for use in non-composable callbacks
    val songCacheTypeString = stringResource(Res.string.song_cache).lowercase()
    val imageCacheTypeString = stringResource(Res.string.image_cache).lowercase()
    val canvasCacheTypeString = stringResource(Res.string.canvas_cache).lowercase()
    val animatedCoverCacheTypeString = stringResource(Res.string.animated_cover_cache).lowercase()

    var clearSongCacheDialog by remember { mutableStateOf(false) }
    var clearImageCacheDialog by remember { mutableStateOf(false) }
    var clearDownloadsDialog by remember { mutableStateOf(false) }
    var clearCanvasCacheDialog by remember { mutableStateOf(false) }
    var clearAnimatedCoverCacheDialog by remember { mutableStateOf(false) }
    var clearMusicVideoCacheDialog by remember { mutableStateOf(false) }
    var cacheLocationDialog by remember { mutableStateOf(false) }
    var downloadLocationDialog by remember { mutableStateOf(false) }
    var musicVideoQualityDialog by remember { mutableStateOf(false) }
    var showCacheWarningDialog by remember { mutableStateOf(false) }
    var cacheWarningType by remember { mutableStateOf("") }
    var cacheWarningUsage by remember { mutableLongStateOf(0L) }
    var onCacheWarningConfirm by remember { mutableStateOf({}) }
    var cacheSliderRevision by remember { mutableIntStateOf(0) }

    // Cache directories - legacy compatible paths
    val exoplayerDir = remember { context.filesDir.resolve("exoplayer") }
    val coilDir = remember { context.cacheDir.resolve("coil") }
    val animatedCoverDir = remember { context.filesDir.resolve("animated_cover_video_cache") }
    val imageDiskCache = context.imageLoader.diskCache
    var audioCacheLocation by remember { mutableStateOf(Settings.shared.audioCacheLocation) }
    var downloadLocation by remember { mutableStateOf(Settings.shared.downloadLocation) }
    var musicVideoQuality by remember { mutableStateOf(Settings.shared.musicVideoQuality) }

    var songCacheSize by remember { mutableLongStateOf(0L) }
    var imageCacheSize by remember { mutableLongStateOf(0L) }
    var isCalculatingSizes by remember { mutableStateOf(true) }
    var downloadSize by remember { mutableLongStateOf(0L) }
    var canvasCacheSize by remember { mutableLongStateOf(0L) }
    var maxCanvasCacheSize by remember { mutableIntStateOf(Settings.shared.canvasCacheSize) }
    var animatedCoverCacheSize by remember { mutableLongStateOf(0L) }
    var musicVideoCacheEntries by remember { mutableIntStateOf(0) }
    var maxSongCacheSize by remember { mutableIntStateOf(Settings.shared.maxSongCacheSize) }
    var maxImageCacheSize by remember { mutableIntStateOf(Settings.shared.maxImageCacheSize) }
    var maxAnimatedCoverCacheSize by remember { mutableIntStateOf(Settings.shared.animatedCoverCacheSize) }
    var cacheLimitRequestId by remember { mutableIntStateOf(0) }

    val selectDownloadLocation: (String) -> Unit = { location ->
        Settings.shared.downloadLocation = location
        downloadLocation = location
        downloadLocationDialog = false
        coroutineScope.launch {
            runCatching { audioCacheManager.migrateDownloadsToConfiguredLocation() }
                .onFailure { Timber.w(it, "Failed to migrate downloads") }
            downloadSize = audioCacheManager.getDownloadSizeBytes()
        }
    }
    val legacyStoragePermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) selectDownloadLocation(AudioCacheManager.LOCATION_SHARED_MEDIA)
        }
    val customFolderPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                try {
                    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    context.contentResolver.takePersistableUriPermission(uri, flags)
                } catch (e: Exception) {
                    Timber.w(e, "Failed to take persistable URI permission")
                }
                Settings.shared.customDownloadPath = uri.toString()
                selectDownloadLocation(AudioCacheManager.LOCATION_CUSTOM)
            }
        }

    val totalCacheSize = songCacheSize + imageCacheSize + downloadSize + animatedCoverCacheSize + canvasCacheSize
    val totalLimitBytes =
        if (maxSongCacheSize == -1) {
            0L
        } else {
            (
                maxSongCacheSize + maxImageCacheSize +
                    maxAnimatedCoverCacheSize + maxCanvasCacheSize
            ) * 1024 * 1024L
        }
    val totalLimitLabel =
        if (maxSongCacheSize == -1) {
            stringResource(Res.string.unlimited)
        } else {
            formatFileSize(totalLimitBytes)
        }
    val totalSizeText =
        if (isCalculatingSizes) {
            stringResource(Res.string.calculating)
        } else {
            stringResource(Res.string.size_used, formatFileSize(totalCacheSize))
        }
    val songCacheSizeText =
        if (isCalculatingSizes) {
            stringResource(Res.string.calculating)
        } else {
            formatFileSize(songCacheSize)
        }
    val imageCacheSizeText =
        if (isCalculatingSizes) {
            stringResource(Res.string.calculating)
        } else {
            formatFileSize(imageCacheSize)
        }
    val downloadSizeText =
        if (isCalculatingSizes) {
            stringResource(Res.string.calculating)
        } else {
            formatFileSize(downloadSize)
        }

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
            if (maxSongCacheSize > 0 && songCacheSize > 0) {
                (songCacheSize.toFloat() / (maxSongCacheSize * 1024 * 1024L)).coerceIn(0f, 1f)
            } else {
                0f
            },
        label = "songCacheProgress",
    )

    val imageCacheProgress by animateFloatAsState(
        targetValue =
            if (maxImageCacheSize > 0 && imageCacheSize > 0) {
                (imageCacheSize.toFloat() / (maxImageCacheSize * 1024 * 1024L)).coerceIn(0f, 1f)
            } else {
                0f
            },
        label = "imageCacheProgress",
    )

    val canvasCacheSizeText = if (isCalculatingSizes) stringResource(Res.string.calculating) else formatFileSize(canvasCacheSize)
    val canvasCacheProgress =
        if (maxCanvasCacheSize > 0) {
            (canvasCacheSize.toFloat() / (maxCanvasCacheSize * 1024 * 1024L)).coerceIn(0f, 1f)
        } else {
            0f
        }

    val animatedCoverCacheSizeText =
        if (isCalculatingSizes) {
            stringResource(Res.string.calculating)
        } else {
            formatFileSize(animatedCoverCacheSize)
        }

    val animatedCoverProgress by animateFloatAsState(
        targetValue =
            if (maxAnimatedCoverCacheSize > 0 && animatedCoverCacheSize > 0) {
                (animatedCoverCacheSize.toFloat() / (maxAnimatedCoverCacheSize * 1024 * 1024L)).coerceIn(0f, 1f)
            } else {
                0f
            },
        label = "animatedCoverProgress",
    )

    suspend fun readSongCacheSize(): Long =
        withContext(Dispatchers.IO) {
            audioCacheManager.getCacheSizeBytes() + exoplayerDir.calculateDirectorySize()
        }

    suspend fun readImageCacheSize(): Long =
        withContext(Dispatchers.IO) {
            imageDiskCache?.size ?: coilDir.calculateDirectorySize()
        }

    suspend fun readCanvasCacheSize(): Long = withContext(Dispatchers.IO) { CanvasCache.get(context).sizeBytes() }

    suspend fun readAnimatedCoverCacheSize(): Long = withContext(Dispatchers.IO) { animatedCoverDir.calculateDirectorySize() }

    val refreshStorageSizes: suspend () -> Unit = {
        isCalculatingSizes = true
        try {
            songCacheSize = readSongCacheSize()
            downloadSize = withContext(Dispatchers.IO) { audioCacheManager.getDownloadSizeBytes() }
            imageCacheSize = readImageCacheSize()
            animatedCoverCacheSize = readAnimatedCoverCacheSize()
            canvasCacheSize = readCanvasCacheSize()
            musicVideoCacheEntries = withContext(Dispatchers.IO) { musicVideoResolver.getCacheEntryCount() }
        } finally {
            isCalculatingSizes = false
        }
    }

    fun requestCacheLimit(
        newValue: Int,
        cacheType: String,
        readSize: suspend () -> Long,
        updateSize: (Long) -> Unit,
        applyLimit: () -> Unit,
    ) {
        val requestId = ++cacheLimitRequestId
        coroutineScope.launch {
            isCalculatingSizes = true
            try {
                val actualSize = readSize()
                if (requestId != cacheLimitRequestId) return@launch
                updateSize(actualSize)
                val newLimitInBytes =
                    if (newValue == -1) {
                        Long.MAX_VALUE
                    } else {
                        newValue * 1024 * 1024L
                    }
                if (newValue != -1 && newLimitInBytes < actualSize) {
                    cacheWarningUsage = actualSize
                    cacheWarningType = cacheType
                    onCacheWarningConfirm = {
                        if (requestId == cacheLimitRequestId) applyLimit()
                    }
                    cacheSliderRevision++
                    showCacheWarningDialog = true
                } else {
                    applyLimit()
                }
            } finally {
                if (requestId == cacheLimitRequestId) isCalculatingSizes = false
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    maxSongCacheSize = Settings.shared.maxSongCacheSize
                    maxImageCacheSize = Settings.shared.maxImageCacheSize
                    maxAnimatedCoverCacheSize = Settings.shared.animatedCoverCacheSize
                    maxCanvasCacheSize = Settings.shared.canvasCacheSize
                    coroutineScope.launch { refreshStorageSizes() }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Dialogs
    if (clearSongCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearSongCacheDialog = false },
            title = { Text(stringResource(Res.string.clear_song_cache)) },
            text = { Text(stringResource(Res.string.clear_song_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                exoplayerDir.deleteRecursively()
                                exoplayerDir.mkdirs()
                                audioCacheManager.clearCache()
                            }
                            refreshStorageSizes()
                        }
                        clearSongCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(Res.string.clear_song_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearSongCacheDialog = false }) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (clearImageCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearImageCacheDialog = false },
            title = { Text(stringResource(Res.string.clear_image_cache)) },
            text = { Text(stringResource(Res.string.clear_image_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                imageDiskCache?.clear()
                                coilDir.deleteRecursively()
                                coilDir.mkdirs()
                                SingletonImageLoader.reset()
                            }
                            refreshStorageSizes()
                        }
                        clearImageCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(Res.string.clear_image_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearImageCacheDialog = false }) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (clearDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { clearDownloadsDialog = false },
            title = { Text(stringResource(Res.string.clear_all_downloads)) },
            text = { Text(stringResource(Res.string.clear_all_downloads_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                songDownloadManager.cancelAll()
                                audioCacheManager.clearDownloads()
                            }
                            refreshStorageSizes()
                        }
                        clearDownloadsDialog = false
                    },
                ) {
                    Text(
                        stringResource(Res.string.clear_all_downloads),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearDownloadsDialog = false }) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (clearCanvasCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearCanvasCacheDialog = false },
            title = { Text(stringResource(Res.string.clear_canvas_cache)) },
            text = { Text(stringResource(Res.string.clear_canvas_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                CanvasCache.get(context).clear()
                            }
                            refreshStorageSizes()
                        }
                        clearCanvasCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(Res.string.clear_canvas_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearCanvasCacheDialog = false }) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (clearAnimatedCoverCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearAnimatedCoverCacheDialog = false },
            title = { Text(stringResource(Res.string.clear_animated_cover_cache)) },
            text = { Text(stringResource(Res.string.clear_animated_cover_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                AnimatedCoverCache.release()
                                animatedArtworkService.clearCache()
                                animatedCoverDir.deleteRecursively()
                                animatedCoverDir.mkdirs()
                            }
                            refreshStorageSizes()
                        }
                        clearAnimatedCoverCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(Res.string.clear_animated_cover_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearAnimatedCoverCacheDialog = false }) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (clearMusicVideoCacheDialog) {
        AlertDialog(
            onDismissRequest = { clearMusicVideoCacheDialog = false },
            title = { Text(stringResource(Res.string.clear_music_video_cache)) },
            text = { Text(stringResource(Res.string.clear_music_video_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                musicVideoResolver.clearCache()
                            }
                            refreshStorageSizes()
                        }
                        clearMusicVideoCacheDialog = false
                    },
                ) {
                    Text(
                        stringResource(Res.string.clear_music_video_cache),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clearMusicVideoCacheDialog = false }) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (showCacheWarningDialog) {
        AlertDialog(
            onDismissRequest = {
                showCacheWarningDialog = false
                cacheSliderRevision++
            },
            title = { Text(stringResource(Res.string.cache_size_warning_title)) },
            text = {
                Text(
                    stringResource(
                        Res.string.cache_size_warning_message,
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
                        stringResource(Res.string.continue_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCacheWarningDialog = false
                        cacheSliderRevision++
                    },
                ) {
                    Text(androidStringResource(android.R.string.cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (cacheLocationDialog) {
        AlertDialog(
            onDismissRequest = { cacheLocationDialog = false },
            title = { Text(stringResource(Res.string.song_cache_location)) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            Settings.shared.audioCacheLocation = AudioCacheManager.LOCATION_INTERNAL
                            audioCacheLocation = Settings.shared.audioCacheLocation
                            cacheLocationDialog = false
                        },
                    ) {
                        Text(stringResource(Res.string.song_cache_location_internal))
                    }
                    TextButton(
                        onClick = {
                            Settings.shared.audioCacheLocation = AudioCacheManager.LOCATION_SHARED_MEDIA
                            audioCacheLocation = Settings.shared.audioCacheLocation
                            cacheLocationDialog = false
                        },
                    ) {
                        Text(stringResource(Res.string.song_cache_location_shared_media))
                    }
                }
            },
            confirmButton = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (musicVideoQualityDialog) {
        AlertDialog(
            onDismissRequest = { musicVideoQualityDialog = false },
            title = { Text(stringResource(Res.string.music_video_quality)) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                    items(MusicVideoQuality.entries) { option ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        Settings.shared.musicVideoQuality = option
                                        musicVideoQuality = option
                                        musicVideoQualityDialog = false
                                    }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = musicVideoQuality == option, onClick = null)
                            Text(
                                when (option) {
                                    MusicVideoQuality.AUTO -> stringResource(Res.string.music_video_quality_auto)
                                    else -> stringResource(Res.string.music_video_quality_resolution, option.name.drop(1))
                                },
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    if (downloadLocationDialog) {
        AlertDialog(
            onDismissRequest = { downloadLocationDialog = false },
            title = { Text(stringResource(Res.string.download_location)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectDownloadLocation(AudioCacheManager.LOCATION_INTERNAL)
                                }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = downloadLocation == AudioCacheManager.LOCATION_INTERNAL,
                            onClick = null,
                        )
                        Text(
                            stringResource(Res.string.song_cache_location_internal),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                                        PackageManager.PERMISSION_GRANTED
                                    ) {
                                        selectDownloadLocation(AudioCacheManager.LOCATION_SHARED_MEDIA)
                                    } else {
                                        legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    }
                                }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = downloadLocation == AudioCacheManager.LOCATION_SHARED_MEDIA,
                            onClick = null,
                        )
                        Text(
                            stringResource(Res.string.song_cache_location_shared_media),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    downloadLocationDialog = false
                                    customFolderPickerLauncher.launch(null)
                                }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = downloadLocation == AudioCacheManager.LOCATION_CUSTOM,
                            onClick = null,
                        )
                        Text(
                            stringResource(Res.string.song_cache_location_custom),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }

    SettingsSubScreen(
        title = stringResource(Res.string.storage),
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
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = totalSizeText,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = stringResource(Res.string.storage_in_total, totalLimitLabel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                StorageProgressBar(
                    progress = overallProgress,
                    thickness = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                    icon = MetrolistIcons.Outlined.Download,
                    label = stringResource(Res.string.downloads),
                    sizeText = downloadSizeText,
                    progress = downloadProgress,
                    isFirst = true,
                )
                CacheInfoCard(
                    icon = MetrolistIcons.Outlined.MusicNote,
                    label = stringResource(Res.string.song_cache),
                    sizeText = songCacheSizeText,
                    progress = songCacheProgress,
                )
                CacheInfoCard(
                    icon = MetrolistIcons.Outlined.Image,
                    label = stringResource(Res.string.image_cache),
                    sizeText = imageCacheSizeText,
                    progress = imageCacheProgress,
                )
                CacheInfoCard(
                    icon = MetrolistIcons.Outlined.Equalizer,
                    label = stringResource(Res.string.animated_cover_cache),
                    sizeText = animatedCoverCacheSizeText,
                    progress = animatedCoverProgress,
                )
                CacheInfoCard(
                    icon = MetrolistIcons.Outlined.Equalizer,
                    label = stringResource(Res.string.canvas_cache),
                    sizeText = canvasCacheSizeText,
                    progress = canvasCacheProgress,
                    isLast = true,
                )
            }

            SettingsSubScreenGroup(
                items = listOf(SettingsSubScreenItem(title = stringResource(Res.string.downloads), onClick = onNavigateToDownloads)),
            )

            // ===== DOWNLOADS SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(Res.string.downloads),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.downloaded_songs),
                                description =
                                    audioCacheManager.downloadDirectoryLabel(
                                        stringResource(Res.string.song_cache_location_internal),
                                    ),
                            ),
                        isFirst = true,
                        isLast = false,
                    )
                    val isCustomLocation = downloadLocation == AudioCacheManager.LOCATION_CUSTOM
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.download_location),
                                description =
                                    when (downloadLocation) {
                                        AudioCacheManager.LOCATION_SHARED_MEDIA -> {
                                            audioCacheManager.downloadDirectoryLabel(
                                                stringResource(Res.string.song_cache_location_internal),
                                            )
                                        }

                                        AudioCacheManager.LOCATION_CUSTOM -> {
                                            val customPath = Settings.shared.customDownloadPath
                                            if (customPath.isNotBlank()) {
                                                AudioCacheManager.formatDocumentTreeUriLabel(
                                                    customPath,
                                                    stringResource(Res.string.song_cache_location_internal),
                                                )
                                            } else {
                                                stringResource(Res.string.song_cache_location_custom_desc)
                                            }
                                        }

                                        else -> {
                                            stringResource(Res.string.song_cache_location_internal_desc)
                                        }
                                    },
                                onClick = { downloadLocationDialog = true },
                            ),
                        isFirst = false,
                        isLast = false,
                    )
                    if (isCustomLocation) {
                        SettingsSubScreenItemRow(
                            item =
                                SettingsSubScreenItem(
                                    title = stringResource(Res.string.change_folder),
                                    description = stringResource(Res.string.select_download_directory),
                                    onClick = { customFolderPickerLauncher.launch(null) },
                                ),
                            isFirst = false,
                            isLast = false,
                        )
                    }
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.clear_all_downloads),
                                onClick = { clearDownloadsDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }

            // ===== MUSIC VIDEO SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(Res.string.music_video_quality),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.music_video_quality),
                                description =
                                    when (musicVideoQuality) {
                                        MusicVideoQuality.AUTO -> stringResource(Res.string.music_video_quality_auto)
                                        else -> stringResource(Res.string.music_video_quality_resolution, musicVideoQuality.name.drop(1))
                                    },
                                onClick = { musicVideoQualityDialog = true },
                            ),
                        isFirst = true,
                        isLast = false,
                    )
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.clear_music_video_cache),
                                description = stringResource(Res.string.clear_music_video_cache_desc),
                                onClick = { clearMusicVideoCacheDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }

            // ===== SONG CACHE SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(Res.string.song_cache),
            ) {
                val songCacheValues =
                    remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192, -1) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CacheSliderCard(
                        revision = cacheSliderRevision,
                        title = stringResource(Res.string.max_song_cache_size),
                        subtitle =
                            when (maxSongCacheSize) {
                                0 -> "$songCacheSizeText/${stringResource(Res.string.disable)}"
                                -1 -> "$songCacheSizeText/${stringResource(Res.string.unlimited)}"
                                else -> "$songCacheSizeText/${formatFileSize(maxSongCacheSize * 1024 * 1024L)}"
                            },
                        value =
                            songCacheValues
                                .indexOf(maxSongCacheSize)
                                .toFloat()
                                .coerceIn(0f, (songCacheValues.size - 1).toFloat()),
                        onValueChangeFinished = {
                            val newValue = songCacheValues[it.roundToInt()]
                            requestCacheLimit(
                                newValue = newValue,
                                cacheType = songCacheTypeString,
                                readSize = ::readSongCacheSize,
                                updateSize = { it -> songCacheSize = it },
                                applyLimit = {
                                    Settings.shared.maxSongCacheSize = newValue
                                    maxSongCacheSize = newValue
                                },
                            )
                        },
                        steps = songCacheValues.size - 1,
                        enabled = !isCalculatingSizes,
                        isFirst = true,
                        isLast = false,
                    )

                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.song_cache_location),
                                description =
                                    when (audioCacheLocation) {
                                        AudioCacheManager.LOCATION_SHARED_MEDIA -> {
                                            stringResource(
                                                Res.string.song_cache_location_shared_media_desc,
                                            )
                                        }

                                        else -> {
                                            stringResource(Res.string.song_cache_location_internal_desc)
                                        }
                                    },
                                onClick = { cacheLocationDialog = true },
                            ),
                        isFirst = false,
                        isLast = false,
                    )

                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.song_cache_directory),
                                description = audioCacheManager.cacheDirectoryLabel(),
                            ),
                        isFirst = false,
                        isLast = false,
                    )

                    // Clear button
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.clear_song_cache),
                                onClick = { clearSongCacheDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }

            // ===== IMAGE CACHE SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(Res.string.image_cache),
            ) {
                val imageCacheValues = remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CacheSliderCard(
                        revision = cacheSliderRevision,
                        title = stringResource(Res.string.max_image_cache_size),
                        subtitle =
                            when (maxImageCacheSize) {
                                0 -> "$imageCacheSizeText/${stringResource(Res.string.disable)}"
                                else -> "$imageCacheSizeText/${formatFileSize(maxImageCacheSize * 1024 * 1024L)}"
                            },
                        value =
                            imageCacheValues
                                .indexOf(maxImageCacheSize)
                                .toFloat()
                                .coerceIn(0f, (imageCacheValues.size - 1).toFloat()),
                        onValueChangeFinished = {
                            val newValue = imageCacheValues[it.roundToInt()]
                            requestCacheLimit(
                                newValue = newValue,
                                cacheType = imageCacheTypeString,
                                readSize = ::readImageCacheSize,
                                updateSize = { it -> imageCacheSize = it },
                                applyLimit = {
                                    Settings.shared.maxImageCacheSize = newValue
                                    maxImageCacheSize = newValue
                                },
                            )
                        },
                        steps = imageCacheValues.size - 1,
                        enabled = !isCalculatingSizes,
                        isFirst = true,
                        isLast = false,
                    )

                    // Clear button
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.clear_image_cache),
                                onClick = { clearImageCacheDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }

            // ===== ANIMATED COVER CACHE SECTION =====
            SettingsSubScreenGroup(
                title = stringResource(Res.string.animated_cover_cache),
            ) {
                val animatedCoverCacheValues = remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CacheSliderCard(
                        revision = cacheSliderRevision,
                        title = stringResource(Res.string.max_animated_cover_cache_size),
                        subtitle =
                            when (maxAnimatedCoverCacheSize) {
                                0 -> "$animatedCoverCacheSizeText/${stringResource(Res.string.disable)}"

                                else -> "$animatedCoverCacheSizeText/${formatFileSize(
                                    maxAnimatedCoverCacheSize * 1024 * 1024L,
                                )}"
                            },
                        value =
                            animatedCoverCacheValues
                                .indexOf(maxAnimatedCoverCacheSize)
                                .toFloat()
                                .coerceIn(0f, (animatedCoverCacheValues.size - 1).toFloat()),
                        onValueChangeFinished = {
                            val newValue = animatedCoverCacheValues[it.roundToInt()]
                            requestCacheLimit(
                                newValue = newValue,
                                cacheType = animatedCoverCacheTypeString,
                                readSize = ::readAnimatedCoverCacheSize,
                                updateSize = { it -> animatedCoverCacheSize = it },
                                applyLimit = {
                                    Settings.shared.animatedCoverCacheSize = newValue
                                    maxAnimatedCoverCacheSize = newValue
                                },
                            )
                        },
                        steps = animatedCoverCacheValues.size - 1,
                        enabled = !isCalculatingSizes,
                        isFirst = true,
                        isLast = false,
                    )

                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.clear_animated_cover_cache),
                                onClick = { clearAnimatedCoverCacheDialog = true },
                            ),
                        isFirst = false,
                        isLast = true,
                    )
                }
            }
            SettingsSubScreenGroup(
                title = stringResource(Res.string.canvas_cache),
            ) {
                val canvasCacheValues = remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CacheSliderCard(
                        revision = cacheSliderRevision,
                        title = stringResource(Res.string.max_canvas_cache_size),
                        subtitle =
                            when (maxCanvasCacheSize) {
                                0 -> "$canvasCacheSizeText/${stringResource(Res.string.disable)}"

                                else -> "$canvasCacheSizeText/${formatFileSize(
                                    maxCanvasCacheSize * 1024 * 1024L,
                                )}"
                            },
                        value =
                            canvasCacheValues
                                .indexOf(maxCanvasCacheSize)
                                .toFloat()
                                .coerceIn(0f, (canvasCacheValues.size - 1).toFloat()),
                        onValueChangeFinished = {
                            val newValue = canvasCacheValues[it.roundToInt()]
                            requestCacheLimit(
                                newValue = newValue,
                                cacheType = canvasCacheTypeString,
                                readSize = ::readCanvasCacheSize,
                                updateSize = { it -> canvasCacheSize = it },
                                applyLimit = {
                                    Settings.shared.canvasCacheSize = newValue
                                    maxCanvasCacheSize = newValue
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) { CanvasCache.get(context).setLimit(newValue) }
                                        canvasCacheSize = readCanvasCacheSize()
                                    }
                                },
                            )
                        },
                        steps = canvasCacheValues.size - 1,
                        enabled = !isCalculatingSizes,
                        isFirst = true,
                        isLast = false,
                    )

                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = stringResource(Res.string.clear_canvas_cache),
                                onClick = { clearCanvasCacheDialog = true },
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
    sizeText: String,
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
                    color = MaterialTheme.colorScheme.surfaceContainer,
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
                    text = sizeText,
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

        StorageProgressBar(
            progress = progress,
            thickness = 4.dp,
            modifier =
                Modifier
                    .fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscreteSlider(
    value: Float,
    onValueChangeFinished: (Float) -> Unit,
    steps: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val sliderState =
        rememberSliderState(
            value = value,
            valueRange = 0f..steps.toFloat(),
            steps = steps - 1,
        )
    sliderState.onValueChangeFinished = { onValueChangeFinished(sliderState.value) }
    val interactionSource = remember { MutableInteractionSource() }
    val colors =
        SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.secondaryContainer,
            activeTickColor = MaterialTheme.colorScheme.onPrimary,
            inactiveTickColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f),
        )

    LaunchedEffect(value) {
        if (sliderState.value != value) {
            sliderState.value = value
        }
    }

    Slider(
        state = sliderState,
        modifier = modifier.fillMaxWidth(),
        colors = colors,
        interactionSource = interactionSource,
        enabled = enabled,
        thumb = { SliderDefaults.Thumb(interactionSource = interactionSource, colors = colors) },
        track = {
            SliderDefaults.Track(
                sliderState = sliderState,
                colors = colors,
                trackCornerSize = 16.dp,
                thumbTrackGapSize = 6.dp,
                drawStopIndicator = null,
            )
        },
    )
}

@Composable
private fun CacheSliderCard(
    title: String,
    subtitle: String,
    value: Float,
    onValueChangeFinished: (Float) -> Unit,
    steps: Int,
    revision: Int,
    enabled: Boolean = true,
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
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = shape,
                ).padding(horizontal = 24.dp, vertical = 20.dp),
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
        key(value, revision) {
            DiscreteSlider(
                value = value,
                onValueChangeFinished = onValueChangeFinished,
                steps = steps,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun StorageProgressBar(
    progress: Float,
    thickness: Dp,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)

    LinearProgressIndicator(
        progress = { clamped },
        modifier = modifier.height(thickness),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        strokeCap = StrokeCap.Round,
    )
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
