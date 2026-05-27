/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.ui.components.AsyncImage

@Composable
fun AboutScreen(colorScheme: ColorScheme) {
    val uriHandler = LocalUriHandler.current
    val donationUrl = "https://github.com/sponsors/l6t9"
    val githubUrl = "https://github.com/MetrolistGroup/Metrolist"
    val discordUrl = "https://discord.gg/rJwDxXsf8c"
    val telegramUrl = "https://t.me/metrolistapp"
    val licenseUrl = "https://github.com/MetrolistGroup/Metrolist/blob/main/LICENSE"

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "About",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 40.dp, horizontal = 24.dp),
                ) {
                    // Profile picture
                    AsyncImage(
                        url = "https://github.com/l6t9.png",
                        modifier = Modifier.size(128.dp).clip(RoundedCornerShape(32.dp)),
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = "Metrolist Desktop",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = "Version 0.1.0-a1",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = "Developer: l6t9",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.primary,
                    )
                    Text(
                        text = "github.com/l6t9",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.clickable { uriHandler.openUri("https://github.com/l6t9") },
                    )
                    Spacer(Modifier.height(32.dp))
                    Button(
                        onClick = { uriHandler.openUri(donationUrl) },
                        modifier = Modifier.width(240.dp).height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Donate / Sponsor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SettingsGroup(
                title = "Project Links",
                colorScheme = colorScheme,
            ) {
                SettingsNavigationWithIcon(
                    title = "GitHub Repository",
                    subtitle = "Source code, issues, and contributions",
                    icon = Icons.Default.Code,
                    colorScheme = colorScheme,
                    onClick = { uriHandler.openUri(githubUrl) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                SettingsNavigationWithIcon(
                    title = "License",
                    subtitle = "GNU General Public License v3.0",
                    icon = Icons.AutoMirrored.Filled.Article,
                    colorScheme = colorScheme,
                    onClick = { uriHandler.openUri(licenseUrl) },
                )
            }
        }

        item {
            SettingsGroup(
                title = "Community",
                colorScheme = colorScheme,
            ) {
                SettingsNavigationWithIcon(
                    title = "Discord Server",
                    subtitle = "Join our community for support and chat",
                    icon = Icons.Default.QuestionAnswer,
                    colorScheme = colorScheme,
                    onClick = { uriHandler.openUri(discordUrl) },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                SettingsNavigationWithIcon(
                    title = "Telegram Channel",
                    subtitle = "Get latest news and updates",
                    icon = Icons.Default.Send,
                    colorScheme = colorScheme,
                    onClick = { uriHandler.openUri(telegramUrl) },
                )
            }
        }

        item {
            Spacer(Modifier.height(32.dp))

            Text(
                "© 2026 Metrolist Project Contributors",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
