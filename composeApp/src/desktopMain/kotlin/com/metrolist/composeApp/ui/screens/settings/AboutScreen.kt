/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.ui.components.AsyncImage

@Composable
fun AboutScreen(onBack: () -> Unit = {}) {
    val uriHandler = LocalUriHandler.current
    val donationUrl = "https://github.com/sponsors/LampDelivery"
    val githubUrl = "https://github.com/MetrolistGroup/Metrolist"
    val discordUrl = "https://discord.gg/rJwDxXsf8c"
    val telegramUrl = "https://t.me/metrolistapp"
    val licenseUrl = "https://github.com/MetrolistGroup/Metrolist/blob/main/LICENSE"

    // TODO: make this better, change about screen info to include team
    val scrollState = androidx.compose.foundation.rememberScrollState()
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(scrollState),
    ) {
        Text(
            "About",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 32.dp),
            ) {
                AsyncImage(
                    url = "https://github.com/l6t9.png",
                    modifier = Modifier.size(80.dp).clip(CircleShape),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Metrolist Desktop",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Version 1.0.0",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Developer: LampDelivery",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "github.com/LampDelivery",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { uriHandler.openUri("https://github.com/LampDelivery") },
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { uriHandler.openUri(donationUrl) },
                    modifier = Modifier.width(220.dp).height(48.dp),
                ) {
                    Text("Donate / Sponsor", fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Social Links",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "GitHub",
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(githubUrl) }
                        .padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Discord",
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(discordUrl) }
                        .padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Telegram",
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(telegramUrl) }
                        .padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "License",
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(licenseUrl) }
                        .padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}
