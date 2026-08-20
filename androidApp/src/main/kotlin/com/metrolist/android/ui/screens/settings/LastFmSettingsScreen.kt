package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.utils.ScrobbleProvider
import com.metrolist.shared.utils.ScrobbleSessions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFmSettingsScreen(onNavigateBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val isLoggedIn = Settings.shared.lastFmSession.isNotBlank()
    var showLoginSheet by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var scrobblingEnabled by remember { mutableStateOf(Settings.shared.lastFmEnabled) }
    var useNowPlaying by remember { mutableStateOf(Settings.shared.lastFmUseNowPlaying) }
    var scrobbleDelayPercent by remember { mutableStateOf(Settings.shared.lastFmDelayPercent) }
    var scrobbleMinDuration by remember { mutableStateOf(Settings.shared.lastFmMinDuration) }
    var scrobbleMaxDelay by remember { mutableStateOf(Settings.shared.lastFmMaxDelay) }
    val loginRequiredError = stringResource(R.string.scrobble_login_required_error)
    val loginFailed = stringResource(R.string.scrobble_login_failed)
    SettingsSubScreen(
        title = stringResource(R.string.scrobble_section),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.account),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title =
                            if (isLoggedIn) {
                                stringResource(
                                    R.string.scrobble_signed_in_as,
                                    Settings.shared.lastFmUsername,
                                )
                            } else {
                                stringResource(R.string.scrobble_not_connected)
                            },
                        description =
                            if (isLoggedIn) {
                                stringResource(
                                    R.string.scrobble_tap_to_disconnect,
                                )
                            } else {
                                stringResource(R.string.lastfm_connect_account)
                            },
                        onClick = {
                            if (isLoggedIn) {
                                scope.launch {
                                    ScrobbleSessions.disconnect(ScrobbleProvider.LAST_FM)
                                }
                            } else {
                                showLoginSheet = true
                            }
                        },
                    ),
                ),
        )

        Spacer(Modifier.height(16.dp))

        SettingsSubScreenGroup(
            title = stringResource(R.string.scrobble_section),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.scrobble_enable),
                        description = stringResource(R.string.lastfm_enable_description),
                        checked = scrobblingEnabled,
                        onCheckedChange = {
                            scrobblingEnabled = it
                            Settings.shared.lastFmEnabled = it
                        },
                        enabled = isLoggedIn,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.scrobble_now_playing),
                        description = stringResource(R.string.lastfm_now_playing_description),
                        checked = useNowPlaying,
                        onCheckedChange = {
                            useNowPlaying = it
                            Settings.shared.lastFmUseNowPlaying = it
                        },
                        enabled = isLoggedIn && scrobblingEnabled,
                    ),
                ),
        )

        Spacer(Modifier.height(16.dp))

        SettingsSubScreenGroup(
            title = stringResource(R.string.lastfm_home_title_short),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.lastfm_show_on_home),
                        description = stringResource(R.string.lastfm_show_on_home_description),
                        checked = Settings.shared.lastFmShowOnHome,
                        onCheckedChange = { Settings.shared.lastFmShowOnHome = it },
                        enabled = isLoggedIn,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lastfm_friends_title),
                        description = stringResource(R.string.lastfm_friends_description),
                        checked = Settings.shared.lastFmShowFriends,
                        onCheckedChange = { Settings.shared.lastFmShowFriends = it },
                        enabled = isLoggedIn,
                    ),
                ),
        )

        Spacer(Modifier.height(16.dp))

        SettingsSubScreenGroup(
            title = stringResource(R.string.scrobble_sensitivity),
            items =
                listOf(
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.scrobble_delay),
                        description = stringResource(R.string.scrobble_delay_description),
                        value = (scrobbleDelayPercent * 100).toInt(),
                        valueRange = 10f..100f,
                        steps = 89,
                        isPercentage = true,
                        enabled = isLoggedIn && scrobblingEnabled,
                        onValueChange = {
                            scrobbleDelayPercent = it / 100f
                            Settings.shared.lastFmDelayPercent = it / 100f
                        },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.scrobble_min_duration),
                        description = stringResource(R.string.scrobble_min_duration_description),
                        value = scrobbleMinDuration,
                        valueRange = 10f..600f,
                        steps = 589,
                        isPercentage = false,
                        enabled = isLoggedIn && scrobblingEnabled,
                        onValueChange = {
                            scrobbleMinDuration = it
                            Settings.shared.lastFmMinDuration = it
                        },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.scrobble_max_delay),
                        description = stringResource(R.string.scrobble_max_delay_description),
                        value = scrobbleMaxDelay,
                        valueRange = 30f..600f,
                        steps = 569,
                        isPercentage = false,
                        enabled = isLoggedIn && scrobblingEnabled,
                        onValueChange = {
                            scrobbleMaxDelay = it
                            Settings.shared.lastFmMaxDelay = it
                        },
                    ),
                ),
        )
    }

    if (showLoginSheet) {
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }

        AdaptiveModalBottomSheet(
            onDismissRequest = {
                if (!isLoading) showLoginSheet = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .navigationBarsPadding()
                        .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.lastfm_connect_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.lastfm_connect_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        loginError = null
                    },
                    label = { Text(stringResource(R.string.username)) },
                    isError = loginError != null && username.isBlank(),
                    supportingText =
                        loginError?.takeIf { username.isBlank() }?.let { error ->
                            {
                                Text(
                                    text = error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        loginError = null
                    },
                    label = { Text(stringResource(R.string.password)) },
                    isError = loginError != null,
                    supportingText =
                        loginError?.takeIf { password.isBlank() || username.isNotBlank() }?.let { error ->
                            {
                                Text(
                                    text = error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (username.isBlank() || password.isBlank()) {
                            loginError = loginRequiredError
                            return@Button
                        }
                        isLoading = true
                        loginError = null
                        scope.launch {
                            val result =
                                withContext(Dispatchers.IO) {
                                    LastFM.getMobileSession(
                                        httpClient = GlobalInnerTube.client,
                                        username = username,
                                        password = password,
                                    )
                                }
                            result
                                .onSuccess { response ->
                                    response.session?.let { session ->
                                        ScrobbleSessions.connectLastFm(session.name, session.key)
                                        showLoginSheet = false
                                    }
                                }.onFailure { e ->
                                    loginError =
                                        if (e.message?.contains("error (4)") == true ||
                                            e.message?.contains("Authentication Failed") == true
                                        ) {
                                            "Invalid username or password. Please check your Last.fm credentials."
                                        } else {
                                            e.message ?: loginFailed
                                        }
                                }
                            isLoading = false
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(if (isLoading) stringResource(R.string.scrobble_connecting) else stringResource(R.string.connect))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
