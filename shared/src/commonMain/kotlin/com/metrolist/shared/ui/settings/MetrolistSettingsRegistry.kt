/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun rememberMetrolistSettingsRegistry(
    host: SharedSettingsHost,
    @Suppress("UNUSED_PARAMETER") settingsRevision: Int,
): SettingsUiRegistry {
    val builder = SettingsUiRegistryBuilder()
    builder.registerAppearanceSettings(host)
    builder.registerPlaybackSettings(host)
    builder.registerContentSettings(host)
    builder.registerLyricsSettings(host)
    builder.registerPrivacySettings(host)

    fun customPage(
        id: SettingsPageId,
        title: String,
        subtitle: String,
        icon: ImageVector,
        tone: SettingsTone,
    ) {
        if (id in host.availablePages) builder.customPage(id, title, subtitle, icon, tone)
    }

    customPage(
        SettingsPageId.EQUALIZER,
        stringResource(Res.string.metroeq),
        stringResource(Res.string.adjust_audio_equalizer),
        MetrolistIcons.Outlined.BarChart,
        SettingsTone.PURPLE,
    )
    customPage(
        SettingsPageId.ANDROID_AUTO,
        stringResource(Res.string.android_auto_title),
        stringResource(Res.string.settings_android_auto_description),
        MetrolistIcons.Outlined.Settings,
        SettingsTone.ORANGE,
    )
    customPage(
        SettingsPageId.STORAGE,
        stringResource(Res.string.storage),
        host.storageSummary ?: stringResource(Res.string.settings_storage_description),
        MetrolistIcons.Outlined.Storage,
        SettingsTone.GOLD,
    )
    customPage(
        SettingsPageId.BACKUP_RESTORE,
        stringResource(Res.string.backup_restore_title),
        stringResource(Res.string.settings_backup_restore_description),
        MetrolistIcons.Outlined.SettingsBackupRestore,
        SettingsTone.GOLD,
    )
    customPage(
        SettingsPageId.UPDATES,
        stringResource(Res.string.settings_updates_title),
        host.updateSummary ?: stringResource(Res.string.updates_no_updates),
        MetrolistIcons.Outlined.Update,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.DEVTOOLS,
        stringResource(Res.string.devtools_title),
        stringResource(Res.string.devtools_description),
        MetrolistIcons.Outlined.Settings,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.ABOUT,
        stringResource(Res.string.settings_about_title),
        stringResource(Res.string.about),
        MetrolistIcons.Outlined.Info,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.SUPPORTED_LINKS,
        stringResource(Res.string.settings_open_supported_links_title),
        stringResource(Res.string.settings_open_supported_links_description),
        MetrolistIcons.Outlined.AddLink,
        SettingsTone.BLUE,
    )

    builder.rootGroup(
        stringResource(Res.string.settings_playback),
        SettingsPageId.PLAYER,
        SettingsPageId.EQUALIZER,
        SettingsPageId.LYRICS,
    )
    builder.rootGroup(
        stringResource(Res.string.settings_interface),
        SettingsPageId.APPEARANCE,
        SettingsPageId.CONTENT,
    )
    builder.rootGroup(stringResource(Res.string.settings_privacy_security), SettingsPageId.PRIVACY)
    builder.rootGroup(
        stringResource(Res.string.settings_storage_data),
        *listOf(SettingsPageId.STORAGE, SettingsPageId.BACKUP_RESTORE)
            .filter {
                it in host.availablePages
            }.toTypedArray(),
    )
    builder.rootGroup(
        stringResource(Res.string.settings_application_about),
        *listOf(
            SettingsPageId.UPDATES,
            SettingsPageId.ANDROID_AUTO,
            SettingsPageId.SUPPORTED_LINKS,
            SettingsPageId.ABOUT,
            SettingsPageId.DEVTOOLS,
        ).filter { it in host.availablePages }
            .toTypedArray(),
    )
    return builder.build()
}
