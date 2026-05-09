/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Update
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.composeApp.state.AppState
import com.metrolist.shared.api.lastfm.LastFM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.metrolist.composeApp.state.AppSettings
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.DiscordRpcState
import com.metrolist.composeApp.state.SettingsState

private enum class IntegrationSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: @Composable (ColorScheme) -> Unit,
) {
    DISCORD("Discord", "Rich presence and status", Icons.Outlined.Forum, { cs -> DiscordSettingsScreen(cs) }),
    LASTFM("Last.fm", "Music scrobbling and stats", Icons.Outlined.MusicNote, { cs -> LastFmSettingsScreen(cs) }),
    UPDATES("Updates", "App update settings", Icons.Outlined.Update, { cs -> UpdatesSettingsScreen(cs) }),
}

@Composable
fun IntegrationsOverlay(colorScheme: ColorScheme) {
    var selectedSection by remember { mutableStateOf(IntegrationSection.DISCORD) }

    Dialog(
        onDismissRequest = { UiState.showIntegrationsSettings = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier =
                Modifier
                    .width(900.dp)
                    .height(640.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier =
                        Modifier
                            .width(240.dp)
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
                                        .clickable { selectedSection = section }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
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

                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(colorScheme.outlineVariant),
                )

                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                ) {
                    AnimatedContent(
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
                            Icons.Default.Close,
                            contentDescription = "Close",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiscordSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Discord Rich Presence",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        SettingsGroup(title = "Basic Settings", colorScheme = colorScheme) {
            SettingsToggleWithIcon(
                title = "Enable Rich Presence",
                subtitle = "Share your current music on Discord",
                icon = Icons.Outlined.Forum,
                checked = DiscordRpcState.discordRpcEnabled,
                onCheckedChange = { DiscordRpcState.toggleDiscordRpc(it) },
                colorScheme = colorScheme,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = appIdInput,
                            onValueChange = {
                                appIdInput = it
                                DiscordRpcState.updateDiscordRpcAppId(it)
                            },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Leave empty for default (Metrolist)") },
                            singleLine = true,
                        )
                        Button(onClick = { DiscordRpcState.applyDiscordRpcAppId() }) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        imageVector = if (visible) Icons.Filled.Check else Icons.Filled.Close,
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
    var lastfmUsername by remember { mutableStateOf(AppSettings.settings.getString("LASTFM_USERNAME", "")) }
    var lastfmSession by remember { mutableStateOf(AppSettings.settings.getString("LASTFM_SESSION", "")) }
    val isLoggedIn = lastfmSession.isNotEmpty()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Last.fm Scrobbling",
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
                        lastfmSession = ""
                        lastfmUsername = ""
                        AppSettings.settings.remove("LASTFM_SESSION")
                        AppSettings.settings.remove("LASTFM_USERNAME")
                        LastFM.sessionKey = null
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
            Spacer(Modifier.height(16.dp))

            var scrobblingEnabled by remember { mutableStateOf(AppSettings.settings.getBoolean("LASTFM_ENABLED", true)) }
            var useNowPlaying by remember { mutableStateOf(AppSettings.settings.getBoolean("LASTFM_USE_NOW_PLAYING", true)) }
            var scrobbleDelayPercent by remember {
                mutableStateOf(
                    AppSettings.settings.getFloat(
                        "LASTFM_DELAY_PERCENT",
                        0.5f,
                    ),
                )
            }
            var scrobbleMinDuration by remember { mutableStateOf(AppSettings.settings.getInt("LASTFM_MIN_DURATION", 30)) }
            var scrobbleMaxDelay by remember { mutableStateOf(AppSettings.settings.getInt("LASTFM_MAX_DELAY", 180)) }

            SettingsGroup(title = "Scrobbling", colorScheme = colorScheme) {
                SettingsToggle(
                    title = "Enable Scrobbling",
                    subtitle = "Automatically scrobble tracks",
                    checked = scrobblingEnabled,
                    onCheckedChange = {
                        scrobblingEnabled = it
                        AppSettings.settings.putBoolean("LASTFM_ENABLED", it)
                    },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Send Now Playing",
                    subtitle = "Update your Last.fm status while listening",
                    checked = useNowPlaying,
                    onCheckedChange = {
                        useNowPlaying = it
                        AppSettings.settings.putBoolean("LASTFM_USE_NOW_PLAYING", it)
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
                            AppSettings.settings.putFloat("LASTFM_DELAY_PERCENT", it)
                        },
                        valueRange = 0.3f..0.95f,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Minimum Track Duration: ${scrobbleMinDuration}s", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = scrobbleMinDuration.toFloat(),
                        onValueChange = {
                            scrobbleMinDuration = it.toInt()
                            AppSettings.settings.putInt("LASTFM_MIN_DURATION", it.toInt())
                        },
                        valueRange = 10f..60f,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Maximum Delay: ${scrobbleMaxDelay}s", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = scrobbleMaxDelay.toFloat(),
                        onValueChange = {
                            scrobbleMaxDelay = it.toInt()
                            AppSettings.settings.putInt("LASTFM_MAX_DELAY", it.toInt())
                        },
                        valueRange = 30f..360f,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = { },
                        modifier = Modifier.align(Alignment.End),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Text("Save Config", style = MaterialTheme.typography.labelMedium)
                    }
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
                            val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = image, contentDescription = null)
                            }
                        },
                    )
                    errorMsg?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (isLoggingIn) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isLoggingIn && username.isNotBlank() && password.isNotEmpty(),
                    onClick = {
                        isLoggingIn = true
                        errorMsg = null
                        scope.launch(Dispatchers.IO) {
                            LastFM
                                .getMobileSession(AppState.client, username, password)
                                .onSuccess { resp ->
                                    val session = resp.session
                                    if (session != null) {
                                        lastfmSession = session.key
                                        lastfmUsername = session.name
                                        AppSettings.settings.putString("LASTFM_SESSION", lastfmSession)
                                        AppSettings.settings.putString("LASTFM_USERNAME", lastfmUsername)
                                        LastFM.sessionKey = lastfmSession
                                        scope.launch(Dispatchers.Main) {
                                            showLoginDialog = false
                                            isLoggingIn = false
                                        }
                                    } else {
                                        scope.launch(Dispatchers.Main) {
                                            errorMsg = "Invalid session response"
                                            isLoggingIn = false
                                        }
                                    }
                                }.onFailure { e ->
                                    scope.launch(Dispatchers.Main) {
                                        errorMsg = e.message ?: "Login failed"
                                        isLoggingIn = false
                                    }
                                }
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
                icon = Icons.Outlined.Update,
                checked = SettingsState.checkForUpdates,
                onCheckedChange = { AppState.toggleCheckForUpdates(it) },
                colorScheme = colorScheme,
            )

            if (UiState.availableUpdate != null) {
                SettingsNavigationWithIcon(
                    title = "Update available",
                    subtitle = "Version ${UiState.availableUpdate} is available",
                    icon = Icons.Outlined.NewReleases,
                    colorScheme = colorScheme,
                    onClick = { AppState.openUpdatePage() },
                )
            }
        }
    }
}
