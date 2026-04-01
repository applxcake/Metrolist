/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val donationUrl = "https://github.com/sponsors/LampDelivery"
    val githubUrl = "https://github.com/MetrolistGroup/Metrolist"
    val discordUrl = "https://discord.gg/rJwDxXsf8c"
    val telegramUrl = "https://t.me/metrolistapp"
    val licenseUrl = "https://github.com/MetrolistGroup/Metrolist/blob/main/LICENSE"

    SettingsSubScreen(
        title = "About",
        onNavigateBack = onNavigateBack
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 32.dp, horizontal = 16.dp)
                ) {
                    AsyncImage(
                        model = "https://github.com/LampDelivery.png",
                        contentDescription = null,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Metrolist",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Version 13.3.0",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Developer: LampDelivery",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "github.com/LampDelivery",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { uriHandler.openUri("https://github.com/LampDelivery") }
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = { uriHandler.openUri(donationUrl) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(painterResource(R.drawable.buymeacoffee), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Donate / Sponsor", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Material3SettingsGroup(
                title = "Links & Social",
                items = listOf(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.github),
                        title = { Text("GitHub Repository") },
                        description = { Text("View source code and contribute") },
                        onClick = { uriHandler.openUri(githubUrl) }
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.discord),
                        title = { Text("Discord Server") },
                        description = { Text("Join our community for support and chat") },
                        onClick = { uriHandler.openUri(discordUrl) }
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.info),
                        title = { Text("Telegram") },
                        description = { Text("Get news and updates on Telegram") },
                        onClick = { uriHandler.openUri(telegramUrl) }
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.ic_lock),
                        title = { Text("License") },
                        description = { Text("GNU General Public License v3.0") },
                        onClick = { uriHandler.openUri(licenseUrl) }
                    )
                )
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Metrolist is a free and open-source music player project (C) 2026",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
