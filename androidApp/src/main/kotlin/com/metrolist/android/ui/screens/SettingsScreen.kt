package com.metrolist.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.imageLoader
import com.metrolist.android.BuildConfig
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.R
import com.metrolist.android.extensions.findActivity
import com.metrolist.android.locale.AppLocale
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.spotifyimport.SpotifyLoginScreen
import com.metrolist.android.spotifyimport.androidSpotifyImportManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.utils.formatFileSize
import com.metrolist.android.update.AppUpdateManager
import com.metrolist.android.update.AppUpdateState
import com.metrolist.android.utils.AppFontManager
import com.metrolist.android.utils.AppIcon
import com.metrolist.android.utils.IconUtils
import com.metrolist.android.utils.QuickFontManager
import com.metrolist.android.utils.SentryManager
import com.metrolist.android.utils.isAndroidAutomotive
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.android.viewmodels.SearchViewModel
import com.metrolist.shared.settings.AiSlopBlocklist
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.ui.settings.SettingsChangeEffect
import com.metrolist.shared.ui.settings.SettingsChoice
import com.metrolist.shared.ui.settings.SettingsHostAction
import com.metrolist.shared.ui.settings.SettingsHostChoice
import com.metrolist.shared.ui.settings.SettingsPageId
import com.metrolist.shared.ui.settings.SettingsPlatform
import com.metrolist.shared.ui.settings.SharedSettingsHost
import com.metrolist.shared.ui.settings.SharedSettingsScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import java.util.Locale
import com.metrolist.shared.settings.Settings as SharedPreferences

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAndroidAuto: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToBackupRestore: () -> Unit,
    onNavigateToUpdates: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToDevtools: () -> Unit,
    onNavigateToArtist: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val playerConnection = LocalPlayerConnection.current
    val audioCacheManager: AudioCacheManager = koinInject()
    val homeViewModel: HomeViewModel = koinViewModel()
    val searchViewModel: SearchViewModel = koinViewModel()
    val scope = rememberCoroutineScope()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    var showArtworkLogin by remember { mutableStateOf(false) }
    var artworkLoginBusy by remember { mutableStateOf(false) }
    var artworkLoginError by remember { mutableStateOf<String?>(null) }
    var artworkLoginJob by remember { mutableStateOf<Job?>(null) }
    val artworkLoginFailure = stringResource(R.string.scrobble_login_failed)

    fun closeArtworkLogin() {
        artworkLoginJob?.cancel()
        artworkLoginBusy = false
        artworkLoginError = null
        showArtworkLogin = false
    }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val showIconContainers = LocalShowIconContainer.current
    val appUpdateState by AppUpdateManager.state.collectAsState()
    val spotifyAuthenticationGeneration by androidSpotifyImportManager.authenticationGeneration.collectAsState()
    val isSpotifyArtworkAuthenticated = remember(spotifyAuthenticationGeneration) { androidSpotifyImportManager.isAuthenticated }
    val hasAndroidAuto = remember(context) { context.isAndroidAutomotive() }
    val configuration = LocalConfiguration.current
    val systemLocale = remember(configuration) { AppLocale.systemLocale(context) }
    val systemDefaultLabel = stringResource(R.string.app_language_system)
    val contentLanguageChoices =
        remember(systemLocale, systemDefaultLabel) {
            listOf(SettingsChoice(GlobalYouTube.SYSTEM, systemDefaultLabel)) +
                BuildConfig.BUNDLED_LANGUAGE_TAGS
                    .split(',')
                    .asSequence()
                    .map { tag ->
                        val label = Locale.forLanguageTag(tag).getDisplayName(systemLocale).ifBlank { tag }
                        SettingsChoice(tag, label)
                    }.sortedBy(SettingsChoice::label)
                    .toList()
        }
    val contentCountryChoices =
        remember(systemLocale, systemDefaultLabel) {
            listOf(SettingsChoice(GlobalYouTube.SYSTEM, systemDefaultLabel)) +
                Locale
                    .getAvailableLocales()
                    .asSequence()
                    .map(Locale::getCountry)
                    .filter(String::isNotBlank)
                    .distinct()
                    .map { code ->
                        val label =
                            Locale
                                .Builder()
                                .setRegion(code)
                                .build()
                                .getDisplayCountry(systemLocale)
                                .ifBlank { code }
                        SettingsChoice(code, label)
                    }.sortedBy(SettingsChoice::label)
                    .toList()
        }
    val deviceLanguageLabel = stringResource(R.string.device_language)
    val lyricsTargetLanguageChoices =
        remember(contentLanguageChoices, deviceLanguageLabel) {
            listOf(SettingsChoice("device", deviceLanguageLabel)) + contentLanguageChoices.drop(1)
        }
    val appIconChoices =
        AppIcon.entries.map { icon ->
            SettingsChoice(
                id = icon.name,
                label = stringResource(icon.labelRes),
                preview = {
                    Image(
                        painter = painterResource(icon.previewRes),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                    )
                },
            )
        }
    val customFontFile = SharedPreferences.shared.androidCustomFontFile
    val hasCustomFont = AppFontManager.hasImportedFont(context, customFontFile)
    var downloadingFontId by remember { mutableStateOf<String?>(null) }
    var installedFontIds by remember { mutableStateOf<Set<String>?>(null) }
    val importCustomFontLabel = stringResource(R.string.app_font_import_custom)
    LaunchedEffect(downloadingFontId) {
        installedFontIds = QuickFontManager.downloadedFontIds(context)
    }
    val fontPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                withContext(Dispatchers.IO) { AppFontManager.importFont(context, uri) }
                    .onSuccess { font ->
                        SharedPreferences.shared.appFont = FontOption.SYSTEM
                        SharedPreferences.shared.androidCustomFontFile = font.fileName
                        SharedPreferences.shared.androidCustomFontName = font.displayName
                        SharedPreferences.shared.androidActiveFontId = QuickFontManager.CUSTOM_ID
                        Toast.makeText(context, resources.getString(R.string.app_font_applied, font.displayName), Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        Toast.makeText(context, R.string.app_font_invalid, Toast.LENGTH_LONG).show()
                    }
            }
        }
    val fontPrimaryActions =
        listOf(
            SettingsHostAction(
                id = "resetFont",
                title = stringResource(R.string.app_font_reset),
                description = stringResource(R.string.app_font_reset_description),
                onClick = {
                    SharedPreferences.shared.appFont = FontOption.SYSTEM
                    SharedPreferences.shared.androidActiveFontId = QuickFontManager.SYSTEM_ID
                    SharedPreferences.shared.androidCustomFontFile = ""
                    SharedPreferences.shared.androidCustomFontName = ""
                    AppFontManager.removeImportedFont(context)
                },
            ),
            SettingsHostAction(
                id = "importFont",
                title = stringResource(R.string.app_font_choose),
                description = if (hasCustomFont) SharedPreferences.shared.androidCustomFontName else importCustomFontLabel,
                onClick = {
                    fontPicker.launch(
                        arrayOf(
                            "font/ttf",
                            "font/otf",
                            "application/x-font-ttf",
                            "application/x-font-opentype",
                            "application/octet-stream",
                        ),
                    )
                },
            ),
        )
    val fontDownloadActions =
        QuickFontManager.fonts.map { font ->
            val fontName = stringResource(font.labelRes)
            val isDownloaded = font.id in installedFontIds.orEmpty()
            val isActive = activeFontId() == font.id && isDownloaded
            SettingsHostAction(
                id = "downloadFont:${font.id}",
                title = fontName,
                description =
                    when {
                        downloadingFontId == font.id -> stringResource(R.string.app_font_downloading, fontName)
                        installedFontIds == null -> stringResource(R.string.app_font_checking)
                        isActive -> stringResource(R.string.app_font_active)
                        isDownloaded -> stringResource(R.string.app_font_installed)
                        else -> stringResource(R.string.app_font_download_and_use)
                    },
                enabled = installedFontIds != null && downloadingFontId == null,
                onClick = {
                    if (isDownloaded) {
                        SharedPreferences.shared.appFont = FontOption.SYSTEM
                        SharedPreferences.shared.androidActiveFontId = font.id
                    } else {
                        downloadingFontId = font.id
                        scope.launch {
                            QuickFontManager
                                .downloadFonts(context, font.id)
                                .onSuccess {
                                    SharedPreferences.shared.appFont = FontOption.SYSTEM
                                    SharedPreferences.shared.androidActiveFontId = font.id
                                }.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            resources.getString(R.string.app_font_download_error, fontName),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                }
                            downloadingFontId = null
                        }
                    }
                },
            )
        }
    var totalCacheSize by remember { mutableLongStateOf(0L) }
    var isCalculatingCacheSize by remember { mutableStateOf(true) }

    fun updateStorageStats() {
        scope.launch {
            isCalculatingCacheSize = true
            try {
                val exoplayerDir = context.filesDir.resolve("exoplayer")
                val coilDir = context.cacheDir.resolve("coil")
                val animatedCoverDir = context.filesDir.resolve("animated_cover_video_cache")
                val songCacheSize =
                    withContext(Dispatchers.IO) {
                        audioCacheManager.getCacheSizeBytes() + exoplayerDir.calculateDirectorySize()
                    }
                val downloadSize = withContext(Dispatchers.IO) { audioCacheManager.getDownloadSizeBytes() }
                val imageCacheSize =
                    withContext(Dispatchers.IO) {
                        context.imageLoader.diskCache?.size ?: coilDir.calculateDirectorySize()
                    }
                val animatedCoverCacheSize = withContext(Dispatchers.IO) { animatedCoverDir.calculateDirectorySize() }
                totalCacheSize = songCacheSize + imageCacheSize + downloadSize + animatedCoverCacheSize
            } finally {
                isCalculatingCacheSize = false
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) updateStorageStats()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val availablePages =
        buildSet {
            add(SettingsPageId.FONTS)
            add(SettingsPageId.PLAYER_STYLE)
            add(SettingsPageId.PLAYER_ARTWORK)
            add(SettingsPageId.CANVAS_CONTENT_ORDER)
            add(SettingsPageId.MINI_PLAYER_STYLE)
            add(SettingsPageId.LYRICS_SOURCES)
            add(SettingsPageId.LYRICS_AI_TRANSLATION)
            add(SettingsPageId.LYRICS_ROMANIZATION)
            add(SettingsPageId.HIDDEN_LIBRARY_ITEMS)
            add(SettingsPageId.BLOCKED_SONGS)
            add(SettingsPageId.BLOCKED_ARTISTS)
            add(SettingsPageId.STORAGE)
            add(SettingsPageId.BACKUP_RESTORE)
            add(SettingsPageId.UPDATES)
            add(SettingsPageId.ABOUT)
            add(SettingsPageId.SUPPORTED_LINKS)
            if (SharedPreferences.shared.devtoolsUnlocked) add(SettingsPageId.DEVTOOLS)
            if (hasAndroidAuto) add(SettingsPageId.ANDROID_AUTO)
        }

    fun openSupportedLinks() {
        val intent =
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
    }

    SharedSettingsScreen(
        host =
            SharedSettingsHost(
                platform = SettingsPlatform.ANDROID,
                onClose = onNavigateBack,
                onOpenArtist = onNavigateToArtist,
                bottomContentPadding = miniPlayerInset,
                storageSummary =
                    if (isCalculatingCacheSize) {
                        stringResource(R.string.calculating)
                    } else {
                        stringResource(R.string.size_used, formatFileSize(totalCacheSize))
                    },
                updateSummary =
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
                availablePages = availablePages,
                customPageIcons =
                    mapOf(
                        SettingsPageId.ANDROID_AUTO to { tint ->
                            Icon(
                                painter = painterResource(R.drawable.ic_android_auto),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                    ),
                showIconContainers = showIconContainers,
                paletteStyleEnabled =
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !SharedPreferences.shared.materialYouEnabled ||
                        SharedPreferences.shared.dynamicTheme,
                paletteStyleDescription =
                    stringResource(R.string.theme_palette_style_system_description).takeUnless {
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !SharedPreferences.shared.materialYouEnabled ||
                            SharedPreferences.shared.dynamicTheme
                    },
                artworkLoginAction =
                    if (isSpotifyArtworkAuthenticated) {
                        SettingsHostAction(
                            id = "artworkLogout",
                            title = stringResource(R.string.artwork_sign_out),
                            description = stringResource(R.string.artwork_sign_out_description),
                            valueLabel = stringResource(R.string.logout),
                            confirmationMessage = stringResource(R.string.account_logout_confirm),
                            onClick = androidSpotifyImportManager::logout,
                        )
                    } else {
                        SettingsHostAction(
                            id = "artworkLogin",
                            title = stringResource(R.string.artwork_sign_in),
                            description = stringResource(R.string.artwork_sign_in_description),
                            onClick = { showArtworkLogin = true },
                        )
                    },
                blockAiSlopSourceAction =
                    SettingsHostAction(
                        id = "aiSlopSource",
                        title = stringResource(R.string.open_website),
                        onClick = { runCatching { uriHandler.openUri(AiSlopBlocklist.CONTRIBUTION_URL) } },
                    ),
                hostChoices =
                    mapOf(
                        SettingsHostChoice.CONTENT_LANGUAGE to contentLanguageChoices,
                        SettingsHostChoice.CONTENT_COUNTRY to contentCountryChoices,
                        SettingsHostChoice.APP_LANGUAGE to contentLanguageChoices,
                        SettingsHostChoice.LYRICS_TARGET_LANGUAGE to lyricsTargetLanguageChoices,
                        SettingsHostChoice.APP_ICON to appIconChoices,
                    ),
                onHostChoiceSelected = { choice, selected ->
                    when (choice) {
                        SettingsHostChoice.CONTENT_LANGUAGE -> {
                            SharedPreferences.shared.contentLanguage = selected
                        }

                        SettingsHostChoice.CONTENT_COUNTRY -> {
                            SharedPreferences.shared.contentCountry = selected
                        }

                        SettingsHostChoice.APP_LANGUAGE -> {
                            SharedPreferences.shared.appLanguage = selected
                            AppLocale.applySelection(context, selected)
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                context.findActivity()?.recreate()
                            }
                        }

                        SettingsHostChoice.LYRICS_TARGET_LANGUAGE -> {
                            SharedPreferences.shared.lyricsAiTargetLanguage = selected
                        }

                        SettingsHostChoice.APP_ICON -> {
                            val icon = AppIcon.fromPreference(selected)
                            SharedPreferences.shared.appIcon = icon.name
                            IconUtils.setIcon(context, icon)
                        }

                        SettingsHostChoice.ARTIST_ICON_SOURCE,
                        SettingsHostChoice.ARTIST_BANNER_SOURCE,
                        -> {
                        }
                    }
                    if (choice == SettingsHostChoice.CONTENT_LANGUAGE || choice == SettingsHostChoice.CONTENT_COUNTRY) {
                        GlobalYouTube.applyContentRegion(
                            contentCountry = SharedPreferences.shared.contentCountry,
                            contentLanguage = SharedPreferences.shared.contentLanguage,
                            systemCountry = systemLocale.country,
                            systemLanguage = systemLocale.language,
                        )
                        homeViewModel.refresh {}
                    }
                },
                fontPrimaryActions = fontPrimaryActions,
                fontDownloadActions = fontDownloadActions,
                onClearSearchHistory = searchViewModel::clearSearchHistory,
                onOpenPage = { page ->
                    when (page) {
                        SettingsPageId.ANDROID_AUTO -> {
                            onNavigateToAndroidAuto()
                        }

                        SettingsPageId.STORAGE -> {
                            onNavigateToStorage()
                        }

                        SettingsPageId.BACKUP_RESTORE -> {
                            onNavigateToBackupRestore()
                        }

                        SettingsPageId.UPDATES -> {
                            onNavigateToUpdates()
                        }

                        SettingsPageId.ABOUT -> {
                            onNavigateToAbout()
                        }

                        SettingsPageId.DEVTOOLS -> {
                            onNavigateToDevtools()
                        }

                        SettingsPageId.SUPPORTED_LINKS -> {
                            openSupportedLinks()
                        }

                        SettingsPageId.APPEARANCE,
                        SettingsPageId.PLAYER,
                        SettingsPageId.CONTENT,
                        SettingsPageId.LYRICS,
                        SettingsPageId.PRIVACY,
                        SettingsPageId.FONTS,
                        SettingsPageId.PLAYER_STYLE,
                        SettingsPageId.PLAYER_ARTWORK,
                        SettingsPageId.CANVAS_CONTENT_ORDER,
                        SettingsPageId.MINI_PLAYER_STYLE,
                        SettingsPageId.LYRICS_SOURCES,
                        SettingsPageId.LYRICS_AI_TRANSLATION,
                        SettingsPageId.LYRICS_ROMANIZATION,
                        SettingsPageId.HIDDEN_LIBRARY_ITEMS,
                        SettingsPageId.BLOCKED_SONGS,
                        SettingsPageId.BLOCKED_ARTISTS,
                        SettingsPageId.DISCORD,
                        SettingsPageId.LAST_FM,
                        SettingsPageId.LISTEN_BRAINZ,
                        SettingsPageId.DEVICE_CONNECT,
                        -> {
                        }
                    }
                },
                onSettingChanged = { effect, value ->
                    when (effect) {
                        SettingsChangeEffect.AUDIO -> {
                            playerConnection?.applyAudioPreferences()
                        }

                        SettingsChangeEffect.SENTRY -> {
                            value?.let(SentryManager::setEnabled)
                        }

                        SettingsChangeEffect.AUTO_DOWNLOAD_ON_LIKE -> {
                            if (value == true) {
                                requireDownloadNotifications { SharedPreferences.shared.autoDownloadOnLike = true }
                            } else {
                                SharedPreferences.shared.autoDownloadOnLike = false
                            }
                        }

                        SettingsChangeEffect.CONTENT,
                        SettingsChangeEffect.RESTART,
                        SettingsChangeEffect.PLAYBACK_SPEED,
                        SettingsChangeEffect.LOGGING,
                        SettingsChangeEffect.ARTIST_PHOTO_AUTO_CYCLE,
                        SettingsChangeEffect.ARTIST_PHOTO_CYCLE_INTERVAL,
                        -> {}
                    }
                },
                backHandler = { enabled, onBack -> BackHandler(enabled = enabled, onBack = onBack) },
            ),
        modifier = Modifier.fillMaxSize(),
    )
    if (showArtworkLogin) {
        Dialog(
            onDismissRequest = ::closeArtworkLogin,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            SpotifyLoginScreen(
                isAuthenticating = artworkLoginBusy,
                authenticationError = artworkLoginError,
                onClearAuthenticationError = { artworkLoginError = null },
                onSessionCookie = { cookie ->
                    if (!artworkLoginBusy) {
                        artworkLoginBusy = true
                        artworkLoginError = null
                        artworkLoginJob =
                            scope.launch {
                                try {
                                    androidSpotifyImportManager.authenticate(cookie)
                                    showArtworkLogin = false
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Exception) {
                                    artworkLoginError = artworkLoginFailure
                                } finally {
                                    artworkLoginBusy = false
                                }
                            }
                    }
                },
                onNavigateBack = ::closeArtworkLogin,
            )
        }
    }
}

private fun File.calculateDirectorySize(): Long {
    if (!exists()) return 0L
    return listFiles().orEmpty().sumOf { file ->
        if (file.isDirectory) file.calculateDirectorySize() else file.length()
    }
}

private fun activeFontId(): String =
    SharedPreferences.shared.androidActiveFontId.ifEmpty {
        when {
            SharedPreferences.shared.appFont == FontOption.GOOGLE_SANS -> QuickFontManager.GOOGLE_SANS_ID
            SharedPreferences.shared.androidCustomFontFile.isNotBlank() -> QuickFontManager.CUSTOM_ID
            else -> QuickFontManager.SYSTEM_ID
        }
    }
