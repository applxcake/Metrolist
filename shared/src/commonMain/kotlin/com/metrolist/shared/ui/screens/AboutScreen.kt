/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about_tab_info
import com.metrolist.shared.generated.resources.about_tab_team
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.build_type_debug
import com.metrolist.shared.generated.resources.devmode_already_active
import com.metrolist.shared.generated.resources.devtools_enabled
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.settings.stringResource
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var logoClickCount by rememberSaveable { mutableIntStateOf(0) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }
    var selectedContributor by remember { mutableStateOf<AboutContributor?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val text = rememberAboutScreenText()
    val devtoolsEnabledMessage = stringResource(Res.string.devtools_enabled)
    val devmodeAlreadyActiveMessage = stringResource(Res.string.devmode_already_active)
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var contributionCounts by remember { mutableStateOf<Map<String, Int>>(baselineContributionCounts) }

    LaunchedEffect(Unit) {
        contributionCounts = fetchGitHubContributionCounts()
    }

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
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
        ) {
            GalaxyBackground(colorScheme = colorScheme)
            Column(modifier = Modifier.fillMaxSize()) {
                val teamLabel = stringResource(Res.string.about_tab_team)
                val infoLabel = stringResource(Res.string.about_tab_info)
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    ButtonGroup(
                        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    ) {
                        customItem(
                            buttonGroupContent = {
                                ToggleButton(
                                    checked = selectedTab == 0,
                                    onCheckedChange = { selectedTab = 0 },
                                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(
                                        text = teamLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            },
                            menuContent = {
                                DropdownMenuItem(
                                    text = { Text(teamLabel) },
                                    onClick = { selectedTab = 0 },
                                )
                            },
                        )
                        customItem(
                            buttonGroupContent = {
                                ToggleButton(
                                    checked = selectedTab == 1,
                                    onCheckedChange = { selectedTab = 1 },
                                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(
                                        text = infoLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            },
                            menuContent = {
                                DropdownMenuItem(
                                    text = { Text(infoLabel) },
                                    onClick = { selectedTab = 1 },
                                )
                            },
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                when (selectedTab) {
                    0 -> {
                        TeamTabContent(
                            logo = logo,
                            colorScheme = colorScheme,
                            contentPadding = contentPadding,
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
                            onContributorClick = { selectedContributor = it },
                            contributionCounts = contributionCounts,
                        )
                    }

                    1 -> {
                        InfoTabContent(
                            appName = appName,
                            version = version,
                            platformLabel = platformLabel,
                            debugLabel = if (BuildConfig.DEBUG) stringResource(Res.string.build_type_debug) else null,
                            text = text,
                            colorScheme = colorScheme,
                            contentPadding = contentPadding,
                            onOpenCommunityLink =
                                onOpenCommunityLink ?: { link ->
                                    runCatching { uriHandler.openUri(link.url) }
                                    Unit
                                },
                            onAppNameClick = {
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
                        )
                    }
                }
            }
        }
    }

    selectedContributor?.let { contributor ->
        AuthorInfoSheet(
            contributor = contributor,
            colorScheme = colorScheme,
            onDismiss = { selectedContributor = null },
            onOpenUrl = { url ->
                runCatching { uriHandler.openUri(url) }
            },
            contributionCount = contributionCounts[contributor.githubHandle?.lowercase()],
        )
    }
}
