/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import coil3.compose.AsyncImage
import com.metrolist.android.BuildConfig
import com.metrolist.android.LocalPlayerConnection
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.discord.openDiscordUrl
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

private data class Contributor(
    val name: String,
    val roleRes: Int,
    val githubHandle: String,
    val avatarUrl: String = "https://github.com/$githubHandle.png",
    val githubUrl: String = "https://github.com/$githubHandle",
    val sponsorUrl: String? = null,
    val polygon: RoundedPolygon? = null,
    val favoriteSongVideoId: String? = null,
)

private data class CommunityLink(
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val url: String,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val leadDeveloper =
    Contributor(
        name = "Nyx",
        roleRes = R.string.credits_android_lead,
        githubHandle = "nyxiereal",
        sponsorUrl = "https://github.com/sponsors/nyxiereal",
        polygon = MaterialShapes.Cookie9Sided,
        favoriteSongVideoId = "zselaN6zPXw",
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val collaborators =
    listOf(
        Contributor(
            name = "Mo Agamy",
            roleRes = R.string.credits_creator,
            githubHandle = "mostafaalagamy",
            sponsorUrl = "https://github.com/sponsors/mostafaalagamy",
            polygon = MaterialShapes.Cookie9Sided,
            favoriteSongVideoId = "Mh2JWGWvy_Y",
        ),
        Contributor(
            name = "Lamp",
            roleRes = R.string.credits_desktop_lead,
            githubHandle = "l6t9",
            sponsorUrl = "https://github.com/sponsors/l6t9",
            polygon = MaterialShapes.Cookie9Sided,
        ),
        Contributor(
            name = "Adriel O'Connel",
            roleRes = R.string.credits_discord_rpc,
            githubHandle = "adrielGGmotion",
            sponsorUrl = "https://github.com/sponsors/adrielGGmotion",
            polygon = MaterialShapes.Cookie4Sided,
            favoriteSongVideoId = "m2zUrruKjDQ",
        ),
        Contributor("Omar", R.string.credits_development_support, "omardotdev"),
        Contributor("İsmail TİRYAKİ", R.string.credits_development_support, "isotjs"),
        Contributor("Tryfle", R.string.credits_macos_development, "Tryflle"),
        Contributor("applxcake", R.string.credits_macos_development, "applxcake"),
        Contributor("Ibra Al Tabian", R.string.credits_lyrics_ui_services, "ibratabian17"),
    )

private val communityLinks =
    listOf(
        CommunityLink(R.string.credits_discord, MetrolistIconsBrand.Discord, "https://discord.com/invite/zrdbeRG2Mt"),
        CommunityLink(R.string.credits_telegram, MetrolistIconsBrand.Telegram, "https://t.me/metrolistapp"),
        CommunityLink(R.string.credits_view_repo, MetrolistIconsBrand.Github, "https://github.com/MetrolistGroup/Metrolist"),
        CommunityLink(
            R.string.credits_license_name,
            MetrolistIcons.Outlined.Info,
            "https://github.com/MetrolistGroup/Metrolist/blob/main/LICENSE",
        ),
    )

private fun handleEasterEggClick(
    clickCount: Int,
    favoriteSongVideoId: String?,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    playerConnection: PlayerConnection?,
    wannaPlayStr: String,
    yeahStr: String,
    onCountUpdate: (Int) -> Unit,
) {
    if (favoriteSongVideoId != null) {
        val newCount = clickCount + 1
        onCountUpdate(newCount)
        if (newCount >= 3) {
            onCountUpdate(0)
            coroutineScope.launch {
                val result =
                    snackbarHostState.showSnackbar(
                        message = wannaPlayStr,
                        actionLabel = yeahStr,
                        duration = SnackbarDuration.Short,
                    )
                if (result == SnackbarResult.ActionPerformed) {
                    // Not implemented in this version to avoid complex dependency matching
                    // playerConnection?.playQueue(...)
                }
            }
        }
    }
}

@Composable
private fun ContributorAvatar(
    avatarUrl: String,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val fallback = painterResource(R.drawable.ic_launcher_monochrome)
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.size(sizeDp.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 4.dp,
    ) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            placeholder = fallback,
            fallback = fallback,
            error = fallback,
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
            onClick = { runCatching { uriHandler.openUri("https://nyx.meowery.eu") } },
            modifier = Modifier.weight(1f).height(48.dp),
        ) {
            Icon(MetrolistIcons.Outlined.Language, contentDescription = stringResource(R.string.open_website))
        }
        FilledTonalButton(
            onClick = { runCatching { uriHandler.openUri(leadDeveloper.githubUrl) } },
            modifier = Modifier.weight(1f).height(48.dp),
        ) {
            Icon(MetrolistIconsBrand.Github, contentDescription = stringResource(R.string.open_github_profile))
        }
        FilledTonalButton(
            onClick = { runCatching { uriHandler.openUri(requireNotNull(leadDeveloper.sponsorUrl)) } },
            modifier = Modifier.weight(1f).height(48.dp),
        ) {
            Icon(MetrolistIcons.Filled.Favorite, contentDescription = stringResource(R.string.sponsor_developer))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val playerConnection = LocalPlayerConnection.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val wannaPlayStr = stringResource(R.string.wanna_play_favorite_song)
    val yeahStr = stringResource(R.string.yeah)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(stringResource(R.string.about))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 24.dp + miniPlayerInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // App Header Section
            ElevatedCard(
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                        painter = painterResource(R.drawable.ic_launcher_monochrome),
                        contentDescription = stringResource(R.string.metrolist),
                        colorFilter =
                            ColorFilter.tint(
                                color = MaterialTheme.colorScheme.primary,
                                blendMode = BlendMode.SrcIn,
                            ),
                        modifier = Modifier.size(64.dp),
                    )

                    Spacer(Modifier.width(20.dp))

                    Column {
                        val metrolistName =
                            stringResource(R.string.metrolist)
                                .lowercase(Locale.ROOT)
                                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

                        Text(
                            text = metrolistName,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            letterSpacing = (-0.5).sp,
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            ) {
                                Text(
                                    text = BuildConfig.VERSION_NAME,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            ) {
                                Text(
                                    text =
                                        android.os.Build.SUPPORTED_ABIS
                                            .firstOrNull()
                                            ?.uppercase() ?: stringResource(R.string.unknown),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }

                            if (BuildConfig.DEBUG) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.build_type_debug),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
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
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                        var leadClickCount by remember(leadDeveloper.name) { mutableIntStateOf(0) }

                        ContributorAvatar(
                            avatarUrl = leadDeveloper.avatarUrl,
                            sizeDp = 110,
                            shape = leadDeveloper.polygon?.toShape() ?: CircleShape,
                            contentDescription = leadDeveloper.name,
                            onClick = {
                                handleEasterEggClick(
                                    clickCount = leadClickCount,
                                    favoriteSongVideoId = leadDeveloper.favoriteSongVideoId,
                                    coroutineScope = coroutineScope,
                                    snackbarHostState = snackbarHostState,
                                    playerConnection = playerConnection,
                                    wannaPlayStr = wannaPlayStr,
                                    yeahStr = yeahStr,
                                    onCountUpdate = { leadClickCount = it },
                                )
                            },
                        )

                        Column(
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = leadDeveloper.name,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.5).sp,
                            )
                            Text(
                                text = stringResource(leadDeveloper.roleRes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    DeveloperSocials(uriHandler)

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = { runCatching { uriHandler.openUri(requireNotNull(leadDeveloper.sponsorUrl)) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    ) {
                        Icon(MetrolistIcons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.sponsor_android_development), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            // Collaborators section
            Material3SettingsGroup(
                title = stringResource(R.string.credits_collaborators_section),
                items =
                    collaborators.map { contributor ->
                        Material3SettingsItem(
                            leadingContent = {
                                var clickCount by remember(contributor.name) { mutableIntStateOf(0) }
                                ContributorAvatar(
                                    avatarUrl = contributor.avatarUrl,
                                    sizeDp = 48,
                                    shape = contributor.polygon?.toShape() ?: CircleShape,
                                    contentDescription = contributor.name,
                                    onClick = {
                                        handleEasterEggClick(
                                            clickCount = clickCount,
                                            favoriteSongVideoId = contributor.favoriteSongVideoId,
                                            coroutineScope = coroutineScope,
                                            snackbarHostState = snackbarHostState,
                                            playerConnection = playerConnection,
                                            wannaPlayStr = wannaPlayStr,
                                            yeahStr = yeahStr,
                                            onCountUpdate = { clickCount = it },
                                        )
                                    },
                                )
                            },
                            title = { Text(text = contributor.name, fontWeight = FontWeight.SemiBold) },
                            description = { Text(stringResource(contributor.roleRes)) },
                            trailingContent = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (contributor.sponsorUrl != null) {
                                        Surface(
                                            onClick = { runCatching { uriHandler.openUri(contributor.sponsorUrl) } },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    MetrolistIcons.Filled.Favorite,
                                                    contentDescription = stringResource(R.string.sponsor_developer),
                                                    modifier = Modifier.size(20.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    Icon(
                                        MetrolistIconsBrand.Github,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { runCatching { uriHandler.openUri(contributor.githubUrl) } },
                        )
                    },
            )

            Spacer(Modifier.height(32.dp))

            // Community & Info
            Material3SettingsGroup(
                title = stringResource(R.string.community_and_info),
                items =
                    communityLinks.map { link ->
                        Material3SettingsItem(
                            icon = link.icon,
                            title = { Text(stringResource(link.labelRes), fontWeight = FontWeight.SemiBold) },
                            description =
                                if (link.labelRes == R.string.credits_license_name) {
                                    { Text(stringResource(R.string.credits_license_desc)) }
                                } else {
                                    null
                                },
                            onClick = {
                                val isDiscordUrl = link.url.startsWith("https://discord.com/") || link.url.startsWith("https://discord.gg/")
                                if (isDiscordUrl) {
                                    runCatching { context.openDiscordUrl(link.url) }
                                } else {
                                    runCatching { uriHandler.openUri(link.url) }
                                }
                            },
                        )
                    },
            )
        }
    }
}
