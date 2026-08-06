package com.metrolist.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.R
import com.metrolist.android.ui.component.rememberSettingsIconTones
import com.metrolist.shared.settings.catalog.MetrolistSettingsCatalog
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.ui.theme.ComponentShapes
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

internal enum class SettingsSearchDestination {
    Appearance,
    Fonts,
    PlayerStyle,
    PlayerArtwork,
    MiniPlayerStyle,
    AndroidAuto,
    PlayerAudio,
    ContentFilters,
    Lyrics,
    LyricsSource,
    LyricsAiTranslation,
    LyricsRomanization,
    Privacy,
    HiddenPlaylists,
    BlockedSongs,
    BlockedArtists,
    Storage,
    BackupRestore,
    Updates,
    About,
    Integrations,
    Discord,
    LastFm,
    ListenTogether,
    OpenSupportedLinks,
}

internal data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val description: String? = null,
    val screen: String,
    val section: String? = null,
    val keywords: String = "",
    val icon: ImageVector = MetrolistIcons.Outlined.Settings,
    val toneName: String = "neutral",
    val destination: SettingsSearchDestination,
) {
    val titleKey = title.toSettingsSearchKey()
    private val descriptionKey = description.orEmpty().toSettingsSearchKey()
    private val screenKey = screen.toSettingsSearchKey()
    private val sectionKey = section.orEmpty().toSettingsSearchKey()
    private val keywordsKey = keywords.toSettingsSearchKey()
    val searchKey = listOf(titleKey, descriptionKey, screenKey, sectionKey, keywordsKey).joinToString(" ")
    private val searchWords = searchKey.split(' ').filter { it.length > 1 }.distinct()

    fun matches(tokens: List<String>): Boolean = tokens.all { token -> matchesToken(token) }

    private fun matchesToken(token: String): Boolean =
        searchKey.contains(token) ||
            token.length >= 3 && searchWords.any { word -> token.isTypoMatchFor(word) }

    fun score(
        query: String,
        tokens: List<String>,
    ): Int {
        var score = 0
        if (titleKey == query) score += 1_000
        if (titleKey.startsWith(query)) score += 650
        if (titleKey.contains(query)) score += 450
        if (screenKey == query) score += 220
        if (screenKey.startsWith(query)) score += 180
        if (sectionKey.startsWith(query)) score += 160
        if (descriptionKey.contains(query)) score += 80
        if (keywordsKey.contains(query)) score += 70

        tokens.forEach { token ->
            score +=
                when {
                    titleKey.startsWith(token) -> 90
                    titleKey.contains(token) -> 70
                    keywordsKey.contains(token) -> 45
                    sectionKey.contains(token) -> 30
                    screenKey.contains(token) -> 25
                    descriptionKey.contains(token) -> 15
                    searchWords.any { word -> token.isTypoMatchFor(word) } -> 8
                    else -> 0
                }
        }
        return score
    }
}

internal data class SettingsSearchHighlightTarget(
    val id: String,
    val titleKey: String,
    val descriptionKey: String,
)

internal object SettingsSearchHighlightState {
    var target by mutableStateOf<SettingsSearchHighlightTarget?>(null)
        private set

    fun highlight(entry: SettingsSearchEntry) {
        target =
            if (entry.shouldHighlightOnOpen) {
                SettingsSearchHighlightTarget(
                    id = entry.id,
                    titleKey = entry.titleKey,
                    descriptionKey = entry.description.orEmpty().toSettingsSearchKey(),
                )
            } else {
                null
            }
    }

    fun clearIf(target: SettingsSearchHighlightTarget) {
        if (this.target == target) this.target = null
    }

    fun matches(
        title: String,
        description: String?,
    ): Boolean {
        val currentTarget = target ?: return false
        if (title.toSettingsSearchKey() != currentTarget.titleKey) return false
        if (currentTarget.descriptionKey.isBlank()) return true

        val descriptionKey = description.orEmpty().toSettingsSearchKey()
        if (descriptionKey.isBlank()) return false
        return descriptionKey == currentTarget.descriptionKey ||
            descriptionKey.contains(currentTarget.descriptionKey) ||
            currentTarget.descriptionKey.contains(descriptionKey)
    }
}

private val SettingsSearchPageEntryIds =
    setOf(
        "root-appearance",
        "root-android-auto",
        "root-player",
        "root-content",
        "root-lyrics",
        "root-privacy",
        "root-storage",
        "root-backup",
        "root-integrations",
        "root-updates",
        "root-about",
        "appearance-fonts",
        "appearance-player-style",
        "lyrics-source",
        "lyrics-ai",
        "lyrics-romanization",
        "privacy-hidden-playlists",
        "privacy-blocked-songs",
        "privacy-blocked-artists",
        "integration-discord",
        "integration-lastfm",
        "integration-listen-together",
    )

private val SettingsSearchNonHighlightDestinations =
    setOf(
        SettingsSearchDestination.OpenSupportedLinks,
    )

private val SettingsSearchEntry.shouldHighlightOnOpen: Boolean
    get() = id !in SettingsSearchPageEntryIds && destination !in SettingsSearchNonHighlightDestinations

private val SearchDiacriticRegex = "\\p{Mn}+".toRegex()
private val SearchWhitespaceRegex = "\\s+".toRegex()

private fun String.toSettingsSearchKey(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFD)
        .replace(SearchDiacriticRegex, "")
        .lowercase(Locale.ROOT)
        .replace(SearchWhitespaceRegex, " ")
        .trim()

private fun String.isTypoMatchFor(candidate: String): Boolean {
    if (candidate.length < 3 || abs(length - candidate.length) > fuzzyDistanceFor(length)) return false
    if (first() != candidate.first() && length <= 4) return false
    return isWithinEditDistance(candidate, fuzzyDistanceFor(length))
}

private fun fuzzyDistanceFor(length: Int): Int =
    when {
        length <= 4 -> 1
        length <= 8 -> 2
        else -> 3
    }

private fun String.isWithinEditDistance(
    candidate: String,
    maxDistance: Int,
): Boolean {
    if (this == candidate) return true
    if (abs(length - candidate.length) > maxDistance) return false

    var queryIndex = 0
    var candidateIndex = 0
    var edits = 0
    while (queryIndex < length && candidateIndex < candidate.length) {
        if (this[queryIndex] == candidate[candidateIndex]) {
            queryIndex++
            candidateIndex++
            continue
        }

        edits++
        if (edits > maxDistance) return false

        when {
            length > candidate.length -> {
                queryIndex++
            }

            length < candidate.length -> {
                candidateIndex++
            }

            queryIndex + 1 < length &&
                candidateIndex + 1 < candidate.length &&
                this[queryIndex] == candidate[candidateIndex + 1] &&
                this[queryIndex + 1] == candidate[candidateIndex] -> {
                queryIndex += 2
                candidateIndex += 2
            }

            else -> {
                queryIndex++
                candidateIndex++
            }
        }
    }

    return edits + (length - queryIndex).coerceAtLeast(candidate.length - candidateIndex) <= maxDistance
}

internal fun List<SettingsSearchEntry>.searchSettings(query: String): List<SettingsSearchEntry> {
    val normalizedQuery = query.toSettingsSearchKey()
    if (normalizedQuery.isBlank()) return emptyList()

    val tokens = normalizedQuery.split(' ').filter { it.isNotBlank() }
    return asSequence()
        .filter { entry -> entry.matches(tokens) }
        .sortedWith(
            compareByDescending<SettingsSearchEntry> { it.score(normalizedQuery, tokens) }
                .thenBy { it.screen }
                .thenBy { it.section.orEmpty() }
                .thenBy { it.title },
        ).take(64)
        .toList()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)

    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { text ->
                if (text != latestQuery) {
                    latestOnQueryChange(text)
                }
            }
    }

    val searchBarColors =
        SearchBarDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )

    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                state = textFieldState,
                onSearch = {},
                expanded = true,
                onExpandedChange = {},
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = stringResource(R.string.settings_search_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = MetrolistIcons.Default.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = onClear) {
                            Icon(
                                imageVector = MetrolistIcons.Default.Clear,
                                contentDescription = stringResource(R.string.clear_search_history),
                            )
                        }
                    }
                },
                colors = searchBarColors.inputFieldColors,
            )
        },
        expanded = false,
        onExpandedChange = {},
        modifier = modifier.fillMaxWidth(),
        colors = searchBarColors,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        windowInsets = WindowInsets(0),
        content = {},
    )
}

@Composable
internal fun SettingsSearchResults(
    query: String,
    results: List<SettingsSearchEntry>,
    onEntryClick: (SettingsSearchEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_search_results),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp, top = 8.dp, start = 16.dp, end = 32.dp),
        )

        if (results.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_search_no_results),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_search_no_results_desc, query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            results.forEachIndexed { index, result ->
                SettingsSearchResultRow(
                    entry = result,
                    isFirst = index == 0,
                    isLast = index == results.lastIndex,
                    onClick = { onEntryClick(result) },
                )
            }
        }
    }
}

@Composable
private fun SettingsSearchResultRow(
    entry: SettingsSearchEntry,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) ComponentShapes.SearchExteriorCornerRadius else ComponentShapes.SearchItemCornerRadius,
            topEnd = if (isFirst) ComponentShapes.SearchExteriorCornerRadius else ComponentShapes.SearchItemCornerRadius,
            bottomStart = if (isLast) ComponentShapes.SearchExteriorCornerRadius else ComponentShapes.SearchItemCornerRadius,
            bottomEnd = if (isLast) ComponentShapes.SearchExteriorCornerRadius else ComponentShapes.SearchItemCornerRadius,
        )
    val showIconContainer = LocalShowIconContainer.current
    val iconTones = rememberSettingsIconTones()
    val (iconTint, iconContainerColor) = iconTones[entry.toneName] ?: iconTones.getValue("neutral")
    val path =
        remember(entry.screen, entry.section) {
            listOfNotNull(entry.screen, entry.section).distinct().joinToString(" / ")
        }

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showIconContainer) {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(iconContainerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                entry.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun rememberSettingsSearchEntries(hasAndroidAuto: Boolean): List<SettingsSearchEntry> {
    val settings = stringResource(R.string.settings)
    val interfaceSection = stringResource(R.string.settings_interface)
    val playbackSection = stringResource(R.string.settings_playback)
    val privacySection = stringResource(R.string.settings_privacy_security)
    val storageSection = stringResource(R.string.settings_storage_data)
    val appSection = stringResource(R.string.settings_application_about)
    val appearance = stringResource(R.string.appearance_title)
    val player = stringResource(R.string.player_settings_title)
    val playerAudio = stringResource(R.string.player_settings_title)
    val content = stringResource(R.string.settings_content_title)
    val lyrics = stringResource(R.string.lyrics_settings_title)
    val privacy = stringResource(R.string.privacy_settings_title)
    val storage = stringResource(R.string.storage)
    val backupRestore = stringResource(R.string.backup_restore_title)
    val integrations = stringResource(R.string.integrations)
    val discord = stringResource(R.string.brand_discord)
    val lastFm = stringResource(R.string.brand_lastfm)
    val listenTogether = stringResource(R.string.listen_together)
    val androidAuto = stringResource(R.string.android_auto_title)
    val updates = stringResource(R.string.updates_title)
    val about = stringResource(R.string.settings_about_title)

    fun entry(
        id: String,
        title: String,
        destination: SettingsSearchDestination,
        screen: String,
        section: String? = null,
        description: String? = null,
        keywords: String = "",
        icon: ImageVector = MetrolistIcons.Outlined.Settings,
        toneName: String = "neutral",
    ) = SettingsSearchEntry(
        id = id,
        title = title,
        description = description,
        screen = screen,
        section = section,
        keywords = keywords,
        icon = icon,
        toneName = toneName,
        destination = destination,
    )

    return buildList {
        // Keep search metadata sourced from the same registration rendered by ContentFiltersScreen.
        MetrolistSettingsCatalog.content.visible().forEach { result ->
            add(
                entry(
                    id = "catalog-${result.setting.id}",
                    title =
                        stringResource(
                            if (result.setting.id ==
                                "showArtistSubscriberCount"
                            ) {
                                R.string.show_subscriber_count
                            } else {
                                R.string.show_monthly_listeners
                            },
                        ),
                    destination = SettingsSearchDestination.ContentFilters,
                    screen = content,
                    section = stringResource(R.string.content_filters_artist_display),
                    description =
                        stringResource(
                            if (result.setting.id ==
                                "showArtistSubscriberCount"
                            ) {
                                R.string.show_subscriber_count_desc
                            } else {
                                R.string.show_monthly_listeners_desc
                            },
                        ),
                    keywords = result.setting.keywords.joinToString(" "),
                    icon = MetrolistIcons.Outlined.Language,
                    toneName = "rose",
                ),
            )
        }
        add(
            entry(
                "root-appearance",
                appearance,
                SettingsSearchDestination.Appearance,
                settings,
                interfaceSection,
                stringResource(R.string.settings_appearance_description),
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        if (hasAndroidAuto) {
            add(
                entry(
                    "root-android-auto",
                    androidAuto,
                    SettingsSearchDestination.AndroidAuto,
                    settings,
                    interfaceSection,
                    stringResource(R.string.settings_android_auto_description),
                    icon = MetrolistIcons.Outlined.PlayArrow,
                    toneName = "orange",
                ),
            )
        }
        add(
            entry(
                "root-player",
                playerAudio,
                SettingsSearchDestination.PlayerAudio,
                settings,
                playbackSection,
                stringResource(R.string.settings_player_audio_description),
                keywords = "audio crossfade queue playback",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "root-content",
                content,
                SettingsSearchDestination.ContentFilters,
                settings,
                playbackSection,
                stringResource(R.string.settings_content_description),
                keywords = "language feed discovery filters artist display",
                icon = MetrolistIcons.Outlined.Language,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "root-lyrics",
                lyrics,
                SettingsSearchDestination.Lyrics,
                settings,
                playbackSection,
                stringResource(R.string.settings_lyrics_description),
                keywords = "lyrics translation romanization source providers",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "root-privacy",
                privacy,
                SettingsSearchDestination.Privacy,
                settings,
                privacySection,
                stringResource(R.string.settings_privacy_description),
                keywords = "history screenshots hidden playlists disliked songs blocked artists",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "root-storage",
                storage,
                SettingsSearchDestination.Storage,
                settings,
                storageSection,
                stringResource(R.string.settings_storage_description),
                keywords = "cache downloads data",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "root-backup",
                backupRestore,
                SettingsSearchDestination.BackupRestore,
                settings,
                storageSection,
                stringResource(R.string.settings_backup_restore_description),
                keywords = "backup restore import export spotify csv youtube",
                icon = MetrolistIcons.Outlined.SettingsBackupRestore,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "root-integrations",
                integrations,
                SettingsSearchDestination.Integrations,
                settings,
                appSection,
                stringResource(R.string.settings_integrations_description),
                keywords = "scrobble rich presence room friends",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "blue",
            ),
        )
        add(
            entry(
                "root-open-links",
                stringResource(R.string.settings_open_supported_links_title),
                SettingsSearchDestination.OpenSupportedLinks,
                settings,
                appSection,
                stringResource(R.string.settings_open_supported_links_description),
                keywords = "android app info defaults links",
                icon = MetrolistIcons.Outlined.AddLink,
                toneName = "blue",
            ),
        )
        add(
            entry(
                "root-updates",
                updates,
                SettingsSearchDestination.Updates,
                settings,
                appSection,
                stringResource(R.string.updates_no_updates),
                keywords = "version check update",
                icon = MetrolistIcons.Outlined.Update,
                toneName = "neutral",
            ),
        )
        add(
            entry(
                "root-about",
                about,
                SettingsSearchDestination.About,
                settings,
                appSection,
                keywords = "app version credits contributors license github",
                icon = MetrolistIcons.Outlined.Info,
                toneName = "neutral",
            ),
        )

        add(
            entry(
                "appearance-fonts",
                stringResource(R.string.fonts),
                SettingsSearchDestination.Fonts,
                appearance,
                stringResource(R.string.appearance_theme),
                stringResource(R.string.app_font_picker_desc),
                keywords = "font typography ttf otf google sans lato roboto comic neue",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-dynamic-theme",
                stringResource(R.string.material_you),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_theme),
                stringResource(R.string.material_you_description),
                keywords = "dynamic color wallpaper monet material you theme",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-song-artwork-colors",
                stringResource(R.string.song_artwork_colors),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_theme),
                stringResource(R.string.song_artwork_colors_description),
                keywords = "dynamic color album cover palette song",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-palette-style",
                stringResource(R.string.theme_palette_style),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_theme),
                keywords = "tonal spot vibrant expressive rainbow fruit salad monochrome neutral",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-app-icon",
                stringResource(R.string.appearance_app_icon),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_app_icon_credit),
                keywords = "launcher icon alternate arctic lavender metromallow pride static zenith kaye",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-app-font",
                stringResource(R.string.app_font_choose),
                SettingsSearchDestination.Fonts,
                appearance,
                stringResource(R.string.fonts),
                stringResource(R.string.app_font_picker_desc),
                keywords = "font typography ttf otf google sans inter lato roboto comic maple mono",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-player-style",
                stringResource(R.string.appearance_player_style),
                SettingsSearchDestination.PlayerStyle,
                appearance,
                stringResource(R.string.appearance_player),
                stringResource(R.string.appearance_player_style_description),
                keywords = "cover background slider button",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-swipe-track",
                stringResource(R.string.appearance_enable_swipe_to_change_track),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_player),
                keywords = "gesture mini player next previous",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-swipe-sensitivity",
                stringResource(R.string.appearance_mini_player_swipe_sensitivity),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_player),
                keywords = "gesture sensitivity",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-default-tab",
                stringResource(R.string.appearance_default_open_tab),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.navigation),
                keywords = "home songs artists albums playlists startup",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-slim-nav",
                stringResource(R.string.appearance_slim_bottom_nav),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.navigation),
                stringResource(R.string.appearance_slim_bottom_nav_description),
                keywords = "navigation bar labels bottom",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-voice-search",
                stringResource(R.string.voice_search),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.navigation),
                stringResource(R.string.voice_search_setting_desc),
                keywords = "voice microphone recognize recognition search long press",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-swipe-song",
                stringResource(R.string.appearance_swipe_song_gesture),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.song_gestures),
                stringResource(R.string.appearance_swipe_song_gesture_description),
                keywords = "queue play next gesture",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-swipe-playlists",
                stringResource(R.string.appearance_swipe_song_gesture_playlists),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.song_gestures),
                stringResource(R.string.appearance_swipe_song_gesture_playlists_description),
                keywords = "remove playlist gesture",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-haptic",
                stringResource(R.string.appearance_enable_haptic_feedback),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_misc),
                stringResource(R.string.appearance_enable_haptic_feedback_description),
                keywords = "vibration touch",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-liked-playlist",
                stringResource(R.string.appearance_show_liked_playlist),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_auto_playlists),
                keywords = "auto playlist liked music",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-downloaded-playlist",
                stringResource(R.string.appearance_show_downloaded_playlist),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_auto_playlists),
                keywords = "auto playlist downloads",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-top-playlist",
                stringResource(R.string.appearance_show_top_playlist),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_auto_playlists),
                keywords = "auto playlist top songs stats",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-uploaded-playlist",
                stringResource(R.string.appearance_show_uploaded_playlist),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_auto_playlists),
                keywords = "auto playlist uploads",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "appearance-cached-playlist",
                stringResource(R.string.appearance_show_cached_playlist),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_auto_playlists),
                keywords = "auto playlist cache offline",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )

        add(
            entry(
                "appearance-theme-mode",
                stringResource(R.string.theme_mode),
                SettingsSearchDestination.Appearance,
                appearance,
                stringResource(R.string.appearance_theme),
                keywords = "auto light dark pure black theme",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )

        add(
            entry(
                "player-style-thumbnail",
                stringResource(R.string.player_thumbnail_style),
                SettingsSearchDestination.PlayerStyle,
                stringResource(R.string.appearance_player_style),
                null,
                keywords = "compact rounded full screen artwork cover",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-background",
                stringResource(R.string.player_background_style),
                SettingsSearchDestination.PlayerStyle,
                stringResource(R.string.appearance_player_style),
                null,
                keywords = "blurred artwork solid color gradient animated gradient background",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-mini-player",
                stringResource(R.string.appearance_mini_player),
                SettingsSearchDestination.MiniPlayerStyle,
                stringResource(R.string.appearance_mini_player),
                null,
                keywords = "default blurred artwork solid black mini player",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-slider",
                stringResource(R.string.slider_style),
                SettingsSearchDestination.PlayerStyle,
                stringResource(R.string.appearance_player_style),
                null,
                keywords = "slider linear wavy squiggly progress",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-type",
                stringResource(R.string.player_type),
                SettingsSearchDestination.PlayerStyle,
                stringResource(R.string.appearance_player_style),
                stringResource(R.string.layout),
                keywords = "modern vintage player layout",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-immersive",
                stringResource(R.string.immersive_player),
                SettingsSearchDestination.PlayerStyle,
                stringResource(R.string.appearance_player_style),
                stringResource(R.string.layout),
                stringResource(R.string.immersive_player_description),
                keywords = "fullscreen status navigation system bars",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-play-button",
                stringResource(R.string.use_rounded_rect_play_button),
                SettingsSearchDestination.PlayerStyle,
                stringResource(R.string.appearance_player_style),
                null,
                keywords = "button play rounded rectangle",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-apple-artwork",
                stringResource(R.string.apple_music_artwork_title),
                SettingsSearchDestination.PlayerArtwork,
                stringResource(R.string.artwork),
                stringResource(R.string.artwork),
                stringResource(R.string.apple_music_artwork_description),
                keywords = "high resolution artwork cover",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-animated-artwork",
                stringResource(R.string.enable_animated_covers),
                SettingsSearchDestination.PlayerArtwork,
                stringResource(R.string.artwork),
                stringResource(R.string.artwork_sources),
                stringResource(R.string.enable_animated_covers_desc),
                keywords = "motion animated apple music cover video",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "player-style-animated-artwork-quality",
                stringResource(R.string.animated_cover_resolution),
                SettingsSearchDestination.PlayerArtwork,
                stringResource(R.string.artwork),
                stringResource(R.string.artwork_sources),
                keywords = "quality resolution 360 720 1080 original storage data",
                icon = MetrolistIcons.Outlined.Palette,
                toneName = "orange",
            ),
        )

        if (hasAndroidAuto) {
            add(
                entry(
                    "android-auto-pinned-playlists",
                    stringResource(R.string.android_auto_pinned_playlists),
                    SettingsSearchDestination.AndroidAuto,
                    androidAuto,
                    description = stringResource(R.string.android_auto_pinned_playlists_desc),
                    keywords = "car auto driving playlist shortcut speed dial",
                    icon = MetrolistIcons.Outlined.PlayArrow,
                    toneName = "orange",
                ),
            )
            add(
                entry(
                    "android-auto-playback-mode",
                    stringResource(R.string.android_auto_pinned_playlist_mode),
                    SettingsSearchDestination.AndroidAuto,
                    androidAuto,
                    description = stringResource(R.string.android_auto_pinned_playlist_mode_desc),
                    keywords = "car playlist shuffle order",
                    icon = MetrolistIcons.Outlined.PlayArrow,
                    toneName = "orange",
                ),
            )
        }

        add(
            entry(
                "player-audio-quality",
                stringResource(R.string.audio_quality),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                keywords = "auto high low quality stream audio",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-audio-normalization",
                stringResource(R.string.audio_normalization),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                keywords = "volume normalize loudness",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-seek-duration",
                stringResource(R.string.seek_duration),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                stringResource(R.string.seek_duration_description),
                keywords = "seek seconds rewind forward arrow keys",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-skip-silence",
                stringResource(R.string.skip_silence),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                stringResource(R.string.skip_silence_desc),
                keywords = "silence trim",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-skip-silence-instant",
                stringResource(R.string.skip_silence_instant),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                stringResource(R.string.skip_silence_instant_desc),
                keywords = "silence instant",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-auto-skip-error",
                stringResource(R.string.auto_skip_next_on_error),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                stringResource(R.string.auto_skip_next_on_error_desc),
                keywords = "error skip next playback",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-google-cast",
                stringResource(R.string.google_cast),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_category),
                stringResource(R.string.google_cast_description),
                keywords = "chromecast cast",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-crossfade",
                stringResource(R.string.crossfade),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.crossfade),
                stringResource(R.string.crossfade_desc),
                keywords = "fade overlap songs beta",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-crossfade-gapless",
                stringResource(R.string.crossfade_gapless),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.crossfade),
                stringResource(R.string.crossfade_gapless_desc),
                keywords = "gapless fade overlap",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-crossfade-duration",
                stringResource(R.string.crossfade_duration),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.crossfade),
                keywords = "seconds fade duration",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-persistent-queue",
                stringResource(R.string.persistent_queue),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.persistent_queue_desc),
                keywords = "restore last queue startup",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-prompt-continue",
                stringResource(R.string.prompt_continue_playback),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.prompt_continue_playback_desc),
                keywords = "resume continue startup ask prompt",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-persistent-shuffle",
                stringResource(R.string.persistent_shuffle_title),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.persistent_shuffle_desc),
                keywords = "shuffle across queues",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-auto-load-more",
                stringResource(R.string.auto_load_more),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.auto_load_more_desc),
                keywords = "queue end recommendations",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-disable-load-more-repeat",
                stringResource(R.string.disable_load_more_when_repeat_all),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.disable_load_more_when_repeat_all_desc),
                keywords = "repeat all queue",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-remember-shuffle-repeat",
                stringResource(R.string.remember_shuffle_and_repeat),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.remember_shuffle_and_repeat_desc),
                keywords = "repeat shuffle mode",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-shuffle-playlist-first",
                stringResource(R.string.shuffle_playlist_first),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.shuffle_playlist_first_desc),
                keywords = "shuffle playlist",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-prevent-duplicates",
                stringResource(R.string.prevent_duplicate_tracks_in_queue),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.prevent_duplicate_tracks_in_queue_desc),
                keywords = "duplicates queue",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-auto-download-like",
                stringResource(R.string.auto_download_on_like),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                stringResource(R.string.auto_download_on_like_desc),
                keywords = "downloads liked songs offline",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-stop-task-clear",
                stringResource(R.string.stop_music_on_task_clear),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                keywords = "recents task swipe away",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-pause-muted",
                stringResource(R.string.pause_music_when_media_is_muted),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                keywords = "mute pause audio",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-resume-bluetooth",
                stringResource(R.string.resume_on_bluetooth_connect),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                keywords = "bluetooth connect resume",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "player-keep-screen-on",
                stringResource(R.string.keep_screen_on_when_player_is_expanded),
                SettingsSearchDestination.PlayerAudio,
                player,
                stringResource(R.string.player_settings_queue_section),
                keywords = "display awake expanded player",
                icon = MetrolistIcons.Outlined.PlayArrow,
                toneName = "rose",
            ),
        )

        add(
            entry(
                "content-hide-explicit",
                stringResource(R.string.hide_explicit),
                SettingsSearchDestination.ContentFilters,
                content,
                stringResource(R.string.content_filters_filtering),
                stringResource(R.string.hide_explicit_desc),
                keywords = "explicit clean songs filter",
                icon = MetrolistIcons.Outlined.Language,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "content-explicit-only",
                stringResource(R.string.explicit_only),
                SettingsSearchDestination.ContentFilters,
                content,
                stringResource(R.string.content_filters_filtering),
                stringResource(R.string.explicit_only_desc),
                keywords = "explicit only clean songs filter",
                icon = MetrolistIcons.Outlined.Language,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "content-hide-short-songs",
                stringResource(R.string.hide_short_songs),
                SettingsSearchDestination.ContentFilters,
                content,
                stringResource(R.string.content_filters_filtering),
                stringResource(R.string.hide_short_songs_desc),
                keywords = "shorts previews duration threshold seconds",
                icon = MetrolistIcons.Outlined.Language,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "content-hide-video",
                stringResource(R.string.hide_video_songs),
                SettingsSearchDestination.ContentFilters,
                content,
                stringResource(R.string.content_filters_filtering),
                stringResource(R.string.hide_video_songs_desc),
                keywords = "videos search playlists",
                icon = MetrolistIcons.Outlined.Language,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "content-hide-podcasts",
                stringResource(R.string.hide_podcasts),
                SettingsSearchDestination.ContentFilters,
                content,
                stringResource(R.string.content_filters_filtering),
                stringResource(R.string.hide_podcasts_desc),
                keywords = "podcasts episodes search browsing",
                icon = MetrolistIcons.Outlined.Language,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-position-left",
                stringResource(R.string.lyrics_text_position_left),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_alignment),
                keywords = "lyrics alignment position left center right",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-position-center",
                stringResource(R.string.lyrics_text_position_center),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_alignment),
                keywords = "lyrics alignment position left center right",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-position-right",
                stringResource(R.string.lyrics_text_position_right),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_alignment),
                keywords = "lyrics alignment position left center right",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-agent-positioning",
                stringResource(R.string.lyrics_respect_agent_positioning),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_alignment),
                stringResource(R.string.lyrics_respect_agent_positioning_desc),
                keywords = "background vocals agent",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-tap-seek",
                stringResource(R.string.lyrics_change_on_tap),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_behavior),
                stringResource(R.string.lyrics_change_on_tap_desc),
                keywords = "tap seek line",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-auto-scroll",
                stringResource(R.string.lyrics_auto_scroll),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_behavior),
                stringResource(R.string.lyrics_auto_scroll_desc),
                keywords = "synced scroll playback",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-hide-status",
                stringResource(R.string.lyrics_hide_status_bar_fullscreen),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_behavior),
                stringResource(R.string.lyrics_hide_status_bar_fullscreen_desc),
                keywords = "fullscreen status bar",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-animation",
                stringResource(R.string.lyrics_animation_style),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_display),
                keywords = "apple expressive simple none animation",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-text-size",
                stringResource(R.string.lyrics_text_size),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_display),
                keywords = "font size",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-line-spacing",
                stringResource(R.string.lyrics_line_spacing),
                SettingsSearchDestination.Lyrics,
                lyrics,
                stringResource(R.string.lyrics_display),
                keywords = "spacing line height",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-source",
                stringResource(R.string.lyrics_source_preference),
                SettingsSearchDestination.LyricsSource,
                lyrics,
                stringResource(R.string.lyrics_section_more),
                stringResource(R.string.lyrics_upstream_providers_desc),
                keywords = "lyrics providers sources betterlyrics lrclib kugou paxsenix lyricsplus youtube subtitles",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai",
                stringResource(R.string.settings_ai_lyrics_translation),
                SettingsSearchDestination.LyricsAiTranslation,
                lyrics,
                stringResource(R.string.lyrics_section_more),
                keywords = "ai translation openai openrouter gemini deepl model prompt target language",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-romanization",
                stringResource(R.string.lyrics_romanize_title),
                SettingsSearchDestination.LyricsRomanization,
                lyrics,
                stringResource(R.string.lyrics_section_more),
                keywords = "romanize romaji pinyin cyrillic transliteration",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )

        add(
            entry(
                "lyrics-source-providers",
                stringResource(R.string.lyrics_upstream_providers),
                SettingsSearchDestination.LyricsSource,
                stringResource(R.string.lyrics_source_preference),
                description = stringResource(R.string.lyrics_upstream_providers_desc),
                keywords = "drag reorder priority enable disable betterlyrics lrclib kugou paxsenix lyricsplus",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-enable",
                stringResource(R.string.ai_translation_enable),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_runtime),
                stringResource(R.string.ai_translation_enable_description),
                keywords = "translate lyrics ai",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-trigger",
                stringResource(R.string.ai_translation_trigger),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_runtime),
                keywords = "automatic manual detect language",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-mode",
                stringResource(R.string.ai_translation_mode),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_runtime),
                keywords = "literal transcribed romanized",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-target-language",
                stringResource(R.string.ai_target_language),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_runtime),
                keywords = "english spanish french german japanese korean chinese",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-provider",
                stringResource(R.string.ai_provider),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_provider),
                keywords = "openrouter openai anthropic gemini perplexity mistral xai deepl custom",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-api-key",
                stringResource(R.string.ai_api_key),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_provider),
                keywords = "deepl api key token secret",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-base-url",
                stringResource(R.string.ai_base_url),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_provider),
                keywords = "endpoint openai compatible url",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-model",
                stringResource(R.string.ai_model),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_provider),
                keywords = "recommended model detector cheap language",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-ai-system-prompt",
                stringResource(R.string.ai_system_prompt),
                SettingsSearchDestination.LyricsAiTranslation,
                stringResource(R.string.settings_ai_lyrics_translation),
                stringResource(R.string.ai_prompt),
                stringResource(R.string.ai_prompt_line_count_description),
                keywords = "prompt json translation",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-romanize-enable",
                stringResource(R.string.lyrics_romanization_enable),
                SettingsSearchDestination.LyricsRomanization,
                stringResource(R.string.lyrics_romanize_title),
                stringResource(R.string.lyrics_romanization_display),
                stringResource(R.string.lyrics_romanization_enable_description),
                keywords = "romaji pinyin transliteration",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-romanize-main",
                stringResource(R.string.lyrics_romanize_as_main),
                SettingsSearchDestination.LyricsRomanization,
                stringResource(R.string.lyrics_romanize_title),
                stringResource(R.string.lyrics_romanization_display),
                stringResource(R.string.lyrics_romanization_as_main_short_description),
                keywords = "main line original",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-romanize-cyrillic",
                stringResource(R.string.lyrics_romanization_detect_cyrillic_per_line),
                SettingsSearchDestination.LyricsRomanization,
                stringResource(R.string.lyrics_romanize_title),
                stringResource(R.string.lyrics_romanization_display),
                stringResource(R.string.lyrics_romanization_detect_cyrillic_per_line_description),
                keywords = "russian ukrainian serbian bulgarian",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lyrics-romanize-languages",
                stringResource(R.string.languages),
                SettingsSearchDestination.LyricsRomanization,
                stringResource(R.string.lyrics_romanize_title),
                stringResource(R.string.languages),
                stringResource(R.string.lyrics_romanization_languages_description),
                keywords = "japanese korean chinese hindi punjabi russian ukrainian serbian bulgarian",
                icon = MetrolistIcons.Outlined.Lyrics,
                toneName = "rose",
            ),
        )

        add(
            entry(
                "privacy-pause-listen",
                stringResource(R.string.pause_listen_history),
                SettingsSearchDestination.Privacy,
                privacy,
                stringResource(R.string.privacy_history),
                keywords = "history listening",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-queue-youtube",
                stringResource(R.string.queue_youtube_history_when_offline),
                SettingsSearchDestination.Privacy,
                privacy,
                stringResource(R.string.privacy_history),
                stringResource(R.string.queue_youtube_history_when_offline_desc),
                keywords = "offline sync retry youtube music history",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-history-duration",
                stringResource(R.string.history_duration),
                SettingsSearchDestination.Privacy,
                privacy,
                stringResource(R.string.privacy_history),
                stringResource(R.string.history_duration_desc),
                keywords = "minimum playback seconds scrobble save",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-pause-search",
                stringResource(R.string.pause_search_history),
                SettingsSearchDestination.Privacy,
                privacy,
                stringResource(R.string.privacy_history),
                keywords = "search history",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-block-screenshots",
                stringResource(R.string.block_screenshots),
                SettingsSearchDestination.Privacy,
                privacy,
                stringResource(R.string.privacy_history),
                stringResource(R.string.block_screenshots_desc),
                keywords = "screen recording recents secure",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-hidden-playlists",
                stringResource(R.string.hidden_playlists),
                SettingsSearchDestination.HiddenPlaylists,
                privacy,
                stringResource(R.string.privacy_history),
                stringResource(R.string.hidden_playlists_desc),
                keywords = "restore library hide playlists",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-sentry",
                stringResource(R.string.sentry_error_reporting),
                SettingsSearchDestination.Privacy,
                privacy,
                stringResource(R.string.privacy_diagnostics),
                stringResource(R.string.sentry_error_reporting_desc),
                keywords = "crash error performance profile diagnostics telemetry sentry",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-blocked-songs",
                stringResource(R.string.blocked_songs),
                SettingsSearchDestination.BlockedSongs,
                privacy,
                stringResource(R.string.privacy_blocklists),
                stringResource(R.string.blocked_songs_desc),
                keywords = "disliked songs block recommendations queue stats",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "privacy-blocked-artists",
                stringResource(R.string.blocked_artists),
                SettingsSearchDestination.BlockedArtists,
                privacy,
                stringResource(R.string.privacy_blocklists),
                stringResource(R.string.blocked_artists_desc),
                keywords = "blocked artists recommendations queue stats",
                icon = MetrolistIcons.Outlined.Security,
                toneName = "cyan",
            ),
        )

        add(
            entry(
                "storage-downloads",
                stringResource(R.string.downloads),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.downloads),
                keywords = "offline downloaded songs",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-downloaded-songs",
                stringResource(R.string.downloaded_songs),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.downloads),
                keywords = "manual downloads directory",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-download-location",
                stringResource(R.string.download_location),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.downloads),
                keywords = "internal app storage shared media folder",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-clear-downloads",
                stringResource(R.string.clear_all_downloads),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.downloads),
                keywords = "delete remove downloads",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-song-cache",
                stringResource(R.string.song_cache),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.song_cache),
                keywords = "audio cache offline playback",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-max-song-cache",
                stringResource(R.string.max_song_cache_size),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.song_cache),
                keywords = "limit cache size unlimited disable",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-song-cache-location",
                stringResource(R.string.song_cache_location),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.song_cache),
                keywords = "internal app storage shared media folder",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-song-cache-directory",
                stringResource(R.string.song_cache_directory),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.song_cache),
                keywords = "path folder directory",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-clear-song-cache",
                stringResource(R.string.clear_song_cache),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.song_cache),
                keywords = "delete remove audio cache",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-image-cache",
                stringResource(R.string.image_cache),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.image_cache),
                keywords = "coil artwork thumbnails",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-max-image-cache",
                stringResource(R.string.max_image_cache_size),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.image_cache),
                keywords = "limit artwork cache size",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "storage-clear-image-cache",
                stringResource(R.string.clear_image_cache),
                SettingsSearchDestination.Storage,
                storage,
                stringResource(R.string.image_cache),
                keywords = "delete remove artwork thumbnails",
                icon = MetrolistIcons.Outlined.Storage,
                toneName = "gold",
            ),
        )

        add(
            entry(
                "backup-create",
                stringResource(R.string.action_backup),
                SettingsSearchDestination.BackupRestore,
                backupRestore,
                backupRestore,
                stringResource(R.string.backup_restore_export_desc),
                keywords = "export zip settings library database playlists likes history",
                icon = MetrolistIcons.Outlined.SettingsBackupRestore,
                toneName = "gold",
            ),
        )
        add(
            entry(
                "backup-restore",
                stringResource(R.string.action_restore),
                SettingsSearchDestination.BackupRestore,
                backupRestore,
                backupRestore,
                stringResource(R.string.backup_restore_import_desc),
                keywords = "import zip backup database restart",
                icon = MetrolistIcons.Outlined.SettingsBackupRestore,
                toneName = "gold",
            ),
        )

        add(
            entry(
                "integration-discord",
                discord,
                SettingsSearchDestination.Discord,
                integrations,
                description = stringResource(R.string.discord_integration_description),
                keywords = "rich presence rpc profile status activity",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "integration-lastfm",
                lastFm,
                SettingsSearchDestination.LastFm,
                integrations,
                description = stringResource(R.string.lastfm_integration_description),
                keywords = "scrobble now playing",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "integration-listen-together",
                listenTogether,
                SettingsSearchDestination.ListenTogether,
                integrations,
                description = stringResource(R.string.listen_together_integration_description),
                keywords = "room friends sync queue websocket",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "lastfm-account",
                stringResource(R.string.lastfm_account),
                SettingsSearchDestination.LastFm,
                stringResource(R.string.lastfm_title),
                stringResource(R.string.account),
                stringResource(R.string.lastfm_connect_account),
                keywords = "login username password disconnect",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lastfm-scrobbling",
                stringResource(R.string.scrobble_enable),
                SettingsSearchDestination.LastFm,
                stringResource(R.string.lastfm_title),
                stringResource(R.string.scrobble_section),
                stringResource(R.string.lastfm_enable_description),
                keywords = "last fm",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lastfm-now-playing",
                stringResource(R.string.scrobble_now_playing),
                SettingsSearchDestination.LastFm,
                stringResource(R.string.lastfm_title),
                stringResource(R.string.scrobble_section),
                stringResource(R.string.lastfm_now_playing_description),
                keywords = "status currently playing",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lastfm-delay",
                stringResource(R.string.scrobble_delay),
                SettingsSearchDestination.LastFm,
                stringResource(R.string.lastfm_title),
                stringResource(R.string.scrobble_sensitivity),
                stringResource(R.string.scrobble_delay_description),
                keywords = "percent sensitivity",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lastfm-min-duration",
                stringResource(R.string.scrobble_min_duration),
                SettingsSearchDestination.LastFm,
                stringResource(R.string.lastfm_title),
                stringResource(R.string.scrobble_sensitivity),
                stringResource(R.string.scrobble_min_duration_description),
                keywords = "duration length seconds",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "lastfm-max-delay",
                stringResource(R.string.scrobble_max_delay),
                SettingsSearchDestination.LastFm,
                stringResource(R.string.lastfm_title),
                stringResource(R.string.scrobble_sensitivity),
                stringResource(R.string.scrobble_max_delay_description),
                keywords = "duration seconds",
                icon = MetrolistIconsBrand.LastFm,
                toneName = "rose",
            ),
        )
        add(
            entry(
                "discord-rich-presence",
                stringResource(R.string.discord_enable_rich_presence),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "rpc status activity profile",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-login",
                stringResource(R.string.action_login),
                SettingsSearchDestination.Discord,
                discord,
                stringResource(R.string.account),
                stringResource(R.string.discord_login_description),
                keywords = "authorize account connect",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-advanced",
                stringResource(R.string.discord_advanced_mode),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "templates buttons state details",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-activity-type",
                stringResource(R.string.discord_activity_type),
                SettingsSearchDestination.Discord,
                discord,
                stringResource(R.string.discord_rich_presence),
                keywords = "listening playing watching competing",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-activity-name",
                stringResource(R.string.discord_activity_name),
                SettingsSearchDestination.Discord,
                discord,
                stringResource(R.string.discord_rich_presence),
                keywords = "activity name metrolist",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-state",
                stringResource(R.string.discord_state),
                SettingsSearchDestination.Discord,
                discord,
                stringResource(R.string.discord_rich_presence),
                keywords = "template artist song status",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-details",
                stringResource(R.string.discord_details),
                SettingsSearchDestination.Discord,
                discord,
                stringResource(R.string.discord_rich_presence),
                keywords = "template album song details",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-button1",
                stringResource(R.string.discord_button_1),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "rich presence button link",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-button1-label",
                stringResource(R.string.discord_button1_label),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "button text label",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-button1-url",
                stringResource(R.string.discord_button1_url),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "button link url",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-button2",
                stringResource(R.string.discord_button_2),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "rich presence button link",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-button2-label",
                stringResource(R.string.discord_button2_label),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "button text label",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-button2-url",
                stringResource(R.string.discord_button2_url),
                SettingsSearchDestination.Discord,
                discord,
                keywords = "button link url",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "discord-refresh",
                stringResource(R.string.discord_refresh_rpc),
                SettingsSearchDestination.Discord,
                discord,
                stringResource(R.string.discord_rich_presence),
                stringResource(R.string.discord_refresh_rpc_description),
                keywords = "presence refresh status",
                icon = MetrolistIconsBrand.Discord,
                toneName = "orange",
            ),
        )
        add(
            entry(
                "listen-username",
                stringResource(R.string.enter_username),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "name room friends",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-server",
                stringResource(R.string.listen_together_server_url),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "websocket server url",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-room-code",
                stringResource(R.string.enter_room_code),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "join room code",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-create-room",
                stringResource(R.string.listen_together_create_room),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "host room",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-join-room",
                stringResource(R.string.listen_together_join_room),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "room code friends",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-auto-join",
                stringResource(R.string.listen_together_auto_join_paired_room),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "paired room",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-pair-room",
                stringResource(R.string.listen_together_pair_this_room),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "paired room saved",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-resync",
                stringResource(R.string.resync),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "sync room queue playback",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )
        add(
            entry(
                "listen-leave-room",
                stringResource(R.string.leave_room),
                SettingsSearchDestination.ListenTogether,
                listenTogether,
                keywords = "disconnect exit",
                icon = MetrolistIcons.Outlined.PeopleOutline,
                toneName = "cyan",
            ),
        )

        add(
            entry(
                "updates-current-version",
                stringResource(R.string.current_version),
                SettingsSearchDestination.Updates,
                updates,
                keywords = "version app build",
                icon = MetrolistIcons.Outlined.Update,
                toneName = "neutral",
            ),
        )
        add(
            entry(
                "updates-check",
                stringResource(R.string.updates_check),
                SettingsSearchDestination.Updates,
                updates,
                keywords = "check updates version",
                icon = MetrolistIcons.Outlined.Update,
                toneName = "neutral",
            ),
        )
        add(
            entry(
                "about-version",
                stringResource(R.string.app_version),
                SettingsSearchDestination.About,
                about,
                keywords = "version build about",
                icon = MetrolistIcons.Outlined.Info,
                toneName = "neutral",
            ),
        )
        add(
            entry(
                "about-credits",
                stringResource(R.string.credits),
                SettingsSearchDestination.About,
                about,
                keywords = "lead developer collaborators contributors",
                icon = MetrolistIcons.Outlined.Info,
                toneName = "neutral",
            ),
        )
        add(
            entry(
                "about-community",
                stringResource(R.string.community_and_info),
                SettingsSearchDestination.About,
                about,
                keywords = "github discord telegram license community",
                icon = MetrolistIcons.Outlined.Info,
                toneName = "neutral",
            ),
        )
    }
}
