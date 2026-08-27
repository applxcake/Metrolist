/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.ColorScheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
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
    val contributionCount: Int = 0,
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
                sponsorUrl = "https://buymeacoffee.com/mostafaalagamy",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
                favoriteSongVideoId = "Mh2JWGWvy_Y",
                contributionCount = 1070,
            ),
            AboutContributor(
                name = "Nyx",
                role = AboutContributorRole.ANDROID_LEAD,
                githubHandle = "nyxiereal",
                websiteUrl = "https://nyx.meowery.eu",
                sponsorUrl = "https://github.com/sponsors/nyxiereal",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
                favoriteSongVideoId = "zselaN6zPXw",
                contributionCount = 465,
            ),
            AboutContributor(
                name = "Lamp",
                role = AboutContributorRole.DESKTOP_LEAD,
                githubHandle = "l6t9",
                websiteUrl = "https://lamp.delivery",
                sponsorUrl = "https://github.com/sponsors/l6t9",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
                favoriteSongVideoId = "sXFdPQdk8Xw",
                contributionCount = 282,
            ),
            AboutContributor(
                name = "Adriel O'Connel",
                role = AboutContributorRole.DISCORD_RICH_PRESENCE,
                githubHandle = "adrielGGmotion",
                sponsorUrl = "https://github.com/sponsors/adrielGGmotion",
                avatarShape = AboutAvatarShape.COOKIE_4_SIDED,
                favoriteSongVideoId = "m2zUrruKjDQ",
                contributionCount = 155,
            ),
            AboutContributor(
                name = "Ibra Al Tabian",
                role = AboutContributorRole.LYRICS_UI_SERVICES,
                githubHandle = "ibratabian17",
                sponsorUrl = "https://ko-fi.com/ibratabian17",
                avatarShape = AboutAvatarShape.SUNNY,
                contributionCount = 193,
            ),
            AboutContributor(
                name = "Alessio Attilio",
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "kairosci",
                websiteUrl = "https://web.kairosci.dev",
                sponsorUrl = "https://github.com/sponsors/kairosci",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 143,
            ),
            AboutContributor(
                name = "Omar",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "omaawr",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 127,
            ),
            AboutContributor(
                name = "İsmail",
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "isotjs",
                avatarShape = AboutAvatarShape.GEM,
                favoriteSongVideoId = "z55_aDeDykk",
                contributionCount = 122,
            ),
            AboutContributor(
                name = "Mickael81",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "Mickael81",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 88,
            ),
            AboutContributor(
                name = "lucasmz-dev",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "lucasmz-dev",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 78,
            ),
            AboutContributor(
                name = "applxcake",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "applxcake",
                sponsorUrl = "https://github.com/sponsors/applxcake",
                avatarShape = AboutAvatarShape.PUFFY_DIAMOND,
                contributionCount = 53,
            ),
            AboutContributor(
                name = "Valer100",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "Valer100",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 58,
            ),
            AboutContributor(
                name = "airon90",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "airon90",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 57,
            ),
            AboutContributor(
                name = "AlexxBytes",
                role = AboutContributorRole.WINDOWS_DEVELOPMENT,
                githubHandle = "alexxbytes",
                sponsorUrl = "https://github.com/sponsors/alexxbytes",
                avatarShape = AboutAvatarShape.COOKIE_4_SIDED,
                favoriteSongVideoId = "kmioyMNkgx4",
                contributionCount = 15,
            ),
            AboutContributor(
                name = "Tryfle",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "Tryflle",
                avatarShape = AboutAvatarShape.BURST,
                favoriteSongVideoId = "iJJMxfznf6o",
                contributionCount = 10,
            ),
            AboutContributor(
                name = "Show",
                role = AboutContributorRole.ANDROID_DESIGNER,
                githubHandle = "showtc",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                favoriteSongVideoId = "3m6NBnqLc-g",
                contributionCount = 2,
            ),
            AboutContributor(
                name = "YouGames",
                role = AboutContributorRole.WEAROS_DESIGNER,
                customAvatarUrl =
                    "https://cdn.discordapp.com/avatars/763209493072052238/9c91cdbb0d0c26ca2d93bfc7366e9cd5.webp?size=1024",
                avatarShape = AboutAvatarShape.BURST,
                contributionCount = 1,
            ),
            AboutContributor(
                name = "Max",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "maximillions-dev",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
                contributionCount = 4,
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

        Spacer(Modifier.height(24.dp))

        ContributorWordCloud(
            contributors = AboutContributors.all,
            text = text,
            colorScheme = colorScheme,
            logo = logo,
            onOpenUrl = onOpenUrl,
            avatarError = avatarError,
            onContributorAvatarClick = onContributorAvatarClick,
            onLogoClick = onLogoClick,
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

@Composable
private fun ContributorWordCloud(
    contributors: List<AboutContributor>,
    text: AboutScreenText,
    colorScheme: ColorScheme,
    logo: Painter,
    onOpenUrl: (String) -> Unit,
    avatarError: Painter?,
    onContributorAvatarClick: ((AboutContributor) -> Unit)?,
    onLogoClick: (() -> Unit)?,
) {
    val sortedContributors = contributors.sortedByDescending { it.contributionCount }
    val maxCount = sortedContributors.firstOrNull()?.contributionCount ?: 1
    val minCount = sortedContributors.lastOrNull()?.contributionCount ?: 1

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlowRow(
            modifier = Modifier.padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.Center,
        ) {
            sortedContributors.take(5).forEach { contributor ->
                CloudName(
                    contributor = contributor,
                    maxCount = maxCount,
                    minCount = minCount,
                    colorScheme = colorScheme,
                    onClick = { (contributor.sponsorUrl ?: contributor.githubUrl)?.let(onOpenUrl) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
            ) {
                sortedContributors.drop(5).take(4).forEach { contributor ->
                    CloudName(
                        contributor = contributor,
                        maxCount = maxCount,
                        minCount = minCount,
                        colorScheme = colorScheme,
                        onClick = { (contributor.sponsorUrl ?: contributor.githubUrl)?.let(onOpenUrl) },
                    )
                }
            }

            Box(
                modifier =
                    Modifier
                        .size(152.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceContainerHigh)
                        .then(
                            if (onLogoClick != null) Modifier.clickable(onClick = onLogoClick) else Modifier,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = logo,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorScheme.primary, BlendMode.SrcIn),
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.25f
                                scaleY = 1.25f
                            },
                )
            }

            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
            ) {
                sortedContributors.drop(9).take(4).forEach { contributor ->
                    CloudName(
                        contributor = contributor,
                        maxCount = maxCount,
                        minCount = minCount,
                        colorScheme = colorScheme,
                        onClick = { (contributor.sponsorUrl ?: contributor.githubUrl)?.let(onOpenUrl) },
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.Center,
        ) {
            sortedContributors.drop(13).forEach { contributor ->
                CloudName(
                    contributor = contributor,
                    maxCount = maxCount,
                    minCount = minCount,
                    colorScheme = colorScheme,
                    onClick = { (contributor.sponsorUrl ?: contributor.githubUrl)?.let(onOpenUrl) },
                )
            }
        }
    }
}

@Composable
private fun CloudName(
    contributor: AboutContributor,
    maxCount: Int,
    minCount: Int,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    val range = maxCount - minCount
    val normalized = if (range > 0) (contributor.contributionCount - minCount).toFloat() / range else 0.5f
    val fontSize = (14 + normalized * 22).sp

    Text(
        text = contributor.name,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        color = colorScheme.onSurface.copy(alpha = 0.8f),
        modifier =
            Modifier
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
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
