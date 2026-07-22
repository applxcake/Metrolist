package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.metrolist.shared.api.listenbrainz.ListenBrainz
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.utils.ScrobbleProvider
import com.metrolist.shared.utils.ScrobbleSessions
import kotlinx.coroutines.launch

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenBrainzSettingsScreen(onNavigateBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val isConnected = Settings.shared.listenBrainzToken.isNotBlank()
    var showLoginSheet by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var scrobblingEnabled by remember { mutableStateOf(Settings.shared.listenBrainzEnabled) }
    var useNowPlaying by remember { mutableStateOf(Settings.shared.listenBrainzUseNowPlaying) }
    val connectionFailed = stringResource(R.string.scrobble_connection_failed)

    SettingsSubScreen(
        title = stringResource(R.string.listenbrainz_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.scrobble_account),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title =
                            if (isConnected) {
                                stringResource(
                                    R.string.scrobble_connected_as,
                                    Settings.shared.listenBrainzUsername,
                                )
                            } else {
                                stringResource(R.string.scrobble_not_connected)
                            },
                        description =
                            if (isConnected) {
                                stringResource(
                                    R.string.scrobble_tap_to_disconnect,
                                )
                            } else {
                                stringResource(R.string.listenbrainz_connect_token)
                            },
                        onClick = {
                            if (isConnected) {
                                scope.launch {
                                    ScrobbleSessions.disconnect(ScrobbleProvider.LISTEN_BRAINZ)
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
                        description = stringResource(R.string.listenbrainz_enable_description),
                        checked = scrobblingEnabled,
                        onCheckedChange = {
                            scrobblingEnabled = it
                            Settings.shared.listenBrainzEnabled = it
                        },
                        enabled = isConnected,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.scrobble_now_playing),
                        description = stringResource(R.string.listenbrainz_now_playing_description),
                        checked = useNowPlaying,
                        onCheckedChange = {
                            useNowPlaying = it
                            Settings.shared.listenBrainzUseNowPlaying = it
                        },
                        enabled = isConnected && scrobblingEnabled,
                    ),
                ),
        )
    }

    if (showLoginSheet) {
        var token by remember { mutableStateOf("") }
        var tokenError by remember { mutableStateOf<String?>(null) }
        AdaptiveModalBottomSheet(
            onDismissRequest = { if (!isLoading) showLoginSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp)
                        .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.listenbrainz_connect_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = {
                        token = it
                        tokenError = null
                    },
                    label = { Text(stringResource(R.string.listenbrainz_user_token)) },
                    isError = tokenError != null,
                    supportingText =
                        tokenError?.let { error ->
                            {
                                Text(
                                    text = error,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = token.isNotBlank() && !isLoading,
                    onClick = {
                        isLoading = true
                        tokenError = null
                        scope.launch {
                            ListenBrainz
                                .validateToken(GlobalInnerTube.client, token.trim())
                                .onSuccess { user ->
                                    ScrobbleSessions.connectListenBrainz(user.username, token.trim())
                                    scrobblingEnabled = true
                                    showLoginSheet = false
                                }.onFailure { tokenError = it.message ?: connectionFailed }
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                ) { Text(if (isLoading) stringResource(R.string.scrobble_connecting) else stringResource(R.string.connect)) }
            }
        }
    }
}
