/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.brand_discord
import com.metrolist.shared.generated.resources.brand_telegram
import com.metrolist.shared.generated.resources.community_and_info
import com.metrolist.shared.generated.resources.credits_android_designer
import com.metrolist.shared.generated.resources.credits_android_developer
import com.metrolist.shared.generated.resources.credits_android_lead
import com.metrolist.shared.generated.resources.credits_creator
import com.metrolist.shared.generated.resources.credits_desktop_developer
import com.metrolist.shared.generated.resources.credits_desktop_lead
import com.metrolist.shared.generated.resources.credits_license_desc
import com.metrolist.shared.generated.resources.credits_license_name
import com.metrolist.shared.generated.resources.credits_lyrics_ui_services
import com.metrolist.shared.generated.resources.credits_macos_developer
import com.metrolist.shared.generated.resources.credits_view_repo
import com.metrolist.shared.generated.resources.credits_wearos_designer
import com.metrolist.shared.generated.resources.credits_windows_developer
import com.metrolist.shared.generated.resources.discord_rpc_title
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.ui.settings.stringResource as sharedStringResource

@Composable
fun rememberAboutScreenText(): AboutScreenText =
    AboutScreenText(
        title = sharedStringResource(Res.string.about),
        communityAndInfo = sharedStringResource(Res.string.community_and_info),
        creatorRole = sharedStringResource(Res.string.credits_creator),
        androidLeadRole = sharedStringResource(Res.string.credits_android_lead),
        desktopLeadRole = sharedStringResource(Res.string.credits_desktop_lead),
        discordRichPresenceRole = sharedStringResource(Res.string.discord_rpc_title),
        androidDevelopmentRole = sharedStringResource(Res.string.credits_android_developer),
        desktopDevelopmentRole = sharedStringResource(Res.string.credits_desktop_developer),
        macosDevelopmentRole = sharedStringResource(Res.string.credits_macos_developer),
        windowsDevelopmentRole = sharedStringResource(Res.string.credits_windows_developer),
        lyricsUiServicesRole = sharedStringResource(Res.string.credits_lyrics_ui_services),
        androidDesignerRole = sharedStringResource(Res.string.credits_android_designer),
        wearOsDesignerRole = sharedStringResource(Res.string.credits_wearos_designer),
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
    val customAvatarUrl: String? = null,
    val favoriteSongVideoId: String? = null,
) {
    val avatarUrl: String =
        customAvatarUrl
            ?: githubHandle?.let { "https://github.com/$it.png" }
            ?: error("Contributor $name needs a GitHub handle or customAvatarUrl")
    val githubUrl: String? = githubHandle?.let { "https://github.com/$it" }
}

object AboutContributors {
    val lead: AboutContributor =
        AboutContributor(
            name = "Mo Agamy",
            role = AboutContributorRole.CREATOR,
            githubHandle = "mostafaalagamy",
            sponsorUrl = "https://buymeacoffee.com/mostafaalagamy",
            avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
            favoriteSongVideoId = "Mh2JWGWvy_Y",
        )

    val collaborators: List<AboutContributor> =
        listOf(
            AboutContributor(
                name = "Nyx",
                role = AboutContributorRole.ANDROID_LEAD,
                githubHandle = "nyxiereal",
                websiteUrl = "https://nyx.meowery.eu",
                sponsorUrl = "https://github.com/sponsors/nyxiereal",
                avatarShape = AboutAvatarShape.COOKIE_9_SIDED,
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
                name = "Ibra Al Tabian",
                role = AboutContributorRole.LYRICS_UI_SERVICES,
                githubHandle = "ibratabian17",
                sponsorUrl = "https://ko-fi.com/ibratabian17",
                avatarShape = AboutAvatarShape.SUNNY,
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
                name = "Omar",
                role = AboutContributorRole.ANDROID_DEVELOPMENT,
                githubHandle = "omaawr",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
            ),
            AboutContributor(
                name = "İsot", // For the gods sake pls do not change this.
                role = AboutContributorRole.DESKTOP_DEVELOPMENT,
                githubHandle = "isotjs",
                avatarShape = AboutAvatarShape.GEM,
            ),
            AboutContributor(
                name = "applxcake",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "applxcake",
                sponsorUrl = "https://github.com/sponsors/applxcake",
                avatarShape = AboutAvatarShape.PUFFY_DIAMOND,
            ),
            AboutContributor(
                name = "AlexxBytes",
                role = AboutContributorRole.WINDOWS_DEVELOPMENT,
                githubHandle = "alexxbytes",
                sponsorUrl = "https://github.com/sponsors/alexxbytes",
                avatarShape = AboutAvatarShape.COOKIE_4_SIDED,
            ),
            AboutContributor(
                name = "Tryfle",
                role = AboutContributorRole.MACOS_DEVELOPMENT,
                githubHandle = "Tryflle",
                avatarShape = AboutAvatarShape.BURST,
            ),
            AboutContributor(
                name = "Show",
                role = AboutContributorRole.ANDROID_DESIGNER,
                githubHandle = "showtc",
                avatarShape = AboutAvatarShape.COOKIE_6_SIDED,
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
internal fun CommunitySection(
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

@Composable
fun aboutRoleLabel(contributor: AboutContributor): String = rememberAboutScreenText().roleLabel(contributor.role)
