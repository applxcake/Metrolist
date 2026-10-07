/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.ColorScheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.build_type_debug
import com.metrolist.shared.generated.resources.buy_mo_a_coffee
import com.metrolist.shared.generated.resources.devmode_already_active
import com.metrolist.shared.generated.resources.devtools_enabled
import com.metrolist.shared.generated.resources.sponsor_developer
import com.metrolist.shared.generated.resources.stands_with_palestine
import com.metrolist.shared.generated.resources.wanna_play_favorite_song
import com.metrolist.shared.generated.resources.yeah
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.ui.settings.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    platformLabel: String,
    logo: Painter,
    modifier: Modifier = Modifier,
    appName: String = "",
    version: String = BuildConfig.APP_VERSION,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    bottomInset: Dp = 0.dp,
    onNavigateBack: (() -> Unit)? = null,
    onOpenCommunityLink: ((AboutCommunityLink) -> Unit)? = null,
    onDevtoolsUnlocked: () -> Unit = {},
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var logoClickCount by rememberSaveable { mutableIntStateOf(0) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val text = rememberAboutScreenText()
    val devtoolsEnabledMessage = stringResource(Res.string.devtools_enabled)
    val devmodeAlreadyActiveMessage = stringResource(Res.string.devmode_already_active)
    val uriHandler = LocalUriHandler.current
    val wannaPlayStr = stringResource(Res.string.wanna_play_favorite_song)
    val yeahStr = stringResource(Res.string.yeah)

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = if (onNavigateBack == null) Color.Transparent else colorScheme.surface,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (onNavigateBack != null) {
                LargeTopAppBar(
                    title = { Text(text.title) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back),
                            )
                        }
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = colorScheme.surface,
                            scrolledContainerColor = colorScheme.surfaceContainerHigh,
                        ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomInset),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = bottomInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))

            // App Header Section
            ElevatedCard(
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                ) {
                    Image(
                        painter = logo,
                        contentDescription = stringResource(Res.string.app_name),
                        colorFilter = ColorFilter.tint(colorScheme.primary, BlendMode.SrcIn),
                        modifier = Modifier.size(64.dp),
                    )

                    Spacer(Modifier.width(20.dp))

                    Column {
                        val metrolistName =
                            appName.ifBlank { stringResource(Res.string.app_name) }

                        Text(
                            text = metrolistName,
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
                            if (BuildConfig.DEBUG) {
                                InfoBadge(
                                    stringResource(Res.string.build_type_debug),
                                    colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                    colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Lead Developer Hero Card
            LeadDeveloperCard(
                contributor = AboutContributors.lead,
                colorScheme = colorScheme,
                uriHandler = uriHandler,
                onLogoClick = {
                    if (devtoolsUnlocked) {
                        coroutineScope.launch { snackbarHostState.showSnackbar(devmodeAlreadyActiveMessage) }
                    } else if (++logoClickCount >= 3) {
                        logoClickCount = 0
                        devtoolsUnlocked = true
                        Settings.shared.devtoolsUnlocked = true
                        onDevtoolsUnlocked()
                        coroutineScope.launch { snackbarHostState.showSnackbar(devtoolsEnabledMessage) }
                    }
                },
                onContributorClick = {
                    handleEasterEgg(
                        contributor = AboutContributors.lead,
                        coroutineScope = coroutineScope,
                        snackbarHostState = snackbarHostState,
                        wannaPlayStr = wannaPlayStr,
                        yeahStr = yeahStr,
                    )
                },
                canPlayFavorite = true,
            )

            Spacer(Modifier.height(32.dp))

            // Collaborators section
            AboutContributors.collaborators.forEach { contributor ->
                Spacer(Modifier.height(4.dp))
                CollaboratorCard(
                    contributor = contributor,
                    colorScheme = colorScheme,
                    uriHandler = uriHandler,
                    onContributorClick = {
                        handleEasterEgg(
                            contributor = contributor,
                            coroutineScope = coroutineScope,
                            snackbarHostState = snackbarHostState,
                            wannaPlayStr = wannaPlayStr,
                            yeahStr = yeahStr,
                        )
                    },
                    canPlayFavorite = true,
                )
            }

            Spacer(Modifier.height(32.dp))

            // Community & Info
            CommunitySection(
                text = text,
                colorScheme = colorScheme,
                onOpenLink =
                    onOpenCommunityLink ?: { link ->
                        runCatching { uriHandler.openUri(link.url) }
                        Unit
                    },
            )

            Spacer(Modifier.height(48.dp))

            Text(
                text = stringResource(Res.string.stands_with_palestine),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(48.dp))
        }
    }
}

private fun handleEasterEgg(
    contributor: AboutContributor,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    wannaPlayStr: String,
    yeahStr: String,
) {
    if (contributor.favoriteSongVideoId == null) return
    coroutineScope.launch {
        val result = snackbarHostState.showSnackbar(wannaPlayStr, actionLabel = yeahStr, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) {
            // Easter egg intentionally not wired to playback in this cross-platform build.
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun contributorShape(contributor: AboutContributor): Shape? =
    when (contributor.avatarShape) {
        AboutAvatarShape.COOKIE_4_SIDED -> MaterialShapes.Cookie4Sided.toShape()
        AboutAvatarShape.COOKIE_6_SIDED -> MaterialShapes.Cookie6Sided.toShape()
        AboutAvatarShape.COOKIE_9_SIDED -> MaterialShapes.Cookie9Sided.toShape()
        AboutAvatarShape.BURST -> MaterialShapes.Cookie12Sided.toShape()
        AboutAvatarShape.PUFFY_DIAMOND -> MaterialShapes.Cookie4Sided.toShape()
        AboutAvatarShape.SUNNY -> MaterialShapes.Cookie9Sided.toShape()
        AboutAvatarShape.GEM -> MaterialShapes.Cookie12Sided.toShape()
    }

@Composable
private fun ContributorAvatar(
    contributor: AboutContributor,
    sizeDp: Int,
    modifier: Modifier = Modifier,
    shape: Shape = contributorShape(contributor) ?: CircleShape,
    contentDescription: String? = null,
    colorScheme: ColorScheme,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.size(sizeDp.dp),
        shape = shape,
        color = colorScheme.surfaceContainerHighest,
        tonalElevation = 4.dp,
    ) {
        com.metrolist.shared.ui.components.images.AsyncImage(
            url = contributor.avatarUrl,
            contentDescription = contentDescription,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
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
private fun LeadDeveloperCard(
    contributor: AboutContributor,
    colorScheme: ColorScheme,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    onLogoClick: () -> Unit,
    onContributorClick: () -> Unit,
    canPlayFavorite: Boolean,
) {
    ElevatedCard(
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                var leadClickCount by remember(contributor.name) { mutableIntStateOf(0) }
                ContributorAvatar(
                    contributor = contributor,
                    sizeDp = 72,
                    colorScheme = colorScheme,
                    contentDescription = contributor.name,
                    onClick = {
                        leadClickCount++
                        if (canPlayFavorite && leadClickCount >= 3) {
                            leadClickCount = 0
                            onContributorClick()
                        }
                    },
                )

                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = contributor.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        lineHeight = 24.sp,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = aboutRoleLabel(contributor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            DeveloperSocials(uriHandler = uriHandler, contributor = contributor, colorScheme = colorScheme)

            Spacer(Modifier.height(10.dp))

            contributor.sponsorUrl?.let { sponsorUrl ->
                Button(
                    onClick = { uriHandler.openUri(sponsorUrl) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                ) {
                    Icon(
                        imageVector = MetrolistIconsBrand.BuyMeACoffee,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.buy_mo_a_coffee), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun DeveloperSocials(
    uriHandler: androidx.compose.ui.platform.UriHandler,
    contributor: AboutContributor,
    colorScheme: ColorScheme,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        contributor.githubUrl?.let { githubUrl ->
            FilledTonalButton(
                onClick = { uriHandler.openUri(githubUrl) },
                modifier = Modifier.weight(1f).height(40.dp),
            ) {
                Icon(
                    imageVector = MetrolistIconsBrand.Github,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        contributor.websiteUrl?.let { websiteUrl ->
            FilledTonalButton(
                onClick = { uriHandler.openUri(websiteUrl) },
                modifier = Modifier.weight(1f).height(40.dp),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Language,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CollaboratorCard(
    contributor: AboutContributor,
    colorScheme: ColorScheme,
    uriHandler: androidx.compose.ui.platform.UriHandler,
    onContributorClick: () -> Unit,
    canPlayFavorite: Boolean,
) {
    ElevatedCard(
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                var clickCount by remember(contributor.name) { mutableIntStateOf(0) }
                ContributorAvatar(
                    contributor = contributor,
                    sizeDp = 72,
                    colorScheme = colorScheme,
                    contentDescription = contributor.name,
                    onClick = {
                        clickCount++
                        if (canPlayFavorite && clickCount >= 3) {
                            clickCount = 0
                            onContributorClick()
                        }
                    },
                )

                Column(verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
                    Text(
                        text = contributor.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        lineHeight = 24.sp,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = aboutRoleLabel(contributor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            DeveloperSocials(uriHandler = uriHandler, contributor = contributor, colorScheme = colorScheme)

            if (contributor.sponsorUrl != null) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { uriHandler.openUri(contributor.sponsorUrl) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = MetrolistIconsBrand.BuyMeACoffee,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.sponsor_developer), fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }
    }
}
