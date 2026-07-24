/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.CountryCodeToName
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LanguageCodeToName
import com.metrolist.desktop.ui.components.EnumDialog
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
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
                    subtitle = CountryCodeToName[Settings.shared.contentCountry] ?: Settings.shared.contentCountry,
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
                        val sortedCountries = CountryCodeToName.toList().sortedBy { it.second }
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
            SettingsGroup(
                title = "Artist Page Display",
                colorScheme = colorScheme,
                searchKeywords = listOf("artist", "page", "display", "sort", "layout"),
            ) {
                SettingsToggle(
                    title = "Show artist description",
                    subtitle = "Displays artist biography and description on artist pages",
                    checked = Settings.shared.showArtistDescription,
                    onCheckedChange = { Settings.shared.showArtistDescription = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Show subscriber count",
                    subtitle = "Displays subscriber count with 'subscribers' text on artist pages",
                    checked = Settings.shared.showArtistSubscriberCount,
                    onCheckedChange = { Settings.shared.showArtistSubscriberCount = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Show monthly listeners",
                    subtitle = "Displays monthly listener count on artist pages",
                    checked = Settings.shared.showMonthlyListeners,
                    onCheckedChange = { Settings.shared.showMonthlyListeners = it },
                    colorScheme = colorScheme,
                )
            }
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
                        subtitle = "Automatically cycles through Last.fm artist photos every ${ArtistState.lastFmPhotoCycleInterval.toInt()} seconds (this does NOT work since we haven't implemented room yet)",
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

        item {
            SettingsGroup(
                title = "Language & Proxy",
                colorScheme = colorScheme,
                searchKeywords = listOf("language", "proxy", "vpn", "region"),
            ) {
                SettingsActionRow(
                    title = "App language",
                    subtitle = "Coming Soon - UI language settings",
                    colorScheme = colorScheme,
                    onClick = { },
                )

                SettingsActionRow(
                    title = "Proxy settings",
                    subtitle = "Coming Soon - Network proxy configuration",
                    colorScheme = colorScheme,
                    onClick = { },
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Home Page",
                colorScheme = colorScheme,
                searchKeywords = listOf("home", "page", "sections", "quick", "picks"),
            ) {
                SettingsToggle(
                    title = "Randomize home order",
                    subtitle = "Randomizes the order of content sections on the home screen",
                    checked = Settings.shared.randomizeHomeOrder,
                    onCheckedChange = { Settings.shared.randomizeHomeOrder = it },
                    colorScheme = colorScheme,
                )

                if (!Settings.shared.randomizeHomeOrder && HomeState.homePageData.sections.isNotEmpty()) {
                    SettingsToggle(
                        title = "Customize section order",
                        subtitle = "Drag to reorder home page sections",
                        checked = Settings.shared.getHomeSectionOrderList().isNotEmpty(),
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                Settings.shared.setHomeSectionOrderList(
                                    HomeState.homePageData.sections.indices
                                        .toList(),
                                )
                            } else {
                                Settings.shared.setHomeSectionOrderList(emptyList())
                            }
                        },
                        colorScheme = colorScheme,
                    )

                    if (Settings.shared.getHomeSectionOrderList().isNotEmpty()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Drag to reorder sections",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            HomeSectionOrderList(colorScheme)
                        }
                    }
                }

                var showTopListDialog by remember { mutableStateOf(false) }
                SettingsActionRow(
                    title = "Top list length",
                    subtitle = "${Settings.shared.topListLength.toInt()} items",
                    colorScheme = colorScheme,
                    onClick = { showTopListDialog = true },
                )
                if (showTopListDialog) {
                    TopListLengthDialog(
                        onDismiss = { showTopListDialog = false },
                        onSelect = {
                            Settings.shared.topListLength = it
                            showTopListDialog = false
                        },
                        current = Settings.shared.topListLength,
                        colorScheme = colorScheme,
                    )
                }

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

                var quickPicksExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "Quick picks",
                    subtitle =
                        Settings.shared.quickPicksMode
                            .replace("_", " ")
                            .lowercase()
                            .replaceFirstChar { it.uppercase() },
                    colorScheme = colorScheme,
                    expanded = quickPicksExpanded,
                    onToggle = { quickPicksExpanded = !quickPicksExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp).semantics { selectableGroup() },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val options =
                            listOf(
                                "QUICK_PICKS" to "Quick Picks",
                                "LAST_LISTEN" to "Last Listen",
                            )
                        options.forEach { (code, name) ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .selectable(
                                            selected = Settings.shared.quickPicksMode == code,
                                            role = Role.RadioButton,
                                            onClick = {
                                                Settings.shared.quickPicksMode = code
                                                quickPicksExpanded = false
                                            },
                                        ).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = Settings.shared.quickPicksMode == code,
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
    }
}

@Composable
fun HomeSectionOrderList(colorScheme: ColorScheme) {
    val sections = HomeState.homePageData.sections
    val currentOrder = Settings.shared.getHomeSectionOrderList()

    if (sections.isEmpty() || currentOrder.isEmpty()) return

    val listState = rememberLazyListState()
    val reorderableState =
        rememberReorderableLazyListState(listState) { from, to ->
            Settings.shared.setHomeSectionOrderList(currentOrder.toMutableList().apply { add(to.index, removeAt(from.index)) })
        }

    LazyColumn(
        state = listState,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = 336.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(currentOrder, key = { it }) { sectionIndex ->
            val section = sections.getOrNull(sectionIndex)
            if (section != null) {
                val orderIndex = currentOrder.indexOf(sectionIndex)

                fun moveSection(toIndex: Int) {
                    Settings.shared.setHomeSectionOrderList(
                        currentOrder.toMutableList().apply { add(toIndex, removeAt(orderIndex)) },
                    )
                }
                ReorderableItem(reorderableState, key = sectionIndex) { isDragging ->
                    val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp, tween(200))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        shadowElevation = elevation,
                        color = if (isDragging) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        customActions =
                                            buildList {
                                                if (orderIndex >
                                                    0
                                                ) {
                                                    add(
                                                        CustomAccessibilityAction("Move up") {
                                                            moveSection(orderIndex - 1)
                                                            true
                                                        },
                                                    )
                                                }
                                                if (orderIndex <
                                                    currentOrder.lastIndex
                                                ) {
                                                    add(
                                                        CustomAccessibilityAction("Move down") {
                                                            moveSection(orderIndex + 1)
                                                            ; true
                                                        },
                                                    )
                                                }
                                            }
                                    }.onPreviewKeyEvent { event ->
                                        if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                                        when {
                                            event.key == Key.DirectionUp && orderIndex > 0 -> {
                                                moveSection(orderIndex - 1)
                                                true
                                            }

                                            event.key == Key.DirectionDown && orderIndex < currentOrder.lastIndex -> {
                                                moveSection(orderIndex + 1)
                                                true
                                            }

                                            else -> {
                                                false
                                            }
                                        }
                                    }.focusable()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                MetrolistIcons.Default.DragIndicator,
                                contentDescription = "Drag to reorder",
                                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp).draggableHandle(),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    section.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                section.subtitle?.let { subtitle ->
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    "${section.items.size} items",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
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
