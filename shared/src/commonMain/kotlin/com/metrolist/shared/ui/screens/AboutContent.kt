/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.authors_contributions
import com.metrolist.shared.generated.resources.brand_discord
import com.metrolist.shared.generated.resources.brand_telegram
import com.metrolist.shared.generated.resources.community_and_info
import com.metrolist.shared.generated.resources.credits_android_designer
import com.metrolist.shared.generated.resources.credits_android_developer
import com.metrolist.shared.generated.resources.credits_android_lead
import com.metrolist.shared.generated.resources.credits_collaborators_section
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
import com.metrolist.shared.generated.resources.open_github_profile
import com.metrolist.shared.generated.resources.open_website
import com.metrolist.shared.generated.resources.sponsor_developer
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.pluralStringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import com.metrolist.shared.ui.settings.stringResource as sharedStringResource

@Serializable
private data class GitHubContributorEntry(
    val login: String,
    val contributions: Int,
)

private val githubJson = Json { ignoreUnknownKeys = true }

/** Baseline contribution counts compiled from repository history.
 * Populated dynamically from remote repositories via [fetchGitHubContributionCounts]. */
val baselineContributionCounts: Map<String, Int> = emptyMap()

/** Fetches the contribution counts for a single GitHub repository.
 * Returns a map of lowercase login to contribution count. */
private suspend fun fetchRepoContributions(
    client: HttpClient,
    repo: String,
): Map<String, Int> {
    val url = "https://api.github.com/repos/$repo/contributors?per_page=100"
    val response =
        client.get(url) {
            header("Accept", "application/vnd.github+json")
            header("X-GitHub-Api-Version", "2022-11-28")
            header("User-Agent", "MetrolistApp")
        }
    return githubJson
        .decodeFromString<List<GitHubContributorEntry>>(response.bodyAsText())
        .associate { it.login.lowercase() to it.contributions }
}

/** Fetches and sums contribution counts across MetrolistGroup/Metrolist (legacy) and
 * MetrolistGroup/Metrolist-KMP (current), returning a map of lowercase GitHub handle
 * to total contribution count. Merges on top of [baselineContributionCounts]. */
internal suspend fun fetchGitHubContributionCounts(): Map<String, Int> =
    withContext(Dispatchers.Default) {
        val result = baselineContributionCounts.toMutableMap()
        runCatching {
            val client = createHttpClient()
            val legacy = runCatching { fetchRepoContributions(client, "MetrolistGroup/Metrolist") }.getOrDefault(emptyMap())
            val current = runCatching { fetchRepoContributions(client, "MetrolistGroup/Metrolist-KMP") }.getOrDefault(emptyMap())

            val apiMerged =
                (legacy.keys + current.keys).toSet().associateWith { login ->
                    (legacy[login] ?: 0) + (current[login] ?: 0)
                }
            apiMerged.forEach { (login, count) ->
                val base = baselineContributionCounts[login] ?: 0
                result[login] = maxOf(base, count)
            }
        }
        result
    }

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
        androidDevelopmentRole = sharedStringResource(Res.string.credits_android_developer),
        desktopDevelopmentRole = sharedStringResource(Res.string.credits_desktop_developer),
        macosDevelopmentRole = sharedStringResource(Res.string.credits_macos_developer),
        windowsDevelopmentRole = sharedStringResource(Res.string.credits_windows_developer),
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
    val customAvatarUrl: String? = null,
    val orbitLayer: Int? = null,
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
            ),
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
                orbitLayer = 1,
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

// region Team Tab

@Composable
fun TeamTabContent(
    logo: Painter,
    colorScheme: ColorScheme,
    contentPadding: PaddingValues,
    onLogoClick: () -> Unit,
    onContributorClick: (AboutContributor) -> Unit,
    contributionCounts: Map<String, Int> = emptyMap(),
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        GalaxyOrbitSystem(
            contributors = AboutContributors.all,
            logo = logo,
            colorScheme = colorScheme,
            onContributorClick = onContributorClick,
            onLogoClick = onLogoClick,
            contributionCounts = contributionCounts,
        )
    }
}

@Composable
internal fun GalaxyBackground(colorScheme: ColorScheme) {
    val stars = remember { generateGalaxyStars(count = 120) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(color = colorScheme.surface)

                        drawCircle(
                            brush =
                                Brush.radialGradient(
                                    0.0f to colorScheme.primary.copy(alpha = 0.06f),
                                    0.4f to colorScheme.primaryContainer.copy(alpha = 0.03f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * 0.3f, size.height * 0.4f),
                                    radius = size.width * 0.5f,
                                ),
                            center = Offset(size.width * 0.3f, size.height * 0.4f),
                            radius = size.width * 0.5f,
                        )

                        drawCircle(
                            brush =
                                Brush.radialGradient(
                                    0.0f to colorScheme.tertiary.copy(alpha = 0.04f),
                                    0.5f to colorScheme.tertiaryContainer.copy(alpha = 0.02f),
                                    1.0f to Color.Transparent,
                                    center = Offset(size.width * 0.7f, size.height * 0.6f),
                                    radius = size.width * 0.4f,
                                ),
                            center = Offset(size.width * 0.7f, size.height * 0.6f),
                            radius = size.width * 0.4f,
                        )

                        stars.forEach { star ->
                            drawCircle(
                                color = Color.White.copy(alpha = star.alpha),
                                radius = star.sizeDp.dp.toPx(),
                                center = Offset(star.x * size.width, star.y * size.height),
                            )
                        }
                    },
        )
    }
}

private data class GalaxyStar(
    val x: Float,
    val y: Float,
    val sizeDp: Float,
    val alpha: Float,
)

private fun generateGalaxyStars(count: Int): List<GalaxyStar> =
    List(count) { index ->
        val random = kotlin.random.Random(index * 4999 + 31)
        GalaxyStar(
            x = random.nextFloat(),
            y = random.nextFloat(),
            sizeDp = 0.5f + random.nextFloat() * 1.5f,
            alpha = 0.1f + random.nextFloat() * 0.5f,
        )
    }

@Composable
private fun GalaxyOrbitSystem(
    contributors: List<AboutContributor>,
    logo: Painter,
    colorScheme: ColorScheme,
    onContributorClick: (AboutContributor) -> Unit,
    onLogoClick: () -> Unit,
    contributionCounts: Map<String, Int> = emptyMap(),
) {
    val orbits = remember(contributors, contributionCounts) { distributeToOrbits(contributors, contributionCounts) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val maxWidthPx = constraints.maxWidth.toFloat()
        val maxHeightPx = constraints.maxHeight.toFloat()
        val maxRadiusPx = min(maxWidthPx, maxHeightPx) / 2f

        val layout =
            computeOrbitLayout(
                maxRadiusPx = maxRadiusPx,
                logoHalfPx = with(density) { 50.dp.toPx() },
                ringCounts = orbits.map { it.size },
                targetDiameterPx = with(density) { 64.dp.toPx() },
                minDiameterPx = with(density) { 40.dp.toPx() },
                clearancePx = with(density) { 20.dp.toPx() },
            )

        val displayOrbits =
            remember(orbits, layout.ringCounts) {
                val flat = orbits.flatten()
                val result = mutableListOf<List<AboutContributor>>()
                var cursor = 0
                for (count in layout.ringCounts) {
                    result.add(flat.subList(cursor, cursor + count))
                    cursor += count
                }
                result
            }

        displayOrbits.forEachIndexed { orbitIndex, _ ->
            OrbitalTrack(
                radius = with(density) { layout.radiiPx[orbitIndex].toDp() },
                colorScheme = colorScheme,
            )
        }

        Box(
            modifier =
                Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onLogoClick)
                    .drawBehind {
                        drawCircle(
                            brush =
                                Brush.radialGradient(
                                    0.0f to colorScheme.primary.copy(alpha = 0.3f),
                                    0.5f to colorScheme.primary.copy(alpha = 0.1f),
                                    1.0f to Color.Transparent,
                                    radius = size.width * 1.5f,
                                ),
                            radius = size.width * 1.5f,
                        )
                    },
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
                            scaleX = 1.15f
                            scaleY = 1.15f
                        },
            )
        }

        displayOrbits.forEachIndexed { orbitIndex, orbitContributors ->
            val avatarD = with(density) { layout.avatarDiameterPx.toDp() }
            val durationMillis = (40000 + orbitIndex * 15000)
            val reversed = orbitIndex % 2 == 1
            val phaseOffset = orbitIndex * 30f

            val transition = rememberInfiniteTransition(label = "orbit_$orbitIndex")
            val angle by
                transition.animateFloat(
                    initialValue = 0f,
                    targetValue = if (reversed) -360f else 360f,
                    animationSpec =
                        infiniteRepeatable(
                            animation =
                                tween(
                                    durationMillis = durationMillis,
                                    easing = LinearEasing,
                                ),
                        ),
                    label = "angle_$orbitIndex",
                )

            val angleStep = 360f / orbitContributors.size

            orbitContributors.forEachIndexed { indexInOrbit, contributor ->
                val contributorAngle = angle + phaseOffset + indexInOrbit * angleStep
                val rad = contributorAngle * PI / 180.0
                val radiusPx = layout.radiiPx[orbitIndex]

                ContributorAvatar(
                    contributor = contributor,
                    colorScheme = colorScheme,
                    avatarDiameter = avatarD,
                    modifier =
                        Modifier.graphicsLayer {
                            translationX = radiusPx * cos(rad).toFloat()
                            translationY = radiusPx * sin(rad).toFloat()
                        },
                    onClick = { onContributorClick(contributor) },
                )
            }
        }
    }
}

@Composable
private fun ContributorAvatar(
    contributor: AboutContributor,
    colorScheme: ColorScheme,
    avatarDiameter: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val glowDiameter = avatarDiameter + 4.dp
    val imageDiameter = avatarDiameter - 6.dp
    Box(
        modifier =
            modifier
                .size(avatarDiameter)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(glowDiameter)
                    .clip(CircleShape)
                    .background(
                        brush =
                            Brush.radialGradient(
                                0.0f to colorScheme.primary.copy(alpha = 0.4f),
                                0.7f to colorScheme.primary.copy(alpha = 0.15f),
                                1.0f to Color.Transparent,
                            ),
                    ),
        )

        AsyncImage(
            url = contributor.avatarUrl,
            modifier =
                Modifier
                    .size(imageDiameter)
                    .clip(CircleShape),
            contentDescription = contributor.name,
            shape = CircleShape,
        )
    }
}

@Composable
private fun OrbitalTrack(
    radius: Dp,
    colorScheme: ColorScheme,
) {
    Box(
        modifier =
            Modifier
                .size(radius * 2)
                .drawBehind {
                    drawCircle(
                        color = colorScheme.onSurface.copy(alpha = 0.06f),
                        center = center,
                        radius = radius.toPx(),
                        style =
                            Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 8.dp.toPx())),
                            ),
                    )
                },
    )
}

private data class OrbitLayout(
    val radiiPx: FloatArray,
    val avatarDiameterPx: Float,
    val ringCounts: List<Int>,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as OrbitLayout

        if (avatarDiameterPx != other.avatarDiameterPx) return false
        if (!radiiPx.contentEquals(other.radiiPx)) return false
        if (ringCounts != other.ringCounts) return false

        return true
    }

    override fun hashCode(): Int {
        var result = avatarDiameterPx.hashCode()
        result = 31 * result + radiiPx.contentHashCode()
        result = 31 * result + ringCounts.hashCode()
        return result
    }
}

private fun computeOrbitLayout(
    maxRadiusPx: Float,
    logoHalfPx: Float,
    ringCounts: List<Int>,
    targetDiameterPx: Float,
    minDiameterPx: Float,
    clearancePx: Float,
): OrbitLayout {
    require(ringCounts.isNotEmpty() && ringCounts.all { it >= 1 })
    require(targetDiameterPx >= minDiameterPx && minDiameterPx > 0f)

    val counts = ringCounts.toMutableList()

    fun sameRingChord(
        radius: Float,
        count: Int,
    ): Float = 2f * radius * sin(PI.toFloat() / count)

    fun radiiFor(diameter: Float): FloatArray {
        val initialRadius = logoHalfPx + clearancePx + diameter / 2f
        val step = diameter + clearancePx
        return FloatArray(counts.size) { i -> initialRadius + i * step }
    }

    fun feasible(diameter: Float): Boolean {
        val radii = radiiFor(diameter)
        if (radii.last() + diameter / 2f + clearancePx > maxRadiusPx) return false
        for (i in counts.indices) {
            if (sameRingChord(radii[i], counts[i]) < diameter) return false
        }
        return true
    }

    var diameter = targetDiameterPx
    while (diameter > minDiameterPx && !feasible(diameter)) {
        diameter -= 2f
    }
    while (counts.size > 1 && !feasible(diameter)) {
        val last = counts.removeAt(counts.size - 1)
        counts[counts.size - 1] = counts[counts.size - 1] + last
        diameter = targetDiameterPx
        while (diameter > minDiameterPx && !feasible(diameter)) {
            diameter -= 2f
        }
    }
    val absoluteFloor = minDiameterPx * 0.25f
    while (!feasible(diameter)) {
        diameter -= 1f
        if (diameter <= absoluteFloor) break
    }

    return OrbitLayout(radiiFor(diameter), diameter, counts.toList())
}

private fun distributeToOrbits(
    contributors: List<AboutContributor>,
    contributionCounts: Map<String, Int>,
): List<List<AboutContributor>> {
    val byContribution =
        contributors.sortedByDescending { c ->
            contributionCounts[c.githubHandle?.lowercase()] ?: 0
        }
    val mobile = byContribution.filter { it.orbitLayer == null }

    val total = contributors.size
    val layerCount =
        when {
            total <= 6 -> 1
            total <= 11 -> 2
            total <= 18 -> 3
            else -> 4
        }

    val layers = MutableList(layerCount) { mutableListOf<AboutContributor>() }
    byContribution.filter { it.orbitLayer != null }.forEach { contributor ->
        val index = ((contributor.orbitLayer ?: 1) - 1).coerceIn(0, layerCount - 1)
        layers[index].add(contributor)
    }

    val targetPerLayer = (total + layerCount - 1) / layerCount
    var cursor = 0
    layers.forEachIndexed { index, list ->
        val need = targetPerLayer - list.size
        if (need > 0) {
            val take = minOf(need, mobile.size - cursor)
            if (take > 0) {
                layers[index] = (list + mobile.subList(cursor, cursor + take)).toMutableList()
                cursor += take
            }
        }
    }

    return layers.map { it.toList() }
}

// endregion

// region Info Tab

@Composable
fun InfoTabContent(
    appName: String,
    version: String,
    platformLabel: String,
    debugLabel: String?,
    text: AboutScreenText,
    colorScheme: ColorScheme,
    contentPadding: PaddingValues,
    onOpenCommunityLink: (AboutCommunityLink) -> Unit,
    onAppNameClick: () -> Unit = {},
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = appName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = colorScheme.onSurface,
            letterSpacing = (-0.5).sp,
            modifier = Modifier.clickable(onClick = onAppNameClick),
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

        Spacer(Modifier.height(16.dp))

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
    containerColor: Color,
    contentColor: Color,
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

// endregion

// region Info Sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorInfoSheet(
    contributor: AboutContributor,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    contributionCount: Int? = null,
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden)
    val roleLabel =
        when (contributor.role) {
            AboutContributorRole.CREATOR -> sharedStringResource(Res.string.credits_creator)
            AboutContributorRole.ANDROID_LEAD -> sharedStringResource(Res.string.credits_android_lead)
            AboutContributorRole.DESKTOP_LEAD -> sharedStringResource(Res.string.credits_desktop_lead)
            AboutContributorRole.DISCORD_RICH_PRESENCE -> sharedStringResource(Res.string.discord_rpc_title)
            AboutContributorRole.ANDROID_DEVELOPMENT -> sharedStringResource(Res.string.credits_android_developer)
            AboutContributorRole.DESKTOP_DEVELOPMENT -> sharedStringResource(Res.string.credits_desktop_developer)
            AboutContributorRole.MACOS_DEVELOPMENT -> sharedStringResource(Res.string.credits_macos_developer)
            AboutContributorRole.WINDOWS_DEVELOPMENT -> sharedStringResource(Res.string.credits_windows_developer)
            AboutContributorRole.LYRICS_UI_SERVICES -> sharedStringResource(Res.string.credits_lyrics_ui_services)
            AboutContributorRole.ANDROID_DESIGNER -> sharedStringResource(Res.string.credits_android_designer)
            AboutContributorRole.WEAROS_DESIGNER -> sharedStringResource(Res.string.credits_wearos_designer)
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                url = contributor.avatarUrl,
                modifier =
                    Modifier
                        .size(80.dp)
                        .clip(CircleShape),
                contentDescription = contributor.name,
                shape = CircleShape,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = contributor.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = roleLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant,
            )

            if (contributionCount != null) {
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pluralStringResource(Res.plurals.authors_contributions, contributionCount, contributionCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                contributor.websiteUrl?.let { url ->
                    Surface(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clickable { onOpenUrl(url) },
                        shape = MaterialTheme.shapes.medium,
                        color = colorScheme.tertiaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.Outlined.Language,
                                contentDescription = null,
                                tint = colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sharedStringResource(Res.string.open_website),
                                color = colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                contributor.githubUrl?.let { url ->
                    Surface(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clickable { onOpenUrl(url) },
                        shape = MaterialTheme.shapes.medium,
                        color = colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = MetrolistIconsBrand.Github,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sharedStringResource(Res.string.open_github_profile),
                                color = colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                contributor.sponsorUrl?.let { url ->
                    Surface(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clickable { onOpenUrl(url) },
                        shape = MaterialTheme.shapes.medium,
                        color = colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = sharedStringResource(Res.string.sponsor_developer),
                                color = colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// endregion
