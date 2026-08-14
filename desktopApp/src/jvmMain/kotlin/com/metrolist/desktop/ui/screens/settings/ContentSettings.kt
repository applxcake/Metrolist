/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.app_language
import com.metrolist.desktop.generated.resources.app_language_group
import com.metrolist.desktop.generated.resources.app_language_system
import com.metrolist.desktop.generated.resources.cancel
import com.metrolist.desktop.generated.resources.settings_content_artist_display
import com.metrolist.desktop.generated.resources.settings_content_enable_music_videos
import com.metrolist.desktop.generated.resources.settings_content_enable_music_videos_description
import com.metrolist.desktop.generated.resources.settings_content_hide_non_musical_videos
import com.metrolist.desktop.generated.resources.settings_content_hide_non_musical_videos_description
import com.metrolist.desktop.generated.resources.settings_content_show_monthly_listeners
import com.metrolist.desktop.generated.resources.settings_content_show_monthly_listeners_description
import com.metrolist.desktop.generated.resources.settings_content_show_subscriber_count
import com.metrolist.desktop.generated.resources.settings_content_show_subscriber_count_description
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.CountryCodeToName
import com.metrolist.desktop.state.DesktopLocaleManager
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LanguageCodeToName
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.components.EnumDialog
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.catalog.CatalogTextResolver
import com.metrolist.shared.settings.catalog.MetrolistSettingsCatalog
import com.metrolist.shared.state.GlobalYouTube
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import kotlin.math.roundToInt

private fun applyContentChangeAndRefresh(
    language: String? = null,
    country: String? = null,
) {
    if (language != null) Settings.shared.contentLanguage = language
    if (country != null) Settings.shared.contentCountry = country
    val systemLocale = Locale.getDefault()
    GlobalYouTube.applyContentRegion(
        contentCountry = country ?: Settings.shared.contentCountry,
        contentLanguage = language ?: Settings.shared.contentLanguage,
        systemCountry = systemLocale.country,
        systemLanguage = systemLocale.language,
    )
    HomeState.fetchHomeData()
}

@Composable
fun ContentSettingsScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
    ) {
        item {
            Text(
                "Content & Filters",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }

        item {
            var showLanguageDialog by remember { mutableStateOf(false) }
            var countryExpanded by remember { mutableStateOf(false) }
            Material3SettingsGroup(
                title = "Localization",
                colorScheme = colorScheme,
                searchKeywords = listOf("language", "country", "local", "region"),
                items =
                    buildList {
                        add(
                            Material3SettingsItem(
                                title = { Text("Default content language") },
                                description = {
                                    Text(LanguageCodeToName[Settings.shared.contentLanguage] ?: Settings.shared.contentLanguage)
                                },
                                onClick = { showLanguageDialog = true },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Default content country") },
                                description = {
                                    Text(
                                        if (Settings.shared.contentCountry == GlobalYouTube.SYSTEM) {
                                            "System Default"
                                        } else {
                                            CountryCodeToName[Settings.shared.contentCountry] ?: Settings.shared.contentCountry
                                        },
                                    )
                                },
                                trailingContent = { SettingsChevron(expanded = countryExpanded, colorScheme = colorScheme) },
                                onClick = { countryExpanded = !countryExpanded },
                            ),
                        )

                        if (countryExpanded) {
                            add(
                                Material3SettingsItem(
                                    title = {
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 360.dp)
                                                    .verticalScroll(rememberScrollState())
                                                    .semantics { selectableGroup() },
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            val sortedCountries =
                                                listOf(GlobalYouTube.SYSTEM to "System Default") +
                                                    CountryCodeToName.toList().sortedBy { it.second }
                                            sortedCountries.forEach { (code, name) ->
                                                Row(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .selectable(
                                                                selected = Settings.shared.contentCountry == code,
                                                                role = Role.RadioButton,
                                                                onClick = {
                                                                    applyContentChangeAndRefresh(country = code)
                                                                    countryExpanded = false
                                                                },
                                                            ).padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    RadioButton(
                                                        selected = Settings.shared.contentCountry == code,
                                                        onClick = null,
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        name,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    enabled = true,
                                    onClick = null,
                                ),
                            )
                        }
                    },
            )
            if (showLanguageDialog) {
                LanguageDialog(
                    onDismiss = { showLanguageDialog = false },
                    onSelect = {
                        applyContentChangeAndRefresh(language = it)
                        showLanguageDialog = false
                    },
                    title = "Default Content Language",
                    current = Settings.shared.contentLanguage,
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Content Filtering",
                colorScheme = colorScheme,
                searchKeywords = listOf("filter", "content", "explicit", "podcast", "episode", "short", "preview", "blocked", "hidden"),
                items =
                    buildList {
                        var hideExplicit by remember { mutableStateOf(Settings.shared.hideExplicit) }
                        var explicitOnly by remember { mutableStateOf(Settings.shared.explicitOnly) }
                        var hideShortSongs by remember { mutableStateOf(Settings.shared.hideShortSongs) }
                        var minimumSongDurationSeconds by remember { mutableStateOf(Settings.shared.minimumSongDurationSeconds) }
                        var blockAiSlopArtists by remember { mutableStateOf(Settings.shared.blockAiSlopArtists) }

                        add(
                            Material3SettingsItem(
                                title = { Text("Hide explicit content") },
                                description = { Text("Filters songs marked as explicit from search and recommendations") },
                                checked = hideExplicit,
                                onClick = {
                                    hideExplicit = !hideExplicit
                                    Settings.shared.hideExplicit = hideExplicit
                                    if (hideExplicit) {
                                        explicitOnly = false
                                        Settings.shared.explicitOnly = false
                                    }
                                    BlockedContent.contentFiltersChanged()
                                },
                                trailingContent = { SettingsSwitch(checked = hideExplicit, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Show explicit songs only") },
                                description = { Text("Filters songs that are not marked explicit") },
                                checked = explicitOnly,
                                onClick = {
                                    explicitOnly = !explicitOnly
                                    Settings.shared.explicitOnly = explicitOnly
                                    if (explicitOnly) {
                                        hideExplicit = false
                                        Settings.shared.hideExplicit = false
                                    }
                                    BlockedContent.contentFiltersChanged()
                                },
                                trailingContent = { SettingsSwitch(checked = explicitOnly, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Hide video songs") },
                                description = { Text("Hides songs that are music videos rather than audio tracks") },
                                checked = Settings.shared.hideVideoSongs,
                                onClick = {
                                    Settings.shared.hideVideoSongs = !Settings.shared.hideVideoSongs
                                    BlockedContent.contentFiltersChanged()
                                },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.hideVideoSongs, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Hide short songs") },
                                description = { Text("Filters previews, Shorts audio, and tracks below a duration threshold") },
                                checked = hideShortSongs,
                                onClick = {
                                    hideShortSongs = !hideShortSongs
                                    Settings.shared.hideShortSongs = hideShortSongs
                                    BlockedContent.contentFiltersChanged()
                                },
                                trailingContent = { SettingsSwitch(checked = hideShortSongs, enabled = true) },
                            ),
                        )

                        if (hideShortSongs) {
                            add(
                                Material3SettingsItem(
                                    title = {
                                        Column {
                                            Text(
                                                "Minimum song duration",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                            Slider(
                                                value = minimumSongDurationSeconds.toFloat(),
                                                onValueChange = { minimumSongDurationSeconds = it.roundToInt() },
                                                onValueChangeFinished = {
                                                    Settings.shared.minimumSongDurationSeconds = minimumSongDurationSeconds
                                                    BlockedContent.contentFiltersChanged()
                                                },
                                                valueRange = 15f..180f,
                                                steps = 10,
                                                colors =
                                                    SliderDefaults.colors(
                                                        thumbColor = colorScheme.primary,
                                                        activeTrackColor = colorScheme.primary,
                                                        inactiveTrackColor = colorScheme.outline,
                                                    ),
                                            )
                                            Text(
                                                "Hide songs shorter than $minimumSongDurationSeconds seconds",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colorScheme.primary,
                                            )
                                        }
                                    },
                                    enabled = true,
                                    onClick = null,
                                ),
                            )
                        }

                        add(
                            Material3SettingsItem(
                                title = { Text(stringResource(Res.string.settings_content_hide_non_musical_videos)) },
                                description = {
                                    Text(stringResource(Res.string.settings_content_hide_non_musical_videos_description))
                                },
                                checked = Settings.shared.hideNonMusicalVideos,
                                onClick = {
                                    Settings.shared.hideNonMusicalVideos = !Settings.shared.hideNonMusicalVideos
                                    BlockedContent.contentFiltersChanged()
                                },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.hideNonMusicalVideos, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text(stringResource(Res.string.settings_content_enable_music_videos)) },
                                description = {
                                    Text(stringResource(Res.string.settings_content_enable_music_videos_description))
                                },
                                checked = Settings.shared.enableMusicVideos,
                                onClick = { Settings.shared.enableMusicVideos = !Settings.shared.enableMusicVideos },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.enableMusicVideos, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Hide podcasts") },
                                description = { Text("Hides podcasts and episodes from browsing, search, and playback") },
                                checked = Settings.shared.hidePodcasts,
                                onClick = {
                                    Settings.shared.hidePodcasts = !Settings.shared.hidePodcasts
                                    BlockedContent.contentFiltersChanged()
                                },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.hidePodcasts, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Block known AI-generated artists") },
                                description = { Text("Uses Override92/AiSList (CC BY-NC 4.0), refreshed daily and cached offline") },
                                checked = blockAiSlopArtists,
                                onClick = {
                                    blockAiSlopArtists = !blockAiSlopArtists
                                    Settings.shared.blockAiSlopArtists = blockAiSlopArtists
                                    BlockedContent.contentFiltersChanged()
                                    if (blockAiSlopArtists) scope.launch { BlockedContent.refreshAiSlopBlocklist(force = true) }
                                },
                                trailingContent = { SettingsSwitch(checked = blockAiSlopArtists, enabled = true) },
                            ),
                        )
                    },
            )
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            val catalogText =
                mapOf(
                    "settings.content.showSubscriberCount" to stringResource(Res.string.settings_content_show_subscriber_count),
                    "settings.content.showSubscriberCount.description" to
                        stringResource(Res.string.settings_content_show_subscriber_count_description),
                    "settings.content.showMonthlyListeners" to stringResource(Res.string.settings_content_show_monthly_listeners),
                    "settings.content.showMonthlyListeners.description" to
                        stringResource(Res.string.settings_content_show_monthly_listeners_description),
                )
            CatalogSettingsGroup(
                title = stringResource(Res.string.settings_content_artist_display),
                settings =
                    MetrolistSettingsCatalog.content.pages
                        .single()
                        .groups
                        .single()
                        .settings,
                resolver = CatalogTextResolver { key -> catalogText[key] ?: key },
                colorScheme = colorScheme,
            )
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Artist Sources",
                colorScheme = colorScheme,
                searchKeywords = listOf("artist", "source", "icon", "banner"),
                items =
                    buildList {
                        var showIconSourceDialog by remember { mutableStateOf(false) }
                        var showBannerSourceDialog by remember { mutableStateOf(false) }

                        add(
                            Material3SettingsItem(
                                title = { Text("Artist icon source") },
                                description = {
                                    Text(
                                        ArtistState.artistIconSource.name
                                            .lowercase()
                                            .replaceFirstChar { it.uppercase() },
                                    )
                                },
                                onClick = { showIconSourceDialog = true },
                            ),
                        )

                        if (showIconSourceDialog) {
                            EnumDialog(
                                onDismiss = { showIconSourceDialog = false },
                                onSelect = {
                                    ArtistState.updateArtistIconSource(it)
                                    showIconSourceDialog = false
                                },
                                title = "Artist Icon Source",
                                current = ArtistState.artistIconSource,
                                values = ArtistSource.entries.filter { it != ArtistSource.ITUNES },
                                valueText = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                                colorScheme = colorScheme,
                            )
                        }

                        add(
                            Material3SettingsItem(
                                title = { Text("Artist banner source") },
                                description = {
                                    Text(
                                        ArtistState.artistBannerSource.name
                                            .lowercase()
                                            .replaceFirstChar { it.uppercase() },
                                    )
                                },
                                onClick = { showBannerSourceDialog = true },
                            ),
                        )

                        if (showBannerSourceDialog) {
                            EnumDialog(
                                onDismiss = { showBannerSourceDialog = false },
                                onSelect = {
                                    ArtistState.updateArtistBannerSource(it)
                                    showBannerSourceDialog = false
                                },
                                title = "Artist Banner Source",
                                current = ArtistState.artistBannerSource,
                                values = ArtistSource.entries.filter { it != ArtistSource.ITUNES },
                                valueText = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                                colorScheme = colorScheme,
                            )
                        }

                        if (ArtistState.artistBannerSource == ArtistSource.LASTFM) {
                            add(
                                Material3SettingsItem(
                                    title = { Text("Auto-cycle Last.fm photos") },
                                    description = {
                                        Text(
                                            "Automatically cycles through Last.fm artist photos every " +
                                                "${ArtistState.lastFmPhotoCycleInterval.toInt()} seconds",
                                        )
                                    },
                                    checked = ArtistState.lastFmPhotoAutoCycle,
                                    onClick = { ArtistState.toggleLastFmAutoCycle() },
                                    trailingContent = { SettingsSwitch(checked = ArtistState.lastFmPhotoAutoCycle, enabled = true) },
                                ),
                            )

                            if (ArtistState.lastFmPhotoAutoCycle) {
                                add(
                                    Material3SettingsItem(
                                        title = {
                                            Column {
                                                Text(
                                                    "Auto-cycle interval",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(bottom = 8.dp),
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    Text(
                                                        "2s",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                    Slider(
                                                        value = ArtistState.lastFmPhotoCycleInterval,
                                                        onValueChange = { ArtistState.updateLastFmPhotoCycleInterval(it) },
                                                        valueRange = 2f..15f,
                                                        steps = 12,
                                                        modifier = Modifier.weight(1f),
                                                        colors =
                                                            SliderDefaults.colors(
                                                                thumbColor = colorScheme.primary,
                                                                activeTrackColor = colorScheme.primary,
                                                                inactiveTrackColor = colorScheme.outline,
                                                            ),
                                                    )
                                                    Text(
                                                        "15s",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    "${ArtistState.lastFmPhotoCycleInterval.toInt()} seconds",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colorScheme.primary,
                                                    modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                                                )
                                            }
                                        },
                                        enabled = true,
                                        onClick = null,
                                    ),
                                )
                            }
                        }

                        add(
                            Material3SettingsItem(
                                title = { Text("Show artist photos") },
                                description = { Text("Shows the photo section in artist pages") },
                                checked = Settings.shared.showArtistPhotos,
                                onClick = { Settings.shared.showArtistPhotos = !Settings.shared.showArtistPhotos },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.showArtistPhotos, enabled = true) },
                            ),
                        )
                    },
            )
        }

        item { Spacer(Modifier.height(16.dp)) }

        item { DesktopLanguageSetting(colorScheme) }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Home Page",
                colorScheme = colorScheme,
                searchKeywords = listOf("home", "page", "sections"),
                items =
                    buildList {
                        var showSectionVisibilityDialog by remember { mutableStateOf(false) }
                        add(
                            Material3SettingsItem(
                                title = { Text("Section visibility") },
                                description = { Text("Show or hide home page sections") },
                                onClick = { showSectionVisibilityDialog = true },
                            ),
                        )
                        if (showSectionVisibilityDialog) {
                            SectionVisibilityDialog(
                                onDismiss = { showSectionVisibilityDialog = false },
                                colorScheme = colorScheme,
                            )
                        }
                    },
            )
        }
    }
}

@Composable
private fun DesktopLanguageSetting(colorScheme: ColorScheme) {
    var showDialog by remember { mutableStateOf(false) }
    val selectedTag = DesktopLocaleManager.selectionTag(Settings.shared.appLanguage)
    val currentDisplayName =
        if (selectedTag == DesktopLocaleManager.SYSTEM) {
            stringResource(Res.string.app_language_system)
        } else {
            DesktopLocaleManager.displayName(selectedTag)
        }
    Material3SettingsGroup(
        title = stringResource(Res.string.app_language_group),
        colorScheme = colorScheme,
        searchKeywords = listOf("language", "locale", "translation"),
        items =
            listOf(
                Material3SettingsItem(
                    title = { Text(stringResource(Res.string.app_language)) },
                    description = { Text(currentDisplayName) },
                    onClick = { showDialog = true },
                ),
            ),
    )
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(Res.string.app_language)) },
            text = {
                Column {
                    DesktopLocaleManager.languages().forEach { language ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .selectable(selected = language.tag == selectedTag, role = Role.RadioButton) {
                                        if (language.tag == selectedTag) {
                                            showDialog = false
                                            return@selectable
                                        }
                                        Settings.shared.appLanguage = language.tag
                                        showDialog = false
                                        UiState.restartRequested = true
                                    }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = language.tag == selectedTag, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (language.isSystem) {
                                    stringResource(Res.string.app_language_system)
                                } else {
                                    requireNotNull(language.displayName)
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDialog = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
fun SectionVisibilityDialog(
    onDismiss: () -> Unit,
    colorScheme: ColorScheme,
) {
    val sections = HomeState.homePageData.sections

    if (sections.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("OK")
                }
            },
            title = { Text("Home Page Sections") },
            text = {
                Text(
                    "No home sections available. Please load the home page first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            },
            containerColor = colorScheme.surfaceContainerHigh,
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
        title = {
            Text("Home Page Sections")
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 440.dp)) {
                item {
                    Text(
                        "Show or hide sections on the home page (${sections.size} sections available)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }

                item {
                    Material3SettingsGroup(
                        colorScheme = colorScheme,
                        items =
                            sections.map { section ->
                                val subtitle = section.subtitle
                                val isVisible = Settings.shared.shouldShowHomeSection(section.title)
                                Material3SettingsItem(
                                    title = { Text(section.title) },
                                    description = {
                                        Text(
                                            when {
                                                subtitle != null -> subtitle
                                                section.items.isNotEmpty() -> "${section.items.size} items"
                                                else -> "Dynamic section from home page"
                                            },
                                        )
                                    },
                                    checked = isVisible,
                                    onClick = { Settings.shared.toggleHomeSectionVisibility(section.title, !isVisible) },
                                    trailingContent = { SettingsSwitch(checked = isVisible, enabled = true) },
                                )
                            },
                    )
                }
            }
        },
        containerColor = colorScheme.surfaceContainerHigh,
    )
}
