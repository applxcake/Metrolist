/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.screens.DiscordLoginDialog
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.listenbrainz.ListenBrainz
import com.metrolist.shared.discord.DiscordAuthSession
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.DiscordUser
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.utils.ScrobbleProvider
import com.metrolist.shared.utils.ScrobbleSessions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class IntegrationSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: @Composable (ColorScheme) -> Unit,
) {
    DISCORD("Discord", "Rich presence and status", MetrolistIcons.Outlined.Forum, { cs -> DiscordSettingsScreen(cs) }),
    LASTFM("Last.fm", "Music scrobbling and stats", MetrolistIconsBrand.LastFm, { cs -> LastFmSettingsScreen(cs) }),
    LISTEN_BRAINZ("ListenBrainz", "Music scrobbling and stats", MetrolistIcons.Outlined.MusicNote, { cs ->
        ListenBrainzSettingsScreen(cs)
    }),
    LISTEN_TOGETHER("Listen together", "Rooms, servers, and sync", MetrolistIcons.Outlined.Group, { cs ->
        ListenTogetherSettingsScreen(cs)
    }),
}

@Composable
fun IntegrationsOverlay(colorScheme: ColorScheme) {
    val sections =
        IntegrationSection.entries.map {
            OverlaySection(
                title = it.title,
                subtitle = it.subtitle,
                icon = it.icon,
            )
        }

    OverlayScaffold(
        title = "Integrations",
        onDismiss = { UiState.showIntegrationsSettings = false },
        sections = sections,
        colorScheme = colorScheme,
        searchEnabled = false,
        content = { index -> IntegrationSection.entries[index].screen(colorScheme) },
    )
}

@Composable
fun DiscordSettingsScreen(colorScheme: ColorScheme) {
    val coroutineScope = rememberCoroutineScope()
    var showLoginDialog by remember { mutableStateOf<DiscordAuthSession?>(null) }

    val accessToken by DiscordRpcManager.accessTokenFlow
        .collectAsState()
    val currentUser: DiscordUser? by DiscordRpcManager.currentUser
        .collectAsState()
    val connectionStatus by DiscordRpcManager.connectionStatus
        .collectAsState()
    val isLoggedIn = accessToken != null

    if (showLoginDialog != null) {
        DiscordLoginDialog(
            session = showLoginDialog!!,
            onDismissRequest = { showLoginDialog = null },
            onComplete = { showLoginDialog = null },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Discord Rich Presence",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        Material3SettingsGroup(
            title = "Account",
            colorScheme = colorScheme,
            searchKeywords = listOf("account", "discord", "login", "logout", "connection", "status", "rich presence"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = {
                            Column {
                                val statusText =
                                    when (connectionStatus) {
                                        DiscordRpcManager.Status.Connected -> "Connected"
                                        DiscordRpcManager.Status.Authorizing -> "Authorizing..."
                                        else -> if (isLoggedIn) "Disconnected" else "Not logged in"
                                    }
                                Text(
                                    if (isLoggedIn) currentUser?.name ?: currentUser?.username ?: "Logged in" else "Not logged in",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
                            }
                        },
                        trailingContent = {
                            if (isLoggedIn) {
                                OutlinedButton(onClick = {
                                    DiscordRpcManager.logout()
                                }) {
                                    Text("Logout")
                                }
                            } else {
                                Button(onClick = {
                                    showLoginDialog =
                                        DiscordRpcManager.auth
                                            .createSession()
                                }) {
                                    Text("Login")
                                }
                            }
                        },
                        enabled = true,
                        onClick = null,
                    ),
                ),
        )

        Material3SettingsGroup(
            title = "Basic Settings",
            colorScheme = colorScheme,
            searchKeywords =
                listOf(
                    "rich presence",
                    "app id",
                    "activity type",
                    "artist icons",
                    "paused",
                    "details",
                    "buttons",
                    "variables",
                    "discord",
                    "rpc",
                ),
            items =
                buildList {
                    add(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Outlined.Forum,
                            title = { Text("Enable Rich Presence") },
                            description = { Text("Share your current music on Discord") },
                            checked = DiscordRpcState.discordRpcEnabled,
                            enabled = isLoggedIn,
                            onClick = { DiscordRpcState.toggleDiscordRpc(!DiscordRpcState.discordRpcEnabled) },
                            trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcEnabled, enabled = isLoggedIn) },
                        ),
                    )

                    if (DiscordRpcState.discordRpcEnabled) {
                        var appIdInput by remember { mutableStateOf(DiscordRpcState.discordRpcAppId) }

                        add(
                            Material3SettingsItem(
                                title = {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text("App ID", style = MaterialTheme.typography.labelLarge, color = colorScheme.primary)
                                        Spacer(Modifier.height(6.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = appIdInput,
                                                onValueChange = {
                                                    appIdInput = it
                                                    DiscordRpcState.updateDiscordRpcAppId(it)
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                label = { Text("Discord application ID") },
                                                placeholder = { Text("Leave empty for default (Metrolist)") },
                                                singleLine = true,
                                            )
                                            Button(
                                                onClick = { DiscordRpcState.applyDiscordRpcAppId() },
                                                modifier = Modifier.align(Alignment.End),
                                            ) {
                                                Text("Apply")
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Determines the activity name shown in Discord. Create your own app at discord.com/developers/applications.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                enabled = true,
                                onClick = null,
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = {
                                    Column {
                                        Text("Activity Type", style = MaterialTheme.typography.labelLarge, color = colorScheme.primary)
                                        Spacer(Modifier.height(8.dp))
                                        val activityTypes =
                                            listOf(
                                                "LISTENING" to "Listening",
                                                "PLAYING" to "Playing",
                                                "WATCHING" to "Watching",
                                                "COMPETING" to "Competing",
                                            )
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            activityTypes.forEach { (key, label) ->
                                                FilterChip(
                                                    selected = DiscordRpcState.discordRpcActivityType == key,
                                                    onClick = { DiscordRpcState.updateDiscordRpcActivityType(key) },
                                                    label = { Text(label) },
                                                )
                                            }
                                        }
                                    }
                                },
                                enabled = true,
                                onClick = null,
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Show artist icons") },
                                description = { Text("Display artist profile pictures in Discord status") },
                                checked = DiscordRpcState.discordRpcShowArtistIcon,
                                onClick = { DiscordRpcState.toggleDiscordRpcShowArtistIcon(!DiscordRpcState.discordRpcShowArtistIcon) },
                                trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcShowArtistIcon, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Show when paused") },
                                description = { Text("Keep your status visible even when music is not playing") },
                                checked = DiscordRpcState.discordRpcShowIdle,
                                onClick = { DiscordRpcState.toggleDiscordRpcShowIdle(!DiscordRpcState.discordRpcShowIdle) },
                                trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcShowIdle, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Show Details") },
                                description = { Text("Show song title as primary status") },
                                checked = DiscordRpcState.discordRpcUseDetails,
                                onClick = { DiscordRpcState.toggleDiscordRpcUseDetails(!DiscordRpcState.discordRpcUseDetails) },
                                trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcUseDetails, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Show Buttons") },
                                description = { Text("Show clickable buttons in your Discord profile") },
                                checked = DiscordRpcState.discordRpcShowButtons,
                                onClick = { DiscordRpcState.toggleDiscordRpcShowButtons(!DiscordRpcState.discordRpcShowButtons) },
                                trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcShowButtons, enabled = true) },
                            ),
                        )

                        if (DiscordRpcState.discordRpcShowButtons) {
                            addAll(
                                DiscordButtonConfig(
                                    number = 1,
                                    visible = DiscordRpcState.discordRpcButton1Visible,
                                    onVisibleChange = { DiscordRpcState.toggleDiscordRpcButton1Visible(it) },
                                    label = DiscordRpcState.discordRpcButton1Text,
                                    onLabelChange = { DiscordRpcState.updateDiscordRpcButton1Text(it) },
                                    url = DiscordRpcState.discordRpcButton1Url,
                                    onUrlChange = { DiscordRpcState.updateDiscordRpcButton1Url(it) },
                                    colorScheme = colorScheme,
                                ),
                            )

                            addAll(
                                DiscordButtonConfig(
                                    number = 2,
                                    visible = DiscordRpcState.discordRpcButton2Visible,
                                    onVisibleChange = { DiscordRpcState.toggleDiscordRpcButton2Visible(it) },
                                    label = DiscordRpcState.discordRpcButton2Text,
                                    onLabelChange = { DiscordRpcState.updateDiscordRpcButton2Text(it) },
                                    url = DiscordRpcState.discordRpcButton2Url,
                                    onUrlChange = { DiscordRpcState.updateDiscordRpcButton2Url(it) },
                                    colorScheme = colorScheme,
                                ),
                            )

                            add(
                                Material3SettingsItem(
                                    title = {
                                        Column {
                                            Text(
                                                "Available variables:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "{song_name}  •  {artist_name}  •  {album_name}  •  {video_id}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    enabled = true,
                                    onClick = null,
                                ),
                            )
                        }
                    }
                },
        )
    }
}

@Composable
private fun DiscordButtonConfig(
    number: Int,
    visible: Boolean,
    onVisibleChange: (Boolean) -> Unit,
    label: String,
    onLabelChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    colorScheme: ColorScheme,
): List<Material3SettingsItem> =
    buildList {
        add(
            Material3SettingsItem(
                title = { Text("Button $number") },
                checked = visible,
                onClick = { onVisibleChange(!visible) },
                trailingContent = { SettingsSwitch(checked = visible, enabled = true) },
            ),
        )

        if (visible) {
            add(
                Material3SettingsItem(
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = label,
                                onValueChange = onLabelChange,
                                label = { Text("Label") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = url,
                                onValueChange = onUrlChange,
                                label = { Text("URL") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                        }
                    },
                    enabled = true,
                    onClick = null,
                ),
            )
        }
    }

@Composable
fun LastFmSettingsScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    var showLoginDialog by remember { mutableStateOf(false) }
    val lastfmUsername = Settings.shared.lastFmUsername
    val lastfmSession = Settings.shared.lastFmSession
    val isLoggedIn = lastfmSession.isNotEmpty()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Last.fm",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Text(
            "Connect Last.fm and tune scrobble behavior.",
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
        )

        Material3SettingsGroup(
            title = "Account",
            colorScheme = colorScheme,
            searchKeywords = listOf("account", "last.fm", "login", "logout", "username", "scrobble"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = {
                            Column {
                                Text(
                                    if (isLoggedIn) "Logged in as $lastfmUsername" else "Not logged in",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "Scrobble your music to Last.fm",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailingContent = {
                            if (isLoggedIn) {
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        ScrobbleSessions.disconnect(ScrobbleProvider.LAST_FM)
                                        withContext(Dispatchers.IO) {
                                            HistoryRepository
                                                .clearQueuedScrobbles()
                                        }
                                    }
                                }) {
                                    Text("Logout")
                                }
                            } else {
                                Button(onClick = { showLoginDialog = true }) {
                                    Text("Login")
                                }
                            }
                        },
                        enabled = true,
                        onClick = null,
                    ),
                ),
        )

        if (isLoggedIn) {
            var scrobblingEnabled by remember { mutableStateOf(Settings.shared.lastFmEnabled) }
            var useNowPlaying by remember { mutableStateOf(Settings.shared.lastFmUseNowPlaying) }
            var scrobbleDelayPercent by remember {
                mutableStateOf(Settings.shared.lastFmDelayPercent)
            }
            var scrobbleMinDuration by remember { mutableStateOf(Settings.shared.lastFmMinDuration) }
            var scrobbleMaxDelay by remember { mutableStateOf(Settings.shared.lastFmMaxDelay) }

            Material3SettingsGroup(
                title = "Scrobbling",
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "scrobble",
                        "now playing",
                        "sensitivity",
                        "duration",
                        "delay",
                        "percentage",
                        "minimum",
                        "maximum",
                        "last.fm",
                    ),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Enable Scrobbling") },
                            description = { Text("Automatically scrobble tracks") },
                            enabled = true,
                            checked = scrobblingEnabled,
                            onClick = {
                                scrobblingEnabled = !scrobblingEnabled
                                Settings.shared.lastFmEnabled = scrobblingEnabled
                            },
                            trailingContent = { SettingsSwitch(checked = scrobblingEnabled, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = { Text("Send Now Playing") },
                            description = { Text("Update your Last.fm status while listening") },
                            enabled = true,
                            checked = useNowPlaying,
                            onClick = {
                                useNowPlaying = !useNowPlaying
                                Settings.shared.lastFmUseNowPlaying = useNowPlaying
                            },
                            trailingContent = { SettingsSwitch(checked = useNowPlaying, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = {
                                Column {
                                    Text(
                                        "Scrobble Sensitivity",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(8.dp))

                                    Text(
                                        "Percentage: ${(scrobbleDelayPercent * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Slider(
                                        value = scrobbleDelayPercent,
                                        onValueChange = {
                                            scrobbleDelayPercent = it
                                            Settings.shared.lastFmDelayPercent = it
                                        },
                                        valueRange = 0.3f..0.95f,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Text("Minimum Track Duration: ${scrobbleMinDuration}s", style = MaterialTheme.typography.bodySmall)
                                    Slider(
                                        value = scrobbleMinDuration.toFloat(),
                                        onValueChange = {
                                            scrobbleMinDuration = it.toInt()
                                            Settings.shared.lastFmMinDuration = it.toInt()
                                        },
                                        valueRange = 10f..60f,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Text("Maximum Delay: ${scrobbleMaxDelay}s", style = MaterialTheme.typography.bodySmall)
                                    Slider(
                                        value = scrobbleMaxDelay.toFloat(),
                                        onValueChange = {
                                            scrobbleMaxDelay = it.toInt()
                                            Settings.shared.lastFmMaxDelay = it.toInt()
                                        },
                                        valueRange = 30f..360f,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Text(
                                        "Changes save automatically.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 12.dp),
                                    )
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
        }
    }

    if (showLoginDialog) {
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var isLoggingIn by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var passwordVisible by rememberSaveable { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isLoggingIn) showLoginDialog = false },
            title = { Text("Login to Last.fm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            val image = if (passwordVisible) MetrolistIcons.Filled.Visibility else MetrolistIcons.Filled.VisibilityOff
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = image,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                )
                            }
                        },
                    )
                    errorMsg?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (isLoggingIn) {
                        LinearProgressIndicator(
                            modifier =
                                Modifier.fillMaxWidth().semantics {
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = "Logging in to Last.fm"
                                },
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isLoggingIn && username.isNotBlank() && password.isNotEmpty(),
                    onClick = {
                        isLoggingIn = true
                        errorMsg = null
                        scope.launch {
                            val result =
                                withContext(Dispatchers.IO) {
                                    LastFM.getMobileSession(GlobalInnerTube.client, username, password)
                                }
                            result
                                .onSuccess { resp ->
                                    val session = resp.session ?: return@onSuccess
                                    ScrobbleSessions.connectLastFm(session.name, session.key)
                                    showLoginDialog = false
                                }.onFailure { e ->
                                    errorMsg =
                                        if (e.message?.contains("error (4)") == true ||
                                            e.message?.contains("Authentication Failed") == true
                                        ) {
                                            "Invalid username or password. Please check your Last.fm credentials."
                                        } else {
                                            e.message ?: "Login failed"
                                        }
                                }
                            isLoggingIn = false
                        }
                    },
                ) {
                    Text("Login")
                }
            },
            dismissButton = {
                TextButton(enabled = !isLoggingIn, onClick = { showLoginDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun ListenBrainzSettingsScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    var showListenBrainzDialog by remember { mutableStateOf(false) }
    val listenBrainzToken = Settings.shared.listenBrainzToken
    val listenBrainzUsername = Settings.shared.listenBrainzUsername
    var listenBrainzEnabled by remember { mutableStateOf(Settings.shared.listenBrainzEnabled) }
    var listenBrainzNowPlaying by remember { mutableStateOf(Settings.shared.listenBrainzUseNowPlaying) }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "ListenBrainz",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Text(
            "Connect ListenBrainz and tune scrobble behavior.",
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
        )

        Material3SettingsGroup(
            title = "Account",
            colorScheme = colorScheme,
            searchKeywords = listOf("account", "listenbrainz", "connect", "token", "login", "logout"),
            items =
                listOf(
                    Material3SettingsItem(
                        title = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (listenBrainzToken.isNotBlank()) "Connected as $listenBrainzUsername" else "Not connected",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text("Submit listens using your ListenBrainz token", color = colorScheme.onSurfaceVariant)
                                }
                                if (listenBrainzToken.isNotBlank()) {
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            ScrobbleSessions.disconnect(ScrobbleProvider.LISTEN_BRAINZ)
                                        }
                                    }) { Text("Logout") }
                                } else {
                                    Button(onClick = { showListenBrainzDialog = true }) { Text("Connect") }
                                }
                            }
                        },
                        enabled = true,
                        onClick = null,
                    ),
                ),
        )

        if (listenBrainzToken.isNotBlank()) {
            Material3SettingsGroup(
                title = "Scrobbling",
                colorScheme = colorScheme,
                searchKeywords = listOf("scrobble", "now playing", "status", "listenbrainz"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Enable Scrobbling") },
                            description = { Text("Submit played tracks to ListenBrainz") },
                            enabled = true,
                            checked = listenBrainzEnabled,
                            onClick = {
                                listenBrainzEnabled = !listenBrainzEnabled
                                Settings.shared.listenBrainzEnabled = listenBrainzEnabled
                            },
                            trailingContent = { SettingsSwitch(checked = listenBrainzEnabled, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = { Text("Send Now Playing") },
                            description = { Text("Update your ListenBrainz status while listening") },
                            enabled = true,
                            checked = listenBrainzNowPlaying,
                            onClick = {
                                listenBrainzNowPlaying = !listenBrainzNowPlaying
                                Settings.shared.listenBrainzUseNowPlaying = listenBrainzNowPlaying
                            },
                            trailingContent = { SettingsSwitch(checked = listenBrainzNowPlaying, enabled = true) },
                        ),
                    ),
            )
        }
    }

    if (showListenBrainzDialog) {
        var token by remember { mutableStateOf("") }
        var isConnecting by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!isConnecting) showListenBrainzDialog = false },
            title = { Text("Connect ListenBrainz") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("User token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        isError = error != null,
                        supportingText = error?.let { message -> { Text(message) } },
                    )
                    if (isConnecting) {
                        LinearProgressIndicator(
                            modifier =
                                Modifier.fillMaxWidth().semantics {
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = "Connecting to ListenBrainz"
                                },
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = token.isNotBlank() && !isConnecting,
                    onClick = {
                        isConnecting = true
                        scope.launch {
                            val result =
                                withContext(Dispatchers.IO) {
                                    ListenBrainz.validateToken(GlobalInnerTube.client, token.trim())
                                }
                            result
                                .onSuccess { user ->
                                    ScrobbleSessions.connectListenBrainz(user.username, token.trim())
                                    listenBrainzEnabled = true
                                    showListenBrainzDialog = false
                                }.onFailure { failure -> error = failure.message ?: "Connection failed" }
                            isConnecting = false
                        }
                    },
                ) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { showListenBrainzDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun UpdatesSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Updates",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        Material3SettingsGroup(
            title = "Update Settings",
            colorScheme = colorScheme,
            searchKeywords = listOf("update", "version", "check", "download", "install", "release"),
            items =
                buildList {
                    add(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Outlined.Update,
                            title = { Text("Check for updates") },
                            description = { Text("Automatically checks for new app versions") },
                            enabled = true,
                            checked = Settings.shared.checkForUpdates,
                            onClick = {
                                val newValue = !Settings.shared.checkForUpdates
                                Settings.shared.checkForUpdates = newValue
                                if (newValue) AppState.checkForUpdates()
                            },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.checkForUpdates, enabled = true) },
                        ),
                    )
                    if (UiState.availableUpdate != null) {
                        add(
                            Material3SettingsItem(
                                icon = MetrolistIcons.Outlined.NewReleases,
                                title = {
                                    Text(
                                        when {
                                            UiState.isDownloadingUpdate -> "Downloading update manager"
                                            UiState.updateDownloadError != null -> "Update failed"
                                            else -> "Update available"
                                        },
                                    )
                                },
                                description = { Text(UiState.updateDownloadError ?: "Version ${UiState.availableUpdate} is available") },
                                onClick = { AppState.installUpdate() },
                                trailingContent = {
                                    Icon(
                                        MetrolistIcons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                },
                            ),
                        )
                    }
                },
        )
    }
}
