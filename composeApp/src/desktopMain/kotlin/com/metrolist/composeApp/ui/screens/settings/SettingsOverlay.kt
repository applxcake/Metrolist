/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.composeApp.ui.screens.settings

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.UiState

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: @Composable (ColorScheme) -> Unit,
) {
    APPEARANCE(
        "Appearance",
        "Theme, colors, and visual preferences",
        Icons.Outlined.Palette,
        { cs -> AppearanceSettingsScreen(cs) },
    ),
    PLAYER(
        "Player & Audio",
        "Playback settings and audio preferences",
        Icons.Outlined.PlayArrow,
        { cs -> PlayerSettingsScreen(cs) },
    ),
    CONTENT(
        "Content & Filters",
        "Content filtering and display options",
        Icons.Outlined.Language,
        { cs -> ContentSettingsScreen(cs) },
    ),
    LYRICS(
        "Lyrics",
        "Lyrics providers and priority settings",
        Icons.Outlined.Translate,
        { cs -> LyricsSettingsScreen(cs) },
    ),
    PRIVACY(
        "Privacy",
        "History and data privacy controls",
        Icons.Outlined.Security,
        { cs -> PrivacySettingsScreen(cs) },
    ),
    STORAGE(
        "Storage",
        "Cache management and storage settings",
        Icons.Outlined.Storage,
        { cs -> StorageSettingsScreen(cs) },
    ),
    ABOUT("About", "App information and updates", Icons.Outlined.Info, { cs -> AboutScreen(cs) }),
}

@Composable
fun SettingsOverlay(colorScheme: ColorScheme) {
    var selectedSection by remember { mutableStateOf(SettingsSection.APPEARANCE) }
    var searchQuery by remember { mutableStateOf("") }

    CompositionLocalProvider(LocalSettingsSearchQuery provides searchQuery) {
        Dialog(
            onDismissRequest = { UiState.showSettings = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Card(
                modifier = Modifier.width(1080.dp).height(720.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier =
                            Modifier
                                .width(
                                    280.dp,
                                ).fillMaxHeight()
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

                        Surface(
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "Search settings...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    androidx.compose.foundation.text.BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        textStyle =
                                            MaterialTheme.typography.bodyMedium.copy(
                                                color = colorScheme.onSurface,
                                            ),
                                        modifier = Modifier.fillMaxSize(),
                                        singleLine = true,
                                        cursorBrush = SolidColor(colorScheme.primary),
                                        decorationBox = { innerTextField -> innerTextField() },
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(SettingsSection.entries, key = { it.ordinal }) { section ->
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
                                            .clickable {
                                                selectedSection = section
                                                searchQuery = ""
                                            }.padding(horizontal = 8.dp, vertical = 8.dp),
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

                    Box(
                        modifier = Modifier.fillMaxHeight().width(1.dp).background(colorScheme.outlineVariant),
                    )

                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (UiState.showThemeSettings) {
                                ThemeSettingsScreen(colorScheme)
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
                                                onNavigateToTheme = { UiState.showThemeSettings = true },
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
                                            Icons.Outlined.Search,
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
                                                Icons.Default.Close,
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
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
