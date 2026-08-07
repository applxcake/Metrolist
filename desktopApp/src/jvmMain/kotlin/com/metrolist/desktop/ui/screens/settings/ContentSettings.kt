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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import com.metrolist.desktop.generated.resources.app_language_fallback
import com.metrolist.desktop.generated.resources.app_language_group
import com.metrolist.desktop.generated.resources.app_language_system
import com.metrolist.desktop.generated.resources.cancel
import com.metrolist.desktop.generated.resources.settings_content_artist_display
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
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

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
            SettingsGroup(
                title = "Localization",
                colorScheme = colorScheme,
                searchKeywords = listOf("language", "country", "local", "region"),
            ) {
                var showLanguageDialog by remember { mutableStateOf(false) }
                SettingsActionRow(
                    title = "Default content language",
                    subtitle = LanguageCodeToName[Settings.shared.contentLanguage] ?: Settings.shared.contentLanguage,
                    colorScheme = colorScheme,
                    onClick = { showLanguageDialog = true },
                )
                if (showLanguageDialog) {
                    LanguageDialog(
                        onDismiss = { showLanguageDialog = false },
                        onSelect = {
                            Settings.shared.contentLanguage = it
                            showLanguageDialog = false
                        },
                        title = "Default Content Language",
                        current = Settings.shared.contentLanguage,
                        colorScheme = colorScheme,
                    )
                }

                var countryExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "Default content country",
                    subtitle = if (Settings.shared.contentCountry == "SYSTEM") "System Default" else CountryCodeToName[Settings.shared.contentCountry] ?: Settings.shared.contentCountry,
                    colorScheme = colorScheme,
                    expanded = countryExpanded,
                    onToggle = { countryExpanded = !countryExpanded },
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                                .semantics { selectableGroup() },
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val sortedCountries = listOf("SYSTEM" to "System Default") + CountryCodeToName.toList().sortedBy { it.second }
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
                                                Settings.shared.contentCountry = code
                                                val systemCountry = java.util.Locale.getDefault().country.takeIf { it.isNotBlank() } ?: "US"
                                                val systemLanguage = java.util.Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en"
                                                
                                                val resolvedGl = if (code == "SYSTEM") systemCountry else code
                                                if (resolvedGl != Settings.shared.lastResolvedContentCountry) {
                                                    Settings.shared.lastResolvedContentCountry = resolvedGl
                                                    Settings.shared.visitorData = ""
                                                    Settings.shared.lastHomePageJson = ""
                                                    com.metrolist.shared.state.GlobalYouTube.innerTube.visitorData = ""
                                                }

                                                com.metrolist.shared.state.GlobalYouTube.updateLocale(
                                                    com.metrolist.shared.api.innertube.models.YouTubeLocale(
                                                        gl = resolvedGl,
                                                        hl = if (Settings.shared.contentLanguage == "SYSTEM") systemLanguage else Settings.shared.contentLanguage,
                                                    )
                                                )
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
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Content Filtering",
                colorScheme = colorScheme,
                searchKeywords = listOf("filter", "content", "explicit", "podcast", "episode", "short", "preview", "blocked", "hidden"),
            ) {
                var hideExplicit by remember { mutableStateOf(Settings.shared.hideExplicit) }
                var explicitOnly by remember { mutableStateOf(Settings.shared.explicitOnly) }
                var hideShortSongs by remember { mutableStateOf(Settings.shared.hideShortSongs) }
                var minimumSongDurationSeconds by remember { mutableStateOf(Settings.shared.minimumSongDurationSeconds) }
                var blockAiSlopArtists by remember { mutableStateOf(Settings.shared.blockAiSlopArtists) }

                SettingsToggle(
                    title = "Hide explicit content",
                    subtitle = "Filters songs marked as explicit from search and recommendations",
                    checked = hideExplicit,
                    onCheckedChange = {
                        hideExplicit = it
                        Settings.shared.hideExplicit = it
                        if (it) {
                            explicitOnly = false
                            Settings.shared.explicitOnly = false
                        }
                        BlockedContent.contentFiltersChanged()
                    },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Show explicit songs only",
                    subtitle = "Filters songs that are not marked explicit",
                    checked = explicitOnly,
                    onCheckedChange = {
                        explicitOnly = it
                        Settings.shared.explicitOnly = it
                        if (it) {
                            hideExplicit = false
                            Settings.shared.hideExplicit = false
                        }
                        BlockedContent.contentFiltersChanged()
                    },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Hide video songs",
                    subtitle = "Hides songs that are music videos rather than audio tracks",
                    checked = Settings.shared.hideVideoSongs,
                    onCheckedChange = {
                        Settings.shared.hideVideoSongs = it
                        BlockedContent.contentFiltersChanged()
                    },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Hide short songs",
                    subtitle = "Filters previews, Shorts audio, and tracks below a duration threshold",
                    checked = hideShortSongs,
                    onCheckedChange = {
                        hideShortSongs = it
                        Settings.shared.hideShortSongs = it
                        BlockedContent.contentFiltersChanged()
                    },
                    colorScheme = colorScheme,
                )

                if (hideShortSongs) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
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
                }

                SettingsToggle(
                    title = "Hide podcasts",
                    subtitle = "Hides podcasts and episodes from browsing, search, and playback",
                    checked = Settings.shared.hidePodcasts,
                    onCheckedChange = {
                        Settings.shared.hidePodcasts = it
                        BlockedContent.contentFiltersChanged()
                    },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Block known AI-generated artists",
                    subtitle = "Uses Override92/AiSList (CC BY-NC 4.0), refreshed daily and cached offline",
                    checked = blockAiSlopArtists,
                    onCheckedChange = {
                        blockAiSlopArtists = it
                        Settings.shared.blockAiSlopArtists = it
                        BlockedContent.contentFiltersChanged()
                        if (it) scope.launch { BlockedContent.refreshAiSlopBlocklist(force = true) }
                    },
                    colorScheme = colorScheme,
                )
            }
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
            SettingsGroup(
                title = "Artist Sources",
                colorScheme = colorScheme,
                searchKeywords = listOf("artist", "source", "icon", "banner"),
            ) {
                var showIconSourceDialog by remember { mutableStateOf(false) }
                SettingsActionRow(
                    title = "Artist icon source",
                    subtitle =
                        ArtistState.artistIconSource.name
                            .lowercase()
                            .replaceFirstChar { it.uppercase() },
                    colorScheme = colorScheme,
                    onClick = { showIconSourceDialog = true },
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

                var showBannerSourceDialog by remember { mutableStateOf(false) }
                SettingsActionRow(
                    title = "Artist banner source",
                    subtitle =
                        ArtistState.artistBannerSource.name
                            .lowercase()
                            .replaceFirstChar { it.uppercase() },
                    colorScheme = colorScheme,
                    onClick = { showBannerSourceDialog = true },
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
                    SettingsToggle(
                        title = "Auto-cycle Last.fm photos",
                        subtitle =
                            "Automatically cycles through Last.fm artist photos every " +
                                "${ArtistState.lastFmPhotoCycleInterval.toInt()} seconds",
                        checked = ArtistState.lastFmPhotoAutoCycle,
                        onCheckedChange = { ArtistState.toggleLastFmAutoCycle() },
                        colorScheme = colorScheme,
                    )

                    if (ArtistState.lastFmPhotoAutoCycle) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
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
                    }
                }

                SettingsToggle(
                    title = "Show artist photos",
                    subtitle = "Shows the photo section in artist pages",
                    checked = Settings.shared.showArtistPhotos,
                    onCheckedChange = { Settings.shared.showArtistPhotos = it },
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item { DesktopLanguageSetting(colorScheme) }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Home Page",
                colorScheme = colorScheme,
                searchKeywords = listOf("home", "page", "sections"),
            ) {
                var showSectionVisibilityDialog by remember { mutableStateOf(false) }
                SettingsActionRow(
                    title = "Section visibility",
                    subtitle = "Show or hide home page sections",
                    colorScheme = colorScheme,
                    onClick = { showSectionVisibilityDialog = true },
                )
                if (showSectionVisibilityDialog) {
                    SectionVisibilityDialog(
                        onDismiss = { showSectionVisibilityDialog = false },
                        colorScheme = colorScheme,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopLanguageSetting(colorScheme: ColorScheme) {
    var showDialog by remember { mutableStateOf(false) }
    val current = DesktopLocaleManager.normalize(Settings.shared.appLanguage)
    val selectedTag = DesktopLocaleManager.selectionTag(current)
    val currentDisplayName =
        if (current == DesktopLocaleManager.SYSTEM) {
            stringResource(Res.string.app_language_system)
        } else {
            DesktopLocaleManager.displayName(current)
        }
    SettingsGroup(stringResource(Res.string.app_language_group), colorScheme, listOf("language", "locale", "translation")) {
        SettingsActionRow(
            title = stringResource(Res.string.app_language),
            subtitle = currentDisplayName,
            colorScheme = colorScheme,
            onClick = { showDialog = true },
        )
    }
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
                            Text(if (language.isSystem) stringResource(Res.string.app_language_system) else language.displayName)
                        }
                    }
                    if (current != DesktopLocaleManager.SYSTEM && !DesktopLocaleManager.isBundled(current)) {
                        Text(
                            stringResource(Res.string.app_language_fallback, current),
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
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

                items(sections) { section ->
                    val isVisible = Settings.shared.shouldShowHomeSection(section.title)

                    SettingsToggle(
                        title = section.title,
                        subtitle =
                            when {
                                section.subtitle != null -> section.subtitle
                                section.items.isNotEmpty() -> "${section.items.size} items"
                                else -> "Dynamic section from home page"
                            },
                        checked = isVisible,
                        onCheckedChange = { visible ->
                            Settings.shared.toggleHomeSectionVisibility(section.title, visible)
                        },
                        colorScheme = colorScheme,
                    )
                }
            }
        },
        containerColor = colorScheme.surfaceContainerHigh,
    )
}
