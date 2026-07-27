package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.utils.AppFontManager
import com.metrolist.android.utils.AppIcon
import com.metrolist.android.utils.GoogleSansManager
import com.metrolist.android.utils.IconUtils
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StyleScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val selectedAppIcon = AppIcon.fromPreference(Settings.shared.appIcon)
    val appFont = Settings.shared.appFont
    val customFontFile = Settings.shared.androidCustomFontFile
    val hasCustomFont = AppFontManager.hasImportedFont(context, customFontFile)
    val googleSansDownloaded = GoogleSansManager.isDownloaded(context)
    var isDownloadingGoogleSans by remember { mutableStateOf(false) }

    val systemDesc = stringResource(R.string.app_font_system_desc)
    val googleSansDownloading = stringResource(R.string.app_font_google_sans_downloading)
    val googleSansActive = stringResource(R.string.app_font_google_sans_active)
    val googleSansTap = stringResource(R.string.app_font_google_sans_tap)
    val importCustom = stringResource(R.string.app_font_import_custom)
    val fontPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val result = withContext(Dispatchers.IO) { AppFontManager.importFont(context, uri) }
                result
                    .onSuccess { font ->
                        Settings.shared.appFont = FontOption.SYSTEM
                        Settings.shared.androidCustomFontFile = font.fileName
                        Settings.shared.androidCustomFontName = font.displayName
                        Toast
                            .makeText(
                                context,
                                resources.getString(R.string.app_font_applied, font.displayName),
                                Toast.LENGTH_SHORT,
                            ).show()
                    }.onFailure {
                        Toast.makeText(context, R.string.app_font_invalid, Toast.LENGTH_LONG).show()
                    }
            }
        }
    SettingsSubScreen(
        title = stringResource(R.string.appearance_style),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            items =
                buildList {
                    add(
                        ListChooserSettingsItem(
                            title = stringResource(R.string.theme_mode),
                            options = ThemeMode.entries,
                            selectedOption =
                                if (Settings.shared.pureBlack || Settings.shared.themeMode == ThemeMode.PURE_BLACK) {
                                    ThemeMode.PURE_BLACK
                                } else {
                                    Settings.shared.themeMode
                                },
                            optionToString = { stringResource(it.labelRes()) },
                            onOptionSelected = { mode ->
                                when (mode) {
                                    ThemeMode.PURE_BLACK -> {
                                        Settings.shared.themeMode = ThemeMode.PURE_BLACK
                                        Settings.shared.pureBlack = true
                                    }

                                    ThemeMode.DARK -> {
                                        Settings.shared.themeMode = ThemeMode.DARK
                                        Settings.shared.pureBlack = false
                                    }

                                    else -> {
                                        Settings.shared.themeMode = mode
                                        Settings.shared.pureBlack = false
                                    }
                                }
                            },
                        ),
                    )
                    add(
                        ListChooserSettingsItem(
                            title = stringResource(R.string.appearance_app_icon),
                            description =
                                stringResource(
                                    R.string.appearance_app_icon_description,
                                    stringResource(selectedAppIcon.labelRes),
                                    stringResource(R.string.appearance_app_icon_credit),
                                ),
                            options = AppIcon.entries,
                            selectedOption = selectedAppIcon,
                            optionToString = { stringResource(it.labelRes) },
                            optionIcon = { icon ->
                                Image(
                                    painter = painterResource(icon.previewRes),
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                )
                            },
                            onOptionSelected = { icon ->
                                Settings.shared.appIcon = icon.name
                                IconUtils.setIcon(context, icon)
                            },
                        ),
                    )
                    add(
                        SettingsSubScreenItem(
                            title = stringResource(R.string.app_font_system),
                            description = systemFontDescription(hasCustomFont, systemDesc),
                            onClick = {
                                Settings.shared.appFont = FontOption.SYSTEM
                            },
                        ),
                    )
                    add(
                        SettingsSubScreenItem(
                            title = stringResource(R.string.app_font_google_sans),
                            description = googleSansDescription(
                                isDownloading = isDownloadingGoogleSans,
                                isDownloaded = googleSansDownloaded,
                                downloading = googleSansDownloading,
                                active = googleSansActive,
                                tap = googleSansTap,
                            ),
                            onClick = {
                                if (!isDownloadingGoogleSans) {
                                    if (googleSansDownloaded) {
                                        Settings.shared.appFont = FontOption.GOOGLE_SANS
                                    } else {
                                        isDownloadingGoogleSans = true
                                        scope.launch {
                                            val result = GoogleSansManager.downloadFonts(context)
                                            result
                                                .onSuccess {
                                                    Settings.shared.appFont = FontOption.GOOGLE_SANS
                                                }
                                                .onFailure {
                                                    Toast.makeText(
                                                        context,
                                                        R.string.app_font_google_sans_error,
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                            isDownloadingGoogleSans = false
                                        }
                                    }
                                }
                            },
                        ),
                    )
                    add(
                        SettingsSubScreenItem(
                            title = stringResource(R.string.app_font_choose),
                            description =
                                if (hasCustomFont) {
                                    Settings.shared.androidCustomFontName
                                } else {
                                    importCustom
                                },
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
                    if (hasCustomFont) {
                        add(
                            SettingsSubScreenItem(
                                title = stringResource(R.string.app_font_clear),
                                description = stringResource(R.string.app_font_clear_desc),
                                onClick = {
                                    Settings.shared.androidCustomFontFile = ""
                                    Settings.shared.androidCustomFontName = ""
                                    AppFontManager.removeImportedFont(context)
                                },
                            ),
                        )
                    }
                },
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.app_font_downloads),
            items =
                listOf(
                    R.string.app_font_lato to "https://fonts.google.com/specimen/Lato",
                    R.string.app_font_roboto to "https://fonts.google.com/specimen/Roboto",
                    R.string.app_font_comic_neue to "https://fonts.google.com/specimen/Comic+Neue",
                ).map { (title, url) ->
                    SettingsSubScreenItem(
                        title = stringResource(title),
                        description = stringResource(R.string.app_font_open_google_fonts),
                        onClick = { runCatching { uriHandler.openUri(url) } },
                    )
                },
        )
    }
}

private fun systemFontDescription(
    hasCustomFont: Boolean,
    systemDesc: String,
): String {
    val customFontName = Settings.shared.androidCustomFontName
    if (hasCustomFont && customFontName.isNotBlank()) {
        return customFontName
    }
    return systemDesc
}

private fun googleSansDescription(
    isDownloading: Boolean,
    isDownloaded: Boolean,
    downloading: String,
    active: String,
    tap: String,
): String = when {
    isDownloading -> downloading
    isDownloaded -> active
    else -> tap
}

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.AUTO -> R.string.theme_mode_auto
        ThemeMode.LIGHT -> R.string.theme_mode_light
        ThemeMode.DARK -> R.string.theme_mode_dark
        ThemeMode.PURE_BLACK -> R.string.pure_black
    }
