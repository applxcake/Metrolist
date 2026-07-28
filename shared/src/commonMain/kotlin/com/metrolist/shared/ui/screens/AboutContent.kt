/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand

enum class AboutContributorRole {
    CREATOR,
    ANDROID_LEAD,
    DESKTOP_LEAD,
    DISCORD_RICH_PRESENCE,
    ANDROID_DEVELOPMENT,
    DESKTOP_DEVELOPMENT,
    MACOS_DEVELOPMENT,
    WINDOWS_DEVELOPMENT,
    LYRICS_UI_SERVICES,
    ANDROID_DESIGNER,
    WEAROS_DESIGNER,
}

enum class AboutAvatarShape {
    COOKIE_4_SIDED,
    COOKIE_6_SIDED,
    COOKIE_9_SIDED,
    BURST,
    PUFFY_DIAMOND,
    SUNNY,
    GEM,
}

data class AboutContributor(
    val name: String,
    val role: AboutContributorRole,
    val githubHandle: String? = null,
    val websiteUrl: String? = null,
    val sponsorUrl: String? = null,
    val avatarShape: AboutAvatarShape,
    val favoriteSongVideoId: String? = null,
    val customAvatarUrl: String? = null,
) {
    val id: String = githubHandle ?: name
    val avatarUrl: String =
        customAvatarUrl
            ?: githubHandle?.let { "https://github.com/$it.png" }
            ?: error("Contributor $name needs a GitHub handle or customAvatarUrl")
    val githubUrl: String? = githubHandle?.let { "https://github.com/$it" }
}

object AboutContributors {
    val all: List<AboutContributor> =
        listOf(
            AboutContributor(
                name = "Mo Agamy",
                role = AboutContributorRole.CREATOR,
                githubHandle = "mostafaalagamy",
                sponsorUrl = "https://github.com/sponsors/mostafaalagamy",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
                favoriteSongVideoId = "Mh2JWGWvy_Y",
            ),
            AboutContributor(
                name = "Nyx",
                role = AboutContributorRole.ANDROID_LEAD,
                githubHandle = "nyxiereal",
                websiteUrl = "https://nyx.meowery.eu",
                sponsorUrl = "https://github.com/sponsors/nyxiereal",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
                favoriteSongVideoId = "zselaN6zPXw",
            ),
            AboutContributor(
                name = "Lamp",
                role = AboutContributorRole.DESKTOP_LEAD,
                githubHandle = "l6t9",
                websiteUrl = "https://lamp.delivery",
                sponsorUrl = "https://github.com/sponsors/l6t9",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
            ),
            AboutContributor(
                name = "Adriel O'Connel",
                role = AboutContributorRole.DISCORD_RICH_PRESENCE,
                githubHandle = "adrielGGmotion",
                sponsorUrl = "https://github.com/sponsors/adrielGGmotion",
                avatarShape = AboutAvatarShape.COOKIE_4_SIDED,
                favoriteSongVideoId = "m2zUrruKjDQ",
            ),
            AboutContributor(
                name = "Omar",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "omardotdev",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
            ),
            AboutContributor(
                name = "İsmail TİRYAKİ",
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "isotjs",
                avatarShape = AboutAvatarShape.GEM,
            ),
            AboutContributor(
                name = "Tryfle",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "Tryflle",
                avatarShape = AboutAvatarShape.BURST,
                favoriteSongVideoId = "iJJMxfznf6o",
            ),
            AboutContributor(
                name = "applxcake",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "applxcake",
                avatarShape = AboutAvatarShape.PUFFY_DIAMOND,
            ),
            AboutContributor(
                name = "AlexxBytes",
                role = AboutContributorRole.WINDOWS_DEVELOPMENT,
                githubHandle = "alexxbytes",
                avatarShape = AboutAvatarShape.COOKIE_4_SIDED,
            ),
            AboutContributor(
                name = "Ibra Al Tabian",
                role = AboutContributorRole.LYRICS_UI_SERVICES,
                githubHandle = "ibratabian17",
                avatarShape = AboutAvatarShape.SUNNY,
            ),
            AboutContributor(
                name = "Show",
                role = AboutContributorRole.ANDROID_DESIGNER,
                githubHandle = "showtc",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
            ),
            AboutContributor(
                name = "YouGames",
                role = AboutContributorRole.WEAROS_DESIGNER,
                customAvatarUrl =
                    "https://cdn.discordapp.com/avatars/763209493072052238/9c91cdbb0d0c26ca2d93bfc7366e9cd5.webp?size=1024",
                avatarShape = AboutAvatarShape.BURST,
            ),
        )

    val androidLead: AboutContributor = all.first { it.role == AboutContributorRole.ANDROID_LEAD }
    val desktopLead: AboutContributor = all.first { it.role == AboutContributorRole.DESKTOP_LEAD }
}

enum class AboutCommunityLinkKind {
    DISCORD,
    TELEGRAM,
    REPOSITORY,
    LICENSE,
}

data class AboutCommunityLink(
    val kind: AboutCommunityLinkKind,
    val url: String,
)

val aboutCommunityLinks: List<AboutCommunityLink> =
    listOf(
        AboutCommunityLink(AboutCommunityLinkKind.DISCORD, "https://discord.com/invite/zrdbeRG2Mt"),
        AboutCommunityLink(AboutCommunityLinkKind.TELEGRAM, "https://t.me/metrolistapp"),
        AboutCommunityLink(AboutCommunityLinkKind.REPOSITORY, "https://github.com/MetrolistGroup/Metrolist-KMP"),
        AboutCommunityLink(AboutCommunityLinkKind.LICENSE, "https://github.com/MetrolistGroup/Metrolist-KMP/blob/main/LICENSE"),
    )

data class AboutScreenText(
    val title: String,
    val contributors: String,
    val communityAndInfo: String,
    val creatorRole: String,
    val androidLeadRole: String,
    val desktopLeadRole: String,
    val discordRichPresenceRole: String,
    val androidDevelopmentRole: String,
    val desktopDevelopmentRole: String,
    val macosDevelopmentRole: String,
    val windowsDevelopmentRole: String,
    val lyricsUiServicesRole: String,
    val androidDesignerRole: String,
    val wearOsDesignerRole: String,
    val openWebsite: String,
    val openGithubProfile: String,
    val sponsorDeveloper: String,
    val supportDevelopment: String,
    val discord: String,
    val telegram: String,
    val viewRepository: String,
    val license: String,
    val licenseDescription: String,
) {
    fun roleLabel(role: AboutContributorRole): String =
        when (role) {
            AboutContributorRole.CREATOR -> creatorRole
            AboutContributorRole.ANDROID_LEAD -> androidLeadRole
            AboutContributorRole.DESKTOP_LEAD -> desktopLeadRole
            AboutContributorRole.DISCORD_RICH_PRESENCE -> discordRichPresenceRole
            AboutContributorRole.ANDROID_DEVELOPMENT -> androidDevelopmentRole
            AboutContributorRole.DESKTOP_DEVELOPMENT -> desktopDevelopmentRole
            AboutContributorRole.MACOS_DEVELOPMENT -> macosDevelopmentRole
            AboutContributorRole.WINDOWS_DEVELOPMENT -> windowsDevelopmentRole
            AboutContributorRole.LYRICS_UI_SERVICES -> lyricsUiServicesRole
            AboutContributorRole.ANDROID_DESIGNER -> androidDesignerRole
            AboutContributorRole.WEAROS_DESIGNER -> wearOsDesignerRole
        }

    fun communityLabel(kind: AboutCommunityLinkKind): String =
        when (kind) {
            AboutCommunityLinkKind.DISCORD -> discord
            AboutCommunityLinkKind.TELEGRAM -> telegram
            AboutCommunityLinkKind.REPOSITORY -> viewRepository
            AboutCommunityLinkKind.LICENSE -> license
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutContent(
    text: AboutScreenText,
    appName: String,
    version: String,
    platformLabel: String,
    logo: Painter,
    leadDeveloper: AboutContributor,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    showTitle: Boolean = false,
    debugLabel: String? = null,
    avatarError: Painter? = null,
    onContributorAvatarClick: ((AboutContributor) -> Unit)? = null,
    onOpenCommunityLink: (AboutCommunityLink) -> Unit = { onOpenUrl(it.url) },
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showTitle) {
            Text(
                text = text.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 24.dp),
                color = colorScheme.onSurface,
            )
        }

        AppHeaderCard(
            appName = appName,
            version = version,
            platformLabel = platformLabel,
            debugLabel = debugLabel,
            logo = logo,
            colorScheme = colorScheme,
        )

        Spacer(Modifier.height(24.dp))

        LeadDeveloperCard(
            contributor = leadDeveloper,
            text = text,
            colorScheme = colorScheme,
            onOpenUrl = onOpenUrl,
            avatarError = avatarError,
            onAvatarClick = onContributorAvatarClick?.let { callback -> { callback(leadDeveloper) } },
        )

        Spacer(Modifier.height(32.dp))

        ContributorsSection(
            contributors = AboutContributors.all.filterNot { it == leadDeveloper },
            text = text,
            colorScheme = colorScheme,
            onOpenUrl = onOpenUrl,
            avatarError = avatarError,
            onContributorAvatarClick = onContributorAvatarClick,
        )

        Spacer(Modifier.height(32.dp))

        CommunitySection(
            text = text,
            colorScheme = colorScheme,
            onOpenLink = onOpenCommunityLink,
        )
    }
}

@Composable
private fun AppHeaderCard(
    appName: String,
    version: String,
    platformLabel: String,
    debugLabel: String?,
    logo: Painter,
    colorScheme: ColorScheme,
) {
    ElevatedCard(
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surfaceContainerHigh),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(24.dp),
        ) {
            Image(
                painter = logo,
                contentDescription = appName,
                colorFilter = ColorFilter.tint(color = colorScheme.primary, blendMode = BlendMode.SrcIn),
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.width(20.dp))
            Column {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = colorScheme.onSurface,
                    letterSpacing = (-0.5).sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoBadge(version, colorScheme.primary.copy(alpha = 0.1f), colorScheme.primary)
                    InfoBadge(
                        platformLabel,
                        colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        colorScheme.onSecondaryContainer,
                    )
                    if (debugLabel != null) {
                        InfoBadge(
                            debugLabel,
                            colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBadge(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Surface(shape = RoundedCornerShape(8.dp), color = containerColor) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LeadDeveloperCard(
    contributor: AboutContributor,
    text: AboutScreenText,
    colorScheme: ColorScheme,
    onOpenUrl: (String) -> Unit,
    avatarError: Painter?,
    onAvatarClick: (() -> Unit)?,
) {
    ElevatedCard(
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(24.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ContributorAvatar(
                    contributor = contributor,
                    sizeDp = 110,
                    error = avatarError,
                    onClick = onAvatarClick,
                )
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = contributor.name,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = colorScheme.onSurface,
                        lineHeight = 38.sp,
                        letterSpacing = (-0.5).sp,
                    )
                    Text(
                        text = text.roleLabel(contributor.role),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            DeveloperSocials(contributor, text, onOpenUrl)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { contributor.sponsorUrl?.let(onOpenUrl) },
                enabled = contributor.sponsorUrl != null,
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
                Text(text.supportDevelopment, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeveloperSocials(
    contributor: AboutContributor,
    text: AboutScreenText,
    onOpenUrl: (String) -> Unit,
) {
    BoxWithConstraints(
        Modifier.requiredWidthIn(min = 96.dp + ButtonGroupDefaults.ConnectedSpaceBetween).fillMaxWidth(),
    ) {
        val itemWidth = remember(maxWidth) {
            ((maxWidth - ButtonGroupDefaults.ConnectedSpaceBetween) / 2).coerceAtLeast(48.dp)
        }
        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            customItem(
                buttonGroupContent = {
                    FilledTonalButton(
                        onClick = { contributor.websiteUrl?.let(onOpenUrl) },
                        enabled = contributor.websiteUrl != null,
                        shapes =
                            ButtonDefaults.shapes(
                                shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                            ),
                        modifier = Modifier.widthIn(min = 48.dp).width(itemWidth).height(48.dp),
                    ) {
                        Icon(MetrolistIcons.Outlined.Language, contentDescription = text.openWebsite)
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(MetrolistIcons.Outlined.Language, contentDescription = null) },
                        text = { Text(text.openWebsite) },
                        enabled = contributor.websiteUrl != null,
                        onClick = {
                            contributor.websiteUrl?.let(onOpenUrl)
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    FilledTonalButton(
                        onClick = { contributor.githubUrl?.let(onOpenUrl) },
                        enabled = contributor.githubUrl != null,
                        shapes =
                            ButtonDefaults.shapes(
                                shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                            ),
                        modifier = Modifier.widthIn(min = 48.dp).width(itemWidth).height(48.dp),
                    ) {
                        Icon(MetrolistIconsBrand.Github, contentDescription = text.openGithubProfile)
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(MetrolistIconsBrand.Github, contentDescription = null) },
                        text = { Text(text.openGithubProfile) },
                        enabled = contributor.githubUrl != null,
                        onClick = {
                            contributor.githubUrl?.let(onOpenUrl)
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContributorAvatar(
    contributor: AboutContributor,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    error: Painter? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape: Shape =
        when (contributor.avatarShape) {
            AboutAvatarShape.COOKIE_4_SIDED -> MaterialShapes.Cookie4Sided.toShape()
            AboutAvatarShape.COOKIE_6_SIDED -> MaterialShapes.Cookie6Sided.toShape()
            AboutAvatarShape.COOKIE_9_SIDED -> MaterialShapes.Cookie9Sided.toShape()
            AboutAvatarShape.BURST -> MaterialShapes.Burst.toShape()
            AboutAvatarShape.PUFFY_DIAMOND -> MaterialShapes.PuffyDiamond.toShape()
            AboutAvatarShape.SUNNY -> MaterialShapes.Sunny.toShape()
            AboutAvatarShape.GEM -> MaterialShapes.Gem.toShape()
        }
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.size(sizeDp.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 4.dp,
    ) {
        AsyncImage(
            url = contributor.avatarUrl,
            contentDescription = contributor.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            error = error,
        )
    }
}

@Composable
private fun ContributorsSection(
    contributors: List<AboutContributor>,
    text: AboutScreenText,
    colorScheme: ColorScheme,
    onOpenUrl: (String) -> Unit,
    avatarError: Painter?,
    onContributorAvatarClick: ((AboutContributor) -> Unit)?,
) {
    AboutSection(
        title = text.contributors,
        itemCount = contributors.size,
        colorScheme = colorScheme,
        onClickLabel = { index ->
            if (contributors[index].githubUrl != null) text.openGithubProfile else ""
        },
        itemContent = { index ->
            val contributor = contributors[index]
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ContributorAvatar(
                    contributor = contributor,
                    sizeDp = 48,
                    error = avatarError,
                    onClick = onContributorAvatarClick?.let { callback -> { callback(contributor) } },
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(text = contributor.name, fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                    Text(
                        text = text.roleLabel(contributor.role),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                if (contributor.sponsorUrl != null) {
                    IconButton(
                        onClick = { onOpenUrl(contributor.sponsorUrl) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    MetrolistIcons.Filled.Favorite,
                                    contentDescription = text.sponsorDeveloper,
                                    modifier = Modifier.size(20.dp),
                                    tint = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        onClick = { index -> contributors[index].githubUrl?.let(onOpenUrl) },
    )
}

@Composable
private fun CommunitySection(
    text: AboutScreenText,
    colorScheme: ColorScheme,
    onOpenLink: (AboutCommunityLink) -> Unit,
) {
    AboutSection(
        title = text.communityAndInfo,
        itemCount = aboutCommunityLinks.size,
        colorScheme = colorScheme,
        onClickLabel = { index -> text.communityLabel(aboutCommunityLinks[index].kind) },
        itemContent = { index ->
            val link = aboutCommunityLinks[index]
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector =
                        when (link.kind) {
                            AboutCommunityLinkKind.DISCORD -> MetrolistIconsBrand.Discord
                            AboutCommunityLinkKind.TELEGRAM -> MetrolistIconsBrand.Telegram
                            AboutCommunityLinkKind.REPOSITORY -> MetrolistIconsBrand.Github
                            AboutCommunityLinkKind.LICENSE -> MetrolistIcons.Outlined.Info
                        },
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(text = text.communityLabel(link.kind), fontWeight = FontWeight.SemiBold, color = colorScheme.onSurface)
                    if (link.kind == AboutCommunityLinkKind.LICENSE) {
                        Text(
                            text = text.licenseDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        onClick = { index ->
            onOpenLink(aboutCommunityLinks[index])
        },
    )
}

@Composable
private fun AboutSection(
    title: String,
    itemCount: Int,
    colorScheme: ColorScheme,
    onClickLabel: (Int) -> String,
    itemContent: @Composable (Int) -> Unit,
    onClick: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(itemCount) { index ->
                val shape =
                    RoundedCornerShape(
                        topStart = if (index == 0) 20.dp else 5.dp,
                        topEnd = if (index == 0) 20.dp else 5.dp,
                        bottomStart = if (index == itemCount - 1) 20.dp else 5.dp,
                        bottomEnd = if (index == itemCount - 1) 20.dp else 5.dp,
                    )
                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (onClickLabel(index).isNotEmpty()) {
                                    Modifier.clickable(
                                        onClickLabel = onClickLabel(index),
                                        onClick = { onClick(index) },
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    shape = shape,
                    color = colorScheme.surfaceContainer,
                ) {
                    itemContent(index)
                }
            }
        }
    }
}
