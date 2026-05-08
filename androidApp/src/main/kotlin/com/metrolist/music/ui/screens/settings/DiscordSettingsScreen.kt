/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.constants.getPreferences
import com.metrolist.music.discord.DiscordLoginDialog
import com.metrolist.music.discord.DiscordTokenManager
import com.metrolist.music.discord.DiscordUser
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DiscordSettingsScreen(
    onNavigateBack: () -> Unit,
    playerViewModel: PlayerViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerUiState by playerViewModel.uiState.collectAsState()

    // Preferences
    val prefs = getPreferences()

    // State
    var showLoginDialog by remember { mutableStateOf(false) }
    var showTokenInputDialog by remember { mutableStateOf(false) }
    var tokenConfigured by remember { mutableStateOf(false) }
    var discordUser by remember { mutableStateOf<DiscordUser?>(null) }

    val tokenManager = remember { DiscordTokenManager(context) }

    val saveTokenAndFetchUser: (String, () -> Unit) -> Unit = { token, onComplete ->
        scope.launch {
            tokenManager.saveToken(token)
            tokenConfigured = true
            withContext(Dispatchers.IO) {
                val freshUser = tokenManager.getUserInfo()
                if (freshUser != null) {
                    tokenManager.saveCachedUser(freshUser)
                    discordUser = freshUser
                }
            }
            onComplete()
        }
    }

    LaunchedEffect(prefs.enableDiscordIntegration.value, tokenManager) {
        tokenConfigured =
            if (prefs.enableDiscordIntegration.value) {
                tokenManager.hasToken()
            } else {
                false
            }

        // Load cached user immediately for fast display
        discordUser = tokenManager.getCachedUser()

        // Then fetch fresh user info in background
        if (tokenConfigured) {
            withContext(Dispatchers.IO) {
                val freshUser = tokenManager.getUserInfo()
                if (freshUser != null) {
                    tokenManager.saveCachedUser(freshUser)
                    discordUser = freshUser
                }
            }
        } else {
            discordUser = null
        }
    }

    SettingsSubScreen(
        title = stringResource(R.string.discord_screen_title),
        onNavigateBack = onNavigateBack,
    ) {
        // Enable Discord Rich Presence toggle with rounded colored button
        RoundedToggleButton(
            title = stringResource(R.string.discord_rpc_enable),
            checked = prefs.enableDiscordIntegration.value,
            onCheckedChange = { prefs.enableDiscordIntegration.value = it },
        )

        // Warning banner
        AnimatedVisibility(
            visible = prefs.enableDiscordIntegration.value && !prefs.warnedAboutDiscordIntegration.value,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            WarningBanner(
                text = stringResource(R.string.discord_information_warning),
                onDismiss = { prefs.warnedAboutDiscordIntegration.value = true },
            )
        }

        if (prefs.enableDiscordIntegration.value) {
            Spacer(modifier = Modifier.height(8.dp))
            // Account section - profile when logged in, login options when not
            Material3SettingsGroup(
                title = stringResource(R.string.discord_account),
                items =
                    if (tokenConfigured) {
                        listOf(
                            Material3SettingsItem(
                                title = { Text(discordUser?.getDisplayName() ?: stringResource(R.string.discord_guest)) },
                                description = { Text("@${discordUser?.username ?: "guest"}") },
                                leadingContent = {
                                    if (discordUser?.getAvatarUrl() != null) {
                                        coil3.compose.AsyncImage(
                                            model = discordUser?.getAvatarUrl(),
                                            contentDescription = "Avatar",
                                            modifier =
                                                Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape),
                                        )
                                    } else {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = (discordUser?.getDisplayName()?.firstOrNull()?.uppercaseChar() ?: 'G').toString(),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                },
                            ),
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_logout)) },
                                onClick = {
                                    scope.launch {
                                        tokenManager.clearToken()
                                        tokenConfigured = false
                                        discordUser = null
                                    }
                                },
                            ),
                        )
                    } else {
                        listOf(
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_login)) },
                                description = { Text(stringResource(R.string.discord_login_description)) },
                                icon = Icons.AutoMirrored.Filled.Login,
                                onClick = { showLoginDialog = true },
                            ),
                            Material3SettingsItem(
                                title = { Text(stringResource(R.string.discord_login_with_token)) },
                                description = { Text(stringResource(R.string.discord_login_with_token_description)) },
                                onClick = { showTokenInputDialog = true },
                            ),
                        )
                    },
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Rich Presence Preview
            RichPresencePreview(
                context = context,
                playerUiState = playerUiState,
            )
        }
    }

    if (showLoginDialog) {
        DiscordLoginDialog(
            onDismiss = { showLoginDialog = false },
            onTokenCaptured = { token ->
                saveTokenAndFetchUser(token) { showLoginDialog = false }
            },
        )
    }

    if (showTokenInputDialog) {
        TokenInputDialog(
            onDismiss = { showTokenInputDialog = false },
            onTokenCaptured = { token ->
                saveTokenAndFetchUser(token) { showTokenInputDialog = false }
            },
        )
    }
}

/**
 * Rounded colored button toggle for the main Discord RPC switch.
 * Follows Material You theming with a pill-shaped container.
 */
@Composable
private fun RoundedToggleButton(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val backgroundColor =
        if (checked) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }

    val contentColor =
        if (checked) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(64.dp),
        shape = RoundedCornerShape(32.dp),
        color = backgroundColor,
        onClick = { onCheckedChange(!checked) },
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
            )

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors =
                    SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                thumbContent = {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
}

/**
 * Dialog for entering Discord token directly.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TokenInputDialog(
    onDismiss: () -> Unit,
    onTokenCaptured: (String) -> Unit,
) {
    val context = LocalContext.current
    val tokenManager = remember { DiscordTokenManager(context) }
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    val discordTokenEmptyError = stringResource(R.string.discord_token_empty_error)
    val discordTokenInvalidError = stringResource(R.string.discord_token_invalid_error)
    val discordTokenInvalidRejected = stringResource(R.string.discord_token_invalid_rejected)
    val discordTokenRateLimited = stringResource(R.string.discord_token_rate_limited)
    val discordTokenNoInternet = stringResource(R.string.discord_token_no_internet)
    val discordTokenVerificationFailed = stringResource(R.string.discord_token_verification_failed)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.discord_token_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.discord_token_dialog_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(24.dp))

            androidx.compose.material3.OutlinedTextField(
                value = token,
                onValueChange = {
                    token = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.discord_token_label)) },
                placeholder = { Text(stringResource(R.string.discord_token_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = errorMessage != null,
                supportingText = errorMessage?.let { { Text(it) } },
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleaned = token.trim().removeSurrounding("\"")
                        if (cleaned.isBlank()) {
                            errorMessage = discordTokenEmptyError
                            return@Button
                        }
                        if (!DiscordTokenManager.hasBasicTokenStructure(cleaned)) {
                            errorMessage = discordTokenInvalidError
                            return@Button
                        }
                        isVerifying = true
                        errorMessage = null
                        scope.launch(Dispatchers.IO) {
                            val result = tokenManager.verifyToken(cleaned)
                            withContext(Dispatchers.Main) {
                                isVerifying = false
                                when (result) {
                                    is com.metrolist.music.discord.TokenValidationResult.Valid -> {
                                        onTokenCaptured(cleaned)
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.Invalid -> {
                                        errorMessage = discordTokenInvalidRejected
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.RateLimited -> {
                                        errorMessage = discordTokenRateLimited
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.NoInternet -> {
                                        errorMessage = discordTokenNoInternet
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.UnknownError -> {
                                        errorMessage =
                                            discordTokenVerificationFailed.format(result.code) +
                                            result.message?.let { " - $it" }.orEmpty()
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.InvalidFormat -> {
                                        errorMessage = discordTokenInvalidError
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    enabled = token.isNotBlank() && !isVerifying,
                ) {
                    if (isVerifying) {
                        ContainedLoadingIndicator()
                    } else {
                        Text(stringResource(R.string.save))
                    }
                }
            }
        }
    }
}

@Composable
private fun WarningBanner(
    text: String,
    onDismiss: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = Color(0xFFB71C1C),
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
            ) {
                Text(stringResource(R.string.dismiss))
            }
        }
    }
}

@Composable
private fun RichPresencePreview(
    context: android.content.Context,
    playerUiState: PlayerViewModel.PlayerUiState,
) {
    val currentSong = playerUiState.currentSong
    val isPlaying = playerUiState.isPlaying
    val progress = playerUiState.progress
    val duration = playerUiState.duration

    val button1Visible = true
    val button2Visible = true
    val button1Text = stringResource(R.string.listen_on_youtube_music)
    val button2Text = stringResource(R.string.view_on_github)
    val activityName = "Metrolist"

    val youtubeMusicUrl = currentSong?.let { "https://music.youtube.com/watch?v=${it.id}" }
    val githubUrl = "https://github.com/MetrolistGroup/Metrolist"

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            // Activity title - "Listening to Metrolist" (shown above song info)
            Text(
                text = "Listening to $activityName",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (currentSong != null && currentSong.thumbnail != null) {
                    AsyncImage(
                        model = currentSong.thumbnail,
                        contentDescription = "Album art",
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentSong?.title ?: stringResource(R.string.discord_no_track_playing),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    if (currentSong != null) {
                        Text(
                            text = currentSong.artists.joinToString(", ") { it.name },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Progress bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val progressMs = (progress * duration).toLong()
                        Text(
                            text = formatDuration(progressMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                                        .height(4.dp)
                                        .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatDuration(duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Buttons
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (button1Visible && youtubeMusicUrl != null) {
                    ButtonPreview(
                        text = button1Text,
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, youtubeMusicUrl.toUri())
                            context.startActivity(intent)
                        },
                    )
                }
                if (button2Visible) {
                    ButtonPreview(
                        text = button2Text,
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, githubUrl.toUri())
                            context.startActivity(intent)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ButtonPreview(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
