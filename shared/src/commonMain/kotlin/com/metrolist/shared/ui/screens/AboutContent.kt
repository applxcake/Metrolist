/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.brand_discord
import com.metrolist.shared.generated.resources.brand_telegram
import com.metrolist.shared.generated.resources.community_and_info
import com.metrolist.shared.generated.resources.credits_android_designer
import com.metrolist.shared.generated.resources.credits_android_development
import com.metrolist.shared.generated.resources.credits_android_lead
import com.metrolist.shared.generated.resources.credits_collaborators_section
import com.metrolist.shared.generated.resources.credits_creator
import com.metrolist.shared.generated.resources.credits_desktop_development
import com.metrolist.shared.generated.resources.credits_desktop_lead
import com.metrolist.shared.generated.resources.credits_license_desc
import com.metrolist.shared.generated.resources.credits_license_name
import com.metrolist.shared.generated.resources.credits_lyrics_ui_services
import com.metrolist.shared.generated.resources.credits_macos_development
import com.metrolist.shared.generated.resources.credits_view_repo
import com.metrolist.shared.generated.resources.credits_wearos_designer
import com.metrolist.shared.generated.resources.credits_windows_development
import com.metrolist.shared.generated.resources.discord_rpc_title
import com.metrolist.shared.generated.resources.open_github_profile
import com.metrolist.shared.generated.resources.sponsor_developer
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.ui.settings.stringResource as sharedStringResource

@Composable
fun rememberAboutScreenText(): AboutScreenText =
    AboutScreenText(
        title = sharedStringResource(Res.string.about),
        contributors = sharedStringResource(Res.string.credits_collaborators_section),
        communityAndInfo = sharedStringResource(Res.string.community_and_info),
        creatorRole = sharedStringResource(Res.string.credits_creator),
        androidLeadRole = sharedStringResource(Res.string.credits_android_lead),
        desktopLeadRole = sharedStringResource(Res.string.credits_desktop_lead),
        discordRichPresenceRole = sharedStringResource(Res.string.discord_rpc_title),
        androidDevelopmentRole = sharedStringResource(Res.string.credits_android_development),
        desktopDevelopmentRole = sharedStringResource(Res.string.credits_desktop_development),
        macosDevelopmentRole = sharedStringResource(Res.string.credits_macos_development),
        windowsDevelopmentRole = sharedStringResource(Res.string.credits_windows_development),
        lyricsUiServicesRole = sharedStringResource(Res.string.credits_lyrics_ui_services),
        androidDesignerRole = sharedStringResource(Res.string.credits_android_designer),
        wearOsDesignerRole = sharedStringResource(Res.string.credits_wearos_designer),
        openGithubProfile = sharedStringResource(Res.string.open_github_profile),
        sponsorDeveloper = sharedStringResource(Res.string.sponsor_developer),
        discord = sharedStringResource(Res.string.brand_discord),
        telegram = sharedStringResource(Res.string.brand_telegram),
        viewRepository = sharedStringResource(Res.string.credits_view_repo),
        license = sharedStringResource(Res.string.credits_license_name),
        licenseDescription = sharedStringResource(Res.string.credits_license_desc),
    )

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
                favoriteSongVideoId = "sXFdPQdk8Xw",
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
                githubHandle = "omaawr",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
            ),
            AboutContributor(
                name = "Alessio Attilio",
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "kairosci",
                websiteUrl = "https://web.kairosci.dev",
                sponsorUrl = "https://github.com/sponsors/kairosci",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
            ),
            AboutContributor(
                name = "İsmail",
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "isotjs",
                avatarShape = AboutAvatarShape.GEM,
                favoriteSongVideoId = "z55_aDeDykk",
            ),
            AboutContributor(
                name = "applxcake",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "applxcake",
                sponsorUrl = "https://github.com/sponsors/applxcake",
                avatarShape = AboutAvatarShape.PUFFY_DIAMOND,
            ),
            AboutContributor(
                name = "Tryfle",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "Tryflle",
                avatarShape = AboutAvatarShape.BURST,
                favoriteSongVideoId = "iJJMxfznf6o",
            ),
            AboutContributor(
                name = "AlexxBytes",
                role = AboutContributorRole.WINDOWS_DEVELOPMENT,
                githubHandle = "alexxbytes",
                sponsorUrl = "https://github.com/sponsors/alexxbytes",
                avatarShape = AboutAvatarShape.COOKIE_4_SIDED,
                favoriteSongVideoId = "kmioyMNkgx4",
            ),
            AboutContributor(
                name = "Ibra Al Tabian",
                role = AboutContributorRole.LYRICS_UI_SERVICES,
                githubHandle = "ibratabian17",
                sponsorUrl = "https://ko-fi.com/ibratabian17",
                avatarShape = AboutAvatarShape.SUNNY,
            ),
            AboutContributor(
                name = "Show",
                role = AboutContributorRole.ANDROID_DESIGNER,
                githubHandle = "showtc",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                favoriteSongVideoId = "3m6NBnqLc-g",
            ),
            AboutContributor(
                name = "YouGames",
                role = AboutContributorRole.WEAROS_DESIGNER,
                customAvatarUrl =
                    "https://cdn.discordapp.com/avatars/763209493072052238/9c91cdbb0d0c26ca2d93bfc7366e9cd5.webp?size=1024",
                avatarShape = AboutAvatarShape.BURST,
            ),
        )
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
    val openGithubProfile: String,
    val sponsorDeveloper: String,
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

@Composable
fun AboutContent(
    text: AboutScreenText,
    appName: String,
    version: String,
    platformLabel: String,
    logo: Painter,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    showTitle: Boolean = false,
    debugLabel: String? = null,
    avatarError: Painter? = null,
    onLogoClick: (() -> Unit)? = null,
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
            onLogoClick = onLogoClick,
        )

        Spacer(Modifier.height(32.dp))

        ContributorsSection(
            contributors = AboutContributors.all,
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
    onLogoClick: (() -> Unit)?,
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
                modifier =
                    Modifier
                        .size(64.dp)
                        .then(if (onLogoClick != null) Modifier.clickable(onClick = onLogoClick) else Modifier),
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
