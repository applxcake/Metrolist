package com.metrolist.android.ui.screens

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import coil3.imageLoader
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.component.rememberSettingsIconTones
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
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val titleFontSize = 32.sp

    var totalCacheSize by remember { mutableLongStateOf(0L) }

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

    val palette = MaterialTheme.colorScheme
    val iconTones = rememberSettingsIconTones()

    fun tone(name: String) = iconTones[name] ?: iconTones.getValue("neutral")

    Scaffold(
        modifier = Modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                                MetrolistIcons.Outlined.Palette,
                                title = { Text("Appearance") },
                                description = { Text("Change the style of Metrolist") },
                                iconContainerColor = tone("orange").second,
                                iconTint = tone("orange").first,
                                onClick = onNavigateToAppearance,
                            ),
                            // TODO: make this only appear if the user has `com.google.android.projection.gearhead` installed
                            Material3SettingsItem(
                                leadingContent = {
                                    Box(
                                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                                            .background(tone("orange").second),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_android_auto),
                                            contentDescription = null,
                                            tint = tone("orange").first,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                },
                                title = { Text("Android Auto") },
                                description = { Text("Change the Android Auto interface") },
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
                                MetrolistIcons.Outlined.PlayArrow,
                                title = { Text("Player and audio") },
                                description = { Text("Audio, crossfade, queue") },
                                iconContainerColor = tone("rose").second,
                                iconTint = tone("rose").first,
                                onClick = onNavigateToPlayerAudio,
                            ),
                            Material3SettingsItem(
                                MetrolistIcons.Outlined.Language,
                                title = { Text("Content") },
                                description = { Text("Language, feed, discovery") },
                                iconContainerColor = tone("rose").second,
                                iconTint = tone("rose").first,
                                onClick = onNavigateToContentFilters,
                            ),
                            Material3SettingsItem(
                                MetrolistIcons.Outlined.Lyrics,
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
                                MetrolistIcons.Outlined.Shield,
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
                                MetrolistIcons.Outlined.Storage,
                                title = { Text("Storage") },
                                description = { Text(formatFileSize(totalCacheSize) + " used") },
                                iconContainerColor = tone("gold").second,
                                iconTint = tone("gold").first,
                                onClick = onNavigateToStorage,
                            ),
                            Material3SettingsItem(
                                MetrolistIcons.Outlined.SettingsBackupRestore,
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
                                MetrolistIcons.Outlined.AddLink,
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
                                MetrolistIcons.Outlined.Adb,
                                title = { Text("Updates") },
                                description = { Text("Your Metrolist is up to date") },
                                iconContainerColor = tone("neutral").second,
                                iconTint = tone("neutral").first,
                                onClick = onNavigateToUpdates,
                            ),
                            Material3SettingsItem(
                                MetrolistIcons.Outlined.Info,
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
