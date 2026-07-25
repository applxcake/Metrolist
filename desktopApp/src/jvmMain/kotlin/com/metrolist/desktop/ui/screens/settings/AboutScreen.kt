/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.logo
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import org.jetbrains.compose.resources.painterResource

private fun androidx.compose.ui.platform.UriHandler.openUriSafely(uri: String) {
    runCatching { openUri(uri) }
}

private data class Contributor(
    val name: String,
    val role: String,
    val githubHandle: String,
    val avatarUrl: String = "https://github.com/$githubHandle.png",
    val githubUrl: String = "https://github.com/$githubHandle",
    val sponsorUrl: String? = null,
    val polygon: RoundedPolygon? = null,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val leadDeveloper =
    Contributor(
        name = "Lamp",
        role = "Main desktop developer",
        githubHandle = "l6t9",
        sponsorUrl = "https://github.com/sponsors/l6t9",
        polygon = MaterialShapes.Cookie9Sided,
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val collaborators =
    listOf(
        Contributor("Mo Agamy", "Creator of Metrolist", "mostafaalagamy", sponsorUrl = "https://github.com/sponsors/mostafaalagamy"),
        Contributor("Nyx", "Main Android developer", "nyxiereal", sponsorUrl = "https://github.com/sponsors/nyxiereal"),
        Contributor(
            name = "Adriel",
            role = "Discord Rich Presence",
            githubHandle = "adrielGGmotion",
            sponsorUrl = "https://github.com/sponsors/adrielGGmotion",
            polygon = MaterialShapes.Cookie4Sided,
        ),
        Contributor("Omar", "Development support", "omardotdev"),
        Contributor("İsmail TİRYAKİ", "Development support", "isotjs"),
        Contributor("Tryfle", "macOS development", "Tryflle"),
        Contributor("applxcake", "macOS development", "applxcake"),
        Contributor("Ibra Al Tabian", "Lyrics UI and services", "ibratabian17"),
    )

@Composable
private fun ContributorAvatar(
    avatarUrl: String,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.size(sizeDp.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 4.dp,
    ) {
        AsyncImage(
            url = avatarUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
        )
    }
}

@Composable
private fun DeveloperSocials(uriHandler: androidx.compose.ui.platform.UriHandler) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = { uriHandler.openUriSafely("https://lamp.delivery") },
            modifier = Modifier.weight(1f).height(48.dp),
        ) {
            Icon(MetrolistIcons.Outlined.Language, contentDescription = null)
        }
        FilledTonalButton(
            onClick = { uriHandler.openUriSafely("https://github.com/l6t9") },
            modifier = Modifier.weight(1f).height(48.dp),
        ) {
            Icon(MetrolistIconsBrand.Github, contentDescription = null)
        }
        FilledTonalButton(
            onClick = { uriHandler.openUriSafely(requireNotNull(leadDeveloper.sponsorUrl)) },
            modifier = Modifier.weight(1f).height(48.dp),
        ) {
            Icon(MetrolistIcons.Filled.Favorite, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(colorScheme: ColorScheme) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "About",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Start).padding(bottom = 24.dp),
            color = colorScheme.onSurface,
        )

        // App Header Section
        ElevatedCard(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth(),
            colors =
                CardDefaults.elevatedCardColors(
                    containerColor = colorScheme.surfaceContainerHigh,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
            ) {
                Image(
                    painter = painterResource(Res.drawable.logo),
                    contentDescription = "Metrolist",
                    colorFilter =
                        ColorFilter.tint(
                            color = colorScheme.primary,
                            blendMode = BlendMode.SrcIn,
                        ),
                    modifier = Modifier.size(64.dp),
                )

                Spacer(Modifier.width(20.dp))

                Column {
                    Text(
                        text = "Metrolist",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = colorScheme.onSurface,
                        letterSpacing = (-0.5).sp,
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.primary.copy(alpha = 0.1f),
                        ) {
                            Text(
                                text = BuildConfig.APP_VERSION,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        ) {
                            Text(
                                text = "DESKTOP",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Lead Developer Hero Card
        ElevatedCard(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth(),
            colors =
                CardDefaults.elevatedCardColors(
                    containerColor = colorScheme.surfaceContainerHigh,
                ),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ContributorAvatar(
                        avatarUrl = leadDeveloper.avatarUrl,
                        sizeDp = 110,
                        shape = leadDeveloper.polygon?.toShape() ?: CircleShape,
                        contentDescription = leadDeveloper.name,
                    )

                    Column(
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = leadDeveloper.name,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Black,
                            color = colorScheme.onSurface,
                            lineHeight = 38.sp,
                            letterSpacing = (-0.5).sp,
                        )
                        Text(
                            text = leadDeveloper.role,
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                DeveloperSocials(uriHandler)

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = { uriHandler.openUriSafely(requireNotNull(leadDeveloper.sponsorUrl)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                ) {
                    Icon(MetrolistIcons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Support the development", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        // Collaborators
        SettingsGroup(
            title = "Contributors",
            colorScheme = colorScheme,
        ) {
            collaborators.forEach { contributor ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ContributorAvatar(
                        avatarUrl = contributor.avatarUrl,
                        sizeDp = 48,
                        shape = contributor.polygon?.toShape() ?: CircleShape,
                        contentDescription = contributor.name,
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(text = contributor.name, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                        Text(text = contributor.role, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
                    }
                    if (contributor.sponsorUrl != null) {
                        androidx.compose.material3.IconButton(onClick = { uriHandler.openUriSafely(contributor.sponsorUrl) }) {
                            Icon(MetrolistIcons.Filled.Favorite, contentDescription = "Sponsor", tint = colorScheme.primary)
                        }
                    }
                    androidx.compose.material3.IconButton(onClick = { uriHandler.openUriSafely(contributor.githubUrl) }) {
                        Icon(MetrolistIconsBrand.Github, contentDescription = "GitHub", tint = colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        // Community & Info
        SettingsGroup(
            title = "Community & Info",
            colorScheme = colorScheme,
        ) {
            val communityLinks =
                listOf(
                    Triple("Discord", MetrolistIconsBrand.Discord, "https://discord.com/invite/zrdbeRG2Mt"),
                    Triple("Telegram", MetrolistIconsBrand.Telegram, "https://t.me/metrolistapp"),
                    Triple("View Repository", MetrolistIconsBrand.Github, "https://github.com/MetrolistGroup/Metrolist-KMP"),
                    Triple("License", MetrolistIcons.Outlined.Info, "https://github.com/MetrolistGroup/Metrolist-KMP/blob/main/LICENSE"),
                )

            communityLinks.forEach { (label, icon, url) ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { uriHandler.openUriSafely(url) }
                            .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, tint = colorScheme.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(text = label, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                }
            }
        }
    }
}
