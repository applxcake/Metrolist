/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.listenbrainz.ListenBrainz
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
    var selectedSection by remember { mutableStateOf(IntegrationSection.DISCORD) }
    var showCompactDetail by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { UiState.showIntegrationsSettings = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier =
                Modifier
                    .padding(16.dp)
                    .widthIn(max = 900.dp)
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .fillMaxHeight(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val compact = maxWidth < 680.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    if (!compact || !showCompactDetail) {
                        Column(
                            modifier =
                                Modifier
                                    .then(if (compact) Modifier.fillMaxWidth() else Modifier.width(240.dp))
                                    .fillMaxHeight()
                                    .background(colorScheme.surfaceContainerLowest)
                                    .padding(16.dp),
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Integrations",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                )
                            }

                            Spacer(Modifier.height(24.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                IntegrationSection.entries.forEach { section ->
                                    val isSelected = selectedSection == section

                                    val animatedIconColor by animateColorAsState(
                                        targetValue = if (isSelected) colorScheme.secondaryContainer else colorScheme.surfaceContainerHigh,
                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                        label = "iconBgColor",
                                    )
                                    val animatedIconTint by animateColorAsState(
                                        targetValue = if (isSelected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                                        label = "iconTint",
                                    )

                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .selectable(
                                                    selected = isSelected,
                                                    role = Role.Tab,
                                                    onClick = {
                                                        selectedSection = section
                                                        showCompactDetail = true
                                                    },
                                                ).padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            modifier = Modifier.size(40.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            color = animatedIconColor,
                                        ) {
                                            Icon(
                                                section.icon,
                                                contentDescription = section.title,
                                                tint = animatedIconTint,
                                                modifier =
                                                    Modifier
                                                        .fillMaxSize()
                                                        .padding(8.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                section.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = colorScheme.onSurface,
                                            )
                                            Text(
                                                section.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!compact) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .background(colorScheme.outlineVariant),
                        )
                    }

                    if (!compact || showCompactDetail) {
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                        ) {
                            AnimatedContent(
                                modifier = Modifier.padding(top = if (compact) 56.dp else 0.dp),
                                targetState = selectedSection,
                                transitionSpec = {
                                    val isForward = targetState.ordinal > initialState.ordinal
                                    (
                                        slideInVertically(
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                            initialOffsetY = { if (isForward) it else -it },
                                        ) +
                                            fadeIn(
                                                animationSpec = tween(300),
                                            )
                                    ) togetherWith (
                                        slideOutVertically(
                                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                                            targetOffsetY = { if (isForward) -it else it },
                                        ) +
                                            fadeOut(
                                                animationSpec = tween(200),
                                            )
                                    )
                                },
                                label = "integrationsContent",
                            ) { section ->
                                section.screen(colorScheme)
                            }

                            IconButton(
                                onClick = { UiState.showIntegrationsSettings = false },
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(36.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.Close,
                                    contentDescription = "Close",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (compact) {
                                IconButton(
                                    onClick = { showCompactDetail = false },
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                ) {
                                    Icon(
                                        MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to integration categories",
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                if (compact && !showCompactDetail) {
                    IconButton(
                        onClick = { UiState.showIntegrationsSettings = false },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) {
                        Icon(MetrolistIcons.Default.Close, contentDescription = "Close", tint = colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun DiscordSettingsScreen(colorScheme: ColorScheme) {
    val coroutineScope = rememberCoroutineScope()
    var showLoginDialog by remember { mutableStateOf<com.metrolist.shared.discord.DiscordAuthSession?>(null) }

    val accessToken by com.metrolist.shared.discord.DiscordRpcManager.accessTokenFlow
        .collectAsState()
    val currentUser: com.metrolist.shared.discord.DiscordUser? by com.metrolist.shared.discord.DiscordRpcManager.currentUser
        .collectAsState()
    val connectionStatus by com.metrolist.shared.discord.DiscordRpcManager.connectionStatus
        .collectAsState()
    val isLoggedIn = accessToken != null

    if (showLoginDialog != null) {
        com.metrolist.desktop.ui.screens.DiscordLoginDialog(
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

        SettingsGroup(title = "Account", colorScheme = colorScheme) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    val statusText =
                        when (connectionStatus) {
                            com.metrolist.shared.discord.DiscordRpcManager.Status.Connected -> "Connected"
                            com.metrolist.shared.discord.DiscordRpcManager.Status.Authorizing -> "Authorizing..."
                            else -> if (isLoggedIn) "Disconnected" else "Not logged in"
                        }
                    Text(
                        if (isLoggedIn) currentUser?.name ?: currentUser?.username ?: "Logged in" else "Not logged in",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(statusText, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
                }

                if (isLoggedIn) {
                    OutlinedButton(onClick = {
                        com.metrolist.shared.discord.DiscordRpcManager
                            .logout()
                    }) {
                        Text("Logout")
                    }
                } else {
                    Button(onClick = {
                        showLoginDialog =
                            com.metrolist.shared.discord.DiscordRpcManager.auth
                                .createSession()
                    }) {
                        Text("Login")
                    }
                }
            }
        }

        SettingsGroup(title = "Basic Settings", colorScheme = colorScheme) {
            SettingsToggleWithIcon(
                title = "Enable Rich Presence",
                subtitle = "Share your current music on Discord",
                icon = MetrolistIcons.Outlined.Forum,
                checked = DiscordRpcState.discordRpcEnabled,
                onCheckedChange = { DiscordRpcState.toggleDiscordRpc(it) },
                colorScheme = colorScheme,
                enabled = isLoggedIn,
            )

            if (DiscordRpcState.discordRpcEnabled) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                var appIdInput by remember { mutableStateOf(DiscordRpcState.discordRpcAppId) }
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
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

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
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

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                SettingsToggle(
                    title = "Show artist icons",
                    subtitle = "Display artist profile pictures in Discord status",
                    checked = DiscordRpcState.discordRpcShowArtistIcon,
                    onCheckedChange = { DiscordRpcState.toggleDiscordRpcShowArtistIcon(it) },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Show when paused",
                    subtitle = "Keep your status visible even when music is not playing",
                    checked = DiscordRpcState.discordRpcShowIdle,
                    onCheckedChange = { DiscordRpcState.toggleDiscordRpcShowIdle(it) },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Show Details",
                    subtitle = "Show song title as primary status",
                    checked = DiscordRpcState.discordRpcUseDetails,
                    onCheckedChange = { DiscordRpcState.toggleDiscordRpcUseDetails(it) },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Show Buttons",
                    subtitle = "Show clickable buttons in your Discord profile",
                    checked = DiscordRpcState.discordRpcShowButtons,
                    onCheckedChange = { DiscordRpcState.toggleDiscordRpcShowButtons(it) },
                    colorScheme = colorScheme,
                )

                if (DiscordRpcState.discordRpcShowButtons) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    DiscordButtonConfig(
                        number = 1,
                        visible = DiscordRpcState.discordRpcButton1Visible,
                        onVisibleChange = { DiscordRpcState.toggleDiscordRpcButton1Visible(it) },
                        label = DiscordRpcState.discordRpcButton1Text,
                        onLabelChange = { DiscordRpcState.updateDiscordRpcButton1Text(it) },
                        url = DiscordRpcState.discordRpcButton1Url,
                        onUrlChange = { DiscordRpcState.updateDiscordRpcButton1Url(it) },
                        colorScheme = colorScheme,
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = colorScheme.outlineVariant.copy(alpha = 0.3f),
                    )

                    DiscordButtonConfig(
                        number = 2,
                        visible = DiscordRpcState.discordRpcButton2Visible,
                        onVisibleChange = { DiscordRpcState.toggleDiscordRpcButton2Visible(it) },
                        label = DiscordRpcState.discordRpcButton2Text,
                        onLabelChange = { DiscordRpcState.updateDiscordRpcButton2Text(it) },
                        url = DiscordRpcState.discordRpcButton2Url,
                        onUrlChange = { DiscordRpcState.updateDiscordRpcButton2Url(it) },
                        colorScheme = colorScheme,
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "Available variables:",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "{song_name}  •  {artist_name}  •  {album_name}  •  {video_id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }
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
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Button $number",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.primary,
            )
            Switch(
                checked = visible,
                onCheckedChange = onVisibleChange,
                thumbContent = {
                    Icon(
                        imageVector = if (visible) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                },
            )
        }

        if (visible) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = label,
                onValueChange = onLabelChange,
                label = { Text("Label") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = url,
                onValueChange = onUrlChange,
                label = { Text("URL") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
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

        SettingsGroup(title = "Account", colorScheme = colorScheme) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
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

                if (isLoggedIn) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            ScrobbleSessions.disconnect(ScrobbleProvider.LAST_FM)
                            withContext(Dispatchers.IO) {
                                com.metrolist.desktop.utils.HistoryRepository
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
            }
        }

        if (isLoggedIn) {
            var scrobblingEnabled by remember { mutableStateOf(Settings.shared.lastFmEnabled) }
            var useNowPlaying by remember { mutableStateOf(Settings.shared.lastFmUseNowPlaying) }
            var scrobbleDelayPercent by remember {
                mutableStateOf(Settings.shared.lastFmDelayPercent)
            }
            var scrobbleMinDuration by remember { mutableStateOf(Settings.shared.lastFmMinDuration) }
            var scrobbleMaxDelay by remember { mutableStateOf(Settings.shared.lastFmMaxDelay) }

            SettingsGroup(title = "Scrobbling", colorScheme = colorScheme) {
                SettingsToggle(
                    title = "Enable Scrobbling",
                    subtitle = "Automatically scrobble tracks",
                    checked = scrobblingEnabled,
                    onCheckedChange = {
                        scrobblingEnabled = it
                        Settings.shared.lastFmEnabled = it
                    },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Send Now Playing",
                    subtitle = "Update your Last.fm status while listening",
                    checked = useNowPlaying,
                    onCheckedChange = {
                        useNowPlaying = it
                        Settings.shared.lastFmUseNowPlaying = it
                    },
                    colorScheme = colorScheme,
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                Column(Modifier.padding(16.dp)) {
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
            }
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

        SettingsGroup(title = "Account", colorScheme = colorScheme) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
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
        }

        if (listenBrainzToken.isNotBlank()) {
            SettingsGroup(title = "Scrobbling", colorScheme = colorScheme) {
                SettingsToggle(
                    title = "Enable Scrobbling",
                    subtitle = "Submit played tracks to ListenBrainz",
                    checked = listenBrainzEnabled,
                    onCheckedChange = {
                        listenBrainzEnabled = it
                        Settings.shared.listenBrainzEnabled = it
                    },
                    colorScheme = colorScheme,
                )
                SettingsToggle(
                    title = "Send Now Playing",
                    subtitle = "Update your ListenBrainz status while listening",
                    checked = listenBrainzNowPlaying,
                    onCheckedChange = {
                        listenBrainzNowPlaying = it
                        Settings.shared.listenBrainzUseNowPlaying = it
                    },
                    colorScheme = colorScheme,
                )
            }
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

        SettingsGroup(title = "Update Settings", colorScheme = colorScheme) {
            SettingsToggleWithIcon(
                title = "Check for updates",
                subtitle = "Automatically checks for new app versions",
                icon = MetrolistIcons.Outlined.Update,
                checked = Settings.shared.checkForUpdates,
                onCheckedChange = {
                    Settings.shared.checkForUpdates = it
                    if (it) AppState.checkForUpdates()
                },
                colorScheme = colorScheme,
            )

            if (UiState.availableUpdate != null) {
                SettingsNavigationWithIcon(
                    title =
                        when {
                            UiState.isDownloadingUpdate -> "Downloading update manager"
                            UiState.updateDownloadError != null -> "Update failed"
                            else -> "Update available"
                        },
                    subtitle = UiState.updateDownloadError ?: "Version ${UiState.availableUpdate} is available",
                    icon = MetrolistIcons.Outlined.NewReleases,
                    colorScheme = colorScheme,
                    onClick = { AppState.installUpdate() },
                )
            }
        }
    }
}
