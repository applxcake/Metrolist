/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.screens.settings.Material3SettingsGroup
import com.metrolist.desktop.ui.screens.settings.Material3SettingsItem
import com.metrolist.desktop.ui.screens.settings.SettingsSwitch
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.activity_type
import com.metrolist.shared.generated.resources.app_id
import com.metrolist.shared.generated.resources.apply
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.basic_settings
import com.metrolist.shared.generated.resources.brand_lastfm
import com.metrolist.shared.generated.resources.button_number
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.connect_listenbrainz_failed
import com.metrolist.shared.generated.resources.connect_to_listenbrainz_in_progress
import com.metrolist.shared.generated.resources.discord_account_section
import com.metrolist.shared.generated.resources.discord_activity_competing
import com.metrolist.shared.generated.resources.discord_activity_listening
import com.metrolist.shared.generated.resources.discord_activity_playing
import com.metrolist.shared.generated.resources.discord_activity_watching
import com.metrolist.shared.generated.resources.discord_app_id_help
import com.metrolist.shared.generated.resources.discord_app_id_placeholder
import com.metrolist.shared.generated.resources.discord_application_id
import com.metrolist.shared.generated.resources.discord_available_variables
import com.metrolist.shared.generated.resources.discord_available_variables_body
import com.metrolist.shared.generated.resources.discord_rich_presence_title
import com.metrolist.shared.generated.resources.enable_rich_presence
import com.metrolist.shared.generated.resources.enable_scrobbling
import com.metrolist.shared.generated.resources.form_label
import com.metrolist.shared.generated.resources.form_url
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.lastfm_account_section
import com.metrolist.shared.generated.resources.lastfm_changes_save_automatically
import com.metrolist.shared.generated.resources.lastfm_invalid_credentials
import com.metrolist.shared.generated.resources.lastfm_logged_in_as
import com.metrolist.shared.generated.resources.lastfm_logging_in
import com.metrolist.shared.generated.resources.lastfm_login_failed
import com.metrolist.shared.generated.resources.lastfm_login_session_invalid
import com.metrolist.shared.generated.resources.lastfm_not_logged_in
import com.metrolist.shared.generated.resources.lastfm_scrobble_music
import com.metrolist.shared.generated.resources.lastfm_scrobble_percentage
import com.metrolist.shared.generated.resources.lastfm_scrobble_sensitivity_title
import com.metrolist.shared.generated.resources.lastfm_scrobbling_section
import com.metrolist.shared.generated.resources.listenbrainz_connected_as
import com.metrolist.shared.generated.resources.listenbrainz_description
import com.metrolist.shared.generated.resources.listenbrainz_not_connected
import com.metrolist.shared.generated.resources.listenbrainz_scrobbling_desc
import com.metrolist.shared.generated.resources.listenbrainz_submit_desc
import com.metrolist.shared.generated.resources.login
import com.metrolist.shared.generated.resources.login_to_lastfm
import com.metrolist.shared.generated.resources.logout
import com.metrolist.shared.generated.resources.max_delay
import com.metrolist.shared.generated.resources.min_track_duration
import com.metrolist.shared.generated.resources.password
import com.metrolist.shared.generated.resources.scrobble_sensitivity
import com.metrolist.shared.generated.resources.scrobbling_desc
import com.metrolist.shared.generated.resources.send_now_playing
import com.metrolist.shared.generated.resources.send_now_playing_desc
import com.metrolist.shared.generated.resources.settings_hide_secret
import com.metrolist.shared.generated.resources.settings_show_secret
import com.metrolist.shared.generated.resources.share_music_discord
import com.metrolist.shared.generated.resources.show_buttons
import com.metrolist.shared.generated.resources.show_buttons_desc
import com.metrolist.shared.generated.resources.show_details
import com.metrolist.shared.generated.resources.show_details_desc
import com.metrolist.shared.generated.resources.show_when_paused
import com.metrolist.shared.generated.resources.show_when_paused_desc
import com.metrolist.shared.generated.resources.user_token
import com.metrolist.shared.generated.resources.username
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.ScrobbleProvider
import com.metrolist.shared.utils.ScrobbleSessions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun IntegrationsScreen(colorScheme: ColorScheme) {
    Column(modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState())) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { UiState.showIntegrations = false }) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
            }
            Text(
                stringResource(Res.string.integrations),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        DiscordSection(colorScheme)

        Spacer(Modifier.height(24.dp))

        LastFmSection(colorScheme)
    }
}

@Composable
private fun DiscordSection(colorScheme: ColorScheme) {
    Material3SettingsGroup(
        title = stringResource(Res.string.discord_rich_presence_title),
        colorScheme = colorScheme,
        items =
            buildList {
                add(
                    Material3SettingsItem(
                        title = { Text(stringResource(Res.string.enable_rich_presence)) },
                        description = { Text(stringResource(Res.string.share_music_discord)) },
                        checked = DiscordRpcState.discordRpcEnabled,
                        onClick = { DiscordRpcState.toggleDiscordRpc(!DiscordRpcState.discordRpcEnabled) },
                        trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcEnabled, enabled = true) },
                    ),
                )

                if (DiscordRpcState.discordRpcEnabled) {
                    var appIdInput by remember { mutableStateOf(DiscordRpcState.discordRpcAppId) }

                    add(
                        Material3SettingsItem(
                            title = {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        stringResource(Res.string.app_id),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = appIdInput,
                                            onValueChange = {
                                                appIdInput = it
                                                DiscordRpcState.updateDiscordRpcAppId(it)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text(stringResource(Res.string.discord_application_id)) },
                                            placeholder = { Text(stringResource(Res.string.discord_app_id_placeholder)) },
                                            singleLine = true,
                                        )
                                        Button(
                                            onClick = { DiscordRpcState.applyDiscordRpcAppId() },
                                            modifier = Modifier.align(Alignment.End),
                                        ) {
                                            Text(stringResource(Res.string.apply))
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        stringResource(Res.string.discord_app_id_help),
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
                                    Text(
                                        stringResource(Res.string.activity_type),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    val activityTypes =
                                        listOf(
                                            "LISTENING" to stringResource(Res.string.discord_activity_listening),
                                            "PLAYING" to stringResource(Res.string.discord_activity_playing),
                                            "WATCHING" to stringResource(Res.string.discord_activity_watching),
                                            "COMPETING" to stringResource(Res.string.discord_activity_competing),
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
                            title = { Text(stringResource(Res.string.show_when_paused)) },
                            description = { Text(stringResource(Res.string.show_when_paused_desc)) },
                            checked = DiscordRpcState.discordRpcShowIdle,
                            onClick = { DiscordRpcState.toggleDiscordRpcShowIdle(!DiscordRpcState.discordRpcShowIdle) },
                            trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcShowIdle, enabled = true) },
                        ),
                    )

                    add(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.show_details)) },
                            description = { Text(stringResource(Res.string.show_details_desc)) },
                            checked = DiscordRpcState.discordRpcUseDetails,
                            onClick = { DiscordRpcState.toggleDiscordRpcUseDetails(!DiscordRpcState.discordRpcUseDetails) },
                            trailingContent = { SettingsSwitch(checked = DiscordRpcState.discordRpcUseDetails, enabled = true) },
                        ),
                    )

                    add(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.show_buttons)) },
                            description = { Text(stringResource(Res.string.show_buttons_desc)) },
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
                                            stringResource(Res.string.discord_available_variables),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            stringResource(Res.string.discord_available_variables_body),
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
                title = { Text(stringResource(Res.string.button_number, number)) },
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
                                label = { Text(stringResource(Res.string.form_label)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = url,
                                onValueChange = onUrlChange,
                                label = { Text(stringResource(Res.string.form_url)) },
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
fun LastFmSection(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    var showLoginDialog by remember { mutableStateOf(false) }
    val lastfmUsername = Settings.shared.lastFmUsername
    val lastfmSession = Settings.shared.lastFmSession
    val isLoggedIn = lastfmSession.isNotEmpty()

    Material3SettingsGroup(
        title = stringResource(Res.string.brand_lastfm),
        colorScheme = colorScheme,
        items =
            buildList {
                add(
                    Material3SettingsItem(
                        title = {
                            Column {
                                Text(
                                    if (isLoggedIn) {
                                        stringResource(
                                            Res.string.lastfm_logged_in_as,
                                            lastfmUsername,
                                        )
                                    } else {
                                        stringResource(Res.string.lastfm_not_logged_in)
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    stringResource(Res.string.lastfm_scrobble_music),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        trailingContent = {
                            if (isLoggedIn) {
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        ScrobbleSessions
                                            .disconnect(ScrobbleProvider.LAST_FM)
                                        withContext(Dispatchers.IO) {
                                            HistoryRepository
                                                .clearQueuedScrobbles()
                                        }
                                    }
                                }) {
                                    Text(stringResource(Res.string.logout))
                                }
                            } else {
                                Button(onClick = { showLoginDialog = true }) {
                                    Text(stringResource(Res.string.login))
                                }
                            }
                        },
                        enabled = true,
                        onClick = null,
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

                    add(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.enable_scrobbling)) },
                            description = { Text(stringResource(Res.string.scrobbling_desc)) },
                            checked = scrobblingEnabled,
                            onClick = {
                                scrobblingEnabled = !scrobblingEnabled
                                Settings.shared.lastFmEnabled = scrobblingEnabled
                            },
                            trailingContent = { SettingsSwitch(checked = scrobblingEnabled, enabled = true) },
                        ),
                    )

                    add(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.send_now_playing)) },
                            description = { Text(stringResource(Res.string.send_now_playing_desc)) },
                            checked = useNowPlaying,
                            onClick = {
                                useNowPlaying = !useNowPlaying
                                Settings.shared.lastFmUseNowPlaying = useNowPlaying
                            },
                            trailingContent = { SettingsSwitch(checked = useNowPlaying, enabled = true) },
                        ),
                    )

                    add(
                        Material3SettingsItem(
                            title = {
                                Column {
                                    Text(
                                        stringResource(Res.string.lastfm_scrobble_sensitivity_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(8.dp))

                                    Text(
                                        stringResource(Res.string.lastfm_scrobble_percentage, (scrobbleDelayPercent * 100).roundToInt()),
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

                                    Text(
                                        stringResource(Res.string.min_track_duration, scrobbleMinDuration),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Slider(
                                        value = scrobbleMinDuration.toFloat(),
                                        onValueChange = {
                                            scrobbleMinDuration = it.toInt()
                                            Settings.shared.lastFmMinDuration = it.toInt()
                                        },
                                        valueRange = 10f..60f,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    Text(stringResource(Res.string.max_delay, scrobbleMaxDelay), style = MaterialTheme.typography.bodySmall)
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
                                        stringResource(Res.string.lastfm_changes_save_automatically),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.align(Alignment.End),
                                    )
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    )
                }
            },
    )

    if (showLoginDialog) {
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var isLoggingIn by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var passwordVisible by rememberSaveable { mutableStateOf(false) }

        val invalidCredsMessage = stringResource(Res.string.lastfm_invalid_credentials)
        val loginFailedMessage = stringResource(Res.string.lastfm_login_failed)
        val sessionInvalidMessage = stringResource(Res.string.lastfm_login_session_invalid)
        val loggingInDesc = stringResource(Res.string.lastfm_logging_in)

        AlertDialog(
            onDismissRequest = { if (!isLoggingIn) showLoginDialog = false },
            title = { Text(stringResource(Res.string.login_to_lastfm)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(stringResource(Res.string.username)) },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { UiState.isTextInputFocused = it.isFocused },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(Res.string.password)) },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { UiState.isTextInputFocused = it.isFocused },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            val image = if (passwordVisible) MetrolistIcons.Filled.Visibility else MetrolistIcons.Filled.VisibilityOff
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = image,
                                    contentDescription =
                                        if (passwordVisible) {
                                            stringResource(
                                                Res.string.settings_hide_secret,
                                            )
                                        } else {
                                            stringResource(Res.string.settings_show_secret)
                                        },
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
                                    contentDescription = loggingInDesc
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
                        scope.launch(Dispatchers.IO) {
                            LastFM
                                .getMobileSession(GlobalInnerTube.client, username, password)
                                .onSuccess { resp ->
                                    val session = resp.session
                                    if (session != null) {
                                        ScrobbleSessions
                                            .connectLastFm(session.name, session.key)
                                        scope.launch(Dispatchers.Main) {
                                            showLoginDialog = false
                                            isLoggingIn = false
                                        }
                                    } else {
                                        scope.launch(Dispatchers.Main) {
                                            errorMsg = sessionInvalidMessage
                                            isLoggingIn = false
                                        }
                                    }
                                }.onFailure { e ->
                                    scope.launch(Dispatchers.Main) {
                                        errorMsg =
                                            if (e.message?.contains("error (4)") == true ||
                                                e.message?.contains("Authentication Failed") == true
                                            ) {
                                                invalidCredsMessage
                                            } else {
                                                e.message ?: loginFailedMessage
                                            }
                                        isLoggingIn = false
                                    }
                                }
                        }
                    },
                ) {
                    Text(stringResource(Res.string.login))
                }
            },
            dismissButton = {
                TextButton(enabled = !isLoggingIn, onClick = { showLoginDialog = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}
