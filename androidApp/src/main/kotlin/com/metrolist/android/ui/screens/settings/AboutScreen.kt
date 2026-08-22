/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.BuildConfig
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.shared.discord.openDiscordUrl
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.AboutCommunityLinkKind
import com.metrolist.shared.ui.screens.AboutContent
import com.metrolist.shared.ui.screens.AboutContributor
import com.metrolist.shared.ui.screens.rememberAboutScreenText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

private fun handleEasterEggClick(
    clickCount: Int,
    favoriteSongVideoId: String?,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    wannaPlayStr: String,
    yeahStr: String,
    onPlayFavoriteSong: suspend (String) -> Unit,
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
                    onPlayFavoriteSong(favoriteSongVideoId)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val playerConnection = LocalPlayerConnection.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val wannaPlayStr = stringResource(R.string.wanna_play_favorite_song)
    val yeahStr = stringResource(R.string.yeah)
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var easterEggClickCounts by remember { mutableStateOf(emptyMap<String, Int>()) }
    var logoClickCount by rememberSaveable { mutableIntStateOf(0) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }
    val devtoolsEnabledMessage = stringResource(R.string.devtools_enabled)
    val youtubeMusicLabel = stringResource(R.string.youtube_music)

    val playFavoriteSong: suspend (String) -> Unit = { videoId ->
        playerConnection?.let { connection ->
            if (!connection.isConnected.value) {
                connection.isConnected.first { it }
            }
            val info =
                runCatching {
                    GlobalYouTubeRepository.instance.getSongPlayerInformation(videoId)
                }.getOrNull()
            val song =
                SongItem(
                    id = videoId,
                    title = info?.title ?: videoId,
                    thumbnail = info?.thumbnail,
                    artists = listOf(ArtistTiny(id = null, name = info?.artist ?: youtubeMusicLabel)),
                    album = null,
                    duration = info?.durationSeconds,
                )
            connection.playSong(song, "")
        }
    }

    val text = rememberAboutScreenText()

    fun onContributorAvatarClick(contributor: AboutContributor) {
        handleEasterEggClick(
            clickCount = easterEggClickCounts[contributor.id] ?: 0,
            favoriteSongVideoId = contributor.favoriteSongVideoId,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            wannaPlayStr = wannaPlayStr,
            yeahStr = yeahStr,
            onPlayFavoriteSong = playFavoriteSong,
            onCountUpdate = { count ->
                easterEggClickCounts = easterEggClickCounts + (contributor.id to count)
            },
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(text.title) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = miniPlayerInset),
            )
        },
    ) { paddingValues ->
        val appName =
            stringResource(R.string.app_name)
                .lowercase(Locale.ROOT)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

        AboutContent(
            text = text,
            appName = appName,
            version = BuildConfig.VERSION_NAME,
            platformLabel =
                android.os.Build.SUPPORTED_ABIS
                    .firstOrNull()
                    ?.uppercase() ?: stringResource(R.string.unknown),
            logo = painterResource(R.drawable.ic_launcher_monochrome),
            onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
            modifier = Modifier.padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 24.dp + miniPlayerInset),
            debugLabel = if (BuildConfig.DEBUG) stringResource(R.string.build_type_debug) else null,
            avatarError = painterResource(R.drawable.ic_launcher_monochrome),
            onLogoClick = {
                if (!devtoolsUnlocked) {
                    logoClickCount++
                    if (logoClickCount >= 3) {
                        logoClickCount = 0
                        devtoolsUnlocked = true
                        Settings.shared.devtoolsUnlocked = true
                        coroutineScope.launch { snackbarHostState.showSnackbar(devtoolsEnabledMessage) }
                    }
                }
            },
            onContributorAvatarClick = ::onContributorAvatarClick,
            onOpenCommunityLink = { link ->
                if (link.kind == AboutCommunityLinkKind.DISCORD) {
                    runCatching { context.openDiscordUrl(link.url) }
                } else {
                    runCatching { uriHandler.openUri(link.url) }
                }
            },
        )
    }
}
