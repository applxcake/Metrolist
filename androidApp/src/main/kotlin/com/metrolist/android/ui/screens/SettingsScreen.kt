package com.metrolist.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.imageLoader
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.R
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.component.rememberSettingsIconTones
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.formatFileSize
import com.metrolist.android.update.AppUpdateManager
import com.metrolist.android.update.AppUpdateState
import com.metrolist.android.utils.isAndroidAutomotive
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import com.metrolist.shared.settings.Settings as SharedSettings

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
    onNavigateToIntegrations: () -> Unit,
    onNavigateToDiscord: () -> Unit,
    onNavigateToLastFm: () -> Unit,
    onNavigateToListenTogether: () -> Unit,
    onNavigateToFonts: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit,
    onNavigateToPlayerArtwork: () -> Unit,
    onNavigateToMiniPlayerStyle: () -> Unit,
    onNavigateToHiddenPlaylists: () -> Unit,
    onNavigateToBlockedSongs: () -> Unit,
    onNavigateToBlockedArtists: () -> Unit,
    onNavigateToLyricsSource: () -> Unit,
    onNavigateToLyricsAiTranslation: () -> Unit,
    onNavigateToLyricsRomanization: () -> Unit,
    onNavigateToDevtools: () -> Unit,
) {
    val context = LocalContext.current
    val audioCacheManager: AudioCacheManager = koinInject()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val titleFontSize = 32.sp

    var totalCacheSize by remember { mutableLongStateOf(0L) }
    var isCalculatingCacheSize by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        isCalculatingCacheSize = true
        while (isActive) {
            val exoplayerDir = context.filesDir.resolve("exoplayer")
            val coilDir = context.cacheDir.resolve("coil")
            val imageDiskCache = context.imageLoader.diskCache
            val songCacheSize =
                withContext(Dispatchers.IO) {
                    audioCacheManager.getCacheSizeBytes() + exoplayerDir.calculateDirectorySize()
                }
            val downloadSize = withContext(Dispatchers.IO) { audioCacheManager.getDownloadSizeBytes() }
            val imageCacheSize = withContext(Dispatchers.IO) { imageDiskCache?.size ?: coilDir.calculateDirectorySize() }
            totalCacheSize = songCacheSize + imageCacheSize + downloadSize
            isCalculatingCacheSize = false
            delay(1000.milliseconds)
        }
    }

    val palette = MaterialTheme.colorScheme
    val iconTones = rememberSettingsIconTones()
    val appUpdateState by AppUpdateManager.state.collectAsState()

    val hasAndroidAuto = remember(context) { context.isAndroidAutomotive() }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchEntries = rememberSettingsSearchEntries(hasAndroidAuto)
    val searchResults = remember(searchEntries, searchQuery) { searchEntries.searchSettings(searchQuery) }

    fun openSupportedLinks() {
        val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        }
    }

    fun openSearchEntry(entry: SettingsSearchEntry) {
        SettingsSearchHighlightState.highlight(entry)
        when (entry.destination) {
            SettingsSearchDestination.Appearance -> onNavigateToAppearance()
            SettingsSearchDestination.Fonts -> onNavigateToFonts()
            SettingsSearchDestination.PlayerStyle -> onNavigateToPlayerStyle()
            SettingsSearchDestination.PlayerArtwork -> onNavigateToPlayerArtwork()
            SettingsSearchDestination.MiniPlayerStyle -> onNavigateToMiniPlayerStyle()
            SettingsSearchDestination.AndroidAuto -> onNavigateToAndroidAuto()
            SettingsSearchDestination.PlayerAudio -> onNavigateToPlayerAudio()
            SettingsSearchDestination.ContentFilters -> onNavigateToContentFilters()
            SettingsSearchDestination.Lyrics -> onNavigateToLyrics()
            SettingsSearchDestination.LyricsSource -> onNavigateToLyricsSource()
            SettingsSearchDestination.LyricsAiTranslation -> onNavigateToLyricsAiTranslation()
            SettingsSearchDestination.LyricsRomanization -> onNavigateToLyricsRomanization()
            SettingsSearchDestination.Privacy -> onNavigateToPrivacy()
            SettingsSearchDestination.HiddenPlaylists -> onNavigateToHiddenPlaylists()
            SettingsSearchDestination.BlockedSongs -> onNavigateToBlockedSongs()
            SettingsSearchDestination.BlockedArtists -> onNavigateToBlockedArtists()
            SettingsSearchDestination.Storage -> onNavigateToStorage()
            SettingsSearchDestination.BackupRestore -> onNavigateToBackupRestore()
            SettingsSearchDestination.Updates -> onNavigateToUpdates()
            SettingsSearchDestination.About -> onNavigateToAbout()
            SettingsSearchDestination.Integrations -> onNavigateToIntegrations()
            SettingsSearchDestination.Discord -> onNavigateToDiscord()
            SettingsSearchDestination.LastFm -> onNavigateToLastFm()
            SettingsSearchDestination.ListenTogether -> onNavigateToListenTogether()
            SettingsSearchDestination.OpenSupportedLinks -> openSupportedLinks()
        }
    }

    fun tone(name: String) = iconTones[name] ?: iconTones.getValue("neutral")

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp + miniPlayerInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SettingsSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClear = { searchQuery = "" },
                    modifier = Modifier.padding(horizontal = 16.dp).tvFocusHighlight(RoundedCornerShape(12.dp)),
                )
            }

            if (searchQuery.isBlank()) {
                item {
                    Material3SettingsGroup(
                        title = stringResource(R.string.settings_interface),
                        items =
                            buildList {
                                add(
                                    Material3SettingsItem(
                                        MetrolistIcons.Outlined.Palette,
                                        title = { Text(stringResource(R.string.appearance_title)) },
                                        description = { Text(stringResource(R.string.settings_appearance_description)) },
                                        iconContainerColor = tone("orange").second,
                                        iconTint = tone("orange").first,
                                        onClick = onNavigateToAppearance,
                                    ),
                                )
                                if (hasAndroidAuto) {
                                    add(
                                        Material3SettingsItem(
                                            leadingContent = {
                                                val showIconBg = LocalShowIconContainer.current
                                                val indicatorColor = if (showIconBg) tone("orange").second else Color.Transparent
                                                val iconColor =
                                                    if (showIconBg) {
                                                        tone(
                                                            "orange",
                                                        ).first
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .size(32.dp)
                                                            .clip(CircleShape)
                                                            .background(indicatorColor),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_android_auto),
                                                        contentDescription = null,
                                                        tint = iconColor,
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                            },
                                            title = { Text(stringResource(R.string.android_auto_title)) },
                                            description = { Text(stringResource(R.string.settings_android_auto_description)) },
                                            onClick = onNavigateToAndroidAuto,
                                        ),
                                    )
                                }
                            },
                    )
                }

                item {
                    Material3SettingsGroup(
                        title = stringResource(R.string.settings_playback),
                        items =
                            listOf(
                                Material3SettingsItem(
                                    MetrolistIcons.Outlined.PlayArrow,
                                    title = { Text(stringResource(R.string.player_settings_title)) },
                                    description = { Text(stringResource(R.string.settings_player_audio_description)) },
                                    iconContainerColor = tone("rose").second,
                                    iconTint = tone("rose").first,
                                    onClick = onNavigateToPlayerAudio,
                                ),
                                Material3SettingsItem(
                                    MetrolistIcons.Outlined.Language,
                                    title = { Text(stringResource(R.string.settings_content_title)) },
                                    description = { Text(stringResource(R.string.settings_content_description)) },
                                    iconContainerColor = tone("rose").second,
                                    iconTint = tone("rose").first,
                                    onClick = onNavigateToContentFilters,
                                ),
                                Material3SettingsItem(
                                    MetrolistIcons.Outlined.Lyrics,
                                    title = { Text(stringResource(R.string.lyrics_settings_title)) },
                                    description = { Text(stringResource(R.string.settings_lyrics_description)) },
                                    iconContainerColor = tone("rose").second,
                                    iconTint = tone("rose").first,
                                    onClick = onNavigateToLyrics,
                                ),
                            ),
                    )
                }

                item {
                    Material3SettingsGroup(
                        title = stringResource(R.string.settings_privacy_security),
                        items =
                            listOf(
                                Material3SettingsItem(
                                    MetrolistIcons.Outlined.Security,
                                    title = { Text(stringResource(R.string.privacy_settings_title)) },
                                    description = { Text(stringResource(R.string.settings_privacy_description)) },
                                    iconContainerColor = tone("cyan").second,
                                    iconTint = tone("cyan").first,
                                    onClick = onNavigateToPrivacy,
                                ),
                            ),
                    )
                }

                item {
                    Material3SettingsGroup(
                        title = stringResource(R.string.settings_storage_data),
                        items =
                            listOf(
                                Material3SettingsItem(
                                    MetrolistIcons.Outlined.Storage,
                                    title = { Text(stringResource(R.string.settings_storage_title)) },
                                    description = {
                                        Text(
                                            if (isCalculatingCacheSize) {
                                                stringResource(R.string.calculating)
                                            } else {
                                                stringResource(R.string.settings_storage_used, formatFileSize(totalCacheSize))
                                            },
                                        )
                                    },
                                    iconContainerColor = tone("gold").second,
                                    iconTint = tone("gold").first,
                                    onClick = onNavigateToStorage,
                                ),
                                Material3SettingsItem(
                                    MetrolistIcons.Outlined.SettingsBackupRestore,
                                    title = { Text(stringResource(R.string.backup_restore_title)) },
                                    description = { Text(stringResource(R.string.settings_backup_restore_description)) },
                                    iconContainerColor = tone("gold").second,
                                    iconTint = tone("gold").first,
                                    onClick = onNavigateToBackupRestore,
                                ),
                            ),
                    )
                }

                item {
                    Material3SettingsGroup(
                        title = stringResource(R.string.settings_application_about),
                        items =
                            buildList {
                                if (SharedSettings.shared.devtoolsUnlocked) {
                                    add(
                                        Material3SettingsItem(
                                            MetrolistIcons.Outlined.Settings,
                                            title = { Text(stringResource(R.string.devtools_title)) },
                                            description = { Text(stringResource(R.string.devtools_description)) },
                                            iconContainerColor = tone("neutral").second,
                                            iconTint = tone("neutral").first,
                                            onClick = onNavigateToDevtools,
                                        ),
                                    )
                                }
                                add(
                                    Material3SettingsItem(
                                        MetrolistIcons.Outlined.AddLink,
                                        title = { Text(stringResource(R.string.settings_open_supported_links_title)) },
                                        description = { Text(stringResource(R.string.settings_open_supported_links_description)) },
                                        iconContainerColor = tone("blue").second,
                                        iconTint = tone("blue").first,
                                        onClick = ::openSupportedLinks,
                                    ),
                                )
                                add(
                                    Material3SettingsItem(
                                        MetrolistIcons.Outlined.Update,
                                        title = { Text(stringResource(R.string.settings_updates_title)) },
                                        description = {
                                            Text(
                                                if (
                                                    appUpdateState is AppUpdateState.Available ||
                                                    appUpdateState is AppUpdateState.Downloading ||
                                                    appUpdateState is AppUpdateState.Downloaded ||
                                                    (appUpdateState as? AppUpdateState.Error)?.release != null
                                                ) {
                                                    stringResource(R.string.settings_updates_available_description)
                                                } else {
                                                    stringResource(R.string.updates_no_updates)
                                                },
                                            )
                                        },
                                        iconContainerColor = tone("neutral").second,
                                        iconTint = tone("neutral").first,
                                        onClick = onNavigateToUpdates,
                                    ),
                                )
                                add(
                                    Material3SettingsItem(
                                        MetrolistIcons.Outlined.Info,
                                        title = { Text(stringResource(R.string.settings_about_title)) },
                                        iconContainerColor = tone("neutral").second,
                                        iconTint = tone("neutral").first,
                                        onClick = onNavigateToAbout,
                                    ),
                                )
                            },
                    )
                }
            } else {
                item {
                    SettingsSearchResults(
                        query = searchQuery,
                        results = searchResults,
                        onEntryClick = ::openSearchEntry,
                    )
                }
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
