/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

class CollaboratorInfo(
    val username: String,
)

@Composable
fun Collaborator(collaborator: CollaboratorInfo) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = "https://github.com/${collaborator.username}.png",
            contentDescription = null,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
        )

    }
}

@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val githubUrl = "https://github.com/MetrolistGroup/Metrolist"
    val discordUrl = "https://discord.gg/rJwDxXsf8c"
    val telegramUrl = "https://t.me/metrolistapp"
    val licenseUrl = "https://github.com/MetrolistGroup/Metrolist/blob/main/LICENSE"

    SettingsSubScreen(
        title = "About",
        onNavigateBack = onNavigateBack
    ) {
        // App Header Section
        ElevatedCard(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.app_logo),
                    contentDescription = "Metrolist",
                    colorFilter = ColorFilter.tint(
                        color = MaterialTheme.colorScheme.primary,
                        blendMode = BlendMode.SrcIn,
                    ),
                    modifier = Modifier.size(64.dp)
                )

                Spacer(Modifier.width(20.dp))

                Column {
                    Text(
                        text = "Metrolist",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = (-0.5).sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Row {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = "Beta Rewrite Build",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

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
                        model = "https://github.com/mostafaalagamy.png",
                        contentDescription = null,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Mo Agamy",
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
                            text = "Lead Developer",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = { uriHandler.openUri("https://buymeacoffee.com/mostafaalagamy") },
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
                title = "Collaborators",
                items = listOf(
                    Material3SettingsItem(
                        leadingContent = { Collaborator(CollaboratorInfo("nyxiereal")) },
                        title = { Text("Nyx") }
                    ),
                    Material3SettingsItem(
                        leadingContent = { Collaborator(CollaboratorInfo("adrielGGmotion")) },
                        title = { Text("Adriel") }
                    )
                )
            )

            Spacer(Modifier.height(24.dp))

            Material3SettingsGroup(
                title = "Links & Social",
                items = listOf(
                    Material3SettingsItem(
                        title = { Text("GitHub Repository") },
                        description = { Text("View source code and contribute") },
                        onClick = { uriHandler.openUri(githubUrl) }
                    ),
                    Material3SettingsItem(
                        title = { Text("Discord Server") },
                        description = { Text("Join our community for support and chat") },
                        onClick = { uriHandler.openUri(discordUrl) }
                    ),
                    Material3SettingsItem(
                        title = { Text("Telegram") },
                        description = { Text("Get news and updates on Telegram") },
                        onClick = { uriHandler.openUri(telegramUrl) }
                    ),
                    Material3SettingsItem(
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
