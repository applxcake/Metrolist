/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import com.metrolist.music.R
import com.metrolist.music.constants.DiscordActivityNameKey
import com.metrolist.music.constants.DiscordActivityTypeKey
import com.metrolist.music.constants.DiscordAdvancedModeKey
import com.metrolist.music.constants.DiscordButton1TextKey
import com.metrolist.music.constants.DiscordButton1VisibleKey
import com.metrolist.music.constants.DiscordButton2TextKey
import com.metrolist.music.constants.DiscordButton2VisibleKey
import com.metrolist.music.constants.DiscordInfoDismissedKey
import com.metrolist.music.constants.DiscordStatusKey
import com.metrolist.music.constants.DiscordUseDetailsKey
import com.metrolist.music.constants.EnableDiscordRPCKey
import com.metrolist.music.discord.DiscordLoginDialog
import com.metrolist.music.discord.DiscordTokenManager
import com.metrolist.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DiscordActivityType(
    val displayName: String,
) {
    PLAYING("Playing"),
    LISTENING("Listening"),
    WATCHING("Watching"),
    COMPETING("Competing"),
}

enum class DiscordStatus(
    val displayName: String,
) {
    ONLINE("Online"),
    IDLE("Idle"),
    DND("Do Not Disturb"),
}

@Composable
fun DiscordSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Preferences
    var enableDiscordRpc by rememberPreference(EnableDiscordRPCKey, false)
    var discordInfoDismissed by rememberPreference(DiscordInfoDismissedKey, false)
    var discordUseDetails by rememberPreference(DiscordUseDetailsKey, false)
    var discordStatus by rememberPreference(DiscordStatusKey, DiscordStatus.ONLINE.name)
    var discordActivityType by rememberPreference(DiscordActivityTypeKey, DiscordActivityType.LISTENING.name)
    var discordActivityName by rememberPreference(DiscordActivityNameKey, "Metrolist")
    var discordButton1Visible by rememberPreference(DiscordButton1VisibleKey, false)
    var discordButton2Visible by rememberPreference(DiscordButton2VisibleKey, false)
    var discordButton1Text by rememberPreference(DiscordButton1TextKey, stringResource(R.string.discord_button1_text_default))
    var discordButton2Text by rememberPreference(DiscordButton2TextKey, stringResource(R.string.discord_button2_text_default))

    // State
    var showLoginDialog by remember { mutableStateOf(false) }
    var showTokenInputDialog by remember { mutableStateOf(false) }
    var tokenConfigured by remember { mutableStateOf(false) }

    val tokenManager = remember { DiscordTokenManager(context) }

    LaunchedEffect(enableDiscordRpc, tokenManager) {
        tokenConfigured =
            if (enableDiscordRpc) {
                tokenManager.hasToken()
            } else {
                false
            }
    }

    val currentStatus = DiscordStatus.valueOf(discordStatus)
    val currentActivityType = DiscordActivityType.valueOf(discordActivityType)

    SettingsSubScreen(
        title = "Discord",
        onNavigateBack = onNavigateBack,
    ) {
        // Enable Discord Rich Presence toggle with rounded colored button
        RoundedToggleButton(
            title = stringResource(R.string.discord_rpc_enable),
            checked = enableDiscordRpc,
            onCheckedChange = { enableDiscordRpc = it },
        )

        // Warning banner
        if (enableDiscordRpc && !discordInfoDismissed) {
            Spacer(modifier = Modifier.height(8.dp))
            WarningBanner(
                text = stringResource(R.string.discord_information_warning),
                onDismiss = { discordInfoDismissed = true },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (enableDiscordRpc) {
            // Account section
            SettingsSubScreenGroup(
                title = stringResource(R.string.discord_account),
                items =
                    listOf(
                        NavigationSettingsItem(
                            title = stringResource(R.string.discord_login),
                            description = stringResource(R.string.discord_login_description),
                            onClick = { showLoginDialog = true },
                        ),
                        NavigationSettingsItem(
                            title = stringResource(R.string.discord_login_with_token),
                            description = stringResource(R.string.discord_login_with_token_description),
                            onClick = { showTokenInputDialog = true },
                        ),
                    ),
            )

            // Rich presence section
            SettingsSubScreenGroup(
                title = stringResource(R.string.discord_rich_presence),
                items =
                    listOf(
                        SwitchSettingsItem(
                            title = stringResource(R.string.discord_show_title),
                            description = stringResource(R.string.discord_show_title_description),
                            checked = discordUseDetails,
                            onCheckedChange = { discordUseDetails = it },
                        ),
                        ListChooserSettingsItem(
                            title = stringResource(R.string.discord_status),
                            options = DiscordStatus.entries,
                            selectedOption = currentStatus,
                            optionToString = { it.displayName },
                            onOptionSelected = { discordStatus = it.name },
                        ),
                        ListChooserSettingsItem(
                            title = stringResource(R.string.discord_activity_type),
                            options = DiscordActivityType.entries,
                            selectedOption = currentActivityType,
                            optionToString = { it.displayName },
                            onOptionSelected = { discordActivityType = it.name },
                        ),
                        TextInputSettingsItem(
                            title = stringResource(R.string.discord_activity_name),
                            label = stringResource(R.string.discord_activity_name_label),
                            currentValue = discordActivityName,
                            placeholder = stringResource(R.string.discord_activity_name_placeholder),
                            dialogDescription =
                                stringResource(R.string.discord_activity_name_description) + "\n\n" +
                                    stringResource(R.string.discord_activity_name_variables),
                            onValueChange = { discordActivityName = it },
                        ),
                    ),
            )

            // Buttons section
            SettingsSubScreenGroup(
                title = stringResource(R.string.discord_buttons),
                items =
                    listOf(
                        SwitchSettingsItem(
                            title = stringResource(R.string.discord_button_1),
                            description = discordButton1Text,
                            checked = discordButton1Visible,
                            onCheckedChange = { discordButton1Visible = it },
                        ),
                        SwitchSettingsItem(
                            title = stringResource(R.string.discord_button_2),
                            description = discordButton2Text,
                            checked = discordButton2Visible,
                            onCheckedChange = { discordButton2Visible = it },
                        ),
                    ),
            )

            // Discord Profile Preview
            if (tokenConfigured) {
                SettingsSubScreenGroup(
                    title = stringResource(R.string.discord_profile),
                    items = emptyList(),
                )
                DiscordProfilePreview()
            }

            // Rich Presence Preview
            SettingsSubScreenGroup(
                title = stringResource(R.string.discord_presence_preview),
                items = emptyList(),
            )
            RichPresencePreview(
                button1Visible = discordButton1Visible,
                button2Visible = discordButton2Visible,
                button1Text = discordButton1Text,
                button2Text = discordButton2Text,
            )
        }
    }

    if (showLoginDialog) {
        DiscordLoginDialog(
            onDismiss = { showLoginDialog = false },
            onTokenCaptured = { token ->
                scope.launch {
                    tokenManager.saveToken(token)
                    tokenConfigured = true
                }
                showLoginDialog = false
            },
        )
    }

    if (showTokenInputDialog) {
        TokenInputDialog(
            onDismiss = { showTokenInputDialog = false },
            onTokenCaptured = { token ->
                scope.launch {
                    tokenManager.saveToken(token)
                    tokenConfigured = true
                }
                showTokenInputDialog = false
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

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        onClick = { onCheckedChange(!checked) },
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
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
                androidx.compose.material3.Button(
                    onClick = {
                        val cleaned = token.trim().removeSurrounding("\"")
                        if (cleaned.isBlank()) {
                            errorMessage = context.getString(R.string.discord_token_empty_error)
                            return@Button
                        }
                        if (!DiscordTokenManager.hasBasicTokenStructure(cleaned)) {
                            errorMessage = context.getString(R.string.discord_token_invalid_error)
                            return@Button
                        }
                        isVerifying = true
                        errorMessage = null
                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val result = tokenManager.verifyToken(cleaned)
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                isVerifying = false
                                when (result) {
                                    is com.metrolist.music.discord.TokenValidationResult.Valid -> {
                                        onTokenCaptured(cleaned)
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.Invalid -> {
                                        errorMessage = context.getString(R.string.discord_token_invalid_rejected)
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.RateLimited -> {
                                        errorMessage = context.getString(R.string.discord_token_rate_limited)
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.NoInternet -> {
                                        errorMessage = context.getString(R.string.discord_token_no_internet)
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.UnknownError -> {
                                        errorMessage =
                                            context.getString(R.string.discord_token_verification_failed, result.code) +
                                            result.message?.let { " - $it" }.orEmpty()
                                    }

                                    is com.metrolist.music.discord.TokenValidationResult.InvalidFormat -> {
                                        errorMessage = context.getString(R.string.discord_token_invalid_error)
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    enabled = token.isNotBlank() && !isVerifying,
                ) {
                    if (isVerifying) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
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

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(
                    text = stringResource(R.string.dismiss),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun DiscordProfilePreview() {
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
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Avatar placeholder
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "G",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "Guest",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "🎵 Don't Smile",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RichPresencePreview(
    button1Visible: Boolean,
    button2Visible: Boolean,
    button1Text: String,
    button2Text: String,
) {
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Album art placeholder
                Box(
                    modifier =
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "🎵",
                        fontSize = 24.sp,
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Don't Smile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Sabrina Carpenter",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Short n' Sweet (Deluxe)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Progress bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "00:10",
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
                                        .fillMaxWidth(0.1f)
                                        .height(4.dp)
                                        .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "03:26",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Activity title
            Text(
                text = "Listen to Metrolist",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Buttons
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (button1Visible) {
                    ButtonPreview(text = button1Text)
                }
                if (button2Visible) {
                    ButtonPreview(text = button2Text)
                }
            }
        }
    }
}

@Composable
private fun ButtonPreview(text: String) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
