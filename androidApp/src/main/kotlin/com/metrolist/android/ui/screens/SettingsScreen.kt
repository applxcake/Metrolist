package com.metrolist.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Adb
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import coil3.imageLoader
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.utils.formatFileSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
    fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToAndroidAuto: () -> Unit,
    onNavigateToPlayerAudio: () -> Unit,
    onNavigateToContentFilters: () -> Unit,
    onNavigateToLyrics: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToBackupRestore: () -> Unit,
    onNavigateToUpdates: () -> Unit,
    onNavigateToAbout: () -> Unit,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var totalCacheSize by remember { mutableLongStateOf(0L) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1000)
            val exoplayerDir = context.filesDir.resolve("exoplayer")
            val coilDir = context.cacheDir.resolve("coil")
            val imageDiskCache = context.imageLoader.diskCache
            val songCacheSize = exoplayerDir.calculateDirectorySize()
            val imageCacheSize = imageDiskCache?.size ?: coilDir.calculateDirectorySize()
            totalCacheSize = songCacheSize + imageCacheSize
        }
    }

    // Calculate collapsed fraction (0.0 = expanded, 1.0 = collapsed)
    val collapsedFraction = scrollBehavior.state.collapsedFraction

    // Interpolate font size from 32.sp (expanded) to 24.sp (collapsed)
    val titleFontSize = lerp(32.sp, 24.sp, collapsedFraction)

    val palette = MaterialTheme.colorScheme

    val iconTones =
        remember(palette) {
            mapOf(
                "amber" to Pair(Color(0xFF8A4B00), Color(0xFFFFE0B2)),
                "orange" to Pair(Color(0xFF8C3D00), Color(0xFFFFD7BF)),
                "pink" to Pair(Color(0xFF9C1458), Color(0xFFFFD0E6)),
                "rose" to Pair(Color(0xFF8E0D5F), Color(0xFFFFC7E3)),
                "purple" to Pair(Color(0xFF5A3BB2), Color(0xFFE0D4FF)),
                "cyan" to Pair(Color(0xFF005B73), Color(0xFFBEEBFF)),
                "gold" to Pair(Color(0xFF73510B), Color(0xFFFFE9A8)),
                "blue" to Pair(Color(0xFF0057B8), Color(0xFFD6E4FF)),
                "neutral" to Pair(palette.onSurfaceVariant, palette.surfaceContainerHighest),
            )
        }

    fun tone(name: String) = iconTones[name] ?: iconTones.getValue("neutral")

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumTopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontSize = titleFontSize,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 40.sp,
                    )
                },
                navigationIcon = {
                    FilledTonalIconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                        navigationIconContentColor = Color.Unspecified,
                        titleContentColor = Color.Unspecified,
                        actionIconContentColor = Color.Unspecified,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp + miniPlayerInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Material3SettingsGroup(
                    title = "Interface",
                    items =
                        listOf(
                            Material3SettingsItem(
                                Icons.Outlined.Palette,
                                title = { Text("Appearance") },
                                description = { Text("Change the style of Metrolist") },
                                iconContainerColor = tone("orange").second,
                                iconTint = tone("orange").first,
                                onClick = onNavigateToAppearance,
                            ),
                            // TODO: make this only appear if the user has `com.google.android.projection.gearhead` installed
                            Material3SettingsItem(
                                Icons.Outlined.DirectionsCar,
                                title = { Text("Android Auto") },
                                description = { Text("Change the Android Auto interface") },
                                iconContainerColor = tone("orange").second,
                                iconTint = tone("orange").first,
                                onClick = onNavigateToAndroidAuto,
                            ),
                        ),
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Playback",
                    items =
                        listOf(
                        Material3SettingsItem(
                            Icons.Outlined.PlayArrow,
                            title = { Text("Player and audio") },
                            description = { Text("Audio, crossfade, queue") },
                            iconContainerColor = tone("rose").second,
                            iconTint = tone("rose").first,
                            onClick = onNavigateToPlayerAudio,
                        ),
                            Material3SettingsItem(
                                Icons.Outlined.Language,
                                title = { Text("Content") },
                                description = { Text("Language, feed, discovery") },
                                iconContainerColor = tone("rose").second,
                                iconTint = tone("rose").first,
                                onClick = onNavigateToContentFilters,
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.NightsStay,
                                title = { Text("Sleep timer") },
                                description = { Text("Starts sleep timer at a set time") },
                                iconContainerColor = tone("rose").second,
                                iconTint = tone("rose").first,
                                onClick = { showSleepTimerDialog = true },
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.Lyrics,
                                title = { Text("Lyrics") },
                                description = { Text("Lyric fetching and translation") },
                                iconContainerColor = tone("rose").second,
                                iconTint = tone("rose").first,
                                onClick = onNavigateToLyrics,
                            ),
                        ),
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Privacy & Security",
                    items =
                        listOf(
                            Material3SettingsItem(
                                Icons.Outlined.Shield,
                                title = { Text("Privacy") },
                                description = { Text("History, screenshot restrictions") },
                                iconContainerColor = tone("cyan").second,
                                iconTint = tone("cyan").first,
                                onClick = onNavigateToPrivacy,
                            ),
                        ),
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Storage & Data",
                    items =
                        listOf(
                            Material3SettingsItem(
                                Icons.Outlined.Storage,
                                title = { Text("Storage") },
                                description = { Text(formatFileSize(totalCacheSize) + " used") },
                                iconContainerColor = tone("gold").second,
                                iconTint = tone("gold").first,
                                onClick = onNavigateToStorage,
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.SettingsBackupRestore,
                                title = { Text("Backup and restore") },
                                description = { Text("Backup & restore, import playlists") },
                                iconContainerColor = tone("gold").second,
                                iconTint = tone("gold").first,
                                onClick = onNavigateToBackupRestore,
                            ),
                        ),
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Application & About",
                    items =
                        listOf(
                            Material3SettingsItem(
                                Icons.Outlined.AddLink,
                                title = { Text("Open supported links") },
                                description = { Text("Allow the application to open supported links") },
                                iconContainerColor = tone("blue").second,
                                iconTint = tone("blue").first,
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                },
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.Adb,
                                title = { Text("Updates") },
                                description = { Text("Your Metrolist is up to date") },
                                iconContainerColor = tone("neutral").second,
                                iconTint = tone("neutral").first,
                                onClick = onNavigateToUpdates,
                            ),
                            Material3SettingsItem(
                                Icons.Outlined.Info,
                                title = { Text("About Metrolist") },
                                iconContainerColor = tone("neutral").second,
                                iconTint = tone("neutral").first,
                                onClick = onNavigateToAbout,
                            ),
                        ),
                )
            }
        }
    }

    // Sleep timer dialog
    if (showSleepTimerDialog) {
        SleepTimerDialog(
            onDismiss = { showSleepTimerDialog = false },
        )
    }
}

@Composable
private fun SleepTimerDialog(onDismiss: () -> Unit) {
    val timerOptions =
        listOf(
            5 to "5 minutes",
            10 to "10 minutes",
            15 to "15 minutes",
            30 to "30 minutes",
            60 to "1 hour",
        )
    var selectedMinutes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer") },
        text = {
            Column {
                timerOptions.forEach { (minutes, label) ->
                    TextButton(
                        onClick = { selectedMinutes = minutes },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = label,
                            color = if (selectedMinutes == minutes) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selectedMinutes?.let { minutes ->
                        // TODO: implement actual sleep timer logic
                    }
                    onDismiss()
                },
                enabled = selectedMinutes != null,
            ) {
                Text("Start")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
