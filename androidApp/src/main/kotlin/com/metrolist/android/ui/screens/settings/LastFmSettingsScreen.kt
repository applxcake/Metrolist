package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFmSettingsScreen(onNavigateBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var isLoggedIn by remember { mutableStateOf(Settings.shared.lastFmSession.isNotBlank()) }
    var showLoginSheet by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var scrobblingEnabled by remember { mutableStateOf(Settings.shared.lastFmEnabled) }
    var useNowPlaying by remember { mutableStateOf(Settings.shared.lastFmUseNowPlaying) }
    var scrobbleDelayPercent by remember { mutableStateOf(Settings.shared.lastFmDelayPercent) }
    var scrobbleMinDuration by remember { mutableStateOf(Settings.shared.lastFmMinDuration) }
    var scrobbleMaxDelay by remember { mutableStateOf(Settings.shared.lastFmMaxDelay) }

    SettingsSubScreen(
        title = "Last.fm",
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = "Account",
            items = listOf(
                SettingsSubScreenItem(
                    title = if (isLoggedIn) "Signed in as ${Settings.shared.lastFmUsername}" else "Not connected",
                    description = if (isLoggedIn) "Tap to disconnect" else "Connect your Last.fm account",
                    onClick = {
                        if (isLoggedIn) {
                            Settings.shared.lastFmSession = ""
                            Settings.shared.lastFmUsername = ""
                            isLoggedIn = false
                        } else {
                            showLoginSheet = true
                        }
                    },
                ),
            ),
        )

        Spacer(Modifier.height(16.dp))

        SettingsSubScreenGroup(
            title = "Scrobbling",
            items = listOf(
                SwitchSettingsItem(
                    title = "Enable scrobbling",
                    description = "Scrobble played tracks to your Last.fm account",
                    checked = scrobblingEnabled,
                    onCheckedChange = {
                        scrobblingEnabled = it
                        Settings.shared.lastFmEnabled = it
                    },
                    enabled = isLoggedIn,
                ),
                SwitchSettingsItem(
                    title = "Now Playing updates",
                    description = "Show currently playing track on Last.fm",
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
            title = "Sensitivity",
            items = listOf(
                IntegerChooserSettingsItem(
                    title = "Scrobble delay",
                    description = "Percentage of song length to wait before scrobbling",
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
                    title = "Min song duration",
                    description = "Minimum track length in seconds to scrobble",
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
                    title = "Max delay",
                    description = "Maximum seconds before forced scrobble",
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
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Connect Last.fm",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Enter your Last.fm credentials to enable scrobbling",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))

                loginError?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (username.isBlank() || password.isBlank()) {
                            loginError = "Please enter both username and password"
                            return@Button
                        }
                        isLoading = true
                        loginError = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                LastFM.getMobileSession(
                                    httpClient = GlobalInnerTube.client,
                                    username = username,
                                    password = password,
                                )
                            }
                            result.onSuccess { response ->
                                response.session?.let { session ->
                                    Settings.shared.lastFmUsername = session.name
                                    Settings.shared.lastFmSession = session.key
                                    LastFM.sessionKey = session.key
                                    isLoggedIn = true
                                    showLoginSheet = false
                                }
                            }.onFailure { e ->
                                loginError = e.message ?: "Login failed"
                            }
                            isLoading = false
                        }
                    },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isLoading) "Connecting..." else "Connect")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
