/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.screens.DeviceConnectSheet
import com.metrolist.shared.discord.DiscordAuthSession
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.openDiscordUrl
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.discord_error_missing_code
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.settings.IntegrationPlaybackState
import com.metrolist.shared.ui.settings.SettingsPageId
import com.metrolist.shared.ui.settings.SettingsPlatform
import com.metrolist.shared.ui.settings.SharedIntegrationsHost
import com.metrolist.shared.ui.settings.SharedIntegrationsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

/** State bridge from MainActivity.onNewIntent to the active Discord OAuth flow. */
object DiscordLoginFlow {
    @Volatile
    var isActive: Boolean = false

    @Volatile
    var pendingSession: DiscordAuthSession? = null

    val callbackIntent = mutableStateOf<Intent?>(null)
}

@Composable
fun IntegrationsScreen(
    onNavigateBack: () -> Unit,
    initialPage: SettingsPageId? = null,
) {
    val copiedMessage = stringResource(Res.string.copied)
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val duration by playerConnection?.duration?.collectAsState(initial = 0L) ?: remember { mutableLongStateOf(0L) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    var discordLoginInProgress by remember { mutableStateOf(false) }
    var showDeviceConnect by remember { mutableStateOf(false) }

    AndroidDiscordLoginEffect(
        loginInProgress = discordLoginInProgress,
        onLoginInProgressChange = { discordLoginInProgress = it },
    )

    SharedIntegrationsScreen(
        host =
            SharedIntegrationsHost(
                platform = SettingsPlatform.ANDROID,
                onClose = onNavigateBack,
                bottomContentPadding = LocalMiniPlayerBottomInset.current,
                initialPage = initialPage,
                discordLoginInProgress = discordLoginInProgress,
                playbackPosition = playerConnection?.currentPosition,
                currentPositionMs = { playerConnection?.currentPositionMs() ?: 0L },
                playback =
                    currentSong?.let { song ->
                        IntegrationPlaybackState(
                            song = song,
                            artworkUrl = song.thumbnail,
                            artistArtworkUrl = song.artists.firstOrNull()?.thumbnail,
                            durationMs = duration,
                            isPlaying = isPlaying,
                        )
                    },
                onStartDiscordLogin = { session ->
                    discordLoginInProgress = true
                    DiscordLoginFlow.isActive = true
                    DiscordLoginFlow.pendingSession = session
                    DiscordLoginFlow.callbackIntent.value = null
                    runCatching { context.openDiscordUrl(session.authorizeUrl) }
                        .onFailure {
                            discordLoginInProgress = false
                            DiscordLoginFlow.isActive = false
                            DiscordLoginFlow.pendingSession = null
                            DiscordRpcManager.setError("discord_error_no_browser")
                        }
                },
                onOpenDeviceConnect = { showDeviceConnect = true },
                onOpenUrl = { url -> runCatching { context.openDiscordUrl(url) } },
                onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
                onMessage = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
            ),
    )

    if (showDeviceConnect && Settings.shared.deviceConnectAvailable) DeviceConnectSheet(onDismissRequest = { showDeviceConnect = false })
}

@Composable
private fun AndroidDiscordLoginEffect(
    loginInProgress: Boolean,
    onLoginInProgressChange: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val callbackIntent = DiscordLoginFlow.callbackIntent.value

    LaunchedEffect(callbackIntent) {
        val intent = callbackIntent ?: return@LaunchedEffect
        val session = DiscordLoginFlow.pendingSession ?: return@LaunchedEffect
        DiscordLoginFlow.callbackIntent.value = null
        DiscordLoginFlow.isActive = false
        DiscordLoginFlow.pendingSession = null

        val data = intent.data ?: return@LaunchedEffect
        if (!data.toString().startsWith(session.redirectUri)) return@LaunchedEffect
        val code = data.getQueryParameter("code")
        val receivedState = data.getQueryParameter("state")
        val error = data.getQueryParameter("error")
        when {
            error != null -> {
                DiscordRpcManager.setError("discord_error_denied")
                onLoginInProgressChange(false)
            }

            code == null || receivedState == null -> {
                DiscordRpcManager.setError(
                    "discord_error_token_exchange_failed",
                    getString(Res.string.discord_error_missing_code),
                )
                onLoginInProgressChange(false)
            }

            else -> {
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            DiscordRpcManager.auth.exchangeCode(
                                code = code,
                                verifier = session.pkceVerifier,
                                state = receivedState,
                                expectedState = session.state,
                            )
                        }
                    }.onSuccess { result ->
                        DiscordRpcManager.storeAndConnect(
                            accessToken = result.accessToken,
                            refreshToken = result.refreshToken,
                            expiresInSec = result.expiresInSec,
                        )
                    }.onFailure {
                        DiscordRpcManager.setError("discord_error_token_exchange_failed")
                    }
                    onLoginInProgressChange(false)
                }
            }
        }
    }

    LaunchedEffect(loginInProgress) {
        if (!loginInProgress) return@LaunchedEffect
        delay(120_000L.milliseconds)
        if (DiscordLoginFlow.isActive) {
            DiscordLoginFlow.isActive = false
            DiscordLoginFlow.pendingSession = null
            DiscordLoginFlow.callbackIntent.value = null
            onLoginInProgressChange(false)
            DiscordRpcManager.setError("discord_error_timeout")
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (
                    event == Lifecycle.Event.ON_RESUME &&
                    DiscordLoginFlow.isActive &&
                    DiscordLoginFlow.callbackIntent.value == null
                ) {
                    DiscordLoginFlow.isActive = false
                    DiscordLoginFlow.pendingSession = null
                    onLoginInProgressChange(false)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            DiscordLoginFlow.isActive = false
            DiscordLoginFlow.pendingSession = null
            DiscordLoginFlow.callbackIntent.value = null
        }
    }
}

private fun Context.copyToClipboard(
    label: String,
    text: String,
    copiedMessage: String,
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(this, copiedMessage, Toast.LENGTH_SHORT).show()
}
