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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.AppLayout
import com.metrolist.shared.settings.DensityScale
import com.metrolist.shared.settings.GridItemSize
import com.metrolist.shared.settings.LibraryGridColumnsRange
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.settings.YouTubeCanvasMode
import com.metrolist.shared.settings.desktopDefaultOpenTab
import com.metrolist.shared.settings.desktopDefaultOpenTabs
import com.metrolist.shared.settings.normalizeDefaultOpenTab
import com.metrolist.shared.settings.updateDefaultOpenTab
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerAppearanceSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val themeChoices =
        listOf(
            SettingsChoice(
                ThemeMode.AUTO.name,
                stringResource(Res.string.audio_quality_auto),
                preview = { ThemeModePreview(ThemeMode.AUTO) },
            ),
            SettingsChoice(
                ThemeMode.LIGHT.name,
                stringResource(Res.string.theme_mode_light),
                preview = { ThemeModePreview(ThemeMode.LIGHT) },
            ),
            SettingsChoice(
                ThemeMode.DARK.name,
                stringResource(Res.string.theme_mode_dark),
                preview = { ThemeModePreview(ThemeMode.DARK) },
            ),
            SettingsChoice(
                ThemeMode.PURE_BLACK.name,
                stringResource(Res.string.pure_black),
                preview = { ThemeModePreview(ThemeMode.PURE_BLACK) },
            ),
        )
    val selectedThemeMode = settings.themeMode
    val paletteChoices =
        listOf(
            SettingsChoice(ThemePaletteStyle.TONAL_SPOT.name, stringResource(Res.string.theme_palette_tonal_spot)),
            SettingsChoice(ThemePaletteStyle.VIBRANT.name, stringResource(Res.string.theme_palette_vibrant)),
            SettingsChoice(ThemePaletteStyle.EXPRESSIVE.name, stringResource(Res.string.expressive_style)),
            SettingsChoice(ThemePaletteStyle.RAINBOW.name, stringResource(Res.string.theme_palette_rainbow)),
            SettingsChoice(ThemePaletteStyle.FRUIT_SALAD.name, stringResource(Res.string.theme_palette_fruit_salad)),
            SettingsChoice(ThemePaletteStyle.MONOCHROME.name, stringResource(Res.string.theme_palette_monochrome)),
            SettingsChoice(ThemePaletteStyle.NEUTRAL.name, stringResource(Res.string.theme_palette_neutral)),
        )
    val selectedPalette = paletteChoices.first { it.id == settings.themePaletteStyle.name }.label
    page(
        id = SettingsPageId.APPEARANCE,
        title = stringResource(Res.string.appearance_title),
        subtitle = stringResource(Res.string.settings_appearance_description),
        icon = MetrolistIcons.Outlined.Palette,
        tone = SettingsTone.ORANGE,
    ) {
        // Applies to every grid in the app (home, speed dial, library, browse), so it lives at the top of the page.
        val gridSizeChoices =
            GridItemSize.entries.map { size ->
                SettingsChoice(
                    size.name,
                    stringResource(if (size == GridItemSize.BIG) Res.string.big else Res.string.small),
                )
            }
        group("gridSize", stringResource(Res.string.grid_cell_size)) {
            choice(
                id = "gridItemSize",
                title = stringResource(Res.string.grid_cell_size),
                valueLabel = gridSizeChoices.first { it.id == settings.gridItemSize.name }.label,
                choices = gridSizeChoices,
                selectedChoiceId = settings.gridItemSize.name,
            ) {
                settings.gridItemSize = GridItemSize.valueOf(it)
                // Picking Small/Big resets the library grid to that size after a pinch.
                settings.libraryPinchColumns = 0
            }
        }
        group("theme", stringResource(Res.string.appearance_theme)) {
            choice(
                id = "themeMode",
                title = stringResource(Res.string.theme_mode),
                valueLabel = themeChoices.first { it.id == selectedThemeMode.name }.label,
                choices = themeChoices,
                selectedChoiceId = selectedThemeMode.name,
            ) { id ->
                settings.themeMode = ThemeMode.valueOf(id)
            }
            if (selectedThemeMode == ThemeMode.AUTO) {
                switch(
                    id = "autoPureBlack",
                    title = stringResource(Res.string.pure_black),
                    checked = settings.autoPureBlack,
                ) { settings.autoPureBlack = it }
            }
            val appIconChoices = host.hostChoices[SettingsHostChoice.APP_ICON].orEmpty()
            if (appIconChoices.isNotEmpty()) {
                val selectedIconLabel = appIconChoices.firstOrNull { it.id == settings.appIcon }?.label
                choice(
                    id = "appIcon",
                    title = stringResource(Res.string.appearance_app_icon),
                    description =
                        selectedIconLabel?.let {
                            stringResource(
                                Res.string.appearance_app_icon_description,
                                it,
                                stringResource(Res.string.appearance_app_icon_credit),
                            )
                        },
                    valueLabel = selectedIconLabel,
                    choices = appIconChoices,
                    selectedChoiceId = settings.appIcon,
                ) { host.onHostChoiceSelected(SettingsHostChoice.APP_ICON, it) }
            }
            switch(
                id = "materialYou",
                title = stringResource(Res.string.material_you),
                description = stringResource(Res.string.material_you_description),
                checked = settings.materialYouEnabled,
            ) { settings.materialYouEnabled = it }
            switch(
                id = "uiEnhancements",
                title = stringResource(Res.string.ui_enhancements),
                description = stringResource(Res.string.ui_enhancements_description),
                checked = settings.uiEnhancements,
            ) { settings.uiEnhancements = it }
            switch(
                id = "dynamicTheme",
                title = stringResource(Res.string.song_artwork_colors),
                description = stringResource(Res.string.song_artwork_colors_description),
                checked = settings.dynamicTheme,
                enabled = settings.materialYouEnabled,
            ) { dynamic ->
                settings.dynamicTheme = dynamic
                if (!dynamic && settings.selectedThemeColor == 0L) {
                    host.currentSeedColor?.let { seed ->
                        settings.selectedThemeColor = seed
                        host.onSeedColorSelected(seed)
                    }
                }
            }
            val selectedSeedColor = settings.selectedThemeColor.takeIf { it != 0L } ?: host.currentSeedColor
            if (!settings.dynamicTheme && selectedSeedColor != null) {
                custom(
                    id = "themeColor",
                    title = stringResource(Res.string.settings_theme_color),
                    description = stringResource(Res.string.settings_theme_color_description),
                ) {
                    ThemeSeedColorSetting(
                        title = stringResource(Res.string.settings_theme_color),
                        description = stringResource(Res.string.settings_theme_color_description),
                        selectedValue = selectedSeedColor,
                        onColorSelected = { color ->
                            settings.selectedThemeColor = color
                            host.onSeedColorSelected(color)
                        },
                    )
                }
            }
            choice(
                id = "paletteStyle",
                title = stringResource(Res.string.theme_palette_style),
                valueLabel = selectedPalette,
                choices = paletteChoices,
                selectedChoiceId = settings.themePaletteStyle.name,
            ) { settings.themePaletteStyle = ThemePaletteStyle.valueOf(it) }
            if (SettingsPageId.FONTS in host.availablePages) {
                navigation(
                    id = "fonts",
                    title = stringResource(Res.string.fonts),
                    destination = SettingsPageId.FONTS,
                )
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            group("libraryGrid", stringResource(Res.string.library)) {
                choice(
                    id = "libraryGridColumns",
                    title = stringResource(Res.string.display_density),
                    valueLabel = settings.libraryGridColumns.toString(),
                    choices = LibraryGridColumnsRange.map { SettingsChoice(it.toString(), it.toString()) },
                    selectedChoiceId = settings.libraryGridColumns.toString(),
                ) { settings.libraryGridColumns = it.toInt() }
            }
        }
        if (host.platform == SettingsPlatform.ANDROID) {
            val densityChoices =
                DensityScale.entries.map { scale ->
                    SettingsChoice(
                        scale.name,
                        stringResource(
                            when (scale) {
                                DensityScale.LARGE -> Res.string.density_large
                                DensityScale.SLIGHTLY_LARGE -> Res.string.density_slightly_large
                                DensityScale.NATIVE -> Res.string.density_native
                                DensityScale.SLIGHTLY_COMPACT -> Res.string.density_slightly_compact
                                DensityScale.COMPACT -> Res.string.density_compact
                                DensityScale.VERY_COMPACT -> Res.string.density_very_compact
                                DensityScale.ULTRA_COMPACT -> Res.string.density_ultra_compact
                            },
                        ),
                    )
                }
            val selectedDensity = DensityScale.fromValue(settings.densityScaleFactor)
            group("displayDensity", stringResource(Res.string.display_density)) {
                choice(
                    id = "densityScaleFactor",
                    title = stringResource(Res.string.display_density),
                    valueLabel = densityChoices.first { it.id == selectedDensity.name }.label,
                    choices = densityChoices,
                    selectedChoiceId = selectedDensity.name,
                ) { settings.densityScaleFactor = DensityScale.valueOf(it).value }
                switch(
                    id = "enableLandscapeScaling",
                    title = stringResource(Res.string.enable_landscape_scaling),
                    description = stringResource(Res.string.enable_landscape_scaling_desc),
                    checked = settings.enableLandscapeScaling,
                ) { settings.enableLandscapeScaling = it }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            group("tabs", stringResource(Res.string.appearance_navigation_tabs)) {
                val tabChoices =
                    settings.desktopDefaultOpenTabs().map { tab ->
                        SettingsChoice(
                            tab,
                            stringResource(
                                when (tab) {
                                    "HOME" -> Res.string.home
                                    "SEARCH" -> Res.string.search
                                    "ARTISTS" -> Res.string.artists
                                    "ALBUMS" -> Res.string.albums
                                    "PLAYLISTS" -> Res.string.playlists
                                    else -> Res.string.library
                                },
                            ),
                        )
                    }
                val selectedTab = settings.desktopDefaultOpenTab()
                choice(
                    id = "defaultOpenTab",
                    title = stringResource(Res.string.appearance_default_open_tab),
                    valueLabel = tabChoices.first { it.id == selectedTab }.label,
                    choices = tabChoices,
                    selectedChoiceId = selectedTab,
                ) { settings.updateDefaultOpenTab(it) }

                switch(
                    id = "forceBottomNavBar",
                    title = stringResource(Res.string.force_bottom_navbar),
                    checked = settings.forceBottomNavBar,
                ) { settings.forceBottomNavBar = it }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            val appLayoutChoices =
                listOf(
                    SettingsChoice(AppLayout.EXPRESS.name, stringResource(Res.string.settings_layout_canvas)),
                    SettingsChoice(AppLayout.FOCUSED.name, stringResource(Res.string.settings_layout_stage)),
                )
            val selectedAppLayout =
                when (settings.appLayout) {
                    AppLayout.COMFORTABLE -> AppLayout.EXPRESS
                    AppLayout.DYNAMIC -> AppLayout.FOCUSED
                    else -> settings.appLayout
                }
            group("desktopLayouts", stringResource(Res.string.settings_layouts)) {
                choice(
                    id = "appLayout",
                    title = stringResource(Res.string.settings_app_layout),
                    valueLabel = appLayoutChoices.first { it.id == selectedAppLayout.name }.label,
                    choices = appLayoutChoices,
                    selectedChoiceId = selectedAppLayout.name,
                ) { settings.appLayout = AppLayout.valueOf(it) }
                switch(
                    id = "floatingSearch",
                    title = stringResource(Res.string.settings_floating_search),
                    description = stringResource(Res.string.settings_floating_search_description),
                    checked = settings.floatingSearch,
                ) { settings.floatingSearch = it }
                switch(
                    id = "systemWindowFrame",
                    title = stringResource(Res.string.settings_system_window_frame),
                    description = stringResource(Res.string.settings_system_window_frame_description),
                    checked = settings.enableSystemWindowFrame,
                ) {
                    settings.enableSystemWindowFrame = it
                    host.onSettingChanged(SettingsChangeEffect.RESTART, null)
                }
                switch(
                    id = "disableWaylandScaleFix",
                    title = stringResource(Res.string.settings_disable_wayland_fix),
                    description = stringResource(Res.string.settings_disable_wayland_fix_description),
                    checked = settings.disableWaylandScaleFix,
                ) {
                    settings.disableWaylandScaleFix = it
                    host.onSettingChanged(SettingsChangeEffect.RESTART, null)
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("playerAppearance", stringResource(Res.string.appearance_player)) {
                if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "playerStyle",
                        title = stringResource(Res.string.appearance_player_style),
                        destination = SettingsPageId.PLAYER_STYLE,
                        description = stringResource(Res.string.appearance_player_style_description),
                    )
                }
                if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                    navigation(
                        id = "playerArtwork",
                        title = stringResource(Res.string.artwork),
                        destination = SettingsPageId.PLAYER_ARTWORK,
                        description = stringResource(Res.string.enable_animated_covers_desc),
                    )
                }
                if (SettingsPageId.MINI_PLAYER_STYLE in host.availablePages) {
                    navigation(
                        id = "miniPlayerStyle",
                        title = stringResource(Res.string.appearance_mini_player),
                        destination = SettingsPageId.MINI_PLAYER_STYLE,
                        description = stringResource(Res.string.miniplayer_style_description),
                    )
                }
                switch(
                    id = "swipeThumbnail",
                    title = stringResource(Res.string.appearance_enable_swipe_to_change_track),
                    checked = settings.swipeThumbnail,
                ) { settings.swipeThumbnail = it }
                switch(
                    id = "playVideosInMiniPlayer",
                    title = stringResource(Res.string.appearance_play_videos_in_mini_player),
                    description =
                        stringResource(
                            if (settings.musicVideoPlaybackEnabled) {
                                Res.string.appearance_play_videos_in_mini_player_desc
                            } else {
                                Res.string.mini_player_video_prerequisite
                            },
                        ),
                    enabled = settings.musicVideoPlaybackEnabled,
                    checked = settings.playVideosInMiniPlayer,
                ) { settings.playVideosInMiniPlayer = it }
                slider(
                    id = "swipeSensitivity",
                    title = stringResource(Res.string.appearance_mini_player_swipe_sensitivity),
                    valueLabel = "${settings.swipeSensitivity.roundToInt()}${stringResource(Res.string.percent_symbol)}",
                    value = settings.swipeSensitivity,
                    range = 0f..100f,
                    steps = 99,
                    valueFormatter = { "${it.roundToInt()}${stringResource(Res.string.percent_symbol)}" },
                ) { settings.swipeSensitivity = it }
            }
            group("tabs", stringResource(Res.string.appearance_navigation_tabs)) {
                switch(
                    id = "showHomeTab",
                    title = stringResource(Res.string.appearance_show_home_tab),
                    checked = settings.showBottomNavHome,
                ) {
                    settings.showBottomNavHome = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, it, settings.showBottomNavSearch, settings.showBottomNavLibrary)
                }
                switch(
                    id = "showSearchTab",
                    title = stringResource(Res.string.appearance_show_search_tab),
                    checked = settings.showBottomNavSearch,
                ) {
                    settings.showBottomNavSearch = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, it, settings.showBottomNavLibrary)
                }
                switch(
                    id = "showLibraryTab",
                    title = stringResource(Res.string.appearance_show_library_tab),
                    checked = settings.showBottomNavLibrary,
                ) {
                    settings.showBottomNavLibrary = it
                    settings.defaultOpenTab =
                        normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, settings.showBottomNavSearch, it)
                }
                val tabChoices =
                    buildList {
                        if (settings.showBottomNavHome) add(SettingsChoice("HOME", stringResource(Res.string.home)))
                        if (settings.showBottomNavSearch) add(SettingsChoice("SEARCH", stringResource(Res.string.search)))
                        if (settings.showBottomNavLibrary) {
                            add(SettingsChoice("SONGS", stringResource(Res.string.library)))
                            add(SettingsChoice("ARTISTS", stringResource(Res.string.artists)))
                            add(SettingsChoice("ALBUMS", stringResource(Res.string.albums)))
                            add(SettingsChoice("PLAYLISTS", stringResource(Res.string.playlists)))
                        }
                        if (isEmpty()) add(SettingsChoice("MYSTERIOUS", stringResource(Res.string.mysterious_fourth_tab)))
                    }
                val normalized =
                    normalizeDefaultOpenTab(
                        settings.defaultOpenTab,
                        settings.showBottomNavHome,
                        settings.showBottomNavSearch,
                        settings.showBottomNavLibrary,
                    )
                choice(
                    id = "defaultOpenTab",
                    title = stringResource(Res.string.appearance_default_open_tab),
                    valueLabel = tabChoices.firstOrNull { it.id == normalized }?.label,
                    choices = tabChoices,
                    selectedChoiceId = normalized,
                ) { settings.updateDefaultOpenTab(it) }
                switch(
                    id = "slimNavigation",
                    title = stringResource(Res.string.appearance_slim_bottom_nav),
                    description = stringResource(Res.string.appearance_slim_bottom_nav_description),
                    checked = settings.slimNavBar,
                ) { settings.slimNavBar = it }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "forceBottomNavBar",
                        title = stringResource(Res.string.force_bottom_navbar),
                        checked = settings.forceBottomNavBar,
                    ) { settings.forceBottomNavBar = it }
                    switch(
                        id = "voiceSearch",
                        title = stringResource(Res.string.voice_search),
                        description = stringResource(Res.string.voice_search_setting_desc),
                        checked = settings.voiceSearchEnabled,
                    ) { settings.voiceSearchEnabled = it }
                }
            }
        }
        if (host.platform == SettingsPlatform.DESKTOP) {
            val selectedSliderStyle =
                when (settings.sliderStyle) {
                    SliderStyle.LINEAR -> SliderStyle.SLIM
                    SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
                    else -> settings.sliderStyle
                }
            val sliderChoices = sliderStyleChoices()
            val backgroundChoices =
                listOf(
                    SettingsChoice(PlayerBackgroundStyle.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)),
                    SettingsChoice(PlayerBackgroundStyle.SOLID.name, stringResource(Res.string.settings_solid)),
                    SettingsChoice(PlayerBackgroundStyle.GRADIENT.name, stringResource(Res.string.gradient)),
                    SettingsChoice(PlayerBackgroundStyle.ANIMATED_GRADIENT.name, stringResource(Res.string.animated_gradient)),
                    SettingsChoice(PlayerBackgroundStyle.LIQUID.name, stringResource(Res.string.liquid)),
                )
            val playerTypeChoices =
                listOf(
                    SettingsChoice(PlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                    SettingsChoice(PlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
                )
            group("desktopPlayerAppearance", stringResource(Res.string.appearance_player)) {
                choice(
                    id = "playerType",
                    title = stringResource(Res.string.appearance_player_style),
                    valueLabel =
                        playerTypeChoices.firstOrNull { it.id == settings.playerType.name }?.label ?: playerTypeChoices.first().label,
                    choices = playerTypeChoices,
                    selectedChoiceId = if (settings.playerType == PlayerType.CLASSIC) PlayerType.VINTAGE.name else settings.playerType.name,
                ) { settings.playerType = PlayerType.valueOf(it) }
                switch(
                    id = "roundedPlayButton",
                    title = stringResource(Res.string.use_rounded_rect_play_button),
                    description = stringResource(Res.string.settings_rounded_play_button_description),
                    checked = settings.useRoundedRectPlayButton,
                ) { settings.useRoundedRectPlayButton = it }
                switch(
                    id = "showPlayerCastButton",
                    title = stringResource(Res.string.show_player_cast_button),
                    checked = settings.showPlayerCastButton,
                    enabled = settings.castEnabled,
                ) { settings.showPlayerCastButton = it }
                if (host.platform != SettingsPlatform.IOS) {
                    videoPlaybackSettings(host)
                }
                switch(
                    id = "showPlayerVideoButton",
                    title = stringResource(Res.string.show_player_video_button),
                    checked = settings.showPlayerVideoButton,
                    enabled = settings.musicVideoPlaybackEnabled,
                ) { settings.showPlayerVideoButton = it }

                if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                    navigation(
                        id = "playerArtwork",
                        title = stringResource(Res.string.artwork),
                        destination = SettingsPageId.PLAYER_ARTWORK,
                        description = stringResource(Res.string.enable_animated_covers_desc),
                    )
                }
                switch(
                    id = "cropAlbumArt",
                    title = stringResource(Res.string.settings_crop_album_art),
                    description = stringResource(Res.string.settings_crop_album_art_description),
                    checked = settings.cropAlbumArt,
                ) { settings.cropAlbumArt = it }
                choice(
                    id = "sliderStyle",
                    title = stringResource(Res.string.slider_style),
                    valueLabel = sliderChoices.first { it.id == selectedSliderStyle.name }.label,
                    choices = sliderChoices,
                    selectedChoiceId = selectedSliderStyle.name,
                ) { selected ->
                    val newStyle =
                        when (SliderStyle.valueOf(selected)) {
                            SliderStyle.WAVY -> SliderStyle.LINEAR_WAVY
                            SliderStyle.SLIM -> SliderStyle.LINEAR
                            else -> SliderStyle.valueOf(selected)
                        }
                    settings.sliderStyle = newStyle
                }
                slider(
                    id = "sliderThickness",
                    title = stringResource(Res.string.slider_track_thickness),
                    valueLabel = settings.sliderTrackThicknessDp.roundToInt().toString(),
                    value = settings.sliderTrackThicknessDp.coerceIn(2f, 10f),
                    range = 2f..10f,
                    steps = 7,
                    valueFormatter = { it.roundToInt().toString() },
                    preview = { thickness ->
                        SliderStylePreview(
                            style = selectedSliderStyle,
                            modifier = Modifier.fillMaxWidth(),
                            trackThicknessDp = thickness,
                        )
                    },
                ) { settings.sliderTrackThicknessDp = it }
                choice(
                    id = "playerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = backgroundChoices.first { it.id == settings.playerBackgroundStyle.name }.label,
                    choices = backgroundChoices,
                    selectedChoiceId = settings.playerBackgroundStyle.name,
                ) { settings.playerBackgroundStyle = PlayerBackgroundStyle.valueOf(it) }
                switch(
                    id = "swapPlayerControls",
                    title = stringResource(Res.string.settings_swap_player_controls),
                    description = stringResource(Res.string.settings_swap_player_controls_description),
                    checked = settings.swapPlayerControls,
                ) { settings.swapPlayerControls = it }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("gestures", stringResource(Res.string.song_gestures)) {
                switch(
                    id = "swipeToSong",
                    title = stringResource(Res.string.appearance_swipe_song_gesture),
                    description = stringResource(Res.string.appearance_swipe_song_gesture_description),
                    checked = settings.swipeToSong,
                ) { settings.swipeToSong = it }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "swipeToRemoveSong",
                        title = stringResource(Res.string.appearance_swipe_song_gesture_playlists),
                        description = stringResource(Res.string.appearance_swipe_song_gesture_playlists_description),
                        checked = settings.swipeToRemoveSong,
                    ) { settings.swipeToRemoveSong = it }
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("misc", stringResource(Res.string.appearance_misc)) {
                switch(
                    id = "haptics",
                    title = stringResource(Res.string.appearance_enable_haptic_feedback),
                    description = stringResource(Res.string.appearance_enable_haptic_feedback_description),
                    checked = settings.enableHapticFeedback,
                ) { settings.enableHapticFeedback = it }
            }
        }
    }

    if (SettingsPageId.FONTS in host.availablePages && (host.fontPrimaryActions.isNotEmpty() || host.fontDownloadActions.isNotEmpty())) {
        page(
            id = SettingsPageId.FONTS,
            title = stringResource(Res.string.fonts),
            subtitle = stringResource(Res.string.fonts),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ORANGE,
        ) {
            if (host.fontPrimaryActions.isNotEmpty()) {
                group("fonts", stringResource(Res.string.fonts)) {
                    host.fontPrimaryActions.forEach { item ->
                        action(
                            item.id,
                            item.title,
                            item.description,
                            confirmationMessage = item.confirmationMessage,
                            enabled = item.enabled,
                            onClick = item.onClick,
                        )
                    }
                }
            }
            if (host.fontDownloadActions.isNotEmpty()) {
                group("downloads", stringResource(Res.string.app_font_downloads)) {
                    host.fontDownloadActions.forEach { item ->
                        action(
                            item.id,
                            item.title,
                            item.description,
                            confirmationMessage = item.confirmationMessage,
                            enabled = item.enabled,
                            onClick = item.onClick,
                        )
                    }
                }
            }
        }
    }

    if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
        val thumbnailChoices =
            listOf(
                SettingsChoice(PlayerThumbnailStyle.COMPACT.name, stringResource(Res.string.compact_rounded)),
                SettingsChoice(PlayerThumbnailStyle.FULLSCREEN.name, stringResource(Res.string.full_screen)),
            )
        val selectedThumbnailStyle =
            settings.playerThumbnailStyle.takeIf { style -> thumbnailChoices.any { it.id == style.name } }
                ?: PlayerThumbnailStyle.COMPACT
        val playerTypeChoices =
            if (host.platform == SettingsPlatform.DESKTOP) {
                listOf(
                    SettingsChoice(PlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                    SettingsChoice(PlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
                )
            } else {
                listOf(
                    SettingsChoice(PlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                    SettingsChoice(PlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
                    SettingsChoice(PlayerType.CLASSIC.name, stringResource(Res.string.player_type_classic)),
                )
            }
        val playerBackgroundChoices =
            buildList {
                add(SettingsChoice(PlayerBackgroundStyle.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)))
                add(SettingsChoice(PlayerBackgroundStyle.SOLID.name, stringResource(Res.string.settings_solid)))
                add(SettingsChoice(PlayerBackgroundStyle.GRADIENT.name, stringResource(Res.string.gradient)))
                add(SettingsChoice(PlayerBackgroundStyle.ANIMATED_GRADIENT.name, stringResource(Res.string.animated_gradient)))
                add(SettingsChoice(PlayerBackgroundStyle.LIQUID.name, stringResource(Res.string.liquid)))
            }
        val selectedBackground = settings.playerBackgroundStyle
        val selectedSliderStyle =
            when (settings.sliderStyle) {
                SliderStyle.LINEAR -> SliderStyle.SLIM
                SliderStyle.LINEAR_WAVY -> SliderStyle.WAVY
                else -> settings.sliderStyle
            }
        val sliderChoices = sliderStyleChoices()
        page(
            id = SettingsPageId.PLAYER_STYLE,
            title = stringResource(Res.string.appearance_player_style),
            subtitle = stringResource(Res.string.appearance_player_style_description),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ROSE,
        ) {
            group("layout", stringResource(Res.string.layout)) {
                if (host.platform != SettingsPlatform.IOS) {
                    switch(
                        id = "showPlayerCastButton",
                        title = stringResource(Res.string.show_player_cast_button),
                        checked = settings.showPlayerCastButton,
                        enabled = settings.castEnabled,
                    ) { settings.showPlayerCastButton = it }
                    videoPlaybackSettings(host)
                    switch(
                        id = "showPlayerVideoButton",
                        title = stringResource(Res.string.show_player_video_button),
                        checked = settings.showPlayerVideoButton,
                        enabled = settings.musicVideoPlaybackEnabled,
                    ) { settings.showPlayerVideoButton = it }
                }

                choice(
                    id = "playerThumbnailStyle",
                    title = stringResource(Res.string.player_thumbnail_style),
                    valueLabel = thumbnailChoices.first { it.id == selectedThumbnailStyle.name }.label,
                    choices = thumbnailChoices,
                    selectedChoiceId = selectedThumbnailStyle.name,
                ) { selected ->
                    val style = PlayerThumbnailStyle.valueOf(selected)
                    settings.playerThumbnailStyle = style
                }
                choice(
                    id = "playerType",
                    title = stringResource(Res.string.player_type),
                    valueLabel =
                        playerTypeChoices.firstOrNull { it.id == settings.playerType.name }?.label ?: playerTypeChoices.first().label,
                    choices = playerTypeChoices,
                    selectedChoiceId =
                        if (host.platform == SettingsPlatform.DESKTOP && settings.playerType == PlayerType.CLASSIC) {
                            PlayerType.VINTAGE.name
                        } else {
                            settings.playerType.name
                        },
                ) { settings.playerType = PlayerType.valueOf(it) }
                if (host.platform != SettingsPlatform.DESKTOP) {
                    switch(
                        id = "immersivePlayer",
                        title = stringResource(Res.string.immersive_player),
                        description = stringResource(Res.string.immersive_player_description),
                        checked = settings.immersivePlayer,
                    ) { settings.immersivePlayer = it }
                }
                switch(
                    id = "roundedPlayButton",
                    title = stringResource(Res.string.use_rounded_rect_play_button),
                    description = stringResource(Res.string.settings_rounded_play_button_description),
                    checked = settings.useRoundedRectPlayButton,
                ) { settings.useRoundedRectPlayButton = it }
            }
            group("background", stringResource(Res.string.background)) {
                choice(
                    id = "playerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = playerBackgroundChoices.first { it.id == selectedBackground.name }.label,
                    choices = playerBackgroundChoices,
                    selectedChoiceId = selectedBackground.name,
                ) { settings.playerBackgroundStyle = PlayerBackgroundStyle.valueOf(it) }
            }
            group("progress", stringResource(Res.string.progress_bar)) {
                choice(
                    id = "sliderStyle",
                    title = stringResource(Res.string.slider_style),
                    valueLabel = sliderChoices.first { it.id == selectedSliderStyle.name }.label,
                    choices = sliderChoices,
                    selectedChoiceId = selectedSliderStyle.name,
                ) { selected ->
                    val newStyle =
                        when (SliderStyle.valueOf(selected)) {
                            SliderStyle.WAVY -> SliderStyle.LINEAR_WAVY
                            SliderStyle.SLIM -> SliderStyle.LINEAR
                            else -> SliderStyle.valueOf(selected)
                        }
                    settings.sliderStyle = newStyle
                }
                slider(
                    id = "sliderThickness",
                    title = stringResource(Res.string.slider_track_thickness),
                    valueLabel = settings.sliderTrackThicknessDp.roundToInt().toString(),
                    value = settings.sliderTrackThicknessDp.coerceIn(2f, 10f),
                    range = 2f..10f,
                    steps = 7,
                    valueFormatter = { it.roundToInt().toString() },
                    preview = { thickness ->
                        SliderStylePreview(
                            style = selectedSliderStyle,
                            modifier = Modifier.fillMaxWidth(),
                            trackThicknessDp = thickness,
                        )
                    },
                ) { settings.sliderTrackThicknessDp = it }
            }
        }
    }

    if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
        val resolutionChoices =
            AnimatedCoverResolution.entries.map { resolution ->
                SettingsChoice(
                    resolution.name,
                    stringResource(
                        when (resolution) {
                            AnimatedCoverResolution.LOW_360 -> Res.string.animated_cover_resolution_low
                            AnimatedCoverResolution.MEDIUM_720 -> Res.string.animated_cover_resolution_medium
                            AnimatedCoverResolution.HIGH_1080 -> Res.string.animated_cover_resolution_high
                            AnimatedCoverResolution.ORIGINAL -> Res.string.animated_cover_resolution_original
                        },
                    ),
                )
            }
        page(
            id = SettingsPageId.PLAYER_ARTWORK,
            title = stringResource(Res.string.artwork),
            subtitle = stringResource(Res.string.enable_animated_covers_desc),
            icon = MetrolistIcons.Outlined.Palette,
            tone = SettingsTone.ROSE,
        ) {
            group("animatedCovers", stringResource(Res.string.settings_playback)) {
                switch(
                    id = "animatedCovers",
                    title = stringResource(Res.string.enable_animated_covers),
                    description = stringResource(Res.string.enable_animated_covers_desc),
                    checked = settings.enableAnimatedCovers,
                ) { settings.enableAnimatedCovers = it }
                if (host.platform != SettingsPlatform.DESKTOP) {
                    switch(
                        id = "disableAnimatedArtworkOnMobileData",
                        title = stringResource(Res.string.disable_animated_artwork_on_mobile_data),
                        description = stringResource(Res.string.disable_animated_artwork_on_mobile_data_desc),
                        checked = settings.disableAnimatedArtworkOnMobileData,
                    ) { settings.disableAnimatedArtworkOnMobileData = it }
                }
                choice(
                    id = "animatedCoverResolution",
                    title = stringResource(Res.string.animated_cover_resolution),
                    description = stringResource(Res.string.animated_cover_resolution_desc),
                    valueLabel = resolutionChoices.first { it.id == settings.animatedCoverResolution.name }.label,
                    choices = resolutionChoices,
                    selectedChoiceId = settings.animatedCoverResolution.name,
                    enabled = settings.enableAnimatedCovers,
                ) { settings.animatedCoverResolution = AnimatedCoverResolution.valueOf(it) }
            }
            group(
                "sources",
                stringResource(Res.string.artwork_sources),
                stringResource(Res.string.canvas_content_order_desc),
                enabled = settings.enableAnimatedCovers,
            ) {
                custom(
                    id = "canvasContentOrder",
                    title = stringResource(Res.string.canvas_content_order),
                ) { CanvasContentOrderSetting(host.platform, settings.enableAnimatedCovers, host.onSpotifySignIn) }
            }
            if (host.platform != SettingsPlatform.IOS) {
                group("artistArtwork", stringResource(Res.string.settings_artist_sources), enabled = settings.enableAnimatedCovers) {
                    switch(
                        id = "appleMusicArtistImages",
                        title = stringResource(Res.string.apple_music_artist_images_title),
                        description = stringResource(Res.string.apple_music_artist_images_description),
                        checked = settings.enableAppleMusicArtistImages,
                    ) { settings.enableAppleMusicArtistImages = it }
                    switch(
                        id = "appleMusicArtistVideos",
                        title = stringResource(Res.string.apple_music_artist_videos_title),
                        description = stringResource(Res.string.apple_music_artist_videos_description),
                        checked = settings.enableAppleMusicArtistVideos,
                    ) { settings.enableAppleMusicArtistVideos = it }
                    choice(
                        id = "appleMusicArtistVideoResolution",
                        title = stringResource(Res.string.apple_music_artist_video_quality_title),
                        description = stringResource(Res.string.apple_music_artist_video_quality_description),
                        valueLabel = resolutionChoices.first { it.id == settings.appleMusicArtistVideoResolution.name }.label,
                        choices = resolutionChoices,
                        selectedChoiceId = settings.appleMusicArtistVideoResolution.name,
                    ) { settings.appleMusicArtistVideoResolution = AnimatedCoverResolution.valueOf(it) }
                }
            }
            if (host.platform == SettingsPlatform.ANDROID) {
                group(
                    "youtubeCanvas",
                    stringResource(Res.string.youtube_video_canvas),
                    enabled = settings.enableAnimatedCovers && settings.musicVideoPlaybackEnabled,
                ) {
                    val canvasQualityChoices =
                        MusicVideoQuality.entries.map { quality ->
                            SettingsChoice(
                                quality.name,
                                if (quality == MusicVideoQuality.AUTO) {
                                    stringResource(Res.string.music_video_quality_auto)
                                } else {
                                    stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                                },
                            )
                        }
                    val canvasModeChoices =
                        listOf(
                            SettingsChoice(YouTubeCanvasMode.SHORT_CLIPS.name, stringResource(Res.string.youtube_canvas_mode_short_clips)),
                            SettingsChoice(YouTubeCanvasMode.FULL_VIDEO.name, stringResource(Res.string.youtube_canvas_mode_full_video)),
                        )
                    choice(
                        id = "youtubeCanvasQuality",
                        title = stringResource(Res.string.youtube_canvas_quality),
                        description = stringResource(Res.string.youtube_canvas_quality_desc),
                        valueLabel = canvasQualityChoices.first { it.id == settings.youtubeCanvasQuality.name }.label,
                        choices = canvasQualityChoices,
                        selectedChoiceId = settings.youtubeCanvasQuality.name,
                    ) { settings.youtubeCanvasQuality = MusicVideoQuality.valueOf(it) }
                    choice(
                        id = "youtubeCanvasMode",
                        title = stringResource(Res.string.youtube_canvas_mode),
                        valueLabel = canvasModeChoices.first { it.id == settings.youtubeCanvasMode.name }.label,
                        choices = canvasModeChoices,
                        selectedChoiceId = settings.youtubeCanvasMode.name,
                    ) { settings.youtubeCanvasMode = YouTubeCanvasMode.valueOf(it) }
                }
            }
        }
    }

    if (SettingsPageId.MINI_PLAYER_STYLE in host.availablePages) {
        val miniPlayerTypeChoices =
            listOf(
                SettingsChoice(MiniPlayerType.MODERN.name, stringResource(Res.string.player_type_modern)),
                SettingsChoice(MiniPlayerType.VINTAGE.name, stringResource(Res.string.player_type_vintage)),
            )
        val miniPlayerBackgroundChoices =
            listOf(
                SettingsChoice("DEFAULT", stringResource(Res.string.themed)),
                SettingsChoice("BLURRED_ARTWORK", stringResource(Res.string.blurred_artwork)),
                SettingsChoice("GRADIENT", stringResource(Res.string.gradient)),
                SettingsChoice("SOLID_BLACK", stringResource(Res.string.solid_black)),
            )
        val selectedMiniPlayerBackground =
            settings.miniPlayerBackgroundStyle.takeIf { selected -> miniPlayerBackgroundChoices.any { it.id == selected } } ?: "DEFAULT"
        page(
            id = SettingsPageId.MINI_PLAYER_STYLE,
            title = stringResource(Res.string.appearance_mini_player),
            subtitle = stringResource(Res.string.miniplayer_style_description),
            icon = MetrolistIcons.Outlined.PlayArrow,
            tone = SettingsTone.ROSE,
        ) {
            group("style", stringResource(Res.string.appearance_style)) {
                choice(
                    id = "miniPlayerType",
                    title = stringResource(Res.string.appearance_mini_player_type),
                    valueLabel = miniPlayerTypeChoices.first { it.id == settings.miniPlayerType.name }.label,
                    choices = miniPlayerTypeChoices,
                    selectedChoiceId = settings.miniPlayerType.name,
                ) { settings.miniPlayerType = MiniPlayerType.valueOf(it) }
                choice(
                    id = "miniPlayerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = miniPlayerBackgroundChoices.first { it.id == selectedMiniPlayerBackground }.label,
                    choices = miniPlayerBackgroundChoices,
                    selectedChoiceId = selectedMiniPlayerBackground,
                ) { settings.miniPlayerBackgroundStyle = it }
            }
            if (settings.miniPlayerType == MiniPlayerType.MODERN) {
                group("controls", stringResource(Res.string.menu_controls)) {
                    switch(
                        id = "showMiniPlayerPlaylistButton",
                        title = stringResource(Res.string.add_to_playlist),
                        checked = settings.showMiniPlayerPlaylistButton,
                    ) { settings.showMiniPlayerPlaylistButton = it }
                    switch(
                        id = "showMiniPlayerLikeButton",
                        title = stringResource(Res.string.action_like),
                        checked = settings.showMiniPlayerLikeButton,
                    ) { settings.showMiniPlayerLikeButton = it }
                    switch(
                        id = "showMiniPlayerSubscribeButton",
                        title = stringResource(Res.string.subscribe),
                        checked = settings.showMiniPlayerSubscribeButton,
                    ) { settings.showMiniPlayerSubscribeButton = it }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupRegistryBuilder.videoPlaybackSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val musicVideoQualityChoices =
        MusicVideoQuality.entries.map { quality ->
            SettingsChoice(
                quality.name,
                if (quality == MusicVideoQuality.AUTO) {
                    stringResource(Res.string.music_video_quality_auto)
                } else {
                    stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                },
            )
        }
    switch(
        id = "musicVideoPlaybackEnabled",
        title = stringResource(Res.string.play_music_videos),
        description = stringResource(Res.string.play_music_videos_description),
        checked = settings.musicVideoPlaybackEnabled,
    ) { enabled ->
        settings.musicVideoPlaybackEnabled = enabled
        host.onSettingChanged(SettingsChangeEffect.VIDEO_PLAYBACK, enabled)
    }
    choice(
        id = "musicVideoQuality",
        title = stringResource(Res.string.music_video_quality),
        description = stringResource(Res.string.music_video_quality_desc),
        valueLabel = musicVideoQualityChoices.firstOrNull { it.id == settings.musicVideoQuality.name }?.label,
        choices = musicVideoQualityChoices,
        selectedChoiceId = settings.musicVideoQuality.name,
        enabled = settings.musicVideoPlaybackEnabled,
    ) { choiceId ->
        runCatching { MusicVideoQuality.valueOf(choiceId) }.getOrNull()?.let {
            settings.musicVideoQuality = it
        }
    }
}
