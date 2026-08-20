/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.utils.AppIcon
import com.metrolist.android.utils.IconUtils
import com.metrolist.android.utils.QuickFontManager
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.settings.normalizeDefaultOpenTab

enum class DefaultOpenTab(
    @StringRes val labelRes: Int,
) {
    HOME(R.string.home),
    SEARCH(R.string.search),
    SONGS(R.string.songs),
    ARTISTS(R.string.artists),
    ALBUMS(R.string.albums),
    PLAYLISTS(R.string.playlists),
    MYSTERIOUS(R.string.mysterious_fourth_tab),
}

@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
    onNavigateToFonts: () -> Unit = {},
    onNavigateToPlayerArtwork: () -> Unit = {},
    onNavigateToMiniPlayerStyle: () -> Unit = {},
) {
    val context = LocalContext.current
    val selectedAppIcon = AppIcon.fromPreference(Settings.shared.appIcon)
    var showHomeTab by remember { mutableStateOf(Settings.shared.showBottomNavHome) }
    var showSearchTab by remember { mutableStateOf(Settings.shared.showBottomNavSearch) }
    var showLibraryTab by remember { mutableStateOf(Settings.shared.showBottomNavLibrary) }

    fun normalizeStartupTab() {
        Settings.shared.defaultOpenTab =
            normalizeDefaultOpenTab(
                current = Settings.shared.defaultOpenTab,
                showHome = showHomeTab,
                showSearch = showSearchTab,
                showLibrary = showLibraryTab,
            )
    }

    SettingsSubScreen(
        title = stringResource(R.string.appearance_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_theme),
            items =
                listOf(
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
                            Settings.shared.themeMode = mode
                            Settings.shared.pureBlack = mode == ThemeMode.PURE_BLACK
                        },
                    ),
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
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        },
                        onOptionSelected = { icon ->
                            Settings.shared.appIcon = icon.name
                            IconUtils.setIcon(context, icon)
                        },
                    ),
                    NavigationSettingsItem(
                        title = stringResource(R.string.fonts),
                        description = currentFontName(),
                        onClick = onNavigateToFonts,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.material_you),
                        description = stringResource(R.string.material_you_description),
                        checked = Settings.shared.materialYouEnabled,
                        onCheckedChange = { Settings.shared.materialYouEnabled = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.song_artwork_colors),
                        description = stringResource(R.string.song_artwork_colors_description),
                        checked = Settings.shared.dynamicTheme,
                        enabled = Settings.shared.materialYouEnabled,
                        onCheckedChange = { Settings.shared.dynamicTheme = it },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.theme_palette_style),
                        description =
                            if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                Settings.shared.materialYouEnabled &&
                                !Settings.shared.dynamicTheme
                            ) {
                                stringResource(R.string.theme_palette_style_system_description)
                            } else {
                                null
                            },
                        options = ThemePaletteStyle.entries,
                        selectedOption = Settings.shared.themePaletteStyle,
                        enabled =
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                                !Settings.shared.materialYouEnabled ||
                                Settings.shared.dynamicTheme,
                        optionToString = { stringResource(it.labelRes()) },
                        onOptionSelected = { Settings.shared.themePaletteStyle = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_navigation_tabs),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_home_tab),
                        checked = showHomeTab,
                        onCheckedChange = {
                            showHomeTab = it
                            Settings.shared.showBottomNavHome = it
                            normalizeStartupTab()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_search_tab),
                        checked = showSearchTab,
                        onCheckedChange = {
                            showSearchTab = it
                            Settings.shared.showBottomNavSearch = it
                            normalizeStartupTab()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_library_tab),
                        checked = showLibraryTab,
                        onCheckedChange = {
                            showLibraryTab = it
                            Settings.shared.showBottomNavLibrary = it
                            normalizeStartupTab()
                        },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_player),
            items =
                listOf(
                    NavigationSettingsItem(
                        title = stringResource(R.string.appearance_player_style),
                        description = stringResource(R.string.appearance_player_style_description),
                        onClick = onNavigateToPlayerStyle,
                    ),
                    NavigationSettingsItem(
                        title = stringResource(R.string.artwork),
                        description = stringResource(R.string.player_artwork_description),
                        onClick = onNavigateToPlayerArtwork,
                    ),
                    NavigationSettingsItem(
                        title = stringResource(R.string.appearance_mini_player),
                        description = stringResource(R.string.miniplayer_style_description),
                        onClick = onNavigateToMiniPlayerStyle,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_swipe_to_change_track),
                        checked = Settings.shared.swipeThumbnail,
                        onCheckedChange = { Settings.shared.swipeThumbnail = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_play_videos_in_mini_player),
                        description = stringResource(R.string.appearance_play_videos_in_mini_player_desc),
                        checked = Settings.shared.playVideosInMiniPlayer,
                        onCheckedChange = { Settings.shared.playVideosInMiniPlayer = it },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.appearance_mini_player_swipe_sensitivity),
                        value = Settings.shared.swipeSensitivity.toInt(),
                        valueRange = 0f..100f,
                        steps = 99,
                        isPercentage = true,
                        onValueChange = { Settings.shared.swipeSensitivity = it.toFloat() },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.navigation),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_default_open_tab),
                        options =
                            DefaultOpenTab.entries.filter { tab ->
                                when (tab) {
                                    DefaultOpenTab.HOME -> showHomeTab

                                    DefaultOpenTab.SEARCH -> showSearchTab

                                    DefaultOpenTab.SONGS,
                                    DefaultOpenTab.ARTISTS,
                                    DefaultOpenTab.ALBUMS,
                                    DefaultOpenTab.PLAYLISTS,
                                    -> showLibraryTab

                                    DefaultOpenTab.MYSTERIOUS -> !showHomeTab && !showSearchTab && !showLibraryTab
                                }
                            },
                        selectedOption =
                            DefaultOpenTab.valueOf(
                                normalizeDefaultOpenTab(
                                    current = Settings.shared.defaultOpenTab,
                                    showHome = showHomeTab,
                                    showSearch = showSearchTab,
                                    showLibrary = showLibraryTab,
                                ),
                            ),
                        optionToString = { stringResource(it.labelRes) },
                        onOptionSelected = { Settings.shared.defaultOpenTab = it.name },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_slim_bottom_nav),
                        description = stringResource(R.string.appearance_slim_bottom_nav_description),
                        checked = Settings.shared.slimNavBar,
                        onCheckedChange = { Settings.shared.slimNavBar = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.voice_search),
                        description = stringResource(R.string.voice_search_setting_desc),
                        checked = Settings.shared.voiceSearchEnabled,
                        onCheckedChange = { Settings.shared.voiceSearchEnabled = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.song_gestures),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_swipe_song_gesture),
                        description = stringResource(R.string.appearance_swipe_song_gesture_description),
                        checked = Settings.shared.swipeToSong,
                        onCheckedChange = { Settings.shared.swipeToSong = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_swipe_song_gesture_playlists),
                        description = stringResource(R.string.appearance_swipe_song_gesture_playlists_description),
                        checked = Settings.shared.swipeToRemoveSong,
                        onCheckedChange = { Settings.shared.swipeToRemoveSong = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_misc),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_haptic_feedback),
                        description = stringResource(R.string.appearance_enable_haptic_feedback_description),
                        checked = Settings.shared.enableHapticFeedback,
                        onCheckedChange = { Settings.shared.enableHapticFeedback = it },
                    ),
                ),
        )
        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_auto_playlists),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_liked_playlist),
                        checked = Settings.shared.showLikedPlaylist,
                        onCheckedChange = { Settings.shared.showLikedPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_downloaded_playlist),
                        checked = Settings.shared.showDownloadedPlaylist,
                        onCheckedChange = { Settings.shared.showDownloadedPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_top_playlist),
                        checked = Settings.shared.showTopPlaylist,
                        onCheckedChange = { Settings.shared.showTopPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_uploaded_playlist),
                        checked = Settings.shared.showUploadedPlaylist,
                        onCheckedChange = { Settings.shared.showUploadedPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_cached_playlist),
                        checked = Settings.shared.showCachedPlaylist,
                        onCheckedChange = { Settings.shared.showCachedPlaylist = it },
                    ),
                ),
        )
    }
}

@Composable
private fun currentFontName(): String {
    val context = LocalContext.current
    val downloadedFontIds by
        produceState(emptySet<String>(), context) {
            value = QuickFontManager.downloadedFontIds(context)
        }
    val activeId = Settings.shared.androidActiveFontId
    return when {
        activeId == QuickFontManager.SYSTEM_ID -> {
            stringResource(R.string.app_font_system)
        }

        activeId == QuickFontManager.CUSTOM_ID -> {
            Settings.shared.androidCustomFontName.ifBlank { stringResource(R.string.app_font_choose) }
        }

        activeId in downloadedFontIds -> {
            quickFontName(activeId)
        }

        Settings.shared.appFont == FontOption.GOOGLE_SANS && QuickFontManager.GOOGLE_SANS_ID in downloadedFontIds -> {
            stringResource(R.string.app_font_google_sans)
        }

        Settings.shared.androidCustomFontName.isNotBlank() -> {
            Settings.shared.androidCustomFontName
        }

        else -> {
            stringResource(R.string.app_font_system)
        }
    }
}

@Composable
private fun quickFontName(id: String): String = stringResource(requireNotNull(QuickFontManager.find(id)).labelRes)

@StringRes
private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.AUTO -> R.string.audio_quality_auto
        ThemeMode.LIGHT -> R.string.theme_mode_light
        ThemeMode.DARK -> R.string.theme_mode_dark
        ThemeMode.PURE_BLACK -> R.string.pure_black
    }

@StringRes
private fun ThemePaletteStyle.labelRes(): Int =
    when (this) {
        ThemePaletteStyle.TONAL_SPOT -> R.string.theme_palette_tonal_spot
        ThemePaletteStyle.VIBRANT -> R.string.theme_palette_vibrant
        ThemePaletteStyle.EXPRESSIVE -> R.string.expressive_style
        ThemePaletteStyle.RAINBOW -> R.string.theme_palette_rainbow
        ThemePaletteStyle.FRUIT_SALAD -> R.string.theme_palette_fruit_salad
        ThemePaletteStyle.MONOCHROME -> R.string.theme_palette_monochrome
        ThemePaletteStyle.NEUTRAL -> R.string.theme_palette_neutral
    }
