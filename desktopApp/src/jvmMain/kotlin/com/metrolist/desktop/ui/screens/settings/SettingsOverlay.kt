/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: @Composable (ColorScheme) -> Unit,
) {
    APPEARANCE(
        "Appearance",
        "Theme, colors, and visual preferences",
        MetrolistIcons.Outlined.Palette,
        { cs -> AppearanceSettingsScreen(cs) },
    ),
    PLAYER(
        "Player & Audio",
        "Playback settings and audio preferences",
        MetrolistIcons.Outlined.PlayArrow,
        { cs -> PlayerSettingsScreen(cs) },
    ),
    CONTENT(
        "Content & Filters",
        "Content filtering and display options",
        MetrolistIcons.Outlined.Language,
        { cs -> ContentSettingsScreen(cs) },
    ),
    LYRICS(
        "Lyrics",
        "Lyrics providers and priority settings",
        MetrolistIcons.Outlined.Translate,
        { cs -> LyricsSettingsScreen(cs) },
    ),
    PRIVACY(
        "Privacy",
        "History and data privacy controls",
        MetrolistIcons.Outlined.Security,
        { cs -> PrivacySettingsScreen(cs) },
    ),
    STORAGE(
        "Storage",
        "Cache management and storage settings",
        MetrolistIcons.Outlined.Storage,
        { cs -> StorageSettingsScreen(cs) },
    ),
    BACKUP_RESTORE(
        "Backup and restore",
        "Export or restore app data",
        MetrolistIcons.Outlined.SettingsBackupRestore,
        { cs -> BackupRestoreSettingsScreen(cs) },
    ),
    UPDATES("Updates", "App update settings", MetrolistIcons.Outlined.Update, { cs -> UpdatesSettingsScreen(cs) }),
    DEVTOOLS("Devtools", "Playback client diagnostics", MetrolistIcons.Outlined.Adb, { cs -> DevtoolsSettingsScreen(cs) }),
    ABOUT("About Metrolist", "App information and release notes", MetrolistIcons.Outlined.Info, { cs -> AboutScreen(cs) }),
}

@Composable
fun SettingsOverlay(colorScheme: ColorScheme) {
    var selectedSection by remember { mutableStateOf(SettingsSection.APPEARANCE) }
    var searchQuery by remember { mutableStateOf("") }
    var showCompactDetail by remember { mutableStateOf(false) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }

    CompositionLocalProvider(LocalSettingsSearchQuery provides searchQuery) {
        Dialog(
            onDismissRequest = { UiState.showSettings = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Card(
                modifier =
                    Modifier
                        .padding(16.dp)
                        .widthIn(max = 1080.dp)
                        .fillMaxWidth()
                        .heightIn(max = 720.dp)
                        .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val compact = maxWidth < 720.dp
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (!compact || !showCompactDetail) {
                            Column(
                                modifier =
                                    Modifier
                                        .then(if (compact) Modifier.fillMaxWidth() else Modifier.width(280.dp))
                                        .fillMaxHeight()
                                        .background(colorScheme.surfaceContainerLowest)
                                        .padding(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Settings",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface,
                                    )
                                }

                                Spacer(Modifier.height(12.dp))

                                val searchBarColors =
                                    SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)

                                SearchBar(
                                    inputField = {
                                        SearchBarDefaults.InputField(
                                            query = searchQuery,
                                            onQueryChange = { searchQuery = it },
                                            onSearch = {},
                                            expanded = false,
                                            onExpandedChange = {},
                                            modifier = Modifier.fillMaxWidth(),
                                            placeholder = { Text("Search settings...") },
                                            leadingIcon = {
                                                Icon(
                                                    MetrolistIcons.Outlined.Search,
                                                    contentDescription = null,
                                                )
                                            },
                                            trailingIcon = {
                                                if (searchQuery.isNotEmpty()) {
                                                    IconButton(onClick = { searchQuery = "" }) {
                                                        Icon(
                                                            MetrolistIcons.Default.Close,
                                                            contentDescription = "Clear search",
                                                        )
                                                    }
                                                }
                                            },
                                            colors = searchBarColors.inputFieldColors,
                                        )
                                    },
                                    expanded = false,
                                    onExpandedChange = {},
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = searchBarColors,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    windowInsets = WindowInsets(0),
                                    content = {},
                                )

                                Spacer(Modifier.height(16.dp))

                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    items(
                                        SettingsSection.entries.filter {
                                            it != SettingsSection.DEVTOOLS || devtoolsUnlocked
                                        },
                                        key = { it.ordinal },
                                    ) { section ->
                                        val isSelected = selectedSection == section

                                        val animatedIconColor by animateColorAsState(
                                            targetValue = if (isSelected) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh,
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                            label = "iconBgColor",
                                        )
                                        val animatedIconTint by animateColorAsState(
                                            targetValue = if (isSelected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                            label = "iconTint",
                                        )

                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .selectable(
                                                        selected = isSelected,
                                                        role = Role.Tab,
                                                        onClick = {
                                                            selectedSection = section
                                                            searchQuery = ""
                                                            showCompactDetail = true
                                                        },
                                                    ).padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(40.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                color = animatedIconColor,
                                            ) {
                                                Icon(
                                                    section.icon,
                                                    contentDescription = section.title,
                                                    tint = animatedIconTint,
                                                    modifier = Modifier.fillMaxSize().padding(8.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    section.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!compact) {
                            Box(
                                modifier = Modifier.fillMaxHeight().width(1.dp).background(colorScheme.outlineVariant),
                            )
                        }

                        if (!compact || showCompactDetail) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .padding(top = if (compact) 56.dp else 0.dp),
                                ) {
                                    if (UiState.showThemeSettings) {
                                        ThemeSettingsScreen()
                                    } else {
                                        androidx.compose.animation.AnimatedContent(
                                            targetState = selectedSection,
                                            transitionSpec = {
                                                val isForward = targetState.ordinal > initialState.ordinal
                                                (
                                                    slideInVertically(
                                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                                        initialOffsetY = { if (isForward) it else -it },
                                                    ) + fadeIn(animationSpec = tween(300))
                                                ) togetherWith (
                                                    slideOutVertically(
                                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                                        targetOffsetY = { if (isForward) -it else it },
                                                    ) + fadeOut(animationSpec = tween(200))
                                                )
                                            },
                                            label = "settingsContent",
                                        ) { section ->
                                            when (section) {
                                                SettingsSection.APPEARANCE -> {
                                                    AppearanceSettingsScreen(
                                                        colorScheme = colorScheme,
                                                    )
                                                }

                                                SettingsSection.ABOUT -> {
                                                    AboutScreen(
                                                        colorScheme = colorScheme,
                                                        onDevtoolsUnlocked = { devtoolsUnlocked = true },
                                                    )
                                                }

                                                else -> {
                                                    section.screen(colorScheme)
                                                }
                                            }
                                        }
                                    }

                                    if (searchQuery.isNotEmpty()) {
                                        Surface(
                                            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                                            shape = RoundedCornerShape(20.dp),
                                            color = colorScheme.primaryContainer,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    MetrolistIcons.Outlined.Search,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = colorScheme.onPrimaryContainer,
                                                )
                                                Text(
                                                    "Searching: \"$searchQuery\"",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colorScheme.onPrimaryContainer,
                                                )
                                                IconButton(
                                                    onClick = { searchQuery = "" },
                                                    modifier = Modifier.size(20.dp),
                                                ) {
                                                    Icon(
                                                        MetrolistIcons.Default.Close,
                                                        contentDescription = "Clear search",
                                                        modifier = Modifier.size(14.dp),
                                                        tint = colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { UiState.showSettings = false },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(36.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.Close,
                                        contentDescription = "Close",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (compact) {
                                    IconButton(
                                        onClick = { showCompactDetail = false },
                                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                    ) {
                                        Icon(
                                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back to settings categories",
                                            tint = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (compact && !showCompactDetail) {
                        IconButton(
                            onClick = { UiState.showSettings = false },
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = "Close",
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
