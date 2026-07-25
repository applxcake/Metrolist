package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.android.R
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.discord.DiscordActivity
import com.metrolist.android.discord.DiscordActivityBuilder
import com.metrolist.android.discord.DiscordAuthSession
import com.metrolist.android.discord.DiscordDefaults
import com.metrolist.android.discord.DiscordRpcManager
import com.metrolist.android.discord.DiscordTemplateRenderer
import com.metrolist.android.discord.openDiscordUrl
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.PlayerConnection.PlaybackState
import com.metrolist.android.ui.component.ExpressiveSwitch
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.android.ui.component.PillToggleCard
import com.metrolist.android.ui.utils.resize
import com.metrolist.android.utils.makeTimeString
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

/** Shared state bridging MainActivity.onNewIntent -> DiscordSettingsScreen. */
object DiscordLoginFlow {
    /** Only true while user-initiated login is in progress (security guard). */
    @Volatile
    var isActive: Boolean = false

    /** Session material (PKCE verifier, state, redirect URI) for the active flow. */
    @Volatile
    var pendingSession: DiscordAuthSession? = null

    /** Set by MainActivity.onNewIntent when the OAuth redirect arrives. */
    val callbackIntent = mutableStateOf<Intent?>(null)
}

@OptIn(
    ExperimentalComposeUiApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun DiscordSettingsScreen(onNavigateBack: () -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var discordUsername by remember { mutableStateOf(Settings.shared.discordUsername) }
    var discordName by remember { mutableStateOf(Settings.shared.discordName) }
    var discordAvatar by remember { mutableStateOf(Settings.shared.discordAvatar) }

    var discordRPC by remember { mutableStateOf(Settings.shared.enableDiscordIntegration) }
    var advancedMode by remember { mutableStateOf(Settings.shared.discordAdvancedMode) }
    var activityType by remember { mutableStateOf(Settings.shared.discordActivityType) }
    var activityName by remember { mutableStateOf(Settings.shared.discordActivityName) }
    var stateTemplate by remember { mutableStateOf(Settings.shared.discordStateTemplate) }
    var detailsTemplate by remember { mutableStateOf(Settings.shared.discordDetailsTemplate) }
    var btn1Enabled by remember { mutableStateOf(Settings.shared.discordButton1Enabled) }
    var btn1Label by remember { mutableStateOf(Settings.shared.discordButton1Text) }
    var btn1Url by remember { mutableStateOf(Settings.shared.discordButton1Url) }
    var btn2Enabled by remember { mutableStateOf(Settings.shared.discordButton2Enabled) }
    var btn2Label by remember { mutableStateOf(Settings.shared.discordButton2Text) }
    var btn2Url by remember { mutableStateOf(Settings.shared.discordButton2Url) }
    var showActivityTypeDialog by remember { mutableStateOf(false) }
    var showActivityNameDialog by remember { mutableStateOf(false) }
    var showStateDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showBtn1LabelDialog by remember { mutableStateOf(false) }
    var showBtn1UrlDialog by remember { mutableStateOf(false) }
    var showBtn2LabelDialog by remember { mutableStateOf(false) }
    var showBtn2UrlDialog by remember { mutableStateOf(false) }

    val playerConnection = LocalPlayerConnection.current
    val currentSongState = playerConnection?.currentSong?.collectAsState(initial = null)
    val currentSong = currentSongState?.value
    val effectiveArtworkUrlState = playerConnection?.effectiveArtworkUrl?.collectAsState(initial = null)
    val effectiveArtworkUrl = effectiveArtworkUrlState?.value
    val playbackState by playerConnection?.playbackState?.collectAsState(initial = PlaybackState.IDLE)
        ?: remember { mutableStateOf(PlaybackState.IDLE) }

    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(currentSong) {
        position = 0L
    }
    LaunchedEffect(Unit) {
        while (isActive) {
            if (playbackState == PlaybackState.READY) {
                position = playerConnection?.currentPosition?.value ?: 0L
            }
            kotlinx.coroutines.delay(100L.milliseconds)
        }
    }

    val database: MusicDatabase = koinInject()
    var resolvedArtistThumbnail by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentSong) {
        val artistTiny = currentSong?.artists?.firstOrNull()
        Timber.tag("DiscordSvc").d(
            "preview: artistTiny=%s, id=%s, thumbnail=%s",
            artistTiny?.name,
            artistTiny?.id,
            artistTiny?.thumbnail,
        )

        val inline = artistTiny?.thumbnail
        if (inline != null) {
            Timber.tag("DiscordSvc").d("preview: using inline thumbnail")
            resolvedArtistThumbnail = inline
        } else {
            val artistId = artistTiny?.id
            if (artistId != null) {
                val dbEntry =
                    withContext(Dispatchers.IO) {
                        database.dao().getArtistById(artistId)
                    }
                Timber.tag("DiscordSvc").d(
                    "preview: db lookup by id=%s -> found=%s, thumbnailUrl=%s",
                    artistId,
                    dbEntry != null,
                    dbEntry?.thumbnailUrl,
                )
                resolvedArtistThumbnail = dbEntry?.thumbnailUrl
                if (dbEntry == null) {
                    Timber.tag("DiscordSvc").d("preview: trying name lookup for %s", artistTiny.name)
                    val byName =
                        withContext(Dispatchers.IO) {
                            database.dao().artistByName(artistTiny.name)
                        }
                    Timber.tag("DiscordSvc").d(
                        "preview: name lookup -> found=%s, thumbnailUrl=%s, id=%s",
                        byName != null,
                        byName?.thumbnailUrl,
                        byName?.id,
                    )
                    resolvedArtistThumbnail = byName?.thumbnailUrl
                }
                if (resolvedArtistThumbnail == null) {
                    val browseId =
                        when {
                            !artistId.startsWith("LA") && !artistId.startsWith("FEmusic_library_privately_owned") -> artistId
                            else -> null
                        }
                    if (browseId != null) {
                        Timber.tag("DiscordSvc").d("preview: fetching artist thumbnail from API for browseId=%s", browseId)
                        try {
                            val artistPage =
                                withContext(Dispatchers.IO) {
                                    GlobalYouTubeRepository.instance.getArtist(browseId)
                                }
                            val headerItem = artistPage.sections["header"]?.firstOrNull()
                            val artistItem = headerItem as? ArtistItem
                            val thumbnail = artistItem?.thumbnail?.resize()
                            if (thumbnail != null) {
                                Timber.tag("DiscordSvc").d("preview: got thumbnail from API: %s", thumbnail.take(80))
                                resolvedArtistThumbnail = thumbnail
                            }
                        } catch (e: Exception) {
                            Timber.tag("DiscordSvc").w(e, "preview: failed to fetch artist page for %s", browseId)
                        }
                    }
                }
            } else {
                Timber.tag("DiscordSvc").d("preview: no artist id available")
                resolvedArtistThumbnail = null
            }
        }
    }

    val fetchedUser by DiscordRpcManager.currentUser.collectAsState()
    val accessToken by DiscordRpcManager.accessTokenFlow.collectAsState()
    val displayUser = fetchedUser
    val displayName = displayUser?.name?.ifEmpty { null } ?: discordName
    val displayUsername = displayUser?.username?.ifEmpty { null } ?: discordUsername
    val displayAvatar = displayUser?.avatar ?: discordAvatar
    val isLoggedIn = !accessToken.isNullOrEmpty() || discordUsername.isNotBlank()
    var isBusy by remember { mutableStateOf(false) }

    val connectionStatus by DiscordRpcManager.connectionStatus.collectAsState()

    // Clear busy state when connection attempt completes (Connected or Disconnected)
    LaunchedEffect(connectionStatus) {
        if (isBusy && connectionStatus != DiscordRpcManager.Status.Authorizing) {
            isBusy = false
        }
    }

    LaunchedEffect(DiscordLoginFlow.callbackIntent.value) {
        val intent = DiscordLoginFlow.callbackIntent.value ?: return@LaunchedEffect
        val session = DiscordLoginFlow.pendingSession ?: return@LaunchedEffect

        DiscordLoginFlow.callbackIntent.value = null
        DiscordLoginFlow.isActive = false
        DiscordLoginFlow.pendingSession = null

        val data = intent.data ?: return@LaunchedEffect
        val url = data.toString()
        if (!url.startsWith(session.redirectUri)) return@LaunchedEffect

        val code = data.getQueryParameter("code")
        val receivedState = data.getQueryParameter("state")
        val errorParam = data.getQueryParameter("error")

        if (errorParam != null) {
            Timber.tag(TAG).w("discord login: error=%s", errorParam)
            DiscordRpcManager.setError("discord_error_denied", errorParam)
            isBusy = false
            return@LaunchedEffect
        }

        if (code == null || receivedState == null) {
            Timber.tag(TAG).w("discord login: missing code/state")
            DiscordRpcManager.setError("discord_error_token_exchange_failed", context.getString(R.string.discord_error_missing_code))
            isBusy = false
            return@LaunchedEffect
        }

        Timber.tag(TAG).i("discord login: exchanging code...")
        coroutineScope.launch {
            try {
                val result =
                    withContext(Dispatchers.IO) {
                        DiscordRpcManager.auth.exchangeCode(
                            code = code,
                            verifier = session.pkceVerifier,
                            state = receivedState,
                            expectedState = session.state,
                        )
                    }
                DiscordRpcManager.storeAndConnect(
                    accessToken = result.accessToken,
                    refreshToken = result.refreshToken,
                    expiresInSec = result.expiresInSec,
                )
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "discord login: token exchange failed")
                DiscordRpcManager.setError("discord_error_token_exchange_failed", e.message)
                isBusy = false
            }
        }
    }

    LaunchedEffect(DiscordLoginFlow.isActive) {
        if (!DiscordLoginFlow.isActive) return@LaunchedEffect
        delay(120_000L)
        if (DiscordLoginFlow.isActive) {
            Timber.tag(TAG).w("discord login: timed out after 2 minutes")
            DiscordLoginFlow.isActive = false
            DiscordLoginFlow.pendingSession = null
            DiscordLoginFlow.callbackIntent.value = null
            isBusy = false
            DiscordRpcManager.setError("discord_error_timeout", context.getString(R.string.discord_error_timeout))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && DiscordLoginFlow.isActive) {
                    if (DiscordLoginFlow.callbackIntent.value == null) {
                        Timber.tag(TAG).d("discord login: user returned without authorizing, cancelling")
                        DiscordLoginFlow.isActive = false
                        DiscordLoginFlow.pendingSession = null
                        isBusy = false
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            DiscordLoginFlow.isActive = false
            DiscordLoginFlow.pendingSession = null
            DiscordLoginFlow.callbackIntent.value = null
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val statusText =
        when {
            connectionStatus == DiscordRpcManager.Status.Connected -> stringResource(R.string.discord_status_connected)
            connectionStatus == DiscordRpcManager.Status.Authorizing -> stringResource(R.string.discord_status_authorizing)
            !DiscordRpcManager.isInitialized() -> stringResource(R.string.discord_status_not_initialized)
            DiscordRpcManager.isAuthorized() -> stringResource(R.string.discord_status_authorized)
            else -> ""
        }

    val lastErrorInfo by DiscordRpcManager.lastError.collectAsState()

    LaunchedEffect(discordRPC) {
        if (discordRPC && !DiscordRpcManager.isInitialized()) {
            DiscordRpcManager.init(context)
        }
    }

    LaunchedEffect(fetchedUser) {
        if (fetchedUser != null) {
            discordUsername = fetchedUser!!.username
            discordName = fetchedUser!!.name
            discordAvatar = fetchedUser!!.avatar ?: ""
            Settings.shared.discordUsername = discordUsername
            Settings.shared.discordName = discordName
            Settings.shared.discordAvatar = discordAvatar
        }
    }

    val activityTypeLabel =
        when (activityType) {
            "0" -> stringResource(R.string.discord_activity_playing)
            "3" -> stringResource(R.string.discord_activity_watching)
            "5" -> stringResource(R.string.discord_activity_competing)
            else -> stringResource(R.string.discord_activity_listening)
        }

    fun onPrefChanged() {
        DiscordRpcManager.notifySettingsChanged()
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(text = stringResource(R.string.discord_rpc_title))
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(PaddingValues(top = 16.dp, bottom = 16.dp + miniPlayerInset)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ── Error Card ──
            if (lastErrorInfo != null) {
                Card(
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    shape = RoundedCornerShape(28.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.warning),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.discord_error),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = lastErrorInfo!!.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.height(8.dp))
                            val clipboard = LocalClipboard.current
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    onClick = {
                                        val message = lastErrorInfo!!.message
                                        coroutineScope.launch {
                                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Discord error", message)))
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.copy))
                                }
                                TextButton(
                                    onClick = { DiscordRpcManager.clearLastError() },
                                ) {
                                    Text(stringResource(R.string.dismiss))
                                }
                            }
                        }
                    }
                }
            }

            // ── Pill Toggle: Enable Discord Rich Presence ──
            PillToggleCard(
                label = stringResource(R.string.discord_enable_rich_presence),
                checked = discordRPC,
                onCheckedChange = {
                    discordRPC = it
                    Settings.shared.enableDiscordIntegration = it
                    if (it && !DiscordRpcManager.isInitialized()) {
                        DiscordRpcManager.init(context)
                    }
                    onPrefChanged()
                },
                enabled = isLoggedIn,
            )

            // ── Account Category ──
            Material3SettingsGroup(
                title = stringResource(R.string.discord_account),
                items =
                    if (isLoggedIn) {
                        listOf(
                            Material3SettingsItem(
                                title = { Text(displayName) },
                                description = {
                                    Column {
                                        Text("@$displayUsername")
                                        if (statusText.isNotEmpty()) {
                                            Text(
                                                text = statusText,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                                leadingContent = {
                                    if (displayAvatar.isNotEmpty()) {
                                        com.metrolist.shared.ui.components.images.AsyncImage(
                                            url = displayAvatar,
                                            contentDescription = null,
                                            modifier =
                                                Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.discord),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                },
                            ),
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_logout)) },
                                onClick = {
                                    discordName = ""
                                    discordUsername = ""
                                    discordAvatar = ""
                                    Settings.shared.discordUsername = ""
                                    Settings.shared.discordName = ""
                                    Settings.shared.discordAvatar = ""
                                    coroutineScope.launch(Dispatchers.IO) {
                                        try {
                                            DiscordRpcManager.logout()
                                        } catch (e: Exception) {
                                            Timber.e(e, "Discord logout failed")
                                        }
                                    }
                                },
                            ),
                        )
                    } else {
                        listOf(
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_login)) },
                                description = { Text(stringResource(R.string.discord_login_description)) },
                                searchTitle = stringResource(R.string.discord_login),
                                searchDescription = stringResource(R.string.discord_login_description),
                                trailingContent = {
                                    Icon(
                                        painter = painterResource(R.drawable.discord),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                onClick = {
                                    if (!DiscordRpcManager.isInitialized()) {
                                        DiscordRpcManager.init(context)
                                    }
                                    DiscordRpcManager.clearLastError()

                                    val session = DiscordRpcManager.auth.createSession()
                                    DiscordLoginFlow.isActive = true
                                    DiscordLoginFlow.pendingSession = session
                                    isBusy = true

                                    runCatching {
                                        context.openDiscordUrl(session.authorizeUrl)
                                    }.onFailure {
                                        Timber.tag(TAG).e(it, "discord login: failed to open URL")
                                        DiscordLoginFlow.isActive = false
                                        DiscordLoginFlow.pendingSession = null
                                        isBusy = false
                                        DiscordRpcManager.setError("discord_error_no_browser", it.message)
                                    }
                                },
                            ),
                        )
                    },
            )

            AnimatedVisibility(
                visible = isBusy,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator(modifier = Modifier.size(32.dp))
                }
            }

            // ── Listen to Metrolist Preview ──
            AnimatedVisibility(
                visible = isLoggedIn,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.discord_listen_to_metrolist),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    RichPresencePreview(
                        songTitle = currentSong?.title ?: stringResource(R.string.discord_preview_song_title),
                        artistName =
                            currentSong?.artists?.joinToString(", ") { it.name }
                                ?: stringResource(R.string.discord_preview_artist),
                        albumName = currentSong?.album?.name,
                        thumbnailUrl = effectiveArtworkUrl ?: currentSong?.thumbnail,
                        artistThumbnailUrl = resolvedArtistThumbnail,
                        songId = currentSong?.id ?: "",
                        artistId = currentSong?.artists?.firstOrNull()?.id ?: "",
                        albumId = currentSong?.album?.id ?: "",
                        durationMs = currentSong?.duration?.times(1000L) ?: 0L,
                        currentPlaybackTimeMillis = position,
                        advancedMode = advancedMode,
                        activityType = activityType,
                        stateTemplate = stateTemplate,
                        detailsTemplate = detailsTemplate,
                        btn1Label = btn1Label,
                        btn1Url = btn1Url,
                        btn1Enabled = btn1Enabled,
                        btn2Label = btn2Label,
                        btn2Url = btn2Url,
                        btn2Enabled = btn2Enabled,
                        displayName = displayName,
                        displayAvatar = displayAvatar,
                        connectionStatus = connectionStatus,
                    )
                }
            }

            // ── Advanced Mode Toggle ──
            AnimatedVisibility(
                visible = isLoggedIn && discordRPC,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Material3SettingsGroup(
                    items =
                        listOf(
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_advanced_mode)) },
                                searchTitle = stringResource(R.string.discord_advanced_mode),
                                trailingContent = {
                                    ExpressiveSwitch(
                                        checked = advancedMode,
                                        onCheckedChange = {
                                            advancedMode = it
                                            Settings.shared.discordAdvancedMode = it
                                            onPrefChanged()
                                        },
                                    )
                                },
                                onClick = {
                                    advancedMode = !advancedMode
                                    Settings.shared.discordAdvancedMode = advancedMode
                                    onPrefChanged()
                                },
                            ),
                        ),
                )
            }

            // ── Rich Presence Category ──
            AnimatedVisibility(
                visible = isLoggedIn && advancedMode,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Material3SettingsGroup(
                    title = stringResource(R.string.discord_rich_presence),
                    items =
                        buildList {
                            add(
                                Material3SettingsItem(
                                    title = { Text(stringResource(R.string.discord_activity_type)) },
                                    description = { Text(activityTypeLabel) },
                                    searchTitle = stringResource(R.string.discord_activity_type),
                                    onClick = { showActivityTypeDialog = true },
                                ),
                            )
                            add(
                                Material3SettingsItem(
                                    title = { Text(stringResource(R.string.discord_activity_name_label)) },
                                    description = {
                                        Text(
                                            activityName.ifEmpty { stringResource(R.string.discord_activity_name_placeholder) },
                                        )
                                    },
                                    searchTitle = stringResource(R.string.discord_activity_name_label),
                                    onClick = { showActivityNameDialog = true },
                                ),
                            )
                            add(
                                Material3SettingsItem(
                                    title = { Text(stringResource(R.string.discord_state)) },
                                    description = { Text(stateTemplate) },
                                    searchTitle = stringResource(R.string.discord_state),
                                    onClick = { showStateDialog = true },
                                ),
                            )
                            add(
                                Material3SettingsItem(
                                    title = { Text(stringResource(R.string.discord_details)) },
                                    description = { Text(detailsTemplate) },
                                    searchTitle = stringResource(R.string.discord_details),
                                    onClick = { showDetailsDialog = true },
                                ),
                            )
                        },
                )
            }

            // ── Button 1 ──
            AnimatedVisibility(
                visible = isLoggedIn && advancedMode,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Material3SettingsGroup(
                    items =
                        buildList {
                            add(
                                Material3SettingsItem(
                                    title = { Text(stringResource(R.string.discord_button_1)) },
                                    searchTitle = stringResource(R.string.discord_button_1),
                                    trailingContent = {
                                        ExpressiveSwitch(
                                            checked = btn1Enabled,
                                            onCheckedChange = {
                                                btn1Enabled = it
                                                Settings.shared.discordButton1Enabled = it
                                                onPrefChanged()
                                            },
                                        )
                                    },
                                    onClick = {
                                        btn1Enabled = !btn1Enabled
                                        Settings.shared.discordButton1Enabled = btn1Enabled
                                        onPrefChanged()
                                    },
                                ),
                            )
                            if (btn1Enabled) {
                                add(
                                    Material3SettingsItem(
                                        title = { Text(stringResource(R.string.discord_button1_label)) },
                                        description = { Text(btn1Label) },
                                        searchTitle = stringResource(R.string.discord_button1_label),
                                        onClick = { showBtn1LabelDialog = true },
                                    ),
                                )
                                add(
                                    Material3SettingsItem(
                                        title = { Text(stringResource(R.string.discord_button1_url)) },
                                        description = { Text(btn1Url) },
                                        searchTitle = stringResource(R.string.discord_button1_url),
                                        onClick = { showBtn1UrlDialog = true },
                                    ),
                                )
                            }
                        },
                )
            }

            // ── Button 2 ──
            AnimatedVisibility(
                visible = isLoggedIn && advancedMode,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Material3SettingsGroup(
                    items =
                        buildList {
                            add(
                                Material3SettingsItem(
                                    title = { Text(stringResource(R.string.discord_button_2)) },
                                    searchTitle = stringResource(R.string.discord_button_2),
                                    trailingContent = {
                                        ExpressiveSwitch(
                                            checked = btn2Enabled,
                                            onCheckedChange = {
                                                btn2Enabled = it
                                                Settings.shared.discordButton2Enabled = it
                                                onPrefChanged()
                                            },
                                        )
                                    },
                                    onClick = {
                                        btn2Enabled = !btn2Enabled
                                        Settings.shared.discordButton2Enabled = btn2Enabled
                                        onPrefChanged()
                                    },
                                ),
                            )
                            if (btn2Enabled) {
                                add(
                                    Material3SettingsItem(
                                        title = { Text(stringResource(R.string.discord_button2_label)) },
                                        description = { Text(btn2Label) },
                                        searchTitle = stringResource(R.string.discord_button2_label),
                                        onClick = { showBtn2LabelDialog = true },
                                    ),
                                )
                                add(
                                    Material3SettingsItem(
                                        title = { Text(stringResource(R.string.discord_button2_url)) },
                                        description = { Text(btn2Url) },
                                        searchTitle = stringResource(R.string.discord_button2_url),
                                        onClick = { showBtn2UrlDialog = true },
                                    ),
                                )
                            }
                        },
                )
            }

            // ── Refresh RPC ──
            val discordRefreshSuccess = stringResource(R.string.discord_refresh_success)
            val discordRefreshRateLimited = stringResource(R.string.discord_refresh_rate_limited)
            val discordRefreshError = stringResource(R.string.discord_refresh_error)
            AnimatedVisibility(
                visible = isLoggedIn && advancedMode && discordRPC,
                enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                exit = shrinkVertically(tween(300)) + fadeOut(tween(300)),
            ) {
                Material3SettingsGroup(
                    items =
                        listOf(
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_refresh_rpc)) },
                                description = { Text(stringResource(R.string.discord_refresh_rpc_description)) },
                                searchTitle = stringResource(R.string.discord_refresh_rpc),
                                searchDescription = stringResource(R.string.discord_refresh_rpc_description),
                                onClick = {
                                    if (currentSong == null) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = discordRefreshError,
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                        return@Material3SettingsItem
                                    }
                                    val artistName = currentSong.artists.joinToString { it.name }.ifEmpty { DiscordDefaults.UNKNOWN_ARTIST }
                                    val songTitle = currentSong.title
                                    val startTime = System.currentTimeMillis()
                                    val endTime = currentSong.duration?.let { startTime + it * 1000L }
                                    val activity =
                                        DiscordActivityBuilder.build(
                                            song = currentSong,
                                            artistName = artistName,
                                            albumName = currentSong.album?.name,
                                            artistThumbnail = currentSong.artists.firstOrNull()?.thumbnail,
                                            songTitle = songTitle,
                                            startTimestamp = startTime,
                                            endTimestamp = endTime,
                                            advancedMode = advancedMode,
                                            activityType = activityType.toIntOrNull() ?: DiscordActivity.TYPE_LISTENING,
                                            activityName = activityName,
                                            stateTemplate = stateTemplate,
                                            detailsTemplate = detailsTemplate,
                                            btn1Enabled = btn1Enabled,
                                            btn1Label = btn1Label,
                                            btn1Url = btn1Url,
                                            btn2Enabled = btn2Enabled,
                                            btn2Label = btn2Label,
                                            btn2Url = btn2Url,
                                        )
                                    coroutineScope.launch {
                                        val result =
                                            withContext(Dispatchers.IO) {
                                                DiscordRpcManager.refreshPresence(
                                                    activity = activity,
                                                    songId = currentSong.id,
                                                    isPlaying = playbackState == PlaybackState.READY,
                                                )
                                            }
                                        val message =
                                            when (result) {
                                                DiscordRpcManager.RefreshResult.Success -> discordRefreshSuccess

                                                DiscordRpcManager.RefreshResult.RateLimited -> discordRefreshRateLimited

                                                DiscordRpcManager.RefreshResult.NotReady,
                                                DiscordRpcManager.RefreshResult.Error,
                                                -> discordRefreshError
                                            }
                                        snackbarHostState.showSnackbar(
                                            message = message,
                                            duration = SnackbarDuration.Short,
                                        )
                                    }
                                },
                            ),
                        ),
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showActivityTypeDialog) {
        EnumDialog(
            onDismiss = { showActivityTypeDialog = false },
            onSelect = { value ->
                activityType = value
                Settings.shared.discordActivityType = value
                showActivityTypeDialog = false
                onPrefChanged()
            },
            title = stringResource(R.string.discord_activity_type),
            current = activityType,
            values =
                listOf(
                    DiscordDefaults.ACTIVITY_TYPE_LISTENING,
                    DiscordDefaults.ACTIVITY_TYPE_PLAYING,
                    DiscordDefaults.ACTIVITY_TYPE_WATCHING,
                    DiscordDefaults.ACTIVITY_TYPE_COMPETING,
                ),
            valueText = { value ->
                Text(
                    when (value) {
                        "0" -> stringResource(R.string.discord_activity_playing)
                        "3" -> stringResource(R.string.discord_activity_watching)
                        "5" -> stringResource(R.string.discord_activity_competing)
                        else -> stringResource(R.string.discord_activity_listening)
                    },
                )
            },
        )
    }

    if (showActivityNameDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_activity_name),
            value = activityName,
            onDone = {
                activityName = it
                Settings.shared.discordActivityName = it
                onPrefChanged()
            },
            onDismiss = { showActivityNameDialog = false },
        )
    }

    if (showStateDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_state),
            value = stateTemplate,
            onDone = {
                stateTemplate = it
                Settings.shared.discordStateTemplate = it
                onPrefChanged()
            },
            onDismiss = { showStateDialog = false },
        )
    }

    if (showDetailsDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_details),
            value = detailsTemplate,
            onDone = {
                detailsTemplate = it
                Settings.shared.discordDetailsTemplate = it
                onPrefChanged()
            },
            onDismiss = { showDetailsDialog = false },
        )
    }

    if (showBtn1LabelDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_button1_label),
            value = btn1Label,
            onDone = {
                val resolved = it.ifEmpty { DiscordDefaults.BUTTON1_LABEL }
                btn1Label = resolved
                Settings.shared.discordButton1Text = resolved
                onPrefChanged()
            },
            onDismiss = { showBtn1LabelDialog = false },
        )
    }

    if (showBtn1UrlDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_button1_url),
            value = btn1Url,
            onDone = {
                val resolved = it.ifEmpty { DiscordDefaults.BUTTON1_URL_TEMPLATE }
                btn1Url = resolved
                Settings.shared.discordButton1Url = resolved
                onPrefChanged()
            },
            onDismiss = { showBtn1UrlDialog = false },
        )
    }

    if (showBtn2LabelDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_button2_label),
            value = btn2Label,
            onDone = {
                val resolved = it.ifEmpty { DiscordDefaults.BUTTON2_LABEL }
                btn2Label = resolved
                Settings.shared.discordButton2Text = resolved
                onPrefChanged()
            },
            onDismiss = { showBtn2LabelDialog = false },
        )
    }

    if (showBtn2UrlDialog) {
        TemplateFieldDialog(
            title = stringResource(R.string.discord_button2_url),
            value = btn2Url,
            onDone = {
                val resolved = it.ifEmpty { DiscordDefaults.BUTTON2_URL }
                btn2Url = resolved
                Settings.shared.discordButton2Url = resolved
                onPrefChanged()
            },
            onDismiss = { showBtn2UrlDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TemplateFieldDialog(
    title: String,
    value: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(value) }

    androidx.compose.material3.BasicAlertDialog(
        onDismissRequest = onDismiss,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(title) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions =
                        KeyboardActions(onDone = {
                            onDone(text)
                            onDismiss()
                        }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DiscordTemplateRenderer.PLACEHOLDERS.forEach { placeholder ->
                        SuggestionChip(
                            onClick = { text += placeholder },
                            label = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    TextButton(onClick = {
                        onDone(text)
                        onDismiss()
                    }) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnumDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    title: String,
    current: String,
    values: List<String>,
    valueText: @Composable (String) -> Unit,
) {
    androidx.compose.material3.BasicAlertDialog(
        onDismissRequest = onDismiss,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(16.dp))
                values.forEach { value ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(value) }
                                .then(
                                    if (value == current) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                    } else {
                                        Modifier
                                    },
                                ).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == current,
                            onClick = { onSelect(value) },
                        )
                        Spacer(Modifier.width(12.dp))
                        valueText(value)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioButton(
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(20.dp),
    ) {
        if (selected) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(8.dp),
                ) {}
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RichPresencePreview(
    songTitle: String,
    artistName: String,
    albumName: String? = null,
    thumbnailUrl: String? = null,
    artistThumbnailUrl: String? = null,
    songId: String = "",
    artistId: String = "",
    albumId: String = "",
    durationMs: Long = 0L,
    currentPlaybackTimeMillis: Long = 0L,
    advancedMode: Boolean = false,
    activityType: String = DiscordDefaults.ACTIVITY_TYPE,
    stateTemplate: String = DiscordDefaults.STATE_TEMPLATE,
    detailsTemplate: String = DiscordDefaults.DETAILS_TEMPLATE,
    btn1Label: String = DiscordDefaults.BUTTON1_LABEL,
    btn1Url: String = DiscordDefaults.BUTTON1_URL_TEMPLATE,
    btn1Enabled: Boolean = true,
    btn2Label: String = DiscordDefaults.BUTTON2_LABEL,
    btn2Url: String = DiscordDefaults.BUTTON2_URL,
    btn2Enabled: Boolean = true,
    displayName: String = "",
    displayAvatar: String = "",
    connectionStatus: DiscordRpcManager.Status = DiscordRpcManager.Status.Disconnected,
) {
    val renderedState =
        if (advancedMode) {
            DiscordTemplateRenderer.render(
                stateTemplate.ifEmpty {
                    DiscordDefaults.STATE_TEMPLATE
                },
                songTitle,
                artistName,
                albumName,
                songId,
                artistId,
                albumId,
            )
        } else {
            artistName
        }
    val renderedDetails =
        if (advancedMode) {
            DiscordTemplateRenderer.render(
                detailsTemplate.ifEmpty {
                    DiscordDefaults.DETAILS_TEMPLATE
                },
                songTitle,
                artistName,
                albumName,
                songId,
                artistId,
                albumId,
            )
        } else {
            songTitle
        }
    val renderedBtn1Label =
        if (advancedMode) {
            DiscordTemplateRenderer.render(
                btn1Label.ifEmpty {
                    DiscordDefaults.BUTTON1_LABEL
                },
                songTitle,
                artistName,
                albumName,
                songId,
                artistId,
                albumId,
            )
        } else {
            DiscordDefaults.BUTTON1_LABEL
        }
    val renderedBtn2Label =
        if (advancedMode) {
            DiscordTemplateRenderer.render(
                btn2Label.ifEmpty {
                    DiscordDefaults.BUTTON2_LABEL
                },
                songTitle,
                artistName,
                albumName,
                songId,
                artistId,
                albumId,
            )
        } else {
            DiscordDefaults.BUTTON2_LABEL
        }

    val activityPrefix =
        when (activityType) {
            "0" -> stringResource(R.string.discord_activity_playing)
            "3" -> stringResource(R.string.discord_activity_watching)
            "5" -> stringResource(R.string.discord_activity_competing)
            else -> stringResource(R.string.discord_activity_listening)
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Card 1: Discord sidebar-style user status ──
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Avatar with connected dot
                Box(modifier = Modifier.size(47.dp)) {
                    if (displayAvatar.isNotEmpty()) {
                        com.metrolist.shared.ui.components.images.AsyncImage(
                            url = displayAvatar,
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .size(47.dp)
                                    .clip(CircleShape),
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(47.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.discord),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier =
                                    Modifier
                                        .size(28.dp)
                                        .align(Alignment.Center),
                            )
                        }
                    }
                    // Connected dot
                    if (connectionStatus == DiscordRpcManager.Status.Connected) {
                        Box(
                            modifier =
                                Modifier
                                    .size(14.dp)
                                    .align(Alignment.BottomEnd)
                                    .border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = CircleShape,
                                    ).padding(1.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF23A559)),
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifEmpty { stringResource(R.string.discord_guest) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector =
                                when (activityType) {
                                    "0", "5" -> MetrolistIcons.Filled.SportsEsports
                                    "3" -> MetrolistIcons.Filled.Tv
                                    else -> MetrolistIcons.Filled.MusicNote
                                },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = songTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // ── Card 2: Activity preview (album art, details, progress, buttons) ──
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "$activityPrefix $renderedState",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Start,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(108.dp)) {
                        if (thumbnailUrl != null) {
                            com.metrolist.shared.ui.components.images.AsyncImage(
                                url = thumbnailUrl,
                                contentDescription = albumName,
                                modifier =
                                    Modifier
                                        .size(96.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .align(Alignment.TopStart),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier =
                                    Modifier
                                        .size(96.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .align(Alignment.TopStart),
                            ) {}
                        }

                        if (artistThumbnailUrl != null) {
                            Box(
                                modifier =
                                    Modifier
                                        .border(
                                            2.dp,
                                            MaterialTheme.colorScheme.surfaceContainer,
                                            CircleShape,
                                        ).padding(2.dp)
                                        .align(Alignment.BottomEnd),
                            ) {
                                com.metrolist.shared.ui.components.images.AsyncImage(
                                    url = artistThumbnailUrl,
                                    contentDescription = artistName,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .clip(CircleShape),
                                )
                            }
                        }
                    }

                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                    ) {
                        Text(
                            text = renderedDetails,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Text(
                            text = renderedState,
                            color = MaterialTheme.colorScheme.secondary,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (albumName != null) {
                            Text(
                                text = albumName,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (activityType == "0" && durationMs > 0L) {
                            val remainingMs = (durationMs - currentPlaybackTimeMillis).coerceAtLeast(0L)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = MetrolistIcons.Filled.HourglassBottom,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = makeTimeString(remainingMs),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (activityType) {
                    // Listening / Watching: progress bar + elapsed / total
                    "2", "3" -> {
                        if (durationMs > 0L) {
                            LinearProgressIndicator(
                                progress = {
                                    if (durationMs >
                                        0
                                    ) {
                                        (currentPlaybackTimeMillis.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = makeTimeString(currentPlaybackTimeMillis),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                )
                                Text(
                                    text = makeTimeString(durationMs),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    // Competing: no progress indicator
                }

                Spacer(modifier = Modifier.height(8.dp))

                val ctx = LocalContext.current
                val isDark = isSystemInDarkTheme()

                if (btn1Enabled) {
                    PreviewButton(
                        label = renderedBtn1Label,
                        isDark = isDark,
                        onClick = {
                            val url =
                                DiscordTemplateRenderer.render(
                                    btn1Url.ifEmpty { DiscordDefaults.BUTTON1_URL_TEMPLATE },
                                    songTitle,
                                    artistName,
                                    albumName,
                                    songId,
                                )
                            try {
                                ctx.startActivitySafely(android.content.Intent(android.content.Intent.ACTION_VIEW, url.toUri()))
                            } catch (_: Exception) {
                            }
                        },
                    )
                }

                if (btn2Enabled) {
                    Spacer(Modifier.height(6.dp))
                    PreviewButton(
                        label = renderedBtn2Label,
                        isDark = isDark,
                        onClick = {
                            val url =
                                DiscordTemplateRenderer.render(
                                    btn2Url.ifEmpty { DiscordDefaults.BUTTON2_URL },
                                    songTitle,
                                    artistName,
                                    albumName,
                                    songId,
                                )
                            try {
                                ctx.startActivitySafely(android.content.Intent(android.content.Intent.ACTION_VIEW, url.toUri()))
                            } catch (_: Exception) {
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewButton(
    label: String,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    if (isDark) {
        androidx.compose.material3.OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(label)
        }
    } else {
        androidx.compose.material3.Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(label)
        }
    }
}

private const val TAG = "DiscordSvc"
