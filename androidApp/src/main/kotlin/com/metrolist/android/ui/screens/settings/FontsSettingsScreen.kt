package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.android.utils.AppFontManager
import com.metrolist.android.utils.QuickFontManager
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FontsSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val customFontFile = Settings.shared.androidCustomFontFile
    val hasCustomFont = AppFontManager.hasImportedFont(context, customFontFile)
    var downloadingFontId by remember { mutableStateOf<String?>(null) }
    var installedFontIds by remember { mutableStateOf<Set<String>?>(null) }
    val importCustom = stringResource(R.string.app_font_import_custom)
    LaunchedEffect(downloadingFontId) {
        installedFontIds = QuickFontManager.downloadedFontIds(context)
    }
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
                        Settings.shared.androidActiveFontId = QuickFontManager.CUSTOM_ID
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
        title = stringResource(R.string.fonts),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.fonts),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.app_font_reset),
                        description = stringResource(R.string.app_font_reset_description),
                        onClick = {
                            Settings.shared.appFont = FontOption.SYSTEM
                            Settings.shared.androidActiveFontId = QuickFontManager.SYSTEM_ID
                            Settings.shared.androidCustomFontFile = ""
                            Settings.shared.androidCustomFontName = ""
                            AppFontManager.removeImportedFont(context)
                        },
                    ),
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
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.app_font_downloads),
            items =
                QuickFontManager.fonts.map { font ->
                    val fontName = stringResource(font.labelRes)
                    val isDownloaded = font.id in installedFontIds.orEmpty()
                    val isActive = activeFontId() == font.id && isDownloaded
                    SettingsSubScreenItem(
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
                                Settings.shared.appFont = FontOption.SYSTEM
                                Settings.shared.androidActiveFontId = font.id
                            } else {
                                downloadingFontId = font.id
                                scope.launch {
                                    QuickFontManager
                                        .downloadFonts(context, font.id)
                                        .onSuccess {
                                            Settings.shared.appFont = FontOption.SYSTEM
                                            Settings.shared.androidActiveFontId = font.id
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
                },
        )
    }
}

private fun activeFontId(): String =
    Settings.shared.androidActiveFontId.ifEmpty {
        when {
            Settings.shared.appFont == FontOption.GOOGLE_SANS -> QuickFontManager.GOOGLE_SANS_ID
            Settings.shared.androidCustomFontFile.isNotBlank() -> QuickFontManager.CUSTOM_ID
            else -> QuickFontManager.SYSTEM_ID
        }
    }
